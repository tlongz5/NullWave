package com.example.nullwave.utils

import android.content.Context
import android.content.SharedPreferences

object PreferenceUtils {
    private lateinit var preferences: SharedPreferences
    const val PREF_KEY = "NullWave"

    fun init(context: Context) {
        preferences = context.applicationContext.getSharedPreferences(PREF_KEY, Context.MODE_PRIVATE)
    }

    fun edit(operation: (SharedPreferences.Editor) -> Unit) {
        preferences.edit().also(operation).apply()
    }

    fun commit(operation: (SharedPreferences.Editor) -> Unit): Boolean =
        preferences.edit().also(operation).commit()

    fun clear() = edit { it.clear() }

    fun removeValue(key: String) = edit { it.remove(key) }

    fun setValue(key: String, value: Any?) = edit { editor ->
        when (value) {
            is String -> editor.putString(key, value)
            is Int -> editor.putInt(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Float -> editor.putFloat(key, value)
            is Long -> editor.putLong(key, value)
            else -> loge(BASE_TAG, "Unsupported type")
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getValue(key: String, defaultValue: T): T = when (defaultValue) {
        is String -> (preferences.getString(key, defaultValue) ?: defaultValue) as T
        is Int -> preferences.getInt(key, defaultValue) as T
        is Boolean -> preferences.getBoolean(key, defaultValue) as T
        is Float -> preferences.getFloat(key, defaultValue) as T
        is Long -> preferences.getLong(key, defaultValue) as T
        else -> defaultValue
    }
}
