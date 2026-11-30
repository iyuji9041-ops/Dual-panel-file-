# Release Checklist — DualFiles Material v1.0.0

## 1. Keystore & Signing Preparation
- [ ] Generate a dedicated release upload keystore (`my-upload-key.jks`) with a 2048-bit RSA key (`validity 10000`) and store a redundant offline backup of the `.jks` file and passwords in a password manager (never commit to Git).
- [ ] Confirm GitHub Actions secrets (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or local `keystore.properties` match the upload key intended for Google Play App Signing.

## 2. Automated Verification & Release Artifacts
- [x] Run `./gradlew clean assembleDebug assembleRelease lint test` in CI with zero errors and zero failing tests.
- [ ] Build the signed Android App Bundle for Google Play upload:
  ```bash
  ./gradlew clean bundleRelease
  ```
- [ ] Verify the merged release manifest (`app/build/intermediates/merged_manifest/release/processReleaseManifest/AndroidManifest.xml`) contains **no** `android.permission.INTERNET` entry.
- [ ] Confirm R8 obfuscation/shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) ran cleanly and archive `app/build/outputs/mapping/release/mapping.txt` alongside the release `.aab`.

## 3. Release APK Installation Across Target Android Versions
Install the **signed release build** (not debug) on physical devices or clean emulators across all critical API levels:
- [ ] **Android 10 (API 29)**: Verify legacy `READ/WRITE_EXTERNAL_STORAGE` permission prompt, file browsing, copy/move, and Recycle Bin restore.
- [ ] **Android 13 (API 33)**: Verify `MANAGE_EXTERNAL_STORAGE` flow + `POST_NOTIFICATIONS` prompt & graceful degradation if notification permission is denied.
- [ ] **Android 14 (API 34)**: Verify `FOREGROUND_SERVICE_DATA_SYNC` foreground notification during long transfers and notification **Cancel** action.
- [ ] **Android 15 (API 35)**: Verify edge-to-edge system bars (light & dark themes), predictive back gesture animation, and 6-hour `dataSync` timeout handling path.

## 4. Real-Device QA Matrix
- [ ] **SD Card & USB OTG**: Mount removable SD card and USB OTG flash drive; copy/move between internal storage and removable volume; verify `.part` staging + timestamp/checksum integrity and Trash bin on external volume.
- [ ] **4 GB+ Large File**: Copy/move a > 4 GB file cross-volume; verify progress updates smoothly, foreground service stays alive while backgrounded, and final file size matches cleanly.
- [ ] **Low Storage Condition**: Fill target volume near capacity and trigger Copy, ZIP Compress, ZIP Extract, and Empty/Restore Recycle Bin warnings; confirm graceful failure and zero corrupted/partial destination files left behind.
- [ ] **Process Kill During Copy**: Force-stop / swipe-kill app mid-transfer; reopen app and confirm orphaned `.part` staging files are cleaned up cleanly by `OperationJournal` recovery and source files remain intact.
- [ ] **Screen Rotation During Copy**: Rotate phone/tablet mid-transfer (Portrait <-> Landscape switch); confirm `OperationManager` & service continue uninterrupted and progress UI rebinds cleanly without ghost drag state.
- [ ] **FAT32 / ExFAT File Names**: Attempt creating/renaming files with `:`, `*`, `?`, `"`, `<`, `>`, `|`, trailing dots/spaces, `.` / `..`, or > 255 UTF-8 bytes; verify rejection message; verify case-only rename (`file.txt` -> `File.txt`) works cleanly.
- [ ] **`Android/data` & `Android/obb` Folders**: Open another app's restricted folder; verify clear restricted explanation card + **Grant folder access (SAF)** button (`OpenDocumentTree`) instead of showing an ambiguous "Empty folder".
- [ ] **10,000 Files in One Folder**: Open a directory with ~10,000 items; confirm smooth scrolling without ANRs, lazy child counts load cleanly, and debounced search remains responsive.
- [ ] **TalkBack & Accessibility**: Enable TalkBack on List and Grid views; verify every icon button has a clear label, touch targets >= 48 dp, Grid Copy/Move actions are reachable via menu, and Predictive Back clears selection -> navigates up -> warns before exiting active transfers.
- [ ] **Dark & Light Themes**: Verify Frosted AMOLED Dark, Material Light, and Dynamic Color palettes for contrast across panes, dialogs, snackbars, and gallery viewer.

## 5. Google Play Console Submission
- [ ] Upload hosted `PRIVACY_POLICY.md` URL in Play Console -> App content -> Privacy policy.
- [ ] Complete **Data safety** form using answers in `STORE_LISTING.md` (no data collected, no data shared).
- [ ] Complete **All files access (`MANAGE_EXTERNAL_STORAGE`)** declaration using the justification in `STORE_LISTING.md`.
- [ ] Upload screenshots, short/full description from `STORE_LISTING.md`, signed `.aab`, and roll out first to Internal Testing track.
