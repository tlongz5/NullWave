package com.example.nullwave.ui.screen.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.model.FocusProfile
import com.example.nullwave.data.FocusProfileStore
import com.example.nullwave.nav.HomeRoute
import com.example.nullwave.nav.homeEntryRoute
import com.example.nullwave.nav.IntroRoute
import com.example.nullwave.nav.QuizScanRoute
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun QuizScanScreen(navController: NavController, modifier: Modifier = Modifier) {
    val existing = remember { FocusProfileStore.read() }
    val goHome = {
        if (!navController.popBackStack<HomeRoute>(inclusive = false)) {
            navController.navigate(homeEntryRoute()) {
                popUpTo(QuizScanRoute) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    QuizContent(
        initialProfile = existing,
        onBack = {
            if (navController.previousBackStackEntry != null) navController.popBackStack()
            else navController.navigate(IntroRoute) { popUpTo(QuizScanRoute) { inclusive = true } }
        },
        onSkip = goHome,
        onFinish = { profile ->
            val saved = withContext(Dispatchers.IO) { FocusProfileStore.save(profile) }
            if (saved) goHome()
            saved
        },
        modifier = modifier
    )
}

@Composable
internal fun QuizContent(
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onFinish: suspend (FocusProfile) -> Boolean,
    modifier: Modifier = Modifier,
    initialProfile: FocusProfile? = null
) {
    var answers by rememberSaveable { mutableStateOf(initialProfile?.toAnswers() ?: List(quizQuestions.size) { "" }) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var saveError by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val summary = step == quizQuestions.size
    val profile = FocusProfile.fromAnswers(answers)
    val pageTransition = updateTransition(targetState = step, label = "Quiz step")
    val back = {
        if (!busy) {
            saveError = false
            if (step > 0) step-- else onBack()
        }
    }
    BackHandler { back() }

    OnboardingBackground(modifier) {
        Column(
            Modifier.safeDrawingPadding().widthIn(max = 540.dp)
                .fillMaxSize().align(Alignment.Center)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = back, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.quiz_back), tint = OnboardingColors.White)
                }
                NullWaveWordmark()
                if (!summary) {
                    TextButton(onClick = { if (!busy) { busy = true; onSkip() } }, enabled = !busy) {
                        Text(stringResource(R.string.quiz_later), color = OnboardingColors.Muted)
                    }
                } else Spacer(Modifier.size(48.dp))
            }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.quiz_intro_label), style = MaterialTheme.typography.labelSmall, color = OnboardingColors.Coral)
                    Text(
                        stringResource(R.string.quiz_progress, (step + 1).coerceAtMost(4), 4),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnboardingColors.Muted
                    )
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { step.toFloat() / quizQuestions.size },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = OnboardingColors.Green,
                    trackColor = OnboardingColors.Outline
                )
            }
            pageTransition.AnimatedContent(
                modifier = Modifier.fillMaxWidth().weight(1f),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it / 8 * direction } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 8 * direction } + fadeOut())
                }
            ) { page ->
                if (page == quizQuestions.size && profile != null) {
                    QuizSummary(profile)
                } else if (page < quizQuestions.size) {
                    QuestionPage(
                        question = quizQuestions[page],
                        selected = answers[page],
                        onSelect = { option ->
                            // Ignore taps on an outgoing page during the transition.
                            if (step == page && !busy && pageTransition.currentState == pageTransition.targetState) {
                                answers = answers.toMutableList().also { it[page] = option }
                                step++
                            }
                        }
                    )
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (summary) {
                    if (saveError) {
                        Text(
                            stringResource(R.string.quiz_save_error),
                            color = OnboardingColors.Coral,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    OnboardingPrimaryButton(
                        text = stringResource(if (busy) R.string.quiz_saving else R.string.quiz_go_home),
                        enabled = !busy && profile != null,
                        onClick = {
                            if (!busy && profile != null) {
                                busy = true
                                saveError = false
                                scope.launch {
                                    val success = onFinish(profile)
                                    if (!success) { busy = false; saveError = true }
                                }
                            }
                        }
                    )
                } else {
                    if (step == 0) {
                        Text(stringResource(R.string.quiz_duration), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Green)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(stringResource(R.string.quiz_tap_hint), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                }
            }
        }
    }
}

@Composable
private fun QuestionPage(question: QuizQuestion, selected: String, onSelect: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Text(stringResource(question.title), style = MaterialTheme.typography.headlineLarge, color = OnboardingColors.White)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(question.hint), style = MaterialTheme.typography.bodyMedium, color = OnboardingColors.Muted)
        Spacer(Modifier.height(28.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.options.forEach { option ->
                val checked = selected == option.id
                Surface(
                    modifier = Modifier.fillMaxWidth().selectable(
                        selected = checked, role = Role.RadioButton, onClick = { onSelect(option.id) }
                    ),
                    shape = RoundedCornerShape(20.dp),
                    color = if (checked) OnboardingColors.Green.copy(alpha = 0.12f) else OnboardingColors.Surface,
                    contentColor = OnboardingColors.White,
                    border = BorderStroke(1.dp, if (checked) OnboardingColors.Green else OnboardingColors.Outline)
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(option.label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        RadioButton(
                            selected = checked, onClick = null,
                            modifier = Modifier.padding(start = 12.dp).size(22.dp),
                            colors = RadioButtonDefaults.colors(selectedColor = OnboardingColors.Green, unselectedColor = OnboardingColors.Muted)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizSummary(profile: FocusProfile) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(OnboardingColors.Green.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = OnboardingColors.Green, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.quiz_summary_title), style = MaterialTheme.typography.headlineLarge, color = OnboardingColors.Green)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.quiz_summary_body), style = MaterialTheme.typography.bodyMedium, color = OnboardingColors.Muted)
        Spacer(Modifier.height(24.dp))
        ProfileSummaryCard(profile)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.quiz_no_restrictions), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
    }
}

@Composable
internal fun ProfileSummaryCard(profile: FocusProfile, modifier: Modifier = Modifier) {
    val labels = listOf(R.string.quiz_summary_moment, R.string.quiz_summary_app, R.string.quiz_summary_time, R.string.quiz_summary_goal)
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = OnboardingColors.Surface, contentColor = OnboardingColors.White) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            profile.toAnswers().forEachIndexed { index, id ->
                Column {
                    Text(stringResource(labels[index]), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(quizQuestions[index].options.first { it.id == id }.label), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun QuizPreview() {
    QuizContent(onBack = {}, onSkip = {}, onFinish = { true })
}
