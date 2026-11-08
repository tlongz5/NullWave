package com.example.nullwave.ui.screen.splash

import android.graphics.drawable.Animatable
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.FocusProfileStore
import com.example.nullwave.data.LanguagePreferenceStore
import com.example.nullwave.nav.homeEntryRoute
import com.example.nullwave.nav.IntroRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.nav.SplashRoute
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors

private const val SplashDurationNanos = 3_000_000_000L

@Composable
fun SplashScreen(navController: NavController, modifier: Modifier = Modifier) {
    SplashContent(
        onFinished = {
            val nextRoute: Any = when {
                LanguagePreferenceStore.selectedLanguage() == null -> LanguageRoute
                FocusProfileStore.hasEnteredHome() -> homeEntryRoute()
                else -> IntroRoute
            }
            navController.navigate(nextRoute) {
                popUpTo(SplashRoute) { inclusive = true }
                launchSingleTop = true
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun SplashContent(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    var loadingProgress by rememberSaveable { mutableFloatStateOf(0f) }
    var finished by rememberSaveable { mutableStateOf(false) }
    val currentOnFinished by rememberUpdatedState(onFinished)
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!finished) {
                val initialProgress = loadingProgress
                val startedAt = withFrameNanos { it }
                // Frame time keeps the full three seconds even when system animations are disabled.
                // Resume from saved progress after backgrounding or configuration changes.
                while (loadingProgress < 1f) {
                    withFrameNanos { now ->
                        loadingProgress = (initialProgress +
                            (now - startedAt).toFloat() / SplashDurationNanos).coerceAtMost(1f)
                    }
                }
                withFrameNanos { } // Draw the completed bar before leaving the screen.
                finished = true
                currentOnFinished()
            }
        }
    }

    OnboardingBackground(modifier) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageResource(R.drawable.ic_splash)
                        (drawable as? Animatable)?.start()
                    }
                },
                update = { imageView ->
                    val animatable = imageView.drawable as? Animatable
                    if (animatable != null && !animatable.isRunning) {
                        animatable.start()
                    }
                },
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Spacer(Modifier.height(20.dp))
            SplashProgressBar(progress = loadingProgress)
            Spacer(Modifier.height(28.dp))
            NullWaveWordmark(fontSize = 42.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.splash_tagline),
                color = OnboardingColors.Muted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SplashProgressBar(progress: Float) {
    val label = stringResource(R.string.splash_loading)
    Box(
        modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth().height(8.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            }
            .clip(CircleShape).background(OnboardingColors.Outline)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(progress).height(8.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(OnboardingColors.Coral, OnboardingColors.Blue)))
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SplashPreview() {
    SplashContent(onFinished = {})
}
