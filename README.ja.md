<p align="right">
  <a href="README.md">🇮🇩 Bahasa Indonesia</a> | <a href="README.en.md">🇬🇧 English</a> | <strong>🇯🇵 日本語</strong>
</p>

# KirimAPK

インストール済みアプリや端末内のローカル `.apk` ファイルを素早く抽出・共有できる、軽量かつ広告なしの Android アプリです。ぼかしのない鮮明な背景画像の上に、半透明の **Liquid Glass** UI を採用しています。

- **パッケージ ID:** `com.googlestudio.khimdev`
- **最小 SDK:** Android 7.0 (API 24)
- **ターゲット SDK:** Android 16 (API 36)
- **対応言語:** システム設定 (`AUTO`)、インドネシア語 (`ID`)、英語 (`EN`)、日本語 (`JP`)
- **開発者:** Khimdev

---

## 主な機能

1. **インストール済みアプリの抽出・共有**
   - 端末にインストールされているユーザーアプリおよびシステムアプリをスキャンします。
   - アプリ名またはパッケージ名 (`packageName`) による即時検索。
   - フィルター（**ユーザー**、**すべて**、**システム**）および並び替え（**名前**、**サイズ**、**更新日**）。
   - 長押しによる**複数選択モード**で、複数の APK をまとめて送信可能。
   - **Split APK 対応**（完全な `.apks` バンドルまたは `base.apk` の単体共有）。

2. **APK ファイルライブラリ・ローカルインポート・APK 署名 (v1/v2/v3)**
   - *Storage Access Framework* 経由で端末内の既存 `.apk` ファイルをインポート（広範なストレージ権限は不要）。
   - APK の署名状態（`署名済み v1/v2/v3` / `未署名`）を自動検証。
   - 端末内で生成された RSA-2048 証明書による **APKに署名 (修復)** 機能を搭載し、未署名 APK をインストール可能な状態に修復可能。
   - 抽出または署名した APK をダウンロードフォルダや任意の保存先へ直接書き出し可能。

3. **Wi-Fi / テザリング高速送信（受信側アプリ不要）**
   - 同じ Wi-Fi またはホットスポット接続上で、端末から直接ローカル HTTP サーバーを起動します。
   - **QR コード**とローカル URL を自動生成し、受信側端末のブラウザからそのままダウンロードできます。
   - サーバー稼働中のリアルタイムダウンロード数表示。

4. **即時マルチ言語切り替え（システム設定 / ID / EN / JP）**
   - 端末の言語設定に自動追従する**システム設定**モードのほか、`values/`、`values-en/`、`values-ja/` リソースにより**インドネシア語**・**英語**・**日本語**に対応。
   - アプリを再起動することなく、ヘッダーまたは **情報** タブから即座に言語を切り替えられます。

5. **情報・サポートページ**
   - アプリおよび開発者（**Khimdev**）プロフィールを表示。
   - メール（`mikonvidia@gmail.com`）でのバグ報告や GitHub プロフィールへのワンタップリンクを搭載。

---

## 使用技術

- **言語:** Kotlin
- **UI フレームワーク:** Jetpack Compose + Material Design 3
- **アーキテクチャ:** MVVM (`AndroidViewModel`, `StateFlow`, `SharedFlow`, Kotlin Coroutines)
- **ローカル転送:** `java.net.ServerSocket` (ローカル HTTP/1.1) + `FileProvider`
- **APK 署名検証・署名:** Android `apksig` (`v1/v2/v3`) + BouncyCastle (`bcpkix`)
- **QR コード生成:** ZXing Core (`com.google.zxing:core`)
- **タイポグラフィ:** Space Grotesk, Plus Jakarta Sans, JetBrains Mono (`res/font/` にローカル同梱)

---

## プロジェクト構成

```text
app/src/main/
├── res/
│   ├── values/strings.xml           # インドネシア語（デフォルト）
│   ├── values-en/strings.xml        # 英語
│   └── values-ja/strings.xml        # 日本語
└── java/com/example/
    ├── MainActivity.kt              # エントリーポイント、Locale プロバイダー、適応ナビ、Share Sheet & SAF
    ├── data/
    │   ├── ApkRepository.kt         # PackageManager 取得、.apk/.apks 抽出、FileProvider
    │   └── ApkSignatureHelper.kt    # 端末内 v1/v2/v3 APK 署名検証・署名ヘルパー
    ├── model/
    │   └── ApkModels.kt             # アプリモデル、AppLanguage、保存済みファイル、Wi-Fi 状態
    ├── transfer/
    │   └── WifiShareServer.kt       # ブラウザ & QR コード共有用ローカル HTTP サーバー
    └── ui/
        ├── KirimApkViewModel.kt     # 状態管理、言語設定、ワンショットイベント
        ├── components/
        │   ├── AppDetailBottomSheet.kt  # アプリ詳細アクションシート
        │   ├── AppIconImage.kt          # 非同期アプリアイコンローダー
        │   └── LiquidGlass.kt           # Liquid Glass パネル & 鮮明背景コンポーネント
        ├── screens/
        │   ├── AppsTabScreen.kt         # インストール済みアプリ一覧 & 複数選択
        │   ├── SavedFilesTabScreen.kt   # APK ライブラリ & ローカルインポート
        │   ├── WifiShareTabScreen.kt    # Wi-Fi 共有ポータル + QR コード
        │   └── InfoTabScreen.kt         # Khimdev 情報、言語切り替え、メール & GitHub
        ├── theme/
        │   ├── Color.kt
        │   ├── Theme.kt
        │   └── Type.kt
        └── util/
            ├── Formatters.kt        # ファイルサイズ・日付フォーマット & QR Bitmap 生成
            └── LocaleHelper.kt      # 即時言語切り替え用 ConfigurationContext ヘルパー
```

---

## ビルド方法

1. リポジトリをクローンします：
   ```bash
   git clone https://github.com/MikoArdiansyah7/KirimAPK.git
   ```
2. **Android Studio** でプロジェクトを開くか、Gradle CLI でビルドします：
   ```bash
   ./gradlew assembleDebug
   ```
3. デバッグ用 APK は `app/build/outputs/apk/debug/` に生成されます。

---

## 連絡先・バグ報告

- **開発者:** Khimdev
- **バグ報告メール:** [mikonvidia@gmail.com](mailto:mikonvidia@gmail.com)
- **GitHub:** [https://github.com/MikoArdiansyah7/](https://github.com/MikoArdiansyah7/)
