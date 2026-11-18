package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors as C

private val DeepCoral = Color(0xFFFF5E7E)

/**
 * Maps a usage ratio (`viewed / limit`) continuously along the floating character's
 * palette progression: Green (`< 60%`) -> Blue (`60%..90%`) -> Coral/Red (`>= 90%`).
 */
internal fun characterColorForRatio(ratio: Float): Color {
    val r = ratio.coerceAtLeast(0f)
    return when {
        r <= 0.30f -> C.Green
        r <= 0.62f -> lerp(C.Green, C.Blue, (r - 0.30f) / 0.32f)
        r <= 0.90f -> lerp(C.Blue, C.Coral, (r - 0.62f) / 0.28f)
        r <= 1.15f -> lerp(C.Coral, DeepCoral, (r - 0.90f) / 0.25f)
        else -> DeepCoral
    }
}

/**
 * Builds a smooth multi-stop gradient spanning `[0f .. topRatio]` so bars and progress meters
 * transition gradually from Green to Blue to Red/Coral matching the character thresholds.
 */
internal fun characterGradientBrush(
    topRatio: Float,
    alpha: Float = 1f,
    vertical: Boolean = true
): Brush {
    val clampedTop = topRatio.coerceAtLeast(0.02f)
    val stopFractions = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
    val stops = stopFractions.map { fraction ->
        // Vertical bars fill bottom-up (stop 0f is top of box = highest ratio); horizontal bars fill left-to-right.
        val samplePosition = if (vertical) 1f - fraction else fraction
        val ratioAtPoint = clampedTop * samplePosition
        val color = characterColorForRatio(ratioAtPoint).copy(alpha = alpha)
        fraction to color
    }.toTypedArray()

    return if (vertical) {
        Brush.verticalGradient(colorStops = stops)
    } else {
        Brush.horizontalGradient(colorStops = stops)
    }
}

@Composable
internal fun UsageBarChart(
    values: List<Int?>,
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    coral: Boolean = false,
    limit: Int? = null,
    views: Boolean = false
) {
    val maxRecorded = values.filterNotNull().maxOrNull() ?: 0
    val scale = maxOf(maxRecorded, limit ?: 1, 1).toFloat() * 1.12f
    val labelHeadroom = 24.dp
    val maxBarHeight = 116.dp
    val chartHeight = labelHeadroom + maxBarHeight

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(chartHeight)) {
            if (limit != null && limit > 0) {
                Canvas(Modifier.matchParentSize()) {
                    val barAreaPx = maxBarHeight.toPx()
                    val clampedRatio = (limit / scale).coerceIn(0f, 1f)
                    val y = size.height - barAreaPx * clampedRatio
                    drawLine(
                        color = C.Blue.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.25.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                    )
                }
            }

            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                values.forEachIndexed { index, amount ->
                    val isSelected = index == selected
                    val isToday = index == values.lastIndex
                    val label = labels.getOrElse(index) { "—" }
                    val description = if (amount != null) {
                        stringResource(
                            if (views) R.string.wb_reels_chart_item else R.string.wb_chart_item,
                            label,
                            amount
                        )
                    } else {
                        stringResource(R.string.wb_chart_no_data, label)
                    }

                    val limitRef = (limit ?: maxRecorded).coerceAtLeast(1).toFloat()
                    val topRatio = amount?.let { it.toFloat() / limitRef } ?: 0f
                    val topColor = if (amount != null) characterColorForRatio(topRatio) else C.Outline.copy(alpha = 0.45f)
                    val activeAlpha = if (isSelected) 1f else 0.68f
                    val targetHeight = when {
                        amount == null -> 4.dp
                        amount == 0 -> 5.dp
                        else -> (maxBarHeight * (amount / scale).coerceIn(0f, 1f)).coerceAtLeast(8.dp)
                    }
                    val barHeight by animateDpAsState(
                        targetValue = targetHeight,
                        animationSpec = tween(260),
                        label = "barHeight"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(index) }
                            .semantics { contentDescription = description },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = amount?.toString() ?: "—",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) C.White else C.Muted.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .widthIn(max = 32.dp)
                                .fillMaxWidth()
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(
                                    if (amount != null) {
                                        if (amount == 0) {
                                            Brush.verticalGradient(
                                                listOf(
                                                    C.Green.copy(alpha = activeAlpha * 0.55f),
                                                    C.Green.copy(alpha = activeAlpha * 0.35f)
                                                )
                                            )
                                        } else {
                                            characterGradientBrush(
                                                topRatio = topRatio,
                                                alpha = activeAlpha,
                                                vertical = true
                                            )
                                        }
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(topColor, topColor)
                                        )
                                    }
                                )
                                .then(
                                    if (isSelected && amount != null) {
                                        Modifier.border(
                                            1.2.dp,
                                            topColor.copy(alpha = 0.9f),
                                            RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEachIndexed { index, label ->
                val isSelected = index == selected
                val isToday = index == labels.lastIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isSelected -> C.White.copy(alpha = 0.14f)
                                isToday -> C.Blue.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }
                        )
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isSelected -> C.White
                            isToday -> C.Blue
                            else -> C.Muted
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
