# Changelog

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
