package com.purefit.app.ui.components

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.ui.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

// Step = 0.5 kg, range 30.0 - 250.0
private const val STEP = 0.5f
private val WEIGHT_RANGE = 30.0f..250.0f
private val TICK_COUNT = ((WEIGHT_RANGE.endInclusive - WEIGHT_RANGE.start) / STEP).roundToInt() + 1

private fun indexToWeight(index: Int) = WEIGHT_RANGE.start + index * STEP
private fun weightToIndex(kg: Float) = ((kg - WEIGHT_RANGE.start) / STEP).roundToInt().coerceIn(0, TICK_COUNT - 1)

@Composable
fun WeightRulerPicker(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = weightToIndex(value))
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Center item → selected weight
    val centerIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val closest = info.visibleItemsInfo.minByOrNull {
                abs(it.offset + it.size / 2 - viewportCenter)
            }
            closest?.index ?: weightToIndex(value)
        }
    }

    LaunchedEffect(centerIndex) {
        val w = indexToWeight(centerIndex)
        if (abs(w - value) > 0.01f) onValueChange(w)
    }

    var textValue by remember(value) { mutableStateOf("%.1f".format(value)) }
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Big weight display / manual input
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            BasicTextField(
                value = if (isFocused) textValue else "%.1f".format(value),
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    textValue = filtered
                    filtered.toFloatOrNull()?.let { f ->
                        if (f in WEIGHT_RANGE) onValueChange(f)
                    }
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold,
                    color = Lime,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(Lime),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .width(180.dp)
                    .onFocusChanged { isFocused = it.isFocused }
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "kg",
                fontSize = 28.sp,
                color = TextSecondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        if (!isFocused) {
            Text(
                "tap number to type manually",
                style = MaterialTheme.typography.labelSmall,
                color = TextHint
            )
        }

        Spacer(Modifier.height(24.dp))

        // Ruler
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            contentAlignment = Alignment.Center
        ) {
            // Center indicator line
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(72.dp)
                    .align(Alignment.Center)
            ) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawRect(Lime)
                }
            }

            LazyRow(
                state = listState,
                flingBehavior = flingBehavior,
                contentPadding = PaddingValues(horizontal = with(androidx.compose.ui.platform.LocalDensity.current) {
                    // center the first and last item — use composition local below
                    0.dp
                }),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.15f to Color.Black,
                                0.85f to Color.Black,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                // Left padding to center first item
                item { Spacer(Modifier.fillParentMaxWidth(0.5f)) }

                items(TICK_COUNT) { index ->
                    val isSelected = index == centerIndex
                    val isMajor = index % 2 == 0 // every 1kg
                    val weight = indexToWeight(index)
                    val showLabel = index % 4 == 0 // every 2kg

                    Column(
                        modifier = Modifier
                            .width(if (isMajor) 20.dp else 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        if (showLabel) {
                            Text(
                                text = "%.0f".format(weight),
                                fontSize = 10.sp,
                                color = if (isSelected) Lime else TextHint,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            Spacer(Modifier.height(4.dp))
                        } else {
                            Spacer(Modifier.height(18.dp))
                        }

                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(if (isSelected) 44.dp else if (isMajor) 32.dp else 20.dp)
                        ) {
                            drawRect(
                                color = when {
                                    isSelected -> Lime
                                    isMajor -> White.copy(alpha = 0.5f)
                                    else -> TextHint.copy(alpha = 0.4f)
                                }
                            )
                        }
                    }
                }

                // Right padding
                item { Spacer(Modifier.fillParentMaxWidth(0.5f)) }
            }
        }
    }
}
