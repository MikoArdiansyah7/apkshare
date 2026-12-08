package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ApkRepository
import com.example.model.AppFilter
import com.example.model.AppLanguage
import com.example.model.AppSort
import com.example.model.InstalledAppInfo
import com.example.model.MainTab
import com.example.model.SavedApkFile
import com.example.model.WifiServerState
import com.example.model.WifiSharedItem
import com.example.transfer.WifiShareServer
import com.example.ui.util.createLocalizedContext
import com.example.ui.util.getLanguageDisplayName
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiEvent {
    data class ShareUris(val uris: List<Uri>, val title: String, val isBundle: Boolean = false) : UiEvent
    data class LaunchSaveDocument(val suggestedName: String, val sourceFile: File) : UiEvent
    data class ShowMessage(val message: String) : UiEvent
}

data class KirimApkUiState(
    val activeTab: MainTab = MainTab.APPS,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val filter: AppFilter = AppFilter.USER,
    val sort: AppSort = AppSort.NAME,
    val selectedPackages: Set<String> = emptySet(),
    val inspectedApp: InstalledAppInfo? = null,
    val isBusy: Boolean = false,
    val totalUserApps: Int = 0,
    val totalApps: Int = 0
)

class KirimApkViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("kirimapk_prefs", Context.MODE_PRIVATE)
    private val repository = ApkRepository(application.applicationContext)
    private val wifiServer = WifiShareServer()

    private val initialLanguage = AppLanguage.fromCode(prefs.getString("app_language", null))

    private val _allApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _savedApks = MutableStateFlow<List<SavedApkFile>>(emptyList())
    val savedApks: StateFlow<List<SavedApkFile>> = _savedApks.asStateFlow()

    private val _uiState = MutableStateFlow(KirimApkUiState(language = initialLanguage))
    val uiState: StateFlow<KirimApkUiState> = _uiState.asStateFlow()

    val wifiState: StateFlow<WifiServerState> = wifiServer.state

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var pendingExportFile: File? = null

    val filteredApps: StateFlow<List<InstalledAppInfo>> = combine(_allApps, _uiState) { apps, state ->
        val query = state.searchQuery.trim().lowercase()
        val byFilter = when (state.filter) {
            AppFilter.USER -> apps.filter { !it.isSystemApp }
            AppFilter.SYSTEM -> apps.filter { it.isSystemApp }
            AppFilter.ALL -> apps
        }
        val bySearch = if (query.isEmpty()) {
            byFilter
        } else {
            byFilter.filter {
                it.appName.lowercase().contains(query) ||
                    it.packageName.lowercase().contains(query)
            }
        }
        when (state.sort) {
            AppSort.NAME -> bySearch.sortedBy { it.appName.lowercase() }
            AppSort.SIZE -> bySearch.sortedByDescending { it.sizeBytes }
            AppSort.UPDATED -> bySearch.sortedByDescending { it.lastUpdateTime }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshInstalledApps()
        refreshSavedApks()
    }

    private fun localizedContext(): Context =
        createLocalizedContext(getApplication(), _uiState.value.language)

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.code).apply()
        _uiState.value = _uiState.value.copy(language = language)
        val ctx = createLocalizedContext(getApplication(), language)
        val label = getLanguageDisplayName(ctx, language)
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_language_changed, label)))
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.value = _uiState.value.copy(activeTab = tab)
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun updateFilter(filter: AppFilter) {
        _uiState.value = _uiState.value.copy(filter = filter)
    }

    fun updateSort(sort: AppSort) {
        _uiState.value = _uiState.value.copy(sort = sort)
    }

    fun inspectApp(app: InstalledAppInfo?) {
        _uiState.value = _uiState.value.copy(inspectedApp = app)
    }

    fun toggleSelection(packageName: String) {
        val current = _uiState.value.selectedPackages
        val next = if (packageName in current) current - packageName else current + packageName
        _uiState.value = _uiState.value.copy(selectedPackages = next)
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedPackages = emptySet())
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingApps = true)
            val apps = runCatching { repository.loadInstalledApps() }.getOrElse { emptyList() }
            _allApps.value = apps
            _uiState.value = _uiState.value.copy(
                isLoadingApps = false,
                totalUserApps = apps.count { !it.isSystemApp },
                totalApps = apps.size
            )
        }
    }

    fun refreshSavedApks() {
        viewModelScope.launch {
            _savedApks.value = runCatching { repository.listSavedApks() }.getOrElse { emptyList() }
        }
    }

    suspend fun loadIcon(packageName: String): Drawable? = repository.getAppIcon(packageName)

    fun shareInstalledApp(app: InstalledAppInfo, asBundle: Boolean = false) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true, inspectedApp = null)
            runCatching {
                val file = if (asBundle && app.hasSplits) {
                    repository.extractBundleToCache(app)
                } else {
                    repository.extractBaseApkToCache(app)
                }
                val uri = repository.getFileProviderUri(file)
                _events.emit(
                    UiEvent.ShareUris(
                        listOf(uri),
                        ctx.getString(R.string.share_title_single, app.appName),
                        isBundle = asBundle && app.hasSplits
                    )
                )
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(
                        ctx.getString(R.string.msg_extract_failed, app.appName, it.message ?: "")
                    )
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun shareSelectedApps() {
        val selectedPkgs = _uiState.value.selectedPackages
        if (selectedPkgs.isEmpty()) return
        val targets = _allApps.value.filter { it.packageName in selectedPkgs }
        if (targets.isEmpty()) return

        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true)
            runCatching {
                val uris = targets.map { app ->
                    val file = repository.extractBaseApkToCache(app)
                    repository.getFileProviderUri(file)
                }
                _events.emit(
                    UiEvent.ShareUris(
                        uris,
                        ctx.getString(R.string.share_title_multiple, uris.size)
                    )
                )
                _uiState.value = _uiState.value.copy(selectedPackages = emptySet())
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_prepare_failed, it.message ?: ""))
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun saveAppToDownloads(app: InstalledAppInfo, asBundle: Boolean = false) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true, inspectedApp = null)
            runCatching {
                val file = if (asBundle && app.hasSplits) {
                    repository.extractBundleToCache(app)
                } else {
                    repository.extractBaseApkToCache(app)
                }
                repository.saveAppToLibrary(app, asBundle = asBundle)
                refreshSavedApks()
                pendingExportFile = file
                _events.emit(UiEvent.LaunchSaveDocument(file.name, file))
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(
                        ctx.getString(R.string.msg_extract_failed, app.appName, it.message ?: "")
                    )
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun saveExistingApkToDownloads(saved: SavedApkFile) {
        val file = File(saved.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            pendingExportFile = file
            _events.emit(UiEvent.LaunchSaveDocument(file.name, file))
        }
    }

    fun completeSaveToUri(targetUri: Uri) {
        val source = pendingExportFile ?: return
        pendingExportFile = null
        viewModelScope.launch {
            val ctx = localizedContext()
            runCatching {
                repository.copyFileToUri(source, targetUri)
                _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_file_saved, source.name)))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_save_failed, it.message ?: "")))
            }
        }
    }

    fun extractToLibraryOnly(app: InstalledAppInfo) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true, inspectedApp = null)
            runCatching {
                val saved = repository.saveAppToLibrary(app)
                refreshSavedApks()
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_saved_to_library, saved.displayName))
                )
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_save_library_failed, it.message ?: ""))
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun importPickedApk(uri: Uri) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true)
            runCatching {
                val imported = repository.importApkFromUri(uri)
                refreshSavedApks()
                if (imported != null) {
                    _events.emit(
                        UiEvent.ShowMessage(ctx.getString(R.string.msg_imported_ready, imported.displayName))
                    )
                } else {
                    _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_import_unreadable)))
                }
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_import_failed, it.message ?: ""))
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun shareSavedApk(saved: SavedApkFile) {
        val file = File(saved.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            val ctx = localizedContext()
            val uri = repository.getFileProviderUri(file)
            _events.emit(
                UiEvent.ShareUris(
                    listOf(uri),
                    ctx.getString(R.string.share_title_single, saved.displayName),
                    isBundle = saved.isBundle
                )
            )
        }
    }

    fun deleteSavedApk(saved: SavedApkFile) {
        viewModelScope.launch {
            val ctx = localizedContext()
            repository.deleteSavedApk(saved)
            refreshSavedApks()
            _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_file_deleted, saved.fileName)))
        }
    }

    fun signSavedApk(saved: SavedApkFile) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true)
            runCatching {
                val signed = repository.signSavedApk(saved)
                refreshSavedApks()
                _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_apk_signed, signed.fileName)))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage(ctx.getString(R.string.msg_sign_failed, it.message ?: "")))
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun startWifiShareForApp(app: InstalledAppInfo, asBundle: Boolean = false) {
        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true, inspectedApp = null)
            runCatching {
                val file = if (asBundle && app.hasSplits) {
                    repository.extractBundleToCache(app)
                } else {
                    repository.extractBaseApkToCache(app)
                }
                val item = WifiSharedItem(
                    id = app.packageName,
                    displayName = app.appName,
                    packageName = app.packageName,
                    versionName = app.versionName,
                    file = file,
                    sizeBytes = file.length()
                )
                wifiServer.start(listOf(item))
                _uiState.value = _uiState.value.copy(activeTab = MainTab.WIFI)
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_wifi_start_failed, it.message ?: ""))
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun startWifiShareForSelectedApps() {
        val selectedPkgs = _uiState.value.selectedPackages
        if (selectedPkgs.isEmpty()) return
        val targets = _allApps.value.filter { it.packageName in selectedPkgs }
        if (targets.isEmpty()) return

        viewModelScope.launch {
            val ctx = localizedContext()
            _uiState.value = _uiState.value.copy(isBusy = true)
            runCatching {
                val items = targets.map { app ->
                    val file = repository.extractBaseApkToCache(app)
                    WifiSharedItem(
                        id = app.packageName,
                        displayName = app.appName,
                        packageName = app.packageName,
                        versionName = app.versionName,
                        file = file,
                        sizeBytes = file.length()
                    )
                }
                wifiServer.start(items)
                _uiState.value = _uiState.value.copy(
                    selectedPackages = emptySet(),
                    activeTab = MainTab.WIFI
                )
            }.onFailure {
                _events.emit(
                    UiEvent.ShowMessage(ctx.getString(R.string.msg_wifi_start_failed, it.message ?: ""))
                )
            }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun startWifiShareForSavedApk(saved: SavedApkFile) {
        val file = File(saved.filePath)
        if (!file.exists()) return
        val item = WifiSharedItem(
            id = saved.id,
            displayName = saved.displayName,
            packageName = saved.packageName,
            versionName = saved.versionName,
            file = file,
            sizeBytes = file.length()
        )
        wifiServer.start(listOf(item))
        _uiState.value = _uiState.value.copy(activeTab = MainTab.WIFI)
    }

    fun stopWifiServer() {
        wifiServer.stop()
    }

    override fun onCleared() {
        super.onCleared()
        wifiServer.stop()
    }
}
