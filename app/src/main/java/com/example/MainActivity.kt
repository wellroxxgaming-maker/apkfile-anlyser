package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ExtractionRecord
import com.example.ui.ApkForgeViewModel
import com.example.ui.AppTab
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.ForgeHomeScreen
import com.example.ui.screens.SdkCiScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

private data class NavTabItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(
        tab = AppTab.FORGE,
        label = "Forge",
        selectedIcon = Icons.Rounded.Handyman,
        unselectedIcon = Icons.Outlined.Handyman,
        testTag = "nav_tab_forge"
    ),
    NavTabItem(
        tab = AppTab.ANALYZE,
        label = "Analyze",
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_tab_analyze"
    ),
    NavTabItem(
        tab = AppTab.VAULT,
        label = "Vault",
        selectedIcon = Icons.Rounded.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy,
        testTag = "nav_tab_vault"
    ),
    NavTabItem(
        tab = AppTab.SDK_CI,
        label = "SDK & CI",
        selectedIcon = Icons.Rounded.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_tab_sdk"
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: ApkForgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val records by viewModel.historyRecords.collectAsStateWithLifecycle()

            // Keep screen awake during huge 10 GB extractions so Android doesn't interrupt I/O
            DisposableEffect(uiState.isBusy) {
                if (uiState.isBusy) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            MyApplicationTheme(themeMode = prefs.themeMode) {
                ApkForgeApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    preferences = prefs,
                    records = records
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW) {
            viewModel.onArchiveSelected(data)
        }
    }
}

@Composable
private fun ApkForgeApp(
    viewModel: ApkForgeViewModel,
    uiState: com.example.ui.ApkForgeUiState,
    preferences: com.example.data.UserPreferences,
    records: List<ExtractionRecord>
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingExportRecord by remember { mutableStateOf<ExtractionRecord?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back press on secondary tabs returns cleanly to Forge Home
    BackHandler(enabled = uiState.selectedTab != AppTab.FORGE && uiState.browser == null) {
        viewModel.selectTab(AppTab.FORGE)
    }

    val openArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onArchiveSelected(uri)
        }
    }

    val chooseOutputFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onCustomOutputFolderSelected(uri)
        }
    }

    val exportFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val record = pendingExportRecord
        pendingExportRecord = null
        if (uri != null && record != null) {
            viewModel.exportRecordToSafFolder(record, uri)
        }
    }

    val launchPicker = {
        openArchiveLauncher.launch(
            arrayOf(
                "application/vnd.android.package-archive",
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        navItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        vaultCount = if (item.tab == AppTab.VAULT) records.size else 0
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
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
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.padding(top = 12.dp))
                        navItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        vaultCount = if (item.tab == AppTab.VAULT) records.size else 0
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = uiState.selectedTab,
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.FORGE -> ForgeHomeScreen(
                                uiState = uiState,
                                preferences = preferences,
                                onSelectArchive = launchPicker,
                                onChooseOutputFolder = { chooseOutputFolderLauncher.launch(null) },
                                onQuickExtractAll = { viewModel.startExtraction(extractAll = true) },
                                onOpenAnalyzer = { viewModel.selectTab(AppTab.ANALYZE) },
                                onOpenVault = { viewModel.selectTab(AppTab.VAULT) },
                                onCancelJob = viewModel::cancelActiveJob,
                                onDismissProgress = viewModel::clearProgressBanner,
                                extractedProjectsCount = records.size
                            )
                            AppTab.ANALYZE -> AnalyzeScreen(
                                uiState = uiState,
                                onSelectArchive = launchPicker,
                                onToggleCategory = viewModel::toggleCategory,
                                onSelectAllCategories = viewModel::selectAllNonEmptyCategories,
                                onClearCategories = viewModel::clearCategorySelection,
                                onExtractSelected = { viewModel.startExtraction(extractAll = false) },
                                onSearchChange = viewModel::updateAnalyzerSearch,
                                onFilterCategory = viewModel::updateAnalyzerCategoryFilter,
                                onCancelJob = viewModel::cancelActiveJob,
                                onDismissProgress = viewModel::clearProgressBanner
                            )
                            AppTab.VAULT -> VaultScreen(
                                uiState = uiState,
                                records = records,
                                onSearchChange = viewModel::updateVaultSearch,
                                onOpenRecord = viewModel::openRecordInBrowser,
                                onExportRecord = { rec ->
                                    pendingExportRecord = rec
                                    exportFolderLauncher.launch(null)
                                },
                                onDeleteRecord = viewModel::deleteRecord,
                                onNavigateIntoFolder = viewModel::navigateIntoFolder,
                                onNavigateUpFolder = viewModel::navigateUpFolder,
                                onCloseBrowser = viewModel::closeBrowser,
                                onBrowserSearchChange = viewModel::updateBrowserSearch,
                                onOpenFilePreview = viewModel::openFilePreview,
                                onCloseFilePreview = viewModel::closeFilePreview,
                                onPickNewApk = launchPicker,
                                onCancelJob = viewModel::cancelActiveJob,
                                onDismissProgress = viewModel::clearProgressBanner
                            )
                            AppTab.SDK_CI -> SdkCiScreen(
                                uiState = uiState,
                                preferences = preferences,
                                onOutputModeChange = viewModel::setOutputMode,
                                onChooseCustomFolder = { chooseOutputFolderLauncher.launch(null) },
                                onBufferSizeChange = viewModel::setBufferSize,
                                onPreserveSubfoldersChange = viewModel::setPreserveSubfolders,
                                onSmartGroupingChange = viewModel::setSmartGameGrouping,
                                onUnpackNestedChange = viewModel::setUnpackNestedArchives,
                                onThemeModeChange = viewModel::setThemeMode,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    item: NavTabItem,
    selected: Boolean,
    vaultCount: Int
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (vaultCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (vaultCount > 99) "99+" else vaultCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = item.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = item.label)
    }
}
