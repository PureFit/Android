package com.purefit.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.purefit.app.R

// ── Google Fonts провайдер ────────────────────────────────────────
// Если шрифты не грузятся: Tools → More Fonts → выбери "Onest" →
// Android Studio пересоздаст res/values/font_certs.xml с правильными сертами.
private val fontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage   = "com.google.android.gms",
    certificates      = R.array.com_google_android_gms_fonts_certs
)

private val onestFont              = GoogleFont("Onest")
private val sofiaSansCondensedFont = GoogleFont("Sofia Sans Extra Condensed")

// ── Onest — основной шрифт интерфейса ────────────────────────────
val OnestFamily = FontFamily(
    Font(googleFont = onestFont, fontProvider = fontProvider, weight = FontWeight.Normal),
    Font(googleFont = onestFont, fontProvider = fontProvider, weight = FontWeight.Medium),
    Font(googleFont = onestFont, fontProvider = fontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = onestFont, fontProvider = fontProvider, weight = FontWeight.Bold),
    Font(googleFont = onestFont, fontProvider = fontProvider, weight = FontWeight.ExtraBold),
)

// ── Sofia Sans Extra Condensed — крупные цифры и названия ────────
val SofiaSansFamily = FontFamily(
    Font(googleFont = sofiaSansCondensedFont, fontProvider = fontProvider, weight = FontWeight.ExtraBold),
    Font(googleFont = sofiaSansCondensedFont, fontProvider = fontProvider, weight = FontWeight.Bold),
)

// ── Крупные числа (таймер, вес, повторы) — Sofia Sans ────────────
/** 96–210 sp — гигантский таймер плеера */
val NumHero = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 120.sp,
    lineHeight    = 120.sp,
    letterSpacing = (-2).sp
)
/** 48 sp — большой таймер / большая статистика */
val NumDisplayLarge = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 48.sp,
    lineHeight    = 52.sp,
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
/** 24 sp — числа в карточках, отсчёт отдыха */
val NumHeadline = TextStyle(
    fontFamily    = SofiaSansFamily,
    fontWeight    = FontWeight.ExtraBold,
    fontSize      = 24.sp,
    lineHeight    = 28.sp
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
    // Заголовок экрана (26–28 sp / 800)
    displayLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.ExtraBold,
        fontSize      = 28.sp,
        lineHeight    = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    // Крупный заголовок внутри экрана
    headlineLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 26.sp,
        lineHeight    = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    // Подзаголовок раздела (17 sp / 700)
    headlineMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.Bold,
        fontSize      = 17.sp,
        lineHeight    = 22.sp
    ),
    // Название карточки
    titleLarge = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.SemiBold,
        fontSize      = 16.sp,
        lineHeight    = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily    = OnestFamily,
        fontWeight    = FontWeight.SemiBold,
        fontSize      = 15.sp,
        lineHeight    = 20.sp
    ),
    // Основной текст (15–16 sp)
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
