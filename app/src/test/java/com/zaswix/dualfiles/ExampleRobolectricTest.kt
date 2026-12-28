package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.SortOption
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name from context and verify dual file repository operations`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DualFiles", appName)

        val repo = FileRepository(context)
        val driveAFiles = repo.listFiles(
            dirPath = repo.driveADir.absolutePath,
            sortOption = SortOption.NAME_ASC,
            searchQuery = "",
            showHidden = false
        )
        assertTrue(driveAFiles.isEmpty())

        // Create a file in Drive A and move it to Drive B (simulating drag & drop move)
        val created = repo.createFile(
            parentPath = repo.driveADir.absolutePath,
            fileName = "drag_test.txt",
            content = "Drag and drop test payload"
        ).getOrThrow()
        assertTrue(File(created.path).exists())
        val afterCreate = repo.listFiles(
            dirPath = repo.driveADir.absolutePath,
            sortOption = SortOption.NAME_ASC,
            searchQuery = "",
            showHidden = false
        )
        assertTrue(afterCreate.any { it.name == "drag_test.txt" })

        val batchResult = repo.transferItems(
            sourcePaths = listOf(created.path),
            targetDirPath = repo.driveBDir.absolutePath,
            actionMode = DropActionMode.MOVE
        ).getOrThrow()
        val moveRecord = requireNotNull(batchResult.record)

        assertFalse(File(created.path).exists())
        val movedDestination = File(repo.driveBDir, "drag_test.txt")
        assertTrue(movedDestination.exists())

        // Undo the move and verify it returns to Drive A
        repo.undoTransfer(moveRecord).getOrThrow()
        assertTrue(File(created.path).exists())
        assertFalse(movedDestination.exists())
    }
}
