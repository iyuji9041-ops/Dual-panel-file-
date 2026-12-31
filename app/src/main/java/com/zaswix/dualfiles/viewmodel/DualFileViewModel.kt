package com.zaswix.dualfiles.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaswix.dualfiles.data.DirectoryWatcher
import com.zaswix.dualfiles.data.FileActions
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.data.OperationManager
import com.zaswix.dualfiles.data.PersistedAppPrefs
import com.zaswix.dualfiles.data.PersistedPanePrefs
import com.zaswix.dualfiles.data.UserPreferencesStore
import com.zaswix.dualfiles.data.ShizukuFs
import com.zaswix.dualfiles.model.ApkInstallPrompt
import com.zaswix.dualfiles.model.ApkInstallerApp
import com.zaswix.dualfiles.model.ConflictDecision
import com.zaswix.dualfiles.model.ConflictPrompt
import com.zaswix.dualfiles.model.CategoryScope
import com.zaswix.dualfiles.model.DockBehaviorMode
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.FileCategory
import com.zaswix.dualfiles.model.FileDetailsInfo
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.ItemTransferResult
import com.zaswix.dualfiles.model.ListingResult
import com.zaswix.dualfiles.model.MediaGallerySession
import com.zaswix.dualfiles.model.NewFileTemplate
import com.zaswix.dualfiles.model.OperationProgress
import com.zaswix.dualfiles.model.PaneId
import com.zaswix.dualfiles.model.PaneState
import com.zaswix.dualfiles.model.PendingDropRequest
import com.zaswix.dualfiles.model.RecentDownloadEntry
import com.zaswix.dualfiles.model.SortOption
import com.zaswix.dualfiles.model.SplitOrientation
import com.zaswix.dualfiles.model.StorageRoot
import com.zaswix.dualfiles.model.TransferRecord
import com.zaswix.dualfiles.model.ViewLayoutMode
import com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DragPayload(
    val sourcePane: PaneId,
    val items: List<FileItem>,
    val primaryItem: FileItem
)

data class DualFileUiState(
    val leftPane: PaneState = PaneState(paneId = PaneId.LEFT),
    val rightPane: PaneState = PaneState(paneId = PaneId.RIGHT),
    val activePane: PaneId = PaneId.LEFT,
    val splitOrientation: SplitOrientation = SplitOrientation.VERTICAL,
    val hasUserOverriddenSplit: Boolean = false,
    val storageRoots: List<StorageRoot> = emptyList(),
    val transferHistory: List<TransferRecord> = emptyList(),
    val latestUndoRecord: TransferRecord? = null,
    val statusMessage: String? = null,
    val pendingDropRequest: PendingDropRequest? = null,
    val mediaGallerySession: MediaGallerySession? = null,
    val inspectedFileDetails: FileDetailsInfo? = null,
    val isTransferLogVisible: Boolean = false,
    val activeOperations: List<OperationProgress> = emptyList(),
    val busyPaths: Set<String> = emptySet(),
    val activeConflict: ConflictPrompt? = null,
    val lastOperationDetails: List<ItemTransferResult> = emptyList(),
    val isOperationDetailsVisible: Boolean = false,
    val paletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.MP_OLED_DARK,
    val lastDarkPaletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.MP_OLED_DARK,
    val darkThemeOverride: Boolean? = true,
    val dockBehaviorMode: DockBehaviorMode = DockBehaviorMode.DOCKED,
    val recentDownloads: List<RecentDownloadEntry> = emptyList(),
    val recentFolderNewCounts: Map<String, Int> = emptyMap(),
    val recentFilePaths: Set<String> = emptySet(),
    val newDownloadSeenCutoffMs: Long = 0L,
    val dismissedNewDownloadPaths: Set<String> = emptySet(),
    val pendingApkInstall: ApkInstallPrompt? = null
) {
    fun pane(id: PaneId): PaneState = if (id == PaneId.LEFT) leftPane else rightPane
}

private data class PaneListingParams(
    val path: String,
    val rootPath: String,
    val rootTitle: String,
    val sortOption: SortOption,
    val categoryFilter: FileCategory?,
    val categoryScope: CategoryScope,
    val showHidden: Boolean,
    val searchQuery: String,
    val safTreeUri: String?,
    val refreshTick: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class DualFileViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FileRepository(application.applicationContext)
    private val operationManager = OperationManager.getInstance(application.applicationContext)
    private val prefsStore = UserPreferencesStore(application.applicationContext)

    private val _uiState = MutableStateFlow(DualFileUiState())
    val uiState: StateFlow<DualFileUiState> = _uiState.asStateFlow()

    // Recycle Bin contents (refreshed when the bin dialog opens or an item is restored/purged).
    private val _trash = MutableStateFlow<List<com.zaswix.dualfiles.data.TrashEntry>>(emptyList())
    val trash: StateFlow<List<com.zaswix.dualfiles.data.TrashEntry>> = _trash.asStateFlow()

    private val leftRefreshTick = MutableStateFlow(0L)
    private val rightRefreshTick = MutableStateFlow(0L)

    private val childCountCacheLock = Any()
    private val childCountCache = object : LinkedHashMap<String, Int>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?): Boolean = size > 500
    }
    private val pendingCountPaths = mutableSetOf<String>()

    init {
        // Optional Shizuku bridge: never asks for permission by itself.
        ShizukuFs.init(application.applicationContext)
        viewModelScope.launch {
            ShizukuFs.state.collect { shizukuState ->
                // As soon as Shizuku is usable, protected folders that failed before can load.
                if (shizukuState == ShizukuFs.State.READY) refreshBothPanes()
            }
        }
        startPaneListingPipeline(PaneId.LEFT, leftRefreshTick)
        startPaneListingPipeline(PaneId.RIGHT, rightRefreshTick)
        startDirectoryWatcher(PaneId.LEFT)
        startDirectoryWatcher(PaneId.RIGHT)
        startDownloadFolderWatchers()
        observeOperationEngine()
        viewModelScope.launch {
            initializeWorkspaces()
            refreshRecentDownloads()
            val interrupted = operationManager.recoverInterruptedOperations()
            if (interrupted.isNotEmpty()) {
                val restored = interrupted.any { it.contains("restored") }
                postMessage(
                    "Cleaned up ${interrupted.size} interrupted operation(s) from previous session" +
                        if (restored) ". Your original files were restored." else ""
                )
            }
        }
    }

    private fun startPaneListingPipeline(paneId: PaneId, refreshTickFlow: StateFlow<Long>) {
        viewModelScope.launch {
            var lastQuery = ""
            val paramsFlow = uiState.map { state ->
                val pane = state.pane(paneId)
                PaneListingParams(
                    path = pane.currentPath,
                    rootPath = pane.rootPath,
                    rootTitle = pane.rootTitle,
                    sortOption = pane.sortOption,
                    categoryFilter = pane.categoryFilter,
                    categoryScope = pane.categoryScope,
                    showHidden = pane.showHidden,
                    searchQuery = pane.searchQuery,
                    safTreeUri = pane.safTreeUri,
                    refreshTick = 0L
                )
            }
            kotlinx.coroutines.flow.combine(paramsFlow, refreshTickFlow) { p, tick ->
                p.copy(refreshTick = tick)
            }
                .distinctUntilChanged()
                .collectLatest { params ->
                    if (params.path.isBlank()) return@collectLatest

                    val isSearch = params.searchQuery.isNotBlank()
                    val queryChanged = params.searchQuery != lastQuery
                    lastQuery = params.searchQuery

                    updatePaneState(paneId) {
                        it.copy(
                            isLoading = true,
                            isSearching = isSearch
                        )
                    }

                    if (isSearch && queryChanged) {
                        delay(300L)
                    }

                    val countsSnapshot = synchronized(childCountCacheLock) { childCountCache.toMap() }
                    val listingResult = withContext(Dispatchers.IO) {
                        if (params.categoryFilter != null &&
                            params.categoryScope == CategoryScope.EVERYWHERE &&
                            params.safTreeUri == null
                        ) {
                            // Category chip = every file of that type on the device, as one flat list.
                            repository.listCategoryEverywhere(
                                category = params.categoryFilter,
                                sortOption = params.sortOption,
                                searchQuery = params.searchQuery,
                                showHidden = params.showHidden
                            )
                        } else if (params.safTreeUri != null) {
                            repository.listSafTreeChildren(
                                treeUriString = params.safTreeUri,
                                sortOption = params.sortOption,
                                showHidden = params.showHidden,
                                categoryFilter = params.categoryFilter
                            )
                        } else {
                            repository.listDirectory(
                                dirPath = params.path,
                                sortOption = params.sortOption,
                                searchQuery = params.searchQuery,
                                showHidden = params.showHidden,
                                categoryFilter = params.categoryFilter,
                                cachedChildCounts = countsSnapshot
                            )
                        }
                    }

                    val breadcrumbs = withContext(Dispatchers.IO) {
                        repository.buildBreadcrumbs(
                            currentPath = params.path,
                            rootPath = params.rootPath,
                            rootTitle = params.rootTitle
                        )
                    }
                    val (free, total) = withContext(Dispatchers.IO) {
                        repository.getStorageSpace(params.path)
                    }

                    updatePaneState(paneId) { pane ->
                        when (listingResult) {
                            is ListingResult.Success -> {
                                val validPaths = listingResult.items.map { it.path }.toSet()
                                pane.copy(
                                    items = listingResult.items,
                                    breadcrumbs = breadcrumbs,
                                    selectedPaths = pane.selectedPaths.intersect(validPaths),
                                    freeSpaceBytes = free,
                                    totalSpaceBytes = total,
                                    isLoading = false,
                                    isSearching = false,
                                    listingError = null,
                                    isRestrictedFolder = false
                                )
                            }
                            is ListingResult.Unreadable -> {
                                pane.copy(
                                    items = emptyList(),
                                    breadcrumbs = breadcrumbs,
                                    selectedPaths = emptySet(),
                                    freeSpaceBytes = free,
                                    totalSpaceBytes = total,
                                    isLoading = false,
                                    isSearching = false,
                                    listingError = listingResult.reason,
                                    isRestrictedFolder = listingResult.isAndroidRestricted
                                )
                            }
                            is ListingResult.Missing -> {
                                pane.copy(
                                    items = emptyList(),
                                    breadcrumbs = breadcrumbs,
                                    selectedPaths = emptySet(),
                                    freeSpaceBytes = free,
                                    totalSpaceBytes = total,
                                    isLoading = false,
                                    isSearching = false,
                                    listingError = listingResult.reason,
                                    isRestrictedFolder = false
                                )
                            }
                        }
                    }
                }
        }
    }

    private fun startDirectoryWatcher(paneId: PaneId) {
        viewModelScope.launch {
            uiState
                .map { it.pane(paneId).currentPath }
                .distinctUntilChanged()
                .flatMapLatest { path ->
                    if (path.isBlank()) emptyFlow() else DirectoryWatcher.observeDirectory(path, debounceMs = 300L)
                }
                .collect {
                    refreshPane(paneId)
                    refreshRecentDownloads()
                }
        }
    }

    private fun startDownloadFolderWatchers() {
        viewModelScope.launch {
            uiState
                .map { state ->
                    state.storageRoots
                        .map { File(it.rootPath, "Download").absolutePath }
                        .distinct()
                }
                .distinctUntilChanged()
                .flatMapLatest { downloadDirs ->
                    if (downloadDirs.isEmpty()) {
                        emptyFlow()
                    } else {
                        kotlinx.coroutines.flow.merge(
                            *downloadDirs.map { DirectoryWatcher.observeDirectory(it, debounceMs = 400L) }.toTypedArray()
                        )
                    }
                }
                .collect {
                    refreshRecentDownloads()
                    refreshPane(PaneId.LEFT)
                    refreshPane(PaneId.RIGHT)
                }
        }
    }

    fun refreshRecentDownloads() {
        val snapshotState = _uiState.value
        val roots = snapshotState.storageRoots.map { it.rootPath }.ifEmpty {
            listOfNotNull(
                snapshotState.leftPane.rootPath.takeIf { it.isNotBlank() },
                snapshotState.rightPane.rootPath.takeIf { it.isNotBlank() }
            ).distinct()
        }
        if (roots.isEmpty()) return

        viewModelScope.launch {
            val result = repository.scanRecentDownloads(
                rootPaths = roots,
                seenCutoffMs = _uiState.value.newDownloadSeenCutoffMs,
                dismissedPaths = _uiState.value.dismissedNewDownloadPaths
            )
            _uiState.update { state ->
                state.copy(
                    recentDownloads = result.entries,
                    recentFolderNewCounts = result.folderNewCounts,
                    recentFilePaths = result.newFilePaths
                )
            }
        }
    }

    fun markRecentDownloadSeen(filePath: String) {
        if (filePath !in _uiState.value.recentFilePaths) return
        _uiState.update { state ->
            state.copy(dismissedNewDownloadPaths = state.dismissedNewDownloadPaths + filePath)
        }
        persistPreferences()
        refreshRecentDownloads()
    }

    fun markAllRecentDownloadsSeen() {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                newDownloadSeenCutoffMs = now,
                dismissedNewDownloadPaths = emptySet(),
                recentDownloads = emptyList(),
                recentFolderNewCounts = emptyMap(),
                recentFilePaths = emptySet()
            )
        }
        persistPreferences()
    }

    fun jumpToRecentDownload(paneId: PaneId, entry: RecentDownloadEntry) {
        val folder = File(entry.folderPath)
        if (!folder.isDirectory) return
        setActivePane(paneId)
        val matchingRoot = _uiState.value.storageRoots.firstOrNull { root ->
            entry.folderPath == root.rootPath || entry.folderPath.startsWith(
                if (root.rootPath.endsWith("/")) root.rootPath else root.rootPath + "/"
            )
        }
        updatePaneState(paneId) { pane ->
            pane.copy(
                rootPath = matchingRoot?.rootPath ?: pane.rootPath,
                rootTitle = matchingRoot?.title ?: pane.rootTitle,
                currentPath = folder.absolutePath,
                categoryFilter = null,
                searchQuery = "",
                selectedPaths = setOf(entry.filePath),
                safTreeUri = null
            )
        }
        persistPreferences()
    }

    private fun observeOperationEngine() {
        viewModelScope.launch {
            operationManager.activeOperations.collect { ops ->
                _uiState.update { it.copy(activeOperations = ops) }
            }
        }
        viewModelScope.launch {
            operationManager.busyPaths.collect { paths ->
                _uiState.update { it.copy(busyPaths = paths) }
            }
        }
        viewModelScope.launch {
            operationManager.activeConflict.collect { conflict ->
                _uiState.update { it.copy(activeConflict = conflict) }
            }
        }
        viewModelScope.launch {
            operationManager.operationEvents.collect { summary ->
                val undo = summary.undoRecord
                _uiState.update { state ->
                    state.copy(
                        transferHistory = if (undo != null) listOf(undo) + state.transferHistory else state.transferHistory,
                        latestUndoRecord = undo,
                        lastOperationDetails = summary.details,
                        statusMessage = summary.message
                    )
                }
                refreshBothPanes()
            }
        }
    }

    /** Called by the lifecycle-aware STARTED collector in the UI. */
    suspend fun refreshStorageSpace() {
        for (paneId in listOf(PaneId.LEFT, PaneId.RIGHT)) {
            val path = _uiState.value.pane(paneId).currentPath
            if (path.isBlank()) continue
            val (free, total) = withContext(Dispatchers.IO) {
                repository.getStorageSpace(path)
            }
            val pane = _uiState.value.pane(paneId)
            if (pane.freeSpaceBytes != free || pane.totalSpaceBytes != total) {
                updatePaneState(paneId) { it.copy(freeSpaceBytes = free, totalSpaceBytes = total) }
            }
        }
    }

    fun requestChildCount(paneId: PaneId, folderPath: String) {
        synchronized(childCountCacheLock) {
            if (childCountCache.containsKey(folderPath) || !pendingCountPaths.add(folderPath)) return
        }
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                repository.countDirectChildren(folderPath)
            }
            synchronized(childCountCacheLock) {
                pendingCountPaths.remove(folderPath)
                if (count >= 0) childCountCache[folderPath] = count
            }
            if (count >= 0) {
                updatePaneState(paneId) { pane ->
                    val updatedItems = pane.items.map { item ->
                        if (item.path == folderPath && item.childCount != count) {
                            item.copy(childCount = count)
                        } else item
                    }
                    pane.copy(items = updatedItems)
                }
            }
        }
    }

    /** Call after the user grants "All files access" so the SD card / shared storage appear. */
    fun reloadStorageRoots() {
        viewModelScope.launch {
            val roots = withContext(Dispatchers.IO) { repository.getStorageRoots() }
            _uiState.update { it.copy(storageRoots = roots) }
            // Access was just granted: move panes out of the private app folder onto real storage.
            if (roots.any { it.id == "device_internal" }) {
                val (defaultLeft, defaultRight) = defaultPaneTargets(roots)
                val state = _uiState.value
                var moved = false
                if (repository.isAppSandboxPath(state.leftPane.rootPath)) { applyPaneTarget(PaneId.LEFT, defaultLeft); moved = true }
                if (repository.isAppSandboxPath(state.rightPane.rootPath)) { applyPaneTarget(PaneId.RIGHT, defaultRight); moved = true }
                if (moved) persistPreferences()
            }
            refreshBothPanes()
        }
    }

    private data class PaneTarget(val path: String, val rootPath: String, val title: String)

    /** Left = Internal Storage; right = SD card if present, otherwise Internal Storage opened at Download. */
    private fun defaultPaneTargets(roots: List<StorageRoot>): Pair<PaneTarget, PaneTarget> {
        val internal = roots.firstOrNull { it.id == "device_internal" }
        val removable = roots.firstOrNull { it.id.startsWith("volume_") }
        val first = internal ?: roots.first()
        val left = PaneTarget(first.rootPath, first.rootPath, first.title)
        val right = when {
            removable != null -> PaneTarget(removable.rootPath, removable.rootPath, removable.title)
            internal != null -> {
                val downloads = File(internal.rootPath, "Download")
                PaneTarget(
                    if (downloads.isDirectory) downloads.absolutePath else internal.rootPath,
                    internal.rootPath,
                    internal.title
                )
            }
            else -> left
        }
        return left to right
    }

    /** Saved pane position wins, unless it is gone or is the old private sandbox while real storage exists. */
    private fun resolvePaneTarget(saved: PersistedPanePrefs, default: PaneTarget, hasRealStorage: Boolean): PaneTarget {
        val path = saved.currentPath?.takeIf { File(it).isDirectory } ?: return default
        val root = saved.rootPath?.takeIf { File(it).isDirectory } ?: return default
        if (hasRealStorage && repository.isAppSandboxPath(root)) return default
        val title = saved.rootTitle?.takeIf { it.isNotBlank() } ?: default.title
        return PaneTarget(path, root, title)
    }

    private fun applyPaneTarget(paneId: PaneId, target: PaneTarget) {
        updatePaneState(paneId) { pane ->
            pane.copy(
                currentPath = target.path,
                rootPath = target.rootPath,
                rootTitle = target.title,
                selectedPaths = emptySet(),
                searchQuery = "",
                safTreeUri = null
            )
        }
    }

    private suspend fun initializeWorkspaces() {
        val (roots, saved) = withContext(Dispatchers.IO) {
            repository.getStorageRoots() to prefsStore.load()
        }
        val (defaultLeft, defaultRight) = defaultPaneTargets(roots)
        val hasRealStorage = roots.any { it.id == "device_internal" }
        val leftTarget = resolvePaneTarget(saved.leftPane, defaultLeft, hasRealStorage)
        val rightTarget = resolvePaneTarget(saved.rightPane, defaultRight, hasRealStorage)
        val leftPath = leftTarget.path
        val leftRoot = leftTarget.rootPath
        val leftTitle = leftTarget.title
        val rightPath = rightTarget.path
        val rightRoot = rightTarget.rootPath
        val rightTitle = rightTarget.title

        val (freeA, totalA) = withContext(Dispatchers.IO) { repository.getStorageSpace(leftPath) }
        val (freeB, totalB) = withContext(Dispatchers.IO) { repository.getStorageSpace(rightPath) }

        _uiState.update { state ->
            state.copy(
                storageRoots = roots,
                darkThemeOverride = saved.darkThemeOverride,
                paletteStyle = saved.paletteStyle,
                lastDarkPaletteStyle = saved.lastDarkPaletteStyle,
                splitOrientation = saved.splitOrientation,
                hasUserOverriddenSplit = saved.hasUserOverriddenSplit,
                dockBehaviorMode = saved.dockBehaviorMode,
                newDownloadSeenCutoffMs = saved.newDownloadSeenCutoffMs,
                dismissedNewDownloadPaths = saved.dismissedNewDownloadPaths,
                leftPane = state.leftPane.copy(
                    currentPath = leftPath,
                    rootPath = leftRoot,
                    rootTitle = leftTitle,
                    sortOption = saved.leftPane.sortOption,
                    viewMode = saved.leftPane.viewMode,
                    showHidden = saved.leftPane.showHidden,
                    freeSpaceBytes = freeA,
                    totalSpaceBytes = totalA
                ),
                rightPane = state.rightPane.copy(
                    currentPath = rightPath,
                    rootPath = rightRoot,
                    rootTitle = rightTitle,
                    sortOption = saved.rightPane.sortOption,
                    viewMode = saved.rightPane.viewMode,
                    showHidden = saved.rightPane.showHidden,
                    freeSpaceBytes = freeB,
                    totalSpaceBytes = totalB
                )
            )
        }
    }

    fun refreshBothPanes() {
        refreshPane(PaneId.LEFT)
        refreshPane(PaneId.RIGHT)
        refreshRecentDownloads()
    }

    fun refreshPane(paneId: PaneId) {
        val currentPath = _uiState.value.pane(paneId).currentPath
        if (currentPath.isNotBlank()) {
            synchronized(childCountCacheLock) {
                val prefix = if (currentPath.endsWith(File.separator)) currentPath else currentPath + File.separator
                childCountCache.keys.removeAll { it == currentPath || it.startsWith(prefix) }
            }
        }
        if (paneId == PaneId.LEFT) {
            leftRefreshTick.update { it + 1 }
        } else {
            rightRefreshTick.update { it + 1 }
        }
    }

    fun setCategoryFilter(paneId: PaneId, category: FileCategory?) {
        // A new chip clears the selection: the old selection belongs to a different list.
        updatePaneState(paneId) { it.copy(categoryFilter = category, selectedPaths = emptySet()) }
    }

    /** Toggles the open category chip between "Everywhere" and "This folder only". */
    fun toggleCategoryScope(paneId: PaneId) {
        updatePaneState(paneId) {
            it.copy(
                categoryScope = if (it.categoryScope == CategoryScope.EVERYWHERE) CategoryScope.FOLDER
                else CategoryScope.EVERYWHERE,
                selectedPaths = emptySet()
            )
        }
    }

    /** "Show in folder": leaves the category list and opens the file's own folder. */
    fun showItemInFolder(paneId: PaneId, itemPath: String) {
        val parent = File(itemPath).parentFile ?: return
        if (!parent.isDirectory) return
        setActivePane(paneId)
        updatePaneState(paneId) { pane ->
            pane.copy(
                categoryFilter = null,
                currentPath = parent.absolutePath,
                selectedPaths = emptySet(),
                searchQuery = "",
                safTreeUri = null
            )
        }
        persistPreferences()
    }

    fun setActivePane(paneId: PaneId) {
        _uiState.update { it.copy(activePane = paneId) }
    }

    fun navigateToDirectory(paneId: PaneId, path: String) {
        val dir = File(path)
        // Protected folders (Android/data|obb) can look "missing" to the app but are fine via Shizuku.
        val viaShizuku = ShizukuFs.isReady && ShizukuFs.isRestrictedPath(path)
        if (!viaShizuku && (!dir.exists() || !dir.isDirectory)) return
        setActivePane(paneId)
        updatePaneState(paneId) { pane ->
            pane.copy(
                currentPath = dir.absolutePath,
                selectedPaths = emptySet(),
                searchQuery = "",
                safTreeUri = null
            )
        }
        persistPreferences()
    }

    fun grantSafTreeForPane(paneId: PaneId, treeUri: String) {
        updatePaneState(paneId) { pane ->
            pane.copy(safTreeUri = treeUri, listingError = null)
        }
    }

    fun switchStorageRoot(paneId: PaneId, root: StorageRoot) {
        setActivePane(paneId)
        updatePaneState(paneId) { pane ->
            pane.copy(
                currentPath = root.rootPath,
                rootPath = root.rootPath,
                rootTitle = root.title,
                selectedPaths = emptySet(),
                searchQuery = "",
                safTreeUri = null
            )
        }
        persistPreferences()
    }

    fun navigateUp(paneId: PaneId): Boolean {
        val pane = _uiState.value.pane(paneId)
        if (pane.safTreeUri != null) {
            updatePaneState(paneId) { it.copy(safTreeUri = null) }
            return true
        }
        val currentFile = File(pane.currentPath)
        val rootFile = File(pane.rootPath)
        if (runCatching { currentFile.canonicalPath == rootFile.canonicalPath }.getOrDefault(false)) {
            return false
        }
        val parent = currentFile.parentFile ?: return false
        navigateToDirectory(paneId, parent.absolutePath)
        return true
    }

    fun toggleSelection(paneId: PaneId, itemPath: String) {
        setActivePane(paneId)
        updatePaneState(paneId) { pane ->
            val updated = pane.selectedPaths.toMutableSet()
            if (updated.contains(itemPath)) {
                updated.remove(itemPath)
            } else {
                updated.add(itemPath)
            }
            pane.copy(selectedPaths = updated)
        }
    }

    fun selectAllInPane(paneId: PaneId) {
        setActivePane(paneId)
        updatePaneState(paneId) { pane ->
            val allPaths = pane.items.map { it.path }.toSet()
            val nextSelection = if (pane.selectedPaths.size == allPaths.size) emptySet() else allPaths
            pane.copy(selectedPaths = nextSelection)
        }
    }

    fun clearSelection(paneId: PaneId) {
        updatePaneState(paneId) { it.copy(selectedPaths = emptySet()) }
    }

    fun updateSearchQuery(paneId: PaneId, query: String) {
        updatePaneState(paneId) { it.copy(searchQuery = query) }
    }

    fun updateSortOption(paneId: PaneId, sortOption: SortOption) {
        updatePaneState(paneId) { it.copy(sortOption = sortOption) }
        persistPreferences()
    }

    fun toggleShowHidden(paneId: PaneId) {
        updatePaneState(paneId) { it.copy(showHidden = !it.showHidden) }
        persistPreferences()
    }

    fun toggleViewLayoutMode(paneId: PaneId) {
        updatePaneState(paneId) { pane ->
            val next = if (pane.viewMode == ViewLayoutMode.LIST) ViewLayoutMode.GRID else ViewLayoutMode.LIST
            pane.copy(viewMode = next)
        }
        persistPreferences()
    }

    fun toggleSplitOrientation() {
        _uiState.update { state ->
            val next = if (state.splitOrientation == SplitOrientation.VERTICAL) {
                SplitOrientation.HORIZONTAL
            } else {
                SplitOrientation.VERTICAL
            }
            state.copy(splitOrientation = next, hasUserOverriddenSplit = true)
        }
        persistPreferences()
    }

    fun applyResponsiveSplitDefault(isWideScreen: Boolean) {
        _uiState.update { state ->
            if (state.hasUserOverriddenSplit) state
            else state.copy(
                // MP-Manager style: panes are ALWAYS side-by-side by default, even on phones.
                // (Old behaviour stacked them top/bottom on narrow screens and ate the whole screen.)
                // The user can still switch to top/bottom manually from the top-bar menu.
                splitOrientation = SplitOrientation.HORIZONTAL
            )
        }
    }

    fun swapPanes() {
        _uiState.update { state ->
            val leftCopy = state.leftPane
            val rightCopy = state.rightPane
            state.copy(
                leftPane = rightCopy.copy(paneId = PaneId.LEFT),
                rightPane = leftCopy.copy(paneId = PaneId.RIGHT)
            )
        }
        persistPreferences()
        postMessage("Swapped Pane A and Pane B")
    }

    fun mirrorActivePaneToOpposite() {
        val activeId = _uiState.value.activePane
        val oppositeId = activeId.opposite()
        val sourcePane = _uiState.value.pane(activeId)
        updatePaneState(oppositeId) { opposite ->
            opposite.copy(
                currentPath = sourcePane.currentPath,
                rootPath = sourcePane.rootPath,
                rootTitle = sourcePane.rootTitle,
                selectedPaths = emptySet(),
                safTreeUri = sourcePane.safTreeUri
            )
        }
        persistPreferences()
        postMessage("Synced ${activeId.title} folder to ${oppositeId.title}")
    }

    private fun persistPreferences() {
        val s = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            prefsStore.save(
                PersistedAppPrefs(
                    leftPane = PersistedPanePrefs(
                        currentPath = s.leftPane.currentPath.takeIf { it.isNotBlank() },
                        rootPath = s.leftPane.rootPath.takeIf { it.isNotBlank() },
                        rootTitle = s.leftPane.rootTitle.takeIf { it.isNotBlank() },
                        sortOption = s.leftPane.sortOption,
                        viewMode = s.leftPane.viewMode,
                        showHidden = s.leftPane.showHidden
                    ),
                    rightPane = PersistedPanePrefs(
                        currentPath = s.rightPane.currentPath.takeIf { it.isNotBlank() },
                        rootPath = s.rightPane.rootPath.takeIf { it.isNotBlank() },
                        rootTitle = s.rightPane.rootTitle.takeIf { it.isNotBlank() },
                        sortOption = s.rightPane.sortOption,
                        viewMode = s.rightPane.viewMode,
                        showHidden = s.rightPane.showHidden
                    ),
                    darkThemeOverride = s.darkThemeOverride,
                    paletteStyle = s.paletteStyle,
                    lastDarkPaletteStyle = s.lastDarkPaletteStyle,
                    splitOrientation = s.splitOrientation,
                    hasUserOverriddenSplit = s.hasUserOverriddenSplit,
                    dockBehaviorMode = s.dockBehaviorMode,
                    newDownloadSeenCutoffMs = s.newDownloadSeenCutoffMs,
                    dismissedNewDownloadPaths = s.dismissedNewDownloadPaths
                )
            )
        }
    }

    fun buildDragPayload(paneId: PaneId, draggedItem: FileItem): DragPayload {
        val pane = _uiState.value.pane(paneId)
        val batchItems = if (pane.selectedPaths.contains(draggedItem.path) && pane.selectedPaths.size > 1) {
            pane.items.filter { pane.selectedPaths.contains(it.path) }
        } else {
            listOf(draggedItem)
        }
        return DragPayload(
            sourcePane = paneId,
            items = batchItems,
            primaryItem = draggedItem
        )
    }

    /**
     * When the user drops dragged file(s) onto a folder or opposite pane,
     * prompt the user to choose whether to COPY or MOVE before executing the transfer.
     */
    fun onDropItems(
        payload: DragPayload,
        targetPaneId: PaneId,
        targetFolderOverridePath: String? = null
    ) {
        val targetPaneState = _uiState.value.pane(targetPaneId)
        val destinationDir = targetFolderOverridePath ?: targetPaneState.currentPath
        val folderName = File(destinationDir).name.ifBlank { targetPaneState.rootTitle }

        // Dropping back into the very folder the items came from (same pane) = user changed their
        // mind (a "cancel"), so don't pop a pointless Copy/Move dialog.
        if (payload.sourcePane == targetPaneId &&
            payload.items.all { File(it.path).parent == destinationDir }
        ) return

        _uiState.update {
            it.copy(
                pendingDropRequest = PendingDropRequest(
                    sourcePane = payload.sourcePane,
                    targetPane = targetPaneId,
                    items = payload.items,
                    targetDirPath = destinationDir,
                    targetDisplayName = "${targetPaneId.title} / $folderName"
                )
            )
        }
    }

    /**
     * Also prompt "Copy or Move?" when the user taps the Center Bridge transfer button with selected items.
     */
    fun requestBridgeTransferPrompt(sourcePaneId: PaneId) {
        val sourcePane = _uiState.value.pane(sourcePaneId)
        val targetPaneId = sourcePaneId.opposite()
        val targetPane = _uiState.value.pane(targetPaneId)

        if (sourcePane.selectedPaths.isEmpty()) {
            postMessage("Long-press to select items or drag any item across panes.")
            return
        }
        val selectedItems = sourcePane.items.filter { sourcePane.selectedPaths.contains(it.path) }
        if (selectedItems.isEmpty()) return

        val folderName = File(targetPane.currentPath).name.ifBlank { targetPane.rootTitle }
        _uiState.update {
            it.copy(
                pendingDropRequest = PendingDropRequest(
                    sourcePane = sourcePaneId,
                    targetPane = targetPaneId,
                    items = selectedItems,
                    targetDirPath = targetPane.currentPath,
                    targetDisplayName = "${targetPaneId.title} / $folderName"
                )
            )
        }
    }

    fun confirmPendingDrop(chosenAction: DropActionMode) {
        val pending = _uiState.value.pendingDropRequest ?: return
        _uiState.update { it.copy(pendingDropRequest = null) }
        executeTransfer(
            sourcePaths = pending.items.map { it.path },
            targetDirPath = pending.targetDirPath,
            actionMode = chosenAction,
            sourcePaneToClear = pending.sourcePane
        )
    }

    fun dismissPendingDrop() {
        _uiState.update { it.copy(pendingDropRequest = null) }
    }

    fun transferSelectedToOppositePane(sourcePaneId: PaneId, actionMode: DropActionMode) {
        val sourcePane = _uiState.value.pane(sourcePaneId)
        val targetPane = _uiState.value.pane(sourcePaneId.opposite())
        if (sourcePane.selectedPaths.isEmpty()) {
            postMessage("Long-press files to select or drag any item to transfer.")
            return
        }
        executeTransfer(
            sourcePaths = sourcePane.selectedPaths.toList(),
            targetDirPath = targetPane.currentPath,
            actionMode = actionMode,
            sourcePaneToClear = sourcePaneId
        )
    }

    fun transferSingleItemToOppositePane(sourcePaneId: PaneId, item: FileItem, actionMode: DropActionMode) {
        val targetPane = _uiState.value.pane(sourcePaneId.opposite())
        executeTransfer(
            sourcePaths = listOf(item.path),
            targetDirPath = targetPane.currentPath,
            actionMode = actionMode,
            sourcePaneToClear = sourcePaneId
        )
    }

    private fun executeTransfer(
        sourcePaths: List<String>,
        targetDirPath: String,
        actionMode: DropActionMode,
        sourcePaneToClear: PaneId
    ) {
        operationManager.submitTransfer(
            sourcePaths = sourcePaths,
            targetDirPath = targetDirPath,
            actionMode = actionMode
        ) { summary ->
            if (summary.undoRecord != null) {
                clearSelection(sourcePaneToClear)
            }
        }
    }

    fun cancelOperation(operationId: String) {
        operationManager.cancelOperation(operationId)
    }

    fun resolveConflict(decision: ConflictDecision) {
        operationManager.resolveConflict(decision)
    }

    fun setOperationDetailsVisible(visible: Boolean) {
        _uiState.update { it.copy(isOperationDetailsVisible = visible) }
    }

    fun undoLatestTransfer() {
        val record = _uiState.value.latestUndoRecord ?: return
        undoTransferRecord(record)
    }

    fun undoTransferRecord(record: TransferRecord) {
        viewModelScope.launch {
            repository.undoTransfer(record).onSuccess { msg ->
                _uiState.update { state ->
                    state.copy(
                        transferHistory = state.transferHistory.map {
                            if (it.id == record.id) it.copy(canUndo = false) else it
                        },
                        latestUndoRecord = null,
                        statusMessage = msg
                    )
                }
                refreshBothPanes()
            }.onFailure { err ->
                postMessage(err.message ?: "Could not undo transfer.")
            }
        }
    }

    fun createNewFolder(paneId: PaneId, folderName: String) {
        val parentPath = _uiState.value.pane(paneId).currentPath
        viewModelScope.launch {
            repository.createFolder(parentPath, folderName).onSuccess { created ->
                refreshBothPanes()
                postMessage("Created folder '${created.name}' in ${paneId.title}")
            }.onFailure { err ->
                postMessage(err.message ?: "Failed to create folder.")
            }
        }
    }

    fun createFromTemplate(paneId: PaneId, template: NewFileTemplate, customName: String) {
        val finalName = customName.ifBlank { template.defaultName }
        val parentPath = _uiState.value.pane(paneId).currentPath
        viewModelScope.launch {
            repository.createFile(parentPath, finalName, template.defaultContent).onSuccess { created ->
                refreshBothPanes()
                postMessage("Created '${created.name}' in ${paneId.title}")
            }.onFailure { err ->
                postMessage(err.message ?: "Failed to create file.")
            }
        }
    }

    fun renameFileItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            repository.renameItem(item.path, newName).onSuccess { renamed ->
                refreshBothPanes()
                postMessage("Renamed to '${renamed.name}'")
            }.onFailure { err ->
                postMessage(err.message ?: "Rename failed.")
            }
        }
    }

    /** Delete = move to Recycle Bin (stays until user restores or permanently deletes). */
    fun deleteItemsInPane(paneId: PaneId, paths: Collection<String>) {
        if (OperationManager.pathsOverlap(paths.toSet(), _uiState.value.busyPaths)) {
            postMessage("Wait for the running operation on these items to finish.")
            return
        }
        viewModelScope.launch {
            repository.moveToTrash(paths).onSuccess { count ->
                clearSelection(paneId)
                refreshBothPanes()
                refreshTrash()
                postMessage("Moved $count item${if (count == 1) "" else "s"} to Recycle Bin")
            }.onFailure { err ->
                postMessage(err.message ?: "Delete failed.")
            }
        }
    }

    fun refreshTrash() {
        viewModelScope.launch { _trash.value = repository.listTrash() }
    }

    fun restoreFromTrash(id: String) {
        viewModelScope.launch {
            repository.restoreFromTrash(id).onSuccess { restoredPath ->
                refreshTrash()
                refreshBothPanes()
                postMessage("Restored to ${File(restoredPath).parent ?: restoredPath}")
            }.onFailure { err ->
                postMessage(err.message ?: "Restore failed.")
            }
        }
    }

    fun purgeFromTrash(id: String) {
        viewModelScope.launch {
            repository.purgeFromTrash(id)
            refreshTrash()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val n = repository.emptyTrash()
            refreshTrash()
            postMessage("Recycle Bin emptied ($n item${if (n == 1) "" else "s"} removed)")
        }
    }

    fun compressItemsToZip(paneId: PaneId, paths: List<String>, archiveName: String, toOppositePane: Boolean) {
        val destDir = if (toOppositePane) {
            _uiState.value.pane(paneId.opposite()).currentPath
        } else {
            _uiState.value.pane(paneId).currentPath
        }
        operationManager.submitCompress(
            sourcePaths = paths,
            destinationDirPath = destDir,
            archiveName = archiveName
        ) {
            clearSelection(paneId)
        }
    }

    fun extractZip(paneId: PaneId, zipItem: FileItem, extractToOppositePane: Boolean) {
        val targetPane = if (extractToOppositePane) paneId.opposite() else paneId
        val destDir = _uiState.value.pane(targetPane).currentPath
        operationManager.submitExtract(
            zipPath = zipItem.path,
            targetDirPath = destDir,
            targetLabel = targetPane.title
        )
    }

    fun importFilesFromSaf(paneId: PaneId, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val destDir = _uiState.value.pane(paneId).currentPath
        viewModelScope.launch {
            repository.importExternalUris(uris, destDir).onSuccess { importResult ->
                refreshBothPanes()
                val msg = if (importResult.failedItems.isEmpty()) {
                    "Added ${importResult.importedCount} file(s) into ${paneId.title}"
                } else {
                    "Added ${importResult.importedCount} file(s), ${importResult.failedItems.size} failed"
                }
                postMessage(msg)
            }.onFailure { err ->
                postMessage(err.message ?: "Failed to add files.")
            }
        }
    }

    /**
     * Opens a file when tapped:
     * - If it's a Photo or Video, opens the full-screen Media Gallery & Video Player (with swipe between all media in the pane).
     * - If it's an APK, opens the APK Install & Installer Chooser dialog.
     * - Otherwise opens the File Inspector & Text/Code Editor.
     */
    fun openFileOrMedia(paneId: PaneId, item: FileItem) {
        markRecentDownloadSeen(item.path)
        if (item.extension.equals("apk", ignoreCase = true)) {
            requestInstallApk(item)
        } else if (item.isPhoto || item.isVideo) {
            val paneItems = _uiState.value.pane(paneId).items
            val mediaItems = paneItems.filter { it.isPhoto || it.isVideo }
            val index = mediaItems.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    mediaGallerySession = MediaGallerySession(
                        paneId = paneId,
                        mediaItems = mediaItems.ifEmpty { listOf(item) },
                        initialIndex = index
                    )
                )
            }
        } else {
            openFileInspector(item)
        }
    }

    fun requestInstallApk(item: FileItem) {
        markRecentDownloadSeen(item.path)
        viewModelScope.launch {
            val appCtx = getApplication<Application>().applicationContext
            val (metadata, installers, canInstall) = withContext(Dispatchers.IO) {
                Triple(
                    FileActions.readApkMetadata(appCtx, item.path),
                    FileActions.discoverApkInstallers(appCtx),
                    FileActions.canRequestPackageInstalls(appCtx)
                )
            }
            _uiState.update {
                it.copy(
                    pendingApkInstall = ApkInstallPrompt(
                        item = item,
                        metadata = metadata,
                        installers = installers,
                        canRequestPackageInstalls = canInstall
                    )
                )
            }
        }
    }

    fun refreshApkInstallPromptPermission() {
        val current = _uiState.value.pendingApkInstall ?: return
        val appCtx = getApplication<Application>().applicationContext
        val canInstall = FileActions.canRequestPackageInstalls(appCtx)
        if (canInstall != current.canRequestPackageInstalls) {
            _uiState.update {
                it.copy(pendingApkInstall = current.copy(canRequestPackageInstalls = canInstall))
            }
        }
    }

    fun dismissApkInstall() {
        _uiState.update { it.copy(pendingApkInstall = null) }
    }

    fun launchApkInstaller(installer: ApkInstallerApp?) {
        val prompt = _uiState.value.pendingApkInstall ?: return
        val appCtx = getApplication<Application>().applicationContext
        _uiState.update { it.copy(pendingApkInstall = null) }
        FileActions.launchApkInstaller(appCtx, prompt.item.path, installer).onFailure { err ->
            postMessage(err.message ?: "Unable to launch package installer.")
        }
    }

    fun openUnknownSourcesSettings() {
        val appCtx = getApplication<Application>().applicationContext
        FileActions.openUnknownSourcesSettings(appCtx)
    }

    fun closeMediaGallery() {
        _uiState.update { it.copy(mediaGallerySession = null) }
    }

    fun openInPhoneGalleryApp(path: String) {
        repository.openInExternalSystemViewer(path).onFailure {
            postMessage("No external gallery or player found for this file.")
        }
    }

    fun openFileInspector(item: FileItem) {
        viewModelScope.launch {
            repository.inspectFileDetails(item.path).onSuccess { details ->
                _uiState.update { it.copy(inspectedFileDetails = details) }
            }.onFailure { err ->
                postMessage(err.message ?: "Unable to inspect file.")
            }
        }
    }

    fun closeFileInspector() {
        _uiState.update { it.copy(inspectedFileDetails = null) }
    }

    fun saveEditedFileContent(path: String, updatedContent: String) {
        viewModelScope.launch {
            repository.saveFileTextContent(path, updatedContent).onSuccess { updatedItem ->
                refreshBothPanes()
                openFileInspector(updatedItem)
                postMessage("Saved changes to '${updatedItem.name}'")
            }.onFailure { err ->
                postMessage(err.message ?: "Failed to save file.")
            }
        }
    }

    fun setTransferLogVisible(visible: Boolean) {
        _uiState.update { it.copy(isTransferLogVisible = visible) }
    }

    fun setDockBehaviorMode(mode: DockBehaviorMode) {
        _uiState.update { it.copy(dockBehaviorMode = mode) }
        persistPreferences()
    }

    fun setPaletteStyle(style: MaterialPaletteStyle) {
        _uiState.update { state ->
            state.copy(
                paletteStyle = style,
                darkThemeOverride = !style.isLight,
                lastDarkPaletteStyle = if (!style.isLight) style else state.lastDarkPaletteStyle
            )
        }
        persistPreferences()
    }

    fun toggleDarkTheme() {
        _uiState.update { state ->
            val currentlyLight = state.paletteStyle.isLight
            val nextStyle = if (currentlyLight) {
                state.lastDarkPaletteStyle.let { if (it.isLight) MaterialPaletteStyle.MP_OLED_DARK else it }
            } else {
                MaterialPaletteStyle.DAYLIGHT_NEUMORPH
            }
            state.copy(
                paletteStyle = nextStyle,
                darkThemeOverride = !nextStyle.isLight
            )
        }
        persistPreferences()
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null, latestUndoRecord = null) }
    }

    private fun postMessage(msg: String) {
        _uiState.update {
            it.copy(
                statusMessage = msg,
                latestUndoRecord = null,
                lastOperationDetails = emptyList()
            )
        }
    }

    private fun updatePaneState(paneId: PaneId, transform: (PaneState) -> PaneState) {
        _uiState.update { state ->
            if (paneId == PaneId.LEFT) {
                state.copy(leftPane = transform(state.leftPane))
            } else {
                state.copy(rightPane = transform(state.rightPane))
            }
        }
    }
}
