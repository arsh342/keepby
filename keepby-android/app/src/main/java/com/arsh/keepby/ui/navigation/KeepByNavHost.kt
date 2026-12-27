package com.arsh.keepby.ui.navigation

import com.arsh.keepby.ui.components.DialogAction
import com.arsh.keepby.ui.components.KeepByDialog
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import com.arsh.keepby.ui.components.SystemBarFades
import com.arsh.keepby.ui.components.screenEdges
import android.Manifest
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.arsh.keepby.ui.components.ImportOption
import com.arsh.keepby.ui.theme.KeepByThemeTokens
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.arsh.keepby.ui.components.KeepByButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.arsh.keepby.ui.components.KeepBySecondaryButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.arsh.keepby.BuildConfig
import com.arsh.keepby.R
import com.arsh.keepby.ads.AdaptiveBannerSlot
import com.arsh.keepby.core.di.AppContainer
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.core.model.RewardPlacement
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.domain.reminder.NotificationHelper
import com.arsh.keepby.ui.capture.CaptureReviewScreen
import com.arsh.keepby.ui.capture.CaptureViewModel
import com.arsh.keepby.ui.components.EmptyStateView
import com.arsh.keepby.ui.components.RewardedUnlockDialog
import com.arsh.keepby.ui.detail.DetailScreen
import com.arsh.keepby.ui.detail.DetailViewModel
import com.arsh.keepby.ui.home.HomeScreen
import com.arsh.keepby.ui.home.HomeViewModel
import com.arsh.keepby.ui.capture.QuickAddScreen
import com.arsh.keepby.ui.capture.QuickAddViewModel
import com.arsh.keepby.ui.capture.SaveState
import com.arsh.keepby.ui.vault.VaultScreen
import com.arsh.keepby.ui.vault.VaultViewModel
import com.arsh.keepby.ui.settings.SettingsScreen
import com.arsh.keepby.ui.settings.SettingsViewModel
import com.arsh.keepby.ui.theme.KeepByIcons
import com.arsh.keepby.ui.triage.TriageScreen
import com.arsh.keepby.ui.triage.TriageViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File

sealed interface Route {
    @Serializable data object Home : Route
    @Serializable data object Insights : Route
    @Serializable data object Calendar : Route
    @Serializable data class QuickAdd(val day: Long? = null, val category: String? = null) : Route
    @Serializable data object Triage : Route
    @Serializable data object Vault : Route
    @Serializable data object CaptureReview : Route
    @Serializable data class Detail(val captureId: String) : Route
    @Serializable data object Settings : Route
}

private data class PendingCustomRule(
    val name: String,
    val returnDays: Int,
    val warrantyMonths: Int,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KeepByNavHost(
    container: AppContainer,
    onAppLock: (Boolean) -> Unit,
    animateLaunch: Boolean = false,
) {
    val feedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val vaultVm: VaultViewModel = viewModel(factory = simpleFactory {
        VaultViewModel(container.repository, container.clock)
    })
    val triageVm: TriageViewModel = viewModel(factory = simpleFactory {
        TriageViewModel(container.repository, container.prefsStore, container.clock)
    })
    val homeVm: HomeViewModel = viewModel(factory = simpleFactory {
        HomeViewModel(container.repository, container.clock, container.alertScheduler::triggerImmediateSweep)
    })
    LaunchedEffect(container.repository) { container.repository.seedRetailerRulesIfEmpty() }
    val captureVm: CaptureViewModel = viewModel(factory = simpleFactory {
        CaptureViewModel(container)
    })
    val settingsVm: SettingsViewModel = viewModel(factory = simpleFactory {
        SettingsViewModel(container.repository, container.prefsStore, container.alertScheduler)
    })

    val transfer: com.arsh.keepby.ui.settings.BackupViewModel = viewModel(factory = simpleFactory {
        com.arsh.keepby.ui.settings.BackupViewModel(container.vaultBackup, container.appContext.contentResolver,
            container.alertScheduler::triggerImmediateSweep)
    })
    com.arsh.keepby.ui.settings.BackupDialog(transfer)

    val vaultState by vaultVm.uiState.collectAsStateWithLifecycle()
    val triageState by triageVm.uiState.collectAsStateWithLifecycle()
    val captureState by captureVm.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
    val rewardedReady by container.adController.rewardedReady.collectAsStateWithLifecycle()
    val consent by container.consentManager.state.collectAsStateWithLifecycle()
    val sdkReady by container.adController.sdkReady.collectAsStateWithLifecycle()
    val pendingIngest by container.pendingIngestQueue.batch.collectAsStateWithLifecycle()
    val pendingDeepLink by container.pendingDeepLink.target.collectAsStateWithLifecycle()

    var showImportSheet by remember { mutableStateOf(false) }
    var vaultSearchFocused by remember { mutableStateOf(false) }
    var searchRequested by remember { mutableStateOf(false) }
    var selectedDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeRewardDialog by remember { mutableStateOf<Pair<RewardPlacement, () -> Unit>?>(null) }
    var pendingRule by remember { mutableStateOf<PendingCustomRule?>(null) }

    var showReminderOffer by rememberSaveable { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) container.alertScheduler.triggerImmediateSweep()
        else scope.launch { snackbarHostState.showSnackbar("Notifications are off. You can enable them in Settings.") }
    }

    var pickingMedia by rememberSaveable { mutableStateOf(false) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
    ) { uris ->
        pickingMedia = false
        if (uris.isNotEmpty()) {
            captureVm.ingestBatch(uris, IngestSource.PHOTO_PICKER)
            navController.navigate(Route.CaptureReview) { launchSingleTop = true }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pickingMedia = false
        if (uris.isNotEmpty()) {
            captureVm.ingestBatch(uris, IngestSource.PDF_IMPORT)
            navController.navigate(Route.CaptureReview) { launchSingleTop = true }
        }
    }

    var cameraName by rememberSaveable { mutableStateOf<String?>(null) }
    val scanDir = File(context.cacheDir, "scan")
    fun cameraError() {
        pickingMedia = false
        scope.launch { snackbarHostState.showSnackbar("Camera unavailable. Try importing a photo.") }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pickingMedia = false
        val file = cameraName?.let { File(scanDir, it) }
        cameraName = null
        if (saved && file != null && file.length() > 0) {
            captureVm.ingestCameraPhoto(file)
            navController.navigate(Route.CaptureReview) { launchSingleTop = true }
        } else {
            file?.delete()
            if (saved) cameraError()
        }
    }

    fun openCamera() {
        pickingMedia = true
        try {
            scanDir.mkdirs()
            val file = File.createTempFile("receipt-", ".jpg", scanDir)
            cameraName = file.name
            cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        } catch (_: Exception) {
            cameraName?.let { File(scanDir, it).delete() }
            cameraName = null
            cameraError()
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        pickingMedia = false
        if (res.data?.hasExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true) {
            openCamera()
        } else if (res.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
            val uris = buildList {
                scanResult?.pages?.forEach { add(it.imageUri) }
                if (isEmpty()) scanResult?.pdf?.uri?.let(::add)
            }
            if (uris.isNotEmpty()) {
                captureVm.ingestBatch(uris, IngestSource.DOC_SCANNER)
                navController.navigate(Route.CaptureReview) { launchSingleTop = true }
            }
        }
    }

    fun launchScannerOrFallback() {
        pickingMedia = true
        showImportSheet = false
        scope.launch {
            try {
                val scanner = container.documentScannerHelper
                val sender = if (activity != null && scanner.hasEnoughRamForScanner()) {
                    kotlinx.coroutines.withTimeoutOrNull(8000L) { scanner.getStartScanIntentSender(activity) }
                } else null
                if (sender == null) openCamera()
                else scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                openCamera()
            }
        }
    }

    fun requestRewarded(placement: RewardPlacement, onUnlocked: () -> Unit) {
        activeRewardDialog = placement to {
            if (activity != null) {
                container.adController.showRewarded(
                    activity = activity,
                    placement = placement,
                    onRewardEarned = onUnlocked,
                    onUnavailableOrDismissed = {
                        scope.launch { snackbarHostState.showSnackbar("Video unavailable. Please try again.") }
                    },
                )
            }
        }
    }

    fun sharePdfFile(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Claim PDF"))
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("No app found to share PDF.") }
        }
    }

    fun afterSave() {
        feedback.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            val first = try {
                container.prefsStore.claimReminderOffer()
            } catch (_: java.io.IOException) {
                false
            }
            if (first && Build.VERSION.SDK_INT >= 33 && !container.notificationHelper.canPostNotifications()) {
                showReminderOffer = true
            } else {
                activity?.let { com.arsh.keepby.ui.settings.PlayFeedback.afterSave(it) }
                snackbarHostState.showSnackbar("Saved to Vault")
            }
        }
    }

    if (showReminderOffer) {
        ReminderOffer(
            onEnable = {
                showReminderOffer = false
                if (Build.VERSION.SDK_INT >= 33) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDismiss = { showReminderOffer = false },
        )
    }

    LaunchedEffect(captureState.automaticallySaved) {
        if (captureState.automaticallySaved) {
            captureVm.consumeAutomaticSave()
            navController.navigate(Route.Home) { popUpTo<Route.Home> { inclusive = true } }
            android.widget.Toast.makeText(container.appContext, "Saved to KeepBy", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // Consume subsequent ACTION_SEND intents (singleTop)
    LaunchedEffect(pendingIngest, captureState.isProcessing, captureState.saving, captureState.automaticallySaved) {
        if (captureState.isProcessing || captureState.saving || captureState.automaticallySaved) return@LaunchedEffect
        val batch = container.pendingIngestQueue.consume() ?: return@LaunchedEffect
        captureVm.ingestBatch(batch.uris, batch.source)
        navController.navigate(Route.CaptureReview) { launchSingleTop = true }
    }

    // Consume notification deep-link extras
    LaunchedEffect(pendingDeepLink) {
        val target = container.pendingDeepLink.consume() ?: return@LaunchedEffect
        when (target.route) {
            NotificationHelper.ROUTE_ADD -> navController.navigate(Route.QuickAdd())
            NotificationHelper.ROUTE_CALENDAR -> navController.navigate(Route.Calendar)
            NotificationHelper.ROUTE_VAULT -> { vaultVm.reset(); navController.navigate(Route.Vault) }
            NotificationHelper.ROUTE_INSIGHTS -> navController.navigate(Route.Insights)
            NotificationHelper.ROUTE_HOME -> navController.navigate(Route.Home) { popUpTo<Route.Home> { inclusive = true } }
            NotificationHelper.ROUTE_TRIAGE -> navController.navigate(Route.Triage)
            NotificationHelper.ROUTE_DETAIL -> target.captureId?.let { id ->
                selectedDetailId = id
                navController.navigate(Route.Detail(id))
            }
        }
    }

    // Batch overflow (>5 free items) modal
    if (captureState.batchOverflowPendingUris.isNotEmpty()) {
        KeepByDialog(
            onDismissRequest = { captureVm.dismissBatchOverflow() },
            title = { Text("Bulk import (${captureState.batchOverflowPendingUris.size} items)") },
            text = {
                Text(
                    "Scan the first 5 free or watch a video to scan all.",
                )
            },
            confirmButton = {
                DialogAction(
                    onClick = {
                        requestRewarded(RewardPlacement.BULK_BATCH_IMPORT) {
                            captureVm.unlockAndProcessFullBatch()
                        }
                    },
                ) { Text("Unlock all") }
            },
            dismissButton = {
                DialogAction(onClick = { captureVm.processOnlyFirstFive() }) {
                    Text("Process first 5")
                }
            },
        )
    }

    activeRewardDialog?.let { (placement, onConfirm) ->
        RewardedUnlockDialog(
            placement = placement,
            adReady = rewardedReady && consent.allowed,
            onWatchVideo = {
                activeRewardDialog = null
                onConfirm()
            },
            onDismiss = {
                activeRewardDialog = null
                pendingRule = null
            },
        )
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val destination = navBackStack?.destination
    val onHome = destination?.hasRoute<Route.Home>() == true
    val launch = com.arsh.keepby.ui.home.rememberWordmarkLaunch(animateLaunch, destination == null || onHome)
    val onTriage = destination?.hasRoute<Route.Triage>() == true
    val onVault = destination?.hasRoute<Route.Vault>() == true
    val onInsights = destination?.hasRoute<Route.Insights>() == true
    val onSettings = destination?.hasRoute<Route.Settings>() == true
    fun openVault(search: Boolean = false, detail: String? = null) {
        selectedDetailId = detail
        vaultVm.reset()
        searchRequested = search
        if (!onVault) navController.navigate(Route.Vault) { popUpTo<Route.Home>() }
    }
    LaunchedEffect(onTriage, triageState.completedSession) {
        if (!onTriage && triageState.completedSession) triageVm.resetSessionCounters()
    }
    val isTopTab = onHome || onTriage || onVault
    // Settings is a top-level tab, so the
    // floating navbar stays visible (with Settings selected) on that screen too.
    val showNavBar = isTopTab || onSettings
    androidx.compose.runtime.SideEffect {
        container.adController.allowAppOpen = (onHome || onVault) &&
            !showReminderOffer && !pickingMedia && !showImportSheet && activeRewardDialog == null &&
            selectedDetailId == null && !searchRequested && !vaultSearchFocused &&
            vaultState.query.isBlank() && vaultState.category == null && consent.allowed
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp && maxHeight >= 360.dp
        val twoPane = isWide && maxWidth >= 760.dp && maxHeight >= 480.dp
        // safeDrawing includes the IME. Keep the controls out of the keyboard
        // animation, while the page continues to resize for editable content.
        val typing = WindowInsets.isImeVisible || WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val showTabs = showNavBar && !typing
        val margin = KeepByThemeTokens.pageMargin

        val bannerAllowed = consent.allowed && sdkReady && !typing && !pickingMedia &&
            !showReminderOffer && !showImportSheet && activeRewardDialog == null

        // Insights has no floating controls. Its wide layout constrains the slot to the summary pane.
        fun bannerFor(placement: String, visible: Boolean, floatingControls: Boolean): (@Composable () -> Unit)? {
            val clearance = if (floatingControls && !isWide) 138.dp else 0.dp
            val gutter = if (floatingControls && isWide) margin + 128.dp else 0.dp
            if (!bannerAllowed || !visible || maxHeight < clearance + 216.dp) return null
            return {
                AdaptiveBannerSlot(
                    adUnitId = BuildConfig.AD_UNIT_BANNER,
                    placement = placement,
                    canRequestAds = bannerAllowed,
                    controlClearance = clearance,
                    modifier = Modifier.padding(horizontal = gutter),
                )
            }
        }

        val bottomInset = if (typing) 0.dp else screenEdges().calculateBottomPadding()
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).union(WindowInsets.ime),
            // Lift snackbar above the overlay pill (compact) so it isn't covered by it.
            snackbarHost = {
                Box(modifier = Modifier.padding(bottom = bottomInset + if (!isWide && showTabs) 96.dp else 0.dp)) {
                    SnackbarHost(snackbarHostState)
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
                    NavHost(
                        navController = navController,
                        startDestination = Route.Home,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None },
                        predictivePopEnterTransition = { _ -> EnterTransition.None },
                        predictivePopExitTransition = { _ -> ExitTransition.None },
                    ) {
                        page<Route.Home> {
                            val agenda by homeVm.agenda.collectAsStateWithLifecycle()
                            HomeScreen(
                                agenda = agenda,
                                cleanupCount = triageState.queue.size,
                                sideTabs = isWide,
                                onStart = { navController.navigate(Route.QuickAdd(category = it.name)) },
                                onSearch = { openVault(search = true) },
                                onInsights = { navController.navigate(Route.Insights) },
                                onCalendar = { navController.navigate(Route.Calendar) },
                                onVault = { openVault() },
                                onCleanup = { navController.navigate(Route.Triage) },
                                onOpen = { id ->
                                    if (twoPane) openVault(detail = id)
                                    else navController.navigate(Route.Detail(id))
                                },
                                onLaunchTitle = launch.onTitlePositioned,
                                banner = bannerFor("Home · banner", onHome, floatingControls = true),
                            )
                        }

                        page<Route.Vault> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                VaultScreen(
                                    state = vaultState,
                                    searchRequested = searchRequested,
                                    sideTabs = isWide,
                                    onSearchFocused = { searchRequested = false },
                                    searchFocused = vaultSearchFocused,
                                    onFocusChange = { vaultSearchFocused = it },
                                    selectedCaptureId = if (twoPane) selectedDetailId else null,
                                    onQueryChanged = { selectedDetailId = null; vaultVm.search(it) },
                                    onSelectCategory = { selectedDetailId = null; vaultVm.filter(it) },
                                    onCaptureClick = { id ->
                                        selectedDetailId = id
                                        if (!twoPane) navController.navigate(Route.Detail(id))
                                    },
                                    adBanner = bannerFor("Vault · banner", onVault, floatingControls = true),
                                    modifier = Modifier.weight(1f),
                                )
                                if (twoPane && selectedDetailId != null && vaultState.items.any { it.id == selectedDetailId }) {
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    CaptureDetailPane(
                                        captureId = selectedDetailId,
                                        container = container,
                                        context = context,
                                        onRequestPdfReward = { onUnlocked ->
                                            requestRewarded(RewardPlacement.CLAIM_PDF_EXPORT, onUnlocked)
                                        },
                                        onSharePdf = ::sharePdfFile,
                                        onCleared = { selectedDetailId = null },
                                        snackbarHostState = snackbarHostState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                }
                            }
                        }

                        page<Route.Triage> {
                            var skippedInterstitial by rememberSaveable { mutableStateOf(false) }
                            TriageScreen(
                                resultsBanner = bannerFor("Cleanup results · banner", onTriage && skippedInterstitial, floatingControls = true),
                                sideTabs = isWide,
                                state = triageState,
                                onSwipeAction = { entity, dir ->
                                    skippedInterstitial = false
                                    triageVm.act(entity, dir) {
                                        if (activity != null) {
                                            container.adController.tryShowInterstitial(activity) {
                                                skippedInterstitial = true
                                            }
                                        }
                                    }
                                },
                                onRestoreStreakClick = {
                                    requestRewarded(RewardPlacement.STREAK_RECOVERY) {
                                        triageVm.restoreStreak()
                                    }
                                },
                                // Keep swipe controls clear of the overlay pill (compact).
                                modifier = if (!isWide) Modifier.padding(bottom = 96.dp) else Modifier,
                            )
                        }

                        page<Route.Insights> {
                            val agenda by homeVm.agenda.collectAsStateWithLifecycle()
                            com.arsh.keepby.ui.home.InsightsScreen(
                                agenda, container.repository,
                                banner = bannerFor("Insights · banner", onInsights, floatingControls = false),
                                onBack = { navController.popBackStack() },
                                onOpen = { navController.navigate(Route.Detail(it)) },
                            )
                        }

                        page<Route.Calendar> {
                            val agenda by homeVm.agenda.collectAsStateWithLifecycle()
                            com.arsh.keepby.ui.home.CalendarScreen(
                                agenda = agenda,
                                onBack = { navController.popBackStack() },
                                onOpen = { navController.navigate(Route.Detail(it)) },
                                onAdd = { navController.navigate(Route.QuickAdd(it.toEpochDay())) },
                            )
                        }

                        page<Route.QuickAdd> { entry ->
                            val vm: QuickAddViewModel = viewModel(factory = simpleFactory {
                                QuickAddViewModel(container.repository, container.clock)
                            })
                            val result by vm.result.collectAsStateWithLifecycle()
                            LaunchedEffect(result) {
                                if (result == SaveState.Saved) {
                                    vaultVm.reset()
                                    selectedDetailId = null
                                    navController.popBackStack()
                                    afterSave()
                                }
                            }
                            val args = entry.toRoute<Route.QuickAdd>()
                            val category = CaptureCategory.entries.find { it.name == args.category } ?: CaptureCategory.RETURN_REFUND
                            QuickAddScreen(result, vm::save, args.day, category) { navController.popBackStack() }
                        }

                        page<Route.CaptureReview> {
                            CaptureReviewScreen(
                                state = captureState,
                                onUpdateDraft = captureVm::updateDraft,
                                onOptionsChanged = captureVm::updateOptions,
                                onDiscardDraft = captureVm::discardDraft,
                                onSaveAll = {
                                    captureVm.saveAll {
                                        afterSave()
                                        navController.navigate(Route.Home) {
                                            popUpTo<Route.Home> { inclusive = true }
                                        }
                                    }
                                },
                                onCancelAll = {
                                    captureVm.clearAllDrafts { navController.popBackStack() }
                                },
                                onPickMore = { showImportSheet = true },
                            )
                        }

                        page<Route.Detail> { entry ->
                            val route = entry.toRoute<Route.Detail>()
                            CaptureDetailPane(
                                captureId = route.captureId,
                                container = container,
                                context = context,
                                onRequestPdfReward = { requestRewarded(RewardPlacement.CLAIM_PDF_EXPORT, it) },
                                onSharePdf = ::sharePdfFile,
                                onCleared = {
                                    selectedDetailId = null
                                    navController.popBackStack()
                                },
                                snackbarHostState = snackbarHostState,
                                showBackButton = true,
                            )
                        }

                        page<Route.Settings> {
                            SettingsScreen(
                                automationControls = { com.arsh.keepby.ui.settings.AutomationControls(container.automation) },
                                onAppLock = onAppLock,
                                backupControls = { com.arsh.keepby.ui.settings.BackupControls(transfer) },
                                notificationHelper = container.notificationHelper,
                                onNotificationsRestored = container.alertScheduler::triggerImmediateSweep,
                                state = settingsState,
                                isPrivacyOptionsRequired = consent.privacyRequired,
                                onSetThemeMode = settingsVm::setThemeMode,
                                onSetReturnDays = settingsVm::setDefaultReturnDays,
                                onSetWarrantyMonths = settingsVm::setDefaultWarrantyMonths,
                                onReminderOptions = settingsVm::setReminderOptions,
                                onSetDigestEnabled = settingsVm::setDigestEnabled,
                                onSetDigestTime = settingsVm::setDigestTime,
                                onRequestAddCustomRule = { name, days, months ->
                                    scope.launch {
                                        if (settingsVm.needsRewardForNewCustomRule()) {
                                            pendingRule = PendingCustomRule(name, days, months)
                                            requestRewarded(RewardPlacement.CUSTOM_RETAILER_RULE) {
                                                settingsVm.grantExtraCustomRuleSlot()
                                                pendingRule?.let { r ->
                                                    settingsVm.addCustomRule(r.name, r.returnDays, r.warrantyMonths)
                                                }
                                                pendingRule = null
                                            }
                                        } else {
                                            settingsVm.addCustomRule(name, days, months)
                                        }
                                    }
                                },
                                onDeleteRule = settingsVm::deleteRule,
                                onSyncRules = settingsVm::syncRetailerRules,
                                onOpenPrivacyOptions = {
                                    if (activity != null) {
                                        container.consentManager.showPrivacyOptionsForm(activity) {
                                            container.adController.initializeSdkIfNeeded(activity)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                SystemBarFades(Modifier.matchParentSize())

                val showAdd = onHome || (onVault && vaultState.query.isBlank() && (!twoPane || selectedDetailId == null))
                if (showAdd && showTabs) {
                    AddButton(
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .padding(end = if (isWide) margin + 64.dp else margin,
                                bottom = bottomInset + if (isWide) margin else 70.dp),
                        onClick = { showImportSheet = true },
                    )
                }
                if (showTabs) {
                    val index = when {
                        onHome -> 0
                        onTriage -> 1
                        onVault -> 2
                        else -> 3
                    }
                    if (isWide) {
                        FloatingSearch(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = margin, bottom = bottomInset + margin),
                            onClick = { openVault(search = true) },
                        )
                    }
                    FloatingTabs(
                        selected = index,
                        vertical = isWide,
                        hazeState = hazeState,
                        modifier = if (isWide) {
                            Modifier.align(Alignment.BottomEnd)
                                .padding(end = margin, bottom = bottomInset + margin + 64.dp)
                        } else {
                            Modifier.align(Alignment.BottomCenter).padding(start = margin, end = margin, bottom = bottomInset + 2.dp)
                        },
                        onSelect = { tab ->
                            selectedDetailId = null
                            when (tab) {
                                0 -> navController.navigate(Route.Home) { popUpTo<Route.Home> { inclusive = true } }
                                1 -> navController.navigate(Route.Triage) { popUpTo<Route.Home>() }
                                2 -> openVault()
                                3 -> navController.navigate(Route.Settings) { popUpTo<Route.Home>() }
                            }
                        },
                    )
                }
            }
        }
    }

    launch.Overlay()

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.cd_scan_import),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
                )
                if (isTopTab) {
                    ImportOption(stringResource(R.string.quick_add), stringResource(R.string.enter_manually), KeepByIcons.Add) {
                        showImportSheet = false
                        navController.navigate(Route.QuickAdd())
                    }
                }
                ImportOption(stringResource(R.string.scan_receipt), stringResource(R.string.use_camera), KeepByIcons.DocumentScan) {
                    launchScannerOrFallback()
                }
                ImportOption(stringResource(R.string.photos), stringResource(R.string.pick_images), KeepByIcons.PhotoLibrary) {
                    showImportSheet = false
                    pickingMedia = true
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                ImportOption(stringResource(R.string.import_pdf), stringResource(R.string.read_pages), KeepByIcons.PdfFile) {
                    showImportSheet = false
                    pickingMedia = true
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                }
            }
        }
    }
}

@Composable
private fun CaptureDetailPane(
    captureId: String?,
    container: AppContainer,
    context: Context,
    onRequestPdfReward: (() -> Unit) -> Unit,
    onSharePdf: (File) -> Unit,
    onCleared: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    if (captureId == null) {
        EmptyStateView(
            title = "Select a capture",
            modifier = modifier,
        )
        return
    }
    val detailVm: DetailViewModel = viewModel(
        key = "pane_$captureId",
        factory = simpleFactory {
            DetailViewModel(
                captureId = captureId,
                repository = container.repository,
                pdfClaimGenerator = container.pdfClaimGenerator,
                mediaStore = container.mediaStore,
                clock = container.clock,
            )
        },
    )
    val state by detailVm.uiState.collectAsStateWithLifecycle()
    var preview by remember(captureId) { mutableStateOf<File?>(null) }
    preview?.let { file ->
        com.arsh.keepby.ui.detail.ClaimPreview(file, close = { preview = null }) {
            preview = null
            onSharePdf(file)
        }
    }
    val savedMessage = stringResource(R.string.saved)
    DetailScreen(
        state = state,
        showBackButton = showBackButton,
        onBack = onCleared,
        onSaveChanges = { updated ->
            detailVm.saveChanges(updated) { scope.launch { snackbarHostState.showSnackbar(savedMessage) } }
        },
        onPromoteWarranty = {
            detailVm.promoteToWarranty()
            scope.launch { snackbarHostState.showSnackbar("Moved to warranties") }
        },
        onAddToCalendar = { entity ->
            val start = entity.eventStartEpochMs ?: entity.expiryEpochMs ?: container.clock.nowEpochMs()
            val ok = container.calendarLauncher.launchInsertEvent(
                context = context,
                title = entity.title,
                startEpochMs = start,
                description = buildList {
                    entity.vendor?.let { add("Vendor: $it") }
                    entity.codeValue?.let { add("Code/PNR: $it") }
                    entity.orderId?.let { add("Order: $it") }
                }.joinToString("\n").ifBlank { null },
            )
            if (ok) detailVm.markCalendarExported()
            else scope.launch { snackbarHostState.showSnackbar("No calendar app found.") }
        },
        onCopyCode = { code ->
            val cm = context.getSystemService(ClipboardManager::class.java)
            val clip = ClipData.newPlainText("KeepBy code", code)
            if (Build.VERSION.SDK_INT >= 33) {
                clip.description.extras = android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            cm?.setPrimaryClip(clip)
            if (Build.VERSION.SDK_INT < 33) scope.launch { snackbarHostState.showSnackbar("Code copied") }
        },
        onOpenUrl = { url ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                .onFailure { scope.launch { snackbarHostState.showSnackbar("Unable to open link.") } }
        },
        onExportPdfClick = {
            onRequestPdfReward {
                detailVm.exportClaimPdf(
                    onReady = { preview = it },
                    onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } },
                )
            }
        },
        onDeleteConfirm = {
            detailVm.deleteCapture { freed ->
                scope.launch { snackbarHostState.showSnackbar(if (freed == 0L) "Deleted" else "Freed ${Formatters.formatBytes(freed)}") }
                onCleared()
            }
        },
        modifier = modifier,
    )
}

private inline fun <reified T : ViewModel> simpleFactory(crossinline create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
    }

@Composable
internal fun ReminderOffer(onEnable: () -> Unit, onDismiss: () -> Unit) {
    KeepByDialog(
        onDismissRequest = onDismiss,
        title = { Text("Get deadline reminders?") },
        text = { Text("Get deadline alerts and a daily summary when needed.") },
        confirmButton = { DialogAction(onClick = onEnable) { Text("Continue") } },
        dismissButton = { DialogAction(onClick = onDismiss) { Text("Not now") } },
    )
}

@Composable
internal fun AddButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val feedback = LocalHapticFeedback.current
    FloatingActionButton(
        onClick = {
            feedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Icon(KeepByIcons.Add, stringResource(R.string.cd_scan_import))
    }
}

// Animate only the incoming content. Never transform the outgoing page during a gesture.
private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.page(
    crossinline content: @Composable (androidx.navigation.NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val opacity = remember(entry) { Animatable(.92f) }
            LaunchedEffect(entry) { opacity.animateTo(1f, tween(120)) }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value }) { content(entry) }
        }
    }
}
