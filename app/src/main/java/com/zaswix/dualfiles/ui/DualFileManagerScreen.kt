package com.zaswix.dualfiles.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaswix.dualfiles.R
import com.zaswix.dualfiles.ui.theme.LocalPillUiColors
import com.zaswix.dualfiles.data.OperationManager
import com.zaswix.dualfiles.model.DockBehaviorMode
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.ItemTransferStatus
import com.zaswix.dualfiles.model.PaneId
import com.zaswix.dualfiles.model.SplitOrientation
import com.zaswix.dualfiles.ui.components.ApkInstallDialog
import com.zaswix.dualfiles.ui.components.CompressZipDialog
import com.zaswix.dualfiles.ui.components.ConflictResolutionDialog
import com.zaswix.dualfiles.ui.components.CreateFileFromTemplateDialog
import com.zaswix.dualfiles.ui.components.CreateFolderDialog
import com.zaswix.dualfiles.ui.components.DockBehaviorDialog
import com.zaswix.dualfiles.ui.components.DropCopyOrMovePromptDialog
import com.zaswix.dualfiles.ui.components.FileInspectorModalSheet
import com.zaswix.dualfiles.ui.components.FilePaneView
import com.zaswix.dualfiles.ui.components.FloatingDragPreviewOverlay
import com.zaswix.dualfiles.ui.components.MediaGalleryViewerOverlay
import com.zaswix.dualfiles.ui.components.OperationDetailsDialog
import com.zaswix.dualfiles.ui.components.OperationProgressCard
import com.zaswix.dualfiles.ui.components.RecentDownloadsModalSheet
import com.zaswix.dualfiles.ui.components.RecycleBinDialog
import com.zaswix.dualfiles.ui.components.RenameItemDialog
import com.zaswix.dualfiles.ui.components.ThemePickerDialog
import com.zaswix.dualfiles.ui.components.TransferHistoryModalSheet
import com.zaswix.dualfiles.ui.components.rememberDualPaneDragDropState
import com.zaswix.dualfiles.viewmodel.DualFileViewModel
import java.io.File

@Composable
fun DualFileManagerScreen(
    viewModel: DualFileViewModel,
    isDarkTheme: Boolean
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Dialog states
    var createFolderTargetPane by remember { mutableStateOf<PaneId?>(null) }
    var createFileTargetPane by remember { mutableStateOf<PaneId?>(null) }
    var renameTargetItem by remember { mutableStateOf<FileItem?>(null) }
    var compressTarget by remember { mutableStateOf<Pair<PaneId, List<String>>?>(null) }
    var safImportTargetPane by remember { mutableStateOf(PaneId.LEFT) }
    var mediaPickerTargetPane by remember { mutableStateOf(PaneId.LEFT) }
    var safTreeTargetPane by remember { mutableStateOf(PaneId.LEFT) }
    val screenContext = LocalContext.current

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                screenContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.grantSafTreeForPane(safTreeTargetPane, treeUri.toString())
        }
    }

    // SAF General File Picker
    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFilesFromSaf(safImportTargetPane, uris)
        }
    }

    // Zero-Permission Android Photo & Video Picker
    val photoVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFilesFromSaf(mediaPickerTargetPane, uris)
        }
    }

    val dragDropState = rememberDualPaneDragDropState { payload, targetPane, targetFolderPath ->
        viewModel.onDropItems(
            payload = payload,
            targetPaneId = targetPane,
            targetFolderOverridePath = targetFolderPath
        )
    }

    // Never leave a ghost drag on rotation or screen disposal.
    DisposableEffect(dragDropState) {
        onDispose { dragDropState.cancelDrag() }
    }

    val activePaneState = uiState.pane(uiState.activePane)
    var showRunningOpsExitConfirm by remember { mutableStateOf(false) }
    val hasRunningOps = uiState.activeOperations.isNotEmpty()
    val canHandleBack = dragDropState.isDragging ||
        activePaneState.selectedPaths.isNotEmpty() ||
        activePaneState.breadcrumbs.size > 1 ||
        activePaneState.safTreeUri != null ||
        hasRunningOps

    BackHandler(enabled = canHandleBack) {
        when {
            dragDropState.isDragging -> dragDropState.cancelDrag()
            activePaneState.selectedPaths.isNotEmpty() -> viewModel.clearSelection(uiState.activePane)
            activePaneState.breadcrumbs.size > 1 || activePaneState.safTreeUri != null ->
                viewModel.navigateUp(uiState.activePane)
            hasRunningOps -> showRunningOpsExitConfirm = true
        }
    }

    // Status snackbar with Undo & Details actions
    val hasOperationDetails = uiState.lastOperationDetails.any { it.status != ItemTransferStatus.DONE }
    LaunchedEffect(uiState.statusMessage, uiState.latestUndoRecord, hasOperationDetails) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        val hasUndo = uiState.latestUndoRecord != null
        val duration = if (hasOperationDetails || hasUndo) SnackbarDuration.Long else SnackbarDuration.Short
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (hasUndo) "Undo" else if (hasOperationDetails) "Details" else null,
            duration = duration
        )
        when {
            result == SnackbarResult.ActionPerformed && hasUndo -> viewModel.undoLatestTransfer()
            result == SnackbarResult.ActionPerformed && hasOperationDetails -> viewModel.setOperationDetailsVisible(true)
            else -> viewModel.clearStatusMessage()
        }
    }

    var showRecycleBin by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showDockModeDialog by remember { mutableStateOf(false) }
    var showRecentDownloadsSheet by remember { mutableStateOf(false) }
    var dockCollapsed by remember { mutableStateOf(false) }
    var isResizeMode by remember { mutableStateOf(false) }
    val pillColors = LocalPillUiColors.current
    val isFloatingOverlay = uiState.dockBehaviorMode != DockBehaviorMode.DOCKED

    LaunchedEffect(uiState.splitOrientation) {
        if (uiState.splitOrientation == SplitOrientation.VERTICAL) {
            isResizeMode = false
        }
    }

    // Expand auto-hidden dock whenever user leaves autohide mode or selects items.
    LaunchedEffect(uiState.dockBehaviorMode, activePaneState.selectedPaths.isNotEmpty()) {
        if (uiState.dockBehaviorMode != DockBehaviorMode.AUTOHIDE || activePaneState.selectedPaths.isNotEmpty()) {
            dockCollapsed = false
        }
    }

    val handleScrollDelta: (Float) -> Unit = { deltaY ->
        if (uiState.dockBehaviorMode == DockBehaviorMode.AUTOHIDE) {
            if (deltaY > 14f && !dockCollapsed) {
                dockCollapsed = true
            } else if (deltaY < -10f && dockCollapsed) {
                dockCollapsed = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pillColors.canvas)
            .drawBehind {
                if (pillColors.hasAmbientMesh) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2893C5FD), Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.18f),
                            radius = size.maxDimension * 0.48f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x20A3C4BC), Color.Transparent),
                            center = Offset(size.width * 0.84f, size.height * 0.82f),
                            radius = size.maxDimension * 0.50f
                        )
                    )
                }
            }
    ) {
        Scaffold(
            // Explicitly handle Android 16 / 17 safe drawing insets so nothing clips or sticks to edges
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                        )
                        .padding(bottom = if (isFloatingOverlay && !dockCollapsed) 66.dp else 0.dp)
                ) { data ->
                    val hasUndo = uiState.latestUndoRecord != null
                    Snackbar(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        action = {
                            Row {
                                if (hasOperationDetails) {
                                    TextButton(onClick = {
                                        viewModel.setOperationDetailsVisible(true)
                                        data.dismiss()
                                    }) {
                                        Text("Details", color = MaterialTheme.colorScheme.inversePrimary)
                                    }
                                }
                                if (hasUndo) {
                                    TextButton(onClick = { data.performAction() }) {
                                        Text("Undo", color = MaterialTheme.colorScheme.inversePrimary)
                                    }
                                }
                            }
                        }
                    ) {
                        Text(data.visuals.message)
                    }
                }
            },
            topBar = {
                val activeSelCount = activePaneState.selectedPaths.size
                DualFilesTopControlBar(
                    activePath = activePaneState.currentPath,
                    activeRootTitle = activePaneState.rootTitle,
                    activeDriveBadge = if (activeSelCount > 0) {
                        "$activeSelCount selected"
                    } else if (uiState.activePane == PaneId.LEFT) {
                        "Left"
                    } else {
                        "Right"
                    },
                    hasSelectionBadge = activeSelCount > 0,
                    itemCount = activePaneState.items.size,
                    recentDownloadCount = uiState.recentDownloads.size,
                    splitOrientation = uiState.splitOrientation,
                    isResizeMode = isResizeMode,
                    transferCount = uiState.transferHistory.size,
                    isDarkTheme = isDarkTheme,
                    onOpenRecentDownloads = { showRecentDownloadsSheet = true },
                    onQuickAddMedia = {
                        mediaPickerTargetPane = uiState.activePane
                        photoVideoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onToggleSplitOrientation = viewModel::toggleSplitOrientation,
                    onToggleResizeMode = { isResizeMode = !isResizeMode },
                    onOpenThemePicker = { showThemePicker = true },
                    onOpenDockModeDialog = { showDockModeDialog = true },
                    onOpenTransferLog = { viewModel.setTransferLogVisible(true) },
                    onOpenRecycleBin = {
                        viewModel.refreshTrash()
                        showRecycleBin = true
                    },
                    onToggleTheme = viewModel::toggleDarkTheme
                )
            },
            bottomBar = {
                if (!isFloatingOverlay) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        uiState.activeOperations.firstOrNull()?.let { primaryOp ->
                            OperationProgressCard(
                                progress = primaryOp,
                                queuedCount = (uiState.activeOperations.size - 1).coerceAtLeast(0),
                                onCancel = { viewModel.cancelOperation(primaryOp.operationId) },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        val transferBusy = OperationManager.pathsOverlap(activePaneState.selectedPaths, uiState.busyPaths)
                        DualBottomActionBar(
                            activeHasSelection = activePaneState.selectedPaths.isNotEmpty(),
                            transferEnabled = !transferBusy,
                            activePaneTitle = uiState.activePane.title,
                            isFloatingStyle = false,
                            onUp = { viewModel.navigateUp(uiState.activePane) },
                            onTransfer = { viewModel.requestBridgeTransferPrompt(uiState.activePane) },
                            onNewFolder = { createFolderTargetPane = uiState.activePane },
                            onNewFile = { createFileTargetPane = uiState.activePane },
                            onImportFiles = {
                                safImportTargetPane = uiState.activePane
                                safDocumentLauncher.launch(arrayOf("*/*"))
                            },
                            onMirror = viewModel::mirrorActivePaneToOpposite,
                            onSwap = viewModel::swapPanes
                        )
                    }
                }
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                    )
            ) {
                val isWideLayout = maxWidth >= 680.dp
                LaunchedEffect(isWideLayout) {
                    viewModel.applyResponsiveSplitDefault(isWideLayout)
                }

                var splitFraction by remember { mutableFloatStateOf(0.5f) }
                val density = LocalDensity.current
                val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
                val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                val bottomClearance = if (isFloatingOverlay) 72.dp else 0.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 0.dp, vertical = 0.dp)
                ) {
                    if (uiState.splitOrientation == SplitOrientation.VERTICAL) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            FilePaneView(
                                paneState = uiState.leftPane,
                                isActive = uiState.activePane == PaneId.LEFT,
                                storageRoots = uiState.storageRoots,
                                dragDropState = dragDropState,
                                busyPaths = uiState.busyPaths,
                                recentFolderNewCounts = uiState.recentFolderNewCounts,
                                recentFilePaths = uiState.recentFilePaths,
                                onListScrollDelta = handleScrollDelta,
                                onFocusPane = { viewModel.setActivePane(PaneId.LEFT) },
                                onNavigateToDir = { viewModel.navigateToDirectory(PaneId.LEFT, it) },
                                onNavigateUp = { viewModel.navigateUp(PaneId.LEFT) },
                                onSwitchRoot = { viewModel.switchStorageRoot(PaneId.LEFT, it) },
                                onToggleSelection = { viewModel.toggleSelection(PaneId.LEFT, it) },
                                onSelectAll = { viewModel.selectAllInPane(PaneId.LEFT) },
                                onClearSelection = { viewModel.clearSelection(PaneId.LEFT) },
                                onSearchQueryChange = { viewModel.updateSearchQuery(PaneId.LEFT, it) },
                                onSortOptionChange = { viewModel.updateSortOption(PaneId.LEFT, it) },
                                onToggleViewMode = { viewModel.toggleViewLayoutMode(PaneId.LEFT) },
                                onStartDragItem = { item, startOffset ->
                                    val payload = viewModel.buildDragPayload(PaneId.LEFT, item)
                                    dragDropState.startDrag(payload, startOffset)
                                },
                                onOpenItem = { item ->
                                    viewModel.openFileOrMedia(PaneId.LEFT, item)
                                },
                                onOpenInPhoneGallery = { item ->
                                    viewModel.openInPhoneGalleryApp(item.path)
                                },
                                onInspectDetails = viewModel::openFileInspector,
                                onRequestInstallApk = viewModel::requestInstallApk,
                                onRequestCreateFolder = { createFolderTargetPane = PaneId.LEFT },
                                onRequestCreateFile = { createFileTargetPane = PaneId.LEFT },
                                onRequestPickPhotosVideos = {
                                    mediaPickerTargetPane = PaneId.LEFT
                                    photoVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRequestImportFiles = {
                                    safImportTargetPane = PaneId.LEFT
                                    safDocumentLauncher.launch(arrayOf("*/*"))
                                },
                                onRequestRenameItem = { renameTargetItem = it },
                                onRequestDeleteItems = { viewModel.deleteItemsInPane(PaneId.LEFT, it) },
                                onCategoryFilterChange = { viewModel.setCategoryFilter(PaneId.LEFT, it) },
                                onCategoryScopeToggle = { viewModel.toggleCategoryScope(PaneId.LEFT) },
                                onShowInFolder = { viewModel.showItemInFolder(PaneId.LEFT, it.path) },
                                onRequestCompressItems = { paths ->
                                    compressTarget = PaneId.LEFT to paths
                                },
                                onRequestExtractZip = { zipItem, toOpposite ->
                                    viewModel.extractZip(PaneId.LEFT, zipItem, toOpposite)
                                },
                                onTransferSelectedToOpposite = { mode ->
                                    viewModel.transferSelectedToOppositePane(PaneId.LEFT, mode)
                                },
                                onTransferSingleToOpposite = { item, mode ->
                                    viewModel.transferSingleItemToOppositePane(PaneId.LEFT, item, mode)
                                },
                                onRefreshPane = { viewModel.refreshPane(PaneId.LEFT) },
                                onToggleShowHidden = { viewModel.toggleShowHidden(PaneId.LEFT) },
                                onRequestFolderCount = { path -> viewModel.requestChildCount(PaneId.LEFT, path) },
                                onGrantSafReadOnly = {
                                    safTreeTargetPane = PaneId.LEFT
                                    safTreeLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(splitFraction)
                            )

                            // Interactive Frosted Matte Center Transfer Bridge (Vertical Split)
                            CenterTransferBridgeHorizontal(
                                leftSelectedCount = uiState.leftPane.selectedPaths.size,
                                rightSelectedCount = uiState.rightPane.selectedPaths.size,
                                onTransferAToB = {
                                    viewModel.requestBridgeTransferPrompt(PaneId.LEFT)
                                },
                                onTransferBToA = {
                                    viewModel.requestBridgeTransferPrompt(PaneId.RIGHT)
                                },
                                onMirrorActiveToOpposite = viewModel::mirrorActivePaneToOpposite,
                                onResetSplitRatio = { splitFraction = 0.5f },
                                onDragSplitDelta = { deltaY ->
                                    splitFraction = (splitFraction + (deltaY / totalHeightPx))
                                        .coerceIn(0.28f, 0.72f)
                                }
                            )

                            FilePaneView(
                                paneState = uiState.rightPane,
                                isActive = uiState.activePane == PaneId.RIGHT,
                                storageRoots = uiState.storageRoots,
                                dragDropState = dragDropState,
                                busyPaths = uiState.busyPaths,
                                recentFolderNewCounts = uiState.recentFolderNewCounts,
                                recentFilePaths = uiState.recentFilePaths,
                                bottomOverlayClearanceDp = bottomClearance,
                                onListScrollDelta = handleScrollDelta,
                                onFocusPane = { viewModel.setActivePane(PaneId.RIGHT) },
                                onNavigateToDir = { viewModel.navigateToDirectory(PaneId.RIGHT, it) },
                                onNavigateUp = { viewModel.navigateUp(PaneId.RIGHT) },
                                onSwitchRoot = { viewModel.switchStorageRoot(PaneId.RIGHT, it) },
                                onToggleSelection = { viewModel.toggleSelection(PaneId.RIGHT, it) },
                                onSelectAll = { viewModel.selectAllInPane(PaneId.RIGHT) },
                                onClearSelection = { viewModel.clearSelection(PaneId.RIGHT) },
                                onSearchQueryChange = { viewModel.updateSearchQuery(PaneId.RIGHT, it) },
                                onSortOptionChange = { viewModel.updateSortOption(PaneId.RIGHT, it) },
                                onToggleViewMode = { viewModel.toggleViewLayoutMode(PaneId.RIGHT) },
                                onStartDragItem = { item, startOffset ->
                                    val payload = viewModel.buildDragPayload(PaneId.RIGHT, item)
                                    dragDropState.startDrag(payload, startOffset)
                                },
                                onOpenItem = { item ->
                                    viewModel.openFileOrMedia(PaneId.RIGHT, item)
                                },
                                onOpenInPhoneGallery = { item ->
                                    viewModel.openInPhoneGalleryApp(item.path)
                                },
                                onInspectDetails = viewModel::openFileInspector,
                                onRequestInstallApk = viewModel::requestInstallApk,
                                onRequestCreateFolder = { createFolderTargetPane = PaneId.RIGHT },
                                onRequestCreateFile = { createFileTargetPane = PaneId.RIGHT },
                                onRequestPickPhotosVideos = {
                                    mediaPickerTargetPane = PaneId.RIGHT
                                    photoVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRequestImportFiles = {
                                    safImportTargetPane = PaneId.RIGHT
                                    safDocumentLauncher.launch(arrayOf("*/*"))
                                },
                                onRequestRenameItem = { renameTargetItem = it },
                                onRequestDeleteItems = { viewModel.deleteItemsInPane(PaneId.RIGHT, it) },
                                onCategoryFilterChange = { viewModel.setCategoryFilter(PaneId.RIGHT, it) },
                                onCategoryScopeToggle = { viewModel.toggleCategoryScope(PaneId.RIGHT) },
                                onShowInFolder = { viewModel.showItemInFolder(PaneId.RIGHT, it.path) },
                                onRequestCompressItems = { paths ->
                                    compressTarget = PaneId.RIGHT to paths
                                },
                                onRequestExtractZip = { zipItem, toOpposite ->
                                    viewModel.extractZip(PaneId.RIGHT, zipItem, toOpposite)
                                },
                                onTransferSelectedToOpposite = { mode ->
                                    viewModel.transferSelectedToOppositePane(PaneId.RIGHT, mode)
                                },
                                onTransferSingleToOpposite = { item, mode ->
                                    viewModel.transferSingleItemToOppositePane(PaneId.RIGHT, item, mode)
                                },
                                onRefreshPane = { viewModel.refreshPane(PaneId.RIGHT) },
                                onToggleShowHidden = { viewModel.toggleShowHidden(PaneId.RIGHT) },
                                onRequestFolderCount = { path -> viewModel.requestChildCount(PaneId.RIGHT, path) },
                                onGrantSafReadOnly = {
                                    safTreeTargetPane = PaneId.RIGHT
                                    safTreeLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f - splitFraction)
                            )
                        }
                    } else {
                        // Side-by-Side (Horizontal) Dual-Pane Layout
                        Row(modifier = Modifier.fillMaxSize()) {
                            FilePaneView(
                                paneState = uiState.leftPane,
                                isActive = uiState.activePane == PaneId.LEFT,
                                storageRoots = uiState.storageRoots,
                                dragDropState = dragDropState,
                                busyPaths = uiState.busyPaths,
                                recentFolderNewCounts = uiState.recentFolderNewCounts,
                                recentFilePaths = uiState.recentFilePaths,
                                bottomOverlayClearanceDp = bottomClearance,
                                onListScrollDelta = handleScrollDelta,
                                onFocusPane = { viewModel.setActivePane(PaneId.LEFT) },
                                onNavigateToDir = { viewModel.navigateToDirectory(PaneId.LEFT, it) },
                                onNavigateUp = { viewModel.navigateUp(PaneId.LEFT) },
                                onSwitchRoot = { viewModel.switchStorageRoot(PaneId.LEFT, it) },
                                onToggleSelection = { viewModel.toggleSelection(PaneId.LEFT, it) },
                                onSelectAll = { viewModel.selectAllInPane(PaneId.LEFT) },
                                onClearSelection = { viewModel.clearSelection(PaneId.LEFT) },
                                onSearchQueryChange = { viewModel.updateSearchQuery(PaneId.LEFT, it) },
                                onSortOptionChange = { viewModel.updateSortOption(PaneId.LEFT, it) },
                                onToggleViewMode = { viewModel.toggleViewLayoutMode(PaneId.LEFT) },
                                onStartDragItem = { item, startOffset ->
                                    val payload = viewModel.buildDragPayload(PaneId.LEFT, item)
                                    dragDropState.startDrag(payload, startOffset)
                                },
                                onOpenItem = { item ->
                                    viewModel.openFileOrMedia(PaneId.LEFT, item)
                                },
                                onOpenInPhoneGallery = { item ->
                                    viewModel.openInPhoneGalleryApp(item.path)
                                },
                                onInspectDetails = viewModel::openFileInspector,
                                onRequestInstallApk = viewModel::requestInstallApk,
                                onRequestCreateFolder = { createFolderTargetPane = PaneId.LEFT },
                                onRequestCreateFile = { createFileTargetPane = PaneId.LEFT },
                                onRequestPickPhotosVideos = {
                                    mediaPickerTargetPane = PaneId.LEFT
                                    photoVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRequestImportFiles = {
                                    safImportTargetPane = PaneId.LEFT
                                    safDocumentLauncher.launch(arrayOf("*/*"))
                                },
                                onRequestRenameItem = { renameTargetItem = it },
                                onRequestDeleteItems = { viewModel.deleteItemsInPane(PaneId.LEFT, it) },
                                onCategoryFilterChange = { viewModel.setCategoryFilter(PaneId.LEFT, it) },
                                onCategoryScopeToggle = { viewModel.toggleCategoryScope(PaneId.LEFT) },
                                onShowInFolder = { viewModel.showItemInFolder(PaneId.LEFT, it.path) },
                                onRequestCompressItems = { paths ->
                                    compressTarget = PaneId.LEFT to paths
                                },
                                onRequestExtractZip = { zipItem, toOpposite ->
                                    viewModel.extractZip(PaneId.LEFT, zipItem, toOpposite)
                                },
                                onTransferSelectedToOpposite = { mode ->
                                    viewModel.transferSelectedToOppositePane(PaneId.LEFT, mode)
                                },
                                onTransferSingleToOpposite = { item, mode ->
                                    viewModel.transferSingleItemToOppositePane(PaneId.LEFT, item, mode)
                                },
                                onRefreshPane = { viewModel.refreshPane(PaneId.LEFT) },
                                onToggleShowHidden = { viewModel.toggleShowHidden(PaneId.LEFT) },
                                onRequestFolderCount = { path -> viewModel.requestChildCount(PaneId.LEFT, path) },
                                onGrantSafReadOnly = {
                                    safTreeTargetPane = PaneId.LEFT
                                    safTreeLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(splitFraction)
                            )

                            // 1dp hairline divider (MP style). Expand to draggable grip via menu "Resize panes".
                            PaneSplitDividerVertical(
                                isResizeMode = isResizeMode,
                                onResetSplitRatio = { splitFraction = 0.5f },
                                onDragSplitDelta = { deltaX ->
                                    splitFraction = (splitFraction + (deltaX / totalWidthPx))
                                        .coerceIn(0.30f, 0.70f)
                                }
                            )

                            FilePaneView(
                                paneState = uiState.rightPane,
                                isActive = uiState.activePane == PaneId.RIGHT,
                                storageRoots = uiState.storageRoots,
                                dragDropState = dragDropState,
                                busyPaths = uiState.busyPaths,
                                recentFolderNewCounts = uiState.recentFolderNewCounts,
                                recentFilePaths = uiState.recentFilePaths,
                                bottomOverlayClearanceDp = bottomClearance,
                                onListScrollDelta = handleScrollDelta,
                                onFocusPane = { viewModel.setActivePane(PaneId.RIGHT) },
                                onNavigateToDir = { viewModel.navigateToDirectory(PaneId.RIGHT, it) },
                                onNavigateUp = { viewModel.navigateUp(PaneId.RIGHT) },
                                onSwitchRoot = { viewModel.switchStorageRoot(PaneId.RIGHT, it) },
                                onToggleSelection = { viewModel.toggleSelection(PaneId.RIGHT, it) },
                                onSelectAll = { viewModel.selectAllInPane(PaneId.RIGHT) },
                                onClearSelection = { viewModel.clearSelection(PaneId.RIGHT) },
                                onSearchQueryChange = { viewModel.updateSearchQuery(PaneId.RIGHT, it) },
                                onSortOptionChange = { viewModel.updateSortOption(PaneId.RIGHT, it) },
                                onToggleViewMode = { viewModel.toggleViewLayoutMode(PaneId.RIGHT) },
                                onStartDragItem = { item, startOffset ->
                                    val payload = viewModel.buildDragPayload(PaneId.RIGHT, item)
                                    dragDropState.startDrag(payload, startOffset)
                                },
                                onOpenItem = { item ->
                                    viewModel.openFileOrMedia(PaneId.RIGHT, item)
                                },
                                onOpenInPhoneGallery = { item ->
                                    viewModel.openInPhoneGalleryApp(item.path)
                                },
                                onInspectDetails = viewModel::openFileInspector,
                                onRequestInstallApk = viewModel::requestInstallApk,
                                onRequestCreateFolder = { createFolderTargetPane = PaneId.RIGHT },
                                onRequestCreateFile = { createFileTargetPane = PaneId.RIGHT },
                                onRequestPickPhotosVideos = {
                                    mediaPickerTargetPane = PaneId.RIGHT
                                    photoVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRequestImportFiles = {
                                    safImportTargetPane = PaneId.RIGHT
                                    safDocumentLauncher.launch(arrayOf("*/*"))
                                },
                                onRequestRenameItem = { renameTargetItem = it },
                                onRequestDeleteItems = { viewModel.deleteItemsInPane(PaneId.RIGHT, it) },
                                onCategoryFilterChange = { viewModel.setCategoryFilter(PaneId.RIGHT, it) },
                                onCategoryScopeToggle = { viewModel.toggleCategoryScope(PaneId.RIGHT) },
                                onShowInFolder = { viewModel.showItemInFolder(PaneId.RIGHT, it.path) },
                                onRequestCompressItems = { paths ->
                                    compressTarget = PaneId.RIGHT to paths
                                },
                                onRequestExtractZip = { zipItem, toOpposite ->
                                    viewModel.extractZip(PaneId.RIGHT, zipItem, toOpposite)
                                },
                                onTransferSelectedToOpposite = { mode ->
                                    viewModel.transferSelectedToOppositePane(PaneId.RIGHT, mode)
                                },
                                onTransferSingleToOpposite = { item, mode ->
                                    viewModel.transferSingleItemToOppositePane(PaneId.RIGHT, item, mode)
                                },
                                onRefreshPane = { viewModel.refreshPane(PaneId.RIGHT) },
                                onToggleShowHidden = { viewModel.toggleShowHidden(PaneId.RIGHT) },
                                onRequestFolderCount = { path -> viewModel.requestChildCount(PaneId.RIGHT, path) },
                                onGrantSafReadOnly = {
                                    safTreeTargetPane = PaneId.RIGHT
                                    safTreeLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f - splitFraction)
                            )
                        }
                    }
                }

                if (isResizeMode && uiState.splitOrientation == SplitOrientation.HORIZONTAL) {
                    Surface(
                        color = pillColors.menu,
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, pillColors.borderStrong),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isFloatingOverlay) 74.dp else 10.dp)
                            .testTag("resize_mode_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = { splitFraction = 0.5f },
                                modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                            ) {
                                Text(
                                    text = "50/50",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = pillColors.accent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { isResizeMode = false }
                                    .testTag("resize_mode_done_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_done_resizing),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pillColors.onAccent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Frosted-Glass Overlay Bottom Dock + Auto-Hide Restore Pill
        if (isFloatingOverlay) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    uiState.activeOperations.firstOrNull()?.let { primaryOp ->
                        OperationProgressCard(
                            progress = primaryOp,
                            queuedCount = (uiState.activeOperations.size - 1).coerceAtLeast(0),
                            onCancel = { viewModel.cancelOperation(primaryOp.operationId) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Box(contentAlignment = Alignment.BottomCenter) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !dockCollapsed,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut()
                        ) {
                            val transferBusy = OperationManager.pathsOverlap(activePaneState.selectedPaths, uiState.busyPaths)
                            DualBottomActionBar(
                                activeHasSelection = activePaneState.selectedPaths.isNotEmpty(),
                                transferEnabled = !transferBusy,
                                activePaneTitle = uiState.activePane.title,
                                isFloatingStyle = true,
                                onUp = { viewModel.navigateUp(uiState.activePane) },
                                onTransfer = { viewModel.requestBridgeTransferPrompt(uiState.activePane) },
                                onNewFolder = { createFolderTargetPane = uiState.activePane },
                                onNewFile = { createFileTargetPane = uiState.activePane },
                                onImportFiles = {
                                    safImportTargetPane = uiState.activePane
                                    safDocumentLauncher.launch(arrayOf("*/*"))
                                },
                                onMirror = viewModel::mirrorActivePaneToOpposite,
                                onSwap = viewModel::swapPanes
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = dockCollapsed,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut()
                        ) {
                            Surface(
                                color = pillColors.dockSurface,
                                shape = CircleShape,
                                shadowElevation = 6.dp,
                                border = BorderStroke(1.dp, pillColors.borderStrong),
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                                    .clip(CircleShape)
                                    .clickable { dockCollapsed = false }
                                    .testTag("dock_restore_handle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(pillColors.accent)
                                    )
                                    Text(
                                        text = stringResource(R.string.dock_restore_controls),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global Floating Drag Preview Card rendered above both panes
        FloatingDragPreviewOverlay(
            dragDropState = dragDropState,
            leftPaneTitle = File(uiState.leftPane.currentPath).name.ifBlank { uiState.leftPane.rootTitle },
            rightPaneTitle = File(uiState.rightPane.currentPath).name.ifBlank { uiState.rightPane.rootTitle }
        )

        // Full-Screen Photo Gallery & Video Player Overlay (when a photo or video is tapped)
        uiState.mediaGallerySession?.let { session ->
            MediaGalleryViewerOverlay(
                session = session,
                onClose = viewModel::closeMediaGallery,
                onOpenInPhoneGallery = { item ->
                    viewModel.openInPhoneGalleryApp(item.path)
                },
                onInspectDetails = { item ->
                    viewModel.closeMediaGallery()
                    viewModel.openFileInspector(item)
                },
                onDeleteItem = { item ->
                    viewModel.deleteItemsInPane(session.paneId, listOf(item.path))
                }
            )
        }
    }

    if (showRunningOpsExitConfirm) {
        AlertDialog(
            onDismissRequest = { showRunningOpsExitConfirm = false },
            title = { Text(stringResource(R.string.exit_ops_running_title)) },
            text = { Text(stringResource(R.string.exit_ops_running_body)) },
            confirmButton = {
                Button(onClick = { showRunningOpsExitConfirm = false }) {
                    Text(stringResource(R.string.action_keep_running))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    uiState.activeOperations.forEach { viewModel.cancelOperation(it.operationId) }
                    showRunningOpsExitConfirm = false
                }) {
                    Text(stringResource(R.string.action_cancel_and_stay), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    // Destination conflict dialog (Keep both / Replace / Skip / Apply to all)
    uiState.activeConflict?.let { conflict ->
        ConflictResolutionDialog(
            conflict = conflict,
            onResolve = viewModel::resolveConflict
        )
    }

    if (uiState.isOperationDetailsVisible && uiState.lastOperationDetails.isNotEmpty()) {
        OperationDetailsDialog(
            details = uiState.lastOperationDetails,
            onDismiss = { viewModel.setOperationDetailsVisible(false) }
        )
    }

    // Prompt "Copy or Move?" Dialog right when the user drops dragged file(s)
    uiState.pendingDropRequest?.let { pendingDrop ->
        DropCopyOrMovePromptDialog(
            pendingDrop = pendingDrop,
            onConfirmAction = viewModel::confirmPendingDrop,
            onDismiss = viewModel::dismissPendingDrop
        )
    }

    // File Inspector & Code/Text Editor Bottom Sheet
    uiState.inspectedFileDetails?.let { details ->
        FileInspectorModalSheet(
            details = details,
            activePane = uiState.activePane,
            onDismiss = viewModel::closeFileInspector,
            onSaveTextContent = viewModel::saveEditedFileContent,
            onOpenInExternalApp = viewModel::openInPhoneGalleryApp,
            onExtractZip = { item, toOpposite ->
                viewModel.extractZip(uiState.activePane, item, toOpposite)
            },
            onInstallApk = viewModel::requestInstallApk
        )
    }

    // APK Installer Chooser Dialog
    uiState.pendingApkInstall?.let { apkPrompt ->
        ApkInstallDialog(
            prompt = apkPrompt,
            onLaunchInstaller = viewModel::launchApkInstaller,
            onOpenUnknownSourcesSettings = viewModel::openUnknownSourcesSettings,
            onInspectDetails = viewModel::openFileInspector,
            onDismiss = viewModel::dismissApkInstall
        )
    }

    // 6-Theme Picker Dialog
    if (showThemePicker) {
        ThemePickerDialog(
            currentStyle = uiState.paletteStyle,
            onSelectStyle = viewModel::setPaletteStyle,
            onDismiss = { showThemePicker = false }
        )
    }

    // Floating Dock Behavior Mode Dialog
    if (showDockModeDialog) {
        DockBehaviorDialog(
            currentMode = uiState.dockBehaviorMode,
            onSelectMode = viewModel::setDockBehaviorMode,
            onDismiss = { showDockModeDialog = false }
        )
    }

    // New Downloads Discovery Sheet (shows which folder received new files/videos/APKs)
    if (showRecentDownloadsSheet) {
        RecentDownloadsModalSheet(
            entries = uiState.recentDownloads,
            onJumpToFolder = { entry ->
                showRecentDownloadsSheet = false
                viewModel.jumpToRecentDownload(uiState.activePane, entry)
            },
            onOpenOrInstallEntry = { entry ->
                showRecentDownloadsSheet = false
                val file = File(entry.filePath)
                if (file.isFile) {
                    val item = FileItem(
                        path = file.absolutePath,
                        name = file.name,
                        isDirectory = false,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                        extension = file.extension.lowercase(),
                        category = entry.category
                    )
                    viewModel.openFileOrMedia(uiState.activePane, item)
                }
            },
            onMarkAllSeen = viewModel::markAllRecentDownloadsSeen,
            onDismiss = { showRecentDownloadsSheet = false }
        )
    }

    if (showRecycleBin) {
        val trashEntries by viewModel.trash.collectAsStateWithLifecycle()
        RecycleBinDialog(
            entries = trashEntries,
            onRestore = viewModel::restoreFromTrash,
            onDeleteForever = viewModel::purgeFromTrash,
            onEmptyBin = viewModel::emptyTrash,
            onDismiss = { showRecycleBin = false }
        )
    }

    if (uiState.isTransferLogVisible) {
        TransferHistoryModalSheet(
            history = uiState.transferHistory,
            onUndoRecord = viewModel::undoTransferRecord,
            onDismiss = { viewModel.setTransferLogVisible(false) }
        )
    }

    createFolderTargetPane?.let { targetPane ->
        CreateFolderDialog(
            paneTitle = targetPane.title,
            onDismiss = { createFolderTargetPane = null },
            onConfirm = { folderName ->
                viewModel.createNewFolder(targetPane, folderName)
            }
        )
    }

    createFileTargetPane?.let { targetPane ->
        CreateFileFromTemplateDialog(
            paneTitle = targetPane.title,
            onDismiss = { createFileTargetPane = null },
            onConfirm = { template, customName ->
                viewModel.createFromTemplate(targetPane, template, customName)
            }
        )
    }

    renameTargetItem?.let { item ->
        RenameItemDialog(
            item = item,
            onDismiss = { renameTargetItem = null },
            onConfirm = { newName ->
                viewModel.renameFileItem(item, newName)
            }
        )
    }

    compressTarget?.let { (paneId, paths) ->
        val defaultZipName = if (paths.size == 1) {
            "${File(paths.first()).nameWithoutExtension}_Archive.zip"
        } else {
            "Batch_${paths.size}_Items.zip"
        }
        CompressZipDialog(
            sourcePane = paneId,
            itemCount = paths.size,
            defaultArchiveName = defaultZipName,
            onDismiss = { compressTarget = null },
            onConfirm = { archiveName, toOpposite ->
                viewModel.compressItemsToZip(paneId, paths, archiveName, toOpposite)
            }
        )
    }
}

/**
 * Slim top bar (MP Manager style): active folder name + item count on the left,
 * a single overflow menu on the right. ~48dp tall instead of the old 2-row card.
 */
@Composable
private fun DualFilesTopControlBar(
    activePath: String,
    activeRootTitle: String,
    activeDriveBadge: String,
    hasSelectionBadge: Boolean,
    itemCount: Int,
    recentDownloadCount: Int,
    splitOrientation: SplitOrientation,
    isResizeMode: Boolean,
    transferCount: Int,
    isDarkTheme: Boolean,
    onOpenRecentDownloads: () -> Unit,
    onQuickAddMedia: () -> Unit,
    onToggleSplitOrientation: () -> Unit,
    onToggleResizeMode: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenDockModeDialog: () -> Unit,
    onOpenTransferLog: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onToggleTheme: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val folderName = File(activePath).name.ifBlank { activeRootTitle }
    val pillColors = LocalPillUiColors.current

    Surface(
        color = pillColors.dockSurface,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 42.dp)
                    .padding(start = 10.dp, end = 4.dp, top = 1.dp, bottom = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = folderName,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (hasSelectionBadge) {
                            Surface(
                                color = pillColors.accent.copy(alpha = 0.16f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, pillColors.accent)
                            ) {
                                Text(
                                    text = activeDriveBadge,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillColors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        } else {
                            Text(
                                text = activeDriveBadge,
                                fontSize = 11.sp,
                                color = pillColors.textMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.items_count, itemCount),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (recentDownloadCount > 0) {
                    Surface(
                        color = pillColors.amberBg,
                        contentColor = pillColors.amberFg,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, pillColors.amberFg.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .clip(CircleShape)
                            .clickable { onOpenRecentDownloads() }
                            .testTag("recent_downloads_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NewReleases,
                                contentDescription = stringResource(R.string.cd_new_downloads),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.badge_new_count, recentDownloadCount),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Transfer history keeps its badge because it is the "undo" entry point.
                IconButton(
                    onClick = onOpenTransferLog,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transfer_history_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (transferCount > 0) {
                                Badge(
                                    containerColor = pillColors.accent,
                                    contentColor = pillColors.onAccent
                                ) { Text(transferCount.toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = stringResource(R.string.cd_transfer_history),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("top_overflow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = pillColors.menu,
                        border = BorderStroke(1.dp, pillColors.borderStrong)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_add_photos_videos)) },
                            leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                            onClick = { menuOpen = false; onQuickAddMedia() },
                            modifier = Modifier.testTag("quick_add_media_button")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (splitOrientation == SplitOrientation.HORIZONTAL) stringResource(R.string.action_top_bottom_panes)
                                    else stringResource(R.string.action_side_by_side_panes)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (splitOrientation == SplitOrientation.HORIZONTAL) Icons.Default.ViewStream
                                    else Icons.Default.VerticalSplit,
                                    contentDescription = null
                                )
                            },
                            onClick = { menuOpen = false; onToggleSplitOrientation() },
                            modifier = Modifier.testTag("toggle_split_orientation_button")
                        )
                        if (splitOrientation == SplitOrientation.HORIZONTAL) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isResizeMode) stringResource(R.string.action_done_resizing)
                                        else stringResource(R.string.action_resize_panes)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = null
                                    )
                                },
                                onClick = { menuOpen = false; onToggleResizeMode() },
                                modifier = Modifier.testTag("toggle_resize_mode_button")
                            )
                        }
                        HorizontalDivider(color = pillColors.borderSubtle)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_themes_menu)) },
                            leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenThemePicker() },
                            modifier = Modifier.testTag("theme_picker_menu_button")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_dock_mode_menu)) },
                            leadingIcon = { Icon(Icons.Default.ViewAgenda, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenDockModeDialog() },
                            modifier = Modifier.testTag("dock_mode_menu_button")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_recycle_bin)) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenRecycleBin() },
                            modifier = Modifier.testTag("recycle_bin_button")
                        )
                        DropdownMenuItem(
                            text = { Text(if (isDarkTheme) stringResource(R.string.action_light_theme) else stringResource(R.string.action_dark_theme)) },
                            leadingIcon = {
                                Icon(
                                    if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = null
                                )
                            },
                            onClick = { menuOpen = false; onToggleTheme() },
                            modifier = Modifier.testTag("theme_toggle_button")
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = pillColors.borderSubtle)
        }
    }
}

/**
 * Compact docked bottom toolbar (default, MP Manager style) or floating pill dock.
 */
@Composable
private fun DualBottomActionBar(
    activeHasSelection: Boolean,
    transferEnabled: Boolean,
    activePaneTitle: String,
    isFloatingStyle: Boolean = true,
    onUp: () -> Unit,
    onTransfer: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onImportFiles: () -> Unit,
    onMirror: () -> Unit,
    onSwap: () -> Unit
) {
    var addMenuOpen by remember { mutableStateOf(false) }
    val pillColors = LocalPillUiColors.current

    val barContent: @Composable () -> Unit = {
        BottomBarIcon(
            icon = Icons.Default.ArrowUpward,
            description = stringResource(R.string.cd_go_up_pane, activePaneTitle),
            tag = "bottom_up",
            compactFlat = !isFloatingStyle,
            onClick = onUp
        )
        BottomBarIcon(
            icon = Icons.AutoMirrored.Filled.DriveFileMove,
            description = stringResource(R.string.cd_copy_move_other_pane),
            tag = "bottom_transfer",
            enabled = transferEnabled,
            highlighted = activeHasSelection && transferEnabled,
            compactFlat = !isFloatingStyle,
            onClick = onTransfer
        )
        Box(contentAlignment = Alignment.Center) {
            IconButton(
                onClick = { addMenuOpen = true },
                modifier = Modifier
                    .then(if (isFloatingStyle) Modifier.minimumInteractiveComponentSize() else Modifier.size(40.dp))
                    .testTag("bottom_add")
            ) {
                Surface(
                    color = pillColors.accent,
                    shape = CircleShape,
                    shadowElevation = if (isFloatingStyle) 4.dp else 0.dp,
                    modifier = Modifier.size(if (isFloatingStyle) 42.dp else 32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.cd_new_item_pane, activePaneTitle),
                            tint = pillColors.onAccent,
                            modifier = Modifier.size(if (isFloatingStyle) 22.dp else 19.dp)
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = addMenuOpen,
                onDismissRequest = { addMenuOpen = false },
                shape = RoundedCornerShape(16.dp),
                containerColor = pillColors.menu,
                border = BorderStroke(1.dp, pillColors.borderStrong)
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_new_folder)) },
                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                    onClick = { addMenuOpen = false; onNewFolder() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_new_empty_file)) },
                    leadingIcon = { Icon(Icons.Default.NoteAdd, contentDescription = null) },
                    onClick = { addMenuOpen = false; onNewFile() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_import_saf)) },
                    leadingIcon = { Icon(Icons.Default.FileOpen, contentDescription = null) },
                    onClick = { addMenuOpen = false; onImportFiles() }
                )
            }
        }
        BottomBarIcon(
            icon = Icons.Default.SyncAlt,
            description = stringResource(R.string.cd_mirror_folder),
            tag = "bridge_sync_dir",
            compactFlat = !isFloatingStyle,
            onClick = onMirror
        )
        BottomBarIcon(
            icon = Icons.Default.SwapHoriz,
            description = stringResource(R.string.cd_swap_panes),
            tag = "swap_panes_button",
            compactFlat = !isFloatingStyle,
            onClick = onSwap
        )
    }

    if (isFloatingStyle) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = pillColors.dockSurface,
                shape = CircleShape,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, pillColors.borderStrong)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    barContent()
                }
            }
        }
    } else {
        Surface(
            color = pillColors.dockSurface,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.dp, color = pillColors.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    barContent()
                }
            }
        }
    }
}

@Composable
private fun BottomBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tag: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    compactFlat: Boolean = false,
    onClick: () -> Unit
) {
    val pillColors = LocalPillUiColors.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .then(if (compactFlat) Modifier.size(40.dp) else Modifier.minimumInteractiveComponentSize())
            .testTag(tag)
    ) {
        if (compactFlat) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    highlighted -> pillColors.accent
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(20.dp)
            )
        } else {
            Surface(
                color = if (highlighted) pillColors.accent.copy(alpha = 0.22f) else pillColors.dockBtnBg,
                shape = CircleShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (highlighted) pillColors.accent else pillColors.borderSubtle
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = description,
                        tint = when {
                            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            highlighted -> pillColors.accent
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * MP-Manager style split divider: a pure 1dp hairline normally, expanding to a
 * 32dp draggable resize grip when "Resize panes" mode is toggled from the top menu.
 */
@Composable
private fun PaneSplitDividerVertical(
    isResizeMode: Boolean,
    onResetSplitRatio: () -> Unit,
    onDragSplitDelta: (Float) -> Unit
) {
    val pillColors = LocalPillUiColors.current
    if (!isResizeMode) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(pillColors.borderSubtle)
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .width(32.dp)
                .background(pillColors.pill)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragSplitDelta(dragAmount.x)
                    }
                }
                .clickable(interactionSource = null, indication = null) { onResetSplitRatio() }
                .testTag("pane_resize_handle"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(pillColors.borderStrong)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(pillColors.accent)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(pillColors.borderStrong)
            )
        }
    }
}

@Composable
private fun CenterTransferBridgeHorizontal(
    leftSelectedCount: Int,
    rightSelectedCount: Int,
    onTransferAToB: () -> Unit,
    onTransferBToA: () -> Unit,
    onMirrorActiveToOpposite: () -> Unit,
    onResetSplitRatio: () -> Unit,
    onDragSplitDelta: (Float) -> Unit
) {
    val pillColors = LocalPillUiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Surface(
            color = pillColors.menu,
            shape = CircleShape,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, pillColors.borderStrong)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                BridgeChipButton(
                    icon = Icons.Default.ArrowDownward,
                    label = if (leftSelectedCount > 0) "Drop ($leftSelectedCount) to B" else "A → B",
                    highlighted = leftSelectedCount > 0,
                    iconTint = if (leftSelectedCount > 0) pillColors.onAccent else pillColors.accent,
                    onClick = onTransferAToB,
                    testTag = "bridge_a_to_b"
                )

                Surface(
                    color = pillColors.pill,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, pillColors.borderSubtle),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable { onResetSplitRatio() }
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragSplitDelta(dragAmount.y)
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag to resize panes or tap to center",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                BridgeChipButton(
                    icon = Icons.Default.ArrowUpward,
                    label = if (rightSelectedCount > 0) "Drop ($rightSelectedCount) to A" else "B → A",
                    highlighted = rightSelectedCount > 0,
                    iconTint = if (rightSelectedCount > 0) pillColors.onAccent else pillColors.accent,
                    onClick = onTransferBToA,
                    testTag = "bridge_b_to_a"
                )

                BridgeChipButton(
                    icon = Icons.Default.SyncAlt,
                    label = "Sync Dir",
                    highlighted = true,
                    iconTint = pillColors.onAccent,
                    onClick = onMirrorActiveToOpposite,
                    testTag = "bridge_sync_dir"
                )
            }
        }
    }
}

@Composable
private fun BridgeChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val pillColors = LocalPillUiColors.current
    Surface(
        color = if (highlighted) pillColors.accent else pillColors.pill,
        contentColor = if (highlighted) pillColors.onAccent else MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = if (highlighted) null else BorderStroke(1.dp, pillColors.borderSubtle),
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
