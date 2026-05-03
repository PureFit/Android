package com.purefit.app.ui.components

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.TextHint
import com.purefit.app.ui.theme.White
import kotlin.math.abs

@Composable
fun WheelNumberPicker(
    range: IntRange,
    selected: Int,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 56.dp,
    visibleItems: Int = 5,
    suffix: String = ""
) {
    val items = remember(range) { range.toList() }

    // index 0 = top spacer, index 1..N = items, index N+1 = bottom spacer
    val initialIndex = (selected - range.first).coerceIn(0, items.size - 1) + 1
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Find the item whose center is closest to the viewport center
    val centerItemIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val closest = info.visibleItemsInfo.minByOrNull {
                abs(it.offset + it.size / 2 - viewportCenter)
            }
            // lazy index 0 = spacer, lazy index 1 = items[0]
            val lazyIdx = closest?.index ?: 1
            (lazyIdx - 1).coerceIn(0, items.size - 1)
        }
    }

    LaunchedEffect(centerItemIndex) {
        val value = items.getOrNull(centerItemIndex)
        if (value != null && value != selected) {
            onSelectedChange(value)
        }
    }

    val pickerHeight = itemHeight * visibleItems

    Box(
        modifier = modifier
            .height(pickerHeight)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Selection lines
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .align(Alignment.Center)
        ) {
            val stroke = 1.dp.toPx()
            drawLine(TextHint, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), stroke)
            drawLine(TextHint, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), stroke)
        }

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .height(pickerHeight)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.2f to Color.Black,
                            0.8f to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            item { Spacer(Modifier.height(itemHeight * (visibleItems / 2))) }

            items(items.size) { index ->
                val isSelected = index == centerItemIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = items[index].toString(),
                            fontSize = if (isSelected) 32.sp else 22.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Lime else TextHint
                        )
                        if (suffix.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = suffix,
                                fontSize = if (isSelected) 18.sp else 14.sp,
                                color = if (isSelected) White else TextHint,
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(itemHeight * (visibleItems / 2))) }
        }
    }
}
