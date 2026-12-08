package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.model.InstalledAppInfo
import com.example.model.SavedApkFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ApkRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val iconCache = ConcurrentHashMap<String, Drawable>()
    private val signatureHelper = ApkSignatureHelper(context)

    private val shareCacheDir: File
        get() = File(context.cacheDir, "shared_apks").apply { mkdirs() }

    private val savedApksDir: File
        get() = File(context.filesDir, "saved_apks").apply { mkdirs() }

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val seenPackages = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>()

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val appInfos = ArrayList<ApplicationInfo>()
        for (ri in resolveInfos) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if (seenPackages.add(ai.packageName)) {
                appInfos.add(ai)
            }
        }

        // Also include installed applications visible to us (e.g. own app & visible packages)
        val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        for (ai in installed) {
            if (seenPackages.add(ai.packageName)) {
                appInfos.add(ai)
            }
        }

        for (ai in appInfos) {
            val sourcePath = ai.sourceDir ?: continue
            val baseFile = File(sourcePath)
            if (!baseFile.exists() || !baseFile.canRead()) continue

            val splitPaths = ai.splitSourceDirs?.filter { path ->
                val f = File(path)
                f.exists() && f.canRead()
            } ?: emptyList()

            val totalSize = baseFile.length() + splitPaths.sumOf { File(it).length() }
            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(ai.packageName, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(ai.packageName, 0)
                }
            }.getOrNull()

            val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrElse { ai.packageName }
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

            result.add(
                InstalledAppInfo(
                    packageName = ai.packageName,
                    appName = label,
                    versionName = pkgInfo?.versionName ?: "1.0",
                    versionCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 1L,
                    apkPath = sourcePath,
                    splitApkPaths = splitPaths,
                    sizeBytes = totalSize,
                    lastUpdateTime = pkgInfo?.lastUpdateTime ?: baseFile.lastModified(),
                    isSystemApp = isSystem
                )
            )
        }

        result.sortedBy { it.appName.lowercase() }
    }

    suspend fun getAppIcon(packageName: String): Drawable? = withContext(Dispatchers.IO) {
        iconCache[packageName]?.let { return@withContext it }
        val loaded = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        if (loaded != null) {
            iconCache[packageName] = loaded
        }
        loaded
    }

    suspend fun extractBaseApkToCache(app: InstalledAppInfo): File = withContext(Dispatchers.IO) {
        val target = File(shareCacheDir, "${app.safeFileBaseName}.apk")
        FileInputStream(File(app.apkPath)).use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        target
    }

    suspend fun extractBundleToCache(app: InstalledAppInfo): File = withContext(Dispatchers.IO) {
        if (app.splitApkPaths.isEmpty()) {
            return@withContext extractBaseApkToCache(app)
        }
        val target = File(shareCacheDir, "${app.safeFileBaseName}.apks")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(target))).use { zip ->
            val allFiles = listOf(File(app.apkPath)) + app.splitApkPaths.map { File(it) }
            allFiles.forEachIndexed { index, file ->
                val entryName = if (index == 0) "base.apk" else file.name
                zip.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { it.copyTo(zip, bufferSize = 64 * 1024) }
                zip.closeEntry()
            }
        }
        target
    }

    suspend fun saveAppToLibrary(app: InstalledAppInfo, asBundle: Boolean = false): SavedApkFile =
        withContext(Dispatchers.IO) {
            val cached = if (asBundle && app.hasSplits) {
                extractBundleToCache(app)
            } else {
                extractBaseApkToCache(app)
            }
            val dest = File(savedApksDir, cached.name)
            cached.copyTo(dest, overwrite = true)
            buildSavedApkModel(dest, fallbackName = app.appName, fallbackPkg = app.packageName, fallbackVersion = app.versionName)
        }

    suspend fun importApkFromUri(uri: Uri): SavedApkFile? = withContext(Dispatchers.IO) {
        val originalName = queryDisplayName(uri) ?: "paket_${System.currentTimeMillis()}.apk"
        val cleanFileName = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", true) || it.endsWith(".apks", true)) it else "$it.apk" }
        val dest = File(savedApksDir, cleanFileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: return@withContext null

        buildSavedApkModel(dest)
    }

    suspend fun listSavedApks(): List<SavedApkFile> = withContext(Dispatchers.IO) {
        val files = savedApksDir.listFiles()?.filter {
            it.isFile && (it.name.endsWith(".apk", true) || it.name.endsWith(".apks", true))
        } ?: emptyList()
        files.sortedByDescending { it.lastModified() }
            .map { buildSavedApkModel(it) }
    }

    suspend fun deleteSavedApk(item: SavedApkFile): Boolean = withContext(Dispatchers.IO) {
        File(item.filePath).delete()
    }

    suspend fun signSavedApk(item: SavedApkFile): SavedApkFile = withContext(Dispatchers.IO) {
        val source = File(item.filePath)
        require(source.exists()) { "File APK tidak ditemukan" }
        val base = source.nameWithoutExtension.removeSuffix("_signed")
        val target = File(savedApksDir, "${base}_signed.apk")
        signatureHelper.signApk(source, target)
        buildSavedApkModel(
            file = target,
            fallbackName = item.displayName,
            fallbackPkg = item.packageName,
            fallbackVersion = item.versionName
        )
    }

    suspend fun copyFileToUri(source: File, targetUri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri)?.use { output ->
            FileInputStream(source).use { input ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("Tidak dapat membuka tujuan penyimpanan")
    }

    fun getFileProviderUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun buildSavedApkModel(
        file: File,
        fallbackName: String? = null,
        fallbackPkg: String? = null,
        fallbackVersion: String? = null
    ): SavedApkFile {
        val isBundle = file.name.endsWith(".apks", ignoreCase = true)
        var label = fallbackName ?: file.nameWithoutExtension
        var pkg = fallbackPkg ?: if (isBundle) "Paket Split (.apks)" else "Arsip APK"
        var version = fallbackVersion ?: "-"

        if (!isBundle) {
            val archiveInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(file.absolutePath, 0)
                }
            }.getOrNull()

            if (archiveInfo != null) {
                pkg = archiveInfo.packageName ?: pkg
                version = archiveInfo.versionName ?: version
                archiveInfo.applicationInfo?.let { ai ->
                    ai.sourceDir = file.absolutePath
                    ai.publicSourceDir = file.absolutePath
                    val parsedLabel = runCatching { pm.getApplicationLabel(ai).toString() }.getOrNull()
                    if (!parsedLabel.isNullOrBlank()) {
                        label = parsedLabel
                    }
                }
            }
        }

        val (sigStatus, sigScheme) = signatureHelper.inspectSignature(file, isBundle)

        return SavedApkFile(
            id = file.absolutePath,
            fileName = file.name,
            displayName = label,
            packageName = pkg,
            versionName = version,
            sizeBytes = file.length(),
            filePath = file.absolutePath,
            createdAt = file.lastModified(),
            isBundle = isBundle,
            signatureStatus = sigStatus,
            signatureScheme = sigScheme
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
