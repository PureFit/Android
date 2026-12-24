package com.purefit.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Accent & states (same in both themes) ────────────────────────
val Lime    = Color(0xFFCCF518)
val LimeDark = Color(0xFF9BBF00)
val Error   = Color(0xFFFF4D4D)
val Success = Color(0xFF4CAF50)

// ── Dark palette ─────────────────────────────────────────────────
private val DarkBackground    = Color(0xFF0A0A0A)
private val DarkSurface       = Color(0xFF141414)
private val DarkSurfaceVariant = Color(0xFF1E1E1E)
private val DarkCard          = Color(0xFF222222)
private val DarkOnBackground  = Color(0xFFFFFFFF)
private val DarkTextSecondary = Color(0xFF8A8A8A)
private val DarkTextHint      = Color(0xFF444444)

// ── Light palette ─────────────────────────────────────────────────
private val LightBackground    = Color(0xFFF6F6F3)
private val LightSurface       = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFEEEDEA)
private val LightCard          = Color(0xFFFFFFFF)
private val LightOnBackground  = Color(0xFF0D0D0D)
private val LightTextSecondary = Color(0xFF606060)
private val LightTextHint      = Color(0xFFB0B0A8)

// ── AppColors token set ───────────────────────────────────────────
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val card: Color,
    val onBackground: Color,
    val textSecondary: Color,
    val textHint: Color,
    // Level-3 separator (subtle divider lines)
    val divider: Color,
    val isDark: Boolean
)

fun darkAppColors() = AppColors(
    background     = DarkBackground,
    surface        = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    card           = DarkCard,
    onBackground   = DarkOnBackground,
    textSecondary  = DarkTextSecondary,
    textHint       = DarkTextHint,
    divider        = Color(0xFF1A1A1A),
    isDark         = true
)

fun lightAppColors() = AppColors(
    background     = LightBackground,
    surface        = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    card           = LightCard,
    onBackground   = LightOnBackground,
    textSecondary  = LightTextSecondary,
    textHint       = LightTextHint,
    divider        = Color(0xFFE0E0DC),
    isDark         = false
)

val LocalAppColors = staticCompositionLocalOf { darkAppColors() }

// ── Legacy aliases (kept for backward compat during migration) ────
val Black          get() = DarkBackground
val White          get() = DarkOnBackground
val Surface        get() = DarkSurface
val SurfaceVariant get() = DarkSurfaceVariant
val Card           get() = DarkCard
val TextSecondary  get() = DarkTextSecondary
val TextHint       get() = DarkTextHint
