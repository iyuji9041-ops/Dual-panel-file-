package com.zaswix.dualfiles.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zaswix.dualfiles.model.DockBehaviorMode
import com.zaswix.dualfiles.model.SortOption
import com.zaswix.dualfiles.model.SplitOrientation
import com.zaswix.dualfiles.model.ViewLayoutMode
import com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dualFilesDataStore: DataStore<Preferences> by preferencesDataStore(name = "dualfiles_prefs")

data class PersistedPanePrefs(
    val currentPath: String? = null,
    val rootPath: String? = null,
    val rootTitle: String? = null,
    val sortOption: SortOption = SortOption.NAME_ASC,
    val viewMode: ViewLayoutMode = ViewLayoutMode.LIST,
    val showHidden: Boolean = false
)

data class PersistedAppPrefs(
    val leftPane: PersistedPanePrefs = PersistedPanePrefs(),
    val rightPane: PersistedPanePrefs = PersistedPanePrefs(),
    val darkThemeOverride: Boolean? = true,
    val paletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.TONAL_SLATE_DARK,
    val lastDarkPaletteStyle: MaterialPaletteStyle = MaterialPaletteStyle.TONAL_SLATE_DARK,
    val splitOrientation: SplitOrientation = SplitOrientation.HORIZONTAL,
    val hasUserOverriddenSplit: Boolean = false,
    val dockBehaviorMode: DockBehaviorMode = DockBehaviorMode.FLOAT,
    val newDownloadSeenCutoffMs: Long = 0L,
    val dismissedNewDownloadPaths: Set<String> = emptySet()
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val LEFT_PATH = stringPreferencesKey("left_path")
        val LEFT_ROOT_PATH = stringPreferencesKey("left_root_path")
        val LEFT_ROOT_TITLE = stringPreferencesKey("left_root_title")
        val LEFT_SORT = stringPreferencesKey("left_sort")
        val LEFT_VIEW_MODE = stringPreferencesKey("left_view_mode")
        val LEFT_SHOW_HIDDEN = booleanPreferencesKey("left_show_hidden")

        val RIGHT_PATH = stringPreferencesKey("right_path")
        val RIGHT_ROOT_PATH = stringPreferencesKey("right_root_path")
        val RIGHT_ROOT_TITLE = stringPreferencesKey("right_root_title")
        val RIGHT_SORT = stringPreferencesKey("right_sort")
        val RIGHT_VIEW_MODE = stringPreferencesKey("right_view_mode")
        val RIGHT_SHOW_HIDDEN = booleanPreferencesKey("right_show_hidden")

        val DARK_THEME = stringPreferencesKey("dark_theme_override")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val LAST_DARK_PALETTE_STYLE = stringPreferencesKey("last_dark_palette_style")
        val SPLIT_ORIENTATION = stringPreferencesKey("split_orientation")
        val HAS_OVERRIDDEN_SPLIT = booleanPreferencesKey("has_overridden_split")
        val DOCK_BEHAVIOR_MODE = stringPreferencesKey("dock_behavior_mode")
        val NEW_DOWNLOAD_CUTOFF_MS = longPreferencesKey("new_download_cutoff_ms")
        val DISMISSED_NEW_DOWNLOAD_PATHS = stringSetPreferencesKey("dismissed_new_download_paths")
    }

    suspend fun load(): PersistedAppPrefs {
        return runCatching {
            context.dualFilesDataStore.data.map { prefs ->
                val palette = MaterialPaletteStyle.fromPersisted(prefs[Keys.PALETTE_STYLE])
                val lastDark = MaterialPaletteStyle.fromPersisted(prefs[Keys.LAST_DARK_PALETTE_STYLE])
                    .let { if (it.isLight) MaterialPaletteStyle.TONAL_SLATE_DARK else it }
                PersistedAppPrefs(
                    leftPane = PersistedPanePrefs(
                        currentPath = prefs[Keys.LEFT_PATH],
                        rootPath = prefs[Keys.LEFT_ROOT_PATH],
                        rootTitle = prefs[Keys.LEFT_ROOT_TITLE],
                        sortOption = enumOrDefault(prefs[Keys.LEFT_SORT], SortOption.NAME_ASC),
                        viewMode = enumOrDefault(prefs[Keys.LEFT_VIEW_MODE], ViewLayoutMode.LIST),
                        showHidden = prefs[Keys.LEFT_SHOW_HIDDEN] ?: false
                    ),
                    rightPane = PersistedPanePrefs(
                        currentPath = prefs[Keys.RIGHT_PATH],
                        rootPath = prefs[Keys.RIGHT_ROOT_PATH],
                        rootTitle = prefs[Keys.RIGHT_ROOT_TITLE],
                        sortOption = enumOrDefault(prefs[Keys.RIGHT_SORT], SortOption.NAME_ASC),
                        viewMode = enumOrDefault(prefs[Keys.RIGHT_VIEW_MODE], ViewLayoutMode.LIST),
                        showHidden = prefs[Keys.RIGHT_SHOW_HIDDEN] ?: false
                    ),
                    darkThemeOverride = when (prefs[Keys.DARK_THEME]) {
                        "true" -> true
                        "false" -> false
                        "system" -> null
                        else -> !palette.isLight
                    },
                    paletteStyle = palette,
                    lastDarkPaletteStyle = lastDark,
                    splitOrientation = enumOrDefault(prefs[Keys.SPLIT_ORIENTATION], SplitOrientation.HORIZONTAL),
                    hasUserOverriddenSplit = prefs[Keys.HAS_OVERRIDDEN_SPLIT] ?: false,
                    dockBehaviorMode = enumOrDefault(prefs[Keys.DOCK_BEHAVIOR_MODE], DockBehaviorMode.FLOAT),
                    newDownloadSeenCutoffMs = prefs[Keys.NEW_DOWNLOAD_CUTOFF_MS] ?: 0L,
                    dismissedNewDownloadPaths = prefs[Keys.DISMISSED_NEW_DOWNLOAD_PATHS] ?: emptySet()
                )
            }.first()
        }.getOrDefault(PersistedAppPrefs())
    }

    suspend fun save(snapshot: PersistedAppPrefs) {
        runCatching {
            context.dualFilesDataStore.edit { prefs ->
                snapshot.leftPane.currentPath?.let { prefs[Keys.LEFT_PATH] = it }
                snapshot.leftPane.rootPath?.let { prefs[Keys.LEFT_ROOT_PATH] = it }
                snapshot.leftPane.rootTitle?.let { prefs[Keys.LEFT_ROOT_TITLE] = it }
                prefs[Keys.LEFT_SORT] = snapshot.leftPane.sortOption.name
                prefs[Keys.LEFT_VIEW_MODE] = snapshot.leftPane.viewMode.name
                prefs[Keys.LEFT_SHOW_HIDDEN] = snapshot.leftPane.showHidden

                snapshot.rightPane.currentPath?.let { prefs[Keys.RIGHT_PATH] = it }
                snapshot.rightPane.rootPath?.let { prefs[Keys.RIGHT_ROOT_PATH] = it }
                snapshot.rightPane.rootTitle?.let { prefs[Keys.RIGHT_ROOT_TITLE] = it }
                prefs[Keys.RIGHT_SORT] = snapshot.rightPane.sortOption.name
                prefs[Keys.RIGHT_VIEW_MODE] = snapshot.rightPane.viewMode.name
                prefs[Keys.RIGHT_SHOW_HIDDEN] = snapshot.rightPane.showHidden

                prefs[Keys.DARK_THEME] = when (snapshot.darkThemeOverride) {
                    true -> "true"
                    false -> "false"
                    null -> "system"
                }
                prefs[Keys.PALETTE_STYLE] = snapshot.paletteStyle.name
                prefs[Keys.LAST_DARK_PALETTE_STYLE] = snapshot.lastDarkPaletteStyle.name
                prefs[Keys.SPLIT_ORIENTATION] = snapshot.splitOrientation.name
                prefs[Keys.HAS_OVERRIDDEN_SPLIT] = snapshot.hasUserOverriddenSplit
                prefs[Keys.DOCK_BEHAVIOR_MODE] = snapshot.dockBehaviorMode.name
                prefs[Keys.NEW_DOWNLOAD_CUTOFF_MS] = snapshot.newDownloadSeenCutoffMs
                prefs[Keys.DISMISSED_NEW_DOWNLOAD_PATHS] = snapshot.dismissedNewDownloadPaths.take(200).toSet()
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
