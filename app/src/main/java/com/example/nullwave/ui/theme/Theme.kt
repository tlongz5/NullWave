package com.example.nullwave.ui.theme

import androidx.compose.runtime.Composable

/** Keep system dialogs, sheets, and screens on the same intentional brand palette. */
@Composable
fun NullWaveTheme(content: @Composable () -> Unit) {
    NullWaveBrandTheme(content = content)
}
