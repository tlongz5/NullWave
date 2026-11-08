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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors
import kotlin.math.roundToInt

// Neutral iOS-like label colors for text sitting on light glass
private val GlassLabel = Color(0xFF16181D)
private val GlassSecondaryLabel = Color(0xFF16181D).copy(alpha = 0.66f)
private val GlassAccent = Color(0xFFD9466B)
private val GlassPrimaryTint = OnboardingColors.Navy.copy(alpha = 0.88f)

private val CardRadius = 36.dp
private val ButtonHeight = 54.dp
// Ringed avatar straddling the card's top edge: ring -> gap -> glass bubble -> mascot
private val AvatarSize = 136.dp
private val AvatarRingWidth = 3.dp
private val AvatarRingGap = 4.dp
private val AvatarBubbleInset = AvatarRingWidth + AvatarRingGap
private val MascotSize = 118.dp
private val AvatarTint = Color(0xFFFFC9D6).copy(alpha = 0.45f)
private val AvatarRingBrush = Brush.sweepGradient(
    listOf(
        OnboardingColors.Coral,
        Color(0xFFFFB38A),
        OnboardingColors.Blue,
        OnboardingColors.Green,
        OnboardingColors.Coral
    )
)

@Composable
fun ReelsBlockOverlay(
    isVisible: Boolean,
    viewed: Int,
    limit: Int,
    onNegotiateQuota: () -> Unit,
    onDismiss: () -> Unit,
    onExitFinished: () -> Unit = {},
    backdrop: GlassBackdrop? = null,
    displayWidth: Int = 0,
    displayHeight: Int = 0
) {
    val enterProgress = remember { Animatable(0f) }
    val mascotPop = remember { Animatable(0.6f) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            enterProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutLinearInEasing)
            )
            onExitFinished()
        }
    }
    LaunchedEffect(isVisible) {
        if (isVisible) {
            mascotPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "BlockMascotLoop")
    val floatY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "MascotFloatY"
    )

    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val actualDisplayW = if (displayWidth > 0) displayWidth else with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val actualDisplayH = if (displayHeight > 0) displayHeight else with(density) { configuration.screenHeightDp.dp.roundToPx() }

    val progress = enterProgress.value.coerceIn(0f, 1f)
    val slidePx = with(density) { 28.dp.toPx() } * (1f - progress)

    val isInspection = LocalInspectionMode.current
    var glFallback by remember { mutableStateOf(isInspection) }
    var cardRect by remember { mutableStateOf(Rect.Zero) }
    var primaryRect by remember { mutableStateOf(Rect.Zero) }
    var secondaryRect by remember { mutableStateOf(Rect.Zero) }
    var avatarBubbleRect by remember { mutableStateOf(Rect.Zero) }

    val cardRadiusPx = with(density) { CardRadius.toPx() }
    val buttonRadiusPx = with(density) { (ButtonHeight / 2).toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidGlassBackdrop(
            backdrop = backdrop,
            displayWidth = actualDisplayW,
            displayHeight = actualDisplayH,
            progress = progress,
            card = GlassShapeSpec.fromRect(cardRect, cardRadiusPx),
            button0 = GlassShapeSpec.fromRect(primaryRect, buttonRadiusPx, GlassPrimaryTint),
            button1 = GlassShapeSpec.fromRect(secondaryRect, buttonRadiusPx),
            avatar = GlassShapeSpec.fromRect(avatarBubbleRect, 0f, AvatarTint),
            modifier = Modifier.fillMaxSize(),
            onGlUnavailable = { glFallback = true }
        )

        if (glFallback) {
            // Without OpenGL, just dim the screen behind a solid frosted card
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f * progress))
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            // Layout-level offset (not graphicsLayer) so the measured bounds that drive the shader follow the motion
            Box(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .offset { IntOffset(0, slidePx.roundToInt()) }
            ) {
                GlassCardContent(
                    viewed = viewed,
                    limit = limit,
                    contentAlpha = progress,
                    glFallback = glFallback,
                    onDismiss = onDismiss,
                    onNegotiateQuota = onNegotiateQuota,
                    onCardPositioned = { cardRect = it },
                    onPrimaryPositioned = { primaryRect = it },
                    onSecondaryPositioned = { secondaryRect = it }
                )

                MascotAvatar(
                    progress = progress,
                    popScale = mascotPop.value,
                    floatY = floatY,
                    glFallback = glFallback,
                    onBubblePositioned = { avatarBubbleRect = it },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
}

/**
 * Mascot inside a round glass bubble (drawn by the shader) with a brand gradient ring,
 * like a story avatar, so it reads as "the NullWave character" rather than a loose sticker.
 */
@Composable
private fun MascotAvatar(
    progress: Float,
    popScale: Float,
    floatY: Float,
    glFallback: Boolean,
    onBubblePositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(AvatarSize)
            .graphicsLayer { alpha = progress }
            .border(AvatarRingWidth, AvatarRingBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .padding(AvatarBubbleInset)
                .fillMaxSize()
                .onGloballyPositioned { onBubblePositioned(it.boundsInRoot()) }
                .clip(CircleShape)
                .then(
                    if (glFallback) {
                        Modifier.background(
                            Brush.radialGradient(listOf(Color(0xFFFFE3EA), Color.White))
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageResource(R.drawable.ic_block_content)
                        (drawable as? android.graphics.drawable.Animatable)?.start()
                    }
                },
                modifier = Modifier
                    .size(MascotSize)
                    .graphicsLayer {
                        scaleX = popScale
                        scaleY = popScale
                        translationY = floatY + 4.dp.toPx()
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
            )
        }
    }
}

@Composable
private fun GlassCardContent(
    viewed: Int,
    limit: Int,
    contentAlpha: Float,
    glFallback: Boolean,
    onDismiss: () -> Unit,
    onNegotiateQuota: () -> Unit,
    onCardPositioned: (Rect) -> Unit,
    onPrimaryPositioned: (Rect) -> Unit,
    onSecondaryPositioned: (Rect) -> Unit
) {
    val cardShape = RoundedCornerShape(CardRadius)
    Column(
        modifier = Modifier
            .padding(top = AvatarSize / 2)
            .fillMaxWidth()
            .onGloballyPositioned { onCardPositioned(it.boundsInRoot()) }
            .then(
                if (glFallback) {
                    Modifier
                        .background(Color.White.copy(alpha = 0.94f), cardShape)
                        .border(1.dp, Color.White, cardShape)
                } else {
                    Modifier
                }
            )
            .graphicsLayer { alpha = contentAlpha }
            .padding(start = 22.dp, end = 22.dp, top = AvatarSize / 2 + 12.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.wb_enough_for_today),
            style = MaterialTheme.typography.labelSmall,
            color = GlassAccent,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.wb_block_reels_title),
            style = MaterialTheme.typography.headlineSmall,
            color = GlassLabel,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.wb_block_overlay_body),
            style = MaterialTheme.typography.bodyMedium,
            color = GlassSecondaryLabel,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        UsageMeter(viewed = viewed, limit = limit)

        Spacer(Modifier.height(20.dp))

        GlassButton(
            text = stringResource(R.string.wb_block_overlay_dismiss),
            textColor = Color.White,
            fallbackColor = OnboardingColors.Navy,
            glFallback = glFallback,
            onClick = onDismiss,
            onPositioned = onPrimaryPositioned
        )

        Spacer(Modifier.height(10.dp))

        GlassButton(
            text = stringResource(R.string.wb_block_overlay_negotiate),
            textColor = GlassLabel,
            fallbackColor = Color.Black.copy(alpha = 0.06f),
            glFallback = glFallback,
            onClick = onNegotiateQuota,
            onPositioned = onSecondaryPositioned
        )
    }
}

@Composable
private fun UsageMeter(viewed: Int, limit: Int) {
    val fraction = if (limit <= 0) 1f else (viewed.toFloat() / limit).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wb_block_overlay_usage),
                style = MaterialTheme.typography.labelMedium,
                color = GlassSecondaryLabel
            )
            Text(
                text = stringResource(R.string.wb_block_overlay_count, viewed, limit),
                style = MaterialTheme.typography.labelMedium,
                color = GlassLabel,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFF9A8B), GlassAccent)))
            )
        }
    }
}

@Composable
private fun GlassButton(
    text: String,
    textColor: Color,
    fallbackColor: Color,
    glFallback: Boolean,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit
) {
    val shape: Shape = RoundedCornerShape(ButtonHeight / 2)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) }
            .clip(shape)
            .then(if (glFallback) Modifier.background(fallbackColor) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}
