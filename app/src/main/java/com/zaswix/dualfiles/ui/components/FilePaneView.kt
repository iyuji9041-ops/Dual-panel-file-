package com.zaswix.dualfiles.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.zaswix.dualfiles.data.ShizukuFs
import com.zaswix.dualfiles.model.CategoryScope
import com.zaswix.dualfiles.model.FileCategory
import com.zaswix.dualfiles.ui.theme.CategoryAudioTone
import com.zaswix.dualfiles.ui.theme.CategoryPdfTone
import com.zaswix.dualfiles.ui.theme.LocalPillUiColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.zaswix.dualfiles.R
import com.zaswix.dualfiles.data.FavoritesStore
import com.zaswix.dualfiles.data.FileActions
import com.zaswix.dualfiles.data.OperationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.PaneId
import com.zaswix.dualfiles.model.PaneState
import com.zaswix.dualfiles.model.SortOption
import com.zaswix.dualfiles.model.StorageRoot
import com.zaswix.dualfiles.model.ViewLayoutMode
import com.zaswix.dualfiles.model.formatBytes
import com.zaswix.dualfiles.ui.theme.CategoryArchiveTone
import com.zaswix.dualfiles.ui.theme.CategoryCodeTone
import com.zaswix.dualfiles.ui.theme.CategoryDataTone
import com.zaswix.dualfiles.ui.theme.CategoryDocumentTone
import com.zaswix.dualfiles.ui.theme.CategoryFolderTone
import com.zaswix.dualfiles.ui.theme.CategoryMediaTone
import com.zaswix.dualfiles.ui.theme.CategoryVideoTone
import java.io.File

fun fileCategoryIcon(category: FileCategory): ImageVector {
    return when (category) {
        FileCategory.FOLDER -> Icons.Default.Folder
        FileCategory.IMAGE -> Icons.Default.Image
        FileCategory.VIDEO -> Icons.Default.Videocam
        FileCategory.AUDIO -> Icons.Default.AudioFile
        FileCategory.PDF -> Icons.Default.PictureAsPdf
        FileCategory.TEXT -> Icons.Default.TextSnippet
        FileCategory.APK -> Icons.Default.Android
        FileCategory.DOCUMENT -> Icons.Default.Description
        FileCategory.CODE -> Icons.Default.Code
        FileCategory.ARCHIVE -> Icons.Default.FolderZip
        FileCategory.DATA -> Icons.Default.TableChart
        FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

@Composable
fun fileCategoryTint(category: FileCategory): Color {
    return when (category) {
        FileCategory.FOLDER -> CategoryFolderTone
        FileCategory.IMAGE -> CategoryMediaTone
        FileCategory.VIDEO -> CategoryVideoTone
        FileCategory.AUDIO -> CategoryAudioTone
        FileCategory.PDF -> CategoryPdfTone
        FileCategory.TEXT -> CategoryDocumentTone
        FileCategory.APK -> CategoryCodeTone
        FileCategory.DOCUMENT -> CategoryDocumentTone
        FileCategory.CODE -> CategoryCodeTone
        FileCategory.ARCHIVE -> CategoryArchiveTone
        FileCategory.DATA -> CategoryDataTone
        FileCategory.OTHER -> MaterialTheme.colorScheme.secondary
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePaneView(
    paneState: PaneState,
    isActive: Boolean,
    storageRoots: List<StorageRoot>,
    dragDropState: DualPaneDragDropState,
    busyPaths: Set<String> = emptySet(),
    recentFolderNewCounts: Map<String, Int> = emptyMap(),
    recentFilePaths: Set<String> = emptySet(),
    bottomOverlayClearanceDp: Dp = 0.dp,
    onListScrollDelta: (Float) -> Unit = {},
    onFocusPane: () -> Unit,
    onNavigateToDir: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onSwitchRoot: (StorageRoot) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onToggleViewMode: () -> Unit,
    onStartDragItem: (FileItem, Offset) -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onOpenInPhoneGallery: (FileItem) -> Unit,
    onInspectDetails: (FileItem) -> Unit,
    onRequestInstallApk: (FileItem) -> Unit = {},
    onRequestCreateFolder: () -> Unit,
    onRequestCreateFile: () -> Unit,
    onRequestPickPhotosVideos: () -> Unit,
    onRequestImportFiles: () -> Unit,
    onRequestRenameItem: (FileItem) -> Unit,
    onRequestDeleteItems: (Collection<String>) -> Unit,
    onCategoryFilterChange: (FileCategory?) -> Unit,
    onCategoryScopeToggle: () -> Unit = {},
    onShowInFolder: (FileItem) -> Unit = {},
    onRequestCompressItems: (List<String>) -> Unit,
    onRequestExtractZip: (FileItem, Boolean) -> Unit,
    onTransferSelectedToOpposite: (DropActionMode) -> Unit,
    onTransferSingleToOpposite: (FileItem, DropActionMode) -> Unit,
    onRefreshPane: () -> Unit = {},
    onToggleShowHidden: () -> Unit = {},
    onRequestFolderCount: (String) -> Unit = {},
    onGrantSafReadOnly: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val paneId = paneState.paneId
    // True while a category chip shows files from the whole device instead of the open folder.
    val categoryEverywhere = paneState.categoryFilter != null &&
        paneState.categoryScope == CategoryScope.EVERYWHERE
    val haptics = LocalHapticFeedback.current
    var showSearchField by remember { mutableStateOf(false) }
    var showCategoryFilters by remember { mutableStateOf(false) }
    var showRootDropdown by remember { mutableStateOf(false) }
    var showSortDropdown by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var listOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    // Parent folder (shown as a drop row while dragging, so you can walk back OUT of a folder).
    val parentPath: String? = remember(paneState.currentPath, paneState.rootPath) {
        if (paneState.currentPath == paneState.rootPath) null else File(paneState.currentPath).parent
    }

    // Lets drag logic know which folder each pane is showing right now.
    SideEffect { dragDropState.registerPanePath(paneId, paneState.currentPath) }

    // AUTO-SCROLL: while dragging, scroll whichever pane the finger is inside when within 64 dp of top/bottom.
    LaunchedEffect(dragDropState.isDragging, paneState.viewMode) {
        if (!dragDropState.isDragging) return@LaunchedEffect
        val edgePx = with(density) { 64.dp.toPx() }
        val maxStepPx = with(density) { 26.dp.toPx() }
        while (coroutineContext.isActive && dragDropState.isDragging) {
            val area = dragDropState.listAreaOf(paneId)
            val p = dragDropState.pointerInRoot
            if (area != null && area.contains(p)) {
                val fromTop = p.y - area.top
                val fromBottom = area.bottom - p.y
                val dy = when {
                    fromTop < edgePx -> -maxStepPx * (1f - fromTop / edgePx).coerceIn(0f, 1f)
                    fromBottom < edgePx -> maxStepPx * (1f - fromBottom / edgePx).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (dy != 0f) {
                    if (paneState.viewMode == ViewLayoutMode.LIST) listState.scrollBy(dy) else gridState.scrollBy(dy)
                }
            }
            // Content moved under a still finger -> re-evaluate which folder/pane is hovered.
            dragDropState.refreshHover()
            delay(16)
        }
    }

    // HAPTIC FEEDBACK when entering a valid drop target (folder or pane).
    val hoveredTargetKey = when {
        dragDropState.hoveredFolder?.paneId == paneId -> "folder:${dragDropState.hoveredFolder?.folderPath}"
        dragDropState.hoveredPane == paneId && dragDropState.canDropOnPane(paneId) -> "pane:$paneId"
        else -> null
    }
    LaunchedEffect(hoveredTargetKey) {
        if (hoveredTargetKey != null && dragDropState.isDragging) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // SPRING-LOADED FOLDERS: hover a folder ~0.75s while dragging and this pane opens it.
    // Keep holding to go deeper; release to drop into whatever folder is open.
    val hoveredFolderForSpring = dragDropState.hoveredFolder
    LaunchedEffect(hoveredFolderForSpring?.paneId, hoveredFolderForSpring?.folderPath) {
        val target = hoveredFolderForSpring ?: return@LaunchedEffect
        if (target.paneId != paneId) return@LaunchedEffect
        delay(750)
        if (dragDropState.isDragging && dragDropState.hoveredFolder?.folderPath == target.folderPath) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onNavigateToDir(target.folderPath)
            delay(150)
            dragDropState.refreshHover()
        }
    }

    val isDropTargetPane = dragDropState.isDragging &&
        dragDropState.hoveredPane == paneId &&
        dragDropState.canDropOnPane(paneId) &&
        dragDropState.hoveredFolder == null

    val pillColors = LocalPillUiColors.current
    val containerBgColor by animateColorAsState(
        targetValue = when {
            isDropTargetPane -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            else -> pillColors.pane
        },
        label = "paneBgColor"
    )
    // Monochrome active/inactive pane border (accent ONLY during active drop hover)
    val paneBorderColor by animateColorAsState(
        targetValue = when {
            isDropTargetPane -> pillColors.accent
            isActive -> pillColors.borderStrong
            else -> pillColors.borderSubtle
        },
        label = "paneBorderColor"
    )
    // Option 1: Subtle inactive pane focus dimming while active pane stays 100% crisp
    val paneFocusAlpha by animateFloatAsState(
        targetValue = if (isActive || dragDropState.isDragging) 1f else 0.74f,
        label = "paneFocusAlpha"
    )
    val dockScrollConnection = remember(onListScrollDelta) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    onListScrollDelta(-available.y)
                }
                return Offset.Zero
            }
        }
    }

    Surface(
        modifier = modifier
            .testTag("pane_container_${paneId.name.lowercase()}")
            .onGloballyPositioned { coords ->
                dragDropState.registerPaneBounds(paneId, coords.boundsInRoot())
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onFocusPane() })
            },
        color = containerBgColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (isDropTargetPane) 2.dp else 1.dp, paneBorderColor)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .alpha(paneFocusAlpha)
        ) {
            val isCompactPane = maxWidth < 260.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Compact pane header: [storage] [breadcrumb + free space] [Active dot] [Filter] [More]
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 40.dp)
                                .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Storage root selector (compact rounded icon badge + chevron)
                            Box {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable {
                                            onFocusPane()
                                            showRootDropdown = true
                                        }
                                        .padding(horizontal = 3.dp, vertical = 3.dp)
                                        .testTag("root_selector_${paneId.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Surface(
                                        color = pillColors.pill,
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isActive) pillColors.borderStrong else pillColors.borderSubtle
                                        ),
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Storage,
                                                contentDescription = stringResource(R.string.cd_select_storage, paneState.rootTitle),
                                                tint = if (isActive) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                            DropdownMenu(
                                expanded = showRootDropdown,
                                onDismissRequest = { showRootDropdown = false },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = pillColors.menu,
                                border = BorderStroke(1.dp, pillColors.borderStrong)
                            ) {
                                storageRoots.forEach { root ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = root.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = root.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (root.iconType.startsWith("storage")) {
                                                    Icons.Default.Storage
                                                } else {
                                                    Icons.Default.Folder
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showRootDropdown = false
                                            onSwitchRoot(root)
                                        }
                                    )
                                }
                            }
                        }

                        // Breadcrumbs + compact free-space subtitle (merged so no bottom footer overlaps the dock)
                        val crumbScroll = rememberScrollState()
                        LaunchedEffect(paneState.breadcrumbs.size, paneState.currentPath) {
                            crumbScroll.scrollTo(crumbScroll.maxValue)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(crumbScroll),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                paneState.breadcrumbs.forEachIndexed { index, crumb ->
                                    val isLast = index == paneState.breadcrumbs.lastIndex
                                    val crumbLabel = if (isCompactPane && index == 0) {
                                        when {
                                            crumb.name.contains("Internal", ignoreCase = true) -> "Internal"
                                            crumb.name.contains("SD", ignoreCase = true) -> "SD Card"
                                            else -> crumb.name
                                        }
                                    } else {
                                        crumb.name
                                    }
                                    Text(
                                        text = crumbLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isLast) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onNavigateToDir(crumb.path) }
                                            .padding(horizontal = 3.dp, vertical = 2.dp)
                                    )
                                    if (!isLast) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                            if (paneState.totalSpaceBytes > 0L) {
                                Text(
                                    text = if (isCompactPane) {
                                        stringResource(R.string.free_space_label, formatBytes(paneState.freeSpaceBytes))
                                    } else {
                                        "${paneState.items.size} items • ${stringResource(R.string.free_space_label, formatBytes(paneState.freeSpaceBytes))}"
                                    },
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = pillColors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 3.dp)
                                )
                            }
                        }

                        // Option 2: Monochrome neutral Active pill/dot hint (no colored border)
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .clip(CircleShape)
                                    .background(pillColors.pill)
                                    .border(1.dp, pillColors.borderStrong, CircleShape)
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("active_pane_badge_${paneId.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isCompactPane) 6.dp else 7.dp,
                                        vertical = 3.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface)
                                    )
                                    if (!isCompactPane) {
                                        Text(
                                            text = stringResource(R.string.badge_active_pane),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        // Collapsible Category Filter Funnel Button
                        val filterActive = showCategoryFilters || paneState.categoryFilter != null
                        IconButton(
                            onClick = {
                                onFocusPane()
                                showCategoryFilters = !showCategoryFilters
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_toggle_${paneId.name.lowercase()}")
                        ) {
                            Surface(
                                color = if (filterActive) pillColors.accent.copy(alpha = 0.16f) else pillColors.pill,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (filterActive) pillColors.accent else pillColors.borderSubtle
                                ),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = stringResource(R.string.cd_filter_categories),
                                        tint = if (filterActive) pillColors.accent
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // ONE overflow menu: Search, Sort, List/Grid, Add...
                        Box {
                            IconButton(
                                onClick = {
                                    onFocusPane()
                                    showAddMenu = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_item_button_${paneId.name.lowercase()}")
                            ) {
                                Surface(
                                    color = pillColors.pill,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, pillColors.borderSubtle),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(R.string.cd_pane_options, paneId.title),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = showAddMenu,
                                onDismissRequest = { showAddMenu = false },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = pillColors.menu,
                                border = BorderStroke(1.dp, pillColors.borderStrong)
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (showSearchField) stringResource(R.string.action_close_search) else stringResource(R.string.action_search)) },
                                    leadingIcon = {
                                        Icon(
                                            if (showSearchField) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        showSearchField = !showSearchField
                                        if (!showSearchField && paneState.searchQuery.isNotEmpty()) {
                                            onSearchQueryChange("")
                                        }
                                    },
                                    modifier = Modifier.testTag("search_toggle_${paneId.name.lowercase()}")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (paneState.viewMode == ViewLayoutMode.LIST) stringResource(R.string.action_grid_view)
                                            else stringResource(R.string.action_list_view)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (paneState.viewMode == ViewLayoutMode.LIST) Icons.Default.GridView
                                            else Icons.AutoMirrored.Filled.ViewList,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onToggleViewMode()
                                    },
                                    modifier = Modifier.testTag("view_mode_${paneId.name.lowercase()}")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sort_by)) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        showSortDropdown = true
                                    },
                                    modifier = Modifier.testTag("sort_button_${paneId.name.lowercase()}")
                                )
                                DropdownMenuItem(
                                    text = { Text(if (paneState.showHidden) stringResource(R.string.action_hide_hidden) else stringResource(R.string.action_show_hidden)) },
                                    leadingIcon = {
                                        Icon(
                                            if (paneState.showHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onToggleShowHidden()
                                    },
                                    modifier = Modifier.testTag("toggle_hidden_${paneId.name.lowercase()}")
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Add photos & videos") },
                                    leadingIcon = {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onRequestPickPhotosVideos()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import files") },
                                    leadingIcon = {
                                        Icon(Icons.Default.FileOpen, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onRequestImportFiles()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("New folder") },
                                    leadingIcon = {
                                        Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onRequestCreateFolder()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("New empty file") },
                                    leadingIcon = {
                                        Icon(Icons.Default.NoteAdd, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onRequestCreateFile()
                                    }
                                )
                            }

                            // Sort picker, anchored to the same overflow button
                            DropdownMenu(
                                expanded = showSortDropdown,
                                onDismissRequest = { showSortDropdown = false },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = pillColors.menu,
                                border = BorderStroke(1.dp, pillColors.borderStrong)
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (paneState.sortOption == option) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                        },
                                        onClick = {
                                            showSortDropdown = false
                                            onSortOptionChange(option)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Expandable search field (only when toggled from the overflow menu)
                    AnimatedVisibility(
                        visible = showSearchField,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = paneState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = {
                                    Text("Filter…", style = MaterialTheme.typography.bodySmall)
                                },
                                singleLine = true,
                                shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = pillColors.pill,
                                    unfocusedContainerColor = pillColors.pill,
                                    focusedBorderColor = pillColors.accent,
                                    unfocusedBorderColor = pillColors.borderSubtle
                                ),
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (paneState.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear search",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("search_input_${paneId.name.lowercase()}")
                            )
                            if (paneState.searchQuery.isNotBlank()) {
                                Text(
                                    text = when {
                                        paneState.isSearching && paneState.isLoading -> stringResource(R.string.searching_label)
                                        paneState.items.size == 1 -> stringResource(R.string.search_result_single)
                                        else -> stringResource(R.string.search_results_count, paneState.items.size)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pillColors.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Multi-Selection Contextual Bar (Triggered via Long-Press or Checkbox tap)
            AnimatedVisibility(
                visible = paneState.selectedPaths.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_clear_selection),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.selected_count, paneState.selectedPaths.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val selectionBusy = OperationManager.pathsOverlap(paneState.selectedPaths, busyPaths)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = { onTransferSelectedToOpposite(DropActionMode.MOVE) },
                                enabled = !selectionBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("batch_move_${paneId.name.lowercase()}")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.DriveFileMove,
                                    contentDescription = stringResource(R.string.cd_move_selected),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onTransferSelectedToOpposite(DropActionMode.COPY) },
                                enabled = !selectionBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("batch_copy_${paneId.name.lowercase()}")
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_selected),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Default.SelectAll,
                                    contentDescription = stringResource(R.string.cd_select_all),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRequestCompressItems(paneState.selectedPaths.toList()) },
                                enabled = !selectionBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("batch_zip_${paneId.name.lowercase()}")
                            ) {
                                Icon(
                                    Icons.Default.Archive,
                                    contentDescription = stringResource(R.string.cd_compress_selected),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { FileActions.share(context, paneState.selectedPaths) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("batch_share_${paneId.name.lowercase()}")
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = stringResource(R.string.cd_share_selected),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRequestDeleteItems(paneState.selectedPaths) },
                                enabled = !selectionBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("batch_delete_${paneId.name.lowercase()}")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_selected),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Drop Target Banner when dragging from the opposite pane
            AnimatedVisibility(
                visible = isDropTargetPane,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val folderName = File(paneState.currentPath).name.ifBlank { paneState.rootTitle }
                        Text(
                            text = "Release to Copy or Move into \"$folderName\"",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = pillColors.borderSubtle)

            // 4. Collapsible Category Filter Row (expanded via Funnel toggle or active filter)
            AnimatedVisibility(
                visible = showCategoryFilters || paneState.categoryFilter != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                CategoryFilterRow(
                    selected = paneState.categoryFilter,
                    everywhere = categoryEverywhere,
                    onSelect = onCategoryFilterChange,
                    onToggleScope = onCategoryScopeToggle
                )
            }

            PullToRefreshBox(
                isRefreshing = paneState.isLoading,
                onRefresh = onRefreshPane,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(dockScrollConnection)
                    .onGloballyPositioned { coords ->
                        listOriginInRoot = coords.positionInRoot()
                        dragDropState.registerListArea(paneId, coords.boundsInRoot())
                    }
                    // LONG-PRESS then MOVE = drag (any row/card). Lives on the pane container so it
                    // survives folder navigation while dragging (spring-loaded folders).
                    .paneLongPressDrag(
                        paneId = paneId,
                        dragDropState = dragDropState,
                        containerOriginInRoot = { listOriginInRoot },
                        onLongPressItem = { path ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!paneState.selectedPaths.contains(path)) onToggleSelection(path)
                        },
                        onDragStart = { path, rootPoint ->
                            paneState.items.firstOrNull { it.path == path }?.let { onStartDragItem(it, rootPoint) }
                        },
                        onDragFinished = { dropped ->
                            if (dropped) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    )
            ) {
                if (paneState.listingError != null) {
                    RestrictedFolderState(
                        message = paneState.listingError,
                        isAndroidRestricted = paneState.isRestrictedFolder,
                        onNavigateBack = onNavigateUp,
                        onGrantSafReadOnly = onGrantSafReadOnly
                    )
                } else if (paneState.items.isEmpty() && dragDropState.isDragging) {
                    // Empty folder reached while dragging: still allow going back up or dropping here.
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (parentPath != null) {
                            ParentFolderDropRow(paneId, parentPath, dragDropState)
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Release to drop into this folder",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (paneState.items.isEmpty() && paneState.categoryFilter != null) {
                    // A category chip is active but nothing matches: say so instead of "empty folder".
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (paneState.isLoading) "Searching…"
                            else "No ${paneState.categoryFilter.label.lowercase()} files found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (paneState.items.isEmpty()) {
                    EmptyPaneState(
                        paneTitle = paneId.title,
                        onPickPhotosVideos = onRequestPickPhotosVideos,
                        onImportFiles = onRequestImportFiles,
                        onCreateFolder = onRequestCreateFolder,
                        onCreateFile = onRequestCreateFile
                    )
                } else if (paneState.viewMode == ViewLayoutMode.LIST) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("file_list_${paneId.name.lowercase()}"),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = 4.dp,
                            bottom = 6.dp + bottomOverlayClearanceDp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (dragDropState.isDragging && parentPath != null) {
                            item(key = "__parent_drop__", contentType = "parent_drop") {
                                ParentFolderDropRow(paneId, parentPath, dragDropState)
                            }
                        }
                        items(
                            items = paneState.items,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "folder" else it.category.name }
                        ) { item ->
                            if (item.isDirectory && item.childCount < 0) {
                                LaunchedEffect(item.path) {
                                    onRequestFolderCount(item.path)
                                }
                            }
                            val isSelected = paneState.selectedPaths.contains(item.path)
                            val isHoveredFolder = dragDropState.hoveredFolder?.paneId == paneId &&
                                dragDropState.hoveredFolder?.folderPath == item.path

                            FileListRowItem(
                                paneId = paneId,
                                item = item,
                                isSelected = isSelected,
                                isBusy = OperationManager.pathsOverlap(setOf(item.path), busyPaths),
                                isHoveredAsDropFolder = isHoveredFolder,
                                dragDropState = dragDropState,
                                newDownloadCount = if (item.isDirectory) (recentFolderNewCounts[item.path] ?: 0) else 0,
                                isNewDownload = !item.isDirectory && item.path in recentFilePaths,
                                onTapItem = {
                                    onFocusPane()
                                    if (paneState.selectedPaths.isNotEmpty()) {
                                        onToggleSelection(item.path)
                                    } else if (item.isDirectory) {
                                        onNavigateToDir(item.path)
                                    } else {
                                        onOpenItem(item)
                                    }
                                },
                                onLongPressSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleSelection(item.path)
                                },
                                onToggleSelect = { onToggleSelection(item.path) },
                                onStartDrag = { startRootOffset ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStartDragItem(item, startRootOffset)
                                },
                                onMoveToOpposite = {
                                    onTransferSingleToOpposite(item, DropActionMode.MOVE)
                                },
                                onCopyToOpposite = {
                                    onTransferSingleToOpposite(item, DropActionMode.COPY)
                                },
                                onOpenInPhoneGallery = { onOpenInPhoneGallery(item) },
                                onInstallApk = { onRequestInstallApk(item) },
                                onInspect = { onInspectDetails(item) },
                                onRename = { onRequestRenameItem(item) },
                                onCompressZip = { onRequestCompressItems(listOf(item.path)) },
                                onExtractZipHere = { onRequestExtractZip(item, false) },
                                onExtractZipOpposite = { onRequestExtractZip(item, true) },
                                onDelete = { onRequestDeleteItems(listOf(item.path)) },
                                parentLabel = if (categoryEverywhere) File(item.path).parentFile?.name else null,
                                onShowInFolder = if (categoryEverywhere) ({ onShowInFolder(item) }) else null
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("file_grid_${paneId.name.lowercase()}"),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = 8.dp,
                            bottom = 8.dp + bottomOverlayClearanceDp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (dragDropState.isDragging && parentPath != null) {
                            item(key = "__parent_drop__", contentType = "parent_drop", span = { GridItemSpan(maxLineSpan) }) {
                                ParentFolderDropRow(paneId, parentPath, dragDropState)
                            }
                        }
                        items(
                            items = paneState.items,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "folder" else it.category.name }
                        ) { item ->
                            if (item.isDirectory && item.childCount < 0) {
                                LaunchedEffect(item.path) {
                                    onRequestFolderCount(item.path)
                                }
                            }
                            val isSelected = paneState.selectedPaths.contains(item.path)
                            val isHoveredFolder = dragDropState.hoveredFolder?.paneId == paneId &&
                                dragDropState.hoveredFolder?.folderPath == item.path

                            FileGridCardItem(
                                paneId = paneId,
                                item = item,
                                isSelected = isSelected,
                                isBusy = OperationManager.pathsOverlap(setOf(item.path), busyPaths),
                                isHoveredAsDropFolder = isHoveredFolder,
                                dragDropState = dragDropState,
                                newDownloadCount = if (item.isDirectory) (recentFolderNewCounts[item.path] ?: 0) else 0,
                                isNewDownload = !item.isDirectory && item.path in recentFilePaths,
                                onTapItem = {
                                    onFocusPane()
                                    if (paneState.selectedPaths.isNotEmpty()) {
                                        onToggleSelection(item.path)
                                    } else if (item.isDirectory) {
                                        onNavigateToDir(item.path)
                                    } else {
                                        onOpenItem(item)
                                    }
                                },
                                onLongPressSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleSelection(item.path)
                                },
                                onToggleSelect = { onToggleSelection(item.path) },
                                onStartDrag = { startRootOffset ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStartDragItem(item, startRootOffset)
                                },
                                onMoveToOpposite = {
                                    onTransferSingleToOpposite(item, DropActionMode.MOVE)
                                },
                                onCopyToOpposite = {
                                    onTransferSingleToOpposite(item, DropActionMode.COPY)
                                },
                                onInstallApk = { onRequestInstallApk(item) },
                                onShowInFolder = if (categoryEverywhere) ({ onShowInFolder(item) }) else null
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRowItem(
    paneId: PaneId,
    item: FileItem,
    isSelected: Boolean,
    isBusy: Boolean,
    isHoveredAsDropFolder: Boolean,
    dragDropState: DualPaneDragDropState,
    newDownloadCount: Int = 0,
    isNewDownload: Boolean = false,
    onTapItem: () -> Unit,
    onLongPressSelect: () -> Unit,
    onToggleSelect: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onMoveToOpposite: () -> Unit,
    onCopyToOpposite: () -> Unit,
    onOpenInPhoneGallery: () -> Unit,
    onInstallApk: () -> Unit = {},
    onInspect: () -> Unit,
    onRename: () -> Unit,
    onCompressZip: () -> Unit,
    onExtractZipHere: () -> Unit,
    onExtractZipOpposite: () -> Unit,
    onDelete: () -> Unit,
    parentLabel: String? = null,
    onShowInFolder: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    var handlePositionInRoot by remember { mutableStateOf(Offset.Zero) }
    var showItemMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var isFav by remember(item.path) { mutableStateOf(FavoritesStore.isFavorite(context, item.path)) }

    val isBeingDragged = dragDropState.activePayload?.items?.any { it.path == item.path } == true

    DisposableEffect(paneId, item.path, item.isDirectory) {
        onDispose {
            dragDropState.unregisterItemBounds(paneId, item.path)
            if (item.isDirectory) {
                dragDropState.unregisterFolderTarget(paneId, item.path)
            }
        }
    }

    val pillColors = LocalPillUiColors.current
    val rowColor by animateColorAsState(
        targetValue = when {
            isHoveredAsDropFolder -> MaterialTheme.colorScheme.primaryContainer
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            isBeingDragged -> pillColors.pill.copy(alpha = 0.45f)
            else -> pillColors.pill
        },
        label = "rowColor"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = when {
            isHoveredAsDropFolder || isSelected -> pillColors.accent
            else -> pillColors.borderSubtle
        },
        label = "rowBorderColor"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("file_item_${item.name}")
            .onGloballyPositioned { coords ->
                dragDropState.registerItemBounds(paneId, item.path, coords.boundsInRoot())
                if (item.isDirectory) {
                    dragDropState.registerFolderTarget(
                        paneId = paneId,
                        folderPath = item.path,
                        folderName = item.name,
                        rect = coords.boundsInRoot()
                    )
                }
            },
        shape = RoundedCornerShape(12.dp),
        color = rowColor,
        border = BorderStroke(if (isHoveredAsDropFolder || isSelected) 1.5.dp else 1.dp, rowBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onTapItem
                )
                .padding(start = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rounded square badge: Amber folder / Photo thumb / Bordered file icon / Accent check
            val categoryColor = fileCategoryTint(item.category)
            val badgeBg = when {
                isSelected -> pillColors.accent
                item.isDirectory -> pillColors.amberBg
                else -> pillColors.pane
            }
            val badgeBorder = when {
                isSelected || item.isDirectory || item.isPhoto -> null
                else -> BorderStroke(1.dp, pillColors.borderSubtle)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(badgeBg)
                    .then(if (badgeBorder != null) Modifier.border(badgeBorder, RoundedCornerShape(9.dp)) else Modifier)
                    .clickable { onToggleSelect() }
                    .testTag("select_icon_${item.name}"),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected ${item.name}",
                        tint = pillColors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (item.isPhoto) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(item.path))
                            .size(192, 192)
                            .build(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (item.isVideo) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleFilled,
                        contentDescription = "Video ${item.name}",
                        tint = categoryColor,
                        modifier = Modifier.size(19.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isHoveredAsDropFolder) {
                            Icons.Default.FolderOpen
                        } else {
                            fileCategoryIcon(item.category)
                        },
                        contentDescription = item.category.label,
                        tint = if (item.isDirectory) pillColors.amberFg else categoryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // File Name (13.5sp bold) + NEW/folder-new pill + one-line meta (11sp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = item.name,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isNewDownload) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillColors.accent)
                                .semantics(mergeDescendants = true) {}
                                .testTag("new_file_badge_${item.name}")
                        ) {
                            Text(
                                text = stringResource(R.string.badge_new_upper),
                                color = pillColors.onAccent,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else if (newDownloadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillColors.amberBg)
                                .semantics(mergeDescendants = true) {}
                                .testTag("new_folder_badge_${item.name}")
                        ) {
                            Text(
                                text = stringResource(R.string.badge_new_count, newDownloadCount),
                                color = pillColors.amberFg,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isHoveredAsDropFolder) "Drop inside" else buildString {
                        // In the category view, tell the user which folder the file lives in.
                        if (parentLabel != null) append(parentLabel).append(" • ")
                        append(item.formattedSize()).append(" • ").append(item.formattedDate())
                    },
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    color = if (isHoveredAsDropFolder) pillColors.accent
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Item Context Menu Button (48dp minimum touch target for TalkBack & accessibility)
            Box {
                IconButton(
                    onClick = { showItemMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("item_menu_${item.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_item_actions, item.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showItemMenu,
                    onDismissRequest = { showItemMenu = false },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = pillColors.menu,
                    border = BorderStroke(1.dp, pillColors.borderStrong)
                ) {
                    if (onShowInFolder != null) {
                        DropdownMenuItem(
                            text = { Text("Show in folder") },
                            leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                onShowInFolder()
                            }
                        )
                    }
                    if (item.extension.equals("apk", ignoreCase = true)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_install_apk)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.InstallMobile,
                                    contentDescription = null,
                                    tint = pillColors.accent
                                )
                            },
                            onClick = {
                                showItemMenu = false
                                onInstallApk()
                            }
                        )
                        HorizontalDivider()
                    }
                    if (item.isPhoto || item.isVideo) {
                        DropdownMenuItem(
                            text = { Text(if (item.isVideo) "Play Video" else "View in Gallery") },
                            leadingIcon = {
                                Icon(
                                    if (item.isVideo) Icons.Default.PlayCircleFilled else Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showItemMenu = false
                                onTapItem()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open in Phone Gallery App") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                            },
                            onClick = {
                                showItemMenu = false
                                onOpenInPhoneGallery()
                            }
                        )
                        HorizontalDivider()
                    }
                    if (!item.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                showItemMenu = false
                                FileActions.share(context, listOf(item.path))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open with…") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                            },
                            onClick = {
                                showItemMenu = false
                                FileActions.openWith(context, item.path)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (isFav) "Remove from favorites" else "Add to favorites") },
                        leadingIcon = {
                            Icon(
                                if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showItemMenu = false
                            isFav = FavoritesStore.toggle(context, item.path)
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Move to ${paneId.opposite().title}") },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                        },
                        onClick = {
                            showItemMenu = false
                            onMoveToOpposite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy to ${paneId.opposite().title}") },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                        },
                        onClick = {
                            showItemMenu = false
                            onCopyToOpposite()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (item.isDirectory) "Folder Properties" else "File Details & Checksum") },
                        leadingIcon = {
                            Icon(Icons.Default.Info, contentDescription = null)
                        },
                        onClick = {
                            showItemMenu = false
                            onInspect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null)
                        },
                        onClick = {
                            showItemMenu = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Compress to ZIP") },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(Icons.Default.Archive, contentDescription = null)
                        },
                        onClick = {
                            showItemMenu = false
                            onCompressZip()
                        }
                    )
                    if (item.extension.equals("zip", ignoreCase = true)) {
                        DropdownMenuItem(
                            text = { Text("Extract ZIP Here") },
                            enabled = !isBusy,
                            leadingIcon = {
                                Icon(Icons.Default.Unarchive, contentDescription = null)
                            },
                            onClick = {
                                showItemMenu = false
                                onExtractZipHere()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Extract ZIP to ${paneId.opposite().title}") },
                            enabled = !isBusy,
                            leadingIcon = {
                                Icon(Icons.Default.Unarchive, contentDescription = null)
                            },
                            onClick = {
                                showItemMenu = false
                                onExtractZipOpposite()
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Delete",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        enabled = !isBusy,
                        leadingIcon = {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showItemMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCardItem(
    paneId: PaneId,
    item: FileItem,
    isSelected: Boolean,
    isBusy: Boolean,
    isHoveredAsDropFolder: Boolean,
    dragDropState: DualPaneDragDropState,
    newDownloadCount: Int = 0,
    isNewDownload: Boolean = false,
    onTapItem: () -> Unit,
    onLongPressSelect: () -> Unit,
    onToggleSelect: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onMoveToOpposite: () -> Unit,
    onCopyToOpposite: () -> Unit,
    onInstallApk: () -> Unit = {},
    onShowInFolder: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    var handlePositionInRoot by remember { mutableStateOf(Offset.Zero) }
    var showGridMenu by remember { mutableStateOf(false) }

    DisposableEffect(paneId, item.path, item.isDirectory) {
        onDispose {
            dragDropState.unregisterItemBounds(paneId, item.path)
            if (item.isDirectory) {
                dragDropState.unregisterFolderTarget(paneId, item.path)
            }
        }
    }

    val categoryColor = fileCategoryTint(item.category)
    val pillColors = LocalPillUiColors.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                dragDropState.registerItemBounds(paneId, item.path, coords.boundsInRoot())
                if (item.isDirectory) {
                    dragDropState.registerFolderTarget(
                        paneId = paneId,
                        folderPath = item.path,
                        folderName = item.name,
                        rect = coords.boundsInRoot()
                    )
                }
            }
            .border(
                width = if (isHoveredAsDropFolder || isSelected) 1.5.dp else 1.dp,
                color = when {
                    isHoveredAsDropFolder || isSelected -> pillColors.accent
                    else -> pillColors.borderSubtle
                },
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = onTapItem
            ),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isHoveredAsDropFolder || isSelected -> MaterialTheme.colorScheme.primaryContainer
                else -> pillColors.pill
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (item.isPhoto) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    val gridContext = LocalContext.current
                    AsyncImage(
                        model = ImageRequest.Builder(gridContext)
                            .data(File(item.path))
                            .size(256, 256)
                            .build(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val gridBadgeBg = when {
                        isSelected -> pillColors.accent
                        item.isDirectory -> pillColors.amberBg
                        else -> pillColors.pane
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(gridBadgeBg)
                            .then(
                                if (!isSelected && !item.isDirectory) {
                                    Modifier.border(1.dp, pillColors.borderSubtle, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onToggleSelect() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) {
                                Icons.Default.CheckCircle
                            } else if (item.isVideo) {
                                Icons.Default.PlayCircleFilled
                            } else {
                                fileCategoryIcon(item.category)
                            },
                            contentDescription = null,
                            tint = when {
                                isSelected -> pillColors.onAccent
                                item.isDirectory -> pillColors.amberFg
                                else -> categoryColor
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .onGloballyPositioned { coords ->
                                handlePositionInRoot = coords.positionInRoot()
                            }
                            .pointerInput(item.path) {
                                detectDragGestures(
                                    onDragStart = { localOffset ->
                                        onStartDrag(handlePositionInRoot + localOffset)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDropState.updateDrag(dragAmount)
                                    },
                                    onDragEnd = {
                                        if (dragDropState.endDrag()) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    },
                                    onDragCancel = { dragDropState.cancelDrag() }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "Drag ${item.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(item.formattedSize())
                            if (isNewDownload) append(" • NEW")
                            else if (newDownloadCount > 0) append(" • $newDownloadCount new")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNewDownload || newDownloadCount > 0) pillColors.accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(
                        onClick = { showGridMenu = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_item_actions, item.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showGridMenu,
                        onDismissRequest = { showGridMenu = false },
                        shape = RoundedCornerShape(24.dp),
                        containerColor = pillColors.menu,
                        border = BorderStroke(1.dp, pillColors.borderStrong)
                    ) {
                        if (item.extension.equals("apk", ignoreCase = true)) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_install_apk)) },
                                leadingIcon = { Icon(Icons.Default.InstallMobile, contentDescription = null, tint = pillColors.accent) },
                                onClick = { showGridMenu = false; onInstallApk() }
                            )
                        }
                        if (onShowInFolder != null) {
                            DropdownMenuItem(
                                text = { Text("Show in folder") },
                                leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                onClick = { showGridMenu = false; onShowInFolder() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_copy_to_pane, paneId.opposite().title)) },
                            enabled = !isBusy,
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = { showGridMenu = false; onCopyToOpposite() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_to_pane, paneId.opposite().title)) },
                            enabled = !isBusy,
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                            onClick = { showGridMenu = false; onMoveToOpposite() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RestrictedFolderState(
    message: String,
    isAndroidRestricted: Boolean,
    onNavigateBack: () -> Unit,
    onGrantSafReadOnly: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .testTag("restricted_folder_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FolderOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isAndroidRestricted) stringResource(R.string.restricted_title) else stringResource(R.string.unreadable_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("restricted_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_back))
            }
            if (isAndroidRestricted) {
                FilledTonalButton(
                    onClick = onGrantSafReadOnly,
                    modifier = Modifier.testTag("restricted_saf_button")
                ) {
                    Text(stringResource(R.string.action_open_via_saf))
                }
            }
        }
        if (isAndroidRestricted) {
            Spacer(modifier = Modifier.height(14.dp))
            ShizukuAccessCard()
        }
    }
}

/**
 * Optional full access to Android/data and Android/obb through Shizuku.
 * The app never asks for it by itself: the user taps the button.
 */
@Composable
private fun ShizukuAccessCard() {
    val context = LocalContext.current
    val state by ShizukuFs.state.collectAsState()
    val (text, buttonLabel, action) = when (state) {
        ShizukuFs.State.NOT_INSTALLED -> Triple(
            "Shizuku is not installed. With Shizuku this app can open, copy, move and delete inside Android/data and Android/obb.",
            "Get Shizuku"
        ) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            Unit
        }
        ShizukuFs.State.NOT_RUNNING -> Triple(
            "Shizuku is installed but not running. Start it (Wireless debugging or root), then come back.",
            "Open Shizuku"
        ) {
            context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?.let { runCatching { context.startActivity(it) } }
            Unit
        }
        ShizukuFs.State.NEEDS_PERMISSION -> Triple(
            "Shizuku is running. Allow this app to use it for protected folders.",
            "Allow Shizuku access"
        ) { ShizukuFs.requestAccess() }
        ShizukuFs.State.CONNECTING -> Triple("Connecting to Shizuku…", "") { }
        ShizukuFs.State.READY -> Triple(
            "Shizuku is connected, but this folder could not be read. Pull down to refresh.",
            ""
        ) { }
    }
    Column(
        modifier = Modifier.testTag("shizuku_access_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (buttonLabel.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { action() }) { Text(buttonLabel) }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Needs Shizuku to be started again after a reboot. /data/data stays off-limits without root.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyPaneState(
    paneTitle: String,
    onPickPhotosVideos: () -> Unit,
    onImportFiles: () -> Unit,
    onCreateFolder: () -> Unit,
    onCreateFile: () -> Unit
) {
    val pillColors = LocalPillUiColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(
                    color = pillColors.pill,
                    shape = CircleShape
                )
                .border(
                    width = 1.dp,
                    color = pillColors.borderStrong,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = null,
                tint = pillColors.accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.empty_folder_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.empty_folder_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = pillColors.accent,
                contentColor = pillColors.onAccent,
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onPickPhotosVideos() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Add Photos/Videos",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Surface(
                color = pillColors.pill,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
                border = BorderStroke(1.dp, pillColors.borderSubtle),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onImportFiles() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Import Files",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Surface(
                color = pillColors.pill,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = CircleShape,
                border = BorderStroke(1.dp, pillColors.borderSubtle),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onCreateFolder() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("New Folder", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
            }
            Surface(
                color = pillColors.pill,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = CircleShape,
                border = BorderStroke(1.dp, pillColors.borderSubtle),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onCreateFile() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("New File", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * Shown at the top of the list while dragging inside a sub-folder. Hover it to go up one level,
 * or release on it to drop the items into the parent folder.
 */
@Composable
private fun ParentFolderDropRow(
    paneId: PaneId,
    parentPath: String,
    dragDropState: DualPaneDragDropState
) {
    val pillColors = LocalPillUiColors.current
    val isHovered = dragDropState.hoveredFolder?.paneId == paneId &&
        dragDropState.hoveredFolder?.folderPath == parentPath

    DisposableEffect(paneId, parentPath) {
        onDispose { dragDropState.unregisterFolderTarget(paneId, parentPath) }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                dragDropState.registerFolderTarget(
                    paneId = paneId,
                    folderPath = parentPath,
                    folderName = "parent folder",
                    rect = coords.boundsInRoot()
                )
            },
        shape = CircleShape,
        border = BorderStroke(1.dp, if (isHovered) pillColors.accent else pillColors.borderStrong),
        color = if (isHovered) MaterialTheme.colorScheme.primaryContainer else pillColors.pill
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Default.ArrowUpward,
                contentDescription = null,
                tint = pillColors.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Hold here to go up",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}


/**
 * Quick type filter: All / Photo / Video / Audio / PDF / Document / Text / ZIP / APK.
 * A chip shows that type from the WHOLE device by default; the first chip toggles
 * between "Everywhere" and "This folder" while a type is selected.
 */
@Composable
private fun CategoryFilterRow(
    selected: FileCategory?,
    everywhere: Boolean,
    onSelect: (FileCategory?) -> Unit,
    onToggleScope: () -> Unit
) {
    val pillColors = LocalPillUiColors.current
    val options = listOf<FileCategory?>(
        null, FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO, FileCategory.PDF,
        FileCategory.DOCUMENT, FileCategory.TEXT, FileCategory.ARCHIVE, FileCategory.APK
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selected != null) {
            item(key = "scope_toggle") {
                FilterChip(
                    modifier = Modifier.height(28.dp),
                    selected = everywhere,
                    onClick = onToggleScope,
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = pillColors.pill,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = pillColors.accent,
                        selectedLabelColor = pillColors.onAccent
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = everywhere,
                        borderColor = pillColors.borderSubtle,
                        selectedBorderColor = Color.Transparent
                    ),
                    label = {
                        Text(
                            text = if (everywhere) "Everywhere" else "This folder",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }
        items(options) { category ->
            val isChipSelected = selected == category
            FilterChip(
                modifier = Modifier.height(28.dp),
                selected = isChipSelected,
                onClick = { onSelect(category) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = pillColors.pill,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = pillColors.accent,
                    selectedLabelColor = pillColors.onAccent
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isChipSelected,
                    borderColor = pillColors.borderSubtle,
                    selectedBorderColor = Color.Transparent
                ),
                label = {
                    Text(
                        text = category?.label ?: "All",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}
