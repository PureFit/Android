package com.purefit.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp

// ── Отступы ───────────────────────────────────────────────────────
object Dimens {
    /** 4 dp */
    val xs       = 4.dp
    /** 8 dp */
    val sm       = 8.dp
    /** 12 dp */
    val md       = 12.dp
    /** 16 dp */
    val base     = 16.dp
    /** 20 dp — поля экрана */
    val screenH  = 20.dp
    /** 24 dp */
    val xl       = 24.dp
    /** 32 dp */
    val xxl      = 32.dp
    /** 40 dp */
    val xxxl     = 40.dp
    /** 48 dp — минимальная зона нажатия */
    val touchTarget = 48.dp
}

// ── Радиусы скругления (по DESIGN.md) ────────────────────────────
object Radius {
    /** 8 dp — мелкие бейджи, теги */
    val sm      = 8.dp
    /** 12 dp — внутренние элементы */
    val md      = 12.dp
    /** 22 dp — стандартная карточка */
    val card    = 22.dp
    /** 28 dp — большая / hero карточка */
    val cardLg  = 28.dp
    /** 20 dp — главная кнопка CTA */
    val button  = 20.dp
    /** 100 dp — чип, таблетка */
    val chip    = 100.dp
    /** 32 dp — шторка (bottom sheet), только сверху */
    val sheet   = 32.dp

    // Обратная совместимость (старые имена → до переименования экранов)
    val lg   = 16.dp
    val xl   = card    // 22 dp
    val full = chip    // 100 dp
}

// ── Анимации ──────────────────────────────────────────────────────
object Motion {
    /** 150 мс — микровзаимодействия */
    const val FAST  = 150
    /** 280 мс — вкладки */
    const val TABS  = 280
    /** 300 мс — большинство переходов */
    const val BASE  = 300
    /** 380 мс — шторки, shared element */
    const val SHEET = 380

    /** Масштаб при нажатии */
    const val PRESS_SCALE = 0.96f

    val EaseOut  = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    val EaseIn   = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)
    val Standard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    val springDefault = SpringSpec<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness    = Spring.StiffnessMedium
    )
    val springSnappy = SpringSpec<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness    = Spring.StiffnessMediumLow
    )

    fun fast()  = tween<Float>(FAST,  easing = EaseOut)
    fun base()  = tween<Float>(BASE,  easing = Standard)
    fun sheet() = tween<Float>(SHEET, easing = Standard)
}
