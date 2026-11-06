package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

@Serializable
data class FocusPlanDraft(
    val name: String = "",
    val packages: List<String> = emptyList(),
    val allowOnly: Boolean = false,
    val minutes: Int = 25,
    val scheduled: Boolean = false,
    val startMinute: Int = 19 * 60 + 30,
    val days: List<Int> = listOf(0, 1, 2, 3, 4)
)

@Serializable
data class DailyLimitDraft(val packageName: String, val minutes: Int = 30)

@Serializable
data class ReelsGoalDraft(val packages: List<String> = listOf("com.instagram.android"), val views: Int = 20, val minutes: Int = 15)

@Serializable
data class WellbeingDrafts(
    val focus: FocusPlanDraft? = null,
    val limits: List<DailyLimitDraft> = emptyList(),
    val reels: ReelsGoalDraft? = null
)

/** Temporary UI drafts for previewing the setup flow. */
class WellbeingUiState {
    var drafts by mutableStateOf(WellbeingDrafts())
}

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
    SelectableApp("com.facebook.katana", "Facebook", "f", Color(0xFF79BAF2)),
    SelectableApp("com.android.chrome", "Chrome", "C", Color(0xFFFFD288), study = true),
    SelectableApp("com.google.android.apps.docs", "Google Drive", "△", Color(0xFF94FF83), study = true),
    SelectableApp("com.google.android.keep", "Keep Notes", "K", Color(0xFFFFD288), study = true),
    SelectableApp("com.spotify.music", "Spotify", "≋", Color(0xFF94FF83))
)

fun appForPackage(packageName: String, catalog: List<SelectableApp> = emptyList()): SelectableApp =
    catalog.firstOrNull { it.packageName == packageName }
        ?: PreviewApps.firstOrNull { it.packageName == packageName }
        ?: SelectableApp(packageName, packageName.substringAfterLast('.'), "•", Color(0xFF79BAF2))
