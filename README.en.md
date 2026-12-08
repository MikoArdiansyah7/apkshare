<p align="right">
  <a href="README.md">🇮🇩 Bahasa Indonesia</a> | <strong>🇬🇧 English</strong> | <a href="README.ja.md">🇯🇵 日本語</a>
</p>

# KirimAPK

A lightweight, ad-free Android app for extracting and sharing `.apk` files from installed apps or local `.apk` archives — crafted with a translucent **Liquid Glass** interface over a crisp, unblurred full-screen background.

- **Package ID:** `com.googlestudio.khimdev`
- **Minimum SDK:** Android 7.0 (API 24)
- **Target SDK:** Android 16 (API 36)
- **Supported Languages:** Follow System (`AUTO`), Indonesia (`ID`), English (`EN`), 日本語 (`JP`)
- **Developer:** Khimdev

---

## Key Features

1. **Extract & Share Installed Apps**
   - Scans user and system apps installed on the device.
   - Instant search by app name or package name (`packageName`).
   - Filter (**User**, **All**, **System**) and sort (**Name**, **Size**, **Recent**).
   - **Multi-select mode** (long-press) to share or transfer multiple APKs at once.
   - **Split APK support** (full `.apks` bundle or direct `base.apk` sharing).

2. **APK File Library, Local Import & APK Signer (v1/v2/v3)**
   - Import existing `.apk` files from device storage via the *Storage Access Framework* (no broad storage permissions required).
   - Automatically verifies APK signature status (`SIGNED v1/v2/v3` vs `UNSIGNED`).
   - Built-in **Sign APK (Fix Install)** using a locally generated RSA-2048 certificate so unsigned APKs can be installed on Android.
   - Export extracted or newly signed APKs directly to Downloads or any user-selected folder.

3. **Fast Wi-Fi / Hotspot Transfer (No Receiver App Needed)**
   - Runs a lightweight local HTTP server directly from your phone on the same Wi-Fi or Hotspot network.
   - Automatically generates a **QR Code** and local download link for any browser on the receiving device.
   - Live download counter while the server is active.

4. **Instant Multi-Language Support (Follow System / ID / EN / JP)**
   - Supports **Follow System** (automatically matches the Android device language), **Indonesian**, **English**, and **Japanese** using `values/`, `values-en/`, and `values-ja/` resources.
   - Switch languages live from the app header or the **Info** tab without restarting the app.

5. **Info & Support Page**
   - Displays app and developer profile (**Khimdev**).
   - One-tap shortcuts to report bugs via email (`mikonvidia@gmail.com`) and visit the developer's GitHub profile.

---

## Tech Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose + Material Design 3
- **Architecture:** MVVM (`AndroidViewModel`, `StateFlow`, `SharedFlow`, Kotlin Coroutines)
- **Local Transfer:** `java.net.ServerSocket` (local HTTP/1.1) + `FileProvider`
- **APK Verification & Signing:** Android `apksig` (`v1/v2/v3`) + BouncyCastle (`bcpkix`)
- **QR Code:** ZXing Core (`com.google.zxing:core`)
- **Typography:** Space Grotesk, Plus Jakarta Sans, JetBrains Mono (bundled locally in `res/font/`)

---

## Project Structure

```text
app/src/main/
├── res/
│   ├── values/strings.xml           # Indonesian (Default)
│   ├── values-en/strings.xml        # English
│   └── values-ja/strings.xml        # Japanese
└── java/com/example/
    ├── MainActivity.kt              # Entry point, Locale provider, adaptive nav, Share Sheet & SAF
    ├── data/
    │   ├── ApkRepository.kt         # PackageManager reader, .apk/.apks extractor, FileProvider
    │   └── ApkSignatureHelper.kt    # Local v1/v2/v3 APK signature verifier and signer
    ├── model/
    │   └── ApkModels.kt             # App models, AppLanguage, saved files, & Wi-Fi state
    ├── transfer/
    │   └── WifiShareServer.kt       # Local HTTP server for browser & QR Code APK sharing
    └── ui/
        ├── KirimApkViewModel.kt     # State management, language preference, & one-shot events
        ├── components/
        │   ├── AppDetailBottomSheet.kt  # App action bottom sheet
        │   ├── AppIconImage.kt          # Async app icon loader
        │   └── LiquidGlass.kt           # Liquid Glass panel & sharp background components
        ├── screens/
        │   ├── AppsTabScreen.kt         # Installed apps grid/list & multi-select
        │   ├── SavedFilesTabScreen.kt   # APK library & local import
        │   ├── WifiShareTabScreen.kt    # Wi-Fi portal + QR Code
        │   └── InfoTabScreen.kt         # Khimdev info, language switcher, email, & GitHub
        ├── theme/
        │   ├── Color.kt
        │   ├── Theme.kt
        │   └── Type.kt
        └── util/
            ├── Formatters.kt        # File size/date formatters & QR Bitmap generator
            └── LocaleHelper.kt      # ConfigurationContext helper for instant locale switching
```

---

## Building from Source

1. Clone this repository:
   ```bash
   git clone https://github.com/MikoArdiansyah7/KirimAPK.git
   ```
2. Open the project in **Android Studio** (or build via Gradle CLI):
   ```bash
   ./gradlew assembleDebug
   ```
3. The debug APK will be generated in `app/build/outputs/apk/debug/`.

---

## Contact & Bug Reports

- **Developer:** Khimdev
- **Bug Report Email:** [mikonvidia@gmail.com](mailto:mikonvidia@gmail.com)
- **GitHub:** [https://github.com/MikoArdiansyah7/](https://github.com/MikoArdiansyah7/)
