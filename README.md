# DualFiles Material

DualFiles Material is an offline dual-pane file manager for Android built with Kotlin, Jetpack Compose, and Material 3.

## Features

- **Dual-Pane Interface**: Side-by-side (landscape/tablet) or top-and-bottom (portrait) browsing.
- **Drag and Drop**: Cross-pane drag-and-drop copy and move transfers.
- **Archive Management**: ZIP compression and extraction.
- **Storage Analytics**: Internal and removable storage breakdown by category.
- **Material 3 Theming**: Dynamic color and light/dark theme support.
- **Offline by Design**: No `INTERNET` permission.

## Building

### Debug Build
```bash
./gradlew assembleDebug
```

### Verification (Lint, Tests, Release Build)
```bash
./gradlew clean assembleDebug assembleRelease lint test
```

### Release Signing Setup

Release builds read signing configuration from a git-ignored `keystore.properties` file in the repository root, or from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). If neither is provided, `assembleRelease` still succeeds as an unsigned build.

1. Generate an upload keystore using `keytool`:
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000
   ```
2. Create `keystore.properties` (already ignored by `.gitignore`) in the repository root:
   ```properties
   storeFile=my-upload-key.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=upload
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Build the signed release APK or bundle:
   ```bash
   ./gradlew assembleRelease bundleRelease
   ```

## License

Licensed under the Apache 2.0 License.
