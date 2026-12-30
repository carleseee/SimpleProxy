package com.carlese.simpleproxy.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlese.simpleproxy.app.ui.theme.tvFocusRing

internal const val TAB_HOME = 0
internal const val TAB_DIAGNOSTICS = 1
internal const val TAB_SETTINGS = 2

private data class DockTab(val index: Int, val icon: ImageVector, val label: String, val testTag: String)

/**
 * Floating bottom navigation dock modelled on Simple List's BottomDock:
 * a centered pill with icon + label on the same row, and the circular "+"
 * button on the same row pushed to the right. The "+" is always present so
 * the pill never shifts when switching tabs.
 */
@Composable
fun SimpleProxyBottomDock(
    selectedTab: Int,
    strings: AppStrings,
    onSelectTab: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        DockTab(TAB_HOME, Icons.Rounded.Home, strings.home, "bottom_tab_home"),
        DockTab(TAB_DIAGNOSTICS, Icons.Rounded.MonitorHeart, strings.diagnosticsTitle, "bottom_tab_diagnostics"),
        DockTab(TAB_SETTINGS, Icons.Rounded.Settings, strings.settingsTab, "bottom_tab_settings")
    )
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        if (maxWidth >= 384.dp) {
            DockPill(
                selectedTab = selectedTab,
                tabs = tabs,
                onSelectTab = onSelectTab,
                horizontalLabels = true,
                modifier = Modifier.align(Alignment.Center)
            )
            AddFabButton(
                onClick = onAdd,
                contentDescription = strings.addProxy,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 11.dp)
            )
        } else {
            // Horizontal icon+label needs ~279dp with the FAB; below 340dp of
            // available width fall back to the compact two-line tabs.
            val horizontalLabels = maxWidth >= 340.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                DockPill(
                    selectedTab = selectedTab,
                    tabs = tabs,
                    onSelectTab = onSelectTab,
                    horizontalLabels = horizontalLabels
                )
                Spacer(Modifier.width(8.dp))
                AddFabButton(onClick = onAdd, contentDescription = strings.addProxy)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockPill(
    selectedTab: Int,
    tabs: List<DockTab>,
    onSelectTab: (Int) -> Unit,
    horizontalLabels: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 5.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val active = tab.index == selectedTab
                Surface(
                    onClick = { onSelectTab(tab.index) },
                    shape = RoundedCornerShape(21.dp),
                    color = if (active) accent.copy(alpha = 0.14f) else Color.Transparent,
                    contentColor = if (active) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                    },
                    modifier = Modifier
                        .height(44.dp)
                        .testTag(tab.testTag)
                        .tvFocusRing(RoundedCornerShape(21.dp))
                ) {
                    if (horizontalLabels) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .fillMaxHeight(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 0.sp
                                ),
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 11.dp)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 0.sp
                                ),
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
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
fun AddFabButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 28.dp,
    shape: Shape = CircleShape,
    shadowElevation: Dp = 6.dp
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .tvFocusRing(shape)
            .testTag("main_add_fab"),
        shape = shape,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = shadowElevation
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
