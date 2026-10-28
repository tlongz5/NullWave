package com.example.nullwave.ui.theme

import androidx.compose.material3.Typography as MaterialTypography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.nullwave.R

// Bundled static weights also work on Android 7, without a font provider or network request.
val OnboardingDisplayFont = FontFamily(
    Font(R.font.baloo_2_semibold, FontWeight.SemiBold),
    Font(R.font.baloo_2_bold, FontWeight.Bold),
    Font(R.font.baloo_2_extrabold, FontWeight.ExtraBold)
)

private val OnboardingBodyFont = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold)
)

private val DisplayStyle = TextStyle(
    fontFamily = OnboardingDisplayFont,
    fontWeight = FontWeight.ExtraBold,
    letterSpacing = (-0.3).sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

private val BodyStyle = TextStyle(
    fontFamily = OnboardingBodyFont,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

val OnboardingTypography = MaterialTypography(
    displayLarge = DisplayStyle.copy(fontSize = 54.sp, lineHeight = 62.sp),
    displayMedium = DisplayStyle.copy(fontSize = 44.sp, lineHeight = 52.sp),
    displaySmall = DisplayStyle.copy(fontSize = 36.sp, lineHeight = 44.sp),
    headlineLarge = DisplayStyle.copy(fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = DisplayStyle.copy(fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = DisplayStyle.copy(fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = DisplayStyle.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = BodyStyle.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    titleSmall = BodyStyle.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    bodyLarge = BodyStyle.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = BodyStyle.copy(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = BodyStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = BodyStyle.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    labelMedium = BodyStyle.copy(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
    labelSmall = BodyStyle.copy(
        fontSize = 10.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp
    )
)
