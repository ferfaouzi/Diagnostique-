package com.autoexpert.diagnostic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.autoexpert.engine.Txt

/** Current UI language: "fr", "en" or "ar". */
val LocalLang = staticCompositionLocalOf { "fr" }

/** Inline translation: French, English, Arabic side by side in the code. */
@Composable
@ReadOnlyComposable
fun tr(fr: String, en: String, ar: String): String = Txt(fr, en, ar).get(LocalLang.current)

@Composable
@ReadOnlyComposable
fun Txt.t(): String = get(LocalLang.current)

fun resolveLanguage(setting: String, systemLanguage: String): String = when (setting) {
    "fr", "en", "ar" -> setting
    else -> when (systemLanguage) { "ar" -> "ar"; "en" -> "en"; else -> "fr" }
}
