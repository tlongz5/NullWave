package com.example.nullwave.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.nullwave.R

object OnboardingColors {
    val Navy = Color(0xFF1D263D)
    val Surface = Color(0xFF25314B)
    val White = Color(0xFFF7F9FF)
    val Muted = Color(0xFFB5C1DB)
    val Green = Color(0xFF94FF83)
    val Coral = Color(0xFFF6819D)
    val Blue = Color(0xFF79BAF2)
    val Outline = Color(0xFF3A4968)
}

private val OnboardingColorScheme = darkColorScheme(
    primary = OnboardingColors.Green,
    onPrimary = OnboardingColors.Navy,
    secondary = OnboardingColors.Coral,
    onSecondary = OnboardingColors.Navy,
    tertiary = OnboardingColors.Blue,
    background = OnboardingColors.Navy,
    onBackground = OnboardingColors.White,
    surface = OnboardingColors.Surface,
    onSurface = OnboardingColors.White,
    onSurfaceVariant = OnboardingColors.Muted,
    outline = OnboardingColors.Outline
)

// Shared brand material for onboarding and the everyday app.
@Composable
fun NullWaveBrandTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OnboardingColorScheme, typography = OnboardingTypography, content = content)
}

// for onboarding ( pre home )
@Composable
fun OnboardingBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    NullWaveBrandTheme {
        Box(modifier = modifier.fillMaxSize().background(OnboardingColors.Navy)) {
            Image(
                painter = painterResource(R.drawable.img_onboarding_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            content()
        }
    }
}

@Composable
fun NullWaveWordmark(modifier: Modifier = Modifier, fontSize: TextUnit = 28.sp) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = OnboardingColors.White)) { append("Null") }
            withStyle(SpanStyle(color = OnboardingColors.Green)) { append("Wave") }
        },
        modifier = modifier,
        fontFamily = OnboardingDisplayFont,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp
    )
}
