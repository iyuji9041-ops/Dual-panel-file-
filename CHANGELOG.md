# Changelog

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
