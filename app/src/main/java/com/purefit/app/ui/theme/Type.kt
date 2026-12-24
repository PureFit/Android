package com.purefit.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── Monospace number styles (weight/reps/timer) ───────────────────
/** 48 sp — workout timer, large stats */
val MonoDisplayLarge = TextStyle(
    fontFamily   = FontFamily.Monospace,
    fontWeight   = FontWeight.Bold,
    fontSize     = 48.sp,
    lineHeight   = 52.sp,
    letterSpacing = (-0.5).sp
)
/** 36 sp — set weight / reps in player */
val MonoDisplayMedium = TextStyle(
    fontFamily   = FontFamily.Monospace,
    fontWeight   = FontWeight.Bold,
    fontSize     = 36.sp,
    lineHeight   = 40.sp,
    letterSpacing = (-0.5).sp
)
/** 24 sp — inline stats, rest countdown preview */
val MonoHeadlineMedium = TextStyle(
    fontFamily   = FontFamily.Monospace,
    fontWeight   = FontWeight.SemiBold,
    fontSize     = 24.sp,
    lineHeight   = 28.sp
)
/** 16 sp — small inline numbers */
val MonoLabelMedium = TextStyle(
    fontFamily   = FontFamily.Monospace,
    fontWeight   = FontWeight.Medium,
    fontSize     = 16.sp,
    lineHeight   = 20.sp
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.5.sp
    )
)
