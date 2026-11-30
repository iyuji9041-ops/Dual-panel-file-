package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.ItemTransferStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileRepositorySafetyTest {

    private lateinit var context: Context
    private lateinit var tempVolume: File
    private lateinit var repo: FileRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempVolume = File(context.cacheDir, "safety_test_${UUID.randomUUID()}").apply { mkdirs() }
        repo = FileRepository(context, extraVolumeRoots = listOf(tempVolume))
    }

    @After
    fun tearDown() {
        tempVolume.deleteRecursively()
    }

    @Test
    fun `partial batch transfer completes valid items and skips invalid ones cleanly`() = runTest {
        val srcDir = File(tempVolume, "src").apply { mkdirs() }
        val dstDir = File(tempVolume, "dst").apply { mkdirs() }
        val file1 = File(srcDir, "one.txt").apply { writeText("hello 1") }
        val file2 = File(srcDir, "two.txt").apply { writeText("hello 2") }
        val alreadyInDst = File(dstDir, "already.txt").apply { writeText("stay") }

        val batch = repo.transferItems(
            sourcePaths = listOf(file1.absolutePath, alreadyInDst.absolutePath, file2.absolutePath),
            targetDirPath = dstDir.absolutePath,
            actionMode = DropActionMode.MOVE
        ).getOrThrow()

        assertNotNull(batch.record)
        assertEquals(2, batch.record!!.movedPairs.size)
        assertEquals(2, batch.results.count { it.status == ItemTransferStatus.DONE })
        assertEquals(1, batch.results.count { it.status == ItemTransferStatus.SKIPPED })
        assertTrue(batch.summaryMessage.contains("2 moved"))
        assertTrue(batch.summaryMessage.contains("1 skipped"))
        assertFalse(file1.exists())
        assertFalse(file2.exists())
        assertTrue(File(dstDir, "one.txt").exists())
        assertTrue(File(dstDir, "two.txt").exists())
        assertTrue(alreadyInDst.exists())
    }

    @Test
    fun `undo move restores under unique name when original path is occupied`() = runTest {
        val srcDir = File(tempVolume, "src_undo").apply { mkdirs() }
        val dstDir = File(tempVolume, "dst_undo").apply { mkdirs() }
        val original = File(srcDir, "notes.txt").apply { writeText("original content") }

        val batch = repo.transferItems(
            sourcePaths = listOf(original.absolutePath),
            targetDirPath = dstDir.absolutePath,
            actionMode = DropActionMode.MOVE
        ).getOrThrow()
        val record = requireNotNull(batch.record)

        // Occupy original path with new content
        original.writeText("new conflicting content")

        val msg = repo.undoTransfer(record).getOrThrow()
        assertTrue(msg.contains("restored", ignoreCase = true))
        assertEquals("new conflicting content", original.readText())
        val restored = File(srcDir, "notes (restored).txt")
        assertTrue(restored.exists())
        assertEquals("original content", restored.readText())
    }

    @Test
    fun `undo copy deletes untouched copy and preserves user-edited copy`() = runTest {
        val srcDir = File(tempVolume, "src_copy_undo").apply { mkdirs() }
        val dstDir = File(tempVolume, "dst_copy_undo").apply { mkdirs() }
        val f1 = File(srcDir, "a.txt").apply { writeText("alpha") }
        val f2 = File(srcDir, "b.txt").apply { writeText("beta") }

        val batch = repo.transferItems(
            sourcePaths = listOf(f1.absolutePath, f2.absolutePath),
            targetDirPath = dstDir.absolutePath,
            actionMode = DropActionMode.COPY
        ).getOrThrow()
        val record = requireNotNull(batch.record)

        val copiedA = File(dstDir, "a.txt")
        val copiedB = File(dstDir, "b.txt")
        assertTrue(copiedA.exists())
        assertTrue(copiedB.exists())

        // User edits copiedB
        copiedB.writeText("beta edited by user!")
        copiedB.setLastModified(System.currentTimeMillis() + 5000)

        val msg = repo.undoTransfer(record).getOrThrow()
        assertFalse(copiedA.exists())
        assertTrue(copiedB.exists())
        assertTrue(msg.contains("kept 1 modified", ignoreCase = true))
    }

    @Test
    fun `extractZipArchive rejects prefix sibling traversal and cleans temp folder`() = runTest {
        val zipFile = File(tempVolume, "Photos.zip")
        val targetDir = File(tempVolume, "extract_here").apply { mkdirs() }
        val evilSibling = File(targetDir, "Photos_evil/x")

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("ok.txt"))
            zos.write("safe".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("../Photos_evil/x"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }

        val result = repo.extractZipArchive(zipFile.absolutePath, targetDir.absolutePath)
        assertTrue("Expected prefix-sibling entry to be rejected", result.isFailure)
        assertFalse(evilSibling.exists())
        assertFalse(File(targetDir, "Photos").exists())
        assertTrue(targetDir.listFiles().orEmpty().none { it.name.endsWith(".part") })
    }

    @Test
    fun `compressToZip inside target folder skips its own output file`() = runTest {
        val folder = File(tempVolume, "pack_me").apply { mkdirs() }
        File(folder, "doc.txt").writeText("some text")

        val compressResult = repo.compressToZip(
            sourcePaths = listOf(folder.absolutePath),
            destinationDirPath = folder.absolutePath,
            archiveName = "bundle"
        ).getOrThrow()

        val archiveFile = File(compressResult.archive.path)
        assertTrue(archiveFile.exists())
        ZipFile(archiveFile).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertTrue(names.any { it == "pack_me/doc.txt" })
            assertFalse(names.any { it.endsWith(".zip") || it.endsWith(".part") })
        }
    }

    @Test
    fun `trash stores on same volume and restores dotted folder name as v1_2 (restored)`() = runTest {
        val workDir = File(tempVolume, "releases").apply { mkdirs() }
        val folder = File(workDir, "v1.2").apply { mkdirs() }
        File(folder, "notes.txt").writeText("release notes")

        val movedCount = repo.moveToTrash(listOf(folder.absolutePath)).getOrThrow()
        assertEquals(1, movedCount)
        assertFalse(folder.exists())

        val sameVolTrash = File(tempVolume, ".dualfiles_trash")
        assertTrue(sameVolTrash.exists())

        val trashEntries = repo.listTrash()
        val entry = trashEntries.first { it.name == "v1.2" }

        // Recreate a colliding 'v1.2' folder so restore must append ' (restored)'
        File(workDir, "v1.2").mkdirs()

        val restoredPath = repo.restoreFromTrash(entry.id).getOrThrow()
        assertEquals(File(workDir, "v1.2 (restored)").absolutePath, restoredPath)
        assertTrue(File(restoredPath, "notes.txt").exists())
    }

    @Test
    fun `name validator rejects illegal names and renameItem supports case-only rename`() = runTest {
        listOf("", "   ", ".", "..", "a\u0000b", "trailing.", "trailing ", "a".repeat(256)).forEach { bad ->
            val r = runCatching { FileRepository.validateFileName(bad) }
            assertTrue("Expected '$bad' to be rejected", r.isFailure)
        }

        val dir = File(tempVolume, "rename_dir").apply { mkdirs() }
        val file = File(dir, "Readme.txt").apply { writeText("hi") }

        val renamed = repo.renameItem(file.absolutePath, "README.TXT").getOrThrow()
        assertEquals("README.TXT", renamed.name)
        assertTrue(File(dir, "README.TXT").exists())
    }

    @Test
    fun `deleteItems returns per-item failures`() = runTest {
        val dir = File(tempVolume, "del_dir").apply { mkdirs() }
        val existing = File(dir, "bye.txt").apply { writeText("bye") }
        val missing = File(dir, "nope.txt")

        val res = repo.deleteItems(listOf(existing.absolutePath, missing.absolutePath)).getOrThrow()
        assertEquals(1, res.deletedCount)
        assertEquals(1, res.failedItems.size)
        assertFalse(existing.exists())
    }
}
