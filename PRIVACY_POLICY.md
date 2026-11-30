# Privacy Policy — DualFiles Material

**Effective Date:** November 30, 2026  
**Application Package:** `com.zaswix.dualfiles`  
**Developer:** Zaswix

## Summary

DualFiles Material is a **100% offline Android file manager**. It has **no `android.permission.INTERNET` permission**, contains **no analytics SDKs, crash reporters, ad networks, or tracking libraries**, and **never collects, stores remotely, sells, or transmits any personal data or file information**.

## Data Collection and Transmission

- **Personal Information:** None collected.
- **File Metadata & Contents:** Never uploaded or transmitted off your device. All browsing, copying, moving, renaming, searching, compressing, and viewing happen strictly locally on your device.
- **Usage Analytics / Diagnostics:** None collected.
- **Third-Party Data Sharing:** None.

## Local On-Device Storage

To perform its file management features, DualFiles Material keeps a small amount of state exclusively inside local storage on your device:

1. **Recycle Bin (`.dualfiles_trash`)**: Deleted files moved to the Recycle Bin remain on the same local volume inside a `.dualfiles_trash` directory with `.meta` files recording original paths and deletion timestamps so you can restore them within 30 days.
2. **Operation Recovery Journal**: Temporary metadata stored in app-private storage tracks active copy/move/archive `.part` staging files so interrupted transfers can be cleaned up cleanly after a crash or process kill.
3. **App Preferences (`DataStore`)**: Your chosen theme, palette, pane sort order, view mode, and last opened local paths are saved locally in Jetpack DataStore and excluded from cloud/device backups (`android:allowBackup="false"`).

## Permissions

- **Storage Access (`MANAGE_EXTERNAL_STORAGE` / legacy `READ_EXTERNAL_STORAGE` & `WRITE_EXTERNAL_STORAGE`)**: Used solely when initiated by you to read and manage files on internal shared storage, SD cards, and USB OTG drives.
- **Foreground Service & Notifications (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS`)**: Used solely to keep user-initiated file operations running reliably and to display transfer progress and a Cancel button.

## Contact

If you have questions about this Privacy Policy, please open an issue on the project repository or contact the developer via the Google Play Store listing support email.
