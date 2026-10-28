package com.example.nullwave.ui.screen.intro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.R
import com.example.nullwave.nav.IntroRoute
import com.example.nullwave.nav.QuizScanRoute
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors

@Composable
fun IntroScreen(navController: NavController, modifier: Modifier = Modifier) {
    IntroContent(
        onStartAssessment = {
            navController.navigate(QuizScanRoute) {
                popUpTo(IntroRoute) { inclusive = true }
                launchSingleTop = true
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun IntroContent(onStartAssessment: () -> Unit, modifier: Modifier = Modifier) {
    var navigating by remember { mutableStateOf(false) }

    OnboardingBackground(modifier) {
        Column(
            modifier = Modifier.safeDrawingPadding().widthIn(max = 520.dp)
                .fillMaxSize().align(Alignment.Center)
        ) {
            NullWaveWordmark(Modifier.padding(horizontal = 24.dp, vertical = 18.dp))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val contentHeight = maxHeight
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .heightIn(min = contentHeight).padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .height((contentHeight * 0.53f).coerceIn(180.dp, 360.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_synap_quiz),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.widthIn(max = 340.dp).fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(R.string.intro_questions_eyebrow),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnboardingColors.Coral,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = OnboardingColors.White)) {
                                append(stringResource(R.string.intro_questions_title))
                            }
                            append('\n')
                            withStyle(SpanStyle(color = OnboardingColors.Green)) {
                                append(stringResource(R.string.intro_questions_highlight))
                            }
                        },
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        stringResource(R.string.intro_questions_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnboardingColors.Muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }

            GetStartedButton(
                onClick = {
                    if (!navigating) {
                        navigating = true
                        onStartAssessment()
                    }
                },
                enabled = !navigating,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)
            )
        }
    }
}

@Composable
private fun GetStartedButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depression by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "Get Started press"
    )
    val shape = RoundedCornerShape(24.dp)

    Box(modifier.padding(bottom = 6.dp)) {
        Box(
            Modifier.matchParentSize().offset(y = 6.dp).clip(shape)
                .background(Color(0xFF4B815A))
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactions,
            shape = shape,
            color = OnboardingColors.Green,
            contentColor = OnboardingColors.Navy,
            border = BorderStroke(1.dp, Color(0xFFD5FFCA)),
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                translationY = 4.dp.toPx() * depression
                scaleX = 1f - 0.012f * depression
                scaleY = 1f - 0.012f * depression
                alpha = if (enabled) 1f else 0.7f
            }
        ) {
            Box(
                modifier = Modifier
                    .background(Brush.horizontalGradient(listOf(Color(0xFFB4FF99), OnboardingColors.Green, Color(0xFF81EBC0))))
                    .heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.intro_start),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp)
                )
                Box(
                    modifier = Modifier.size(42.dp).align(Alignment.CenterEnd)
                        .clip(CircleShape).background(OnboardingColors.Navy),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = OnboardingColors.Green,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Preview(showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun IntroPreview() {
    IntroScreen(rememberNavController())
}
