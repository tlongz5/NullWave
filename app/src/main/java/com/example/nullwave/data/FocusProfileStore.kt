package com.example.nullwave.data

import com.example.nullwave.model.FocusProfile
import com.example.nullwave.utils.PreferenceUtils
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object FocusProfileStore {
    //use for update app when pre ver has unfamiliar fields
    private val json = Json { ignoreUnknownKeys = true }

    fun read(): FocusProfile? = runCatching {
        PreferenceUtils.getValue("answers", "").takeIf { it.isNotEmpty() }
            ?.let { json.decodeFromString<FocusProfile>(it) }
    }.getOrNull()

    fun hasEnteredHome(): Boolean = PreferenceUtils.getValue("has_entered_home", false) || read() != null

    fun markHomeEntered() = PreferenceUtils.setValue("has_entered_home", true)

    // save in local
    fun save(profile: FocusProfile): Boolean = runCatching {
        PreferenceUtils.commit { it.putString("answers", json.encodeToString(profile)) }
    }.getOrDefault(false)
}
