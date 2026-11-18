package com.example.nullwave.utils

import android.util.Log
import com.example.nullwave.BuildConfig

const val BASE_TAG = "DEBUG_APP"

// Automatically true for debug builds and false for release builds.
val DEBUG_APP: Boolean = BuildConfig.DEBUG

fun logd(tag: String, msg: String) {
    if (DEBUG_APP) Log.d(tag, msg)
}

fun logd(msg: String) {
    if (DEBUG_APP) Log.d(BASE_TAG, msg)
}

inline fun logd(tag: String, msg: () -> String) {
    if (DEBUG_APP) Log.d(tag, msg())
}

inline fun logw(tag: String, throwable: Throwable? = null, msg: () -> String) {
    if (DEBUG_APP) {
        if (throwable != null) Log.w(tag, msg(), throwable) else Log.w(tag, msg())
    }
}

fun loge(tag: String, msg: String) {
    if (DEBUG_APP) Log.e(tag, msg)
}

inline fun loge(tag: String, throwable: Throwable? = null, msg: () -> String) {
    if (DEBUG_APP) {
        if (throwable != null) Log.e(tag, msg(), throwable) else Log.e(tag, msg())
    }
}
