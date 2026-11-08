package com.example.nullwave.ui.screen.language

import android.graphics.drawable.Animatable
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.FocusProfileStore
import com.example.nullwave.data.LanguagePreferenceStore
import com.example.nullwave.nav.HomeRoute
import com.example.nullwave.nav.homeEntryRoute
import com.example.nullwave.nav.IntroRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LanguageScreen(navController: NavController, modifier: Modifier = Modifier) {
    val configuration = LocalConfiguration.current
    val rawLanguage = AppCompatDelegate.getApplicationLocales()[0]?.language
        ?: configuration.locales[0].language
    val initialLanguage = LanguagePreferenceStore.normalizeLanguageTag(rawLanguage)
    LanguageContent(
        initialLanguage = initialLanguage,
        onContinue = { language ->
            val saved = withContext(Dispatchers.IO) { LanguagePreferenceStore.saveLanguage(language) }
            if (saved) {
                if (!navController.popBackStack<HomeRoute>(inclusive = false)) {
                    val destination: Any = if (FocusProfileStore.hasEnteredHome()) homeEntryRoute() else IntroRoute
                    // Save the destination in the back stack before AppCompat recreates the activity.
                    navController.navigate(destination) {
                        popUpTo(LanguageRoute) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
            }
            saved
        },
        modifier = modifier
    )
}

@Composable
private fun LanguageContent(
    initialLanguage: String,
    onContinue: suspend (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var selected by rememberSaveable {
        mutableStateOf(initialLanguage.takeIf { it in LanguagePreferenceStore.SupportedLanguages } ?: "en")
    }
    var saving by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = saving) { }

    OnboardingBackground(modifier) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().widthIn(max = 520.dp).align(Alignment.Center)) {
            NullWaveWordmark(Modifier.padding(horizontal = 24.dp, vertical = 20.dp))
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        OnboardingColors.Green.copy(alpha = 0.22f),
                                        OnboardingColors.Blue.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                setImageResource(R.drawable.ic_language)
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
                            .size(180.dp)
                            .graphicsLayer {
                                scaleX = 1.2f
                                scaleY = 1.2f
                            }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.language_eyebrow), style = MaterialTheme.typography.labelSmall, color = OnboardingColors.Coral, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.language_title), style = MaterialTheme.typography.headlineLarge, color = OnboardingColors.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.language_description), style = MaterialTheme.typography.bodyMedium, color = OnboardingColors.Muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val languageOptions = listOf(
                        "vi" to R.string.language_vietnamese,
                        "en" to R.string.language_english,
                        "zh" to R.string.language_chinese,
                        "es" to R.string.language_spanish,
                        "pt" to R.string.language_portuguese,
                        "fr" to R.string.language_french,
                        "de" to R.string.language_german,
                        "ja" to R.string.language_japanese,
                        "ko" to R.string.language_korean,
                        "ru" to R.string.language_russian,
                        "id" to R.string.language_indonesian,
                        "hi" to R.string.language_hindi
                    )
                    languageOptions.forEach { (tag, label) ->
                        LanguageOption(tag, stringResource(label), tag == selected, enabled = !saving) { selected = tag; error = false }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (error) {
                    Text(
                        stringResource(R.string.language_save_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnboardingColors.Coral,
                        modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                OnboardingPrimaryButton(
                    text = stringResource(if (saving) R.string.language_saving else R.string.language_continue),
                    enabled = !saving,
                    onClick = {
                        if (!saving) {
                            saving = true
                            scope.launch {
                                if (!onContinue(selected)) { saving = false; error = true }
                            }
                        }
                    }
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.language_hint), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun LanguageOption(tag: String, label: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
        shape = RoundedCornerShape(22.dp),
        color = OnboardingColors.Surface,
        contentColor = OnboardingColors.White,
        border = BorderStroke(1.dp, if (selected) OnboardingColors.Green else OnboardingColors.Outline)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) OnboardingColors.Green.copy(alpha = 0.14f) else OnboardingColors.Outline.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Text(tag.uppercase(), style = MaterialTheme.typography.titleSmall, color = if (selected) OnboardingColors.Green else OnboardingColors.Muted)
            }
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            RadioButton(
                selected, onClick = null, enabled = enabled,
                colors = RadioButtonDefaults.colors(selectedColor = OnboardingColors.Green, unselectedColor = OnboardingColors.Muted)
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun LanguagePreview() {
    LanguageContent(initialLanguage = "vi", onContinue = { true })
}
