package com.zaswix.dualfiles

import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.model.DropActionMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DualFilesInstrumentedTest {

    @Test
    fun `application id matches release package and manifest omits internet permission`() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.zaswix.dualfiles", BuildConfig.APPLICATION_ID)
        assertEquals("com.zaswix.dualfiles", appContext.packageName)

        val pkgInfo = if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(appContext.packageName, PackageManager.GET_PERMISSIONS)
        }
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse("INTERNET permission must not be present", "android.permission.INTERNET" in requested)
    }

    @Test
    fun `fileprovider blocks private files and shares user storage transfers safely on device`() = runBlocking {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val privateFile = File(appContext.filesDir, "private_guard_${UUID.randomUUID()}.txt").apply {
            writeText("secret")
        }
        try {
            val privateUriAttempt = runCatching {
                FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", privateFile)
            }
            assertTrue("FileProvider must reject app-private filesDir", privateUriAttempt.isFailure)
        } finally {
            privateFile.delete()
        }

        val extBase = appContext.getExternalFilesDir(null) ?: return@runBlocking
        val tempRoot = File(extBase, "instr_test_${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val repo = FileRepository(appContext, extraVolumeRoots = listOf(tempRoot))
            val srcDir = File(tempRoot, "src").apply { mkdirs() }
            val dstDir = File(tempRoot, "dst").apply { mkdirs() }
            val srcFile = File(srcDir, "device_sample.txt").apply { writeText("dualfiles-on-device") }

            val result = repo.transferItems(
                sourcePaths = listOf(srcFile.absolutePath),
                targetDirPath = dstDir.absolutePath,
                actionMode = DropActionMode.COPY
            ).getOrThrow()

            val copied = File(dstDir, "device_sample.txt")
            assertTrue(copied.exists())
            assertEquals("dualfiles-on-device", copied.readText())
            assertNotNull(result.record)

            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                copied
            )
            assertNotNull(uri)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
