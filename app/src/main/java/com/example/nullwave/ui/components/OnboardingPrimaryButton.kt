package com.example.nullwave.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessStarted
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.rememberDebouncedClick

@Composable
fun OnboardingPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val guardedOnClick = dropUnlessStarted(block = rememberDebouncedClick(debounceTime = 300L, onClick = onClick))
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depression by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "Primary button press"
    )
    val shape = RoundedCornerShape(24.dp)

    Box(modifier.padding(bottom = 6.dp)) {
        Box(
            Modifier.matchParentSize().offset(y = 6.dp).clip(shape)
                .background(Color(0xFF4B815A))
        )
        Surface(
            onClick = guardedOnClick,
            enabled = enabled,
            interactionSource = interactions,
            shape = shape,
            color = C.Green,
            contentColor = C.Navy,
            border = BorderStroke(1.dp, Color(0xFFD5FFCA)),
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                translationY = 4.dp.toPx() * depression
                scaleX = 1f - 0.012f * depression
                scaleY = 1f - 0.012f * depression
                alpha = if (enabled) 1f else 0.45f
            }
        ) {
            Box(
                modifier = Modifier
                    .background(Brush.horizontalGradient(listOf(Color(0xFFB4FF99), C.Green, Color(0xFF81EBC0))))
                    .heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp)
                )
                Box(
                    modifier = Modifier.size(42.dp).align(Alignment.CenterEnd)
                        .clip(CircleShape).background(C.Navy),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = C.Green,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}
