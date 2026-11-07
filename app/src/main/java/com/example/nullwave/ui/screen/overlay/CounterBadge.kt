package com.example.nullwave.ui.screen.overlay

import android.util.Log
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors

@Composable
fun ReelsCounterBadge(
    isVisible: Boolean,
    viewed: Int,
    limit: Int,
    onDragVertical: (Float) -> Unit = {},
    onExitFinished: () -> Unit = {}
) {

    //when the mascot first appears and disappear
    val enterProgress = remember { Animatable(0f) }

    val badgeScale = remember { Animatable(1f) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        } else {
            enterProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutLinearInEasing)
            )
            onExitFinished()
        }
    }

    LaunchedEffect(viewed) {
        if (viewed > 0) {
            badgeScale.snapTo(1.28f)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val accentColor = when {
        viewed >= limit * 0.9f -> OnboardingColors.Coral
        viewed >= limit * 0.6f -> OnboardingColors.Blue
        else -> OnboardingColors.Green
    }

    Box(
        modifier = Modifier
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    onDragVertical(dragAmount)
                }
            }
            .graphicsLayer {
                // Slide out from right edge and fade in
                translationX = (1f - enterProgress.value) * size.width
                alpha = enterProgress.value
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageResource(R.drawable.ic_reel_screen)
                    (drawable as? android.graphics.drawable.Animatable)?.start()
                }
            },
            modifier = Modifier
                .size(width = 78.dp, height = 86.dp)
                .offset { IntOffset(x = 4.dp.roundToPx(), y = 0) }
        )

        Surface(
            color = OnboardingColors.Navy.copy(alpha = 0.95f),
            shape = CircleShape,
            border = BorderStroke(1.5.dp, accentColor),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 4.dp, y = 6.dp)
                .graphicsLayer {
                    scaleX = badgeScale.value
                    scaleY = badgeScale.value
                }
                .defaultMinSize(minWidth = 30.dp, minHeight = 30.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$viewed",
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}