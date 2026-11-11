package com.example.nullwave.ui.screen.wellbeing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsQuotaStore
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.*
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.UsageStatsHelper
import com.example.nullwave.utils.rememberDebouncedClick

@Composable
fun LimitsScreen(navController: NavController, drafts: WellbeingDrafts, initialReels: Boolean = false, catalog: List<SelectableApp> = PreviewApps) {
    var reels by rememberSaveable(initialReels) { mutableStateOf(initialReels) }
    FeatureScreen(navController, WellbeingTab.LIMITS, footer = {
        OnboardingPrimaryButton(stringResource(if (reels) R.string.wb_setup_reels else R.string.wb_add_limit), {
            if (reels) navController.navigate(ReelsSetupRoute) { launchSingleTop = true }
            else navController.navigate(LimitSetupRoute()) { launchSingleTop = true }
        })
    }) {
        FeatureHeader(stringResource(R.string.wb_limits), stringResource(R.string.wb_a_little_less))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoicePill(stringResource(R.string.wb_app_limits), !reels, { reels = false }, Modifier.weight(1f))
            ChoicePill(stringResource(R.string.wb_short_videos), reels, { reels = true }, Modifier.weight(1f))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FeatureHero(
                stringResource(if (reels) R.string.wb_reels_eyebrow else R.string.wb_daily_eyebrow),
                stringResource(if (reels) R.string.wb_reels_hero else R.string.wb_daily_hero),
                stringResource(if (reels) R.string.wb_reels_body else R.string.wb_daily_body),
                if (reels) C.Coral else C.Blue
            )
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (reels) {
                    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
                    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
                    val goal = drafts.reels ?: ReelsGoalDraft(views = liveLimit)
                    val displayLimit = maxOf(liveLimit, goal.views)
                    val currentViewed = liveViewed
                    val lostStreak = remember { ReelsStreakStore.getLostStreak() }
                    val longestStreak = remember { maxOf(ReelsStreakStore.getLongestStreak(), ReelsStreakStore.getCurrentStreak()) }
                    ReelsStreakQuickCard(lostStreakDays = lostStreak, longestStreakDays = longestStreak)
                    FeatureCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Eyebrow(stringResource(R.string.wb_your_daily_budget), C.Coral)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Outlined.SlowMotionVideo, null, tint = C.Coral)
                        }
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(currentViewed.toString(), style = MaterialTheme.typography.displayLarge, color = C.White)
                            Text(stringResource(R.string.wb_of_views, displayLimit), style = MaterialTheme.typography.bodyMedium, color = C.Muted, modifier = Modifier.padding(bottom = 12.dp))
                        }
                        LinearProgressIndicator(
                            progress = { if (displayLimit > 0) (currentViewed.toFloat() / displayLimit).coerceIn(0f, 1f) else 1f },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = C.Coral,
                            trackColor = C.Outline
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { goal.packages.forEach { AppIcon(appForPackage(it), size = 36) } }
                        TextButton(onClick = dropUnlessStarted {
                            // This link explicitly opens Reels insights, rather than a saved tab.
                            navController.clearBackStack<InsightsRoute>()
                            navController.navigate(InsightsRoute(reels = true)) {
                                popUpTo<HomeRoute> { saveState = true }
                                launchSingleTop = true
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.wb_reels_open_insights), color = C.Blue)
                        }
                    }
                    FeatureCard {
                        SmallInfo(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.wb_reels_keep_messages), C.Blue)
                        Text(stringResource(R.string.wb_reels_keep_messages_body), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                        OutlinedButton(onClick = dropUnlessStarted { navController.navigate(BlockPreviewRoute("reels")) { launchSingleTop = true } }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, C.Outline)) {
                            Text(stringResource(R.string.wb_preview_block), color = C.Coral)
                        }
                    }
                } else {
                    val context = LocalContext.current
                    val limits = drafts.limits
                    if (limits.isEmpty()) {
                        FeatureCard {
                            Icon(Icons.Outlined.Tune, null, tint = C.Blue, modifier = Modifier.size(28.dp))
                            Text(stringResource(R.string.wb_no_limits_title), style = MaterialTheme.typography.titleMedium, color = C.White)
                            Text(stringResource(R.string.wb_no_limits_body), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                        }
                    } else {
                        SectionTitle(stringResource(R.string.wb_daily_allowance))
                        limits.forEach { limit ->
                            val usedMinutes = remember(limit.packageName) {
                                UsageStatsHelper.getTodayAppUsageMinutes(context, limit.packageName)
                            }
                            AppLimitRow(limit, usedMinutes, catalog) {
                                navController.navigate(LimitSetupRoute(limit.packageName)) { launchSingleTop = true }
                            }
                        }
                    }
                    SmallInfo(Icons.Outlined.RestartAlt, stringResource(R.string.wb_daily_reset))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun AppLimitRow(limit: DailyLimitDraft, used: Int?, catalog: List<SelectableApp>, onClick: () -> Unit) {
    val app = appForPackage(limit.packageName, catalog)
    Surface(onClick = dropUnlessStarted(block = rememberDebouncedClick(debounceTime = 300L, onClick = onClick)), shape = RoundedCornerShape(22.dp), color = C.Surface, border = BorderStroke(1.dp, C.Outline.copy(alpha = 0.6f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(app)
                Column(Modifier.weight(1f)) {
                    Text(app.name, style = MaterialTheme.typography.titleMedium, color = C.White)
                    Text(stringResource(R.string.wb_per_day, limit.minutes), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, stringResource(R.string.wb_edit), tint = C.Muted, modifier = Modifier.size(18.dp))
            }
            if (used != null) {
                LinearProgressIndicator(progress = { used.toFloat() / limit.minutes }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = app.color, trackColor = C.Outline)
                Text(stringResource(R.string.wb_used_of, used, limit.minutes), style = MaterialTheme.typography.bodySmall, color = C.Muted)
            } else Text(stringResource(R.string.wb_active_status), style = MaterialTheme.typography.bodySmall, color = C.Green)
        }
    }
}

@Composable
fun LimitSetupScreen(navController: NavController, packageName: String, existing: DailyLimitDraft?, onSaveDraft: (DailyLimitDraft) -> Unit, onRemoveDraft: (String) -> Unit, catalog: List<SelectableApp> = PreviewApps, isLoading: Boolean = false, loadFailed: Boolean = false, isPreview: Boolean = true, onRetry: () -> Unit = {}) {
    var selected by rememberSaveable { mutableStateOf(if (packageName.isEmpty()) emptyList<String>() else listOf(packageName)) }
    var choosing by rememberSaveable { mutableStateOf(packageName.isEmpty()) }
    var minutes by rememberSaveable { mutableIntStateOf(existing?.minutes ?: 30) }
    BackHandler(!choosing && packageName.isEmpty()) { choosing = true }
    FeatureScreen(navController, footer = {
        OnboardingPrimaryButton(stringResource(if (choosing) R.string.wb_continue else R.string.wb_save_limit), {
            if (choosing) choosing = false else {
                onSaveDraft(DailyLimitDraft(selected.first(), minutes))
                navController.popBackStack()
            }
        }, enabled = selected.isNotEmpty() && catalog.isNotEmpty() && !isLoading && !loadFailed)
    }) {
        FeatureHeader(stringResource(R.string.wb_daily_limit_title), onBack = { if (!choosing && packageName.isEmpty()) choosing = true else navController.popBackStack() })
        if (choosing) AppPickerContent(selected, { selected = it }, Modifier.weight(1f), single = true, catalog = catalog, isLoading = isLoading, loadFailed = loadFailed, isPreview = isPreview, onRetry = onRetry) {
            Text(stringResource(R.string.wb_limit_app_question), style = MaterialTheme.typography.headlineLarge, color = C.White)
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val app = appForPackage(selected.first(), catalog)
                AppIcon(app, size = 76)
                Text(app.name, style = MaterialTheme.typography.headlineLarge, color = C.White)
                Text(stringResource(R.string.wb_daily_limit_body), style = MaterialTheme.typography.bodyMedium, color = C.Muted, textAlign = TextAlign.Center)
                FeatureCard {
                    Eyebrow(stringResource(R.string.wb_allowance))
                    Text(stringResource(R.string.wb_minutes, minutes), style = MaterialTheme.typography.displayLarge, color = C.Blue)
                    DurationSelector(minutes, { minutes = it }, 5..180)
                }
                FeatureCard {
                    SmallInfo(Icons.Outlined.NotificationsNone, stringResource(R.string.wb_limit_reminder), C.Coral)
                    SmallInfo(Icons.Outlined.Block, stringResource(R.string.wb_limit_end))
                    SmallInfo(Icons.Outlined.RestartAlt, stringResource(R.string.wb_daily_reset))
                }
                TextButton(onClick = dropUnlessStarted { navController.navigate(BlockPreviewRoute("app")) { launchSingleTop = true } }) { Text(stringResource(R.string.wb_preview_block), color = C.Green) }
                if (existing != null) TextButton(onClick = dropUnlessStarted { onRemoveDraft(selected.first()); navController.popBackStack() }) { Text(stringResource(R.string.wb_remove_limit), color = C.Coral) }
            }
        }
    }
}

@Composable
fun ReelsSetupScreen(navController: NavController, initial: ReelsGoalDraft?, onSaveDraft: (ReelsGoalDraft) -> Unit) {
    LaunchedEffect(Unit) { ReelsQuotaManager.syncFromPrefs() }
    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
    val baseLimit by ReelsQuotaManager.baseLimit.collectAsStateWithLifecycle()
    val bonusViews by ReelsQuotaManager.bonusViews.collectAsStateWithLifecycle()
    var lockRemainingMs by remember { mutableLongStateOf(ReelsQuotaStore.getLockRemainingMs()) }
    val isLocked = lockRemainingMs > 0L
    val lockFormatted = remember(lockRemainingMs) { ReelsQuotaStore.formatLockRemainingTime(lockRemainingMs) }

    var platforms by rememberSaveable { mutableStateOf(initial?.packages ?: listOf(PreviewApps[1].packageName)) }
    var baseViews by rememberSaveable { mutableIntStateOf(initial?.views ?: baseLimit) }
    var cap by rememberSaveable { mutableStateOf(initial?.minutes != 0) }
    var minutes by rememberSaveable { mutableIntStateOf(initial?.minutes?.takeIf { it > 0 } ?: 15) }

    FeatureScreen(navController, footer = {
        OnboardingPrimaryButton(
            text = if (isLocked) stringResource(R.string.wb_reels_locked_btn, lockFormatted) else stringResource(R.string.wb_save_reels),
            onClick = {
                ReelsQuotaManager.updateBaseLimit(baseViews)
                lockRemainingMs = ReelsQuotaStore.getLockRemainingMs()
                onSaveDraft(ReelsGoalDraft(platforms, baseViews, if (cap) minutes else 0))
                navController.popBackStack()
            },
            enabled = !isLocked && platforms.isNotEmpty()
        )
    }) {
        FeatureHeader(stringResource(R.string.wb_short_videos), onBack = { navController.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FeatureHero(stringResource(R.string.wb_reels_eyebrow), stringResource(R.string.wb_reels_setup_hero), stringResource(R.string.wb_reels_setup_body), C.Coral)
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                ReelsQuotaWheelSection(
                    liveViewed = liveViewed,
                    currentLimit = liveLimit,
                    onBonusGranted = { bonus ->
                        ReelsQuotaManager.addBonusQuota(bonus)
                    }
                )
                FeatureCard {
                    Eyebrow(stringResource(R.string.wb_platforms))
                    listOf(PreviewApps[1], PreviewApps[2], PreviewApps[0]).forEach { app ->
                        Surface(onClick = { platforms = if (app.packageName in platforms) platforms - app.packageName else platforms + app.packageName }, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AppIcon(app, size = 40)
                                Column(Modifier.weight(1f)) {
                                    Text(app.name, style = MaterialTheme.typography.titleSmall, color = C.White)
                                    Text(when (app) { PreviewApps[1] -> "Reels"; PreviewApps[2] -> "Shorts"; else -> stringResource(R.string.wb_short_feed) }, style = MaterialTheme.typography.bodySmall, color = C.Muted)
                                }
                                Checkbox(app.packageName in platforms, onCheckedChange = null)
                            }
                        }
                    }
                    Text(stringResource(R.string.wb_reels_support_preview), style = MaterialTheme.typography.bodySmall, color = C.Blue)
                }
                FeatureCard {
                    Eyebrow(stringResource(R.string.wb_total_daily_views))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            stringResource(R.string.wb_views, baseViews),
                            style = MaterialTheme.typography.displaySmall,
                            color = C.Coral
                        )
                        if (bonusViews > 0) {
                            Text(
                                text = "+$bonusViews bonus",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFD700),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }

                    if (isLocked) {
                        Surface(
                            color = C.Coral.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, C.Coral.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Lock, null, tint = C.Coral, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = stringResource(R.string.wb_reels_locked_banner, lockFormatted),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = C.White
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        ReelsQuotaStore.unlockBaseLimitForTest()
                                        lockRemainingMs = ReelsQuotaStore.getLockRemainingMs()
                                    },
                                    modifier = Modifier.align(Alignment.End),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.wb_reels_unlock_test),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFB800)
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30, 50, 100, 200).forEach { count ->
                            ChoicePill(
                                "$count",
                                baseViews == count,
                                { if (!isLocked) baseViews = count }
                            )
                        }
                    }
                    Slider(
                        value = baseViews.coerceIn(5, 200).toFloat(),
                        onValueChange = { if (!isLocked) baseViews = (it.toInt() / 5 * 5).coerceIn(5, 200) },
                        enabled = !isLocked,
                        valueRange = 5f..200f,
                        steps = 38,
                        colors = SliderDefaults.colors(
                            thumbColor = if (isLocked) C.Muted else C.Coral,
                            activeTrackColor = if (isLocked) C.Muted.copy(alpha = 0.5f) else C.Coral,
                            inactiveTrackColor = C.Outline
                        )
                    )
                    Text(stringResource(R.string.wb_shared_budget), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
                FeatureCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.wb_time_safety_net), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.wb_time_safety_body), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                        }
                        Switch(cap, { cap = it })
                    }
                    if (cap) {
                        Text(stringResource(R.string.wb_minutes, minutes), style = MaterialTheme.typography.headlineSmall, color = C.Blue)
                        DurationSelector(minutes, { minutes = it }, 5..60)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
