package com.example.ui.components

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Enables smooth click-and-drag vertical scrolling for Mouse/Unknown pointer types
 * (e.g., desktop browsers streaming an Android emulator), where Jetpack Compose's built-in
 * Scrollable CanDragCalculation deliberately ignores PointerType.Mouse drags.
 *
 * Uses zero composed{} wrappers and reuses a single VelocityTracker to eliminate
 * recompositions and allocations during scrolling.
 */
fun Modifier.mouseVerticalDragScroll(
    scrollableState: ScrollableState
): Modifier = pointerInput(scrollableState) {
    coroutineScope {
        val flingScope = this
        val touchSlop = viewConfiguration.touchSlop.coerceAtLeast(8f)
        val velocityTracker = VelocityTracker()
        var flingJob: Job? = null

        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            if (down.type != PointerType.Mouse && down.type != PointerType.Unknown) {
                return@awaitEachGesture
            }

            flingJob?.cancel()
            val pointerId = down.id
            var totalDragX = 0f
            var totalDragY = 0f
            var isDragging = false
            velocityTracker.resetTracking()
            velocityTracker.addPosition(down.uptimeMillis, down.position)

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                if (!change.pressed) {
                    if (isDragging) {
                        change.consume()
                        val velocityY = velocityTracker.calculateVelocity().y
                        if (abs(velocityY) > 140f) {
                            flingJob = flingScope.launch {
                                val flingDelta = (-velocityY * 0.18f).coerceIn(-1200f, 1200f)
                                scrollableState.animateScrollBy(
                                    value = flingDelta,
                                    animationSpec = tween(
                                        durationMillis = 220,
                                        easing = LinearOutSlowInEasing
                                    )
                                )
                            }
                        }
                    }
                    break
                }

                val delta = change.position - change.previousPosition
                velocityTracker.addPosition(change.uptimeMillis, change.position)

                if (!isDragging) {
                    totalDragX += delta.x
                    totalDragY += delta.y
                    if (abs(totalDragY) > touchSlop && abs(totalDragY) >= abs(totalDragX)) {
                        isDragging = true
                        change.consume()
                        scrollableState.dispatchRawDelta(-totalDragY)
                    } else if (abs(totalDragX) > touchSlop * 1.5f && abs(totalDragX) > abs(totalDragY)) {
                        break
                    }
                } else {
                    change.consume()
                    if (delta.y != 0f) {
                        scrollableState.dispatchRawDelta(-delta.y)
                    }
                }
            }
        }
    }
}

/**
 * Enables click-and-drag horizontal scrolling for Mouse/Unknown pointer types
 * without composed{} subcomposition overhead.
 */
fun Modifier.mouseHorizontalDragScroll(
    scrollableState: ScrollableState
): Modifier = pointerInput(scrollableState) {
    coroutineScope {
        val flingScope = this
        val touchSlop = viewConfiguration.touchSlop.coerceAtLeast(8f)
        val velocityTracker = VelocityTracker()
        var flingJob: Job? = null

        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            if (down.type != PointerType.Mouse && down.type != PointerType.Unknown) {
                return@awaitEachGesture
            }

            flingJob?.cancel()
            val pointerId = down.id
            var totalDragX = 0f
            var totalDragY = 0f
            var isDragging = false
            velocityTracker.resetTracking()
            velocityTracker.addPosition(down.uptimeMillis, down.position)

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                if (!change.pressed) {
                    if (isDragging) {
                        change.consume()
                        val velocityX = velocityTracker.calculateVelocity().x
                        if (abs(velocityX) > 140f) {
                            flingJob = flingScope.launch {
                                val flingDelta = (-velocityX * 0.16f).coerceIn(-900f, 900f)
                                scrollableState.animateScrollBy(
                                    value = flingDelta,
                                    animationSpec = tween(
                                        durationMillis = 200,
                                        easing = LinearOutSlowInEasing
                                    )
                                )
                            }
                        }
                    }
                    break
                }

                val delta = change.position - change.previousPosition
                velocityTracker.addPosition(change.uptimeMillis, change.position)

                if (!isDragging) {
                    totalDragX += delta.x
                    totalDragY += delta.y
                    if (abs(totalDragX) > touchSlop && abs(totalDragX) > abs(totalDragY)) {
                        isDragging = true
                        change.consume()
                        scrollableState.dispatchRawDelta(-totalDragX)
                    } else if (abs(totalDragY) > touchSlop) {
                        break
                    }
                } else {
                    change.consume()
                    if (delta.x != 0f) {
                        scrollableState.dispatchRawDelta(-delta.x)
                    }
                }
            }
        }
    }
}

/**
 * Zero-recomposition vertical scrollbar thumb for a [LazyListState].
 * Reads scroll state exclusively during the draw phase so scrolling never triggers recomposition.
 */
fun Modifier.lazyColumnScrollbar(
    state: LazyListState,
    width: Dp = 4.dp,
    color: Color = Color(0xFF94A3B8)
): Modifier = drawWithContent {
    drawContent()
    val layoutInfo = state.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalItems > 0 && visibleItems.isNotEmpty() && visibleItems.size < totalItems) {
        val alpha = if (state.isScrollInProgress) 0.65f else 0.30f
        val viewportHeight = size.height
        val avgItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
        val estimatedTotalHeight = (avgItemSize * totalItems).coerceAtLeast(viewportHeight)
        val firstVisible = visibleItems.first()
        val scrolledPx = (firstVisible.index * avgItemSize) - firstVisible.offset
        val maxScrollPx = (estimatedTotalHeight - viewportHeight).coerceAtLeast(1f)
        val scrollFraction = (scrolledPx / maxScrollPx).coerceIn(0f, 1f)

        val thumbHeight = (viewportHeight * (viewportHeight / estimatedTotalHeight))
            .coerceIn(36.dp.toPx(), viewportHeight * 0.65f)
        val topPadding = 8.dp.toPx()
        val bottomPadding = 8.dp.toPx()
        val availableTrack = (viewportHeight - thumbHeight - topPadding - bottomPadding).coerceAtLeast(0f)
        val thumbTop = topPadding + scrollFraction * availableTrack
        val barWidth = width.toPx()

        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(x = size.width - barWidth - 3.dp.toPx(), y = thumbTop),
            size = Size(width = barWidth, height = thumbHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
    }
}

/**
 * Zero-recomposition vertical scrollbar thumb for a [ScrollState].
 * Reads scroll state exclusively during the draw phase so scrolling never triggers recomposition.
 */
fun Modifier.verticalColumnScrollbar(
    state: ScrollState,
    width: Dp = 4.dp,
    color: Color = Color(0xFF94A3B8)
): Modifier = drawWithContent {
    drawContent()
    val maxVal = state.maxValue
    if (maxVal > 0) {
        val alpha = if (state.isScrollInProgress) 0.65f else 0.30f
        val viewportHeight = size.height
        val totalHeight = viewportHeight + maxVal.toFloat()
        val scrollFraction = (state.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
        val thumbHeight = (viewportHeight * (viewportHeight / totalHeight))
            .coerceIn(36.dp.toPx(), viewportHeight * 0.65f)
        val topPadding = 8.dp.toPx()
        val bottomPadding = 8.dp.toPx()
        val availableTrack = (viewportHeight - thumbHeight - topPadding - bottomPadding).coerceAtLeast(0f)
        val thumbTop = topPadding + scrollFraction * availableTrack
        val barWidth = width.toPx()

        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(x = size.width - barWidth - 3.dp.toPx(), y = thumbTop),
            size = Size(width = barWidth, height = thumbHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
    }
}
