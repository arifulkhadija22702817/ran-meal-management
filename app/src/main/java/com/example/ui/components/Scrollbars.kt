package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Draws a clean, always-helpful vertical scrollbar thumb + subtle track along the trailing edge
 * of a vertically scrollable [Column] whenever the content overflows its viewport.
 */
fun Modifier.drawVerticalScrollbar(
    scrollState: ScrollState,
    thumbWidth: Dp = 5.dp,
    endPadding: Dp = 2.dp,
    verticalPadding: Dp = 4.dp,
    minThumbHeight: Dp = 28.dp,
    alwaysVisibleWhenScrollable: Boolean = true
): Modifier = composed {
    val isDark = isSystemInDarkTheme()
    val thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.85f else 0.78f)
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val hasOverflow = scrollState.maxValue > 0
    val targetAlpha = when {
        !hasOverflow -> 0f
        scrollState.isScrollInProgress -> 1f
        alwaysVisibleWhenScrollable -> 0.88f
        else -> 0f
    }
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (scrollState.isScrollInProgress) 120 else 350),
        label = "vertical_scrollbar_alpha"
    )

    drawWithContent {
        drawContent()
        if (hasOverflow && alpha > 0.01f) {
            val widthPx = thumbWidth.toPx()
            val endPadPx = endPadding.toPx()
            val vertPadPx = verticalPadding.toPx()
            val trackHeight = (size.height - vertPadPx * 2f).coerceAtLeast(1f)
            val totalContentHeight = size.height + scrollState.maxValue.toFloat()
            val rawThumbHeight = (size.height / totalContentHeight) * trackHeight
            val thumbHeight = rawThumbHeight.coerceIn(minThumbHeight.toPx().coerceAtMost(trackHeight), trackHeight)
            val scrollFraction = (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
            val thumbOffsetY = vertPadPx + scrollFraction * (trackHeight - thumbHeight)
            val x = if (layoutDirection == LayoutDirection.Ltr) {
                size.width - widthPx - endPadPx
            } else {
                endPadPx
            }
            val corner = CornerRadius(widthPx / 2f, widthPx / 2f)

            drawRoundRect(
                color = trackColor.copy(alpha = trackColor.alpha * alpha),
                topLeft = Offset(x, vertPadPx),
                size = Size(widthPx, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = thumbColor.copy(alpha = thumbColor.alpha * alpha),
                topLeft = Offset(x, thumbOffsetY),
                size = Size(widthPx, thumbHeight),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Draws a proportional vertical scrollbar along the trailing edge of a [LazyColumn]
 * whenever its content overflows or can scroll.
 */
fun Modifier.drawLazyListScrollbar(
    listState: LazyListState,
    thumbWidth: Dp = 5.dp,
    endPadding: Dp = 3.dp,
    verticalPadding: Dp = 6.dp,
    minThumbHeight: Dp = 32.dp,
    alwaysVisibleWhenScrollable: Boolean = true
): Modifier = composed {
    val isDark = isSystemInDarkTheme()
    val thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.85f else 0.78f)
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    val hasOverflow = listState.canScrollForward || listState.canScrollBackward
    val targetAlpha = when {
        !hasOverflow -> 0f
        listState.isScrollInProgress -> 1f
        alwaysVisibleWhenScrollable -> 0.85f
        else -> 0f
    }
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (listState.isScrollInProgress) 120 else 350),
        label = "lazy_scrollbar_alpha"
    )

    drawWithContent {
        drawContent()
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val totalItems = layoutInfo.totalItemsCount
        if (hasOverflow && alpha > 0.01f && visibleItems.isNotEmpty() && totalItems > 0) {
            val widthPx = thumbWidth.toPx()
            val endPadPx = endPadding.toPx()
            val vertPadPx = verticalPadding.toPx()
            val trackHeight = (size.height - vertPadPx * 2f).coerceAtLeast(1f)

            val avgItemSize = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size.toFloat()
            val firstVisible = visibleItems.first()
            val estimatedTotalHeight = (avgItemSize * totalItems).coerceAtLeast(size.height + 1f)
            val estimatedScrollOffset = (firstVisible.index * avgItemSize) - firstVisible.offset.toFloat()
            val maxScroll = (estimatedTotalHeight - size.height).coerceAtLeast(1f)

            val rawThumbHeight = (size.height / estimatedTotalHeight) * trackHeight
            val thumbHeight = rawThumbHeight.coerceIn(minThumbHeight.toPx().coerceAtMost(trackHeight), trackHeight)
            val scrollFraction = (estimatedScrollOffset / maxScroll).coerceIn(0f, 1f)
            val thumbOffsetY = vertPadPx + scrollFraction * (trackHeight - thumbHeight)

            val x = if (layoutDirection == LayoutDirection.Ltr) {
                size.width - widthPx - endPadPx
            } else {
                endPadPx
            }
            val corner = CornerRadius(widthPx / 2f, widthPx / 2f)

            drawRoundRect(
                color = trackColor.copy(alpha = trackColor.alpha * alpha),
                topLeft = Offset(x, vertPadPx),
                size = Size(widthPx, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = thumbColor.copy(alpha = thumbColor.alpha * alpha),
                topLeft = Offset(x, thumbOffsetY),
                size = Size(widthPx, thumbHeight),
                cornerRadius = corner
            )
        }
    }
}
