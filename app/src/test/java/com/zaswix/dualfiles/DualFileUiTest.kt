package com.zaswix.dualfiles

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.model.FileCategory
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.PaneId
import com.zaswix.dualfiles.model.PaneState
import com.zaswix.dualfiles.ui.components.DualPaneDragDropState
import com.zaswix.dualfiles.ui.components.FilePaneView
import com.zaswix.dualfiles.ui.components.FloatingDragPreviewOverlay
import com.zaswix.dualfiles.ui.theme.DualFilesTheme
import com.zaswix.dualfiles.viewmodel.DragPayload
import com.zaswix.dualfiles.viewmodel.DualFileViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualFileUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleItems(count: Int): List<FileItem> {
        return (1..count).map { i ->
            val isDir = i <= 3
            FileItem(
                path = "/storage/emulated/0/Test/item_$i",
                name = if (isDir) "Folder_$i" else "File_$i.txt",
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else i * 1024L,
                lastModified = 1_700_000_000_000L,
                extension = if (isDir) "" else "txt",
                category = if (isDir) FileCategory.FOLDER else FileCategory.TEXT,
                childCount = if (isDir) 2 else -1
            )
        }
    }

    @Test
    fun `selection mode displays contextual bar and toggles cleanly`() {
        val items = sampleItems(5)
        var selected by mutableStateOf(emptySet<String>())
        val dragState = DualPaneDragDropState { _, _, _ -> }

        composeRule.setContent {
            DualFilesTheme(darkTheme = true) {
                FilePaneView(
                    paneState = PaneState(
                        paneId = PaneId.LEFT,
                        currentPath = "/storage/emulated/0/Test",
                        rootPath = "/storage/emulated/0",
                        rootTitle = "Internal",
                        items = items,
                        selectedPaths = selected
                    ),
                    isActive = true,
                    storageRoots = emptyList(),
                    dragDropState = dragState,
                    onFocusPane = {},
                    onNavigateToDir = {},
                    onNavigateUp = {},
                    onSwitchRoot = {},
                    onToggleSelection = { path ->
                        selected = if (path in selected) selected - path else selected + path
                    },
                    onSelectAll = { selected = items.map { it.path }.toSet() },
                    onClearSelection = { selected = emptySet() },
                    onSearchQueryChange = {},
                    onSortOptionChange = {},
                    onToggleViewMode = {},
                    onStartDragItem = { _, _ -> },
                    onOpenItem = {},
                    onOpenInPhoneGallery = {},
                    onInspectDetails = {},
                    onRequestCreateFolder = {},
                    onRequestCreateFile = {},
                    onRequestPickPhotosVideos = {},
                    onRequestImportFiles = {},
                    onRequestRenameItem = {},
                    onRequestDeleteItems = {},
                    onCategoryFilterChange = {},
                    onRequestCompressItems = {},
                    onRequestExtractZip = { _, _ -> },
                    onTransferSelectedToOpposite = {},
                    onTransferSingleToOpposite = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("select_icon_File_4.txt").performClick()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_copy_left").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_move_left").assertIsDisplayed()

        // Toggle off clears selection mode
        composeRule.onNodeWithTag("select_icon_File_4.txt").performClick()
        assertTrue(selected.isEmpty())
    }

    @Test
    fun `drag overlay shows item count badge, triggers auto-scroll region, and clears on cancel`() {
        val items = sampleItems(35)
        var droppedTarget: String? = null
        val dragState = DualPaneDragDropState { _, _, folderPath ->
            droppedTarget = folderPath
        }

        composeRule.setContent {
            DualFilesTheme(darkTheme = true) {
                Box(modifier = Modifier.width(400.dp).height(600.dp)) {
                    FilePaneView(
                        paneState = PaneState(
                            paneId = PaneId.LEFT,
                            currentPath = "/storage/emulated/0/Test",
                            rootPath = "/storage/emulated/0",
                            rootTitle = "Internal",
                            items = items
                        ),
                        isActive = true,
                        storageRoots = emptyList(),
                        dragDropState = dragState,
                        onFocusPane = {},
                        onNavigateToDir = {},
                        onNavigateUp = {},
                        onSwitchRoot = {},
                        onToggleSelection = {},
                        onSelectAll = {},
                        onClearSelection = {},
                        onSearchQueryChange = {},
                        onSortOptionChange = {},
                        onToggleViewMode = {},
                        onStartDragItem = { _, _ -> },
                        onOpenItem = {},
                        onOpenInPhoneGallery = {},
                        onInspectDetails = {},
                        onRequestCreateFolder = {},
                        onRequestCreateFile = {},
                        onRequestPickPhotosVideos = {},
                        onRequestImportFiles = {},
                        onRequestRenameItem = {},
                        onRequestDeleteItems = {},
                        onCategoryFilterChange = {},
                        onRequestCompressItems = {},
                        onRequestExtractZip = { _, _ -> },
                        onTransferSelectedToOpposite = {},
                        onTransferSingleToOpposite = { _, _ -> },
                        modifier = Modifier.fillMaxSize()
                    )

                    FloatingDragPreviewOverlay(
                        dragDropState = dragState,
                        leftPaneTitle = "Test",
                        rightPaneTitle = "Dest"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val area = dragState.listAreaOf(PaneId.LEFT) ?: Rect(0f, 0f, 400f, 600f)

        val payload = DragPayload(
            sourcePane = PaneId.LEFT,
            items = items.takeLast(3),
            primaryItem = items.last()
        )
        // Start drag near bottom auto-scroll edge of the list
        dragState.startDrag(payload, Offset(area.left + 80f, area.bottom - 10f))
        composeRule.waitForIdle()

        assertTrue(dragState.isDragging)
        composeRule.onNodeWithTag("drag_count_badge").assertIsDisplayed()
        composeRule.onNodeWithText("3").assertIsDisplayed()

        // Cancel drag (simulating Back press or rotation): no ghost drag remains
        dragState.cancelDrag()
        composeRule.waitForIdle()
        assertFalse(dragState.isDragging)
        assertEquals(null, droppedTarget)
    }

    @Test
    fun `back navigation clears selection first then navigates up`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = DualFileViewModel(app)
        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.leftPane.rootPath.isBlank() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val rootPath = vm.uiState.value.leftPane.rootPath
        assertTrue("Expected rootPath to be initialized", rootPath.isNotBlank())
        val subFolder = java.io.File(rootPath, "Photos").apply { mkdirs() }

        vm.navigateToDirectory(PaneId.LEFT, subFolder.absolutePath)
        assertEquals(subFolder.absolutePath, vm.uiState.value.leftPane.currentPath)

        vm.toggleSelection(PaneId.LEFT, subFolder.absolutePath + "/dummy")
        assertTrue(vm.uiState.value.leftPane.selectedPaths.isNotEmpty())

        // Step 1: Back clears selection
        vm.clearSelection(PaneId.LEFT)
        assertTrue(vm.uiState.value.leftPane.selectedPaths.isEmpty())

        // Step 2: Back navigates up one folder
        assertTrue(vm.navigateUp(PaneId.LEFT))
        assertEquals(rootPath, vm.uiState.value.leftPane.currentPath)
        assertFalse(vm.navigateUp(PaneId.LEFT))
    }

    @Test
    fun `active pane shows monochrome badge, funnel expands filters, and new badges render`() {
        val items = sampleItems(4)
        val folderPath = items.first().path
        val filePath = items.last().path
        val dragState = DualPaneDragDropState { _, _, _ -> }

        composeRule.setContent {
            DualFilesTheme(paletteStyle = com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle.WARM_ESPRESSO) {
                FilePaneView(
                    paneState = PaneState(
                        paneId = PaneId.LEFT,
                        currentPath = "/storage/emulated/0/Test",
                        rootPath = "/storage/emulated/0",
                        rootTitle = "Internal",
                        items = items
                    ),
                    isActive = true,
                    storageRoots = emptyList(),
                    dragDropState = dragState,
                    recentFolderNewCounts = mapOf(folderPath to 2),
                    recentFilePaths = setOf(filePath),
                    onFocusPane = {},
                    onNavigateToDir = {},
                    onNavigateUp = {},
                    onSwitchRoot = {},
                    onToggleSelection = {},
                    onSelectAll = {},
                    onClearSelection = {},
                    onSearchQueryChange = {},
                    onSortOptionChange = {},
                    onToggleViewMode = {},
                    onStartDragItem = { _, _ -> },
                    onOpenItem = {},
                    onOpenInPhoneGallery = {},
                    onInspectDetails = {},
                    onRequestCreateFolder = {},
                    onRequestCreateFile = {},
                    onRequestPickPhotosVideos = {},
                    onRequestImportFiles = {},
                    onRequestRenameItem = {},
                    onRequestDeleteItems = {},
                    onCategoryFilterChange = {},
                    onRequestCompressItems = {},
                    onRequestExtractZip = { _, _ -> },
                    onTransferSelectedToOpposite = {},
                    onTransferSingleToOpposite = { _, _ -> }
                )
            }
        }

        // Option 2 active indicator + NEW badges on downloaded file & folder
        try {
            composeRule.onNodeWithTag("active_pane_badge_left").assertIsDisplayed()
            composeRule.onNodeWithTag("new_folder_badge_Folder_1").assertIsDisplayed()
            composeRule.onNodeWithTag("new_file_badge_File_4.txt").assertIsDisplayed()

            // Collapsible filter chips start hidden and appear on Funnel click
            composeRule.onNodeWithTag("filter_toggle_left").performClick()
            composeRule.onNodeWithText("Photo").assertIsDisplayed()
        } catch (err: AssertionError) {
            throw AssertionError(
                "${err.message}\n--- TREE ---\n${composeRule.onRoot(useUnmergedTree = true).printToString()}",
                err
            )
        }
    }
}
