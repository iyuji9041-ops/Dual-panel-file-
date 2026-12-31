# Changelog

## [1.5.0] - 2026-12-31

### Added
- **MP Pure Black (`MP_OLED_DARK`) theme** as default (`#000000` canvas, `#080808` panes, `#0A0A0A` bars, `#242424` hairline dividers, `#5E5E5E` strong outline, `#FFFFFF` accent, warm amber folder icons). Total themes updated to 7.
- **Option A maximum-space edge-to-edge layout**: `0dp` outer padding, flat `0dp`-radius panes and rows, `1dp` center hairline divider, compact single-line pane headers with a `2dp` top active bar (replaces the bulky `"Active"` text pill), compact `42dp` top bar and docked `46dp` bottom bar.
- **Toggleable "Resize panes" mode** in the top overflow menu: expands the `1dp` divider into a draggable `32dp` grip with a floating `50/50 · Done` pill.
- **Extension-preserving middle ellipsis** (`FileNameEllipsizer.kt`) so trailing extensions (`.apk`, `.mp4`, `.zip`) stay visible on narrow dual panes.
- **Per-row `⋮` removed**: long-press and release opens the full item context menu, while long-press and move still starts drag-and-drop; tapping the icon toggles selection.

### Security & Data Safety
- Added `.nomedia` marker creation inside `.dualfiles_trash` roots so trashed media does not pollute the gallery.
- Added `isProtectedOrTrashPath()` guards across `moveToTrash()`, `deleteItems()`, and `transferItems(MOVE)` to block deleting or moving volume roots, app-private roots, `.dualfiles_trash`, anything inside it, or any ancestor containing it.
- Added `FileRepository.normalizeStoragePath()` (`/sdcard`, `/data/media/0`, trailing slashes) used by both path safety checks and `OperationManager.canonicalOf()`.
- Added `fsync` in `writeMetaAtomically()` for crash-safe Recycle Bin metadata writes and busy-path overlap guard in `deleteItemsInPane()`.

## [1.4.0] - 2026-12-20

### Changed (daily-use)
- First launch now opens **real storage**: left pane = Internal Storage, right pane = SD card / USB if present, otherwise Internal Storage opened at `Download`. The old private "Storage Drive A/B" sandbox and its empty demo folders are gone (it is only a fallback while "All files access" is not granted).
- Panes that were saved inside the old sandbox are moved to real storage automatically, also right after "All files access" is granted.
- Top bar badge shows "Left" / "Right" instead of "Drive A / Drive B".

### Fixed
- Fixed `LazyColumn` duplicate key crash in New Downloads sheet (`scanRecentDownloads` now shares `visitedCanonicalDirs` across overlapping roots, sorts roots outermost-first, deduplicates by canonical file path, and the UI guards with `distinctBy`).
- Fixed silent 64 KB text editor truncation data-loss bug: files up to 256 KB can be previewed read-only with a clear notice, and only files ≤ 64 KB can be edited and saved in full.
- Added confirmation dialogs before **Delete forever** and **Empty bin** in Recycle Bin, and disabled silent automatic 30-day trash purging on app launch.
- Hardened ZIP creation: free-space pre-check (64 MB safety margin), automatic unique names for duplicate filenames across folders, `fsync` before closing/renaming, post-write `ZipFile` integrity verification, rejecting all-skipped empty archives, and listing skipped items in Operation Details.
- Gallery / MediaStore index is updated after copy, move, delete (Recycle Bin & direct delete), restore from Recycle Bin, rename, undo (including `(restored)` filenames), new file, text save, ZIP extract and import.
- Keep non-empty legacy app folders reachable in the storage picker after upgrading from v1.3.x, and canonicalize paths in `isAppSandboxPath()`.
- Launcher icon is now a transparent vector (was a 1024 px JPG, which also broke the themed/monochrome icon). Removed the unused 700 KB storage banner image.
- Theme renamed from template name `Theme.MyApplication` to `Theme.DualFiles`; version aligned to 1.4.0 (code 5).

### Security
- Blocked destructive Shizuku operations (`move`, `delete`, `rename`) on raw symlinks and aligned `rename()` filename validation with `validateFileName()`.

## [1.1.0] - 2026-12-04

### Added
- Cropped, privacy-safe app screenshots in `docs/screenshots/` and embedded gallery in `README.md`.
- Category chips (Photo, Video, Audio, PDF, Document, Text, ZIP, APK) list that type from the whole device (MediaStore first, bounded walk as fallback). "Everywhere / This folder" chip switches the scope, "Show in folder" jumps to the parent.
- Optional Shizuku support for Android/data and Android/obb: browse, copy, move, rename, new folder, Recycle Bin and restore. Never requested automatically; the app stays offline. Limits: Replace and Undo are not offered inside protected folders, progress is per item, no editing/extracting there.

### Data-loss fixes
- Crash recovery no longer deletes the original file of an interrupted "Replace": `.replace_bak_*` is restored to its name when the new copy never finished.
- `moveToTrash` keeps the trash copy when the source was only partly removed (it used to delete the only full copy).
- Saving a text file is atomic (temp file + fsync + rename) and checks free space first.
- "Replace" now sends the overwritten item to the Recycle Bin instead of deleting it for good.
- Large files (over 32 MB) are fully hash-verified before a MOVE removes the source.
- Moving a folder keeps nested symlinks instead of destroying them.
- One extension table for all categories; `.ts` is video only above 5 MB, otherwise code.

### Security
- Scoped `FileProvider` `file_paths.xml` to `storage` volumes (excluding `/data/data`) and blocked `openInExternalSystemViewer` from sharing app-private or `.dualfiles_trash` files.
- Tightened `PrivilegedFsService` (Shizuku uid 2000) boundaries: `list`/`copy`/`move` require `Android/(data|obb)` involvement, and destructive trash access is restricted strictly to volume-root `.dualfiles_trash/<entry-id>` directories.
- Validated Recycle Bin `.meta` restore paths in `restoreFromTrash()` against volume roots, traversal segments, and app-private directories.

### Removed
- "Storage & theme" menu item and sheet (it scanned the app's own sandbox, so it always showed 0 B).

## [1.0.0] - 2026-11-30

### Added
- **Application Identity & Release Setup**: Finalized package `com.zaswix.dualfiles`, Gradle 9.6.1 / AGP 9.5.0 / Kotlin 2.4.21 / `compileSdk 37.1` / `targetSdk 37` / `minSdk 24`, R8 minification & resource shrinking, git-ignored keystore signing support, and GitHub Actions CI/CD workflow.
- **Operation Engine & Foreground Service**: Single-queue `OperationManager` (sequential for overlapping paths, parallel for disjoint paths), crash-recovery `OperationJournal` cleanup, Android 14+ `dataSync` `FileOperationService` with Android 15 `onTimeout` compliance and Cancel notification action, conflict resolution dialog, and per-item operation details dialog.
- **Performance & Persistence**: `UserPreferencesStore` (Jetpack DataStore) for pane paths, sort order, view mode, hidden-file toggle, and theme settings; `DirectoryWatcher` (`FileObserver`); debounced/bounded recursive search; lazy folder child counts; pull-to-refresh; and SAF (`OpenDocumentTree`) fallback for restricted folders.
- **UI, Accessibility & Media Safety**: Predictive back navigation hierarchy, drag-and-drop auto-scroll edge fix & count badge, 48 dp minimum touch targets, TalkBack Copy/Move actions in Grid view, 2048 px gallery downsampling + `VideoView` cleanup, 64 KB text editor cap, and complete `strings.xml` extraction.
- **Unit & Instrumentation Tests**: Replaced template placeholders with `FileNameValidatorAndModelTest`, `FileRepositorySafetyTest`, `OperationManagerTest`, `ListingAndSearchTest`, `DualFileUiTest`, and `DualFilesInstrumentedTest`.
- **Store & Compliance Docs**: Added `PRIVACY_POLICY.md`, `STORE_LISTING.md`, `CHANGELOG.md`, `RELEASE_CHECKLIST.md`, and updated `README.md`.

### Security & Privacy
- Removed unused template metadata, hardcoded keystore credentials, and unused Gradle plugins/dependencies.
- Omitted `android.permission.INTERNET`, disabled device/cloud backup (`android:allowBackup="false"`), locked `backup_rules.xml` / `data_extraction_rules.xml`, and restricted `FileProvider` `file_paths.xml` to user-managed volumes.
- Protected cross-volume copy/move, undo, ZIP compression/extraction (zip-slip & resource caps), Recycle Bin (per-volume `.dualfiles_trash` + 30-day purge), FAT filename validation, and SAF `.part` imports against silent data loss.
