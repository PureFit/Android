package com.purefit.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Animated gradient background: deep purple base (#160D30) with four soft radial glow circles
 * that slowly drift. Shared across all tabs — place once in MainScreen above the Scaffold.
 *
 * Circle specs (positions are left/top + size in dp on a 390×844 canvas):
 *  - #6A35EA purple  : left=-200, top=-140, size=600
 *  - #8A2FB8 magenta : left=160,  top=-120, size=460
 *  - #4E6B00 green   : left=120,  top=330,  size=520
 *  - #1F4FA8 blue    : left=-160, top=480,  size=520
 *
 * Each circle fades from its color at center to transparent at 68% of radius.
 * Drift animations: 16–20 s per pass, reverse loop.
 */
@Composable
fun AnimatedGradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val t = rememberInfiniteTransition(label = "grad_bg")

    // Drift offsets for each circle (in dp). Different periods give organic, non-repeating motion.
    val x1 = t.animateFloat(-12f, 28f, infiniteRepeatable(tween(17300, easing = LinearEasing), RepeatMode.Reverse), label = "x1")
    val y1 = t.animateFloat(-18f, 22f, infiniteRepeatable(tween(19100, easing = LinearEasing), RepeatMode.Reverse), label = "y1")
    val x2 = t.animateFloat(-22f, 14f, infiniteRepeatable(tween(16200, easing = LinearEasing), RepeatMode.Reverse), label = "x2")
    val y2 = t.animateFloat(-10f, 24f, infiniteRepeatable(tween(20300, easing = LinearEasing), RepeatMode.Reverse), label = "y2")
    val x3 = t.animateFloat(-26f, 16f, infiniteRepeatable(tween(18100, easing = LinearEasing), RepeatMode.Reverse), label = "x3")
    val y3 = t.animateFloat(-14f, 20f, infiniteRepeatable(tween(17600, easing = LinearEasing), RepeatMode.Reverse), label = "y3")
    val x4 = t.animateFloat(-16f, 24f, infiniteRepeatable(tween(19700, easing = LinearEasing), RepeatMode.Reverse), label = "x4")
    val y4 = t.animateFloat(-22f, 12f, infiniteRepeatable(tween(16800, easing = LinearEasing), RepeatMode.Reverse), label = "y4")

    Box(
        modifier = modifier.drawBehind {
            // Base fill
            drawRect(Color(0xFF160D30))

            val d = density

            // Helper — draw a soft radial glow. baseCx/baseCy are in dp (from top-left).
            // The gradient goes: color (alpha=0.6) at center → transparent at 68% → transparent at radius edge.
            fun glow(color: Color, baseCxDp: Float, baseCyDp: Float, dxDp: Float, dyDp: Float, radiusDp: Float) {
                val cx = (baseCxDp + dxDp) * d
                val cy = (baseCyDp + dyDp) * d
                val r  = radiusDp * d
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f    to color.copy(alpha = 0.6f),
                            0.68f to Color.Transparent,
                            1f    to Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }

            // Circle specs: center = (left + size/2, top + size/2), radius = size/2
            glow(Color(0xFF6A35EA), (-200 + 300).toFloat(), (-140 + 300).toFloat(), x1.value, y1.value, 300f)
            glow(Color(0xFF8A2FB8), (160  + 230).toFloat(), (-120 + 230).toFloat(), x2.value, y2.value, 230f)
            glow(Color(0xFF4E6B00), (120  + 260).toFloat(), (330  + 260).toFloat(), x3.value, y3.value, 260f)
            glow(Color(0xFF1F4FA8), (-160 + 260).toFloat(), (480  + 260).toFloat(), x4.value, y4.value, 260f)
        }
    ) {
        content()
    }
}

/**
 * New deep blue-purple-to-black animated background.
 * Base gradient: #0F0B26 → #0A0818 (55%) → #060510.
 * Over it: 4 soft radial glow circles at combined 80% opacity (each center alpha = 0.48f).
 *
 * Circle specs (center = left+size/2, top+size/2, radius = size/2):
 *  - #4A2BD6 purple  : center=(90, 70),   radius=280
 *  - #1F3FB0 blue    : center=(380, 110),  radius=230
 *  - #3A1A8C dark-purple: center=(90, 680), radius=260
 *  - #14296E navy    : center=(390, 740),  radius=220
 *
 * When animate=false (player, entry sheets) the circles are static.
 */
@Composable
fun DeepAnimatedBackground(
    animate: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val t = rememberInfiniteTransition(label = "deep_bg")

    // Always create animated values (composable call rules require unconditional invocation).
    // When animate=false the values still run but we pass 0 drift to the draw call.
    val x1 = t.animateFloat(-15f, 20f, infiniteRepeatable(tween(17300, easing = LinearEasing), RepeatMode.Reverse), label = "dx1")
    val y1 = t.animateFloat(-18f, 22f, infiniteRepeatable(tween(19100, easing = LinearEasing), RepeatMode.Reverse), label = "dy1")
    val x2 = t.animateFloat(-22f, 14f, infiniteRepeatable(tween(16200, easing = LinearEasing), RepeatMode.Reverse), label = "dx2")
    val y2 = t.animateFloat(-10f, 24f, infiniteRepeatable(tween(20300, easing = LinearEasing), RepeatMode.Reverse), label = "dy2")
    val x3 = t.animateFloat(-26f, 16f, infiniteRepeatable(tween(18100, easing = LinearEasing), RepeatMode.Reverse), label = "dx3")
    val y3 = t.animateFloat(-14f, 20f, infiniteRepeatable(tween(17600, easing = LinearEasing), RepeatMode.Reverse), label = "dy3")
    val x4 = t.animateFloat(-16f, 24f, infiniteRepeatable(tween(19700, easing = LinearEasing), RepeatMode.Reverse), label = "dx4")
    val y4 = t.animateFloat(-22f, 12f, infiniteRepeatable(tween(16800, easing = LinearEasing), RepeatMode.Reverse), label = "dy4")

    Box(
        modifier = modifier.drawBehind {
            // ── Base vertical gradient ───────────────────────────────────────
            val baseGradient = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF0F0B26),
                    0.55f to Color(0xFF0A0818),
                    1.00f to Color(0xFF060510)
                ),
                startY = 0f,
                endY = size.height
            )
            drawRect(brush = baseGradient)

            val d = density

            // Each circle: center alpha = 0.6 × 0.8 = 0.48 to achieve combined 80% opacity layer
            fun deepGlow(color: Color, baseCxDp: Float, baseCyDp: Float, dxDp: Float, dyDp: Float, radiusDp: Float) {
                val cx = (baseCxDp + dxDp) * d
                val cy = (baseCyDp + dyDp) * d
                val r  = radiusDp * d
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f    to color.copy(alpha = 0.48f),
                            0.68f to Color.Transparent,
                            1f    to Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }

            // Circle specs: center=(left+size/2, top+size/2), radius=size/2
            // When animate=false, pass 0 drift so circles stay static.
            val dx1 = if (animate) x1.value else 0f
            val dy1 = if (animate) y1.value else 0f
            val dx2 = if (animate) x2.value else 0f
            val dy2 = if (animate) y2.value else 0f
            val dx3 = if (animate) x3.value else 0f
            val dy3 = if (animate) y3.value else 0f
            val dx4 = if (animate) x4.value else 0f
            val dy4 = if (animate) y4.value else 0f
            // #4A2BD6: left=-190, top=-210, size=560 → center=(90, 70), r=280
            deepGlow(Color(0xFF4A2BD6), 90f, 70f, dx1, dy1, 280f)
            // #1F3FB0: left=150, top=-120, size=460 → center=(380, 110), r=230
            deepGlow(Color(0xFF1F3FB0), 380f, 110f, dx2, dy2, 230f)
            // #3A1A8C: left=-170, top=420, size=520 → center=(90, 680), r=260
            deepGlow(Color(0xFF3A1A8C), 90f, 680f, dx3, dy3, 260f)
            // #14296E: left=170, top=520, size=440 → center=(390, 740), r=220
            deepGlow(Color(0xFF14296E), 390f, 740f, dx4, dy4, 220f)
        }
    ) {
        content()
    }
}

/**
 * Gradient workout card background modifier for the main home-screen workout card.
 *
 * Gradient at 112°: #CCF71A(0–34%) → #EDF3B0(48%) → #D9C6FF(62%) → #A47BFF(82%) → #8250F5(100%).
 * The gradient layer is 1.5× the card width, animating left/right over 8 s (Reverse loop).
 * Text should use Color(0xFF12160A) — it sits on the lime portion which is always on the leading edge.
 *
 * Usage: apply as `modifier = Modifier.gradientCardBackground()` on a Box that is already clipped
 * to 28 dp rounded corners.
 */
fun Modifier.gradientCardBackground(
    shiftState: State<Float>
): Modifier = this.drawBehind {
    val W = size.width
    val gradW = W * 1.5f
    val shiftX = shiftState.value * W * 0.5f   // 0 → 0.5W

    // 112° clockwise from north in screen (y-down):
    //   dx = sin(112°) ≈ 0.9272, dy = -cos(112°) ≈ 0.3746  (positive dy = downward)
    val angleRad = 112.0 * Math.PI / 180.0
    val dx = sin(angleRad).toFloat()
    val dy = (-cos(angleRad)).toFloat()

    // Center of gradient layer shifts with animation
    val cx = gradW / 2f - shiftX
    val cy = size.height / 2f

    // Generous half-length to ensure full coverage at this angle
    val halfLen = sqrt(gradW * gradW + size.height * size.height)

    val colorStops = arrayOf(
        0.00f to Color(0xFFCCF71A),
        0.34f to Color(0xFFCCF71A),
        0.48f to Color(0xFFEDF3B0),
        0.62f to Color(0xFFD9C6FF),
        0.82f to Color(0xFFA47BFF),
        1.00f to Color(0xFF8250F5)
    )

    drawRect(
        brush = Brush.linearGradient(
            colorStops = colorStops,
            start = Offset(cx - dx * halfLen, cy - dy * halfLen),
            end   = Offset(cx + dx * halfLen, cy + dy * halfLen)
        )
    )
}
