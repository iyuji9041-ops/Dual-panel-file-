package com.zaswix.dualfiles

import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.data.OperationManager
import com.zaswix.dualfiles.model.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FileNameValidatorAndModelTest {

    @Test
    fun `validateFileName accepts valid names including unicode`() {
        assertEquals("report_2026.pdf", FileRepository.validateFileName("report_2026.pdf"))
        assertEquals("दस्तावेज़.txt", FileRepository.validateFileName("दस्तावेज़.txt"))
        assertEquals("v1.2 (final)", FileRepository.validateFileName("v1.2 (final)"))
    }

    @Test
    fun `validateFileName rejects traversal empty fat illegal chars and overlong utf8 names`() {
        val invalidInputs = listOf(
            "",
            "   ",
            ".",
            "..",
            "a/b.txt",
            "a\\b.txt",
            "bad:name.txt",
            "bad*name.txt",
            "bad?name.txt",
            "bad\"name.txt",
            "bad<name>.txt",
            "bad|name.txt",
            "trailingdot.",
            "trailingspace ",
            "null\u0000byte.txt",
            "ctrl\u0007char.txt",
            "x".repeat(256)
        )

        for (candidate in invalidInputs) {
            val result = runCatching { FileRepository.validateFileName(candidate) }
            assertTrue("Expected '$candidate' to be rejected", result.isFailure)
        }
    }

    @Test
    fun `resolveRestoredFile preserves extension and handles dotted folder names`() {
        val tempRoot = createTempDirCompat("restore_name_test")
        try {
            File(tempRoot, "notes.txt").writeText("existing")
            val restoredFile = FileRepository.resolveRestoredFile(tempRoot, "notes.txt", isDirectory = false)
            assertEquals("notes (restored).txt", restoredFile.name)

            File(tempRoot, "v1.2").mkdirs()
            val restoredFolder = FileRepository.resolveRestoredFile(tempRoot, "v1.2", isDirectory = true)
            assertEquals("v1.2 (restored)", restoredFolder.name)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `pathsOverlap detects same ancestor child and disjoint trees`() {
        assertTrue(OperationManager.pathsOverlap(setOf("/storage/emulated/0/A"), setOf("/storage/emulated/0/A/sub")))
        assertTrue(OperationManager.pathsOverlap(setOf("/storage/emulated/0/A/sub"), setOf("/storage/emulated/0/A")))
        assertTrue(OperationManager.pathsOverlap(setOf("/storage/emulated/0/A"), setOf("/storage/emulated/0/A")))
        assertFalse(OperationManager.pathsOverlap(setOf("/storage/emulated/0/A"), setOf("/storage/emulated/0/AB")))
        assertFalse(OperationManager.pathsOverlap(setOf("/storage/emulated/0/Downloads"), setOf("/storage/emulated/0/Music")))
    }

    @Test
    fun `formatBytes formats bytes kilobytes megabytes and gigabytes`() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 MB", formatBytes(1536L * 1024L))
        assertEquals("2.0 GB", formatBytes(2L * 1024L * 1024L * 1024L))
    }

    private fun createTempDirCompat(prefix: String): File {
        val base = File(System.getProperty("java.io.tmpdir") ?: ".", "${prefix}_${System.nanoTime()}")
        base.mkdirs()
        return base
    }
}
