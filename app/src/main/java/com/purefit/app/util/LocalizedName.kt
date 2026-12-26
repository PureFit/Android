package com.purefit.app.util

import android.content.Context
import java.util.Locale

fun isRussianLocale(context: Context): Boolean {
    val lang = context.resources.configuration.locales[0].language
    return lang == "ru"
}

fun localizedName(name: String, nameRu: String?, context: Context): String =
    if (isRussianLocale(context) && !nameRu.isNullOrBlank()) nameRu else name

fun localizedList(en: List<String>, ru: List<String>, context: Context): List<String> =
    if (isRussianLocale(context) && ru.isNotEmpty()) ru else en

/** Strip erroneous Cyrillic "B" that appears before "°" in some exercise names (e.g. "45B° side bend" -> "45° side bend") */
fun sanitizeExerciseName(name: String): String =
    name.replace(Regex("([0-9])B°")) { it.groupValues[1] + "°" }

/** Canonical display name: prefer nameRu, fall back to English with capitalized first letter, then sanitize encoding artifacts */
fun displayExerciseName(name: String, nameRu: String?): String {
    val chosen = nameRu?.takeIf { it.isNotBlank() }
        ?: name.replaceFirstChar { it.uppercase() }
    return sanitizeExerciseName(chosen)
}
