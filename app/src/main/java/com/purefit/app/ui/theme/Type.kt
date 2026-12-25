package com.purefit.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.purefit.app.R

// ── Onest — основной шрифт интерфейса (локальные файлы) ──────────
val OnestFamily = FontFamily(
    Font(R.font.onest_regular,   weight = FontWeight.Normal),
    Font(R.font.onest_medium,    weight = FontWeight.Medium),
    Font(R.font.onest_semibold,  weight = FontWeight.SemiBold),
    Font(R.font.onest_bold,      weight = FontWeight.Bold),
    Font(R.font.onest_extrabold, weight = FontWeight.ExtraBold),
)

// ── Sofia Sans Extra Condensed — крупные цифры и названия ────────
val SofiaSansFamily = FontFamily(
    Font(R.font.sofia_sans_extra_condensed_extrabold, weight = FontWeight.ExtraBold),
    Font(R.font.sofia_sans_extra_condensed_extrabold, weight = FontWeight.Bold),
)

// ── Крупные числа (таймер, вес, повторы) — Sofia Sans ────────────
/** 210 sp — гигантский таймер отдыха/интервала */
val NumHero = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 210.sp,
    lineHeight    = (210 * 0.85).sp,
    letterSpacing = 0.sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim      = LineHeightStyle.Trim.Both
    )
)
/** 60 sp — большое число в итогах / статистике */
val NumDisplayLarge = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 60.sp,
    lineHeight    = 60.sp,
    letterSpacing = (-1).sp
)
/** 36 sp — вес / повторы в плеере */
val NumDisplayMedium = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 36.sp,
    lineHeight    = 40.sp,
    letterSpacing = (-0.5).sp
)
/** 28 sp — числа в карточках, отсчёт отдыха */
val NumHeadline = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 28.sp,
    lineHeight    = 32.sp
)
/** 50 sp — название тренировки на главной / в карточке */
val NumWorkoutTitle = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 50.sp,
    lineHeight    = (50 * 0.9).sp,
    letterSpacing = 0.sp
)
/** 36 sp — название тренировки в списке */
val NumWorkoutTitleSmall = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 36.sp,
    lineHeight    = (36 * 0.9).sp,
    letterSpacing = 0.sp
)
/** 16 sp — маленькие числа строки */
val NumLabel = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.Bold,
    fontSize      = 16.sp,
    lineHeight    = 20.sp
)

// Обратная совместимость: старые имена указывают на новые стили
@Deprecated("Используй NumDisplayLarge")
val MonoDisplayLarge  = NumDisplayLarge
@Deprecated("Используй NumDisplayMedium")
val MonoDisplayMedium = NumDisplayMedium
@Deprecated("Используй NumHeadline")
val MonoHeadlineMedium = NumHeadline
@Deprecated("Используй NumLabel")
val MonoLabelMedium   = NumLabel

// ── Material3 Typography — Onest для всего интерфейса ────────────
val Typography = Typography(
    // Заголовок экрана (26 sp / 800, межбуквенный −0,02em)
    displayLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.ExtraBold,
        fontSize      = 26.sp,
        lineHeight    = 30.sp,
        letterSpacing = (-0.52).sp
    ),
    // Крупный заголовок внутри экрана
    headlineLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 24.sp,
        lineHeight    = 28.sp,
        letterSpacing = (-0.5).sp
    ),
    // Подзаголовок раздела (17 sp / 700)
    headlineMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 17.sp,
        lineHeight    = 22.sp
    ),
    // Имя в строке (16 sp / 700)
    titleLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 16.sp,
        lineHeight    = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.SemiBold,
        fontSize      = 15.sp,
        lineHeight    = 20.sp
    ),
    // Основной текст (15–16 sp / 400)
    bodyLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Normal,
        fontSize      = 16.sp,
        lineHeight    = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Normal,
        fontSize      = 15.sp,
        lineHeight    = 22.sp
    ),
    // Кнопка (16–17 sp / 700)
    bodySmall = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 17.sp,
        lineHeight    = 20.sp
    ),
    // Подписи (13–14 sp)
    labelLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.SemiBold,
        fontSize      = 14.sp,
        lineHeight    = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Medium,
        fontSize      = 13.sp,
        lineHeight    = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Medium,
        fontSize      = 12.sp,
        lineHeight    = 14.sp
    )
)
