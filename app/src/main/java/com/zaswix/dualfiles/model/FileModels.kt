package com.zaswix.dualfiles.model

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

enum class PaneId(val title: String, val badge: String) {
    LEFT("Pane A", "A"),
    RIGHT("Pane B", "B");

    fun opposite(): PaneId = if (this == LEFT) RIGHT else LEFT
}

enum class SplitOrientation(val label: String) {
    VERTICAL("Top / Bottom Split"),
    HORIZONTAL("Side-by-Side Split")
}

enum class DropActionMode(val label: String, val verb: String) {
    MOVE("Move", "Moved"),
    COPY("Copy", "Copied")
}

enum class SortOption(val label: String) {
    NAME_ASC("Name (A → Z)"),
    NAME_DESC("Name (Z → A)"),
    SIZE_DESC("Size (Largest)"),
    DATE_DESC("Modified (Newest)"),
    TYPE("Category / Type")
}

enum class ViewLayoutMode {
    LIST,
    GRID
}

enum class FileCategory(val label: String) {
    FOLDER("Folder"),
    IMAGE("Photo"),
    VIDEO("Video"),
    AUDIO("Audio"),
    PDF("PDF"),
    DOCUMENT("Document"),
    TEXT("Text"),
    CODE("Code & Script"),
    ARCHIVE("ZIP Archive"),
    APK("APK"),
    DATA("Config & Data"),
    OTHER("File")
}

enum class NewFileTemplate(
    val title: String,
    val defaultName: String,
    val defaultContent: String
) {
    PLAIN_TEXT("Text Document (.txt)", "Untitled.txt", ""),
    MARKDOWN("Markdown Note (.md)", "Notes.md", "# "),
    JSON_CONFIG("JSON File (.json)", "data.json", "{\n  \n}\n"),
    CSV_SHEET("CSV Sheet (.csv)", "sheet.csv", "")
}

data class FileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val category: FileCategory,
    val childCount: Int = -1,
    val permissions: String = "rw-r--r--",
    val isFavorite: Boolean = false
) {
    val file: File get() = File(path)

    val isPhoto: Boolean
        get() = category == FileCategory.IMAGE

    val isVideo: Boolean
        get() = category == FileCategory.VIDEO

    fun formattedSize(): String {
        if (isDirectory) {
            return if (childCount < 0) "Folder"
            else "$childCount item${if (childCount == 1) "" else "s"}"
        }
        return formatBytes(sizeBytes)
    }

    fun formattedDate(): String {
        val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return sdf.format(Date(lastModified))
    }
}

sealed interface ListingResult {
    data class Success(val items: List<FileItem>) : ListingResult
    data class Unreadable(val reason: String, val isAndroidRestricted: Boolean) : ListingResult
    data class Missing(val reason: String) : ListingResult
}

data class StorageRoot(
    val id: String,
    val title: String,
    val subtitle: String,
    val rootPath: String,
    val iconType: String
)

data class BreadcrumbSegment(
    val name: String,
    val path: String
)

/** Where a category chip (Photo, Video...) looks: only the open folder, or the whole storage. */
enum class CategoryScope { FOLDER, EVERYWHERE }

data class PaneState(
    val paneId: PaneId,
    val currentPath: String = "",
    val rootPath: String = "",
    val rootTitle: String = "",
    val items: List<FileItem> = emptyList(),
    val breadcrumbs: List<BreadcrumbSegment> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val sortOption: SortOption = SortOption.NAME_ASC,
    val viewMode: ViewLayoutMode = ViewLayoutMode.LIST,
    val searchQuery: String = "",
    val showHidden: Boolean = false,
    val categoryFilter: FileCategory? = null,
    val categoryScope: CategoryScope = CategoryScope.EVERYWHERE,
    val freeSpaceBytes: Long = 0L,
    val totalSpaceBytes: Long = 0L,
    val isLoading: Boolean = false,
    val isSearching: Boolean = false,
    val listingError: String? = null,
    val isRestrictedFolder: Boolean = false,
    val safTreeUri: String? = null
)

enum class ItemTransferStatus {
    DONE,
    SKIPPED,
    FAILED
}

data class ItemTransferResult(
    val sourcePath: String,
    val destinationPath: String?,
    val itemName: String,
    val status: ItemTransferStatus,
    val reason: String? = null
)

data class CopiedFileSnapshot(
    val relativePath: String,
    val sizeBytes: Long,
    val lastModified: Long
)

data class TransferredItemMeta(
    val sourcePath: String,
    val destinationPath: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val childFileSnapshots: List<CopiedFileSnapshot> = emptyList()
)

data class TransferRecord(
    val id: String,
    val actionMode: DropActionMode,
    val itemNames: List<String>,
    val sourceDir: String,
    val targetDir: String,
    val movedPairs: List<Pair<String, String>>,
    val totalBytes: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val canUndo: Boolean = true,
    val transferredItems: List<TransferredItemMeta> = emptyList()
)

data class TransferBatchResult(
    val record: TransferRecord?,
    val results: List<ItemTransferResult>,
    val summaryMessage: String
)

data class CompressResult(
    val archive: FileItem,
    val skippedItems: List<String>
)

data class ImportResult(
    val importedCount: Int,
    val failedItems: List<String>
)

data class DeleteResult(
    val deletedCount: Int,
    val failedItems: List<String>
)

enum class ConflictResolution {
    KEEP_BOTH,
    REPLACE,
    SKIP
}

data class ConflictDecision(
    val resolution: ConflictResolution,
    val applyToAll: Boolean = false
)

data class ConflictPrompt(
    val id: String,
    val sourceName: String,
    val destinationPath: String,
    val isDirectory: Boolean
)

enum class OperationKind {
    COPY,
    MOVE,
    COMPRESS,
    EXTRACT
}

data class OperationProgress(
    val operationId: String,
    val kind: OperationKind,
    val title: String,
    val currentFileName: String,
    val bytesDone: Long,
    val totalBytes: Long,
    val filesDone: Int,
    val totalFiles: Int,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesDone.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else if (totalFiles > 0) (filesDone.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f)
        else 0f
}

data class OperationSummaryResult(
    val message: String,
    val undoRecord: TransferRecord? = null,
    val details: List<ItemTransferResult> = emptyList(),
    val wasCancelled: Boolean = false
)

data class FileDetailsInfo(
    val item: FileItem,
    val md5Checksum: String,
    val sha256Checksum: String,
    val mimeType: String,
    val readableTextContent: String?,
    val isEditableText: Boolean,
    val archiveEntries: List<String> = emptyList()
)

data class PendingDropRequest(
    val sourcePane: PaneId,
    val targetPane: PaneId,
    val items: List<FileItem>,
    val targetDirPath: String,
    val targetDisplayName: String
)

data class MediaGallerySession(
    val paneId: PaneId,
    val mediaItems: List<FileItem>,
    val initialIndex: Int
)

enum class DockBehaviorMode(val label: String, val subtitle: String) {
    FLOAT("Floating Overlay", "Frosted pill floats over panes"),
    AUTOHIDE("Auto-Hide on Scroll", "Slides away when scrolling down"),
    DOCKED("Docked Bottom Row", "Fixed navigation bar below panes")
}

data class RecentDownloadEntry(
    val filePath: String,
    val fileName: String,
    val folderPath: String,
    val folderName: String,
    val category: FileCategory,
    val sizeBytes: Long,
    val lastModified: Long
)

data class RecentDownloadsSnapshot(
    val entries: List<RecentDownloadEntry> = emptyList(),
    val folderNewCounts: Map<String, Int> = emptyMap(),
    val newFilePaths: Set<String> = emptySet()
)

data class ApkPackageMetadata(
    val appLabel: String? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val versionCode: Long? = null
)

data class ApkInstallerApp(
    val packageName: String,
    val activityName: String,
    val displayName: String,
    val isSystemDefault: Boolean = false
)

data class ApkInstallPrompt(
    val item: FileItem,
    val metadata: ApkPackageMetadata,
    val installers: List<ApkInstallerApp>,
    val canRequestPackageInstalls: Boolean
)

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceAtMost(4)
    val pre = "KMGT"[exp - 1]
    return String.format(Locale.US, "%.1f %sB", bytes / 1024.0.pow(exp.toDouble()), pre)
}
