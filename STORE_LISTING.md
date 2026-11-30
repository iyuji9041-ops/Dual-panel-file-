# Google Play Store Listing — DualFiles Material

## App Title
DualFiles Material

## Short Description (78 / 80 characters)
Fast, offline dual-pane Material 3 file manager with drag-and-drop and undo.

## Full Description

Manage files across internal storage, SD cards, and USB drives faster with a clean, side-by-side dual-pane workspace built for Android.

DualFiles Material brings Material 3 craft and serious file-safety engineering together with **zero ads, zero tracking, and zero internet permission**.

### Key Features

- **True Dual-Pane Workspace**
  Browse two folders at once in side-by-side (landscape/tablet) or split top-and-bottom (portrait) layouts. Copy or move files between panes with intuitive drag-and-drop, edge auto-scroll, or action bar controls.

- **Built for Safe Transfers**
  - Staged `.part` copy and cross-volume transfers with byte-size & checksum verification — existing destination files are never overwritten accidentally unless you choose **Replace**.
  - Interactive conflict prompts (**Keep Both**, **Skip**, **Replace**, plus **Apply to all**).
  - Sequential scheduling for overlapping paths and parallel execution for independent drives, backed by a foreground progress notification with one-tap **Cancel**.
  - Snackbar **Undo** for completed transfers and per-item **Details** reports.

- **Soft Recycle Bin**
  Deleted items go to a per-volume Recycle Bin first (with 30-day auto-cleanup), making accidental deletes easy to restore—or purge immediately when freeing space.

- **ZIP Compression & Extraction**
  Pack selected files and folders into `.zip` archives or extract archives safely with path-traversal protection and storage space checks.

- **Fast Search & Built-In Viewers**
  - Debounced recursive search, category filters, sort modes, hidden-file toggle, and live directory watching.
  - Storage usage breakdown across internal and external volumes.
  - Built-in swipeable photo/video gallery viewer and lightweight text file viewer/editor.

- **100% Offline & Private**
  DualFiles Material does not declare the `INTERNET` permission. Your files and folder structure never leave your device.

---

## Recommended Store Screenshots List

1. **Landscape / Tablet Dual-Pane Workspace**: Two active panes (Internal Storage & SD Card) in Frosted AMOLED Dark theme with drag-and-drop badge visible.
2. **Portrait Split View**: Top & bottom panes browsing Photos and Documents with breadcrumb trails and selection bar.
3. **Transfer Progress & Conflict Dialog**: Foreground progress card + Conflict Resolution sheet (`Keep Both` / `Skip` / `Replace`) + Snackbar Undo.
4. **Storage Analytics Sheet**: Visual category breakdown across Documents, Images, Video, Audio, APKs, and Archives.
5. **Media Gallery Viewer**: Full-screen image/video viewer with pinch/swipe and theme-matched chrome.
6. **Recycle Bin Dialog**: Per-volume trash items with Restore and Empty Bin controls.
7. **Material 3 Light & Dynamic Color Themes**: Side-by-side comparison of Light theme and dynamic Material You palette.
8. **Offline Privacy Highlight**: Settings / About graphic highlighting zero `INTERNET` permission and local-only storage.

---

## Play Console — Data Safety Form Answers

- **Does your app collect or share any of the required user data types?**  
  **No** — App does not collect or share any user data.
- **Is all of the user data collected by your app encrypted in transit?**  
  Not applicable (no user data is collected or transmitted; app declares no `INTERNET` permission).
- **Do you provide a way for users to request that their data is deleted?**  
  Not applicable (all preferences and recycle bin files stay strictly on the user's device and are removed if uninstalled or deleted by the user).
- **Independent security review / Privacy policy link:**  
  Point to hosted `PRIVACY_POLICY.md`.

---

## Play Console — App Content: All Files Access (`MANAGE_EXTERNAL_STORAGE`) Declaration

Use the following explanation when completing the **All files access permission** declaration in Google Play Console:

> **Core Functionality Justification:**  
> DualFiles Material (`com.zaswix.dualfiles`) is a general-purpose dual-pane file manager whose primary and sole function is allowing users to browse, search, organize, copy, move, rename, delete, restore, compress, and extract files and folders across their entire device storage (shared internal storage, removable SD cards, and USB OTG drives).  
>  
> MediaStore and the Storage Access Framework (`ACTION_OPEN_DOCUMENT` / `ACTION_OPEN_DOCUMENT_TREE`) cannot serve the app's core dual-pane workflow because users need simultaneous, direct directory-level access to arbitrary file types (documents, `.zip` archives, downloads, source folders, and hidden dotfiles) alongside low-latency filesystem operations such as cross-pane drag-and-drop transfers, per-volume Recycle Bin restoration, batch conflict handling, and whole-storage category analytics.  
>  
> DualFiles Material operates completely offline (does not declare `android.permission.INTERNET`) and never transmits user files or directory metadata off the device.
