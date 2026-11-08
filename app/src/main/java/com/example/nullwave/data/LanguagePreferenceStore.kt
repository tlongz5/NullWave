package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils

object LanguagePreferenceStore {
    fun selectedLanguage(): String? =
        PreferenceUtils.getValue("language", "")
            ?.let(::normalizeLanguageTag)
            ?.takeIf { it in SupportedLanguages }

    fun saveLanguage(language: String): Boolean {
        val normalized = normalizeLanguageTag(language)
        return normalized in SupportedLanguages && runCatching {
            PreferenceUtils.commit { it.putString("language", normalized) }
        }.getOrDefault(false)
    }

    fun normalizeLanguageTag(tag: String): String = when (tag.lowercase()) {
        "in" -> "id"
        else -> tag.lowercase()
    }

    val SupportedLanguages = setOf(
        "vi",
        "en",
        "zh",
        "es",
        "pt",
        "fr",
        "de",
        "ja",
        "ko",
        "ru",
        "id",
        "hi"
    )
}
