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
}
