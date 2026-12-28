package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

/** v1.4.0: real-storage defaults, sandbox detection and the media-index hook. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyUseFixesTest {

    private lateinit var context: Context
    private lateinit var tempVolume: File
    private lateinit var repo: FileRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempVolume = File(context.cacheDir, "daily_${UUID.randomUUID()}").apply { mkdirs() }
        repo = FileRepository(context, extraVolumeRoots = listOf(tempVolume))
    }

    @After
    fun tearDown() {
        tempVolume.deleteRecursively()
    }

    @Test
    fun storageRoots_neverEmpty_andNoMoreDriveAB() {
        val roots = repo.getStorageRoots()
        assertTrue(roots.isNotEmpty())
        assertTrue(roots.none { it.title.startsWith("Storage Drive") })
        assertTrue(roots.none { it.id == "storage_a" || it.id == "storage_b" })
    }

    @Test
    fun noDemoFoldersAreCreatedOnStartup() {
        val sandbox = repo.driveADir
        listOf("Photos", "Videos", "Documents", "Downloads").forEach {
            assertFalse(File(sandbox, it).exists())
        }
    }

    @Test
    fun sandboxPathDetection() {
        assertTrue(repo.isAppSandboxPath(repo.driveADir.absolutePath))
        assertTrue(repo.isAppSandboxPath(File(repo.driveBDir, "Backup").absolutePath))
        assertFalse(repo.isAppSandboxPath("/storage/emulated/0/Download"))
    }

    @Test
    fun notifyMediaChanged_neverThrows_evenForMissingPaths() {
        repo.notifyMediaChanged(
            listOf(
                File(tempVolume, "missing.jpg").absolutePath,
                "/storage/emulated/0/Android/data/x/secret.jpg",
                File(tempVolume, ".dualfiles_trash/abc/file.jpg").absolutePath
            )
        )
    }
}
