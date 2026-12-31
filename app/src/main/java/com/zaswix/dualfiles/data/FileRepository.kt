package com.zaswix.dualfiles.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.system.Os
import android.system.OsConstants
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.zaswix.dualfiles.model.BreadcrumbSegment
import com.zaswix.dualfiles.model.CompressResult
import com.zaswix.dualfiles.model.ConflictResolution
import com.zaswix.dualfiles.model.CopiedFileSnapshot
import com.zaswix.dualfiles.model.DeleteResult
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.FileCategory
import com.zaswix.dualfiles.model.FileDetailsInfo
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.ImportResult
import com.zaswix.dualfiles.model.ItemTransferResult
import com.zaswix.dualfiles.model.ItemTransferStatus
import com.zaswix.dualfiles.model.ListingResult
import com.zaswix.dualfiles.model.RecentDownloadEntry
import com.zaswix.dualfiles.model.RecentDownloadsSnapshot
import com.zaswix.dualfiles.model.SortOption
import com.zaswix.dualfiles.model.StorageRoot
import com.zaswix.dualfiles.model.TransferBatchResult
import com.zaswix.dualfiles.model.TransferRecord
import com.zaswix.dualfiles.model.TransferredItemMeta
import com.zaswix.dualfiles.model.formatBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One item sitting in the Recycle Bin. */
data class TrashEntry(
    val id: String,
    val name: String,
    val originalPath: String,
    val deletedAt: Long,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val trashDirPath: String = ""
)

data class OperationCallbacks(
    val onProgress: ((currentFile: String, bytesDelta: Long, filesDelta: Int) -> Unit)? = null,
    val onPartCreated: ((File) -> Unit)? = null,
    val onPartFinalized: ((File) -> Unit)? = null,
    val conflictResolver: (suspend (src: File, existingDest: File) -> ConflictResolution)? = null,
    val onCancelledWithPartialBatch: ((TransferBatchResult) -> Unit)? = null
)

class FileRepository(
    private val context: Context,
    private val extraVolumeRoots: List<File> = emptyList()
) {

    companion object {
        private const val TRASH_DIR_NAME = ".dualfiles_trash"
        private const val META_FILE_NAME = ".meta"
        private const val MEDIA_SCAN_MAX_PATHS = 5_000
        private const val IO_BUFFER_BYTES = 64 * 1024
        private const val CHECKSUM_VERIFY_MAX_BYTES = 32L * 1024 * 1024
        private const val MAX_FILE_NAME_UTF8_BYTES = 255
        private const val MAX_ZIP_ENTRIES = 10_000
        private const val MAX_ZIP_UNCOMPRESSED_BYTES = 2L * 1024 * 1024 * 1024
        private const val ZIP_FREE_SPACE_MARGIN_BYTES = 64L * 1024 * 1024
        private const val MAX_PREVIEW_TEXT_BYTES = 256 * 1024
        private const val MAX_EDITABLE_TEXT_BYTES = 64 * 1024
        private const val MAX_SEARCH_DEPTH = 5
        private const val MAX_SEARCH_RESULTS = 500
        private const val MAX_SEARCH_DURATION_MS = 2500L
        private const val MAX_CATEGORY_RESULTS = 20_000
        private const val CATEGORY_WALK_MAX_MS = 5_000L
        private const val CATEGORY_WALK_MAX_DEPTH = 12
        private val ILLEGAL_NAME_CHARS = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

        /** A '.ts' file bigger than this is a video transport stream, smaller is TypeScript source. */
        private const val TS_VIDEO_MIN_BYTES = 5L * 1024 * 1024

        /** The ONE place that defines which extension belongs to which category. */
        private val EXTENSIONS_BY_CATEGORY: Map<FileCategory, Set<String>> = mapOf(
            FileCategory.IMAGE to setOf("jpg", "jpeg", "jfif", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "tif", "tiff", "ico", "svg"),
            FileCategory.VIDEO to setOf("mp4", "mkv", "webm", "mov", "3gp", "avi", "m4v", "wmv", "flv", "mpg", "mpeg", "ogv"),
            FileCategory.AUDIO to setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "oga", "opus", "amr", "wma", "mid", "midi", "ape", "mka"),
            FileCategory.PDF to setOf("pdf"),
            FileCategory.TEXT to setOf("txt", "md"),
            FileCategory.DOCUMENT to setOf("doc", "docx", "rtf", "odt", "xls", "xlsx", "ods", "ppt", "pptx", "odp", "epub"),
            FileCategory.APK to setOf("apk", "xapk", "apks", "apkm"),
            FileCategory.CODE to setOf("kt", "java", "py", "js", "ts", "html", "css", "sh", "sql", "xml"),
            FileCategory.ARCHIVE to setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "zst", "7z", "rar", "iso"),
            FileCategory.DATA to setOf("json", "csv", "yaml", "yml", "ini", "toml", "log")
        )

        private val CATEGORY_BY_EXTENSION: Map<String, FileCategory> = buildMap {
            EXTENSIONS_BY_CATEGORY.forEach { (category, exts) -> exts.forEach { put(it, category) } }
        }

        /** Extensions of a category (used by the "show everywhere" category view). */
        fun categoryExtensions(category: FileCategory): Set<String> =
            (EXTENSIONS_BY_CATEGORY[category] ?: emptySet()) +
                if (category == FileCategory.VIDEO) setOf("ts") else emptySet()

        /**
         * Shared file/folder name validator used across create, rename, import, compress, and extract.
         * Blocks '.', '..', empty/blank names, null characters, path separators, FAT-illegal chars,
         * trailing dots/spaces, and names exceeding 255 UTF-8 bytes.
         */
        fun validateFileName(raw: String): String {
            require(raw.isNotEmpty() && raw.isNotBlank()) {
                "Name cannot be empty."
            }
            require(raw != "." && raw != "..") {
                "Name cannot be '.' or '..'."
            }
            require('\u0000' !in raw) {
                "Name contains invalid null character."
            }
            require(!raw.endsWith('.') && !raw.endsWith(' ')) {
                "Name cannot end with a dot or space."
            }
            require(raw.none { it.code < 0x20 || it in ILLEGAL_NAME_CHARS }) {
                "Name contains unsupported characters."
            }
            val utf8Bytes = raw.toByteArray(StandardCharsets.UTF_8).size
            require(utf8Bytes <= MAX_FILE_NAME_UTF8_BYTES) {
                "Name is too long ($utf8Bytes bytes; maximum is $MAX_FILE_NAME_UTF8_BYTES)."
            }
            return raw
        }

        /** Normalizes common Android storage aliases (/sdcard, /data/media/0) and strips trailing slashes. */
        fun normalizeStoragePath(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return trimmed
            var p = when {
                trimmed == "/sdcard" -> "/storage/emulated/0"
                trimmed.startsWith("/sdcard/") -> "/storage/emulated/0/" + trimmed.removePrefix("/sdcard/")
                trimmed.startsWith("/data/media/0/") -> "/storage/emulated/0/" + trimmed.removePrefix("/data/media/0/")
                trimmed.startsWith("/data/media/") -> "/storage/emulated/" + trimmed.removePrefix("/data/media/")
                else -> trimmed
            }
            while (p.length > 1 && p.endsWith('/')) {
                p = p.dropLast(1)
            }
            return p
        }

        fun resolveRestoredFile(parent: File, originalName: String, isDirectory: Boolean): File {
            var candidate = File(parent, originalName)
            if (!candidate.exists()) return candidate

            var counter = 1
            while (candidate.exists()) {
                val suffix = if (counter == 1) " (restored)" else " (restored $counter)"
                val nextName = if (isDirectory) {
                    "$originalName$suffix"
                } else {
                    val dotIndex = originalName.lastIndexOf('.')
                    if (dotIndex > 0) {
                        originalName.substring(0, dotIndex) + suffix + originalName.substring(dotIndex)
                    } else {
                        "$originalName$suffix"
                    }
                }
                candidate = File(parent, nextName)
                counter++
            }
            return candidate
        }
    }

    private val baseWorkspaceDir: File by lazy {
        File(context.filesDir, "dual_storage_root").apply { mkdirs() }
    }

    val driveADir: File by lazy {
        val externalA = context.getExternalFilesDir(null)
        if (externalA != null && externalA.canWrite()) {
            File(externalA, "Storage_A").apply { mkdirs() }
        } else {
            File(baseWorkspaceDir, "Storage_A").apply { mkdirs() }
        }
    }

    val driveBDir: File by lazy {
        val externalB = context.getExternalFilesDir(null)
        if (externalB != null && externalB.canWrite()) {
            File(externalB, "Storage_B").apply { mkdirs() }
        } else {
            File(baseWorkspaceDir, "Storage_B").apply { mkdirs() }
        }
    }

    private val favoritesSet = mutableSetOf<String>()

    init {
        removeLegacyDemoFilesIfPresent()
    }

    private fun removeLegacyDemoFilesIfPresent() {
        val legacyMarker = File(baseWorkspaceDir, ".seeded_v1")
        if (legacyMarker.exists()) {
            File(baseWorkspaceDir, "Drive_A_Workspace").deleteRecursively()
            File(baseWorkspaceDir, "Drive_B_Vault").deleteRecursively()
            legacyMarker.delete()
        }
    }

    /** Mounted non-primary volumes (SD card / USB OTG) as (display name, root dir). */
    private fun removableVolumes(): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
                for (vol in sm.storageVolumes) {
                    if (vol.isPrimary) continue
                    val mounted = vol.state == Environment.MEDIA_MOUNTED ||
                        vol.state == Environment.MEDIA_MOUNTED_READ_ONLY
                    val dir = vol.directory
                    if (mounted && dir != null && dir.exists()) {
                        result.add((vol.getDescription(context) ?: "SD Card") to dir)
                    }
                }
            } else {
                context.getExternalFilesDirs(null).drop(1).filterNotNull().forEach { f ->
                    val idx = f.absolutePath.indexOf("/Android/data")
                    if (idx > 0) {
                        val root = File(f.absolutePath.substring(0, idx))
                        if (root.exists()) result.add("SD Card" to root)
                    }
                }
            }
        } catch (_: Exception) {
            // A storage query must never crash the app; just show no extra volumes.
        }
        return result
    }

    /** True when [path] lives inside this app's private storage (old "Storage Drive A/B" sandbox). */
    fun isAppSandboxPath(path: String): Boolean {
        val p = runCatching { File(path).canonicalPath }.getOrDefault(File(path).absolutePath)
        return listOfNotNull(context.getExternalFilesDir(null), context.filesDir).any { base ->
            val b = runCatching { base.canonicalPath }.getOrDefault(base.absolutePath)
            p == b || p.startsWith(canonicalPrefix(b))
        }
    }

    /**
     * Real storage first: Internal Storage, SD card / USB, then the common phone folders.
     * The private app folder is only a fallback while "All files access" is not granted,
     * so the list is never empty (and non-empty legacy app folders stay reachable after upgrade).
     */
    fun getStorageRoots(): List<StorageRoot> {
        val roots = mutableListOf<StorageRoot>()

        val sharedRoot = Environment.getExternalStorageDirectory()
        val hasAccess = StoragePermission.hasAllFilesAccess(context)
        if (hasAccess && sharedRoot != null && sharedRoot.exists() && sharedRoot.canRead()) {
            roots.add(
                StorageRoot(
                    id = "device_internal",
                    title = "Internal Storage",
                    subtitle = sharedRoot.absolutePath,
                    rootPath = sharedRoot.absolutePath,
                    iconType = "storage_device"
                )
            )
        }

        if (hasAccess) {
            for ((title, dir) in removableVolumes()) {
                roots.add(
                    StorageRoot(
                        id = "volume_${dir.name}",
                        title = title,
                        subtitle = dir.absolutePath,
                        rootPath = dir.absolutePath,
                        iconType = "storage_device"
                    )
                )
            }

            val publicFolders = listOf(
                Triple("dcim", "Camera (DCIM)", Environment.DIRECTORY_DCIM),
                Triple("pictures", "Pictures", Environment.DIRECTORY_PICTURES),
                Triple("movies", "Movies", Environment.DIRECTORY_MOVIES),
                Triple("downloads", "Downloads", Environment.DIRECTORY_DOWNLOADS),
                Triple("documents", "Documents", Environment.DIRECTORY_DOCUMENTS)
            )
            for ((id, label, envType) in publicFolders) {
                val pubDir = Environment.getExternalStoragePublicDirectory(envType)
                if (pubDir != null && pubDir.exists() && pubDir.canRead()) {
                    roots.add(
                        StorageRoot(
                            id = id,
                            title = label,
                            subtitle = pubDir.absolutePath,
                            rootPath = pubDir.absolutePath,
                            iconType = "folder_device"
                        )
                    )
                }
            }

            // Keep previously populated app folders reachable after upgrading from v1.3.x.
            if (driveADir.list()?.isNotEmpty() == true) {
                roots.add(
                    StorageRoot(
                        id = "legacy_app_a",
                        title = "Previous App Folder A",
                        subtitle = driveADir.absolutePath,
                        rootPath = driveADir.absolutePath,
                        iconType = "folder_device"
                    )
                )
            }
            if (driveBDir.list()?.isNotEmpty() == true) {
                roots.add(
                    StorageRoot(
                        id = "legacy_app_b",
                        title = "Previous App Folder B",
                        subtitle = driveBDir.absolutePath,
                        rootPath = driveBDir.absolutePath,
                        iconType = "folder_device"
                    )
                )
            }
        }

        if (roots.isEmpty()) {
            roots.add(
                StorageRoot(
                    id = "app_storage",
                    title = "App Folder (allow All files access for real storage)",
                    subtitle = driveADir.absolutePath,
                    rootPath = driveADir.absolutePath,
                    iconType = "storage_primary"
                )
            )
        }
        return roots
    }

    // ------------------------------------------------------------------
    // MEDIA INDEX: File-API changes are invisible to Gallery/MediaStore until scanned.
    // Scanning a path that no longer exists also removes its stale index entry.
    // ------------------------------------------------------------------
    private fun expandForScan(file: File): List<String> {
        val out = ArrayList<String>()
        try {
            if (file.isDirectory) {
                val stack = ArrayDeque<File>()
                stack.addLast(file)
                while (stack.isNotEmpty() && out.size < MEDIA_SCAN_MAX_PATHS) {
                    val dir = stack.removeLast()
                    val kids = dir.listFiles() ?: continue
                    for (k in kids) {
                        if (out.size >= MEDIA_SCAN_MAX_PATHS) break
                        if (isSymlink(k)) continue
                        if (k.isDirectory) stack.addLast(k) else out.add(k.absolutePath)
                    }
                }
            } else {
                out.add(file.absolutePath)
            }
        } catch (_: Exception) {
            // Best effort only: a scan problem must never fail a file operation.
        }
        return out
    }

    /** Tells the system media index about changed paths (best effort, never throws). */
    fun notifyMediaChanged(paths: Collection<String>) {
        val list = paths.asSequence()
            .filter { !it.contains("/Android/data") && !it.contains("/Android/obb") && !it.contains(TRASH_DIR_NAME) }
            .distinct()
            .take(MEDIA_SCAN_MAX_PATHS)
            .toList()
        if (list.isEmpty()) return
        runCatching { MediaScannerConnection.scanFile(context, list.toTypedArray(), null, null) }
    }

    suspend fun listFiles(
        dirPath: String,
        sortOption: SortOption,
        searchQuery: String,
        showHidden: Boolean,
        categoryFilter: FileCategory? = null
    ): List<FileItem> {
        return when (val result = listDirectory(dirPath, sortOption, searchQuery, showHidden, categoryFilter)) {
            is ListingResult.Success -> result.items
            else -> emptyList()
        }
    }

    suspend fun listDirectory(
        dirPath: String,
        sortOption: SortOption,
        searchQuery: String,
        showHidden: Boolean,
        categoryFilter: FileCategory? = null,
        cachedChildCounts: Map<String, Int> = emptyMap()
    ): ListingResult = withContext(Dispatchers.IO) {
        // Android/data and Android/obb: the system blocks the app, Shizuku (if enabled) does not.
        if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(dirPath)) {
            return@withContext listViaShizuku(
                dirPath, sortOption, searchQuery, showHidden, categoryFilter, cachedChildCounts
            )
        }
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) {
            return@withContext ListingResult.Missing("Folder no longer exists.")
        }

        val isAndroidRestrictedPath = dirPath.contains("/Android/data") || dirPath.contains("/Android/obb")
        val directChildren: Array<File>? = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        }

        if (directChildren == null) {
            val reason = if (isAndroidRestrictedPath) {
                "Android restricts direct access to Android/data and Android/obb folders on Android 11+."
            } else {
                "Cannot read this folder (permission denied by system)."
            }
            return@withContext ListingResult.Unreadable(
                reason = reason,
                isAndroidRestricted = isAndroidRestrictedPath
            )
        }

        val context = currentCoroutineContext()
        val rawFiles: List<File> = if (searchQuery.isBlank()) {
            directChildren.toList()
        } else {
            searchDirectoryBounded(
                rootDir = dir,
                query = searchQuery.trim(),
                showHidden = showHidden,
                ensureActive = { context.ensureActive() }
            )
        }

        val filtered = rawFiles.asSequence()
            .filter { file -> showHidden || !file.name.startsWith(".") }
            .map { file ->
                val item = file.toFileItem(computeChildCount = false)
                val cachedCount = if (item.isDirectory) cachedChildCounts[item.path] else null
                if (cachedCount != null) item.copy(childCount = cachedCount) else item
            }
            .filter { item ->
                categoryFilter == null || item.isDirectory || item.category == categoryFilter
            }
            .toList()

        val comparator = comparatorFor(sortOption)

        ListingResult.Success(filtered.sortedWith(comparator))
    }

    // ------------------------------------------------------------------
    // SHIZUKU (optional): Android/data + Android/obb
    // ------------------------------------------------------------------

    private fun shizukuEntryToItem(parentPath: String, e: ShizukuFs.Entry, cachedChildCounts: Map<String, Int> = emptyMap()): FileItem {
        val path = parentPath.trimEnd('/') + "/" + e.name
        val ext = if (e.isDirectory) "" else e.name.substringAfterLast('.', "").lowercase()
        return FileItem(
            path = path,
            name = e.name,
            isDirectory = e.isDirectory,
            sizeBytes = if (e.isDirectory) 0L else e.size,
            lastModified = e.lastModified,
            extension = ext,
            category = if (e.isDirectory) FileCategory.FOLDER else categorizeExtension(ext, e.size),
            childCount = if (e.isDirectory) cachedChildCounts[path] ?: -1 else -1,
            permissions = if (e.isDirectory) "drwx------" else "-rw-------",
            isFavorite = favoritesSet.contains(path)
        )
    }

    private fun listViaShizuku(
        dirPath: String,
        sortOption: SortOption,
        searchQuery: String,
        showHidden: Boolean,
        categoryFilter: FileCategory?,
        cachedChildCounts: Map<String, Int>
    ): ListingResult {
        val entries = ShizukuFs.list(dirPath)
            ?: return ListingResult.Unreadable(
                reason = "Shizuku could not read this folder.",
                isAndroidRestricted = true
            )
        val query = searchQuery.trim()
        val items = entries.asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) } // this folder only
            .map { shizukuEntryToItem(dirPath, it, cachedChildCounts) }
            .filter { categoryFilter == null || it.isDirectory || it.category == categoryFilter }
            .toList()
        return ListingResult.Success(items.sortedWith(comparatorFor(sortOption)))
    }

    /** Next free "name", "name_1.ext", ... inside a protected folder (checked through Shizuku). */
    private fun uniqueNameViaShizuku(parentPath: String, name: String): String {
        val parent = parentPath.trimEnd('/')
        var candidate = "$parent/$name"
        if (!ShizukuFs.exists(candidate)) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (ShizukuFs.exists(candidate) && counter < 10_000) {
            candidate = "$parent/${base}_$counter$ext"
            counter++
        }
        return candidate
    }

    private fun shizukuFileItem(path: String): FileItem {
        val file = File(path)
        val parent = file.parent ?: error("Parent folder missing.")
        val entry = ShizukuFs.list(parent)?.firstOrNull { it.name == file.name }
            ?: error("Item not found.")
        return shizukuEntryToItem(parent, entry)
    }

    /**
     * Copy/move where the source or the target is inside Android/data|obb.
     * The Shizuku service does the staged, verified copy; this function does the bookkeeping.
     * Limits: Replace is not offered inside protected folders (use Keep both), undo is off,
     * progress is reported per item.
     */
    private suspend fun transferViaShizuku(
        sourcePaths: List<String>,
        targetDirPath: String,
        actionMode: DropActionMode,
        callbacks: OperationCallbacks
    ): Result<TransferBatchResult> {
        val ctx = currentCoroutineContext()
        val targetDir = targetDirPath.trimEnd('/')
        val results = mutableListOf<ItemTransferResult>()
        val movedPairs = mutableListOf<Pair<String, String>>()
        val itemNames = mutableListOf<String>()
        var totalBytes = 0L
        var primarySourceParent = ""

        for (srcPath in sourcePaths.distinct()) {
            ctx.ensureActive()
            val srcFile = File(srcPath)
            val name = srcFile.name
            if (primarySourceParent.isEmpty()) primarySourceParent = srcFile.parentFile?.name ?: "Storage"

            fun report(status: ItemTransferStatus, reason: String? = null, dest: String? = null) {
                results.add(ItemTransferResult(srcPath, dest, name, status, reason))
            }

            if (!ShizukuFs.exists(srcPath)) { report(ItemTransferStatus.FAILED, "Source no longer exists"); continue }
            if (targetDir == srcPath.trimEnd('/') || targetDir.startsWith(srcPath.trimEnd('/') + "/")) {
                report(ItemTransferStatus.SKIPPED, "Cannot ${actionMode.name.lowercase()} into itself"); continue
            }
            if (actionMode == DropActionMode.MOVE && srcFile.parent?.trimEnd('/') == targetDir) {
                report(ItemTransferStatus.SKIPPED, "Already in folder"); continue
            }

            var dest = "$targetDir/$name"
            if (ShizukuFs.exists(dest)) {
                when (callbacks.conflictResolver?.invoke(srcFile, File(dest)) ?: ConflictResolution.KEEP_BOTH) {
                    ConflictResolution.SKIP -> { report(ItemTransferStatus.SKIPPED, "Skipped (already exists)"); continue }
                    ConflictResolution.REPLACE -> {
                        report(ItemTransferStatus.FAILED, "Replace is not supported inside protected folders. Use Keep both.")
                        continue
                    }
                    ConflictResolution.KEEP_BOTH -> dest = uniqueNameViaShizuku(targetDir, name)
                }
            }

            val bytes = ShizukuFs.sizeOf(srcPath).coerceAtLeast(0L)
            val srcProtected = ShizukuFs.isRestrictedPath(srcPath)
            val code = if (actionMode == DropActionMode.MOVE && srcProtected) {
                ShizukuFs.move(srcPath, dest)
            } else {
                ShizukuFs.copy(srcPath, dest)
            }
            if (code != ShizukuFs.CODE_OK && code != 6) {
                report(ItemTransferStatus.FAILED, ShizukuFs.describe(code)); continue
            }
            if (code == 6) {
                report(ItemTransferStatus.FAILED, "Copied to ${File(dest).name}, but could not remove source."); continue
            }
            // Source in normal storage: only the app may delete it, and only after the verified copy.
            if (actionMode == DropActionMode.MOVE && !srcProtected && !deleteMovedSource(srcFile)) {
                report(ItemTransferStatus.FAILED, "Copied to ${File(dest).name}, but could not remove source."); continue
            }
            callbacks.onProgress?.invoke(name, bytes, 1)
            movedPairs.add(srcPath to dest)
            itemNames.add(name)
            totalBytes += bytes
            report(ItemTransferStatus.DONE, dest = dest)
        }

        if (results.isEmpty()) return Result.failure(IllegalStateException("No items selected for transfer."))
        val record = if (movedPairs.isNotEmpty()) {
            TransferRecord(
                id = UUID.randomUUID().toString(),
                actionMode = actionMode,
                itemNames = itemNames,
                sourceDir = primarySourceParent,
                targetDir = File(targetDir).name,
                movedPairs = movedPairs,
                totalBytes = totalBytes,
                canUndo = false // undo would need Shizuku on both sides; keep it honest
            )
        } else null
        return Result.success(
            TransferBatchResult(record = record, results = results, summaryMessage = formatTransferSummary(actionMode, results))
        )
    }

    /** Protected-folder delete = move into this volume's Recycle Bin (same layout as normal items). */
    private fun moveToTrashViaShizuku(path: String): Boolean {
        val src = File(path)
        if (!ShizukuFs.exists(path)) return false
        val parent = src.parent ?: return false
        val isDir = ShizukuFs.list(parent)?.firstOrNull { it.name == src.name }?.isDirectory ?: false
        val entryDir = File(trashRootForPath(src), UUID.randomUUID().toString())
        if (!entryDir.mkdirs()) return false
        val trashed = File(entryDir, src.name)
        return try {
            writeMetaAtomically(entryDir, path, System.currentTimeMillis(), isDir)
            val code = ShizukuFs.move(path, trashed.absolutePath)
            // 0 = moved. 6 = the trash copy is complete but some source files remain: keep the entry.
            if (code == ShizukuFs.CODE_OK || code == 6) {
                true
            } else {
                if (!trashed.exists()) entryDir.deleteRecursively()
                false
            }
        } catch (t: Throwable) {
            if (!trashed.exists()) entryDir.deleteRecursively()
            false
        }
    }

    private fun comparatorFor(sortOption: SortOption): Comparator<FileItem> = when (sortOption) {
        SortOption.NAME_ASC -> compareBy<FileItem> { !it.isDirectory }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortOption.NAME_DESC -> compareBy<FileItem> { !it.isDirectory }
            .thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortOption.SIZE_DESC -> compareBy<FileItem> { !it.isDirectory }
            .thenByDescending { if (it.isDirectory) it.childCount.toLong() else it.sizeBytes }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortOption.DATE_DESC -> compareBy<FileItem> { !it.isDirectory }
            .thenByDescending { it.lastModified }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortOption.TYPE -> compareBy<FileItem> { !it.isDirectory }
            .thenBy { it.category.ordinal }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    }

    /**
     * "Everywhere" category view: ALL files of one category (Photo, Video, Audio, ZIP...) from
     * internal storage and SD card as one flat list, no folders.
     * MediaStore is used first (instant, no folder walk); a bounded walk is only the fallback.
     */
    suspend fun listCategoryEverywhere(
        category: FileCategory,
        sortOption: SortOption,
        searchQuery: String,
        showHidden: Boolean
    ): ListingResult = withContext(Dispatchers.IO) {
        if (category == FileCategory.FOLDER) return@withContext ListingResult.Success(emptyList())
        val ctx = currentCoroutineContext()
        val query = searchQuery.trim()
        val seen = HashSet<String>()
        val found = ArrayList<FileItem>()

        fun consider(file: File) {
            if (found.size >= MAX_CATEGORY_RESULTS) return
            val path = file.absolutePath
            if (!file.isFile || isExcludedFromCategoryScan(path, showHidden)) return
            if (query.isNotEmpty() && !file.name.contains(query, ignoreCase = true)) return
            if (categorizeFile(file) != category) return
            val canonical = runCatching { file.canonicalPath }.getOrDefault(path)
            if (!seen.add(canonical)) return
            found.add(file.toFileItem())
        }

        val exts = categoryExtensions(category)
        var mediaStoreWorked = false
        if (exts.isNotEmpty()) {
            val nameColumn = MediaStore.Files.FileColumns.DISPLAY_NAME
            val selection = exts.joinToString(" OR ") { "$nameColumn LIKE ?" }
            val args = exts.map { "%.$it" }.toTypedArray()
            mediaStoreWorked = try {
                @Suppress("DEPRECATION")
                val dataColumn = MediaStore.Files.FileColumns.DATA
                context.contentResolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(dataColumn),
                    selection,
                    args,
                    null
                )?.use { cursor ->
                    val idx = cursor.getColumnIndexOrThrow(dataColumn)
                    while (cursor.moveToNext()) {
                        ctx.ensureActive()
                        val path = cursor.getString(idx) ?: continue
                        consider(File(path))
                    }
                    true
                } ?: false
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                false
            }
        }

        if (!mediaStoreWorked) {
            // Fallback: depth- and time-bounded walk over the real storage volumes only.
            val roots = buildList {
                Environment.getExternalStorageDirectory()?.let { add(it) }
                removableVolumes().forEach { add(it.second) }
            }
            val deadline = System.currentTimeMillis() + CATEGORY_WALK_MAX_MS
            val queue = ArrayDeque<Pair<File, Int>>()
            roots.forEach { queue.addLast(it to 0) }
            while (queue.isNotEmpty() && System.currentTimeMillis() < deadline && found.size < MAX_CATEGORY_RESULTS) {
                ctx.ensureActive()
                val (dir, depth) = queue.removeFirst()
                if (isExcludedFromCategoryScan(dir.absolutePath, showHidden)) continue
                val children = try { dir.listFiles() } catch (_: SecurityException) { null } ?: continue
                for (child in children) {
                    if (isSymlink(child)) continue
                    if (child.isDirectory) {
                        if (depth < CATEGORY_WALK_MAX_DEPTH) queue.addLast(child to depth + 1)
                    } else {
                        consider(child)
                    }
                }
            }
        }

        ListingResult.Success(found.sortedWith(comparatorFor(sortOption)))
    }

    /** Hidden folders, other apps' private dirs and our own Recycle Bin never show up in category views. */
    private fun isExcludedFromCategoryScan(path: String, showHidden: Boolean): Boolean {
        if (path.contains("/Android/data") || path.contains("/Android/obb") || path.contains(TRASH_DIR_NAME)) return true
        if (!showHidden && path.split('/').any { it.startsWith(".") && it.length > 1 }) return true
        return false
    }

    private fun searchDirectoryBounded(
        rootDir: File,
        query: String,
        showHidden: Boolean,
        ensureActive: () -> Unit
    ): List<File> {
        val matches = mutableListOf<File>()
        val deadline = System.currentTimeMillis() + MAX_SEARCH_DURATION_MS
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.addLast(rootDir to 0)

        while (queue.isNotEmpty()) {
            ensureActive()
            if (matches.size >= MAX_SEARCH_RESULTS || System.currentTimeMillis() > deadline) break
            val (current, depth) = queue.removeFirst()
            val children = try {
                current.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue

            for (child in children) {
                ensureActive()
                if (!showHidden && child.name.startsWith(".")) continue
                if (child.name.contains(query, ignoreCase = true)) {
                    matches.add(child)
                    if (matches.size >= MAX_SEARCH_RESULTS) break
                }
                if (child.isDirectory && !isSymlink(child) && depth + 1 < MAX_SEARCH_DEPTH) {
                    queue.addLast(child to (depth + 1))
                }
            }
        }
        return matches
    }

    suspend fun countDirectChildren(dirPath: String): Int = withContext(Dispatchers.IO) {
        if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(dirPath)) {
            return@withContext ShizukuFs.list(dirPath)?.size ?: -1
        }
        try {
            File(dirPath).listFiles()?.size ?: -1
        } catch (_: SecurityException) {
            -1
        }
    }

    suspend fun listSafTreeChildren(
        treeUriString: String,
        sortOption: SortOption,
        showHidden: Boolean,
        categoryFilter: FileCategory? = null
    ): ListingResult = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val items = mutableListOf<FileItem>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    if (!showHidden && name.startsWith(".")) continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val childDocId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else name
                    val size = if (!isDir && sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val category = if (isDir) FileCategory.FOLDER else categorizeExtension(File(name).extension)
                    if (categoryFilter != null && !isDir && category != categoryFilter) continue

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId).toString()
                    items.add(
                        FileItem(
                            path = docUri,
                            name = name,
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModified = modified,
                            extension = if (isDir) "" else File(name).extension.lowercase(),
                            category = category,
                            childCount = -1,
                            permissions = "r--r--r--"
                        )
                    )
                }
            }
            val sorted = when (sortOption) {
                SortOption.NAME_ASC -> items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                SortOption.NAME_DESC -> items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.name })
                SortOption.SIZE_DESC -> items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenByDescending { it.sizeBytes })
                SortOption.DATE_DESC -> items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenByDescending { it.lastModified })
                SortOption.TYPE -> items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenBy { it.category.ordinal })
            }
            ListingResult.Success(sorted)
        }.getOrElse { err ->
            ListingResult.Unreadable(
                reason = err.message ?: "Unable to read granted folder.",
                isAndroidRestricted = true
            )
        }
    }

    fun buildBreadcrumbs(currentPath: String, rootPath: String, rootTitle: String): List<BreadcrumbSegment> {
        val segments = mutableListOf<BreadcrumbSegment>()
        val cleanRoot = runCatching { File(rootPath).canonicalPath }.getOrDefault(rootPath)
        val cleanCurrent = runCatching { File(currentPath).canonicalPath }.getOrDefault(currentPath)

        segments.add(BreadcrumbSegment(name = rootTitle, path = cleanRoot))

        if (cleanCurrent.startsWith(cleanRoot) && cleanCurrent.length > cleanRoot.length) {
            val relative = cleanCurrent.substring(cleanRoot.length).trimStart(File.separatorChar)
            var accumulator = cleanRoot
            relative.split(File.separatorChar).filter { it.isNotEmpty() }.forEach { part ->
                accumulator = "$accumulator${File.separator}$part"
                segments.add(BreadcrumbSegment(name = part, path = accumulator))
            }
        }
        return segments
    }

    fun getStorageSpace(path: String): Pair<Long, Long> {
        fun statOf(p: String): Pair<Long, Long>? = try {
            val stat = StatFs(File(p).absolutePath)
            Pair(stat.availableBytes, stat.totalBytes)
        } catch (_: Exception) {
            null
        }
        // Protected folders cannot be stat-ed by the app: use the volume root instead.
        return statOf(path)
            ?: path.substringBefore("/Android/", "").takeIf { it.isNotEmpty() }?.let(::statOf)
            ?: Pair(0L, 0L)
    }

    suspend fun computePathsWorkEstimate(paths: List<String>): Pair<Long, Int> = withContext(Dispatchers.IO) {
        var totalBytes = 0L
        var fileCount = 0
        for (p in paths) {
            val f = File(p)
            if (!f.exists() || isSymlink(f)) continue
            if (f.isFile) {
                totalBytes += f.length()
                fileCount++
            } else {
                val stack = ArrayDeque<File>()
                stack.addLast(f)
                while (stack.isNotEmpty()) {
                    val dir = stack.removeLast()
                    val children = dir.listFiles() ?: continue
                    for (child in children) {
                        if (isSymlink(child)) continue
                        if (child.isDirectory) {
                            stack.addLast(child)
                        } else {
                            totalBytes += child.length()
                            fileCount++
                        }
                    }
                }
            }
        }
        totalBytes to fileCount
    }

    suspend fun computeZipWorkEstimate(zipPath: String): Pair<Long, Int> = withContext(Dispatchers.IO) {
        runCatching {
            ZipFile(File(zipPath)).use { zip ->
                var totalBytes = 0L
                var count = 0
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (!e.isDirectory) {
                        count++
                        if (e.size > 0L) totalBytes += e.size
                    }
                }
                totalBytes to count
            }
        }.getOrDefault(0L to 0)
    }

    suspend fun transferItems(
        sourcePaths: List<String>,
        targetDirPath: String,
        actionMode: DropActionMode,
        callbacks: OperationCallbacks = OperationCallbacks()
    ): Result<TransferBatchResult> = withContext(Dispatchers.IO) {
        if (ShizukuFs.isReady &&
            (ShizukuFs.isRestrictedPath(targetDirPath) || sourcePaths.any { ShizukuFs.isRestrictedPath(it) })
        ) {
            return@withContext transferViaShizuku(sourcePaths, targetDirPath, actionMode, callbacks)
        }
        try {
            val targetDir = File(targetDirPath)
            require(targetDir.exists() && targetDir.isDirectory) {
                "Target folder does not exist."
            }
            val targetCanonical = targetDir.canonicalPath

            // Phase 1: Validate every item up front before modifying anything on disk.
            val validatedSources = mutableListOf<File>()
            val results = mutableListOf<ItemTransferResult>()

            for (srcPath in sourcePaths.distinct()) {
                currentCoroutineContext().ensureActive()
                val srcFile = File(srcPath)
                if (!srcFile.exists()) {
                    results.add(
                        ItemTransferResult(
                            sourcePath = srcPath,
                            destinationPath = null,
                            itemName = srcFile.name.ifBlank { srcPath },
                            status = ItemTransferStatus.FAILED,
                            reason = "Source no longer exists"
                        )
                    )
                    continue
                }
                if (isSymlink(srcFile) && srcFile.isDirectory) {
                    results.add(
                        ItemTransferResult(
                            sourcePath = srcFile.absolutePath,
                            destinationPath = null,
                            itemName = srcFile.name,
                            status = ItemTransferStatus.SKIPPED,
                            reason = "Directory symlinks are skipped"
                        )
                    )
                    continue
                }
                val srcCanonical = srcFile.canonicalPath
                val srcPrefix = canonicalPrefix(srcCanonical)
                if (srcCanonical == targetCanonical || targetCanonical.startsWith(srcPrefix)) {
                    results.add(
                        ItemTransferResult(
                            sourcePath = srcFile.absolutePath,
                            destinationPath = null,
                            itemName = srcFile.name,
                            status = ItemTransferStatus.SKIPPED,
                            reason = "Cannot ${actionMode.name.lowercase()} into itself"
                        )
                    )
                    continue
                }
                if (actionMode == DropActionMode.MOVE && isProtectedOrTrashPath(srcFile)) {
                    results.add(
                        ItemTransferResult(
                            sourcePath = srcFile.absolutePath,
                            destinationPath = null,
                            itemName = srcFile.name.ifBlank { srcPath },
                            status = ItemTransferStatus.SKIPPED,
                            reason = "Protected folder or Recycle Bin cannot be moved"
                        )
                    )
                    continue
                }
                if (actionMode == DropActionMode.MOVE && srcFile.parentFile?.canonicalPath == targetCanonical) {
                    results.add(
                        ItemTransferResult(
                            sourcePath = srcFile.absolutePath,
                            destinationPath = null,
                            itemName = srcFile.name,
                            status = ItemTransferStatus.SKIPPED,
                            reason = "Already in folder"
                        )
                    )
                    continue
                }
                validatedSources.add(srcFile)
            }

            // Remember old media paths of MOVE sources: after the move they must leave the media index.
            val preScanSources: List<String> = if (actionMode == DropActionMode.MOVE) {
                validatedSources.flatMap { expandForScan(it) }
            } else emptyList()

            // Phase 2: Execute each validated item safely; failures never corrupt source or partial dest.
            val movedPairs = mutableListOf<Pair<String, String>>()
            val transferredMetas = mutableListOf<TransferredItemMeta>()
            val itemNames = mutableListOf<String>()
            var totalBytes = 0L
            var primarySourceParent = ""

            try {
                for (srcFile in validatedSources) {
                    currentCoroutineContext().ensureActive()
                    if (primarySourceParent.isEmpty()) {
                        primarySourceParent = srcFile.parentFile?.name ?: "Storage"
                    }

                    val directCandidate = File(targetDir, srcFile.name)
                    var replaceExisting = false
                    val destinationFile: File = if (directCandidate.exists()) {
                        val resolution = callbacks.conflictResolver?.invoke(srcFile, directCandidate)
                            ?: ConflictResolution.KEEP_BOTH
                        when (resolution) {
                            ConflictResolution.SKIP -> {
                                results.add(
                                    ItemTransferResult(
                                        sourcePath = srcFile.absolutePath,
                                        destinationPath = null,
                                        itemName = srcFile.name,
                                        status = ItemTransferStatus.SKIPPED,
                                        reason = "Skipped (already exists)"
                                    )
                                )
                                continue
                            }
                            ConflictResolution.REPLACE -> {
                                if (srcFile.canonicalPath == directCandidate.canonicalPath) {
                                    results.add(
                                        ItemTransferResult(
                                            sourcePath = srcFile.absolutePath,
                                            destinationPath = null,
                                            itemName = srcFile.name,
                                            status = ItemTransferStatus.SKIPPED,
                                            reason = "Source and destination are identical"
                                        )
                                    )
                                    continue
                                }
                                replaceExisting = true
                                directCandidate
                            }
                            ConflictResolution.KEEP_BOTH -> resolveDestinationFile(targetDir, srcFile.name)
                        }
                    } else {
                        directCandidate
                    }

                    try {
                        val itemBytes = computeSizeRecursively(srcFile)
                        val sameVol = isSameVolume(srcFile, targetDir)
                        val copiedSnapshots = mutableListOf<CopiedFileSnapshot>()

                        if (actionMode == DropActionMode.MOVE && sameVol && !replaceExisting) {
                            check(!destinationFile.exists()) { "Destination already exists." }
                            if (srcFile.renameTo(destinationFile)) {
                                callbacks.onProgress?.invoke(
                                    srcFile.name,
                                    itemBytes,
                                    if (srcFile.isDirectory) countFilesIn(destinationFile) else 1
                                )
                            } else {
                                copySafelyViaPart(
                                    src = srcFile,
                                    finalDest = destinationFile,
                                    snapshots = copiedSnapshots,
                                    replaceExisting = false,
                                    callbacks = callbacks,
                                    verifyLarge = true
                                )
                                if (!deleteMovedSource(srcFile)) {
                                    throw IllegalStateException(
                                        "Copied to ${destinationFile.name}, but could not remove source."
                                    )
                                }
                            }
                        } else {
                            copySafelyViaPart(
                                src = srcFile,
                                finalDest = destinationFile,
                                snapshots = copiedSnapshots,
                                replaceExisting = replaceExisting,
                                callbacks = callbacks,
                                verifyLarge = actionMode == DropActionMode.MOVE
                            )
                            if (actionMode == DropActionMode.MOVE) {
                                if (!deleteMovedSource(srcFile)) {
                                    throw IllegalStateException(
                                        "Copied to ${destinationFile.name}, but could not remove source."
                                    )
                                }
                            }
                        }

                        val meta = TransferredItemMeta(
                            sourcePath = srcFile.absolutePath,
                            destinationPath = destinationFile.absolutePath,
                            sizeBytes = if (destinationFile.isDirectory) itemBytes else destinationFile.length(),
                            lastModified = destinationFile.lastModified(),
                            isDirectory = destinationFile.isDirectory,
                            childFileSnapshots = copiedSnapshots
                        )
                        movedPairs.add(srcFile.absolutePath to destinationFile.absolutePath)
                        transferredMetas.add(meta)
                        itemNames.add(srcFile.name)
                        totalBytes += itemBytes
                        results.add(
                            ItemTransferResult(
                                sourcePath = srcFile.absolutePath,
                                destinationPath = destinationFile.absolutePath,
                                itemName = srcFile.name,
                                status = ItemTransferStatus.DONE
                            )
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        results.add(
                            ItemTransferResult(
                                sourcePath = srcFile.absolutePath,
                                destinationPath = null,
                                itemName = srcFile.name,
                                status = ItemTransferStatus.FAILED,
                                reason = err.message ?: "Transfer failed"
                            )
                        )
                    }
                }
            } catch (ce: CancellationException) {
                if (movedPairs.isNotEmpty()) {
                    val partialRecord = TransferRecord(
                        id = UUID.randomUUID().toString(),
                        actionMode = actionMode,
                        itemNames = itemNames,
                        sourceDir = primarySourceParent,
                        targetDir = targetDir.name,
                        movedPairs = movedPairs,
                        totalBytes = totalBytes,
                        canUndo = true,
                        transferredItems = transferredMetas
                    )
                    callbacks.onCancelledWithPartialBatch?.invoke(
                        TransferBatchResult(
                            record = partialRecord,
                            results = results,
                            summaryMessage = "Cancelled (${movedPairs.size} completed before cancel)"
                        )
                    )
                }
                throw ce
            }

            val record = if (movedPairs.isNotEmpty()) {
                TransferRecord(
                    id = UUID.randomUUID().toString(),
                    actionMode = actionMode,
                    itemNames = itemNames,
                    sourceDir = primarySourceParent,
                    targetDir = targetDir.name,
                    movedPairs = movedPairs,
                    totalBytes = totalBytes,
                    canUndo = true,
                    transferredItems = transferredMetas
                )
            } else {
                null
            }

            notifyMediaChanged(
                preScanSources + results
                    .filter { it.status == ItemTransferStatus.DONE }
                    .mapNotNull { it.destinationPath }
                    .flatMap { expandForScan(File(it)) }
            )

            val summary = formatTransferSummary(actionMode, results)
            if (record == null && results.isEmpty()) {
                throw IllegalStateException("No items selected for transfer.")
            }

            Result.success(
                TransferBatchResult(
                    record = record,
                    results = results,
                    summaryMessage = summary
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun formatTransferSummary(
        actionMode: DropActionMode,
        results: List<ItemTransferResult>
    ): String {
        val verb = actionMode.verb.lowercase()
        val done = results.count { it.status == ItemTransferStatus.DONE }
        val skipped = results.filter { it.status == ItemTransferStatus.SKIPPED }
        val failed = results.filter { it.status == ItemTransferStatus.FAILED }

        val parts = mutableListOf<String>()
        if (done > 0) parts.add("$done $verb")
        if (skipped.isNotEmpty()) {
            val reasons = skipped.mapNotNull { it.reason }.distinct()
            val detail = if (reasons.size == 1) " (${reasons.first().lowercase()})" else ""
            parts.add("${skipped.size} skipped$detail")
        }
        if (failed.isNotEmpty()) {
            val reasons = failed.mapNotNull { it.reason }.distinct()
            val detail = if (reasons.size == 1) " (${reasons.first()})" else ""
            parts.add("${failed.size} failed$detail")
        }
        return if (parts.isEmpty()) "Nothing transferred" else parts.joinToString(", ")
    }

    suspend fun undoTransfer(record: TransferRecord): Result<String> = withContext(Dispatchers.IO) {
        val before = record.movedPairs.flatMap { listOf(it.first) + expandForScan(File(it.second)) }
        val actualRestoredPaths = mutableListOf<String>()
        val result = undoTransferInternal(record, actualRestoredPaths)
        val after = actualRestoredPaths.flatMap { expandForScan(File(it)) } +
            record.movedPairs.flatMap { expandForScan(File(it.first)) }
        notifyMediaChanged(before + after)
        result
    }

    private suspend fun undoTransferInternal(
        record: TransferRecord,
        actualRestoredPaths: MutableList<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (record.actionMode) {
                DropActionMode.MOVE -> {
                    var restoredCount = 0
                    var renamedCount = 0
                    var missingCount = 0
                    val failures = mutableListOf<String>()

                    for ((originalPath, currentPath) in record.movedPairs) {
                        val movedFile = File(currentPath)
                        val originalFile = File(originalPath)
                        if (!movedFile.exists()) {
                            missingCount++
                            continue
                        }
                        val parent = originalFile.parentFile
                        if (parent == null || (!parent.exists() && !parent.mkdirs())) {
                            failures.add(movedFile.name)
                            continue
                        }
                        val restoreTarget = if (originalFile.exists()) {
                            renamedCount++
                            resolveRestoredFile(parent, originalFile.name, movedFile.isDirectory)
                        } else {
                            originalFile
                        }
                        val movedBack = runCatching {
                            moveItemSafely(movedFile, restoreTarget)
                        }
                        if (movedBack.isSuccess) {
                            actualRestoredPaths.add(restoreTarget.absolutePath)
                            restoredCount++
                        } else {
                            failures.add(movedFile.name)
                        }
                    }

                    val parts = mutableListOf<String>()
                    if (restoredCount > 0) parts.add("Restored $restoredCount item(s) to ${record.sourceDir}")
                    if (renamedCount > 0) parts.add("$renamedCount restored with '(restored)' because original name was taken")
                    if (missingCount > 0) parts.add("$missingCount missing")
                    if (failures.isNotEmpty()) parts.add("${failures.size} failed")
                    if (parts.isEmpty()) "Nothing to undo" else parts.joinToString("; ")
                }

                DropActionMode.COPY -> {
                    var removedCount = 0
                    var keptModifiedCount = 0
                    var missingCount = 0
                    val failures = mutableListOf<String>()

                    val metas = if (record.transferredItems.isNotEmpty()) {
                        record.transferredItems
                    } else {
                        record.movedPairs.map { (_, dst) ->
                            val f = File(dst)
                            TransferredItemMeta(
                                sourcePath = "",
                                destinationPath = dst,
                                sizeBytes = if (f.exists() && f.isFile) f.length() else -1L,
                                lastModified = if (f.exists()) f.lastModified() else -1L,
                                isDirectory = f.isDirectory
                            )
                        }
                    }

                    for (meta in metas) {
                        val copiedFile = File(meta.destinationPath)
                        if (!copiedFile.exists()) {
                            missingCount++
                            continue
                        }
                        if (isCopiedItemUnchanged(copiedFile, meta)) {
                            if (deleteRecursivelyChecked(copiedFile)) {
                                removedCount++
                            } else {
                                failures.add(copiedFile.name)
                            }
                        } else {
                            keptModifiedCount++
                        }
                    }

                    val parts = mutableListOf<String>()
                    if (removedCount > 0) parts.add("Removed $removedCount copied item(s)")
                    if (keptModifiedCount > 0) parts.add("kept $keptModifiedCount modified item(s)")
                    if (missingCount > 0) parts.add("$missingCount already gone")
                    if (failures.isNotEmpty()) parts.add("${failures.size} failed to delete")
                    if (parts.isEmpty()) "Nothing to undo" else parts.joinToString(", ")
                }
            }
        }
    }

    private fun isCopiedItemUnchanged(copiedFile: File, meta: TransferredItemMeta): Boolean {
        if (!meta.isDirectory) {
            return copiedFile.isFile &&
                copiedFile.length() == meta.sizeBytes &&
                copiedFile.lastModified() == meta.lastModified
        }
        if (!copiedFile.isDirectory) return false
        val expectedMap = meta.childFileSnapshots.associateBy { it.relativePath }
        val actualFiles = mutableListOf<Pair<String, File>>()
        val rootPath = copiedFile.canonicalPath
        val prefix = canonicalPrefix(rootPath)
        copiedFile.walkTopDown().forEach { entry ->
            if (entry.isFile) {
                val rel = entry.canonicalPath.removePrefix(prefix).replace(File.separatorChar, '/')
                actualFiles.add(rel to entry)
            }
        }
        if (actualFiles.size != expectedMap.size) return false
        return actualFiles.all { (rel, file) ->
            val snap = expectedMap[rel] ?: return@all false
            file.length() == snap.sizeBytes && file.lastModified() == snap.lastModified
        }
    }

    suspend fun createFolder(parentPath: String, folderName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val validated = validateFileName(folderName.trim())
                if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(parentPath)) {
                    val targetPath = uniqueNameViaShizuku(parentPath, validated)
                    val code = ShizukuFs.mkdirs(targetPath)
                    check(code == ShizukuFs.CODE_OK) { "Could not create folder: ${ShizukuFs.describe(code)}" }
                    return@runCatching shizukuFileItem(targetPath)
                }
                val target = resolveDestinationFile(File(parentPath), validated)
                if (!target.mkdirs()) {
                    throw IllegalStateException("Could not create folder '$validated'.")
                }
                target.toFileItem()
            }
        }

    suspend fun createFile(parentPath: String, fileName: String, content: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val validated = validateFileName(fileName.trim())
                val target = resolveDestinationFile(File(parentPath), validated)
                val partFile = uniquePartFile(File(parentPath), target.name)
                try {
                    partFile.writeText(content)
                    check(partFile.renameTo(target)) { "Could not finalize file '$validated'." }
                } catch (t: Throwable) {
                    partFile.delete()
                    throw t
                }
                notifyMediaChanged(listOf(target.absolutePath))
                target.toFileItem()
            }
        }

    suspend fun renameItem(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(path)) {
                    val validatedName = validateFileName(newName)
                    val code = ShizukuFs.rename(path, validatedName)
                    check(code == ShizukuFs.CODE_OK) { "Rename failed: ${ShizukuFs.describe(code)}" }
                    return@runCatching shizukuFileItem(File(File(path).parentFile, validatedName).absolutePath)
                }
                val src = File(path)
                require(src.exists()) { "Item not found." }
                val parent = src.parentFile ?: error("Parent folder missing.")
                val validated = validateFileName(newName)
                if (src.name == validated) return@runCatching src.toFileItem()

                val target = File(parent, validated)
                val oldScanPaths = expandForScan(src)
                val isCaseOnlyRename = src.name.equals(validated, ignoreCase = true)

                if (isCaseOnlyRename) {
                    // Check exact sibling names so another differently-cased file isn't clobbered.
                    val exactCollision = parent.list()?.any { it == validated } == true
                    require(!exactCollision) { "An item named '$validated' already exists here." }

                    val tempFile = uniquePartFile(parent, ".rename_${UUID.randomUUID()}")
                    if (!src.renameTo(tempFile)) {
                        throw IllegalStateException("Failed to start rename for '${src.name}'.")
                    }
                    if (!tempFile.renameTo(target)) {
                        tempFile.renameTo(src)
                        throw IllegalStateException("Failed to rename '${src.name}' to '$validated'.")
                    }
                } else {
                    require(!target.exists()) { "An item named '$validated' already exists here." }
                    if (!src.renameTo(target)) {
                        throw IllegalStateException("Failed to rename '${src.name}'.")
                    }
                }
                notifyMediaChanged(oldScanPaths + expandForScan(target))
                target.toFileItem()
            }
        }

    // ------------------------------------------------------------------
    // RECYCLE BIN (per-volume hidden .dualfiles_trash, UUID entries, atomic .meta before move)
    // Layout: <volume>/.dualfiles_trash/<uuid>/<item>  +  <uuid>/.meta
    // .meta: line 1 = original absolute path, line 2 = deletedAt epoch ms, line 3 = FILE | DIR
    // ------------------------------------------------------------------
    private fun ensureNoMediaMarker(trashDir: File): File {
        if (!trashDir.exists()) trashDir.mkdirs()
        runCatching {
            val noMedia = File(trashDir, ".nomedia")
            if (!noMedia.exists()) noMedia.createNewFile()
        }
        return trashDir
    }

    private fun isProtectedOrTrashPath(file: File): Boolean {
        val rawNorm = normalizeStoragePath(file.absolutePath)
        if (rawNorm == "/" || rawNorm == "/storage" || rawNorm == "/storage/emulated") return true
        val canonical = runCatching { normalizeStoragePath(file.canonicalPath) }.getOrDefault(rawNorm)
        if (canonical == "/" || canonical == "/storage" || canonical == "/storage/emulated") return true

        // Never delete/trash a storage volume root or an app-private root directory.
        val protectedRoots = buildSet {
            knownVolumeRoots().forEach { root ->
                add(runCatching { normalizeStoragePath(root.canonicalPath) }.getOrDefault(normalizeStoragePath(root.absolutePath)))
            }
            add(runCatching { normalizeStoragePath(context.filesDir.canonicalPath) }.getOrDefault(normalizeStoragePath(context.filesDir.absolutePath)))
            context.getExternalFilesDir(null)?.let {
                add(runCatching { normalizeStoragePath(it.canonicalPath) }.getOrDefault(normalizeStoragePath(it.absolutePath)))
            }
        }
        if (canonical in protectedRoots) return true

        // Never move/delete the Recycle Bin itself, anything inside it, or any ancestor containing it.
        if (canonical.split('/').any { it == TRASH_DIR_NAME }) return true
        val trashRoots = allTrashRoots().map { root ->
            runCatching { normalizeStoragePath(root.canonicalPath) }.getOrDefault(normalizeStoragePath(root.absolutePath))
        }
        return trashRoots.any { trashCan ->
            canonical == trashCan ||
                isSameOrUnder(canonical, trashCan) ||
                isSameOrUnder(trashCan, canonical)
        }
    }

    private fun defaultTrashRoot(): File =
        ensureNoMediaMarker(File(context.getExternalFilesDir(null) ?: context.filesDir, TRASH_DIR_NAME))

    private fun legacyTrashRoots(): List<File> {
        val candidates = mutableListOf<File>()
        context.getExternalFilesDir(null)?.let { candidates.add(File(it, ".recycle_bin")) }
        candidates.add(File(context.filesDir, ".recycle_bin"))
        return candidates.distinctBy { it.absolutePath }.filter { it.exists() && it.isDirectory }
    }

    private fun knownVolumeRoots(): List<File> {
        val roots = mutableListOf<File>()
        extraVolumeRoots.forEach { if (it.exists()) roots.add(it) }
        removableVolumes().forEach { (_, dir) -> roots.add(dir) }
        Environment.getExternalStorageDirectory()?.let { if (it.exists()) roots.add(it) }
        context.getExternalFilesDirs(null).filterNotNull().forEach { roots.add(it) }
        roots.add(context.filesDir)
        return roots.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
    }

    private fun trashRootForPath(file: File): File {
        val fileCanonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        val matchedRoot = knownVolumeRoots()
            .mapNotNull { root ->
                val rootCan = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
                val prefix = canonicalPrefix(rootCan)
                if (fileCanonical == rootCan || fileCanonical.startsWith(prefix)) {
                    root to rootCan.length
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }
            ?.first

        if (matchedRoot != null) {
            return ensureNoMediaMarker(File(matchedRoot, TRASH_DIR_NAME))
        }
        return defaultTrashRoot()
    }

    private fun allTrashRoots(): List<File> {
        val roots = mutableListOf<File>()
        roots.add(defaultTrashRoot())
        knownVolumeRoots().forEach { vol ->
            val candidate = File(vol, TRASH_DIR_NAME)
            if (candidate.exists() && candidate.isDirectory) roots.add(candidate)
        }
        return roots.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
    }

    private fun writeMetaAtomically(entryDir: File, originalPath: String, deletedAt: Long, isDirectory: Boolean) {
        val typeLabel = if (isDirectory) "DIR" else "FILE"
        val tmpMeta = File(entryDir, "$META_FILE_NAME.tmp")
        val finalMeta = File(entryDir, META_FILE_NAME)
        val payload = "$originalPath\n$deletedAt\n$typeLabel".toByteArray(StandardCharsets.UTF_8)
        FileOutputStream(tmpMeta).use { fos ->
            fos.write(payload)
            fos.fd.sync()
        }
        check(tmpMeta.renameTo(finalMeta)) { "Failed to commit trash metadata." }
    }

    private suspend fun migrateLegacyTrashIfNeeded() {
        for (legacyRoot in legacyTrashRoots()) {
            val legacyEntries = legacyRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
            for (oldDir in legacyEntries) {
                val item = oldDir.listFiles()?.firstOrNull { it.name != META_FILE_NAME && it.name != "$META_FILE_NAME.tmp" }
                if (item == null) {
                    oldDir.deleteRecursively()
                    continue
                }
                val oldMeta = File(oldDir, META_FILE_NAME)
                val lines = if (oldMeta.exists()) oldMeta.readLines(StandardCharsets.UTF_8) else emptyList()
                val originalPath = lines.getOrNull(0) ?: item.absolutePath
                val deletedAt = lines.getOrNull(1)?.toLongOrNull() ?: oldDir.lastModified()
                val targetTrashRoot = trashRootForPath(File(originalPath))
                val newId = UUID.randomUUID().toString()
                val newDir = File(targetTrashRoot, newId).apply { mkdirs() }
                val moved = runCatching {
                    writeMetaAtomically(newDir, originalPath, deletedAt, item.isDirectory)
                    moveItemSafely(item, File(newDir, item.name))
                }.isSuccess
                if (moved) {
                    oldDir.deleteRecursively()
                } else {
                    newDir.deleteRecursively()
                }
            }
            if (legacyRoot.listFiles().isNullOrEmpty()) {
                legacyRoot.delete()
            }
        }
    }

    suspend fun moveToTrash(paths: Collection<String>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                migrateLegacyTrashIfNeeded()
                var moved = 0
                val scanList = mutableListOf<String>()
                for (path in paths) {
                    if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(path)) {
                        if (moveToTrashViaShizuku(path)) moved++
                        continue
                    }
                    val src = File(path)
                    if (!src.exists()) continue
                    if (isProtectedOrTrashPath(src)) {
                        throw SecurityException("Cannot delete protected folder or Recycle Bin: ${src.name}")
                    }
                    scanList.addAll(expandForScan(src))
                    val targetTrashRoot = trashRootForPath(src)
                    val id = UUID.randomUUID().toString()
                    val entryDir = File(targetTrashRoot, id).apply { mkdirs() }
                    val now = System.currentTimeMillis()
                    val isDir = src.isDirectory

                    val succeeded = runCatching {
                        // Write metadata atomically BEFORE moving the item so a crash never strands it.
                        writeMetaAtomically(entryDir, src.absolutePath, now, isDir)
                        moveItemSafely(src, File(entryDir, src.name))
                    }.isSuccess

                    if (succeeded) {
                        moved++
                    } else {
                        // Only discard the trash copy when the source is verified intact.
                        // If the source was partly removed, the trash copy holds the only full data: KEEP it.
                        val trashed = File(entryDir, src.name)
                        val trashedBytes = if (trashed.exists()) computeSizeRecursively(trashed) else -1L
                        val srcIntact = src.exists() && computeSizeRecursively(src) == trashedBytes
                        if (!trashed.exists() || srcIntact) {
                            entryDir.deleteRecursively()
                        }
                    }
                }
                notifyMediaChanged(scanList)
                moved
            }
        }

    suspend fun listTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        migrateLegacyTrashIfNeeded()
        val entries = mutableListOf<TrashEntry>()
        for (root in allTrashRoots()) {
            (root.listFiles() ?: emptyArray())
                .filter { it.isDirectory }
                .forEach { dir ->
                    val item = dir.listFiles()?.firstOrNull {
                        it.name != META_FILE_NAME && it.name != "$META_FILE_NAME.tmp"
                    } ?: return@forEach
                    val meta = File(dir, META_FILE_NAME)
                    val lines = if (meta.exists()) meta.readLines(StandardCharsets.UTF_8) else emptyList()
                    val isDir = when (lines.getOrNull(2)) {
                        "DIR" -> true
                        "FILE" -> false
                        else -> item.isDirectory
                    }
                    entries.add(
                        TrashEntry(
                            id = dir.name,
                            name = item.name,
                            originalPath = lines.getOrNull(0) ?: item.absolutePath,
                            deletedAt = lines.getOrNull(1)?.toLongOrNull() ?: dir.lastModified(),
                            sizeBytes = computeSizeRecursively(item),
                            isDirectory = isDir,
                            trashDirPath = dir.absolutePath
                        )
                    )
                }
        }
        entries.sortedByDescending { it.deletedAt }
    }

    private fun findTrashEntryDir(id: String): File? {
        for (root in allTrashRoots()) {
            val candidate = File(root, id)
            if (candidate.exists() && candidate.isDirectory) return candidate
        }
        return null
    }

    /** Puts the item back where it came from (uses proper file/folder restore naming if occupied). */
    suspend fun restoreFromTrash(id: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            migrateLegacyTrashIfNeeded()
            val dir = findTrashEntryDir(id) ?: error("Item not found in Recycle Bin")
            val item = dir.listFiles()?.firstOrNull {
                it.name != META_FILE_NAME && it.name != "$META_FILE_NAME.tmp"
            } ?: error("Item not found in Recycle Bin")
            val metaFile = File(dir, META_FILE_NAME)
            val lines = metaFile.takeIf { it.exists() }?.readLines(StandardCharsets.UTF_8).orEmpty()
            val originalPath = lines.getOrNull(0) ?: error("Original location unknown")
            validateRestoreTarget(originalPath, dir)
            val isDir = when (lines.getOrNull(2)) {
                "DIR" -> true
                "FILE" -> false
                else -> item.isDirectory
            }
            val original = File(originalPath)
            if (ShizukuFs.isReady && ShizukuFs.isRestrictedPath(originalPath)) {
                // Original lives in Android/data|obb: put it back through Shizuku.
                val parentPath = original.parent ?: error("Original folder missing")
                val destPath = uniqueNameViaShizuku(parentPath, original.name)
                val code = ShizukuFs.move(item.absolutePath, destPath)
                check(code == ShizukuFs.CODE_OK) { "Restore failed: ${ShizukuFs.describe(code)}" }
                dir.deleteRecursively()
                return@runCatching destPath
            }
            val parent = original.parentFile ?: error("Original folder missing")
            if (!parent.exists() && !parent.mkdirs()) {
                error("Could not recreate original folder")
            }

            val dest = resolveRestoredFile(parent, original.name, isDir)
            moveItemSafely(item, dest)
            dir.deleteRecursively()
            notifyMediaChanged(expandForScan(dest))
            dest.absolutePath
        }
    }

    private fun validateRestoreTarget(originalPath: String, entryDir: File) {
        if (originalPath.isBlank() || '\u0000' in originalPath) {
            throw SecurityException("Invalid restore target path.")
        }
        val rawSegments = originalPath.split('/', '\\')
        if (rawSegments.any { it == ".." || it == TRASH_DIR_NAME }) {
            throw SecurityException("Unsafe restore target path.")
        }
        val originalFile = File(originalPath)
        if (!originalFile.isAbsolute) {
            throw SecurityException("Restore path must be absolute.")
        }
        val origCanonical = runCatching { originalFile.canonicalPath }.getOrNull()
            ?: throw SecurityException("Invalid restore target path.")

        val trashRoot = entryDir.parentFile
        val trashVolumeRoot = trashRoot?.parentFile
        val trashRootCan = trashRoot?.let { runCatching { it.canonicalPath }.getOrNull() }
        val defaultTrashCan = runCatching { defaultTrashRoot().canonicalPath }.getOrNull()
        val extraRootsCan = extraVolumeRoots.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
        val trashVolCan = trashVolumeRoot?.let { runCatching { it.canonicalPath }.getOrNull() }

        val appPrivateDirs = listOfNotNull(
            context.dataDir,
            context.filesDir,
            context.cacheDir
        ).mapNotNull { runCatching { it.canonicalPath }.getOrNull() }

        val isExplicitTestRoot = trashVolCan != null && trashVolCan in extraRootsCan
        if (!isExplicitTestRoot && appPrivateDirs.any { isSameOrUnder(origCanonical, it) }) {
            throw SecurityException("Cannot restore trash entry into app-private directory.")
        }

        if (trashRootCan != null && trashRootCan != defaultTrashCan && trashVolCan != null) {
            if (!isSameOrUnder(origCanonical, trashVolCan)) {
                throw SecurityException("Restore target escapes source volume root.")
            }
        } else {
            val allowedRoots = knownVolumeRoots().mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
            if (allowedRoots.none { isSameOrUnder(origCanonical, it) }) {
                throw SecurityException("Restore target outside recognized storage volumes.")
            }
        }
    }

    private fun isSameOrUnder(candidateCanonical: String, rootCanonical: String): Boolean {
        if (candidateCanonical == rootCanonical) return true
        return candidateCanonical.startsWith(canonicalPrefix(rootCanonical))
    }

    suspend fun purgeFromTrash(id: String): Boolean = withContext(Dispatchers.IO) {
        val dir = findTrashEntryDir(id) ?: return@withContext false
        deleteRecursivelyChecked(dir)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (root in allTrashRoots()) {
            root.listFiles()?.forEach { entryDir ->
                if (deleteRecursivelyChecked(entryDir)) n++
            }
        }
        n
    }

    /** Auto-clean: permanently remove items that sat in the bin longer than [days]. */
    suspend fun purgeOldTrash(days: Int = 30) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        listTrash().filter { it.deletedAt < cutoff }.forEach { entry ->
            val dir = entry.trashDirPath.takeIf { it.isNotBlank() }?.let(::File) ?: findTrashEntryDir(entry.id)
            dir?.let { deleteRecursivelyChecked(it) }
        }
    }

    suspend fun deleteItems(paths: Collection<String>): Result<DeleteResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                var deletedCount = 0
                val failedItems = mutableListOf<String>()
                val scanList = mutableListOf<String>()
                for (path in paths) {
                    val file = File(path)
                    if (!file.exists()) {
                        failedItems.add("${file.name} (not found)")
                        continue
                    }
                    if (isProtectedOrTrashPath(file)) {
                        failedItems.add("${file.name.ifBlank { path }} (protected)")
                        continue
                    }
                    val before = expandForScan(file)
                    if (deleteRecursivelyChecked(file)) {
                        deletedCount++
                        scanList.addAll(before)
                    } else {
                        failedItems.add(file.name)
                    }
                }
                notifyMediaChanged(scanList)
                DeleteResult(deletedCount = deletedCount, failedItems = failedItems)
            }
        }

    suspend fun compressToZip(
        sourcePaths: List<String>,
        destinationDirPath: String,
        archiveName: String,
        callbacks: OperationCallbacks = OperationCallbacks()
    ): Result<CompressResult> = withContext(Dispatchers.IO) {
        try {
            val destDir = File(destinationDirPath)
            require(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist." }
            val trimmed = archiveName.trim()
            val stem = if (trimmed.endsWith(".zip", ignoreCase = true)) trimmed.dropLast(4) else trimmed
            validateFileName(stem)
            val cleanName = "$stem.zip"
            validateFileName(cleanName)

            val (estimatedBytes, _) = computePathsWorkEstimate(sourcePaths)
            val availableSpace = getStorageSpace(destDir.absolutePath).first
            if (availableSpace > 0L && estimatedBytes + ZIP_FREE_SPACE_MARGIN_BYTES > availableSpace) {
                throw IllegalStateException("Not enough free space to create archive.")
            }

            val zipFile = resolveDestinationFile(destDir, cleanName)
            val partZip = uniquePartFile(destDir, zipFile.name)
            val partCanonical = partZip.canonicalPath
            val finalCanonical = zipFile.canonicalPath
            val skippedItems = mutableListOf<String>()
            val usedEntryNames = HashSet<String>()
            var entriesWritten = 0
            val context = currentCoroutineContext()
            callbacks.onPartCreated?.invoke(partZip)

            try {
                FileOutputStream(partZip).use { fos ->
                    val bos = BufferedOutputStream(fos)
                    ZipOutputStream(bos, StandardCharsets.UTF_8).use { zos ->
                        for (path in sourcePaths) {
                            context.ensureActive()
                            val srcFile = File(path)
                            if (!srcFile.exists()) {
                                skippedItems.add("${srcFile.name} (missing)")
                                continue
                            }
                            val entryName = resolveUniqueZipEntryName(srcFile.name, srcFile.isDirectory, usedEntryNames)
                            entriesWritten += addFileToZip(
                                zos = zos,
                                file = srcFile,
                                entryPath = entryName,
                                excludedCanonicals = setOf(partCanonical, finalCanonical),
                                usedEntryNames = usedEntryNames,
                                skippedItems = skippedItems,
                                ensureActiveCheck = { context.ensureActive() },
                                onProgress = callbacks.onProgress
                            )
                        }
                        zos.finish()
                        bos.flush()
                        fos.fd.sync()
                    }
                }
                context.ensureActive()
                check(entriesWritten > 0) {
                    "No readable files were added to the archive."
                }
                // Verify the central directory is readable before committing the final .zip.
                ZipFile(partZip).use { verifiedZip ->
                    check(verifiedZip.size() > 0) { "Archive verification failed: ZIP is empty." }
                }
                check(!zipFile.exists()) { "Destination archive already exists." }
                check(partZip.renameTo(zipFile)) { "Failed to finalize archive '${zipFile.name}'." }
                callbacks.onPartFinalized?.invoke(partZip)
            } catch (t: Throwable) {
                partZip.delete()
                callbacks.onPartFinalized?.invoke(partZip)
                throw t
            }
            Result.success(CompressResult(archive = zipFile.toFileItem(), skippedItems = skippedItems))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun resolveUniqueZipEntryName(
        baseName: String,
        isDirectory: Boolean,
        usedEntryNames: MutableSet<String>
    ): String {
        val candidateKey = if (isDirectory) "$baseName/" else baseName
        if (usedEntryNames.add(candidateKey)) return baseName

        val dotIndex = if (isDirectory) -1 else baseName.lastIndexOf('.')
        val stem = if (dotIndex > 0) baseName.substring(0, dotIndex) else baseName
        val ext = if (dotIndex > 0) baseName.substring(dotIndex) else ""
        var counter = 1
        while (true) {
            val next = "${stem}_$counter$ext"
            val nextKey = if (isDirectory) "$next/" else next
            if (usedEntryNames.add(nextKey)) return next
            counter++
        }
    }

    private fun addFileToZip(
        zos: ZipOutputStream,
        file: File,
        entryPath: String,
        excludedCanonicals: Set<String>,
        usedEntryNames: MutableSet<String>,
        skippedItems: MutableList<String>,
        ensureActiveCheck: () -> Unit,
        onProgress: ((currentFile: String, bytesDelta: Long, filesDelta: Int) -> Unit)?
    ): Int {
        ensureActiveCheck()
        val canonical = runCatching { file.canonicalPath }.getOrNull()
        if (canonical != null && canonical in excludedCanonicals) {
            return 0
        }
        if (isSymlink(file)) {
            skippedItems.add("$entryPath (symlink skipped)")
            return 0
        }
        if (!file.canRead()) {
            skippedItems.add("$entryPath (unreadable)")
            return 0
        }

        if (file.isDirectory) {
            val children = file.listFiles()
            if (children == null) {
                skippedItems.add("$entryPath (unreadable folder)")
                return 0
            }
            if (children.isEmpty()) {
                val dirKey = "$entryPath/"
                usedEntryNames.add(dirKey)
                val entry = ZipEntry(dirKey).apply { time = file.lastModified() }
                zos.putNextEntry(entry)
                zos.closeEntry()
                return 1
            } else {
                var added = 0
                children.forEach { child ->
                    val childPath = "$entryPath/${child.name}"
                    val childKey = if (child.isDirectory) "$childPath/" else childPath
                    if (!child.isDirectory && !usedEntryNames.add(childKey)) {
                        skippedItems.add("$childPath (duplicate entry)")
                        return@forEach
                    }
                    added += addFileToZip(
                        zos = zos,
                        file = child,
                        entryPath = childPath,
                        excludedCanonicals = excludedCanonicals,
                        usedEntryNames = usedEntryNames,
                        skippedItems = skippedItems,
                        ensureActiveCheck = ensureActiveCheck,
                        onProgress = onProgress
                    )
                }
                return added
            }
        } else {
            try {
                FileInputStream(file).use { fis ->
                    BufferedInputStream(fis).use { origin ->
                        val entry = ZipEntry(entryPath).apply { time = file.lastModified() }
                        zos.putNextEntry(entry)
                        val buffer = ByteArray(IO_BUFFER_BYTES)
                        var read = origin.read(buffer)
                        while (read > 0) {
                            ensureActiveCheck()
                            zos.write(buffer, 0, read)
                            onProgress?.invoke(file.name, read.toLong(), 0)
                            read = origin.read(buffer)
                        }
                        zos.closeEntry()
                        onProgress?.invoke(file.name, 0L, 1)
                        return 1
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                skippedItems.add("$entryPath (read error)")
                return 0
            }
        }
    }

    suspend fun extractZipArchive(
        zipPath: String,
        targetDirPath: String,
        callbacks: OperationCallbacks = OperationCallbacks()
    ): Result<FileItem> = withContext(Dispatchers.IO) {
        try {
            val zipFile = File(zipPath)
            val targetDir = File(targetDirPath)
            require(zipFile.exists() && zipFile.extension.equals("zip", ignoreCase = true)) {
                "Selected file is not a valid ZIP archive."
            }
            require(targetDir.exists() && targetDir.isDirectory) {
                "Target folder does not exist."
            }

            val baseFolderName = runCatching {
                validateFileName(zipFile.nameWithoutExtension.trim())
            }.getOrDefault("Extracted_Archive")
            val extractRoot = resolveDestinationFile(targetDir, baseFolderName)
            val tempRoot = uniquePartFile(targetDir, "${extractRoot.name}.extract")
            if (!tempRoot.mkdirs()) {
                throw IllegalStateException("Could not create temporary extraction folder.")
            }
            callbacks.onPartCreated?.invoke(tempRoot)

            val tempRootCanonical = tempRoot.canonicalPath
            val tempRootPrefix = canonicalPrefix(tempRootCanonical)
            val availableSpace = getStorageSpace(targetDir.absolutePath).first
            val context = currentCoroutineContext()

            var entryCount = 0
            var totalUncompressed = 0L

            try {
                ZipInputStream(
                    BufferedInputStream(FileInputStream(zipFile)),
                    StandardCharsets.UTF_8
                ).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    val buffer = ByteArray(IO_BUFFER_BYTES)

                    while (entry != null) {
                        context.ensureActive()
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            throw SecurityException("ZIP archive exceeds maximum entry limit ($MAX_ZIP_ENTRIES).")
                        }

                        val rawName = entry.name
                        if (rawName.startsWith("/") ||
                            rawName.startsWith("\\") ||
                            Regex("^[A-Za-z]:").containsMatchIn(rawName)
                        ) {
                            throw SecurityException("Blocked absolute ZIP entry path: $rawName")
                        }

                        val rawSegments = rawName.split('/', '\\')
                        if (rawSegments.any { it == ".." }) {
                            throw SecurityException("Blocked traversal ZIP entry path: $rawName")
                        }

                        val cleanSegments = rawSegments.filterIndexed { idx, seg ->
                            !(idx == rawSegments.lastIndex && seg.isEmpty())
                        }
                        if (cleanSegments.isEmpty() && !entry.isDirectory) {
                            throw SecurityException("Blocked empty ZIP entry path: $rawName")
                        }
                        for (seg in cleanSegments) {
                            validateFileName(seg)
                        }

                        val declaredSize = entry.size
                        if (declaredSize > 0) {
                            val projected = totalUncompressed + declaredSize
                            if (projected > MAX_ZIP_UNCOMPRESSED_BYTES) {
                                throw SecurityException("ZIP archive exceeds maximum uncompressed size.")
                            }
                            if (availableSpace > 0L &&
                                projected + ZIP_FREE_SPACE_MARGIN_BYTES > availableSpace
                            ) {
                                throw IllegalStateException("Not enough free space to extract archive.")
                            }
                        }

                        val outFile = cleanSegments.fold(tempRoot) { acc, seg -> File(acc, seg) }
                        val outCanonical = outFile.canonicalPath
                        if (outCanonical != tempRootCanonical && !outCanonical.startsWith(tempRootPrefix)) {
                            throw SecurityException("Blocked unsafe ZIP entry path: $rawName")
                        }

                        if (entry.isDirectory) {
                            outFile.mkdirs()
                            if (entry.time > 0) outFile.setLastModified(entry.time)
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                var read = zis.read(buffer)
                                while (read > 0) {
                                    context.ensureActive()
                                    totalUncompressed += read
                                    if (totalUncompressed > MAX_ZIP_UNCOMPRESSED_BYTES) {
                                        throw SecurityException("ZIP archive exceeds maximum uncompressed size.")
                                    }
                                    if (availableSpace > 0L &&
                                        totalUncompressed + ZIP_FREE_SPACE_MARGIN_BYTES > availableSpace
                                    ) {
                                        throw IllegalStateException("Not enough free space to extract archive.")
                                    }
                                    fos.write(buffer, 0, read)
                                    callbacks.onProgress?.invoke(outFile.name, read.toLong(), 0)
                                    read = zis.read(buffer)
                                }
                            }
                            if (entry.time > 0) outFile.setLastModified(entry.time)
                            callbacks.onProgress?.invoke(outFile.name, 0L, 1)
                        }

                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }

                context.ensureActive()
                check(!extractRoot.exists()) { "Destination folder already exists." }
                check(tempRoot.renameTo(extractRoot)) { "Failed to finalize extracted folder." }
                callbacks.onPartFinalized?.invoke(tempRoot)
            } catch (t: Throwable) {
                tempRoot.deleteRecursively()
                callbacks.onPartFinalized?.invoke(tempRoot)
                throw t
            }

            notifyMediaChanged(expandForScan(extractRoot))
            Result.success(extractRoot.toFileItem())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun importExternalUris(uris: List<Uri>, targetDirPath: String): Result<ImportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetDir = File(targetDirPath)
                require(targetDir.exists() && targetDir.isDirectory) { "Target folder does not exist." }
                var importedCount = 0
                val importedPaths = mutableListOf<String>()
                val failedItems = mutableListOf<String>()
                val resolver = context.contentResolver

                for (uri in uris) {
                    val mimeType = resolver.getType(uri)
                    val fallbackExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "dat"
                    val rawName = queryDisplayName(uri) ?: "Media_${System.currentTimeMillis()}.$fallbackExt"
                    val safeName = sanitizeExternalDisplayName(rawName, fallbackExt)
                    val destFile = resolveDestinationFile(targetDir, safeName)
                    val partFile = uniquePartFile(targetDir, destFile.name)

                    val singleOutcome = runCatching {
                        val stream = resolver.openInputStream(uri)
                            ?: throw IllegalStateException("Unable to open stream")
                        stream.use { input ->
                            FileOutputStream(partFile).use { output ->
                                val buffer = ByteArray(IO_BUFFER_BYTES)
                                var read = input.read(buffer)
                                while (read > 0) {
                                    output.write(buffer, 0, read)
                                    read = input.read(buffer)
                                }
                            }
                        }
                        check(!destFile.exists()) { "Destination already exists." }
                        check(partFile.renameTo(destFile)) { "Could not finalize imported file." }
                    }
                    singleOutcome.onSuccess {
                        importedCount++
                        importedPaths.add(destFile.absolutePath)
                    }.onFailure { err ->
                        partFile.delete()
                        failedItems.add("$safeName (${err.message ?: "import error"})")
                    }
                }
                notifyMediaChanged(importedPaths)
                ImportResult(importedCount = importedCount, failedItems = failedItems)
            }
        }

    private fun sanitizeExternalDisplayName(raw: String, fallbackExt: String): String {
        val cleaned = raw
            .replace('\u0000', '_')
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .trimEnd('.', ' ')
        val candidate = if (cleaned.isBlank() || cleaned == "." || cleaned == "..") {
            "Imported_${System.currentTimeMillis()}.$fallbackExt"
        } else {
            cleaned
        }
        val truncated = truncateUtf8FileName(candidate, MAX_FILE_NAME_UTF8_BYTES)
        return validateFileName(truncated)
    }

    private fun truncateUtf8FileName(name: String, maxBytes: Int): String {
        if (name.toByteArray(StandardCharsets.UTF_8).size <= maxBytes) return name
        val dotIdx = name.lastIndexOf('.')
        val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
        val extBytes = ext.toByteArray(StandardCharsets.UTF_8).size
        val stemBudget = (maxBytes - extBytes).coerceAtLeast(1)
        val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
        val sb = StringBuilder()
        var used = 0
        for (ch in stem) {
            val chBytes = ch.toString().toByteArray(StandardCharsets.UTF_8).size
            if (used + chBytes > stemBudget) break
            sb.append(ch)
            used += chBytes
        }
        val result = (sb.toString().trimEnd('.', ' ').ifEmpty { "file" }) + ext
        return result
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else null
            }
        }.getOrNull()
    }

    fun openInExternalSystemViewer(path: String): Result<Unit> {
        return runCatching {
            val file = File(path)
            require(file.exists()) { "File not found." }
            val canonical = runCatching { file.canonicalPath }.getOrNull()
                ?: throw SecurityException("Invalid file path.")
            val appPrivateDirs = listOfNotNull(
                context.dataDir,
                context.filesDir,
                context.cacheDir
            ).mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
            if (appPrivateDirs.any { isSameOrUnder(canonical, it) } ||
                canonical.split('/').any { it == TRASH_DIR_NAME }
            ) {
                throw SecurityException("Sharing internal app or recycle bin files is not permitted.")
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val ext = file.extension.lowercase()
            val mimeType = resolveMimeType(ext)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    suspend fun inspectFileDetails(path: String): Result<FileDetailsInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                require(file.exists()) { "File no longer exists." }
                val item = file.toFileItem(computeChildCount = true)

                if (file.isDirectory) {
                    val totalSize = computeSizeRecursively(file)
                    return@runCatching FileDetailsInfo(
                        item = item.copy(sizeBytes = totalSize),
                        md5Checksum = "Directory (${item.childCount} direct items)",
                        sha256Checksum = "Total recursive size: ${formatBytes(totalSize)}",
                        mimeType = "inode/directory",
                        readableTextContent = null,
                        isEditableText = false
                    )
                }

                val md5 = computeHash(file, "MD5")
                val sha256 = computeHash(file, "SHA-256")
                val ext = file.extension.lowercase()
                val textExtensions = setOf(
                    "txt", "md", "json", "csv", "kt", "java", "py", "xml",
                    "svg", "html", "css", "js", "sql", "yaml", "yml", "log", "ini"
                )
                val canPreviewText = ext in textExtensions && file.length() <= MAX_PREVIEW_TEXT_BYTES
                val canEditText = ext in textExtensions && file.length() <= MAX_EDITABLE_TEXT_BYTES

                val textContent = if (canPreviewText) {
                    runCatching { file.readText() }.getOrNull()
                } else null

                val archiveEntries = if (ext == "zip") {
                    runCatching {
                        ZipFile(file).use { zip ->
                            zip.entries().asSequence().take(40).map { entry ->
                                if (entry.isDirectory) "📁 ${entry.name}"
                                else "📄 ${entry.name} (${formatBytes(entry.size.coerceAtLeast(0L))})"
                            }.toList()
                        }
                    }.getOrDefault(emptyList())
                } else emptyList()

                FileDetailsInfo(
                    item = item,
                    md5Checksum = md5,
                    sha256Checksum = sha256,
                    mimeType = resolveMimeType(ext),
                    readableTextContent = textContent,
                    isEditableText = canEditText && textContent != null,
                    archiveEntries = archiveEntries
                )
            }
        }

    suspend fun saveFileTextContent(path: String, newContent: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                require(file.exists() && file.isFile) { "Target file is not editable." }
                val bytes = newContent.toByteArray(StandardCharsets.UTF_8)
                val parent = file.parentFile ?: error("Parent folder missing.")
                // Never truncate the original: write a temp file, fsync it, then swap it in.
                val free = getStorageSpace(parent.absolutePath).first
                check(free <= 0L || free > bytes.size + ZIP_FREE_SPACE_MARGIN_BYTES) {
                    "Not enough free space to save. Original file is untouched."
                }
                val tmp = File(parent, ".${file.name}.${UUID.randomUUID().toString().take(6)}.part")
                try {
                    FileOutputStream(tmp).use { out ->
                        out.write(bytes)
                        out.fd.sync()
                    }
                    check(tmp.length() == bytes.size.toLong()) { "Write verification failed." }
                    if (!tmp.renameTo(file)) error("Could not replace the file. Original is untouched.")
                } finally {
                    if (tmp.exists()) tmp.delete()
                }
                notifyMediaChanged(listOf(file.absolutePath))
                file.toFileItem()
            }
        }

    fun toggleFavorite(path: String): Boolean {
        return if (favoritesSet.contains(path)) {
            favoritesSet.remove(path)
            false
        } else {
            favoritesSet.add(path)
            true
        }
    }

    private fun File.toFileItem(computeChildCount: Boolean = false): FileItem {
        val isDir = isDirectory
        val ext = if (isDir) "" else extension.lowercase()
        val count = if (isDir && computeChildCount) (runCatching { listFiles()?.size }.getOrNull() ?: -1) else -1
        val perms = buildString {
            append(if (isDir) "d" else "-")
            append(if (canRead()) "r" else "-")
            append(if (canWrite()) "w" else "-")
            append(if (canExecute()) "x" else "-")
            append("r--r--")
        }
        return FileItem(
            path = absolutePath,
            name = name,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else length(),
            lastModified = lastModified(),
            extension = ext,
            category = categorizeFile(this),
            childCount = count,
            permissions = perms,
            isFavorite = favoritesSet.contains(absolutePath)
        )
    }

    private fun categorizeFile(file: File): FileCategory {
        if (file.isDirectory) return FileCategory.FOLDER
        return categorizeExtension(file.extension, file.length())
    }

    private fun categorizeExtension(extension: String, sizeBytes: Long = -1L): FileCategory {
        val ext = extension.lowercase()
        // '.ts' is ambiguous: big file = video stream, small file = TypeScript source.
        if (ext == "ts" && sizeBytes > TS_VIDEO_MIN_BYTES) return FileCategory.VIDEO
        return CATEGORY_BY_EXTENSION[ext] ?: FileCategory.OTHER
    }

    fun resolveMimeType(ext: String): String {
        return when (ext.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "3gp" -> "video/3gpp"
            "avi" -> "video/x-msvideo"
            "md" -> "text/markdown"
            "txt", "log" -> "text/plain"
            "pdf" -> "application/pdf"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "kt" -> "text/x-kotlin"
            "py" -> "text/x-python"
            "sql" -> "application/sql"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase())
                ?: "application/octet-stream"
        }
    }

    private fun resolveDestinationFile(targetDir: File, originalName: String): File {
        var candidate = File(targetDir, originalName)
        if (!candidate.exists()) return candidate

        val dotIndex = originalName.lastIndexOf('.')
        val base = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        val ext = if (dotIndex > 0) originalName.substring(dotIndex) else ""

        var counter = 1
        while (candidate.exists()) {
            candidate = File(targetDir, "${base}_$counter$ext")
            counter++
        }
        return candidate
    }

    private fun uniquePartFile(parentDir: File, baseName: String): File {
        val direct = File(parentDir, "$baseName.part")
        if (!direct.exists()) return direct
        return File(parentDir, "$baseName.${UUID.randomUUID().toString().take(8)}.part")
    }

    private fun canonicalPrefix(canonicalPath: String): String =
        if (canonicalPath.endsWith(File.separator)) canonicalPath else canonicalPath + File.separator

    private fun isSymlink(file: File): Boolean {
        val lstatMode = runCatching { Os.lstat(file.absolutePath).st_mode }.getOrNull()
        if (lstatMode != null) {
            return OsConstants.S_ISLNK(lstatMode)
        }
        if (Build.VERSION.SDK_INT >= 26) {
            return runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)
        }
        return runCatching {
            val canonParent = file.parentFile?.canonicalFile ?: return@runCatching false
            val fileInCanonParent = File(canonParent, file.name)
            fileInCanonParent.canonicalFile != fileInCanonParent.absoluteFile
        }.getOrDefault(false)
    }

    private fun isSameVolume(a: File, b: File): Boolean {
        val devA = runCatching { Os.stat(a.absolutePath).st_dev }.getOrNull()
        val devB = runCatching { Os.stat(b.absolutePath).st_dev }.getOrNull()
        if (devA != null && devB != null) return devA == devB
        if (Build.VERSION.SDK_INT >= 26) {
            return runCatching {
                Files.getFileStore(a.toPath()) == Files.getFileStore(b.toPath())
            }.getOrDefault(false)
        }
        return false
    }

    private suspend fun moveItemSafely(src: File, dst: File) {
        check(!dst.exists()) { "Destination '${dst.name}' already exists." }
        val dstParent = dst.parentFile ?: error("Destination parent missing.")
        if (isSameVolume(src, dstParent) && src.renameTo(dst)) {
            return
        }
        copySafelyViaPart(src, dst, mutableListOf(), verifyLarge = true)
        if (!deleteMovedSource(src)) {
            throw IllegalStateException("Copied '${src.name}' to destination, but could not remove source.")
        }
    }

    private suspend fun copySafelyViaPart(
        src: File,
        finalDest: File,
        snapshots: MutableList<CopiedFileSnapshot>,
        replaceExisting: Boolean = false,
        callbacks: OperationCallbacks = OperationCallbacks(),
        verifyLarge: Boolean = false
    ) {
        val parentDir = finalDest.parentFile ?: error("Destination parent missing.")
        val partTarget = uniquePartFile(parentDir, finalDest.name)
        val context = currentCoroutineContext()
        callbacks.onPartCreated?.invoke(partTarget)
        var backupTarget: File? = null
        try {
            if (src.isDirectory) {
                copyDirectoryToStaging(src, partTarget, "", snapshots, callbacks, verifyLarge)
                partTarget.setLastModified(src.lastModified())
            } else {
                copySingleFileWithVerify(src, partTarget, callbacks.onProgress, verifyLarge)
            }
            context.ensureActive()

            if (replaceExisting && finalDest.exists()) {
                val backup = File(
                    parentDir,
                    ".replace_bak_${UUID.randomUUID().toString().take(8)}_${finalDest.name}"
                )
                callbacks.onPartCreated?.invoke(backup)
                check(finalDest.renameTo(backup)) {
                    "Could not prepare existing '${finalDest.name}' for replacement."
                }
                backupTarget = backup
            } else {
                check(!finalDest.exists()) { "Destination '${finalDest.name}' already exists." }
            }

            if (!partTarget.renameTo(finalDest)) {
                backupTarget?.let { if (it.exists() && !finalDest.exists()) it.renameTo(finalDest) }
                throw IllegalStateException("Failed to finalize '${finalDest.name}'.")
            }
            callbacks.onPartFinalized?.invoke(partTarget)
            backupTarget?.let {
                stashReplacedOriginal(it, finalDest)
                callbacks.onPartFinalized?.invoke(it)
            }
        } catch (t: Throwable) {
            partTarget.deleteRecursively()
            callbacks.onPartFinalized?.invoke(partTarget)
            backupTarget?.let {
                if (it.exists() && !finalDest.exists()) {
                    it.renameTo(finalDest)
                }
                callbacks.onPartFinalized?.invoke(it)
            }
            throw t
        }
    }

    /**
     * The original that a "Replace" overwrote is moved into this volume's Recycle Bin so the user
     * can still restore it. If that fails it is renamed to a visible "(replaced)" copy instead.
     * It is NEVER deleted here.
     */
    private fun stashReplacedOriginal(backup: File, replacedDest: File) {
        val parent = backup.parentFile ?: return
        val isDir = backup.isDirectory
        val entryDir = File(trashRootForPath(backup), UUID.randomUUID().toString())
        val stashed = runCatching {
            check(entryDir.mkdirs()) { "no trash dir" }
            writeMetaAtomically(entryDir, replacedDest.absolutePath, System.currentTimeMillis(), isDir)
            check(backup.renameTo(File(entryDir, replacedDest.name))) { "rename failed" }
        }.isSuccess
        if (!stashed) {
            entryDir.deleteRecursively()
            if (backup.exists()) {
                backup.renameTo(resolveRestoredFile(parent, replacedDest.name, isDir))
            }
        }
    }

    private suspend fun copyDirectoryToStaging(
        srcDir: File,
        dstDir: File,
        relativePrefix: String,
        snapshots: MutableList<CopiedFileSnapshot>,
        callbacks: OperationCallbacks,
        verifyLarge: Boolean = false
    ) {
        currentCoroutineContext().ensureActive()
        if (isSymlink(srcDir)) return
        if (!dstDir.exists() && !dstDir.mkdirs()) {
            throw IllegalStateException("Could not create folder '${dstDir.name}'.")
        }
        val children = srcDir.listFiles()
            ?: throw IllegalStateException("Cannot read folder '${srcDir.name}'.")
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (isSymlink(child)) continue
            val childRel = if (relativePrefix.isEmpty()) child.name else "$relativePrefix/${child.name}"
            val childDst = File(dstDir, child.name)
            if (child.isDirectory) {
                copyDirectoryToStaging(child, childDst, childRel, snapshots, callbacks, verifyLarge)
                childDst.setLastModified(child.lastModified())
            } else {
                copySingleFileWithVerify(child, childDst, callbacks.onProgress, verifyLarge)
                snapshots.add(
                    CopiedFileSnapshot(
                        relativePath = childRel,
                        sizeBytes = childDst.length(),
                        lastModified = childDst.lastModified()
                    )
                )
            }
        }
    }

    private suspend fun copySingleFileWithVerify(
        srcFile: File,
        dstFile: File,
        onProgress: ((currentFile: String, bytesDelta: Long, filesDelta: Int) -> Unit)? = null,
        verifyLarge: Boolean = false
    ) {
        val context = currentCoroutineContext()
        val expectedLength = srcFile.length()
        // Small files are always hash-verified; big ones when the source will be deleted (MOVE).
        val digestSrc = if (expectedLength <= CHECKSUM_VERIFY_MAX_BYTES || verifyLarge) {
            MessageDigest.getInstance("SHA-256")
        } else null

        FileInputStream(srcFile).use { fis ->
            FileOutputStream(dstFile).use { fos ->
                val buffer = ByteArray(IO_BUFFER_BYTES)
                var read = fis.read(buffer)
                while (read > 0) {
                    context.ensureActive()
                    digestSrc?.update(buffer, 0, read)
                    fos.write(buffer, 0, read)
                    onProgress?.invoke(srcFile.name, read.toLong(), 0)
                    read = fis.read(buffer)
                }
                fos.fd.sync()
            }
        }
        context.ensureActive()

        if (dstFile.length() != expectedLength) {
            throw IllegalStateException(
                "Size mismatch copying '${srcFile.name}' (expected $expectedLength, got ${dstFile.length()})."
            )
        }
        if (digestSrc != null) {
            val expectedHash = digestSrc.digest().joinToString("") { "%02x".format(it) }
            val actualHash = computeHash(dstFile, "SHA-256")
            if (expectedHash != actualHash) {
                throw IllegalStateException("Checksum mismatch copying '${srcFile.name}'.")
            }
        }
        dstFile.setLastModified(srcFile.lastModified())
        onProgress?.invoke(srcFile.name, 0L, 1)
    }

    private fun countFilesIn(file: File): Int {
        if (file.isFile) return 1
        var count = 0
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (c in children) {
                if (isSymlink(c)) continue
                if (c.isDirectory) stack.addLast(c) else count++
            }
        }
        return count.coerceAtLeast(1)
    }

    /**
     * Removes the source after a verified copy-move. Nested symlinks were NOT copied,
     * so they are left in place instead of being destroyed together with the folder.
     */
    private fun deleteMovedSource(file: File): Boolean {
        if (!file.exists()) return true
        if (!file.isDirectory || isSymlink(file)) return file.delete()
        val children = file.listFiles() ?: return false
        var ok = true
        for (child in children) {
            if (isSymlink(child)) continue
            if (!deleteMovedSource(child)) ok = false
        }
        if (!ok) return false
        val left = file.listFiles()
        return if (left == null || left.isEmpty()) file.delete() else left.all { isSymlink(it) }
    }

    private fun deleteRecursivelyChecked(file: File): Boolean {
        if (!file.exists()) return true
        if (file.isDirectory && !isSymlink(file)) {
            val children = file.listFiles() ?: return false
            for (child in children) {
                if (!deleteRecursivelyChecked(child)) return false
            }
        }
        return file.delete()
    }

    private fun computeSizeRecursively(file: File): Long {
        if (isSymlink(file)) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (isSymlink(child)) continue
                if (child.isDirectory) stack.addLast(child) else total += child.length()
            }
        }
        return total
    }

    private fun computeHash(file: File, algorithm: String): String {
        return runCatching {
            val digest = MessageDigest.getInstance(algorithm)
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(IO_BUFFER_BYTES)
                var read = fis.read(buffer)
                while (read > 0) {
                    digest.update(buffer, 0, read)
                    read = fis.read(buffer)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("Unavailable")
    }

    /**
     * Lightweight bounded scan of common download & media folders across storage roots
     * to highlight recently downloaded files/videos/APKs and which folder contains them.
     */
    suspend fun scanRecentDownloads(
        rootPaths: List<String>,
        seenCutoffMs: Long,
        dismissedPaths: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
        windowMs: Long = 24L * 60L * 60L * 1000L
    ): RecentDownloadsSnapshot = withContext(Dispatchers.IO) {
        val effectiveCutoff = maxOf(nowMs - windowMs, seenCutoffMs)
        val tempDownloadSuffixes = setOf("crdownload", "part", "tmp", "download", "pending")
        val prioritySubdirs = listOf("Download", "Downloads", "Documents", "Movies", "Pictures", "DCIM", "Music", "Telegram")

        val normalizedRoots = rootPaths
            .mapNotNull { runCatching { File(it).canonicalPath }.getOrNull() }
            .distinct()
            .sortedBy { it.length }

        val foundEntries = mutableListOf<RecentDownloadEntry>()
        val folderCounts = linkedMapOf<String, Int>()
        val newFilePaths = linkedSetOf<String>()
        val visitedCanonicalDirs = HashSet<String>()
        val seenCanonicalFiles = HashSet<String>()
        var dirsScanned = 0
        var filesVisited = 0

        for (rootPath in normalizedRoots) {
            val rootFile = File(rootPath)
            if (!rootFile.isDirectory || !rootFile.canRead()) continue

            val queue = ArrayDeque<Pair<File, Int>>()
            // Direct files in root itself + priority download folders (shallow depth <= 2)
            queue.addLast(rootFile to 0)
            for (subName in prioritySubdirs) {
                val sub = File(rootFile, subName)
                if (sub.isDirectory && sub.canRead() && !isSymlink(sub)) {
                    queue.addLast(sub to 1)
                }
            }

            while (queue.isNotEmpty() && dirsScanned < 200 && filesVisited < 3000) {
                val (dir, depth) = queue.removeFirst()
                val dirCanonical = runCatching { dir.canonicalPath }.getOrNull() ?: continue
                if (!visitedCanonicalDirs.add(dirCanonical)) continue
                dirsScanned++

                val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
                for (child in children) {
                    if (filesVisited++ >= 3000) break
                    val name = child.name
                    if (name.startsWith(".") || name == TRASH_DIR_NAME) continue
                    if (isSymlink(child)) continue

                    if (child.isDirectory) {
                        val relLower = child.absolutePath.lowercase()
                        if (relLower.contains("/android/data") || relLower.contains("/android/obb")) continue
                        if (depth in 1..2) {
                            queue.addLast(child to (depth + 1))
                        }
                    } else if (child.isFile) {
                        val ext = child.extension.lowercase()
                        if (ext in tempDownloadSuffixes || name.startsWith(".pending-")) continue
                        val modified = child.lastModified()
                        val path = child.absolutePath
                        if (modified >= effectiveCutoff && path !in dismissedPaths && modified <= nowMs + 60_000L) {
                            val fileCanonical = runCatching { child.canonicalPath }.getOrDefault(path)
                            if (!seenCanonicalFiles.add(fileCanonical)) continue
                            val parent = child.parentFile ?: continue
                            val category = categorizeFile(child)
                            val entry = RecentDownloadEntry(
                                filePath = path,
                                fileName = name,
                                folderPath = parent.absolutePath,
                                folderName = parent.name.ifBlank { rootFile.name },
                                category = category,
                                sizeBytes = child.length(),
                                lastModified = modified
                            )
                            foundEntries.add(entry)
                            newFilePaths.add(path)

                            // Propagate count up to root so parent folders (e.g. Download) also show the badge.
                            var cursor: File? = parent
                            while (cursor != null) {
                                val cursorPath = cursor.absolutePath
                                val cursorCanonical = runCatching { cursor.canonicalPath }.getOrNull() ?: cursorPath
                                folderCounts[cursorPath] = (folderCounts[cursorPath] ?: 0) + 1
                                if (cursorCanonical == rootPath) break
                                cursor = cursor.parentFile
                            }
                        }
                    }
                }
            }
        }

        RecentDownloadsSnapshot(
            entries = foundEntries
                .distinctBy { it.filePath }
                .sortedByDescending { it.lastModified }
                .take(25),
            folderNewCounts = folderCounts,
            newFilePaths = newFilePaths
        )
    }
}
