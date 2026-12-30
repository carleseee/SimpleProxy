package com.carlese.simpleproxy.app

import android.Manifest

import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.carlese.simpleproxy.app.data.AppUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlese.simpleproxy.app.data.UpdateCheckScheduler
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.carlese.simpleproxy.app.data.ProxyProfile
import com.carlese.simpleproxy.app.ui.*
import com.carlese.simpleproxy.app.ui.theme.SimpleProxyTheme
import com.carlese.simpleproxy.app.vpn.openVpnSettings
import com.carlese.simpleproxy.app.vpn.readAlwaysOnVpn
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlin.math.roundToInt

private data class PendingProfileUndo(val profile: ProxyProfile, val wasActive: Boolean)

class MainActivity : AppCompatActivity() {
    private val openUpdatesFromNotif = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(AppUpdateManager.EXTRA_OPEN_UPDATES, false)) {
            openUpdatesFromNotif.value = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openUpdatesFromNotif.value = intent?.getBooleanExtra(AppUpdateManager.EXTRA_OPEN_UPDATES, false) == true
        lifecycleScope.launch(Dispatchers.IO) {
            AppUpdateManager.cleanupPendingUpdateIfRequested(applicationContext)
        }
        setContent {
            val vm: SimpleProxyViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val profiles by vm.profiles.collectAsStateWithLifecycle()
            val isRunning by vm.isVpnRunning.collectAsStateWithLifecycle()
            val isConnecting by vm.isVpnConnecting.collectAsStateWithLifecycle()
            val connectedProfileId by vm.connectedProfileId.collectAsStateWithLifecycle()
            val vmVpnError by vm.vpnError.collectAsStateWithLifecycle()
            val accountState by vm.accountState.collectAsStateWithLifecycle()
            val strings = remember(settings.language) { stringsFor(settings.language) }
            val lifecycleOwner = LocalLifecycleOwner.current
            val availableUpdate by AppUpdateManager.availableRelease.collectAsStateWithLifecycle()
            var askedUpdatePermission by remember { mutableStateOf(false) }

            LaunchedEffect(settings.dnsOption, settings.excludedApps.size, settings.themeMode) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                        FirebaseCrashlytics.getInstance().apply {
                            setCustomKey("is_tv", isTv)
                            setCustomKey("dns_mode", settings.dnsOption.name)
                            setCustomKey("excluded_apps", settings.excludedApps.size)
                            setCustomKey("theme_mode", settings.themeMode.name)
                        }
                    }
                }
            }

            val pagerState = rememberPagerState(initialPage = TAB_HOME) { 3 }
            val tabScope = rememberCoroutineScope()
            val currentTab = pagerState.currentPage
            // Nearest page: updates the dock highlight while swiping, like Simple List.
            val visibleTab by remember(pagerState) {
                derivedStateOf {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .roundToInt()
                        .coerceIn(TAB_HOME, TAB_SETTINGS)
                }
            }
            val windowSize = LocalWindowInfo.current.containerSize
            val density = LocalDensity.current
            val isWideOrTv = with(density) { windowSize.width.toDp() } >= 720.dp
            var contentFocusToken by remember { mutableIntStateOf(0) }
            val railHomeFocus = remember { FocusRequester() }
            val railDiagnosticsFocus = remember { FocusRequester() }
            val railSettingsFocus = remember { FocusRequester() }
            var focusedRailTab by remember { mutableIntStateOf(-1) }
            fun selectedRailFocusRequester(): FocusRequester = when (visibleTab) {
                TAB_DIAGNOSTICS -> railDiagnosticsFocus
                TAB_SETTINGS -> railSettingsFocus
                else -> railHomeFocus
            }
            fun selectTab(tab: Int, focusContent: Boolean = false) {
                tabScope.launch {
                    // Instant page switch on TV/wide: feels snappier on low-power devices.
                    if (isWideOrTv) pagerState.scrollToPage(tab) else pagerState.animateScrollToPage(tab)
                    // Move focus only after the destination page is actually displayed.
                    if (focusContent) contentFocusToken++
                }
            }
            val pendingOpenUpdates by openUpdatesFromNotif

            LaunchedEffect(pendingOpenUpdates) {
                if (pendingOpenUpdates) {
                    selectTab(TAB_SETTINGS)
                }
            }

            LaunchedEffect(settings.autoCheckUpdates) {
                withContext(Dispatchers.IO) {
                    UpdateCheckScheduler.sync(applicationContext, settings.autoCheckUpdates)
                }
            }

            // Check on every return to the foreground, not only on cold start. The
            // manager itself throttles to one network call every 6 hours.
            LaunchedEffect(settings.autoCheckUpdates, strings.updateAvailableTitle) {
                if (!settings.autoCheckUpdates) return@LaunchedEffect
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    AppUpdateManager.checkAndNotifyIfAvailable(
                        context = applicationContext,
                        title = strings.updateAvailableTitle,
                        channelName = strings.updateNotificationChannel,
                    )
                }
            }

            val updatePermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        AppUpdateManager.checkAndNotifyIfAvailable(
                            context = applicationContext,
                            title = strings.updateAvailableTitle,
                            channelName = strings.updateNotificationChannel,
                            force = true
                        )
                    }
                }
            }

            LaunchedEffect(availableUpdate, settings.autoCheckUpdates) {
                if (
                    availableUpdate != null &&
                    settings.autoCheckUpdates &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !askedUpdatePermission &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    askedUpdatePermission = true
                    updatePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            var showEditor by remember { mutableStateOf(false) }
            var showAccountDialog by remember { mutableStateOf(false) }
            var editingProfile by remember { mutableStateOf<ProxyProfile?>(null) }
            var localError by remember { mutableStateOf<String?>(null) }
            var askedNotificationsThisSession by remember { mutableStateOf(false) }
            var showAlwaysOnStopDialog by remember { mutableStateOf(false) }
            var pendingUndo by remember { mutableStateOf<PendingProfileUndo?>(null) }
            val undoSnackbarHostState = remember { SnackbarHostState() }

            val legacySignInLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult(),
            ) { result ->
                if (result.resultCode != RESULT_CANCELED) {
                    vm.completeLegacyGoogleSignIn(result.data)
                }
            }

            val classicSignInLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                if (result.resultCode == RESULT_OK) {
                    vm.completeClassicGoogleSignIn(result.data)
                }
            }

            val driveConsentLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult(),
            ) { result ->
                if ((result.resultCode == RESULT_OK) && (result.data != null)) {
                    vm.completeDriveConsent(result.data)
                } else {
                    vm.onDriveConsentCancelled()
                }
            }

            LaunchedEffect(accountState.pendingDriveConsent) {
                val pending = accountState.pendingDriveConsent ?: return@LaunchedEffect
                vm.consumePendingDriveConsent()
                runCatching {
                    driveConsentLauncher.launch(
                        IntentSenderRequest.Builder(pending.intentSender).build(),
                    )
                }.onFailure { err ->
                    vm.reportSyncError(err.localizedMessage ?: "Google Drive consent error")
                }
            }

            val vpnPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                if (result.resultCode == RESULT_OK) {
                    vm.startVpn()
                } else {
                    localError = strings.vpnPermissionRequired
                }
            }

            fun launchVpnWithSystemConsent() {
                val prepareIntent = VpnService.prepare(this@MainActivity)
                if (prepareIntent != null) {
                    vpnPermissionLauncher.launch(prepareIntent)
                } else {
                    vm.startVpn()
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                launchVpnWithSystemConsent()
            }

            fun handleToggleVpn() {
                if (isRunning || isConnecting) {
                    // With Always-on VPN Android owns the tunnel: disconnecting from the app
                    // can leave the device without connectivity (lockdown) until the VPN is back.
                    if (readAlwaysOnVpn(this@MainActivity).isThisApp(this@MainActivity)) {
                        showAlwaysOnStopDialog = true
                    } else {
                        vm.stopVpn()
                    }
                    return
                }
                if (settings.activeProfileId == null) {
                    localError = strings.vpnNoActiveProfile
                    return
                }
                if (
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) &&
                    settings.persistentNotification &&
                    (!askedNotificationsThisSession) &&
                    (ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED)
                ) {
                    askedNotificationsThisSession = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchVpnWithSystemConsent()
                }
            }

            fun requestDeleteProfile(profile: ProxyProfile) {
                val wasActive = settings.activeProfileId == profile.id
                pendingUndo = PendingProfileUndo(profile, wasActive)
                vm.deleteProfile(profile.id)
            }

            BackHandler(enabled = currentTab != TAB_HOME) {
                selectTab(TAB_HOME)
            }

            SimpleProxyTheme(
                themeMode = settings.themeMode,
                accentColor = settings.accentColor,
                amoledPureBlack = settings.amoledPureBlack
            ) {
                val googleInitial = remember(accountState.email, accountState.displayName) {
                    (
                        accountState.email?.trim()?.takeIf { it.isNotEmpty() }
                            ?: accountState.displayName?.trim()?.takeIf { it.isNotEmpty() }
                            ?: "G"
                        ).first().uppercase()
                }
                val dockExtraBottom = if (isWideOrTv) 0.dp else 96.dp
                val isTvDevice = remember {
                    packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                }
                val fabFocusRequester = remember { FocusRequester() }
                LaunchedEffect(isWideOrTv, isTvDevice, profiles.isEmpty(), visibleTab) {
                    if (!isWideOrTv || !isTvDevice || visibleTab != TAB_HOME) return@LaunchedEffect
                    if (profiles.isEmpty()) {
                        // Retry until the FAB is attached, then stop.
                        repeat(12) {
                            delay(120)
                            if (runCatching { fabFocusRequester.requestFocus() }.isSuccess) {
                                return@LaunchedEffect
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWideOrTv) {
                            TvNavRail(
                                selectedTab = visibleTab,
                                strings = strings,
                                onSelectTab = { tab ->
                                    selectTab(tab, focusContent = tab != TAB_HOME)
                                },
                                homeFocusRequester = railHomeFocus,
                                diagnosticsFocusRequester = railDiagnosticsFocus,
                                settingsFocusRequester = railSettingsFocus,
                                onRailItemFocused = { focusedRailTab = it }
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            )
                        }
                        val focusManager = LocalFocusManager.current
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                        focusedRailTab = -1
                                        val moved = focusManager.moveFocus(FocusDirection.Left)
                                        val landedRailTab = focusedRailTab
                                        if (landedRailTab >= 0 && landedRailTab != visibleTab) {
                                            // Never jump to a different rail item by geometry: land on the
                                            // item for the tab that is currently open.
                                            selectedRailFocusRequester().requestFocus()
                                        } else if (!moved) {
                                            selectedRailFocusRequester().requestFocus()
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                userScrollEnabled = !isTvDevice
                            ) { tab ->
                        when (tab) {
                            TAB_SETTINGS -> {
                                OptionsScreen(
                                    settings = settings,
                                    accountState = accountState,
                                    strings = strings,
                                    onSignInGoogle = {
                                        vm.signInWithGoogle(
                                            activity = this@MainActivity,
                                            onNeedLegacyIntent = { intentSender ->
                                                runCatching {
                                                    legacySignInLauncher.launch(
                                                        IntentSenderRequest.Builder(intentSender).build(),
                                                    )
                                                }.onFailure { err ->
                                                    vm.reportSyncError(
                                                        err.localizedMessage ?: "Google Sign-In failed",
                                                    )
                                                }
                                            },
                                            onNeedClassicIntent = { intent ->
                                                runCatching {
                                                    classicSignInLauncher.launch(intent)
                                                }.onFailure { err ->
                                                    vm.reportSyncError(
                                                        err.localizedMessage ?: "Google Sign-In failed",
                                                    )
                                                }
                                            },
                                        )
                                    },
                                    onSyncNow = vm::syncNow,
                                    onSignOutGoogle = vm::signOutGoogle,
                                    onDismissAccountError = vm::clearAccountError,
                                    onUpdateSettings = vm::updateSettings,
                                    onBack = { selectTab(TAB_HOME) },
                                    openUpdatesOnLaunch = pendingOpenUpdates,
                                    onConsumeOpenUpdates = { openUpdatesFromNotif.value = false },
                                    showBackButton = false,
                                    extraBottomPadding = dockExtraBottom,
                                    focusTrigger = if (visibleTab == TAB_SETTINGS) contentFocusToken else 0,
                                )
                            }
                            TAB_DIAGNOSTICS -> {
                                DiagnosticsScreen(
                                    settings = settings,
                                    strings = strings,
                                    onBack = { selectTab(TAB_HOME) },
                                    showBackButton = false,
                                    extraBottomPadding = dockExtraBottom,
                                    focusTrigger = if (visibleTab == TAB_DIAGNOSTICS) contentFocusToken else 0
                                )
                            }
                            else -> {
                                MainScreen(
                                    profiles = profiles,
                                    activeProfileId = settings.activeProfileId,
                                    connectedProfileId = connectedProfileId,
                                    isVpnRunning = isRunning,
                                    isVpnConnecting = isConnecting,
                                    vpnError = localError ?: vmVpnError,
                                    isGoogleConnected = accountState.uid != null,
                                    googlePhotoUrl = accountState.photoUrl,
                                    googleInitial = googleInitial,
                                    strings = strings,
                                    onToggleVpn = ::handleToggleVpn,
                                    onDismissVpnError = {
                                        localError = null
                                        vm.clearVpnError()
                                    },
                                    onSelectProfile = vm::selectProfile,
                                    onEditProfile = { profile ->
                                        editingProfile = profile
                                        showEditor = true
                                    },
                                    onAddProfileClick = {
                                        editingProfile = null
                                        showEditor = true
                                    },
                                    onGoogleAccountClick = { showAccountDialog = true },
                                    onOpenOptions = { selectTab(TAB_SETTINGS) },
                                    onOpenDiagnostics = { selectTab(TAB_DIAGNOSTICS) },
                                    onDeleteProfile = { profile -> requestDeleteProfile(profile) },
                                    onReorderProfiles = vm::reorderProfiles,
                                    onToggleFavorite = vm::toggleFavorite
                                )
                            }
                        }
                            }
                            if (isWideOrTv && visibleTab == TAB_HOME) {
                                AddFabButton(
                                    onClick = {
                                        editingProfile = null
                                        showEditor = true
                                    },
                                    contentDescription = strings.addProxy,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 40.dp, bottom = 34.dp)
                                        .focusRequester(fabFocusRequester),
                                    size = 64.dp,
                                    iconSize = 32.dp,
                                    shadowElevation = 8.dp
                                )
                            }
                        }
                    }
                    if (!isWideOrTv) {
                        SimpleProxyBottomDock(
                            selectedTab = visibleTab,
                            strings = strings,
                            onSelectTab = { selectTab(it) },
                            onAdd = {
                                editingProfile = null
                                showEditor = true
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 14.dp, bottom = 14.dp)
                        )
                    }
                    SnackbarHost(
                        hostState = undoSnackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 12.dp,
                                end = 12.dp,
                                bottom = if (isWideOrTv) 24.dp else 92.dp
                            )
                    )
                }

                LaunchedEffect(pendingUndo) {
                    val pending = pendingUndo ?: return@LaunchedEffect
                    val result = undoSnackbarHostState.showSnackbar(
                        message = strings.profileDeleted + ": " + pending.profile.name,
                        actionLabel = strings.undo,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        vm.restoreProfile(pending.profile, pending.wasActive)
                    }
                    if (pendingUndo == pending) pendingUndo = null
                }

                if (showAccountDialog && (accountState.uid != null)) {
                    GoogleAccountDialog(
                        accountState = accountState,
                        lastSyncTime = settings.lastSyncTime,
                        strings = strings,
                        onSyncNow = vm::syncNow,
                        onSignOut = {
                            vm.signOutGoogle()
                            showAccountDialog = false
                        },
                        onDismiss = { showAccountDialog = false }
                    )
                }

                if (showAlwaysOnStopDialog) {
                    val lockdown = readAlwaysOnVpn(this@MainActivity).lockdown
                    AlertDialog(
                        onDismissRequest = { showAlwaysOnStopDialog = false },
                        title = { Text(strings.alwaysOnDialogTitle) },
                        text = {
                            Text(
                                if (lockdown) {
                                    strings.alwaysOnDialogBodyLockdown
                                } else {
                                    strings.alwaysOnDialogBody
                                }
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showAlwaysOnStopDialog = false
                                openVpnSettings(this@MainActivity)
                            }) {
                                Text(strings.openSettings)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showAlwaysOnStopDialog = false
                                vm.stopVpn()
                            }) {
                                Text(strings.disconnectAnyway)
                            }
                        }
                    )
                }

                if (showEditor) {
                    ProxyEditorDialog(
                        initialProfile = editingProfile,
                        strings = strings,
                        onDismiss = { showEditor = false },
                        onSave = vm::saveProfile,
                        onDelete = { id ->
                            val profile = profiles.find { it.id == id }
                            if (profile != null) {
                                requestDeleteProfile(profile)
                            } else {
                                vm.deleteProfile(id)
                            }
                        }
                    )
                }
            }
        }
    }
}
