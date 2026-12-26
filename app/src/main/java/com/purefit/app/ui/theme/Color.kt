package com.purefit.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Accent (одинаковый в обеих темах) ────────────────────────────
val Lime       = Color(0xFFCCF71A)   // лайм-заливка / текст на нём #12160A
val LimeText   = Color(0xFF4E6300)   // лайм как цвет текста в светлой теме
val LimeDark   = Color(0xFF4E6300)   // обратная совместимость → LimeText
val Error      = Color(0xFFFF4D4D)
val Success    = Color(0xFF4CAF50)

// ── Мышцы — восстановление ────────────────────────────────────────
val MuscleReady   = Color(0xFFCCF71A)   // готовы (лайм)
val MuscleMedium  = Color(0xFFFFC24A)   // средне
val MuscleRest    = Color(0xFFFF7A3D)   // отдыхают (оранжевый)

// ── Мышцы — нагрузка (жёлтый → оранжевый → красный) ──────────────
val LoadLow    = Color(0xFFFFD84A)   // слабая нагрузка
val LoadMedium = Color(0xFFFF8A2A)   // средняя нагрузка
val LoadHigh   = Color(0xFFF23A2E)   // максимальная нагрузка

// ── Экран отдыха ──────────────────────────────────────────────────
val RestBlue      = Color(0xFF7DB8FF)
val RestBlueDark  = Color(0xFF0A1420)   // текст на синем фоне

// ── Тёмная палитра ───────────────────────────────────────────────
private val DarkBackground     = Color(0xFF0C0E0A)
private val DarkSurface        = Color(0xFF171A14)
private val DarkSurfaceVariant = Color(0xFF1F231B)   // чипы, круглые кнопки
private val DarkCard           = Color(0xFF171A14)
private val DarkCardButton     = Color(0xFF2B2F27)   // кнопка внутри карточки
private val DarkBottomBar      = Color(0xFF12150F)
private val DarkOnBackground   = Color(0xFFF2F4EC)
private val DarkTextSecondary  = Color(0xFFA5AB99)
private val DarkTextHint       = Color(0xFF555E4A)

// ── Светлая палитра ──────────────────────────────────────────────
private val LightBackground     = Color(0xFFF1F3EA)
private val LightSurface        = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE3E7D8)
private val LightCard           = Color(0xFFFFFFFF)
private val LightCardButton     = Color(0xFFE3E7D8)
private val LightBottomBar      = Color(0xFFFFFFFF)
private val LightOnBackground   = Color(0xFF12160A)
private val LightTextSecondary  = Color(0xFF5A6150)
private val LightTextHint       = Color(0xFF8E9882)

// ── Набор токенов AppColors ───────────────────────────────────────
data class AppColors(
    val background: Color,
    val screenBackground: Color, // transparent in gradient mode (gradient rendered once behind all screens)
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val cardButton: Color,     // кнопка / чип внутри карточки
    val bottomBar: Color,
    val onBackground: Color,
    val textSecondary: Color,
    val textHint: Color,
    val divider: Color,
    val isDark: Boolean
)

fun darkAppColors() = AppColors(
    background     = DarkBackground,
    screenBackground = DarkBackground,
    surface        = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    card           = DarkCard,
    cardButton     = DarkCardButton,
    bottomBar      = DarkBottomBar,
    onBackground   = DarkOnBackground,
    textSecondary  = DarkTextSecondary,
    textHint       = DarkTextHint,
    divider        = Color(0xFF252A1F),
    isDark         = true
)

fun lightAppColors() = AppColors(
    background     = LightBackground,
    screenBackground = LightBackground,
    surface        = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    card           = LightCard,
    cardButton     = LightCardButton,
    bottomBar      = LightBottomBar,
    onBackground   = LightOnBackground,
    textSecondary  = LightTextSecondary,
    textHint       = LightTextHint,
    divider        = Color(0xFFD8DDD0),
    isDark         = false
)

fun gradientAppColors() = AppColors(
    background     = Color(0xFF0F0B26),          // solid fallback for text color / non-overlay contexts
    screenBackground = Color(0xFF0F0B26),          // solid dark fallback; full gradient rendered by AppScreen wrapper
    surface        = Color(0xFF1A1631),          // sheets, windows, bottom panels
    surfaceVariant = Color(0x1CFFFFFF),          // white 11% — buttons and chips
    card           = Color(0x13FFFFFF),          // white 7.5% — regular cards
    cardButton     = Color(0x1CFFFFFF),          // white 11% — button/chip inside card
    bottomBar      = Color(0x99080612),          // #080612 at 60% opacity
    onBackground   = Color(0xFFF2F4EC),
    textSecondary  = Color(0xFFBDBaD2),          // #BDBAD2
    textHint       = Color(0xFF7A7890),
    divider        = Color(0x33FFFFFF),
    isDark         = true
)

val LocalAppColors = staticCompositionLocalOf { darkAppColors() }

// ── Устаревшие псевдонимы (оставлены для совместимости, удалить по ходу экранов) ──
val Black          get() = DarkBackground
val White          get() = DarkOnBackground
val Surface        get() = DarkSurface
val SurfaceVariant get() = DarkSurfaceVariant
val Card           get() = DarkCard
val TextSecondary  get() = DarkTextSecondary
val TextHint       get() = DarkTextHint
