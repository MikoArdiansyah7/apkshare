<p align="right">
  <strong>🇮🇩 Bahasa Indonesia</strong> | <a href="README.en.md">🇬🇧 English</a> | <a href="README.ja.md">🇯🇵 日本語</a>
</p>

# KirimAPK

Aplikasi Android untuk mengekstrak dan membagikan file `.apk` dari aplikasi terpasang maupun file `.apk` lokal dengan cepat, ringan, dan bebas iklan — dirancang dengan antarmuka **Liquid Glass** transparan di atas latar belakang penuh tanpa efek blur.

- **Package ID:** `com.googlestudio.khimdev`
- **Minimum SDK:** Android 7.0 (API 24)
- **Target SDK:** Android 16 (API 36)
- **Bahasa Tersedia:** Ikuti Sistem (`AUTO`), Indonesia (`ID`), English (`EN`), 日本語 (`JP`)
- **Developer:** Khimdev

---

## Fitur Utama

1. **Ekstrak & Bagikan Aplikasi Terpasang**
   - Memindai aplikasi pengguna maupun aplikasi sistem yang terpasang di perangkat.
   - Pencarian instan berdasarkan nama aplikasi atau nama paket (`packageName`).
   - Filter (**Pengguna**, **Semua**, **Sistem**) dan pengurutan (**Nama**, **Ukuran**, **Terbaru Diperbarui**).
   - Mode **Pilih Banyak** (*multi-select* dengan tekan tahan) untuk mengirim beberapa APK sekaligus.
   - Dukungan **Split APK** (`.apks` bundle atau berbagi `base.apk`).

2. **Pustaka File APK, Impor Lokal & APK Signer (v1/v2/v3)**
   - Mengimpor file `.apk` yang sudah ada di penyimpanan perangkat melalui *Storage Access Framework* (tanpa meminta izin penyimpanan luas).
   - Mendeteksi status tanda tangan digital (`SIGNED v1/v2/v3` vs `UNSIGNED`) secara otomatis.
   - Menyediakan fitur **Sign APK (Fix Install)** langsung di perangkat menggunakan kunci RSA-2048 lokal agar APK *unsigned* dapat diinstal di Android.
   - Mengekspor APK hasil ekstraksi maupun hasil tanda tangan langsung ke folder Unduhan atau penyimpanan pilihan pengguna.

3. **Kirim Cepat via Wi-Fi / Hotspot (Tanpa Aplikasi Penerima)**
   - Menjalankan server HTTP lokal langsung dari perangkat pada jaringan Wi-Fi atau Hotspot yang sama.
   - Menghasilkan **QR Code** otomatis dan tautan lokal untuk diunduh langsung melalui browser di perangkat penerima.
   - Penghitung unduhan *real-time* selama server aktif.

4. **Multi-Bahasa Instan (Ikuti Sistem / ID / EN / JP)**
   - Mendukung mode **Ikuti Sistem** (otomatis mengikuti bahasa perangkat Android), **Bahasa Indonesia**, **English**, dan **日本語** melalui sumber daya `values/`, `values-en/`, dan `values-ja/`.
   - Pengalih bahasa langsung dari header aplikasi maupun tab **Info** tanpa perlu memulai ulang aplikasi.

5. **Halaman Info & Dukungan**
   - Menampilkan profil aplikasi dan developer (**Khimdev**).
   - Pintasan langsung untuk mengirim laporan bug melalui email (`mikonvidia@gmail.com`) dan mengunjungi profil GitHub.

---

## Teknologi yang Digunakan

- **Bahasa:** Kotlin
- **UI Framework:** Jetpack Compose + Material Design 3
- **Arsitektur:** MVVM (`AndroidViewModel`, `StateFlow`, `SharedFlow`, Kotlin Coroutines)
- **Transfer Lokal:** `java.net.ServerSocket` (HTTP/1.1 lokal) + `FileProvider`
- **Verifikasi & Tanda Tangan APK:** Android `apksig` (`v1/v2/v3`) + BouncyCastle (`bcpkix`)
- **QR Code:** ZXing Core (`com.google.zxing:core`)
- **Tipografi:** Space Grotesk, Plus Jakarta Sans, JetBrains Mono (dibundel lokal di `res/font/`)

---

## Struktur Proyek

```text
app/src/main/
├── res/
│   ├── values/strings.xml           # Bahasa Indonesia (Default)
│   ├── values-en/strings.xml        # English
│   └── values-ja/strings.xml        # 日本語 (Japanese)
└── java/com/example/
    ├── MainActivity.kt              # Entry point, Locale provider, navigasi adaptif, Share Sheet & SAF
    ├── data/
    │   ├── ApkRepository.kt         # Pembaca PackageManager, ekstraksi .apk/.apks, FileProvider
    │   └── ApkSignatureHelper.kt    # Verifikasi & penandatanganan APK (v1/v2/v3) secara lokal
    ├── model/
    │   └── ApkModels.kt             # Model data aplikasi, AppLanguage, file tersimpan, & status Wi-Fi
    ├── transfer/
    │   └── WifiShareServer.kt       # Server HTTP lokal untuk berbagi APK via browser & QR Code
    └── ui/
        ├── KirimApkViewModel.kt     # State management, preferensi bahasa, & event satu arah
        ├── components/
        │   ├── AppDetailBottomSheet.kt  # Lembar aksi detail aplikasi
        │   ├── AppIconImage.kt          # Loader ikon aplikasi asinkron
        │   └── LiquidGlass.kt           # Komponen panel Liquid Glass & latar belakang tajam
        ├── screens/
        │   ├── AppsTabScreen.kt         # Daftar aplikasi terpasang & multi-select
        │   ├── SavedFilesTabScreen.kt   # Pustaka file APK & impor lokal
        │   ├── WifiShareTabScreen.kt    # Portal Wi-Fi + QR Code
        │   └── InfoTabScreen.kt         # Halaman Info Khimdev, pengalih bahasa, email, & GitHub
        ├── theme/
        │   ├── Color.kt
        │   ├── Theme.kt
        │   └── Type.kt
        └── util/
            ├── Formatters.kt        # Format ukuran file, tanggal, & generator QR Bitmap
            └── LocaleHelper.kt      # Helper ConfigurationContext untuk ganti bahasa instan
```

---

## Cara Build dari Source

1. Clone repositori ini:
   ```bash
   git clone https://github.com/MikoArdiansyah7/KirimAPK.git
   ```
2. Buka folder proyek di **Android Studio** (atau gunakan Gradle CLI):
   ```bash
   ./gradlew assembleDebug
   ```
3. File APK debug akan tersedia di `app/build/outputs/apk/debug/`.

---

## Kontak & Laporan Bug

- **Developer:** Khimdev
- **Email Report Bug:** [mikonvidia@gmail.com](mailto:mikonvidia@gmail.com)
- **GitHub:** [https://github.com/MikoArdiansyah7/](https://github.com/MikoArdiansyah7/)
