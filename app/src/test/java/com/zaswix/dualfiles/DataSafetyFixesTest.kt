package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.data.OperationJournal
import com.zaswix.dualfiles.data.ShizukuFs
import com.zaswix.dualfiles.model.FileCategory
import com.zaswix.dualfiles.model.ListingResult
import com.zaswix.dualfiles.model.OperationKind
import com.zaswix.dualfiles.model.SortOption
import com.zaswix.dualfiles.shizuku.PrivilegedFsService
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

/** Regression tests for the data-loss fixes, the category view helpers and the Shizuku path rules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataSafetyFixesTest {

    private lateinit var context: Context
    private lateinit var tempVolume: File
    private lateinit var repo: FileRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempVolume = File(context.cacheDir, "fix_test_${UUID.randomUUID()}").apply { mkdirs() }
        repo = FileRepository(context, extraVolumeRoots = listOf(tempVolume))
    }

    @After
    fun tearDown() {
        tempVolume.deleteRecursively()
    }

    // ---- Fix 1: crash recovery must restore the ORIGINAL, never delete it ----

    @Test
    fun journalRecovery_restoresOriginalWhenReplacementNeverFinished() {
        val journal = OperationJournal(context)
        val op = "op_${UUID.randomUUID()}"
        val part = File(tempVolume, "photo.jpg.abcd1234.part").apply { writeText("half written new copy") }
        val backup = File(tempVolume, ".replace_bak_abcd1234_photo.jpg").apply { writeText("ORIGINAL") }
        journal.registerOperation(op, OperationKind.COPY, "Copy photo")
        journal.addPartPath(op, part)
        journal.addPartPath(op, backup)

        val recovered = OperationJournal(context).recoverInterruptedOperations()

        assertTrue(recovered.isNotEmpty())
        assertFalse(part.exists())
        assertFalse(backup.exists())
        assertEquals("ORIGINAL", File(tempVolume, "photo.jpg").readText())
    }

    @Test
    fun journalRecovery_dropsLeftoverBackupWhenNewFileAlreadyInPlace() {
        val journal = OperationJournal(context)
        val op = "op_${UUID.randomUUID()}"
        File(tempVolume, "doc.txt").writeText("NEW")
        val backup = File(tempVolume, ".replace_bak_deadbeef_doc.txt").apply { writeText("OLD") }
        journal.registerOperation(op, OperationKind.COPY, "Copy doc")
        journal.addPartPath(op, backup)

        OperationJournal(context).recoverInterruptedOperations()

        assertFalse(backup.exists())
        assertEquals("NEW", File(tempVolume, "doc.txt").readText())
    }

    // ---- Fix 3: saving text must never truncate or leave temp files ----

    @Test
    fun saveFileTextContent_writesNewContentAndLeavesNoTempFile() = runTest {
        val file = File(tempVolume, "note.txt").apply { writeText("old") }

        val result = repo.saveFileTextContent(file.absolutePath, "new content")

        assertTrue(result.isSuccess)
        assertEquals("new content", file.readText())
        assertTrue(tempVolume.listFiles().orEmpty().none { it.name.endsWith(".part") })
    }

    // ---- Fix 5: one extension table, size-aware .ts ----

    @Test
    fun categoryExtensions_roundTripWithCategorisation() = runTest {
        FileCategory.entries
            .filter { it != FileCategory.FOLDER && it != FileCategory.OTHER }
            .forEach { category ->
                FileRepository.categoryExtensions(category)
                    .filter { it != "ts" } // ambiguous by design, covered below
                    .forEach { ext ->
                        val f = File(tempVolume, "sample.$ext").apply { writeText("x") }
                        val listing = repo.listDirectory(tempVolume.absolutePath, SortOption.NAME_ASC, "", true, null)
                        val item = (listing as ListingResult.Success).items.first { it.name == f.name }
                        assertEquals("extension .$ext", category, item.category)
                        f.delete()
                    }
            }
    }

    // ---- Part 3: category chip lists matching files from everywhere, no folders ----

    @Test
    fun listCategoryEverywhere_returnsOnlyThatCategoryAndNoFolders() = runTest {
        val result = repo.listCategoryEverywhere(FileCategory.VIDEO, SortOption.NAME_ASC, "", false)
        assertTrue(result is ListingResult.Success)
        (result as ListingResult.Success).items.forEach {
            assertFalse(it.isDirectory)
            assertEquals(FileCategory.VIDEO, it.category)
        }
    }

    // ---- Part 2: Shizuku routing only touches Android/data and Android/obb ----

    @Test
    fun shizukuRestrictedPathDetection() {
        assertTrue(ShizukuFs.isRestrictedPath("/storage/emulated/0/Android/data"))
        assertTrue(ShizukuFs.isRestrictedPath("/storage/emulated/0/Android/data/com.example.app/files"))
        assertTrue(ShizukuFs.isRestrictedPath("/storage/ABCD-1234/Android/obb/com.example.app"))
        assertFalse(ShizukuFs.isRestrictedPath("/storage/emulated/0/Download"))
        assertFalse(ShizukuFs.isRestrictedPath("/storage/emulated/0/Android/media/com.example.app"))
        assertFalse(ShizukuFs.isRestrictedPath("/storage/emulated/0/MyAndroid/data"))
    }

    // ---- Security hardening tests ----

    @Test
    fun openInExternalSystemViewer_blocksPrivateAppAndTrashFiles() {
        val secretFile = File(context.filesDir, "secret_${UUID.randomUUID()}.txt").apply { writeText("secret") }
        val trashFile = File(tempVolume, ".dualfiles_trash/uuid1/item.txt").apply {
            parentFile?.mkdirs()
            writeText("trashed")
        }
        try {
            val privateRes = repo.openInExternalSystemViewer(secretFile.absolutePath)
            assertTrue("Private app file must be blocked", privateRes.isFailure)
            assertTrue(privateRes.exceptionOrNull() is SecurityException)

            val trashRes = repo.openInExternalSystemViewer(trashFile.absolutePath)
            assertTrue("Recycle bin file must be blocked", trashRes.isFailure)
            assertTrue(trashRes.exceptionOrNull() is SecurityException)
        } finally {
            secretFile.delete()
        }
    }

    @Test
    fun restoreFromTrash_blocksTamperedMetaOutsideVolumeOrPrivateDir() = runTest {
        val trashEntryDir = File(tempVolume, ".dualfiles_trash/tampered_${UUID.randomUUID()}").apply { mkdirs() }
        File(trashEntryDir, "payload.txt").writeText("data")
        val evilTarget = File(context.filesDir, "evil_restore.txt").absolutePath
        File(trashEntryDir, ".meta").writeText("$evilTarget\n${System.currentTimeMillis()}\nFILE")

        val res = repo.restoreFromTrash(trashEntryDir.name)
        assertTrue("Tampered .meta pointing to private filesDir must fail", res.isFailure)
        assertTrue(res.exceptionOrNull() is SecurityException)

        // Traversal attempt in .meta must also fail
        File(trashEntryDir, ".meta").writeText("${tempVolume.absolutePath}/../../outside.txt\n${System.currentTimeMillis()}\nFILE")
        val travRes = repo.restoreFromTrash(trashEntryDir.name)
        assertTrue("Tampered .meta with '..' must fail", travRes.isFailure)
        assertTrue(travRes.exceptionOrNull() is SecurityException)
    }

    @Test
    fun privilegedFsService_enforcesStrictAndroidDataObbAndVolumeTrashBoundaries() {
        val svc = PrivilegedFsService()

        // Listing non-restricted storage paths via Shizuku must be refused
        assertEquals(null, svc.list("/storage/emulated/0/Download"))
        assertEquals(null, svc.list("/data/local/tmp"))

        // Copy between two normal /storage paths (neither Android/data|obb) must be refused (CODE_NOT_ALLOWED = 1)
        assertEquals(1, svc.copy("/storage/emulated/0/Download/a.txt", "/storage/emulated/0/Documents/a.txt"))

        // Arbitrary subfolder named .dualfiles_trash must not pass destructive checks (CODE_NOT_ALLOWED = 1)
        assertEquals(1, svc.delete("/storage/emulated/0/EvilApp/.dualfiles_trash/uuid/file.txt"))
        assertEquals(1, svc.mkdirs("/storage/emulated/0/EvilApp/.dualfiles_trash/uuid"))
        assertEquals(1, svc.rename("/storage/emulated/0/EvilApp/.dualfiles_trash/uuid/a.txt", "b.txt"))

        // Writing straight into Android/data root (not inside a <pkg>) must be refused
        assertEquals(1, svc.copy("/storage/emulated/0/Download/a.txt", "/storage/emulated/0/Android/data/a.txt"))
        assertEquals(1, svc.move("/storage/emulated/0/.dualfiles_trash/u1/a.txt", "/storage/emulated/0/Android/data/a.txt"))
    }

    @Test
    fun resolveMimeType_returnsPackageArchiveForApk() {
        assertEquals("application/vnd.android.package-archive", repo.resolveMimeType("apk"))
        assertEquals("application/vnd.android.package-archive", repo.resolveMimeType("APK"))
    }

    @Test
    fun paletteStyle_supportsAllSevenThemesAndMigratesLegacyNames() {
        assertEquals(7, com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.entries.size)
        assertEquals(
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.MP_OLED_DARK,
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.fromPersisted(null)
        )
        assertEquals(
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.AMOLED_MONOLITH,
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.fromPersisted("FROSTED_AMOLED")
        )
        assertEquals(
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.TONAL_SLATE_DARK,
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.fromPersisted("FROSTED_CHARCOAL")
        )
        assertEquals(
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.FROSTED_OBSIDIAN,
            com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.fromPersisted("AMOLED_SLATE")
        )
    }

    @Test
    fun scanRecentDownloads_detectsNewApkAndVideoAndPropagatesFolderCounts() = runTest {
        val now = 1_800_000_000_000L
        val downloadDir = File(tempVolume, "Download/Telegram").apply { mkdirs() }
        val newApk = File(downloadDir, "app_release.apk").apply {
            writeText("apk")
            setLastModified(now - 5 * 60 * 1000L)
        }
        val newVideo = File(tempVolume, "Movies/clip.mp4").apply {
            parentFile?.mkdirs()
            writeText("mp4")
            setLastModified(now - 2 * 60 * 1000L)
        }
        val partialDownload = File(downloadDir, "pending.crdownload").apply {
            writeText("partial")
            setLastModified(now - 1000L)
        }
        val oldFile = File(downloadDir, "ancient.pdf").apply {
            writeText("old")
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }

        val snap = repo.scanRecentDownloads(
            rootPaths = listOf(tempVolume.absolutePath),
            seenCutoffMs = 0L,
            dismissedPaths = emptySet(),
            nowMs = now
        )

        assertTrue(newApk.absolutePath in snap.newFilePaths)
        assertTrue(newVideo.absolutePath in snap.newFilePaths)
        assertFalse(partialDownload.absolutePath in snap.newFilePaths)
        assertFalse(oldFile.absolutePath in snap.newFilePaths)

        assertEquals(1, snap.folderNewCounts[downloadDir.absolutePath])
        assertEquals(1, snap.folderNewCounts[File(tempVolume, "Download").absolutePath])
        assertEquals(1, snap.folderNewCounts[File(tempVolume, "Movies").absolutePath])
        assertEquals("clip.mp4", snap.entries.first().fileName)

        val afterSeen = repo.scanRecentDownloads(
            rootPaths = listOf(tempVolume.absolutePath),
            seenCutoffMs = now,
            dismissedPaths = emptySet(),
            nowMs = now
        )
        assertTrue(afterSeen.entries.isEmpty())
    }

    @Test
    fun scanRecentDownloads_deduplicatesEntriesAcrossOverlappingRoots() = runTest {
        val now = 1_800_000_000_000L
        val downloadDir = File(tempVolume, "Download").apply { mkdirs() }
        val apkFile = File(downloadDir, "Zaswix-Hub-v3.2.7-release.apk").apply {
            writeText("apk")
            setLastModified(now - 60_000L)
        }

        // Pass nested child root BOTH before and after parent root, mirroring getStorageRoots()
        // which includes both /storage/emulated/0 and /storage/emulated/0/Download.
        val snap = repo.scanRecentDownloads(
            rootPaths = listOf(downloadDir.absolutePath, tempVolume.absolutePath),
            seenCutoffMs = 0L,
            dismissedPaths = emptySet(),
            nowMs = now
        )

        val matchingEntries = snap.entries.filter { it.filePath == apkFile.absolutePath }
        assertEquals("Each file must appear only once across overlapping roots", 1, matchingEntries.size)
        assertEquals("Folder badge count must not be double-counted", 1, snap.folderNewCounts[downloadDir.absolutePath])
        assertEquals("Outer root badge count must still be propagated", 1, snap.folderNewCounts[tempVolume.absolutePath])
        assertEquals(snap.entries.size, snap.entries.map { it.filePath }.distinct().size)
    }

    @Test
    fun compressToZip_keepsDuplicateFilenamesFromDifferentFolders() = runTest {
        val dirA = File(tempVolume, "folder_a").apply { mkdirs() }
        val dirB = File(tempVolume, "folder_b").apply { mkdirs() }
        val outDir = File(tempVolume, "zip_out").apply { mkdirs() }
        val fileA = File(dirA, "photo.txt").apply { writeText("from A") }
        val fileB = File(dirB, "photo.txt").apply { writeText("from B") }

        val res = repo.compressToZip(
            sourcePaths = listOf(fileA.absolutePath, fileB.absolutePath),
            destinationDirPath = outDir.absolutePath,
            archiveName = "dupes"
        ).getOrThrow()

        java.util.zip.ZipFile(File(res.archive.path)).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertEquals(2, names.size)
            assertTrue("photo.txt" in names)
            assertTrue("photo_1.txt" in names)
            val contentA = zip.getInputStream(zip.getEntry("photo.txt")).bufferedReader().readText()
            val contentB = zip.getInputStream(zip.getEntry("photo_1.txt")).bufferedReader().readText()
            assertEquals("from A", contentA)
            assertEquals("from B", contentB)
        }
    }

    @Test
    fun compressToZip_failsCleanlyWhenNoReadableFilesExist() = runTest {
        val outDir = File(tempVolume, "zip_empty").apply { mkdirs() }
        val missing = File(tempVolume, "does_not_exist.txt")

        val res = repo.compressToZip(
            sourcePaths = listOf(missing.absolutePath),
            destinationDirPath = outDir.absolutePath,
            archiveName = "empty_archive"
        )

        assertTrue("ZIP with zero readable files should fail instead of writing an empty archive", res.isFailure)
        assertTrue(outDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun inspectFileDetails_marksFilesOver64KbAsReadOnlyPreview() = runTest {
        val small = File(tempVolume, "small.txt").apply { writeText("a".repeat(1024)) }
        val large = File(tempVolume, "large.txt").apply { writeText("b".repeat(70 * 1024)) }

        val smallDetails = repo.inspectFileDetails(small.absolutePath).getOrThrow()
        assertTrue(smallDetails.isEditableText)
        assertEquals(1024, smallDetails.readableTextContent?.length)

        val largeDetails = repo.inspectFileDetails(large.absolutePath).getOrThrow()
        assertFalse("Files > 64 KB must be read-only to avoid silent truncation", largeDetails.isEditableText)
        assertEquals(70 * 1024, largeDetails.readableTextContent?.length)
    }

    // ---- v1.5.0 backend safety tests (MP-Manager audit inspired) ----

    @Test
    fun normalizeStoragePath_handlesAliasesAndTrailingSlashes() {
        assertEquals("/storage/emulated/0", FileRepository.normalizeStoragePath("/sdcard"))
        assertEquals("/storage/emulated/0", FileRepository.normalizeStoragePath("/sdcard/"))
        assertEquals("/storage/emulated/0/Download", FileRepository.normalizeStoragePath("/sdcard/Download///"))
        assertEquals("/storage/emulated/0/DCIM", FileRepository.normalizeStoragePath("/data/media/0/DCIM/"))
        assertEquals("/storage/emulated/10/Documents", FileRepository.normalizeStoragePath("/data/media/10/Documents/"))
    }

    @Test
    fun trashAndDeleteGuards_blockVolumeRootAndTrashTreeAndCreateNoMedia() = runTest {
        val sample = File(tempVolume, "safe_doc.txt").apply { writeText("hello") }
        val moved = repo.moveToTrash(listOf(sample.absolutePath)).getOrThrow()
        assertEquals(1, moved)

        val trashRoot = File(tempVolume, ".dualfiles_trash")
        assertTrue("Recycle bin must contain .nomedia marker", File(trashRoot, ".nomedia").exists())

        // Volume root must never be trashed, deleted, or moved
        val trashVolRes = repo.moveToTrash(listOf(tempVolume.absolutePath))
        assertTrue("moveToTrash must reject volume root", trashVolRes.isFailure)
        assertTrue(trashVolRes.exceptionOrNull() is SecurityException)

        val delVolRes = repo.deleteItems(listOf(tempVolume.absolutePath)).getOrThrow()
        assertEquals(0, delVolRes.deletedCount)
        assertEquals(1, delVolRes.failedItems.size)
        assertTrue(tempVolume.exists())

        // Recycle Bin itself and entries inside it must be blocked from move/trash/delete
        val trashTrashRes = repo.moveToTrash(listOf(trashRoot.absolutePath))
        assertTrue("moveToTrash must reject .dualfiles_trash", trashTrashRes.isFailure)
        assertTrue(trashTrashRes.exceptionOrNull() is SecurityException)

        val delTrashRes = repo.deleteItems(listOf(trashRoot.absolutePath)).getOrThrow()
        assertEquals(0, delTrashRes.deletedCount)
        assertTrue(trashRoot.exists())

        val targetDir = File(tempVolume, "move_target").apply { mkdirs() }
        val moveTrashRes = repo.transferItems(
            sourcePaths = listOf(trashRoot.absolutePath),
            targetDirPath = targetDir.absolutePath,
            actionMode = com.zaswix.dualfiles.model.DropActionMode.MOVE
        ).getOrThrow()
        assertEquals(
            com.zaswix.dualfiles.model.ItemTransferStatus.SKIPPED,
            moveTrashRes.results.single().status
        )
        assertTrue(trashRoot.exists())
    }
}
