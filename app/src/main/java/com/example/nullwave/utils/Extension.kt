package com.example.nullwave.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import android.widget.Toast
import androidx.annotation.RawRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.dropUnlessResumed
import java.io.IOException
import java.util.Locale

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

fun showToast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

@Composable
fun rememberDebouncedClick(
    debounceTime: Long = 500L,
    onClick: () -> Unit
): () -> Unit {

    var lastClickTime by remember { mutableStateOf<Long?>(null) }
    val currentOnClick by rememberUpdatedState(onClick)

    return remember(debounceTime) {
        {
            val currentTime = SystemClock.elapsedRealtime()
            val previousTime = lastClickTime
            if (previousTime == null || currentTime - previousTime >= debounceTime) {
                lastClickTime = currentTime
                currentOnClick()
            }
        }
    }
}

fun getJsonFromRaw(context: Context, @RawRes resourceId: Int): String? {
    return try {
        // Mở file từ res/raw và đọc toàn bộ nội dung thành String
        context.resources.openRawResource(resourceId).bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}


fun Context.setAppLocale(languageCode: String): Context {
    val localeList = LocaleListCompat.forLanguageTags(languageCode)
    AppCompatDelegate.setApplicationLocales(localeList)

    val locale = Locale(languageCode)
    Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    resources.updateConfiguration(config, resources.displayMetrics)
    return createConfigurationContext(config)
}

fun Context.openAppInStore() {
    val intent = Intent(Intent.ACTION_VIEW)
    try {
        val intent = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri())
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        this.startActivity(intent)
    }catch (e: Exception){
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            "https://play.google.com/store/apps/details?id=$packageName".toUri()
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(webIntent)
    }

}

fun Context.shareApp() {
    val intent = Intent(Intent.ACTION_SEND)
    val shareBody = "Check out this amazing app: https://play.google.com/store/apps/details?id=$packageName"
    intent.type = "text/plain"
    intent.putExtra(Intent.EXTRA_SUBJECT, "Share App")
    intent.putExtra(Intent.EXTRA_TEXT, shareBody)
    this.startActivity(Intent.createChooser(intent, "Share App"))
}

@Composable
fun rememberOpenStoreAction(): () -> Unit {
    val context = LocalContext.current
    return { context.openAppInStore() }
}

@Composable
fun rememberShareAppAction(): () -> Unit {
    val context = LocalContext.current
    return { context.shareApp() }
}
