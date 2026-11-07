package com.example.nullwave.ui.screen.overlay

import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nullwave.R
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingColors

@Composable
fun ReelsBlockOverlay(
    isVisible: Boolean,
    viewed: Int,
    limit: Int,
    onNegotiateQuota: () -> Unit,
    onDismiss: () -> Unit,
    onExitFinished: () -> Unit = {}
) {
    val enterProgress = remember { Animatable(0f) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            enterProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutLinearInEasing)
            )
            onExitFinished()
        }
    }

    val infinite = rememberInfiniteTransition(label = "BlockMascotLoop")
    val floatY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "MascotFloatY"
    )

    val alphaProgress = enterProgress.value.coerceIn(0f, 1f)

    // Translucent frosted-glass backdrop over OS hardware blurBehindRadius
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        OnboardingColors.Navy.copy(alpha = 0.42f * alphaProgress),
                        OnboardingColors.Navy.copy(alpha = 0.62f * alphaProgress),
                        OnboardingColors.Navy.copy(alpha = 0.76f * alphaProgress)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .widthIn(max = 460.dp)
                .padding(horizontal = 28.dp, vertical = 28.dp)
                .graphicsLayer {
                    val scale = 0.92f + 0.08f * enterProgress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = alphaProgress
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top header: Wordmark + Frosted status pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NullWaveWordmark(fontSize = 24.sp)
                Surface(
                    color = OnboardingColors.White.copy(alpha = 0.10f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, OnboardingColors.Coral.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(OnboardingColors.Coral)
                        )
                        Text(
                            text = stringResource(R.string.wb_block_overlay_badge, viewed, limit),
                            color = OnboardingColors.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Center hero: ic_block_content inside a frosted glass halo + title + body
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(264.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle frosted glass halo disc
                    Box(
                        modifier = Modifier
                            .size(236.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        OnboardingColors.Coral.copy(alpha = 0.22f),
                                        OnboardingColors.White.copy(alpha = 0.06f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    CircularProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.size(252.dp),
                        color = OnboardingColors.Coral.copy(alpha = 0.75f),
                        strokeWidth = 2.5.dp,
                        trackColor = OnboardingColors.White.copy(alpha = 0.12f)
                    )
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                setImageResource(R.drawable.ic_block_content)
                                (drawable as? android.graphics.drawable.Animatable)?.start()
                            }
                        },
                        modifier = Modifier
                            .size(228.dp)
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                                translationY = floatY
                            }
                    )
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.wb_enough_for_today),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnboardingColors.Coral,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.wb_block_reels_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = OnboardingColors.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.wb_block_overlay_body, viewed, limit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnboardingColors.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }

            // Bottom action buttons: Primary 3D button + Frosted glass dismiss button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OnboardingPrimaryButton(
                    text = stringResource(R.string.wb_block_overlay_negotiate),
                    onClick = onNegotiateQuota,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    onClick = onDismiss,
                    color = OnboardingColors.White.copy(alpha = 0.10f),
                    contentColor = OnboardingColors.White,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, OnboardingColors.White.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.wb_block_overlay_dismiss),
                            style = MaterialTheme.typography.titleSmall,
                            color = OnboardingColors.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}