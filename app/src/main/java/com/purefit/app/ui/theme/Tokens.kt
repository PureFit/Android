package com.purefit.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp

// ── Spacing ───────────────────────────────────────────────────────
object Dimens {
    /** 4 dp */
    val xs       = 4.dp
    /** 8 dp */
    val sm       = 8.dp
    /** 12 dp */
    val md       = 12.dp
    /** 16 dp — default content margin */
    val base     = 16.dp
    /** 20 dp — screen-edge padding */
    val screenH  = 20.dp
    /** 24 dp */
    val xl       = 24.dp
    /** 32 dp */
    val xxl      = 32.dp
    /** 40 dp */
    val xxxl     = 40.dp
    /** 48 dp — minimum touch target */
    val touchTarget = 48.dp
}

// ── Corner radii ─────────────────────────────────────────────────
object Radius {
    /** 8 dp — badges, small chips */
    val sm   = 8.dp
    /** 12 dp — cards, buttons */
    val md   = 12.dp
    /** 16 dp — large cards */
    val lg   = 16.dp
    /** 20 dp — hero cards */
    val xl   = 20.dp
    /** 24 dp — bottom sheets, overlays */
    val xxl  = 24.dp
    /** 100 dp — pill / circle */
    val full = 100.dp
}

// ── Motion ────────────────────────────────────────────────────────
object Motion {
    /** 150 ms — micro-interactions, icon swaps */
    const val FAST  = 150
    /** 250 ms — most transitions */
    const val BASE  = 250
    /** 350 ms — shared element, full-screen transitions */
    const val SLOW  = 350

    /** Scale applied on press */
    const val PRESS_SCALE = 0.97f

    /** Decelerate into final position — exits, fades */
    val EaseOut = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    /** Accelerate from rest — enters, reveals */
    val EaseIn  = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)
    /** Standard — most UI moves */
    val Standard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Spring for gesture-driven moves (subtle bounce) */
    val springDefault = SpringSpec<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness    = Spring.StiffnessMedium
    )
    /** Spring for snappy, no-bounce transitions */
    val springSnappy = SpringSpec<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness    = Spring.StiffnessMediumLow
    )

    fun fast()  = tween<Float>(FAST,  easing = EaseOut)
    fun base()  = tween<Float>(BASE,  easing = Standard)
    fun slow()  = tween<Float>(SLOW,  easing = Standard)
}
