package com.example.nullwave.ui.screen.home

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.model.FocusGoal
import com.example.nullwave.model.FocusProfile
import com.example.nullwave.data.FocusProfileStore
import com.example.nullwave.nav.QuizScanRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.screen.quiz.ProfileSummaryCard
import com.example.nullwave.ui.screen.quiz.quizQuestions
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors
import com.example.nullwave.ui.screen.wellbeing.WellbeingNavigation
import com.example.nullwave.ui.screen.wellbeing.WellbeingTab
import com.example.nullwave.ui.screen.wellbeing.navigateWellbeingTab
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionReady by remember { mutableStateOf(permissionManager.read().coreReady) }
    var profile by remember { mutableStateOf(FocusProfileStore.read()) }
    LaunchedEffect(Unit) { FocusProfileStore.markHomeEntered() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        profile = FocusProfileStore.read()
        permissionReady = permissionManager.read().coreReady
    }
    HomeContent(
        profile = profile,
        onEditCheckIn = dropUnlessStarted { navController.navigate(QuizScanRoute) { launchSingleTop = true } },
        onChangeLanguage = dropUnlessStarted { navController.navigate(LanguageRoute) { launchSingleTop = true } },
        permissionReady = permissionReady,
        onOpenPermissions = dropUnlessStarted { navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true } },
        onOpenSetup = dropUnlessStarted { navController.navigateWellbeingTab(WellbeingTab.FOCUS) },
        onOpenLimits = dropUnlessStarted { navController.navigateWellbeingTab(WellbeingTab.LIMITS) },
        onOpenInsights = dropUnlessStarted { navController.navigateWellbeingTab(WellbeingTab.INSIGHTS) },
        bottomBar = { WellbeingNavigation(WellbeingTab.HOME, navController) },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeContent(
    profile: FocusProfile?,
    onEditCheckIn: () -> Unit,
    modifier: Modifier = Modifier,
    onChangeLanguage: () -> Unit = {},
    permissionReady: Boolean = false,
    onOpenPermissions: () -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onOpenLimits: () -> Unit = {},
    onOpenInsights: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    var showBackground by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(25) }
    var sessionMinutes by rememberSaveable { mutableIntStateOf(25) }
    var sessionEnd by rememberSaveable { mutableLongStateOf(0L) }
    var remainingMs by remember { mutableLongStateOf((sessionEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0L)) }
    var sessionCompleted by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val active = sessionEnd > 0L && remainingMs > 0L
    val startFocus = {
        sessionMinutes = selectedMinutes
        remainingMs = selectedMinutes * 60_000L
        sessionEnd = SystemClock.elapsedRealtime() + remainingMs
        sessionCompleted = false
    }

    LaunchedEffect(sessionEnd, lifecycle) {
        if (sessionEnd > 0L) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (sessionEnd > 0L) {
                    remainingMs = (sessionEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    if (remainingMs == 0L) {
                        sessionEnd = 0L
                        sessionCompleted = true
                        break
                    }
                    delay(250L)
                }
            }
        }
    }

    OnboardingBackground(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                Modifier.weight(1f).widthIn(max = 540.dp).fillMaxWidth()
                    .align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 24.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    NullWaveWordmark()
                    Row {
                        IconButton(onClick = onChangeLanguage) {
                            Icon(Icons.Outlined.Translate, stringResource(R.string.language_change), tint = OnboardingColors.Muted)
                        }
                        IconButton(onClick = { showBackground = true }) {
                            Icon(Icons.Outlined.Wallpaper, stringResource(R.string.home_preview_background), tint = OnboardingColors.Muted)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.home_today_label), style = MaterialTheme.typography.labelSmall, color = OnboardingColors.Coral)
                Spacer(Modifier.height(8.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = OnboardingColors.White)) { append(stringResource(R.string.home_title_first)) }
                        append('\n')
                        withStyle(SpanStyle(color = OnboardingColors.Green)) { append(stringResource(R.string.home_title_highlight)) }
                    },
                    style = MaterialTheme.typography.displaySmall
                )
                HomeCompanion()
                Spacer(Modifier.height(20.dp))
                Surface(
                    onClick = onOpenPermissions,
                    color = OnboardingColors.Surface,
                    contentColor = OnboardingColors.White,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Shield, null, tint = if (permissionReady) OnboardingColors.Green else OnboardingColors.Coral)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(if (permissionReady) R.string.permission_home_ready else R.string.permission_home_title), style = MaterialTheme.typography.titleSmall)
                            if (!permissionReady) {
                                Spacer(Modifier.height(4.dp))
                                Text(stringResource(R.string.permission_home_body), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.permission_home_open), tint = OnboardingColors.Muted, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Surface(onClick = onOpenSetup, color = OnboardingColors.Green.copy(alpha = 0.1f), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, OnboardingColors.Green.copy(alpha = 0.3f))) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, null, tint = OnboardingColors.Green)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.wb_home_setup_title), style = MaterialTheme.typography.titleMedium, color = OnboardingColors.White)
                            Text(stringResource(R.string.wb_home_setup_body), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OnboardingColors.Green)
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (sessionCompleted) {
                    Surface(color = OnboardingColors.Green.copy(alpha = 0.12f), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(stringResource(R.string.home_session_done), style = MaterialTheme.typography.titleMedium, color = OnboardingColors.Green)
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.home_session_done_body), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.White)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                HomeFocusCard(
                    active = active,
                    remainingMs = remainingMs,
                    sessionMinutes = sessionMinutes,
                    selectedMinutes = selectedMinutes,
                    onSelectMinutes = { selectedMinutes = it },
                    onOpenFocus = { if (active) panel = "focus" else startFocus() }
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeQuickAction(
                        title = stringResource(R.string.home_action_limits_title),
                        body = stringResource(R.string.home_action_limits_body),
                        icon = Icons.Outlined.Tune,
                        onClick = onOpenLimits,
                        modifier = Modifier.weight(1f)
                    )
                    HomeQuickAction(
                        title = stringResource(R.string.home_action_insights_title),
                        body = stringResource(R.string.home_action_insights_body),
                        icon = Icons.Outlined.BarChart,
                        onClick = onOpenInsights,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                HomeIntentionCard(profile, onClick = { if (profile == null) onEditCheckIn() else panel = "checkin" })
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.home_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnboardingColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            bottomBar()
        }

        if (panel != null) {
            ModalBottomSheet(
                onDismissRequest = { panel = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OnboardingColors.Navy,
                contentColor = OnboardingColors.White
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                    if (panel == "focus") {
                        Text(
                            stringResource(if (active) R.string.home_focus_active_title else R.string.home_focus_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = OnboardingColors.White
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(if (active) R.string.home_focus_note else R.string.home_focus_start_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnboardingColors.Muted
                        )
                        Spacer(Modifier.height(28.dp))
                        if (active) {
                            TimerText(remainingMs, Modifier.align(Alignment.CenterHorizontally))
                            Spacer(Modifier.height(24.dp))
                            Button(
                                onClick = { sessionEnd = 0L; remainingMs = 0L; sessionCompleted = false; panel = null },
                                colors = ButtonDefaults.buttonColors(containerColor = OnboardingColors.Surface, contentColor = OnboardingColors.Coral),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp)
                            ) { Text(stringResource(R.string.home_end_focus), Modifier.padding(10.dp)) }
                        } else {
                            DurationChoices(selectedMinutes, onSelected = { selectedMinutes = it })
                            Spacer(Modifier.height(24.dp))
                            OnboardingPrimaryButton(
                                text = stringResource(R.string.home_start_focus),
                                onClick = {
                                    startFocus()
                                    panel = null
                                }
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.home_focus_note), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                        }
                    } else {
                        Text(stringResource(R.string.home_checkin_title), style = MaterialTheme.typography.headlineLarge, color = OnboardingColors.White)
                        Spacer(Modifier.height(20.dp))
                        if (profile != null) ProfileSummaryCard(profile)
                        Spacer(Modifier.height(20.dp))
                        OnboardingPrimaryButton(
                            text = stringResource(R.string.home_edit_answers),
                            onClick = { panel = null; onEditCheckIn() }
                        )
                    }
                }
            }
        }
    }

    if (showBackground) {
        Dialog(
            onDismissRequest = { showBackground = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            OnboardingBackground {
                IconButton(
                    onClick = { showBackground = false },
                    modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp)
                        .clip(CircleShape).background(OnboardingColors.Navy.copy(alpha = 0.8f))
                ) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.home_close_background), tint = OnboardingColors.White)
                }
            }
        }
    }
}

@Composable
private fun HomeCompanion() {
    Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(168.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(OnboardingColors.Green.copy(alpha = 0.08f), OnboardingColors.Navy.copy(alpha = 0f))))
        )
        Image(
            painter = painterResource(R.drawable.img_home_companion),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(174.dp).align(Alignment.TopCenter)
        )
        Text(
            stringResource(R.string.home_hero_caption),
            style = MaterialTheme.typography.bodySmall,
            color = OnboardingColors.Muted,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun HomeQuickAction(title: String, body: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = OnboardingColors.Surface.copy(alpha = 0.9f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.65f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = OnboardingColors.Blue, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = OnboardingColors.White)
            Text(body, style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
        }
    }
}

@Composable
private fun HomeFocusCard(
    active: Boolean,
    remainingMs: Long,
    sessionMinutes: Int,
    selectedMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    onOpenFocus: () -> Unit
) {
    Surface(
        color = OnboardingColors.Surface.copy(alpha = 0.94f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.65f))
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Spa, contentDescription = null, tint = OnboardingColors.Green, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(if (active) R.string.home_focus_active_label else R.string.home_focus_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnboardingColors.Muted,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            if (active) {
                TimerText(remainingMs)
                Text(stringResource(R.string.home_focus_remaining, sessionMinutes), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { (1f - remainingMs.toFloat() / (sessionMinutes * 60_000L)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = OnboardingColors.Green,
                    trackColor = OnboardingColors.Outline
                )
                Spacer(Modifier.height(20.dp))
            } else {
                Text(stringResource(R.string.home_focus_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                DurationChoices(selectedMinutes, onSelected = onSelectMinutes)
                Spacer(Modifier.height(12.dp))
            }
            OnboardingPrimaryButton(
                text = stringResource(if (active) R.string.home_view_focus else R.string.home_start_focus),
                onClick = onOpenFocus
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.home_focus_note), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
        }
    }
}

@Composable
private fun DurationChoices(selected: Int, onSelected: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(25, 50, 90).forEach { minutes ->
            FilterChip(
                selected = minutes == selected,
                onClick = { onSelected(minutes) },
                label = {
                    Text(stringResource(R.string.home_minutes, minutes), textAlign = TextAlign.Center)
                }
            )
        }
    }
}

@Composable
private fun TimerText(remainingMs: Long, modifier: Modifier = Modifier) {
    val seconds = (remainingMs + 999L) / 1_000L
    Text(
        stringResource(R.string.home_focus_timer, seconds / 60L, seconds % 60L),
        style = MaterialTheme.typography.displayLarge,
        color = OnboardingColors.Green,
        modifier = modifier
    )
}

@Composable
private fun HomeIntentionCard(profile: FocusProfile?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = OnboardingColors.Surface.copy(alpha = 0.9f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.65f))
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, tint = OnboardingColors.Coral, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.home_intention_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnboardingColors.Muted,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.home_intention_open), tint = OnboardingColors.Muted, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(12.dp))
            val title = when (profile?.goal) {
                FocusGoal.STUDY_TIME -> R.string.home_focus_study
                FocusGoal.DAILY_LIMIT -> R.string.home_focus_limit
                FocusGoal.BOTH -> R.string.home_focus_both
                FocusGoal.UNDERSTAND_HABITS -> R.string.home_focus_understand
                null -> R.string.home_intention_empty_title
            }
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            if (profile != null) {
                val app = quizQuestions[1].options.first { it.id == profile.topApp.name }.label
                val time = quizQuestions[2].options.first { it.id == profile.dailyTime.name }.label
                Text(stringResource(app), style = MaterialTheme.typography.titleMedium, color = OnboardingColors.Coral)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.home_intention_estimate) + " · " + stringResource(time),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnboardingColors.Muted
                )
            } else {
                Text(stringResource(R.string.home_intention_empty_body), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
            }
        }
    }
}

@Preview(name = "Home - navy pattern", widthDp = 390, heightDp = 844)
@Preview(name = "Home - compact", widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun HomePreview() {
    HomeContent(profile = null, onEditCheckIn = {})
}
