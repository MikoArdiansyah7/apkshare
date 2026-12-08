package com.example.model

import java.io.File

enum class MainTab {
    APPS,
    FILES,
    WIFI,
    INFO
}

enum class AppLanguage(val code: String, val shortCode: String, val nativeLabel: String) {
    SYSTEM("system", "AUTO", "Sistem"),
    INDONESIAN("id", "ID", "Indonesia"),
    ENGLISH("en", "EN", "English"),
    JAPANESE("ja", "JP", "日本語");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AppFilter {
    USER,
    ALL,
    SYSTEM
}

enum class AppSort {
    NAME,
    SIZE,
    UPDATED
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val apkPath: String,
    val splitApkPaths: List<String>,
    val sizeBytes: Long,
    val lastUpdateTime: Long,
    val isSystemApp: Boolean
) {
    val hasSplits: Boolean get() = splitApkPaths.isNotEmpty()
    val safeFileBaseName: String
        get() {
            val cleanName = appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .ifEmpty { packageName }
            val cleanVersion = versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            return "${cleanName}_v${cleanVersion}"
        }
}

enum class ApkSignatureStatus {
    SIGNED,
    UNSIGNED,
    BUNDLE,
    UNKNOWN
}

data class SavedApkFile(
    val id: String,
    val fileName: String,
    val displayName: String,
    val packageName: String,
    val versionName: String,
    val sizeBytes: Long,
    val filePath: String,
    val createdAt: Long,
    val isBundle: Boolean = false,
    val signatureStatus: ApkSignatureStatus = ApkSignatureStatus.UNKNOWN,
    val signatureScheme: String = ""
)

data class WifiSharedItem(
    val id: String,
    val displayName: String,
    val packageName: String,
    val versionName: String,
    val file: File,
    val sizeBytes: Long
)

sealed interface WifiServerState {
    data object Stopped : WifiServerState
    data class Running(
        val url: String,
        val ipAddress: String,
        val port: Int,
        val items: List<WifiSharedItem>,
        val downloadCount: Int
    ) : WifiServerState
    data class Error(val message: String) : WifiServerState
}
