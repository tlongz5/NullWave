package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

@Serializable
data class ReelsGoalDraft(
    val packages: List<String> = listOf(
        "com.zhiliaoapp.musically",
        "com.instagram.android",
        "com.google.android.youtube"
    ),
    val views: Int = 20,
    val minutes: Int = 15
)

data class SelectableApp(
    val packageName: String,
    val name: String,
    val letter: String,
    val color: Color,
    val icon: ImageBitmap? = null,
    val study: Boolean = false
)

val PreviewApps = listOf(
    SelectableApp("com.zhiliaoapp.musically", "TikTok", "♪", Color(0xFF5ADBD3)),
    SelectableApp("com.instagram.android", "Instagram", "◎", Color(0xFFF6819D)),
    SelectableApp("com.google.android.youtube", "YouTube", "▶", Color(0xFFFF7F85)),
    SelectableApp("com.facebook.katana", "Facebook", "f", Color(0xFF79BAF2))
)

fun appForPackage(packageName: String, catalog: List<SelectableApp> = emptyList()): SelectableApp =
    catalog.firstOrNull { it.packageName == packageName }
        ?: PreviewApps.firstOrNull { it.packageName == packageName }
        ?: SelectableApp(packageName, packageName.substringAfterLast('.'), "•", Color(0xFF79BAF2))
