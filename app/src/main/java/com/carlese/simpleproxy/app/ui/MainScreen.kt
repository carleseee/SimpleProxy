package com.carlese.simpleproxy.app.ui

import android.app.UiModeManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.carlese.simpleproxy.app.data.ProxyProfile
import com.carlese.simpleproxy.app.data.ProxyProtocol
import com.carlese.simpleproxy.app.ui.theme.tvFocusRing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    profiles: List<ProxyProfile>,
    activeProfileId: String?,
    connectedProfileId: String?,
    isVpnRunning: Boolean,
    isVpnConnecting: Boolean,
    vpnError: String?,
    isGoogleConnected: Boolean,
    googlePhotoUrl: String?,
    googleInitial: String,
    strings: AppStrings,
    onToggleVpn: () -> Unit,
    onDismissVpnError: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onEditProfile: (ProxyProfile) -> Unit,
    onAddProfileClick: () -> Unit,
    onGoogleAccountClick: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onDeleteProfile: (ProxyProfile) -> Unit,
    onReorderProfiles: (List<ProxyProfile>) -> Unit,
    onToggleFavorite: (ProxyProfile) -> Unit
) {
    val context = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val isWideOrTv = with(density) { windowSize.width.toDp() } >= 720.dp
    val isTvDevice = remember(context) {
        val uiModeManager = context.getSystemService(UiModeManager::class.java)
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    val activeProfile = remember(profiles, activeProfileId, connectedProfileId, isVpnRunning, isVpnConnecting) {
        val selectedProfile = profiles.find { it.id == activeProfileId }
        val connectedProfile = profiles.find { it.id == connectedProfileId }
        if (isVpnRunning || isVpnConnecting) connectedProfile ?: selectedProfile else selectedProfile
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var actionsTarget by remember { mutableStateOf<ProxyProfile?>(null) }
    val powerButtonFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isTvDevice, isWideOrTv, activeProfile?.id) {
        if (!isTvDevice || !isWideOrTv) return@LaunchedEffect
        if (activeProfile != null) {
            // Retry until the button is attached and focusable on the page.
            repeat(12) {
                delay(100)
                if (runCatching { powerButtonFocusRequester.requestFocus() }.isSuccess) {
                    return@LaunchedEffect
                }
            }
        }
    }

    LaunchedEffect(vpnError) {
        if (!vpnError.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = vpnError,
                duration = SnackbarDuration.Long
            )
            onDismissVpnError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (isWideOrTv) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 20.dp)
            ) {
                TopBar(
                    isGoogleConnected = isGoogleConnected,
                    googlePhotoUrl = googlePhotoUrl,
                    googleInitial = googleInitial,
                    strings = strings,
                    onGoogleAccountClick = onGoogleAccountClick,
                    showLogo = false
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        VpnHero(
                            isRunning = isVpnRunning,
                            isConnecting = isVpnConnecting,
                            activeProfile = activeProfile,
                            strings = strings,
                            focusRequester = powerButtonFocusRequester,
                            onToggle = onToggleVpn
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            text = strings.profilesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                        )
                        ProfilesList(
                            profiles = profiles,
                            activeProfileId = activeProfileId,
                            isTvDevice = isTvDevice,
                            strings = strings,
                            onSelectProfile = onSelectProfile,
                            onEditProfile = onEditProfile,
                            onDeleteProfile = onDeleteProfile,
                            onReorderProfiles = onReorderProfiles,
                            onToggleFavorite = onToggleFavorite,
                            onOpenActions = { actionsTarget = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
            ) {
                TopBar(
                    isGoogleConnected = isGoogleConnected,
                    googlePhotoUrl = googlePhotoUrl,
                    googleInitial = googleInitial,
                    strings = strings,
                    onGoogleAccountClick = onGoogleAccountClick
                )
                Spacer(Modifier.height(8.dp))
                VpnHero(
                    isRunning = isVpnRunning,
                    isConnecting = isVpnConnecting,
                    activeProfile = activeProfile,
                    strings = strings,
                    focusRequester = powerButtonFocusRequester,
                    onToggle = onToggleVpn
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = strings.profilesTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 2.dp, bottom = 10.dp)
                )
                ProfilesList(
                    profiles = profiles,
                    activeProfileId = activeProfileId,
                    isTvDevice = isTvDevice,
                    strings = strings,
                    onSelectProfile = onSelectProfile,
                    onEditProfile = onEditProfile,
                    onDeleteProfile = onDeleteProfile,
                    onReorderProfiles = onReorderProfiles,
                    onToggleFavorite = onToggleFavorite,
                    onOpenActions = { actionsTarget = it },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val actionProfile = actionsTarget
    if (actionProfile != null) {
        ContextActionsSheet(
            title = actionProfile.name,
            subtitle = actionProfile.protocol.name + " · " + actionProfile.host + ":" + actionProfile.port,
            actions = listOf(
                ContextAction(
                    icon = Icons.Rounded.Edit,
                    label = strings.edit
                ) { onEditProfile(actionProfile) },
                ContextAction(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.delete,
                    destructive = true
                ) { onDeleteProfile(actionProfile) }
            ),
            onDismiss = { actionsTarget = null }
        )
    }
}

@Composable
private fun TopBar(
    isGoogleConnected: Boolean,
    googlePhotoUrl: String?,
    googleInitial: String,
    strings: AppStrings,
    onGoogleAccountClick: () -> Unit,
    showLogo: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLogo) {
            SimpleProxyBrandMark(size = 34.dp, shape = RoundedCornerShape(11.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = "Simple Proxy",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.weight(1f))
        if (isGoogleConnected) {
            Surface(
                onClick = onGoogleAccountClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(36.dp)
                    .tvFocusRing(CircleShape)
            ) {
                if (!googlePhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = googlePhotoUrl,
                        contentDescription = strings.googleAccount,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = googleInitial,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VpnHero(
    isRunning: Boolean,
    isConnecting: Boolean,
    activeProfile: ProxyProfile?,
    strings: AppStrings,
    focusRequester: FocusRequester,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checked = isRunning || isConnecting
    val focusCorner by animateDpAsState(if (checked) 28.dp else 56.dp, label = "powerCorner")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FilledIconToggleButton(
            checked = checked,
            onCheckedChange = { onToggle() },
            enabled = isRunning || isConnecting || activeProfile != null,
            shapes = IconToggleButtonShapes(
                shape = CircleShape,
                pressedShape = RoundedCornerShape(37.dp),
                checkedShape = RoundedCornerShape(28.dp)
            ),
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .size(112.dp)
                .focusRequester(focusRequester)
                .tvFocusRing(RoundedCornerShape(focusCorner))
        ) {
            if (isConnecting) {
                LoadingIndicator(
                    modifier = Modifier.size(44.dp),
                    color = LocalContentColor.current
                )
            } else {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (isRunning) strings.stopVpn else strings.startVpn,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(26.dp))
        StatusPill(
            isRunning = isRunning,
            isConnecting = isConnecting,
            strings = strings
        )
        Spacer(Modifier.height(12.dp))
        ActiveProfileChip(activeProfile = activeProfile, strings = strings)
    }
}

@Composable
private fun StatusPill(
    isRunning: Boolean,
    isConnecting: Boolean,
    strings: AppStrings
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dotColor: Color
    val container: Color
    val content: Color
    val label: String
    when {
        isConnecting -> {
            dotColor = Color(0xFFF59E0B)
            container = Color(0x1AF59E0B)
            content = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
            label = strings.connecting
        }
        isRunning -> {
            dotColor = Color(0xFF22C55E)
            container = Color(0x1F22C55E)
            content = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
            label = strings.connected
        }
        else -> {
            dotColor = Color(0xFFEF4444)
            container = Color(0x1FEF4444)
            content = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
            label = strings.disconnected
        }
    }
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ActiveProfileChip(
    activeProfile: ProxyProfile?,
    strings: AppStrings
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeProfile != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = activeProfile?.name ?: strings.selectProxy,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private class ProxyDragTracker {
    var moved = false
    var dx = 0f
    var dy = 0f
    var menuShown = false
    var menuJob: Job? = null
}

/** Delay after long-press before the context menu appears when the finger stays still. */
private const val PROXY_LONG_PRESS_MENU_DELAY_MS = 150L

/** Shorter long-press timeout so the context menu and drag feel snappier (like Simple List notes). */
private const val PROXY_LONG_PRESS_TIMEOUT_MS = 280L

@Composable
private fun ProfilesList(
    profiles: List<ProxyProfile>,
    activeProfileId: String?,
    isTvDevice: Boolean,
    strings: AppStrings,
    onSelectProfile: (String) -> Unit,
    onEditProfile: (ProxyProfile) -> Unit,
    onDeleteProfile: (ProxyProfile) -> Unit,
    onToggleFavorite: (ProxyProfile) -> Unit,
    onReorderProfiles: (List<ProxyProfile>) -> Unit,
    onOpenActions: (ProxyProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    if (profiles.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.emptyState,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        }
        return
    }

    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragTracker = remember { ProxyDragTracker() }
    val dragMoveThresholdPx = with(LocalDensity.current) { 10.dp.toPx() }
    val systemViewConfiguration = LocalViewConfiguration.current
    val quickViewConfiguration = remember(systemViewConfiguration) {
        object : ViewConfiguration by systemViewConfiguration {
            override val longPressTimeoutMillis: Long get() = PROXY_LONG_PRESS_TIMEOUT_MS
        }
    }
    val latestProfiles by rememberUpdatedState(profiles)
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragPreviewOrder by remember { mutableStateOf<List<ProxyProfile>?>(null) }
    val displayedProfiles = dragPreviewOrder ?: profiles
    val scrollState = rememberScrollState()

    LaunchedEffect(profiles) {
        if (draggingId == null) dragPreviewOrder = null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState, enabled = draggingId == null)
            .padding(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        displayedProfiles.forEach { profile ->
            val isDragging = draggingId == profile.id
            key(profile.id) {
                SwipeActionRow(
                    onSwipeStartToEnd = { onDeleteProfile(profile) },
                    onSwipeEndToStart = { onEditProfile(profile) },
                    startIcon = Icons.Rounded.DeleteOutline,
                    startLabel = strings.delete,
                    endIcon = Icons.Rounded.Edit,
                    endLabel = strings.edit,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 2f else 0f)
                ) {
                    CompositionLocalProvider(LocalViewConfiguration provides quickViewConfiguration) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { itemBounds[profile.id] = it.boundsInRoot() }
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                                .pointerInput(profile.id, profiles.size) {
                                    detectQuickDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingId = profile.id
                                            dragOffset = Offset.Zero
                                            dragPreviewOrder = latestProfiles
                                            dragTracker.moved = false
                                            dragTracker.dx = 0f
                                            dragTracker.dy = 0f
                                            dragTracker.menuShown = false
                                            dragTracker.menuJob?.cancel()
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            // Keep the finger still after the long press: open the menu
                                            // immediately, without waiting for the finger to be lifted.
                                            dragTracker.menuJob = scope.launch {
                                                delay(PROXY_LONG_PRESS_MENU_DELAY_MS)
                                                if (draggingId == profile.id && !dragTracker.moved) {
                                                    dragTracker.menuShown = true
                                                    draggingId = null
                                                    dragOffset = Offset.Zero
                                                    dragPreviewOrder = null
                                                    onOpenActions(profile)
                                                }
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (dragTracker.menuShown) return@detectQuickDragGesturesAfterLongPress
                                            dragTracker.menuJob?.cancel()
                                            change.consume()
                                            if (draggingId == profile.id) {
                                                dragTracker.dx += dragAmount.x
                                                dragTracker.dy += dragAmount.y
                                                if (hypot(dragTracker.dx, dragTracker.dy) > dragMoveThresholdPx) {
                                                    dragTracker.moved = true
                                                }
                                                dragOffset += dragAmount
                                                val current = dragPreviewOrder ?: return@detectQuickDragGesturesAfterLongPress
                                                val bounds = itemBounds[profile.id]
                                                    ?: return@detectQuickDragGesturesAfterLongPress
                                                val center = bounds.center + dragOffset
                                                val hit = current.firstOrNull { other ->
                                                    other.id != profile.id &&
                                                        itemBounds[other.id]?.contains(center) == true
                                                }
                                                if (hit != null) {
                                                    val from = current.indexOfFirst { it.id == profile.id }
                                                    val to = current.indexOfFirst { it.id == hit.id }
                                                    if (from >= 0 && to >= 0) {
                                                        dragTracker.moved = true
                                                        dragPreviewOrder = current.toMutableList().apply {
                                                            add(to, removeAt(from))
                                                        }
                                                        dragOffset = Offset.Zero
                                                    }
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            dragTracker.menuJob?.cancel()
                                            if (draggingId == profile.id) {
                                                val reordered = dragPreviewOrder
                                                val moved = dragTracker.moved
                                                draggingId = null
                                                dragOffset = Offset.Zero
                                                dragPreviewOrder = null
                                                if (reordered != null &&
                                                    reordered.map { it.id } != latestProfiles.map { it.id }
                                                ) {
                                                    onReorderProfiles(reordered)
                                                } else if (!moved) {
                                                    // Released before the still-finger menu timer fired.
                                                    onOpenActions(profile)
                                                }
                                            }
                                            dragTracker.menuShown = false
                                        },
                                        onDragCancel = {
                                            dragTracker.menuJob?.cancel()
                                            if (draggingId == profile.id) {
                                                draggingId = null
                                                dragOffset = Offset.Zero
                                                dragPreviewOrder = null
                                            }
                                            dragTracker.menuShown = false
                                        }
                                    )
                                }
                        ) {
                            ProfileCard(
                                profile = profile,
                                selected = profile.id == activeProfileId,
                                isTvDevice = isTvDevice,
                                strings = strings,
                                onSelectProfile = onSelectProfile,
                                onEditProfile = onEditProfile,
                                onToggleFavorite = onToggleFavorite,
                                onOpenActions = onOpenActions
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileCard(
    profile: ProxyProfile,
    selected: Boolean,
    isTvDevice: Boolean,
    strings: AppStrings,
    onSelectProfile: (String) -> Unit,
    onEditProfile: (ProxyProfile) -> Unit,
    onToggleFavorite: (ProxyProfile) -> Unit,
    onOpenActions: (ProxyProfile) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val cardFocusRequester = remember { FocusRequester() }
    val favoriteFocusRequester = remember { FocusRequester() }
    val menuFocusRequester = remember { FocusRequester() }
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val secondary = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = {
            onSelectProfile(profile.id)
            // On TV a click on the card enters its actions instead of being a no-op
            // when the profile is already the active one.
            if (isTvDevice) {
                runCatching { favoriteFocusRequester.requestFocus() }
            }
        },
        shape = shape,
        color = container,
        contentColor = content,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(cardFocusRequester)
            .focusProperties { right = favoriteFocusRequester }
            .tvFocusRing(shape)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProtocolBadge(protocol = profile.protocol)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${profile.host}:${profile.port}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp
                    ),
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            IconButton(
                onClick = { onToggleFavorite(profile) },
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(favoriteFocusRequester)
                    .focusProperties {
                        left = cardFocusRequester
                        right = menuFocusRequester
                    }
                    .tvFocusRing(CircleShape)
            ) {
                Icon(
                    imageVector = if (profile.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (profile.isFavorite) strings.removeFavorite else strings.favorite,
                    tint = if (profile.isFavorite) MaterialTheme.colorScheme.primary else secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = { onOpenActions(profile) },
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(menuFocusRequester)
                    .focusProperties { left = favoriteFocusRequester }
                    .tvFocusRing(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = strings.options,
                    tint = secondary
                )
            }
        }
    }
}

@Composable
private fun ProtocolBadge(protocol: ProxyProtocol) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val foreground: Color
    val background: Color
    when (protocol) {
        ProxyProtocol.SOCKS5 -> if (isDark) {
            foreground = Color(0xFF5EEAD4)
            background = Color(0x242DD4BF)
        } else {
            foreground = Color(0xFF0F766E)
            background = Color(0xFFCCFBF1)
        }
        ProxyProtocol.HTTPS -> if (isDark) {
            foreground = Color(0xFF86EFAC)
            background = Color(0x244ADE80)
        } else {
            foreground = Color(0xFF15803D)
            background = Color(0xFFDCFCE7)
        }
        ProxyProtocol.SOCKS4 -> if (isDark) {
            foreground = Color(0xFFFCD34D)
            background = Color(0x24FBBF24)
        } else {
            foreground = Color(0xFFB45309)
            background = Color(0xFFFEF3C7)
        }
        ProxyProtocol.HTTP -> if (isDark) {
            foreground = Color(0xFF93C5FD)
            background = Color(0x2496A5FA)
        } else {
            foreground = Color(0xFF1D4ED8)
            background = Color(0xFFDBEAFE)
        }
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = background,
        contentColor = foreground
    ) {
        Text(
            text = protocol.name,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}
