# DualFiles Material (`com.zaswix.dualfiles`)

DualFiles Material is a privacy-first, 100% offline dual-pane Android file manager built with Kotlin, Jetpack Compose, and Material 3.

## Screenshots

| Dark Dual-Pane | Grid View & Pane Menu | List View & Transfer Bar |
| :---: | :---: | :---: |
| ![Dark Dual-Pane](docs/screenshots/01-dark-side-by-side.jpg) | ![Grid View & Pane Menu](docs/screenshots/02-grid-and-pane-menu.jpg) | ![List View & Transfer Bar](docs/screenshots/03-transfer-bar-and-filters.jpg) |

| Empty Folder Actions | New File Dialog | Light Theme Dual-Pane |
| :---: | :---: | :---: |
| ![Empty Folder Actions](docs/screenshots/04-empty-folder-actions.jpg) | ![New File Dialog](docs/screenshots/05-new-file-dialog.jpg) | ![Light Theme Dual-Pane](docs/screenshots/06-light-theme-split.jpg) |

## Features

- **Dual-Pane Browsing**: Independent left/right (landscape & tablet) or top/bottom (portrait) file panes with breadcrumb navigation, list/grid views, sorting, category filters, and hidden-file toggle.
- **Cross-Pane Drag & Drop**: Long-press any item or multi-selection and drag it into the target pane or destination folder for Copy or Move, with edge auto-scroll, item count badge, and haptic feedback.
- **Safe Batch Operation Engine**:
  - Single-queue scheduler (`OperationManager`): overlapping path operations run sequentially while disjoint operations run in parallel.
  - Background `ForegroundService` (`dataSync`) with live byte/file progress, Android 14+ foreground service compliance, Android 15 `onTimeout` handling, and one-tap **Cancel**.
  - Same-volume atomic rename or cross-volume `.part` staged transfers verified by byte length, SHA-256 checksum (for files <= 32 MB), and preserved timestamps.
  - Crash/kill recovery journal (`OperationJournal`) that cleans up orphaned `.part` staging files on startup.
  - Interactive conflict resolution dialog (**Keep Both**, **Skip**, **Replace**, with **Apply to all**), Snackbar **Undo**, and per-item **Details** breakdown.
- **Soft Recycle Bin**: Per-volume `.dualfiles_trash` folders with UUID metadata, restore with collision-safe naming (`name (restored).ext`), 30-day automatic purge, and storage warning when space is tight.
- **ZIP Archives**: Compress and extract `.zip` files with UTF-8 filenames, zip-slip canonical path defense, entry/size/free-space limits, and clean `.part` staging.
- **Built-In Viewers & Whole-Device Category View**:
  - Category chips (`Photo`, `Video`, `Audio`, `PDF`, `Document`, `Text`, `ZIP`, `APK`) list matching files across the entire device (`Everywhere` / `This folder` toggle + `Show in folder` jump).
  - Swipeable full-screen image and video gallery (`MediaGalleryViewer`) with 2048 px downsampling and proper `VideoView` resource cleanup.
  - Lightweight atomic text viewer/editor (capped at 64 KB).
- **Responsive Navigation & Optional Shizuku Access**: Debounced recursive search (capped at depth 5 / 500 results / 2.5 s), `FileObserver` live directory watcher, pull-to-refresh, SAF (`OpenDocumentTree`) fallback and optional **Shizuku** integration for `Android/data` & `Android/obb` (only started when requested by the user), Material 3 / Frosted AMOLED Dark & Light themes, TalkBack labels, 48 dp touch targets, and predictive back support.

## Permissions & Why Each Is Required

DualFiles Material declares **no `INTERNET` permission** and has zero network capabilities. Only local file management and foreground progress notifications are requested:

| Permission | Scope | Reason |
| :--- | :--- | :--- |
| `MANAGE_EXTERNAL_STORAGE` | Android 11+ (API 30+) | Core functionality: browse, copy, move, rename, compress, extract, and delete files across shared internal storage, SD cards, and USB OTG volumes. |
| `READ_EXTERNAL_STORAGE` | `maxSdkVersion="32"` | Legacy read access on Android 7.0–12L devices. |
| `WRITE_EXTERNAL_STORAGE` | `maxSdkVersion="29"` | Legacy write access on Android 7.0–10 devices. |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_DATA_SYNC` | Android 9+ / 14+ | Keep long-running copy, move, compress, and extract operations alive reliably when the user switches apps. |
| `POST_NOTIFICATIONS` | Android 13+ (API 33+) | Optional notification showing active transfer progress and a **Cancel** action (transfers still work if denied). |

## Known Limitations

- **Restricted System Folders (`Android/data` & `Android/obb`)**: Android 11+ blocks direct filesystem access to other apps' private `Android/data` and `Android/obb` directories. DualFiles Material offers an optional **Shizuku** integration (user-initiated only) as well as a **Grant folder access (SAF)** button (`OpenDocumentTree`); note that inside Shizuku-protected folders Replace/Undo/archive extract/text edit are intentionally omitted.
- **Local & Removable Storage Only**: No cloud drives, SMB, FTP, or WebDAV in v1.1.0.
- **ZIP Archives Only**: `.zip` creation and extraction are supported; `.rar`, `.7z`, and `.tar` are not yet supported.

## Building & Verification

> **Requirements**: JDK 21, Android Gradle Plugin 9.5.0, Gradle 9.6.1 (`compileSdk 37.1`, `targetSdk 37`, `minSdk 24`).

```bash
# Debug APK
./gradlew assembleDebug

# Full CI verification (clean build, unit & Robolectric tests, lint, release APK)
./gradlew clean assembleDebug assembleRelease lint test

# Play Store signed App Bundle
./gradlew bundleRelease
```

### Release Signing Setup

Release builds read credentials from either environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or a git-ignored `keystore.properties` file in the repository root. If neither is set, `assembleRelease` builds an unsigned APK with a Gradle warning.

1. Generate an upload keystore:
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000
   ```
2. Create `keystore.properties` in the repository root (already listed in `.gitignore`):
   ```properties
   storeFile=my-upload-key.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=upload
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Build release outputs:
   ```bash
   ./gradlew assembleRelease bundleRelease
   ```
4. For GitHub Actions CI/CD, configure repository secrets `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.

## License

Licensed under the GNU General Public License v3.0 (GPL-3.0). See [LICENSE](LICENSE) for full details.
