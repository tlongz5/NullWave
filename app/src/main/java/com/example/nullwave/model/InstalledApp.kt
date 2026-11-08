package com.example.nullwave.model

import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap

data class InstalledApp(
    val appName: String,
    val packageName: String,
    val icon: Drawable,
    val iconBitmap: ImageBitmap? = null,
    val isBlocked: Boolean = false,
    val timeLimitMinutes: Int = 0
)
