# ARUN OBD PRO — Build, Installation & Release Signing Guide

## 1. Debug APK Installation (Testing)
- Build Debug APK:
  `gradle :app:assembleDebug`
- Output path: `app/build/outputs/apk/debug/app-debug.apk`
- Install on a physical Android device (Android 7.0+ / API 24+):
  1. Enable **USB Debugging** or transfer `app-debug.apk` to your phone and allow installation from unknown sources.
  2. Connect your OBD-II hardware:
     - **Bluetooth Classic / BLE**: Pair the adapter in Android Bluetooth settings (or scan directly for BLE adapters inside the Scanner screen), grant Bluetooth permissions, and tap **Connect**.
     - **Wi-Fi OBD**: Connect phone Wi-Fi to the adapter's SSID, verify host/port (default `192.168.0.10:35000`), and tap **Connect**.
     - **USB OTG**: Plug the USB-to-Serial adapter into an OTG cable, accept the Android USB permission prompt, and tap **Connect**.

## 2. Producing a Signed Release APK / AAB
The release `signingConfig` in `app/build.gradle.kts` reads credentials from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) with key alias `upload`:

1. Generate an upload keystore (one-time):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export signing environment variables:
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD=your_store_password
   export KEY_PASSWORD=your_key_password
   ```
3. Build signed Release APK or Play Store App Bundle (AAB):
   ```bash
   gradle :app:assembleRelease
   gradle :app:bundleRelease
   ```
- Signed APK output: `app/build/outputs/apk/release/app-release.apk`
- Signed AAB output: `app/build/outputs/bundle/release/app-release.aab`

## 3. Running Unit & Robolectric Tests
```bash
gradle :app:testDebugUnitTest
```
