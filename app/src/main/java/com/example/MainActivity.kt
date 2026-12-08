package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.MainTab
import com.example.model.WifiServerState
import com.example.ui.KirimApkViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AppDetailBottomSheet
import com.example.ui.components.CrispWallpaperBackground
import com.example.ui.screens.AppsTabScreen
import com.example.ui.screens.InfoTabScreen
import com.example.ui.screens.SavedFilesTabScreen
import com.example.ui.screens.WifiShareTabScreen
import com.example.ui.theme.KirimApkTheme
import com.example.ui.util.createLocalizedContext
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            KirimApkTheme {
                KirimApkApp()
            }
        }
    }
}

@Composable
fun KirimApkApp(
    viewModel: KirimApkViewModel = viewModel()
) {
    val activityContext = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val savedApks by viewModel.savedApks.collectAsStateWithLifecycle()
    val wifiState by viewModel.wifiState.collectAsStateWithLifecycle()

    val localizedContext = remember(activityContext, uiState.language) {
        createLocalizedContext(activityContext, uiState.language)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) {
            viewModel.completeSaveToUri(uri)
        }
    }

    val openApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPickedApk(uri)
        }
    }

    LaunchedEffect(localizedContext) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShareUris -> {
                    val mime = if (event.isBundle) {
                        "application/octet-stream"
                    } else {
                        "application/vnd.android.package-archive"
                    }
                    val shareIntent = if (event.uris.size == 1) {
                        Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, event.uris.first())
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = mime
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(event.uris))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    runCatching {
                        activityContext.startActivity(Intent.createChooser(shareIntent, event.title))
                    }.onFailure {
                        snackbarHostState.showSnackbar(localizedContext.getString(R.string.msg_no_share_receiver))
                    }
                }

                is UiEvent.LaunchSaveDocument -> {
                    saveDocumentLauncher.launch(event.suggestedName)
                }

                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    BackHandler(enabled = uiState.selectedPackages.isNotEmpty() || uiState.activeTab != MainTab.APPS) {
        if (uiState.selectedPackages.isNotEmpty()) {
            viewModel.clearSelection()
        } else {
            viewModel.selectTab(MainTab.APPS)
        }
    }

    val isWifiRunning = wifiState is WifiServerState.Running

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CrispWallpaperBackground()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail) {
                            val navItemColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = Color(0x454BE0B0),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                                    .background(Color(0x6E0A1017))
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.42f),
                                                Color.Transparent
                                            )
                                        ),
                                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                                    )
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    NavigationBarItem(
                                        selected = uiState.activeTab == MainTab.APPS,
                                        onClick = { viewModel.selectTab(MainTab.APPS) },
                                        colors = navItemColors,
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == MainTab.APPS) Icons.Rounded.Apps else Icons.Outlined.Apps,
                                                contentDescription = stringResource(R.string.tab_apps)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.tab_apps)) },
                                        modifier = Modifier.testTag("nav_apps")
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == MainTab.FILES,
                                        onClick = { viewModel.selectTab(MainTab.FILES) },
                                        colors = navItemColors,
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (savedApks.isNotEmpty()) {
                                                        Badge { Text("${savedApks.size}") }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (uiState.activeTab == MainTab.FILES) Icons.Rounded.FolderZip else Icons.Outlined.FolderZip,
                                                    contentDescription = stringResource(R.string.tab_files)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(R.string.tab_files)) },
                                        modifier = Modifier.testTag("nav_files")
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == MainTab.WIFI,
                                        onClick = { viewModel.selectTab(MainTab.WIFI) },
                                        colors = navItemColors,
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (isWifiRunning) {
                                                        Badge(containerColor = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (uiState.activeTab == MainTab.WIFI) Icons.Rounded.WifiTethering else Icons.Outlined.WifiTethering,
                                                    contentDescription = stringResource(R.string.tab_wifi)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(R.string.tab_wifi)) },
                                        modifier = Modifier.testTag("nav_wifi")
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == MainTab.INFO,
                                        onClick = { viewModel.selectTab(MainTab.INFO) },
                                        colors = navItemColors,
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == MainTab.INFO) Icons.Rounded.Info else Icons.Outlined.Info,
                                                contentDescription = stringResource(R.string.tab_info)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.tab_info)) },
                                        modifier = Modifier.testTag("nav_info")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            val railColors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = Color(0x454BE0B0),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NavigationRail(
                                containerColor = Color(0x6E0A1017),
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.weight(0.1f))
                                NavigationRailItem(
                                    selected = uiState.activeTab == MainTab.APPS,
                                    onClick = { viewModel.selectTab(MainTab.APPS) },
                                    colors = railColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == MainTab.APPS) Icons.Rounded.Apps else Icons.Outlined.Apps,
                                            contentDescription = stringResource(R.string.tab_apps)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.tab_apps)) },
                                    modifier = Modifier.testTag("rail_apps")
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == MainTab.FILES,
                                    onClick = { viewModel.selectTab(MainTab.FILES) },
                                    colors = railColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == MainTab.FILES) Icons.Rounded.FolderZip else Icons.Outlined.FolderZip,
                                            contentDescription = stringResource(R.string.tab_files)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.tab_files)) },
                                    modifier = Modifier.testTag("rail_files")
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == MainTab.WIFI,
                                    onClick = { viewModel.selectTab(MainTab.WIFI) },
                                    colors = railColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == MainTab.WIFI) Icons.Rounded.WifiTethering else Icons.Outlined.WifiTethering,
                                            contentDescription = stringResource(R.string.tab_wifi)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.tab_wifi)) },
                                    modifier = Modifier.testTag("rail_wifi")
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == MainTab.INFO,
                                    onClick = { viewModel.selectTab(MainTab.INFO) },
                                    colors = railColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == MainTab.INFO) Icons.Rounded.Info else Icons.Outlined.Info,
                                            contentDescription = stringResource(R.string.tab_info)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.tab_info)) },
                                    modifier = Modifier.testTag("rail_info")
                                )
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentModifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 900.dp)

                            when (uiState.activeTab) {
                                MainTab.APPS -> AppsTabScreen(
                                    uiState = uiState,
                                    apps = filteredApps,
                                    loadIcon = { pkg -> viewModel.loadIcon(pkg) },
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onFilterChange = viewModel::updateFilter,
                                    onSortChange = viewModel::updateSort,
                                    onLanguageChange = viewModel::setLanguage,
                                    onRefresh = viewModel::refreshInstalledApps,
                                    onOpenInfo = { viewModel.selectTab(MainTab.INFO) },
                                    onAppClick = { app -> viewModel.inspectApp(app) },
                                    onAppLongClick = { app -> viewModel.toggleSelection(app.packageName) },
                                    onQuickShareClick = { app -> viewModel.shareInstalledApp(app, asBundle = false) },
                                    onClearSelection = viewModel::clearSelection,
                                    onShareSelected = viewModel::shareSelectedApps,
                                    onWifiShareSelected = viewModel::startWifiShareForSelectedApps,
                                    modifier = contentModifier
                                )

                                MainTab.FILES -> SavedFilesTabScreen(
                                    savedApks = savedApks,
                                    onPickApkFromDevice = {
                                        openApkLauncher.launch(
                                            arrayOf(
                                                "application/vnd.android.package-archive",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                    },
                                    onShareSavedApk = viewModel::shareSavedApk,
                                    onWifiShareSavedApk = viewModel::startWifiShareForSavedApk,
                                    onExportSavedApk = viewModel::saveExistingApkToDownloads,
                                    onSignSavedApk = viewModel::signSavedApk,
                                    onDeleteSavedApk = viewModel::deleteSavedApk,
                                    modifier = contentModifier
                                )

                                MainTab.WIFI -> WifiShareTabScreen(
                                    wifiState = wifiState,
                                    onStopServer = viewModel::stopWifiServer,
                                    onGoToApps = { viewModel.selectTab(MainTab.APPS) },
                                    onPickApkFile = {
                                        openApkLauncher.launch(
                                            arrayOf(
                                                "application/vnd.android.package-archive",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                        viewModel.selectTab(MainTab.FILES)
                                    },
                                    onCopyUrlSuccess = { msg ->
                                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    modifier = contentModifier
                                )

                                MainTab.INFO -> InfoTabScreen(
                                    currentLanguage = uiState.language,
                                    onLanguageChange = viewModel::setLanguage,
                                    onLaunchIntent = { intent -> activityContext.startActivity(intent) },
                                    onShowMessage = { msg ->
                                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    modifier = contentModifier
                                )
                            }

                            if (uiState.isBusy) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val inspected = uiState.inspectedApp
            if (inspected != null) {
                AppDetailBottomSheet(
                    app = inspected,
                    loadIcon = { pkg -> viewModel.loadIcon(pkg) },
                    onDismiss = { viewModel.inspectApp(null) },
                    onShareApk = { app, asBundle -> viewModel.shareInstalledApp(app, asBundle) },
                    onWifiShare = { app, asBundle -> viewModel.startWifiShareForApp(app, asBundle) },
                    onSaveToDownloads = { app, asBundle -> viewModel.saveAppToDownloads(app, asBundle) },
                    onSaveToLibrary = { app -> viewModel.extractToLibraryOnly(app) }
                )
            }
        }
    }
}
