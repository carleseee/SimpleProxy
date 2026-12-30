package com.carlese.simpleproxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.carlese.simpleproxy.app.ui.theme.tvFocusRing

/**
 * Persistent Android TV / tablet navigation rail shown on every tab so the
 * remote never loses its way back to Home or between sections.
 */
@Composable
fun TvNavRail(
    selectedTab: Int,
    strings: AppStrings,
    onSelectTab: (Int) -> Unit,
    homeFocusRequester: FocusRequester,
    diagnosticsFocusRequester: FocusRequester,
    settingsFocusRequester: FocusRequester,
    onRailItemFocused: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(88.dp)
            .fillMaxHeight()
            .statusBarsPadding()
            .padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SimpleProxyBrandMark(size = 38.dp, shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.height(28.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TvRailItem(
                icon = Icons.Rounded.Home,
                contentDescription = strings.home,
                selected = selectedTab == TAB_HOME,
                focusRequester = homeFocusRequester,
                up = homeFocusRequester,
                down = diagnosticsFocusRequester,
                onClick = { onSelectTab(TAB_HOME) },
                onFocused = { onRailItemFocused(TAB_HOME) }
            )
            TvRailItem(
                icon = Icons.Rounded.MonitorHeart,
                contentDescription = strings.diagnosticsTitle,
                selected = selectedTab == TAB_DIAGNOSTICS,
                focusRequester = diagnosticsFocusRequester,
                up = homeFocusRequester,
                down = settingsFocusRequester,
                onClick = { onSelectTab(TAB_DIAGNOSTICS) },
                onFocused = { onRailItemFocused(TAB_DIAGNOSTICS) }
            )
            TvRailItem(
                icon = Icons.Rounded.Settings,
                contentDescription = strings.settingsTab,
                selected = selectedTab == TAB_SETTINGS,
                focusRequester = settingsFocusRequester,
                up = diagnosticsFocusRequester,
                down = settingsFocusRequester,
                onClick = { onSelectTab(TAB_SETTINGS) },
                onFocused = { onRailItemFocused(TAB_SETTINGS) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvRailItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    up: FocusRequester,
    down: FocusRequester,
    onClick: () -> Unit,
    onFocused: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .size(56.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusProperties {
                this.up = up
                this.down = down
                this.left = focusRequester
            }
            .tvFocusRing(RoundedCornerShape(20.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}
