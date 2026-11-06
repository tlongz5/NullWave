package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.nullwave.R
import com.example.nullwave.ui.theme.OnboardingColors as C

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
    val peak = (values.filterNotNull().maxOrNull() ?: 0).coerceAtLeast(1)
    val scale = maxOf(peak, limit ?: 0) * 1.15f
    val light = if (coral) Color(0xFFFFCDD9) else Color(0xFFB9DAFF)
    val dark = if (coral) Color(0xFFDF587C) else Color(0xFF527ECF)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(144.dp)) {
            if (limit != null) {
                Canvas(Modifier.matchParentSize()) {
                    val y = size.height - (size.height - 20.dp.toPx()) * limit / scale
                    drawLine(
                        C.Blue.copy(alpha = 0.8f),
                        Offset(0f, y),
                        Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                    )
                }
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                values.forEachIndexed { index, amount ->
                    val label = labels.getOrElse(index) { "—" }
                    val description = if (amount != null) {
                        stringResource(if (views) R.string.wb_reels_chart_item else R.string.wb_chart_item, label, amount)
                    } else stringResource(R.string.wb_chart_no_data, label)
                    val barColor = if (amount != null) lerp(light, dark, (amount.toFloat() / peak).coerceIn(0f, 1f)) else C.Outline
                    Surface(
                        onClick = { onSelect(index) }, color = Color.Transparent,
                        modifier = Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = description },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text(amount?.toString() ?: "—", style = MaterialTheme.typography.bodySmall, color = if (selected == index) C.White else C.Muted)
                            Spacer(Modifier.height(4.dp))
                            val barHeight = if (amount != null) (124 * amount / scale).dp.coerceAtLeast(2.dp) else 3.dp
                            Box(Modifier.widthIn(max = 32.dp).fillMaxWidth().height(barHeight).clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)).background(barColor))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label -> Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = if (index == selected) C.White else C.Muted, textAlign = TextAlign.Center) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(light))
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(dark))
            Text(stringResource(R.string.wb_chart_intensity), style = MaterialTheme.typography.bodySmall, color = C.Muted)
        }
    }
}
