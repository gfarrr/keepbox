package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.media.BackgroundMusicState
import com.example.media.MusicPlaybackService
import com.example.ui.MainBackupViewModel
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassBottomBar
import com.example.ui.components.LiquidGlassSnackbar
import com.example.ui.components.LiquidNavItem
import com.example.ui.screens.ActivityAndQueueScreen
import com.example.ui.screens.BackupItemDetailDialog
import com.example.ui.screens.BatchDeleteCollectionItemsDialog
import com.example.ui.screens.BotPairingDialog
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.DeleteCollectionItemDialog
import com.example.ui.screens.DuplicateConfirmationDialog
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.InAppMediaPreviewDialog
import com.example.ui.screens.LiquidMusicMiniPlayerBar
import com.example.ui.screens.OldFilesApprovalDialog
import com.example.ui.screens.NotificationForwardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdateCheckHost
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.theme.TelegramAutoBackupTheme
import com.example.update.UpdateDownloader
import com.example.update.UpdateNotificationWorker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    @Volatile
    private var wasInactiveInBackground: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Ganti tema splash ke tema app sebelum konten digambar:
        // splash hilang begitu frame pertama siap, tanpa jeda buatan.
        setTheme(R.style.Theme_MyApplication)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val backupViewModel: MainBackupViewModel = viewModel()
            val settings by backupViewModel.settingsState.collectAsStateWithLifecycle()
            LaunchedEffect(settings.appLanguage) {
                com.example.ui.AppLanguageState.code = settings.appLanguage
            }
            val isLowEndDevice = remember(applicationContext) {
                ServiceLocator.getInstance(applicationContext).devicePerformanceProfile.isLowEndDevice
            }
            val systemDark = isSystemInDarkTheme()
            val useDarkBars = when (settings.darkThemeMode) {
                "LIGHT" -> false
                "SYSTEM" -> systemDark
                else -> true
            }
            LaunchedEffect(useDarkBars) {
                val barStyle = if (useDarkBars) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            val activeTransfers by backupViewModel.activeTransfersMap.collectAsStateWithLifecycle()
            TelegramAutoBackupTheme(
                themeMode = settings.darkThemeMode,
                colorPresetName = settings.themeColorPreset,
                // Mode Performa pengguna memakai jalur render hemat yang
                // sama dengan deteksi low-end otomatis (ambang otomatis
                // tidak diubah); mati = tampilan persis seperti sekarang.
                isLowEndDevice = isLowEndDevice || settings.performanceModeEnabled,
                backupActive = activeTransfers.isNotEmpty()
            ) {
                TelegramAutoBackupApp(viewModel = backupViewModel)
                UpdateCheckHost()
            }
        }
        handleMusicNotificationIntent(intent)
        // Cek update latar belakang tiap 12 jam (WorkManager, policy KEEP:
        // panggilan berulang tidak menggeser jadwal). Worker terpisah,
        // tidak menyentuh mesin backup/latar belakang yang sudah terbukti.
        runCatching { UpdateNotificationWorker.schedule(applicationContext) }
        // Beta.15: penanda waktu frame pertama untuk log startup.
        window.decorView.post {
            com.example.logging.AnrGuard.markStartup(this, "FIRST_FRAME")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleMusicNotificationIntent(intent)
        // Ketukan notifikasi update saat app sudah terbuka: tampilkan
        // popup yang sudah dimuat. Bila belum dimuat, UpdateCheckHost
        // membaca extra ini pada komposisi berikutnya.
        if (intent.getBooleanExtra(UpdateNotificationWorker.EXTRA_OPEN_UPDATE, false)) {
            UpdateDownloader.showDialog()
        }
    }

    private fun handleMusicNotificationIntent(targetIntent: Intent?) {
        if (targetIntent?.getBooleanExtra(MusicPlaybackService.EXTRA_OPEN_ACTIVE_MUSIC_PLAYER, false) == true) {
            targetIntent.removeExtra(MusicPlaybackService.EXTRA_OPEN_ACTIVE_MUSIC_PLAYER)
            runCatching {
                ViewModelProvider(this)[MainBackupViewModel::class.java].reopenActiveMusicPlayer()
            }
        }
    }

    @Volatile
    private var hasCompletedForegroundResumeOnce: Boolean = false

    override fun onResume() {
        super.onResume()
        com.example.logging.AnrGuard.setForeground(this, true)
        handleMusicNotificationIntent(intent)
        val appCtx = applicationContext
        val locator = ServiceLocator.getInstance(appCtx)
        val resumedFromBackground = wasInactiveInBackground
        wasInactiveInBackground = false
        val isInitialActivityResume = !hasCompletedForegroundResumeOnce
        hasCompletedForegroundResumeOnce = true
        if (resumedFromBackground) {
            runCatching {
                ViewModelProvider(this)[MainBackupViewModel::class.java].onAppResumedFromBackground()
            }
        } else if (isInitialActivityResume) {
            // Beta.15 pengaman ANR: resume pertama TIDAK memaksa scan
            // galeri penuh. Kandidat cache + refresh targeted dulu;
            // scan penuh menyusul setelah frame pertama tampil.
            runCatching {
                ViewModelProvider(this)[MainBackupViewModel::class.java]
                    .refreshGalleryOnFirstResumeDeferred()
            }
        }
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            runCatching {
                com.example.worker.BackupForegroundService.ensureStandbyNotificationActive(appCtx)
            }
        }
        locator.engineScope.launch {
            // Beta.16 UI terlebih dahulu: standby/engine setelah tampilan
            // utama sempat muncul, bukan bersamaan resume pertama.
            kotlinx.coroutines.delay(ServiceLocator.ENGINE_UI_START_DELAY_MS)
            runCatching {
                com.example.worker.BackupForegroundService.ensureStandbyNotificationActive(appCtx)
                locator.startBackgroundAutoBackupEngine(triggerRecoveryScan = true)
            }
        }
        runCatching {
            ViewModelProvider(this)[MainBackupViewModel::class.java].refreshSystemAndBotState(rescanGallery = false)
        }
    }

    override fun onStop() {
        super.onStop()
        com.example.logging.AnrGuard.setForeground(this, false)
        wasInactiveInBackground = true
        ServiceLocator.getInstance(applicationContext).onAppMovedToBackground()
    }
}

private const val ROUTE_HOME = "beranda"
private const val ROUTE_COLLECTION = "koleksi"
private const val ROUTE_ACTIVITY = "aktivitas"
private const val ROUTE_SETTINGS = "pengaturan"
private val ALL_MAIN_ROUTES = listOf(ROUTE_HOME, ROUTE_COLLECTION, ROUTE_ACTIVITY, ROUTE_SETTINGS)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TelegramAutoBackupApp(viewModel: MainBackupViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    // Beta.15 pengaman ANR: selalu mulai dari Beranda. Rute terakhir
    // (mis. Pengaturan berat) tidak dipulihkan dan tab ter-cache tidak
    // di-compose sekaligus saat app dibuka.
    var currentRoute by remember { mutableStateOf(ROUTE_HOME) }
    var visitedRoutes by remember { mutableStateOf(setOf(ROUTE_HOME)) }

    val hasMediaPermissions by viewModel.hasMediaPermissions.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Snackbar terstruktur: id unik per pesan agar pesan yang sama
    // berurutan tetap tampil lagi, dan pesan lama yang selesai tidak
    // menghapus pesan baru. Pesan beraksi (Urungkan sembunyi massal)
    // tampil lebih lama agar sempat diketuk.
    LaunchedEffect(snackbarMessage?.id) {
        val snackbar = snackbarMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = snackbar.message,
            actionLabel = snackbar.actionLabel,
            duration = if (snackbar.actionLabel != null) {
                SnackbarDuration.Long
            } else {
                SnackbarDuration.Short
            }
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoHideSelected(snackbar.id)
        }
        viewModel.dismissSnackbar(snackbar.id)
    }

    val openMultipleDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueSelectedUris(uris)
        }
    }

    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueSelectedUris(uris)
        }
    }

    // Folder yang sedang dipilih ulang lewat picker yang sama; null
    // berarti picker dipakai untuk menambah folder baru.
    var pendingSafReplacementFolderId by remember { mutableStateOf<Long?>(null) }
    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val replacementFolderId = pendingSafReplacementFolderId
        pendingSafReplacementFolderId = null
        if (treeUri != null) {
            if (replacementFolderId != null) {
                viewModel.replaceMonitoredSafFolder(replacementFolderId, treeUri)
            } else {
                viewModel.addMonitoredSafFolder(treeUri)
            }
        }
    }

    val exportCatalogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            viewModel.exportCatalogToUri(targetUri)
        }
    }

    val importCatalogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            viewModel.previewCatalogImport(sourceUri)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemAndBotState()
    }

    // Dialog persetujuan hapus media dari sistem Android (Android 11+).
    val mediaDeleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onMediaDeleteConsentResult(
            result.resultCode == android.app.Activity.RESULT_OK
        )
    }
    val pendingMediaDeleteSender by viewModel.pendingMediaDeleteIntentSender.collectAsStateWithLifecycle()
    LaunchedEffect(pendingMediaDeleteSender) {
        pendingMediaDeleteSender?.let { sender ->
            runCatching {
                mediaDeleteConsentLauncher.launch(
                    IntentSenderRequest.Builder(sender).build()
                )
            }.onFailure {
                viewModel.onMediaDeleteConsentResult(false)
            }
        }
    }

    val requestMediaPermissionsAction = remember(permissionsLauncher) {
        {
            val perms = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.READ_MEDIA_IMAGES)
                perms.add(Manifest.permission.READ_MEDIA_VIDEO)
                perms.add(Manifest.permission.READ_MEDIA_AUDIO)
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    perms.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                }
            } else {
                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                perms.add(Manifest.permission.ACCESS_MEDIA_LOCATION)
            }
            permissionsLauncher.launch(perms.toTypedArray())
        }
    }

    var hasAutoPromptedPermissions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hasMediaPermissions, hasNotificationPermission) {
        if ((!hasMediaPermissions || !hasNotificationPermission) &&
            !hasAutoPromptedPermissions &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        ) {
            hasAutoPromptedPermissions = true
            runCatching { requestMediaPermissionsAction() }
        }
    }

    val onPickFilesAction = remember(openMultipleDocumentsLauncher) {
        { openMultipleDocumentsLauncher.launch(arrayOf("*/*")) }
    }
    val onPickPhotosVideosAction = remember(pickVisualMediaLauncher) {
        {
            pickVisualMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }
    }
    val onAddSafFolderAction = remember(openDocumentTreeLauncher) {
        {
            pendingSafReplacementFolderId = null
            openDocumentTreeLauncher.launch(null)
        }
    }
    val onReplaceSafFolderAction = remember(openDocumentTreeLauncher) {
        { folderId: Long ->
            pendingSafReplacementFolderId = folderId
            openDocumentTreeLauncher.launch(null)
        }
    }
    val onExportCatalogAction: (Boolean, Boolean) -> Unit = remember(exportCatalogLauncher, viewModel) {
        { includeApiKeys, includeBotTokens ->
            viewModel.setPendingCatalogExportOptions(includeApiKeys, includeBotTokens)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            exportCatalogLauncher.launch("keepbox_indeks_lengkap_$stamp.json")
        }
    }
    val onImportCatalogAction = remember(importCatalogLauncher) {
        { importCatalogLauncher.launch(arrayOf("application/json", "*/*")) }
    }
    val onRequestBatteryUnrestrictedAction = remember(context) {
        {
            val pkgUri = android.net.Uri.fromParts("package", context.packageName, null)
            val directPromptLaunched = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri)
                )
            }.isSuccess
            val listLaunched = directPromptLaunched || runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                )
            }.isSuccess
            if (!listLaunched) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                    )
                }
            }
            Unit
        }
    }

    val navigateToRoute: (String) -> Unit = remember(viewModel, focusManager) {
        { route ->
            if (route != currentRoute) {
                focusManager.clearFocus(force = true)
                if (currentRoute == ROUTE_COLLECTION && route != ROUTE_COLLECTION) {
                    viewModel.clearCollectionSelection()
                }
                visitedRoutes = visitedRoutes + route
                currentRoute = route
                viewModel.onNavigationTabSelected(route)
            }
        }
    }
    val onNavigateToCollectionAction = remember(navigateToRoute) {
        { navigateToRoute(ROUTE_COLLECTION) }
    }
    val onNavigateToActivityAction = remember(navigateToRoute) {
        { navigateToRoute(ROUTE_ACTIVITY) }
    }

    // BackHandler on secondary tabs returns to Home
    BackHandler(enabled = currentRoute != ROUTE_HOME) {
        navigateToRoute(ROUTE_HOME)
    }

    val isMediaPreviewOpen by remember(viewModel) {
        viewModel.inAppMediaPreview
            .map { it != null }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    LiquidGlassBackdrop {
      // Satu jendela untuk shared element cover mini player <-> player:
      // keduanya hidup di dalam SharedTransitionLayout yang sama.
      SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        val sharedTransitionScope = this
        Box(modifier = Modifier.fillMaxSize()) {
        // Bar bawah melayang di atas konten (bukan slot bottomBar Scaffold),
        // jadi daftar halaman berjalan di belakang pill frosted. Tinggi bar
        // diukur apa adanya, termasuk saat mini player muncul/hilang, lalu
        // dipakai sebagai padding bawah konten agar item terakhir tetap
        // dapat dijangkau dan tidak tertutup bar.
        val density = LocalDensity.current
        var bottomBarHeight by remember { mutableStateOf(96.dp) }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = bottomBarHeight)
                ) { data ->
                    LiquidGlassSnackbar(snackbarData = data)
                }
            }
        ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            // Padding bawah direservasi tetap setinggi bar + mini
            // player, agar Koleksi tidak relayout di frame pertama
            // mini player muncul (penyebab macet saat lagu ditekan).
            val navBarBottomInset = with(density) {
                WindowInsets.navigationBars.getBottom(density).toDp()
            }
            val bottomContentPadding =
                maxOf(bottomBarHeight, 154.dp + navBarBottomInset) + 16.dp
            CachedTabHost(
                currentRoute = currentRoute,
                visitedRoutes = visitedRoutes,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        top = innerPadding.calculateTopPadding(),
                        end = innerPadding.calculateEndPadding(layoutDirection)
                    )
            ) { screen, isActive ->
                when (screen) {
                    ROUTE_HOME -> HomeRoute(
                        viewModel = viewModel,
                        onPickFilesForBackup = onPickFilesAction,
                        onPickPhotosVideosForBackup = onPickPhotosVideosAction,
                        onNavigateToCollection = onNavigateToCollectionAction,
                        onNavigateToActivity = onNavigateToActivityAction,
                        onRequestPermissions = requestMediaPermissionsAction,
                        onRequestBatteryUnrestricted = onRequestBatteryUnrestrictedAction,
                        bottomContentPadding = bottomContentPadding
                    )

                    ROUTE_COLLECTION -> CollectionRoute(
                        viewModel = viewModel,
                        isTabActive = isActive,
                        onPickFilesToBackup = onPickFilesAction,
                        bottomContentPadding = bottomContentPadding
                    )

                    ROUTE_ACTIVITY -> ActivityRoute(
                        viewModel = viewModel,
                        bottomContentPadding = bottomContentPadding
                    )

                    ROUTE_SETTINGS -> SettingsRoute(
                        viewModel = viewModel,
                        isTabActive = isActive,
                        onAddSafFolder = onAddSafFolderAction,
                        onReplaceSafFolder = onReplaceSafFolderAction,
                        onExportCatalog = onExportCatalogAction,
                        onImportCatalog = onImportCatalogAction,
                        onRequestBatteryUnrestricted = onRequestBatteryUnrestrictedAction,
                        bottomContentPadding = bottomContentPadding
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    // Selama player overlay terbuka mini player hilang;
                    // jangan biarkan padding bawah halaman menyusut dan
                    // membuat daftar melompat di belakang overlay.
                    val measured = with(density) { size.height.toDp() }
                    if (!isMediaPreviewOpen || measured > bottomBarHeight) {
                        bottomBarHeight = measured
                    }
                }
        ) {
            AppBottomBarHost(
                viewModel = viewModel,
                currentRoute = currentRoute,
                onSelectRoute = navigateToRoute,
                sharedTransitionScope = sharedTransitionScope
            )
        }

        AppModalsHost(
            viewModel = viewModel,
            sharedTransitionScope = sharedTransitionScope
        )
        }
      }
    }
}

@Composable
private fun CachedTabHost(
    currentRoute: String,
    visitedRoutes: Set<String>,
    modifier: Modifier = Modifier,
    content: @Composable (route: String, isActive: Boolean) -> Unit
) {
    val activeRoutesList = remember(visitedRoutes, currentRoute) {
        val effective = visitedRoutes + currentRoute
        ALL_MAIN_ROUTES.filter { it in effective }
    }
    Layout(
        content = {
            activeRoutesList.forEach { route ->
                val isActive = route == currentRoute
                key(route) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isActive) Modifier else Modifier.clearAndSetSemantics { })
                    ) {
                        content(route, isActive)
                    }
                }
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val activeIndex = activeRoutesList.indexOf(currentRoute)
        val activePlaceable = measurables.getOrNull(activeIndex)?.measure(constraints)
        val width = activePlaceable?.width ?: constraints.maxWidth
        val height = activePlaceable?.height ?: constraints.maxHeight
        layout(width, height) {
            activePlaceable?.place(0, 0)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AppBottomBarHost(
    viewModel: MainBackupViewModel,
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope
) {
    val completedCount by viewModel.completedCount.collectAsStateWithLifecycle()
    val queuedCount by viewModel.queuedCount.collectAsStateWithLifecycle()
    val activeCount by viewModel.activeCount.collectAsStateWithLifecycle()
    val hasActiveMusicSession by remember(viewModel) {
        viewModel.backgroundMusicState
            .map { it.hasActiveSession }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val isMediaPreviewOpen by remember(viewModel) {
        viewModel.inAppMediaPreview
            .map { it != null }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    val navItems = remember(queuedCount, activeCount, completedCount, com.example.ui.AppLanguageState.code) {
        listOf(
            LiquidNavItem(
                route = ROUTE_HOME,
                label = com.example.ui.tr("Beranda", "Home"),
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            LiquidNavItem(
                route = ROUTE_COLLECTION,
                label = com.example.ui.tr("Koleksi", "Collection"),
                selectedIcon = Icons.Filled.CollectionsBookmark,
                unselectedIcon = Icons.Outlined.CollectionsBookmark,
                badgeCount = completedCount
            ),
            LiquidNavItem(
                route = ROUTE_ACTIVITY,
                label = com.example.ui.tr("Aktivitas", "Activity"),
                selectedIcon = Icons.AutoMirrored.Filled.ListAlt,
                unselectedIcon = Icons.AutoMirrored.Outlined.ListAlt,
                badgeCount = queuedCount + activeCount
            ),
            LiquidNavItem(
                route = ROUTE_SETTINGS,
                label = com.example.ui.tr("Pengaturan", "Settings"),
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings
            )
        )
    }

    // Mini player meluncur naik dari belakang navigasi bawah hanya
    // saat sesi musik baru dimulai (lagu ditekan dari Koleksi/menu),
    // dan turun lagi saat sesi dihentikan. Membuka/menutup player
    // penuh tidak mengubah offset: posisi cover diam sebagai
    // sumber/tujuan shared element, cukup fade. Offset manual (bukan
    // slide AnimatedVisibility) agar stop/buka player di tengah
    // animasi membalik arah dari posisi saat itu tanpa lompat.
    val density = LocalDensity.current
    val miniPlayerSlideDistancePx = with(density) { 96.dp.toPx() }
    val miniPlayerSlideOffset = remember {
        Animatable(miniPlayerSlideDistancePx)
    }
    var miniPlayerAnimating by remember { mutableStateOf(false) }
    LaunchedEffect(miniPlayerSlideOffset) {
        snapshotFlow { miniPlayerSlideOffset.isRunning }.collect {
            miniPlayerAnimating = it
        }
    }
    // Spring sengaja lebih lambat (~340ms terlihat) dari beta.9:
    // stiffness 420/520 selesai ~150ms dan frame pertama komposisi
    // (decode sampul + glass) memakan bagian yang terlihat, jadi
    // mini player terasa pop satu frame di perangkat Far.
    LaunchedEffect(hasActiveMusicSession) {
        if (hasActiveMusicSession) {
            miniPlayerSlideOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 190f)
            )
        } else {
            miniPlayerSlideOffset.animateTo(
                targetValue = miniPlayerSlideDistancePx,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 210f)
            )
        }
    }
    // Bedakan mini player muncul karena sesi baru (naik dari bawah,
    // fade sangat pendek agar gerakan terlihat sejak awal) vs muncul
    // lagi setelah player penuh ditutup (offset sudah 0, cukup fade
    // beta.7). Keluar karena stop harus hidup selama spring turun
    // (~340ms), sedangkan keluar karena player penuh dibuka tetap
    // fade 200ms beta.7.
    var wasMediaPreviewOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isMediaPreviewOpen) {
        wasMediaPreviewOpen = isMediaPreviewOpen
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = hasActiveMusicSession && !isMediaPreviewOpen,
            enter = fadeIn(
                animationSpec = tween(
                    durationMillis = if (wasMediaPreviewOpen) 240 else 90,
                    // Setelah player penuh ditutup, mini player menunggu
                    // overlay hampir hilang dulu agar tidak terlihat dobel
                    // menembus animasi keluar (ghosting di video Far).
                    delayMillis = if (wasMediaPreviewOpen) 30 else 0
                )
            ),
            exit = fadeOut(
                animationSpec = if (isMediaPreviewOpen) {
                    spring(dampingRatio = 1.0f, stiffness = 195f)
                } else tween(durationMillis = 360)
            )
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    translationY = miniPlayerSlideOffset.value
                }
            ) {
                AppMiniPlayerHost(
                    viewModel = viewModel,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = this@AnimatedVisibility,
                    reduceEffects = miniPlayerAnimating
                )
            }
        }

        LiquidGlassBottomBar(
            items = navItems,
            selectedRoute = currentRoute,
            onSelect = onSelectRoute,
            reduceEffects = miniPlayerAnimating
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AppMiniPlayerHost(
    viewModel: MainBackupViewModel,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    reduceEffects: Boolean = false
) {
    val musicState by viewModel.backgroundMusicState.collectAsStateWithLifecycle()
    // Snapshot tampilan terakhir selama sesi aktif. Stop mengosongkan
    // activeItem seketika; tanpa snapshot ini bar mengembalikan
    // tampilan kosong dan animasi turun AnimatedVisibility berjalan
    // di atas kotak kosong (mini player lenyap satu frame, beta.9).
    // Snapshot hanya diperbarui saat isi tampilan berubah berarti,
    // bukan tiap tick posisi, dan ikut terbuang bersama host setelah
    // animasi keluar selesai (AnimatedVisibility melepas kontennya).
    var retainedMusicState by remember { mutableStateOf<BackgroundMusicState?>(null) }
    SideEffect {
        val retained = retainedMusicState
        val activeItem = musicState.activeItem
        if (activeItem != null && (
                retained == null ||
                    retained.activeItem?.id != activeItem.id ||
                    retained.previewState !== musicState.previewState ||
                    retained.isPlaying != musicState.isPlaying ||
                    retained.isPreparing != musicState.isPreparing ||
                    retained.isBuffering != musicState.isBuffering ||
                    retained.errorMessage != musicState.errorMessage ||
                    retained.coverPalette !== musicState.coverPalette ||
                    retained.queuePositionLabel != musicState.queuePositionLabel
                )
        ) {
            retainedMusicState = musicState
        }
    }
    val isExiting = musicState.activeItem == null
    val displayMusicState = if (isExiting) {
        retainedMusicState ?: musicState
    } else {
        musicState
    }
    // Hangatkan cache parse lirik di latar selagi mini player tampil,
    // agar membuka player penuh tidak membayar parse regex di frame
    // pertama transisi sampul terbang.
    val previewLyrics = musicState.previewState?.audioLyrics
    LaunchedEffect(previewLyrics) {
        if (!previewLyrics.isNullOrBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.example.backup.BackupMediaMetadataHelper
                    .parseLyricsLinesCached(previewLyrics)
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Selama animasi turun tampilan hanya sisa beku: tidak
            // boleh terbaca aksesibilitas sebagai kontrol aktif.
            .then(if (isExiting) Modifier.clearAndSetSemantics { } else Modifier)
    ) {
        LiquidMusicMiniPlayerBar(
            musicState = displayMusicState,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            // Kontrol mati selama animasi turun; sesi sudah berhenti.
            onOpenPlayer = if (isExiting) ({}) else viewModel::reopenActiveMusicPlayer,
            onTogglePlayPause = if (isExiting) ({}) else viewModel::toggleBackgroundMusicPlayPause,
            onNextTrack = if (isExiting) ({}) else viewModel::skipToNextMusicTrack,
            onStopPlayback = if (isExiting) ({}) else viewModel::stopBackgroundMusicPlayback,
            reduceEffects = reduceEffects
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun HomeRoute(
    viewModel: MainBackupViewModel,
    onPickFilesForBackup: () -> Unit,
    onPickPhotosVideosForBackup: () -> Unit,
    onNavigateToCollection: () -> Unit,
    onNavigateToActivity: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    bottomContentPadding: Dp
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val backupBot by viewModel.backupBotStatus.collectAsStateWithLifecycle()
    val loggingBot by viewModel.loggingBotStatus.collectAsStateWithLifecycle()
    val networkSnapshot by viewModel.networkSnapshot.collectAsStateWithLifecycle()
    val completedCount by viewModel.completedCount.collectAsStateWithLifecycle()
    val totalBackedUpBytes by viewModel.totalBackedUpBytes.collectAsStateWithLifecycle()
    val queuedCount by viewModel.queuedCount.collectAsStateWithLifecycle()
    val activeCount by viewModel.activeCount.collectAsStateWithLifecycle()
    val lastBackupTime by viewModel.lastSuccessfulBackupTime.collectAsStateWithLifecycle()
    val activeTransfer by viewModel.activeTransferProgress.collectAsStateWithLifecycle()
    val hasMediaPermissions by viewModel.hasMediaPermissions.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val isBatteryOptimized by viewModel.isBatteryOptimized.collectAsStateWithLifecycle()

    HomeDashboardScreen(
        backupBot = backupBot,
        loggingBot = loggingBot,
        settings = settings,
        networkSnapshot = networkSnapshot,
        completedCount = completedCount,
        totalBackedUpBytes = totalBackedUpBytes,
        queuedCount = queuedCount,
        activeCount = activeCount,
        lastBackupTimeMillis = lastBackupTime,
        activeTransfer = activeTransfer,
        hasMediaPermissions = hasMediaPermissions,
        hasNotificationPermission = hasNotificationPermission,
        isBatteryOptimized = isBatteryOptimized,
        onToggleAutoBackup = viewModel::setAutoBackupEnabled,
        onPickFilesForBackup = onPickFilesForBackup,
        onPickPhotosVideosForBackup = onPickPhotosVideosForBackup,
        onTriggerBackupNow = viewModel::triggerManualBackupNow,
        onScanOldFiles = viewModel::scanOldFilesForPreview,
        onOpenBotConfig = viewModel::openBotPairingModal,
        onNavigateToCollection = onNavigateToCollection,
        onNavigateToActivity = onNavigateToActivity,
        onRequestPermissions = onRequestPermissions,
        onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
        bottomContentPadding = bottomContentPadding
    )
}

/** Derivasi state tombol Unduh Asli bersama untuk viewer/rincian. */
@Composable
private fun rememberDownloadButtonState(
    viewModel: com.example.ui.MainBackupViewModel,
    item: com.example.data.db.BackupItemEntity?,
    isCloudOnly: Boolean
): com.example.ui.DownloadButtonState {
    val restoreUiStates by viewModel.restoreUiStates.collectAsStateWithLifecycle()
    val activeTransfers by viewModel.activeTransfersMap.collectAsStateWithLifecycle()
    // Tick agar label Tersimpan kedaluwarsa tepat waktu tanpa interaksi.
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(restoreUiStates) {
        kotlinx.coroutines.delay(2_600L)
        nowTick = System.currentTimeMillis()
    }
    if (item == null) return com.example.ui.DownloadButtonState.Idle
    val sessionState = restoreUiStates[
        com.example.ui.restoreDedupeKey(item.sha256, item.sizeBytes, item.displayName, item.id)
    ]
    val activeProgress = activeTransfers.values.firstOrNull {
        it.operationType == com.example.data.db.TransferOperationType.RESTORE &&
            (it.itemId == item.id || it.requestedItemId == item.id)
    }?.let { progress ->
        com.example.ui.RestoreActiveProgress(
            phase = when (progress.restorePhase) {
                "QUEUED" -> com.example.ui.RestorePhase.QUEUED
                "ASSEMBLING" -> com.example.ui.RestorePhase.ASSEMBLING
                "VERIFYING" -> com.example.ui.RestorePhase.VERIFYING
                "SAVING" -> com.example.ui.RestorePhase.SAVING
                else -> com.example.ui.RestorePhase.DOWNLOADING
            },
            pct = progress.accurateProgressPercent,
            requestedItemId = progress.requestedItemId,
            itemId = progress.itemId
        )
    }
    return com.example.ui.deriveDownloadButtonState(
        sessionState = sessionState,
        activeProgress = activeProgress,
        itemId = item.id,
        statusRestored = item.status == com.example.data.db.JobStatus.RESTORED.name,
        restoredPathExists = !item.restoredPath.isNullOrBlank(),
        isCloudOnly = isCloudOnly,
        hasLocalOriginal = item.sourceUri.isNotBlank() &&
            !item.sourceUri.startsWith("deleted_local://"),
        nowMs = nowTick,
        savedExpiryMs = 2_500L
    )
}

@Composable
private fun CollectionRoute(
    viewModel: MainBackupViewModel,
    isTabActive: Boolean,
    onPickFilesToBackup: () -> Unit,
    bottomContentPadding: Dp
) {
    val catalogItems by viewModel.filteredCatalogItems.collectAsStateWithLifecycle()
    val isCatalogLoaded by viewModel.isCatalogLoaded.collectAsStateWithLifecycle()
    val allCatalogItems by viewModel.allCatalogItems.collectAsStateWithLifecycle()
    val missingLocalItemIds by viewModel.missingLocalItemIds.collectAsStateWithLifecycle()
    val selectedCollectionTab by viewModel.selectedCollectionTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val isMultiSelectMode by viewModel.isCollectionMultiSelectMode.collectAsStateWithLifecycle()
    val selectedItemIds by viewModel.selectedCollectionItemIds.collectAsStateWithLifecycle()
    val isHideInFlight by viewModel.isHideSelectedInFlight.collectAsStateWithLifecycle()
    val collectionFolders by viewModel.collectionFolders.collectAsStateWithLifecycle()
    val collectionFolderMemberships by viewModel.collectionFolderMemberships.collectAsStateWithLifecycle()
    val favoriteItemKeys by viewModel.favoriteItemKeys.collectAsStateWithLifecycle()
    val openCollectionFolderId by viewModel.openCollectionFolderId.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()

    CollectionScreen(
        items = catalogItems,
        isCatalogLoaded = isCatalogLoaded,
        missingLocalItemIds = missingLocalItemIds,
        selectedTab = selectedCollectionTab,
        searchQuery = searchQuery,
        sortOption = sortOption,
        onSelectTab = viewModel::setCollectionTab,
        hiddenMenus = settings.collectionHiddenMenus,
        onSearchQueryChange = viewModel::setSearchQuery,
        onSortOptionChange = viewModel::setSortOption,
        onItemClick = viewModel::onCollectionItemPrimaryClick,
        onRestoreClick = viewModel::restoreItem,
        onRestoreAgainClick = viewModel::restoreItemAgain,
        restoreUiStatesFlow = viewModel.restoreUiStates,
        activeTransfersFlow = viewModel.activeTransfersMap,
        onBackupNowClick = viewModel::backupSingleCollectionItem,
        onOpenExternalClick = viewModel::openItemWithThirdPartyApp,
        onViewDetailClick = viewModel::openItemDetail,
        onDeleteClick = viewModel::requestDeleteCollectionItem,
        onPickFilesToBackup = onPickFilesToBackup,
        isMultiSelectMode = isMultiSelectMode && isTabActive,
        selectedItemIds = selectedItemIds,
        onEnterMultiSelect = viewModel::enterCollectionMultiSelectWithItem,
        onToggleItemSelection = viewModel::toggleCollectionItemSelection,
        onToggleDateSelection = viewModel::toggleCollectionDateSelection,
        onHideSelectedClick = viewModel::hideSelectedCollectionItems,
        isHideInFlight = isHideInFlight,
        onExitMultiSelect = viewModel::clearCollectionSelection,
        onBatchDeleteClick = viewModel::requestBatchDeleteSelectedItems,
        folders = collectionFolders,
        folderSourceItems = allCatalogItems,
        folderMemberships = collectionFolderMemberships,
        favoriteItemKeys = favoriteItemKeys,
        openFolderId = openCollectionFolderId,
        onOpenFolder = viewModel::openCollectionFolder,
        onCreateFolder = viewModel::createCollectionFolder,
        onRenameFolder = viewModel::renameCollectionFolder,
        onDeleteFolder = viewModel::deleteCollectionFolder,
        onAddSelectedToFolder = viewModel::addSelectedItemsToFolder,
        onCreateFolderAndAddSelected = viewModel::createFolderAndAddSelectedItems,
        onAddItemToFolder = viewModel::addItemToFolder,
        onCreateFolderAndAddItem = viewModel::createFolderAndAddItem,
        onRemoveItemFromFolder = viewModel::removeItemFromOpenFolder,
        onToggleFavorite = viewModel::toggleFavoriteItem,
        onHideItem = viewModel::hideCollectionItem,
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun ActivityRoute(
    viewModel: MainBackupViewModel,
    bottomContentPadding: Dp
) {
    val activityItems by viewModel.activityTransferItems.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val activeTransfersMap by viewModel.activeTransfersMap.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemMonitoringStatus.collectAsStateWithLifecycle()
    val systemDiagnostics by viewModel.systemDiagnostics.collectAsStateWithLifecycle()

    ActivityAndQueueScreen(
        allItems = activityItems,
        logs = recentLogs,
        uploadSpeedMode = settings.uploadSpeedMode,
        maxConcurrentUploads = settings.maxConcurrentUploads,
        activeTransfersMap = activeTransfersMap,
        systemStatus = systemStatus,
        systemDiagnostics = systemDiagnostics,
        onRetryJob = viewModel::retryBackupJob,
        onPauseJob = viewModel::pauseBackupJob,
        onResumeJob = viewModel::resumeBackupJob,
        onCancelJob = viewModel::cancelBackupJob,
        onFlushLogsToTelegram = viewModel::flushLogsNow,
        onClearLogs = viewModel::clearLocalLogs,
        onClearDiagnostics = viewModel::clearAllDiagnostics,
        onClearActivityHistory = viewModel::clearTransferActivityHistory,
        onDismissActivityItem = viewModel::dismissActivityItem,
        onItemClick = viewModel::openItemDetail,
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun SettingsRoute(
    viewModel: MainBackupViewModel,
    isTabActive: Boolean,
    onAddSafFolder: () -> Unit,
    onReplaceSafFolder: (Long) -> Unit,
    onExportCatalog: (Boolean, Boolean) -> Unit,
    onImportCatalog: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    bottomContentPadding: Dp
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val catalogImportPreview by viewModel.catalogImportPreview.collectAsStateWithLifecycle()
    val deletedArchive by viewModel.deletedArchive.collectAsStateWithLifecycle()
    val backupBot by viewModel.backupBotStatus.collectAsStateWithLifecycle()
    val loggingBot by viewModel.loggingBotStatus.collectAsStateWithLifecycle()
    val backupBotForm by viewModel.backupBotForm.collectAsStateWithLifecycle()
    val loggingBotForm by viewModel.loggingBotForm.collectAsStateWithLifecycle()
    val monitoredFolders by viewModel.monitoredFolders.collectAsStateWithLifecycle()
    val previewCacheSizeBytes by viewModel.previewCacheSizeBytes.collectAsStateWithLifecycle()
    val lyricsTranslationCacheSizeBytes by viewModel.lyricsTranslationCacheSizeBytes.collectAsStateWithLifecycle()
    val coverCacheSizeBytes by viewModel.coverCacheSizeBytes.collectAsStateWithLifecycle()
    val isBatteryOptimized by viewModel.isBatteryOptimized.collectAsStateWithLifecycle()
    val notificationBot by viewModel.notificationBotStatus.collectAsStateWithLifecycle()
    val notificationBotForm by viewModel.notificationBotForm.collectAsStateWithLifecycle()
    val notificationAccessGranted by viewModel.notificationListenerAccessGranted.collectAsStateWithLifecycle()
    val lyricsAiProvidersWithKey by viewModel.lyricsAiProvidersWithKey.collectAsStateWithLifecycle()
    val hiddenItems by viewModel.hiddenCatalogItems.collectAsStateWithLifecycle()
    val favoriteItemKeys by viewModel.favoriteItemKeys.collectAsStateWithLifecycle()
    // Beta.15: sub-layar berat tidak dipulihkan otomatis setelah ANR.
    var showNotificationForwarding by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (showNotificationForwarding) {
        // Tab ter-cache tetap terkomposisi; tanpa isTabActive handler ini
        // merebut tombol Back saat pengguna sudah pindah ke tab lain.
        BackHandler(enabled = isTabActive) { showNotificationForwarding = false }
        NotificationForwardingScreen(
            settings = settings,
            listenerAccessGranted = notificationAccessGranted,
            onBack = { showNotificationForwarding = false },
            onToggleEnabled = viewModel::setNotificationForwardingEnabled,
            onSelectedPackagesChange = viewModel::setNotificationSelectedPackages,
            onSaveKeywords = viewModel::setNotificationKeywords,
            onEmergencyStop = { viewModel.setNotificationEmergencyStopped(true) },
            onClearQueue = viewModel::clearNotificationQueue,
            onOpenAccessSettings = {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
                        )
                    )
                }
                viewModel.refreshNotificationListenerAccess()
            },
            bottomContentPadding = bottomContentPadding
        )
        return
    }

    SettingsScreen(
        settings = settings,
        backupBot = backupBot,
        loggingBot = loggingBot,
        backupBotForm = backupBotForm,
        loggingBotForm = loggingBotForm,
        monitoredFolders = monitoredFolders,
        onBackupBotTokenChange = viewModel::onBackupBotTokenChange,
        onBackupBotTargetIdChange = viewModel::onBackupBotTargetIdChange,
        onTestBackupBotConnection = { viewModel.testBotConnectionOnly(true) },
        onVerifyBackupBotTarget = { viewModel.verifyTargetAndSendTest(true) },
        onOpenBackupBotPairingPin = { viewModel.openBotPairingModal(true) },
        onLoggingBotTokenChange = viewModel::onLoggingBotTokenChange,
        onLoggingBotGroupIdChange = viewModel::onLoggingBotTargetGroupIdChange,
        onTestLoggingBotConnection = { viewModel.testBotConnectionOnly(false) },
        onSendTestLogToGroup = { viewModel.verifyTargetAndSendTest(false) },
        onDisconnectBot = viewModel::disconnectBot,
        notificationBot = notificationBot,
        notificationBotForm = notificationBotForm,
        onNotificationBotTokenChange = viewModel::onNotificationBotTokenChange,
        onNotificationBotTargetIdChange = viewModel::onNotificationBotTargetIdChange,
        onTestNotificationBotConnection = viewModel::testNotificationBotConnection,
        onVerifyNotificationBotTarget = viewModel::verifyNotificationBotTarget,
        onDisconnectNotificationBot = viewModel::disconnectNotificationBot,
        onOpenNotificationForwarding = {
            viewModel.refreshNotificationListenerAccess()
            showNotificationForwarding = true
        },
        onToggleAutoBackup = viewModel::setAutoBackupEnabled,
        onToggleStandby24x7 = viewModel::setStandby24x7Enabled,
        isBatteryOptimized = isBatteryOptimized,
        onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
        onToggleCategories = viewModel::updateCategoryPreferences,
        onSelectNetworkPolicy = viewModel::updateNetworkPolicy,
        onSelectUploadSpeedMode = viewModel::updateUploadSpeedMode,
        onSelectMaxConcurrentUploads = viewModel::updateMaxConcurrentUploads,
        onUpdateConstraints = viewModel::updateDeviceConstraints,
        onToggleForwardLogs = viewModel::setForwardLogsToTelegram,
        onChangeChunkSizeMiB = viewModel::setChunkSizeMiB,
        onAddSafFolder = onAddSafFolder,
        onReplaceSafFolder = onReplaceSafFolder,
        onRemoveSafFolder = viewModel::removeMonitoredSafFolder,
        onExportCatalog = onExportCatalog,
        onImportCatalog = onImportCatalog,
        catalogImportPreview = catalogImportPreview,
        onConfirmCatalogImport = viewModel::confirmCatalogImport,
        deletedArchive = deletedArchive,
        onReviveDeletedFile = viewModel::reviveDeletedFile,
        onRemoveDeletedArchive = viewModel::removeDeletedArchive,
        onDismissCatalogImportPreview = viewModel::dismissCatalogImportPreview,
        onSendSnapshotToTelegram = viewModel::sendCatalogSnapshotToTelegram,
        onChangeThemeMode = viewModel::setDarkThemeMode,
        onChangePerformanceMode = viewModel::setPerformanceModeEnabled,
        onChangeEqSettings = viewModel::setEqSettings,
        onChangeEqBassBoost = viewModel::setEqBassBoost,
        onChangeEqTrebleBoost = viewModel::setEqTrebleBoost,
        onChangeEqPreampGain = viewModel::setEqPreampGain,
        onChangeAppLanguage = viewModel::setAppLanguage,
        onChangeCollectionHiddenMenus = viewModel::setCollectionHiddenMenus,
        onChangeLyricsTargetLanguage = viewModel::setLyricsTargetLanguage,
        lyricsAiProvidersWithKey = lyricsAiProvidersWithKey,
        onChangeLyricsTranslationSource = viewModel::setLyricsTranslationSource,
        onChangeLyricsAiProvider = viewModel::setLyricsAiProvider,
        onChangeLyricsAiModel = viewModel::setLyricsAiModel,
        onChangeLyricsAiBaseUrl = viewModel::setLyricsAiBaseUrl,
        onChangeLyricsAiTemperature = viewModel::setLyricsAiTemperature,
        onChangeLyricsAiCustomInstruction = viewModel::setLyricsAiCustomInstruction,
        onSaveLyricsAiApiKey = viewModel::saveLyricsAiApiKey,
        onClearLyricsAiApiKey = viewModel::clearLyricsAiApiKey,
        onChangeThemeColorPreset = viewModel::setThemeColorPreset,
        hiddenItems = hiddenItems,
        hiddenFavoriteItemKeys = favoriteItemKeys,
        onOpenHiddenFiles = viewModel::onHiddenFilesOpened,
        onHiddenItemClick = viewModel::onHiddenItemPrimaryClick,
        onUnhideItem = viewModel::unhideCollectionItem,
        onToggleHiddenFavorite = viewModel::toggleFavoriteItem,
        onViewHiddenDetail = viewModel::openItemDetail,
        onDeleteHiddenItem = viewModel::requestDeleteCollectionItem,
        previewCacheSizeBytes = previewCacheSizeBytes,
        onClearPreviewCacheNow = viewModel::clearPreviewCacheManual,
        lyricsTranslationCacheSizeBytes = lyricsTranslationCacheSizeBytes,
        onClearLyricsTranslationCacheNow = viewModel::clearLyricsTranslationCacheManual,
        coverCacheSizeBytes = coverCacheSizeBytes,
        onClearCoverCacheNow = viewModel::clearCoverCacheManual,
        onSelectAutoClearCacheInterval = viewModel::updateAutoClearCacheInterval,
        bottomContentPadding = bottomContentPadding,
        isActive = isTabActive
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AppModalsHost(
    viewModel: MainBackupViewModel,
    sharedTransitionScope: SharedTransitionScope
) {
    val missingLocalItemIds by viewModel.missingLocalItemIds.collectAsStateWithLifecycle()
    val pairingDialogState by viewModel.pairingDialogState.collectAsStateWithLifecycle()
    val duplicateDialogState by viewModel.duplicateDialogState.collectAsStateWithLifecycle()
    val oldFilesPreview by viewModel.oldFilesPreview.collectAsStateWithLifecycle()
    val selectedDetailItem by viewModel.selectedDetailItem.collectAsStateWithLifecycle()
    val selectedDetailParts by viewModel.selectedDetailParts.collectAsStateWithLifecycle()
    val inAppMediaPreview by viewModel.inAppMediaPreview.collectAsStateWithLifecycle()
    val itemPendingDelete by viewModel.itemPendingDelete.collectAsStateWithLifecycle()
    val itemsPendingBatchDelete by viewModel.itemsPendingBatchDelete.collectAsStateWithLifecycle()

    // Player audio adalah overlay satu jendela (bukan Dialog) agar cover
    // bisa shared-element terbang dari mini player dan balik lagi. State
    // terakhir ditahan selama animasi keluar agar konten tidak hilang di
    // tengah jalan; foto/vidio tetap Dialog seperti sebelumnya.
    val audioPreview = inAppMediaPreview?.takeIf { it.isAudio }
    var retainedAudioPreview by remember {
        mutableStateOf<com.example.ui.InAppMediaPreviewState?>(null)
    }
    androidx.compose.runtime.SideEffect {
        if (audioPreview != null) retainedAudioPreview = audioPreview
    }
    BackHandler(enabled = audioPreview != null) {
        viewModel.closeInAppMediaPreview()
    }
    // Player penuh hanya dibuka dari mini player (atau lagu aktif),
    // saat state sudah panas: fade lembut, sampul terbang shared element.
    // Mode lirik frame pertamanya lebih berat (panel lirik penuh), jadi
    // fade-nya dipendekkan agar Beranda tidak lama tembus sebagai hantu;
    // sapuan karaoke tetap jalan, mode sampul tidak berubah.
    val musicShowLyrics by viewModel.musicShowLyrics.collectAsStateWithLifecycle()
    // Backdrop pekat terpisah yang masuk jauh lebih cepat daripada isi
    // player: halaman belakang dan mini player tertutup duluan, jadi
    // selama fade isi player tidak ada judul/kontrol dobel yang tembus
    // (ghosting buka-tutup di video Far). Sampul shared element tetap
    // terbang di atasnya.
    val glass = LocalLiquidGlassColors.current
    val playerHeldOffset = remember { Animatable(0f) }
    var playerHeightPx by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(audioPreview != null) {
        if (audioPreview != null) playerHeldOffset.snapTo(0f)
    }
    val playerVisibilityState = remember { MutableTransitionState(false) }
    playerVisibilityState.targetState = audioPreview != null
    LaunchedEffect(playerVisibilityState.isIdle, playerVisibilityState.currentState) {
        // Exit selesai: lepas state tertahan (lirik/sampul) agar
        // tidak ditahan selama activity hidup.
        if (playerVisibilityState.isIdle && !playerVisibilityState.currentState) {
            retainedAudioPreview = null
        }
    }
    AnimatedVisibility(
        visible = audioPreview != null,
        enter = fadeIn(animationSpec = tween(durationMillis = 90)),
        exit = fadeOut(animationSpec = tween(durationMillis = 160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Backdrop ikut memudar mengikuti swipe-down
                    // player, mengungkap halaman belakang.
                    alpha = (1f - playerHeldOffset.value / playerHeightPx.coerceAtLeast(1f) * 1.15f).coerceIn(0f, 1f)
                }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.bgTop.copy(alpha = 1f),
                            glass.bgBottom.copy(alpha = 1f)
                        )
                    )
                )
        )
    }
    // Tutup via geser turun: offset sudah bergerak, fade keluar
    // pendek saja agar menyatu dengan luncuran (beta.5; dulu fade
    // spring kedua terasa diam). Tutup biasa tetap spring 1.0/195.
    val closingBySwipeOffset by remember {
        derivedStateOf { playerHeldOffset.value > 1f }
    }
    AnimatedVisibility(
        visibleState = playerVisibilityState,
        // Jam fade sama dengan spring sampul (BitChord 1.0/195);
        // backdrop tetap pekat dini 90ms anti-ghost.
        enter = fadeIn(animationSpec = spring(dampingRatio = 1.0f, stiffness = 195f)),
        exit = fadeOut(
            animationSpec = if (closingBySwipeOffset) {
                tween(durationMillis = 220)
            } else {
                spring(dampingRatio = 1.0f, stiffness = 195f)
            }
        )
    ) {
        val effectiveAudioPreview = audioPreview ?: retainedAudioPreview
        if (effectiveAudioPreview != null) {
            InAppMediaPreviewHost(
                viewModel = viewModel,
                inAppMediaPreview = effectiveAudioPreview,
                missingLocalItemIds = missingLocalItemIds,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this,
                audioOverlay = true,
                // Selama animasi keluar overlay masih menelan sentuhan;
                // callback dimatikan agar tap nyasar tidak menekan
                // Hentikan/seek dan menghentikan musik sendiri.
                touchEnabled = audioPreview != null,
                playerHeldOffset = playerHeldOffset,
                playerOpen = audioPreview != null,
                onPlayerHeightChanged = { playerHeightPx = it }
            )
        }
    }

    val nonAudioPreview = inAppMediaPreview?.takeIf { !it.isAudio }
    if (nonAudioPreview != null) {
        InAppMediaPreviewHost(
            viewModel = viewModel,
            inAppMediaPreview = nonAudioPreview,
            missingLocalItemIds = missingLocalItemIds,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = null,
            audioOverlay = false
        )
    }

    BotPairingDialog(
        state = pairingDialogState,
        onTokenChange = viewModel::updatePairingTokenInput,
        onValidateAndStartPairing = viewModel::validateBotTokenAndStartPairing,
        onDismiss = viewModel::closeBotPairingModal
    )

    DuplicateConfirmationDialog(
        state = duplicateDialogState,
        onConfirmUploadCopy = viewModel::confirmDuplicateUploadAnyway,
        onDismiss = viewModel::dismissDuplicateDialog
    )

    OldFilesApprovalDialog(
        preview = oldFilesPreview,
        onApprove = viewModel::approveOldFilesBackup,
        onDismiss = viewModel::dismissOldFilesPreview
    )

    val detailIsCloudOnly = selectedDetailItem?.let {
        com.example.ui.isCloudOnlyBadge(
            isMissingLocal = it.id in missingLocalItemIds,
            sourceUri = it.sourceUri,
            restoredPath = it.restoredPath
        )
    } == true
    BackupItemDetailDialog(
        item = selectedDetailItem,
        parts = selectedDetailParts,
        isCloudOnly = detailIsCloudOnly,
        onRestore = viewModel::restoreItem,
        downloadButtonState = rememberDownloadButtonState(
            viewModel, selectedDetailItem, detailIsCloudOnly
        ),
        onRestoreAgain = viewModel::restoreItemAgain,
        onBackupNow = viewModel::backupSingleCollectionItem,
        onDeleteItem = viewModel::requestDeleteCollectionItem,
        onDismiss = viewModel::closeItemDetail
    )

    DeleteCollectionItemDialog(
        item = itemPendingDelete,
        isCloudOnly = itemPendingDelete?.let {
            com.example.ui.isCloudOnlyBadge(
                isMissingLocal = it.id in missingLocalItemIds,
                sourceUri = it.sourceUri,
                restoredPath = it.restoredPath
            )
        } == true,
        onConfirmDelete = viewModel::confirmDeleteCollectionItem,
        onDismiss = viewModel::dismissDeleteCollectionItemDialog
    )

    BatchDeleteCollectionItemsDialog(
        items = itemsPendingBatchDelete,
        missingLocalItemIds = missingLocalItemIds,
        onConfirmDelete = viewModel::confirmBatchDeleteCollectionItems,
        onDismiss = viewModel::dismissBatchDeleteDialog
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun InAppMediaPreviewHost(
    viewModel: MainBackupViewModel,
    inAppMediaPreview: com.example.ui.InAppMediaPreviewState?,
    missingLocalItemIds: Set<String>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    audioOverlay: Boolean,
    touchEnabled: Boolean = true,
    playerHeldOffset: Animatable<Float, *>? = null,
    playerOpen: Boolean = true,
    onPlayerHeightChanged: (Float) -> Unit = {}
) {
    val activePreview = inAppMediaPreview ?: return
    val musicShowLyrics by viewModel.musicShowLyrics.collectAsStateWithLifecycle()
    val musicShowTranslation by viewModel.musicShowTranslation.collectAsStateWithLifecycle()
    val favoriteItemKeys by viewModel.favoriteItemKeys.collectAsStateWithLifecycle()
    val previewItemId = activePreview.item.id
    val livePreviewTransferProgress by remember(previewItemId) {
        viewModel.activeTransfersMap
            .map { map ->
                map[previewItemId] ?: map.values.firstOrNull {
                    it.requestedItemId == previewItemId
                }
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    // Item live dari DB khusus badge + tombol: snapshot pratinjau tidak
    // pernah diperbarui, jadi status/restoredPath sesudah Unduh Asli atau
    // hapus-lokal harus dibaca dari baris terbaru (atau aliasnya). Isi
    // pratinjau (media/sampul) tetap memakai snapshot, tidak diganti.
    val liveBadgeItem by remember(previewItemId) {
        viewModel.allItems
            .map { items ->
                val snapshot = activePreview.item
                val exact = items.firstOrNull { it.id == previewItemId }
                // Baris persis tanpa restoredPath kalah dari alias yang
                // mencatat salinan Downloads-nya.
                exact?.takeIf { !it.restoredPath.isNullOrBlank() }
                    ?: items.firstOrNull { candidate ->
                        !candidate.restoredPath.isNullOrBlank() && (
                        (snapshot.sha256.isNotBlank() && snapshot.sizeBytes > 0L &&
                            candidate.sha256.equals(snapshot.sha256, ignoreCase = true) &&
                            candidate.sizeBytes == snapshot.sizeBytes) ||
                            (snapshot.displayName.isNotBlank() && snapshot.sizeBytes > 0L &&
                                candidate.displayName.equals(snapshot.displayName, ignoreCase = true) &&
                                candidate.sizeBytes == snapshot.sizeBytes))
                    } ?: exact
            }
            .distinctUntilChanged { old, new ->
                old?.id == new?.id &&
                    old?.status == new?.status &&
                    old?.sourceUri == new?.sourceUri &&
                    old?.restoredPath == new?.restoredPath
            }
    }.collectAsStateWithLifecycle(initialValue = null)
    val badgeItem = liveBadgeItem ?: activePreview.item
    val previewIsCloudOnly = com.example.ui.isCloudOnlyBadge(
        isMissingLocal = badgeItem.id in missingLocalItemIds,
        sourceUri = badgeItem.sourceUri,
        restoredPath = badgeItem.restoredPath
    )
    val downloadButtonState = rememberDownloadButtonState(
        viewModel, badgeItem, previewIsCloudOnly
    )

    val musicUiControls = if (activePreview.isAudio) {
        val controls by remember(viewModel) {
            viewModel.backgroundMusicState
                // Tick posisi/buffer tidak mengubah snapshot kontrol:
                // displayQueue O(n) hanya dihitung saat antrean,
                // acak, lagu aktif, atau kontrol benar-benar berubah.
                .distinctUntilChanged { old, new ->
                    old.queue === new.queue &&
                        old.shuffleOrderIds === new.shuffleOrderIds &&
                        old.activeItem?.id == new.activeItem?.id &&
                        old.currentIndex == new.currentIndex &&
                        old.hasPrevious == new.hasPrevious &&
                        old.hasNext == new.hasNext &&
                        old.autoAdvanceEnabled == new.autoAdvanceEnabled &&
                        old.repeatMode == new.repeatMode &&
                        old.sourceMode == new.sourceMode &&
                        old.isOnline == new.isOnline &&
                        old.shuffleEnabled == new.shuffleEnabled &&
                        old.isPlaying == new.isPlaying &&
                        old.isPreparing == new.isPreparing &&
                        old.durationMs == new.durationMs &&
                        old.coverPalette == new.coverPalette
                }
                .map { st ->
                    // displayQueue O(n) dihitung SEKALI di Default
                    // (flowOn di bawah), bukan di main tiap tick posisi:
                    // inilah beban yang membuat tap lagu jauh di
                    // Antrian 392 lagu terasa berat sampai ANR.
                    val display = st.displayQueue
                    MusicPreviewControlsSnapshot(
                        hasPrevious = st.hasPrevious,
                        hasNext = st.hasNext,
                        queuePositionLabel = st.queuePositionLabel,
                        autoAdvanceEnabled = st.autoAdvanceEnabled,
                        repeatMode = st.repeatMode,
                        sourceMode = st.sourceMode,
                        sourceTemporaryLocal = st.sourceTemporaryLocal,
                        shuffleEnabled = st.shuffleEnabled,
                        isPlaying = st.isPlaying,
                        isPreparing = st.isPreparing,
                        durationMs = st.durationMs,
                        coverPalette = st.coverPalette,
                        // Antrian menampilkan urutan putar sebenarnya:
                        // shuffle = siklus acak mesin mulai lagu aktif.
                        queue = display,
                        currentIndex = display.indexOfFirst {
                            it.id == st.activeItem?.id
                        }
                    )
                }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = MusicPreviewControlsSnapshot())
        controls
    } else {
        null
    }

    InAppMediaPreviewDialog(
        state = activePreview,
        isFavorite = com.example.data.db.collectionItemKey(activePreview.item) in favoriteItemKeys,
        onToggleFavorite = if (touchEnabled) {
            { viewModel.toggleFavoriteItem(activePreview.item) }
        } else {
            { }
        },
        isCloudOnly = previewIsCloudOnly,
        liveTransferProgress = livePreviewTransferProgress,
        sharedMusicPlayer = if (activePreview.isAudio) viewModel.getSharedMusicExoPlayer() else null,
        musicHasPreviousTrack = musicUiControls?.hasPrevious ?: false,
        musicHasNextTrack = musicUiControls?.hasNext ?: false,
        musicQueuePositionLabel = musicUiControls?.queuePositionLabel,
        musicAutoAdvanceEnabled = musicUiControls?.autoAdvanceEnabled ?: true,
        musicRepeatMode = musicUiControls?.repeatMode ?: com.example.media.MusicRepeatMode.QUEUE,
        musicSourceMode = musicUiControls?.sourceMode ?: com.example.media.MusicSourceMode.BOTH,
        musicSourceTemporaryLocal = musicUiControls?.sourceTemporaryLocal ?: false,
        musicShuffleEnabled = musicUiControls?.shuffleEnabled ?: false,
        musicIsPlaying = musicUiControls?.isPlaying,
        musicIsPreparing = musicUiControls?.isPreparing ?: false,
        musicDurationMs = musicUiControls?.durationMs ?: 0L,
        musicCoverPalette = musicUiControls?.coverPalette,
        onMusicPreviousTrack = { if (touchEnabled) viewModel.skipToPreviousMusicTrack() },
        onMusicNextTrack = { if (touchEnabled) viewModel.skipToNextMusicTrack() },
        onMusicTogglePlayPause = { if (touchEnabled) viewModel.toggleBackgroundMusicPlayPause() },
        onMusicToggleAutoAdvance = { if (touchEnabled) viewModel.toggleMusicAutoAdvance() },
        onMusicSetRepeatMode = { mode -> if (touchEnabled) viewModel.setMusicRepeatMode(mode) },
        onMusicSetSourceMode = { mode -> if (touchEnabled) viewModel.setMusicSourceMode(mode) },
        onMusicRefreshSourceOnline = { viewModel.refreshMusicSourceOnline() },
        onMusicToggleShuffle = { if (touchEnabled) viewModel.toggleMusicShuffle() },
        onMusicStopPlayback = { if (touchEnabled) viewModel.stopBackgroundMusicPlayback() },
        musicQueue = musicUiControls?.queue ?: emptyList(),
        musicCurrentIndex = musicUiControls?.currentIndex ?: -1,
        onMusicQueueItem = { if (touchEnabled) viewModel.playMusicQueueItem(it) },
        onMusicQueueRemove = { if (touchEnabled) viewModel.removeMusicQueueItem(it) else null },
        onMusicQueueRestore = { if (touchEnabled) viewModel.restoreMusicQueueItem(it) },
        onMusicQueueReorder = { if (touchEnabled) viewModel.reorderMusicQueue(it) },
        // Selama animasi keluar semua aksi mati, bukan cuma kontrol
        // pemutar: tap nyasar tidak boleh mengunduh/menghapus/membuka
        // rincian dari overlay yang sedang menutup.
        onDownloadToDevice = { if (touchEnabled) viewModel.restoreItem(it) },
        downloadButtonState = downloadButtonState,
        onBackupItemNow = { if (touchEnabled) viewModel.backupSingleCollectionItem(it) },
        onOpenWithExternalApp = { if (touchEnabled) viewModel.openItemWithThirdPartyApp(it) },
        onOpenDetails = { if (touchEnabled) viewModel.openItemDetail(it) },
        onDeleteItem = { if (touchEnabled) viewModel.requestDeleteCollectionItem(it) },
        onSeekRequestToFraction = { if (touchEnabled) viewModel.requestMediaPreviewSeek(it) },
        onDismiss = { if (touchEnabled) viewModel.closeInAppMediaPreview() },
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        audioOverlay = audioOverlay,
        showLyrics = musicShowLyrics,
        onShowLyricsChange = { if (touchEnabled) viewModel.setMusicShowLyrics(it) },
        showTranslation = musicShowTranslation,
        onShowTranslationChange = { if (touchEnabled) viewModel.setMusicShowTranslation(it) },
        externalHeldOffset = playerHeldOffset,
        playerOpen = playerOpen,
        onPlayerHeightChanged = onPlayerHeightChanged
    )
}

@androidx.compose.runtime.Immutable
private data class MusicPreviewControlsSnapshot(
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val queuePositionLabel: String? = null,
    val autoAdvanceEnabled: Boolean = true,
    val repeatMode: com.example.media.MusicRepeatMode = com.example.media.MusicRepeatMode.QUEUE,
    val sourceMode: com.example.media.MusicSourceMode = com.example.media.MusicSourceMode.BOTH,
    val sourceTemporaryLocal: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val durationMs: Long = 0L,
    val coverPalette: com.example.media.CoverThemePalette? = null,
    val queue: List<com.example.data.db.BackupItemEntity> = emptyList(),
    val currentIndex: Int = -1
)
