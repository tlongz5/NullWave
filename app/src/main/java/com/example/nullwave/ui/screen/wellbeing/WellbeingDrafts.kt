package com.example.nullwave.ui.screen.wellbeing

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.nullwave.R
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
    val study: Boolean = false,
    @param:DrawableRes val logoRes: Int? = null
)

val PreviewApps = listOf(
    SelectableApp("com.zhiliaoapp.musically", "TikTok", "♪", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_tiktok),
    SelectableApp("com.instagram.android", "Instagram", "◎", Color(0xFFF6819D), logoRes = R.drawable.ic_social_instagram),
    SelectableApp("com.google.android.youtube", "YouTube", "▶", Color(0xFFFF7F85), logoRes = R.drawable.ic_social_youtube),
    SelectableApp("com.facebook.katana", "Facebook", "f", Color(0xFF79BAF2), logoRes = R.drawable.ic_social_facebook)
)

private val DeclaredSocialApps = listOf(
    // TikTok variants
    SelectableApp("com.zhiliaoapp.musically.go", "TikTok Lite", "♪", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_tiktok),
    SelectableApp("com.ss.android.ugc.trill", "TikTok", "♪", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_tiktok),
    // Douyin
    SelectableApp("com.ss.android.ugc.aweme", "Douyin", "♪", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_douyin),
    SelectableApp("com.ss.android.ugc.aweme.lite", "Douyin Lite", "♪", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_douyin),
    // YouTube variants
    SelectableApp("app.revanced.android.youtube", "YouTube ReVanced", "▶", Color(0xFFFF7F85), logoRes = R.drawable.ic_social_youtube),
    SelectableApp("app.rvx.android.youtube", "YouTube RVX", "▶", Color(0xFFFF7F85), logoRes = R.drawable.ic_social_youtube),
    // Meta variants
    SelectableApp("com.instagram.lite", "Instagram Lite", "◎", Color(0xFFF6819D), logoRes = R.drawable.ic_social_instagram),
    SelectableApp("com.instagram.barcelona", "Threads", "@", Color(0xFFD8DEE9), logoRes = R.drawable.ic_social_threads),
    SelectableApp("com.facebook.lite", "Facebook Lite", "f", Color(0xFF79BAF2), logoRes = R.drawable.ic_social_facebook),
    SelectableApp("com.facebook.orca", "Messenger", "⚡", Color(0xFF6B8CFF), logoRes = R.drawable.ic_social_messenger),
    // Editing & social feeds
    SelectableApp("com.lemon.lvoverseas", "CapCut", "✂", Color(0xFF5ADBD3), logoRes = R.drawable.ic_social_capcut),
    SelectableApp("com.bd.nproject", "TikTok Notes", "✎", Color(0xFF16C98D), logoRes = R.drawable.ic_social_notes),
    SelectableApp("com.zing.zalo", "Zalo", "Z", Color(0xFF4CA8FF), logoRes = R.drawable.ic_social_zalo),
    SelectableApp("com.snapchat.android", "Snapchat", "◔", Color(0xFFFFEA00), logoRes = R.drawable.ic_social_snapchat),
    SelectableApp("com.twitter.android", "X", "𝕏", Color(0xFFB4B6D6), logoRes = R.drawable.ic_social_x),
    SelectableApp("com.reddit.frontpage", "Reddit", "R", Color(0xFFFF6D3B), logoRes = R.drawable.ic_social_reddit)
)

fun packageLookupCandidates(packageName: String): List<String> = when (packageName) {
    "com.zhiliaoapp.musically" -> listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go")
    "com.ss.android.ugc.aweme" -> listOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite")
    "com.instagram.android" -> listOf("com.instagram.android", "com.instagram.lite")
    "com.google.android.youtube" -> listOf("com.google.android.youtube", "app.revanced.android.youtube", "app.rvx.android.youtube")
    "com.facebook.katana" -> listOf("com.facebook.katana", "com.facebook.lite")
    else -> listOf(packageName)
}

fun appForPackage(packageName: String, catalog: List<SelectableApp> = emptyList()): SelectableApp =
    catalog.firstOrNull { it.packageName == packageName }
        ?: PreviewApps.firstOrNull { it.packageName == packageName }
        ?: DeclaredSocialApps.firstOrNull { it.packageName == packageName }
        ?: SelectableApp(
            packageName,
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() },
            packageName.substringAfterLast('.').firstOrNull()?.uppercase() ?: "•",
            Color(0xFF79BAF2)
        )
