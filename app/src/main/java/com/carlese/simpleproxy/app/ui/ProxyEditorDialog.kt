package com.carlese.simpleproxy.app.ui

import android.app.UiModeManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.carlese.simpleproxy.app.data.ProxyProfile
import com.carlese.simpleproxy.app.data.ProxyProtocol
import com.carlese.simpleproxy.app.data.ProxyUriParser
import com.carlese.simpleproxy.app.ui.theme.tvFocusRing
import kotlinx.coroutines.delay
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyEditorDialog(
    initialProfile: ProxyProfile?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (ProxyProfile) -> Unit,
    onDelete: (String) -> Unit
) {
    val isNew = initialProfile == null
    var uriText by remember { mutableStateOf("") }
    var uriParsed by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var autoName by remember { mutableStateOf<String?>(null) }
    var protocol by remember { mutableStateOf(initialProfile?.protocol ?: ProxyProtocol.SOCKS5) }
    var host by remember { mutableStateOf(initialProfile?.host ?: "") }
    var portText by remember { mutableStateOf(initialProfile?.port?.toString() ?: "") }
    var username by remember { mutableStateOf(initialProfile?.username ?: "") }
    var password by remember { mutableStateOf(initialProfile?.password ?: "") }
    var showPass by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val isTv = remember(context) {
        val uiModeManager = context.getSystemService(UiModeManager::class.java)
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    val isWide = with(density) { windowSize.width.toDp() } >= 720.dp
    val fullScreen = isTv || isWide
    val nameFocusRequester = remember { FocusRequester() }

    LaunchedEffect(fullScreen) {
        if (fullScreen) {
            delay(250)
            runCatching { nameFocusRequester.requestFocus() }
        }
    }

    val form: @Composable (Modifier) -> Unit = { contentModifier ->
        EditorForm(
            strings = strings,
            isNew = isNew,
            initialProfile = initialProfile,
            fullScreen = fullScreen,
            applyStatusBarPadding = fullScreen && !isTv,
            name = name,
            onNameChange = {
                name = it
                autoName = null
            },
            nameFocusRequester = nameFocusRequester,
            protocol = protocol,
            onProtocolChange = { protocol = it },
            host = host,
            onHostChange = { host = it },
            portText = portText,
            onPortTextChange = { raw -> portText = raw.filter(Char::isDigit).take(5) },
            username = username,
            onUsernameChange = { username = it },
            password = password,
            onPasswordChange = { password = it },
            showPass = showPass,
            onToggleShowPass = { showPass = !showPass },
            uriText = uriText,
            uriParsed = uriParsed,
            onUriChange = { raw ->
                uriText = raw
                val parsed = ProxyUriParser.parse(raw)
                if (parsed != null) {
                    uriParsed = true
                    if (name.isBlank() || name == autoName) {
                        name = parsed.name
                        autoName = parsed.name
                    }
                    protocol = parsed.protocol
                    host = parsed.host
                    portText = parsed.port.toString()
                    username = parsed.username
                    password = parsed.password
                } else {
                    uriParsed = false
                }
            },
            onDismiss = onDismiss,
            onDelete = {
                initialProfile?.let { onDelete(it.id) }
                onDismiss()
            },
            onSave = {
                val cleanHost = host.trim()
                val validPort = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return@EditorForm
                val cleanName = name.trim().ifEmpty { protocol.name + " · " + cleanHost }
                onSave(
                    ProxyProfile(
                        id = initialProfile?.id ?: UUID.randomUUID().toString(),
                        name = cleanName,
                        protocol = protocol,
                        host = cleanHost,
                        port = validPort,
                        username = username.trim(),
                        password = password
                    )
                )
                onDismiss()
            },
            modifier = contentModifier
        )
    }

    if (fullScreen) {
        // Android TV / large screens: full-screen editor, no bottom sheet that can
        // be dismissed by D-pad focus changes or squeezed by the on-screen keyboard.
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
                form(Modifier.fillMaxSize())
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            form(Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorForm(
    strings: AppStrings,
    isNew: Boolean,
    initialProfile: ProxyProfile?,
    fullScreen: Boolean,
    applyStatusBarPadding: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    nameFocusRequester: FocusRequester,
    protocol: ProxyProtocol,
    onProtocolChange: (ProxyProtocol) -> Unit,
    host: String,
    onHostChange: (String) -> Unit,
    portText: String,
    onPortTextChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPass: Boolean,
    onToggleShowPass: () -> Unit,
    uriText: String,
    uriParsed: Boolean,
    onUriChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fieldShape = RoundedCornerShape(16.dp)
    val parsedPort = portText.toIntOrNull()?.takeIf { it in 1..65535 }
    val portError = portText.isNotEmpty() && parsedPort == null
    val saveEnabled = host.isNotBlank() && parsedPort != null

    // Explicit D-pad traversal between text fields: single-line text fields consume
    // arrow keys for cursor movement, so on TV Down/Up would otherwise stay stuck.
    val protocolRequesters = remember { ProxyProtocol.entries.map { FocusRequester() } }
    val hostRequester = remember { FocusRequester() }
    val portRequester = remember { FocusRequester() }
    val usernameRequester = remember { FocusRequester() }
    val passwordRequester = remember { FocusRequester() }
    val uriRequester = remember { FocusRequester() }
    val cancelRequester = remember { FocusRequester() }
    val saveRequester = remember { FocusRequester() }

    fun Modifier.tvFieldKeys(down: FocusRequester?, up: FocusRequester?): Modifier {
        if (!fullScreen) return this
        return this.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionDown -> down != null && runCatching { down.requestFocus() }.isSuccess
                Key.DirectionUp -> up != null && runCatching { up.requestFocus() }.isSuccess
                else -> false
            }
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (fullScreen) 900.dp else 640.dp)
                .fillMaxWidth()
                .then(if (fullScreen) Modifier.fillMaxSize() else Modifier)
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (fullScreen) 48.dp else 20.dp,
                    end = if (fullScreen) 48.dp else 20.dp,
                    top = if (fullScreen) 12.dp else 4.dp,
                    bottom = if (fullScreen) 12.dp else 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (fullScreen) 8.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SimpleProxyBrandMark(
                    size = if (fullScreen) 42.dp else 44.dp,
                    shape = RoundedCornerShape(if (fullScreen) 13.dp else 14.dp)
                )
                Spacer(Modifier.width(if (fullScreen) 10.dp else 14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNew) strings.addProxy else strings.editProxy,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (initialProfile != null) {
                        Text(
                            text = initialProfile.protocol.name + " · " + initialProfile.host + ":" + initialProfile.port,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(if (fullScreen) 44.dp else 40.dp)
                        .tvFocusRing(CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                }
            }

            // 1. Profile name first, 2. quick URI import right below it.
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(strings.nameLabel) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(nameFocusRequester)
                    .tvFieldKeys(
                        down = uriRequester,
                        up = null
                    )
            )

            OutlinedTextField(
                value = uriText,
                onValueChange = onUriChange,
                label = { Text(strings.quickUriHint) },
                placeholder = { Text("socks5://proxy.example:1080", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                singleLine = true,
                shape = fieldShape,
                supportingText = if (uriParsed) {
                    { Text(strings.uriApplied, color = MaterialTheme.colorScheme.primary) }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(uriRequester)
                    .tvFieldKeys(
                        down = protocolRequesters[protocol.ordinal],
                        up = nameFocusRequester
                    )
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!fullScreen) {
                    Text(
                        text = strings.protocolLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ProxyProtocol.entries.forEachIndexed { index, item ->
                        SegmentedButton(
                            selected = item == protocol,
                            onClick = { onProtocolChange(item) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ProxyProtocol.entries.size
                            ),
                            icon = {},
                            label = {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (item == protocol) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .focusRequester(protocolRequesters[index])
                                .tvFieldKeys(down = hostRequester, up = uriRequester)
                                .tvFocusRing(
                                    SegmentedButtonDefaults.itemShape(index, ProxyProtocol.entries.size)
                                )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = onHostChange,
                    label = { Text(strings.hostLabel) },
                    singleLine = true,
                    shape = fieldShape,
                    modifier = Modifier
                        .weight(0.65f)
                        .focusRequester(hostRequester)
                        .tvFieldKeys(
                            down = usernameRequester,
                            up = protocolRequesters[protocol.ordinal]
                        )
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = onPortTextChange,
                    label = { Text(strings.portLabel) },
                    isError = portError,
                    singleLine = true,
                    shape = fieldShape,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.35f)
                        .focusRequester(portRequester)
                        .tvFieldKeys(
                            down = usernameRequester,
                            up = protocolRequesters[protocol.ordinal]
                        )
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text(strings.userLabel) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(usernameRequester)
                    .tvFieldKeys(down = passwordRequester, up = hostRequester)
            )

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text(strings.passLabel) },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                singleLine = true,
                shape = fieldShape,
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = onToggleShowPass,
                        modifier = Modifier.tvFocusRing(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordRequester)
                    .tvFieldKeys(
                        down = if (saveEnabled) saveRequester else cancelRequester,
                        up = usernameRequester
                    )
            )

            if (!fullScreen) {
                Spacer(Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initialProfile != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.tvFocusRing(CircleShape)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.delete)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .focusRequester(cancelRequester)
                        .tvFocusRing(CircleShape)
                ) {
                    Text(strings.cancel)
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    enabled = saveEnabled,
                    modifier = Modifier
                        .focusRequester(saveRequester)
                        .tvFocusRing(CircleShape),
                    onClick = onSave
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.save)
                }
            }
        }
    }
}
