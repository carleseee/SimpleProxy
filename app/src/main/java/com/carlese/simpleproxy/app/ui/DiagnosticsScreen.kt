package com.carlese.simpleproxy.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlese.simpleproxy.app.data.AppDnsOption
import com.carlese.simpleproxy.app.data.AppSettings
import com.carlese.simpleproxy.app.data.ProxyCheckResult
import com.carlese.simpleproxy.app.data.ProxyDatabase
import com.carlese.simpleproxy.app.data.ProxyDiagnostics
import com.carlese.simpleproxy.app.data.ProxyProfile
import com.carlese.simpleproxy.app.data.ProxyProtocol
import com.carlese.simpleproxy.app.data.SplitTunnelMode
import com.carlese.simpleproxy.app.ui.theme.tvFocusRing
import com.carlese.simpleproxy.app.vpn.SimpleProxyVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SuccessGreen = Color(0xFF16A34A)
private val SuccessGreenLight = Color(0xFF4ADE80)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    settings: AppSettings,
    strings: AppStrings,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    extraBottomPadding: Dp = 0.dp,
    focusTrigger: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isVpnRunning by SimpleProxyVpnService.isRunning.collectAsStateWithLifecycle()
    var profile by remember { mutableStateOf<ProxyProfile?>(null) }
    var result by remember { mutableStateOf<ProxyCheckResult?>(null) }
    var testing by remember { mutableStateOf(false) }
    var lastTest by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = showBackButton) { onBack() }
    val testFocusRequester = remember { FocusRequester() }
    LaunchedEffect(focusTrigger) {
        if (focusTrigger <= 0) return@LaunchedEffect
        // The primary action always owns the initial focus, never the whole hero card.
        repeat(60) {
            if (runCatching { testFocusRequester.requestFocus() }.isSuccess) {
                return@LaunchedEffect
            }
            delay(16)
        }
    }

    LaunchedEffect(settings.activeProfileId) {
        profile = withContext(Dispatchers.IO) {
            val all = ProxyDatabase.getInstance(context).proxyDao().getAllOnce()
            all.find { it.id == settings.activeProfileId } ?: all.firstOrNull()
        }
    }

    LaunchedEffect(isVpnRunning) {
        if (!isVpnRunning) {
            result = null
            lastTest = null
        }
    }

    val testAvailable = isVpnRunning && profile != null
    val runTest: () -> Unit = runTest@{
        val target = profile ?: return@runTest
        if (!isVpnRunning || testing) return@runTest
        scope.launch {
            testing = true
            result = null
            try {
                val check = ProxyDiagnostics.check(target)
                if (SimpleProxyVpnService.isRunning.value) {
                    result = check
                    lastTest = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                }
            } finally {
                testing = false
            }
        }
    }

    val hasResult = result != null
    val failed = result?.error?.isNotBlank() == true
    val leakSuspected = settings.leakAlerts &&
        settings.splitTunnelMode == SplitTunnelMode.EXCLUDE &&
        result?.proxyIp != null &&
        result?.proxyIp == result?.deviceIp
    val allGood = hasResult && !failed && !leakSuspected && result?.proxyIp != null
    val needsAttention = failed || leakSuspected || (hasResult && !allGood)

    val heroTitle = when {
        testing -> strings.testingConnection
        needsAttention -> strings.diagNeedsAttention
        allGood -> strings.diagAllGood
        !isVpnRunning -> strings.diagVpnOff
        else -> strings.diagRunHint
    }
    val heroSubtitle = when {
        profile == null -> strings.noProxyProfile
        testing -> "${profile!!.name} · ${profile!!.host}:${profile!!.port}"
        needsAttention -> result?.error?.takeIf { it.isNotBlank() } ?: strings.leakWarning
        allGood -> lastTest?.let { "${strings.lastTest}: $it" }
            ?: "${profile!!.name} · ${profile!!.protocol} · ${profile!!.host}:${profile!!.port}"
        !isVpnRunning -> strings.diagVpnOffHint
        else -> "${profile!!.name} · ${profile!!.protocol} · ${profile!!.host}:${profile!!.port}"
    }
    val heroIcon = when {
        testing -> Icons.Rounded.Refresh
        needsAttention -> Icons.Rounded.ErrorOutline
        allGood -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.Info
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SimpleProxyBrandMark(size = 30.dp, shape = RoundedCornerShape(10.dp))
                        Text(strings.diagnosticsTitle, fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack, modifier = Modifier.tvFocusRing(CircleShape)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.cancel)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 16.dp + extraBottomPadding
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Overall status hero
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (allGood) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            needsAttention -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            allGood -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        when {
                                            needsAttention -> MaterialTheme.colorScheme.errorContainer
                                            allGood -> SuccessGreen
                                            else -> MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = heroIcon,
                                    contentDescription = null,
                                    tint = when {
                                        needsAttention -> MaterialTheme.colorScheme.onErrorContainer
                                        allGood -> Color.White
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = heroTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = heroSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val testButtonColors = if (testAvailable) {
                            ButtonDefaults.buttonColors()
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                        Button(
                            onClick = runTest,
                            enabled = true,
                            shape = CircleShape,
                            colors = testButtonColors,
                            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(testFocusRequester)
                                .tvFocusRing(CircleShape)
                                .semantics { if (!testAvailable) disabled() }
                        ) {
                            if (testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (testing) strings.testingConnection else strings.testConnection)
                        }
                    }
                }

                // Latency gauge card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val latencyValue = result?.latencyMs
                        LatencyGauge(latencyMs = latencyValue)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = strings.latencyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    latencyValue == null -> strings.diagLatencyPending
                                    latencyValue <= 80 -> strings.diagLatencyExcellent
                                    latencyValue <= 180 -> strings.diagLatencyGood
                                    else -> strings.diagLatencyHigh
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = profile?.let { "${it.name} · ${strings.diagProxyRoute}" }
                                    ?: strings.diagProxyRoute,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }

                // Proxy / device IP cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IpCard(
                        label = strings.proxyIpLabel,
                        value = result?.proxyIp ?: "—",
                        subtitle = strings.diagProxyRoute,
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                    IpCard(
                        label = strings.deviceIpLabel,
                        value = result?.deviceIp ?: "—",
                        subtitle = strings.diagDeviceRoute,
                        highlight = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Leak / error banners
                if (leakSuspected) {
                    StatusBanner(
                        text = strings.leakWarning,
                        isError = true
                    )
                }
                result?.error?.takeIf { it.isNotBlank() }?.let { err ->
                    StatusBanner(text = err, isError = true)
                }

                // Test rows
                val dnsOk = settings.dnsOption != AppDnsOption.SYSTEM
                DiagnosticTestRow(
                    icon = Icons.Rounded.Dns,
                    title = strings.dnsLabel,
                    subtitle = dnsLabel(settings, strings),
                    status = if (dnsOk) TestStatus.Ok else TestStatus.Warning
                )
                DiagnosticTestRow(
                    icon = Icons.Rounded.Public,
                    title = strings.ipv6Label,
                    subtitle = when {
                        !isVpnRunning -> strings.diagVpnOff
                        settings.blockIpv6 -> strings.diagTunnelBlocked
                        else -> strings.allowed
                    },
                    status = when {
                        !isVpnRunning -> TestStatus.Idle
                        settings.blockIpv6 -> TestStatus.Ok
                        else -> TestStatus.Warning
                    }
                )
                DiagnosticTestRow(
                    icon = Icons.Rounded.Speed,
                    title = strings.udpLabel,
                    subtitle = when {
                        !isVpnRunning -> strings.diagVpnOff
                        settings.blockQuic -> strings.diagTunnelBlocked
                        profile?.protocol == ProxyProtocol.SOCKS5 -> "SOCKS5 · ${strings.diagTunnelRouted}"
                        else -> strings.blocked
                    },
                    status = when {
                        !isVpnRunning -> TestStatus.Idle
                        settings.blockQuic || profile?.protocol == ProxyProtocol.SOCKS5 -> TestStatus.Ok
                        else -> TestStatus.Warning
                    }
                )
                DiagnosticTestRow(
                    icon = Icons.Rounded.Link,
                    title = strings.diagWebRtcTitle,
                    subtitle = strings.openWebRtcTest,
                    status = TestStatus.Action,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, "https://browserleaks.com/webrtc".toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                if (lastTest != null) {
                    Text(
                        text = "${strings.lastTest}: $lastTest",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.webRtcBrowserHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = strings.dataUsageUnavailable,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun LatencyGauge(latencyMs: Long?) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val value = latencyMs
    val fraction = if (value == null) 0f else (value.coerceIn(0, 250) / 250f).coerceAtLeast(0.08f)
    Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(84.dp)) {
            val strokeWidth = 9.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (fraction > 0f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value?.toString() ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (value != null) {
                Text(
                    text = "ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 1.dp, bottom = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun IpCard(
    label: String,
    value: String,
    subtitle: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (highlight) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

private enum class TestStatus { Ok, Warning, Action, Idle }

@Composable
private fun DiagnosticTestRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    status: TestStatus,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    val rowModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 11.dp)
    val content: @Composable () -> Unit = {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            when (status) {
                TestStatus.Ok -> Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(SuccessGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (isSystemInDarkUi()) SuccessGreenLight else SuccessGreen,
                        modifier = Modifier.size(15.dp)
                    )
                }
                TestStatus.Warning -> Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(15.dp)
                    )
                }
                TestStatus.Idle -> Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                TestStatus.Action -> Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusRing(shape)
        ) { content() }
    } else {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) { content() }
    }
}

@Composable
private fun isSystemInDarkUi(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

private fun Color.luminance(): Float = (0.2126f * red + 0.7152f * green + 0.0722f * blue)

@Composable
private fun StatusBanner(text: String, isError: Boolean) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Info,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun dnsLabel(settings: AppSettings, strings: AppStrings): String = when (settings.dnsOption) {
    AppDnsOption.PROXY -> strings.dnsProxy
    AppDnsOption.SYSTEM -> strings.dnsSystem
    AppDnsOption.ADGUARD -> strings.dnsAdguard
    AppDnsOption.CLOUDFLARE -> strings.dnsCloudflare
    AppDnsOption.GOOGLE -> strings.dnsGoogle
    AppDnsOption.QUAD9 -> strings.dnsQuad9
    AppDnsOption.OPENDNS -> strings.dnsOpenDns
    AppDnsOption.CUSTOM -> settings.customDns.ifBlank { strings.dnsCustom }
}
