package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils

object LanguagePreferenceStore {
    fun selectedLanguage(): String? =
        PreferenceUtils.getValue("language", "").takeIf { it in SupportedLanguages }

    fun saveLanguage(language: String): Boolean = language in SupportedLanguages && runCatching {
        PreferenceUtils.commit { it.putString("language", language) }
    }.getOrDefault(false)

    val SupportedLanguages = setOf("en", "vi")
}
