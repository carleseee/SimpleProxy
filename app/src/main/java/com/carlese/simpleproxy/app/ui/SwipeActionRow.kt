package com.carlese.simpleproxy.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Gmail-like swipe row: reveals an icon and label while swiping, then runs the
 * action only once, when the finger is released beyond the threshold.
 */
@Composable
fun SwipeActionRow(
    onSwipeStartToEnd: () -> Unit,
    onSwipeEndToStart: () -> Unit,
    startIcon: ImageVector,
    startLabel: String,
    endIcon: ImageVector,
    endLabel: String,
    modifier: Modifier = Modifier,
    enableStartToEnd: Boolean = true,
    enableEndToStart: Boolean = true,
    shape: Shape = RoundedCornerShape(18.dp),
    startColor: Color = MaterialTheme.colorScheme.errorContainer,
    startContentColor: Color = MaterialTheme.colorScheme.onErrorContainer,
    endColor: Color = MaterialTheme.colorScheme.primaryContainer,
    endContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val maxSwipePx = with(density) { 200.dp.toPx() }
    val triggerThresholdPx = with(density) { 120.dp.toPx() }

    var dragOffset by remember { mutableFloatStateOf(0f) }
    var resetJob by remember { mutableStateOf<Job?>(null) }
    val startEnabled by rememberUpdatedState(enableStartToEnd)
    val endEnabled by rememberUpdatedState(enableEndToStart)

    Box(modifier = modifier.fillMaxWidth()) {
        if (dragOffset != 0f) {
            val isStartToEnd = dragOffset > 0f
            Row(
                modifier = Modifier
                    // matchParentSize (not fillMaxSize): the background must
                    // take the height of the swiped content, not set it.
                    .matchParentSize()
                    .clip(shape)
                    .background(if (isStartToEnd) startColor else endColor)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = if (isStartToEnd) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isStartToEnd) {
                    Icon(
                        imageVector = startIcon,
                        contentDescription = startLabel,
                        tint = startContentColor,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = startLabel,
                        color = startContentColor,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    Text(
                        text = endLabel,
                        color = endContentColor,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = endIcon,
                        contentDescription = endLabel,
                        tint = endContentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffset.roundToInt(), 0) }
                .draggable(
                    state = rememberDraggableState { delta ->
                        var next = dragOffset + delta
                        if (!startEnabled && next > 0f) next = 0f
                        if (!endEnabled && next < 0f) next = 0f
                        dragOffset = next.coerceIn(-maxSwipePx, maxSwipePx)
                    },
                    orientation = Orientation.Horizontal,
                    enabled = enableStartToEnd || enableEndToStart,
                    onDragStarted = {
                        resetJob?.cancel()
                        resetJob = null
                    },
                    onDragStopped = {
                        val value = dragOffset
                        when {
                            value >= triggerThresholdPx && startEnabled -> onSwipeStartToEnd()
                            value <= -triggerThresholdPx && endEnabled -> onSwipeEndToStart()
                        }
                        resetJob?.cancel()
                        if (dragOffset != 0f) {
                            resetJob = scope.launch {
                                animate(
                                    initialValue = dragOffset,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { current, _ -> dragOffset = current }
                            }
                        }
                    }
                )
        ) {
            content()
        }
    }
}
