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
