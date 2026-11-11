package com.example.nullwave.ui.screen.wellbeing

import android.widget.ImageView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.LimitSetupRoute
import com.example.nullwave.nav.ReelsSetupRoute
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.screen.overlay.ReelsBlockOverlay
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.UsageStatsHelper

@Composable
fun InsightsScreen(navController: NavController, initialReels: Boolean = false) {
    var week by rememberSaveable { mutableStateOf(false) }
    var reels by rememberSaveable(initialReels) { mutableStateOf(initialReels) }
    var selectedBar by rememberSaveable { mutableIntStateOf(3) }
    FeatureScreen(navController, WellbeingTab.INSIGHTS) {
        FeatureHeader(stringResource(R.string.wb_insights), stringResource(R.string.wb_know_your_day))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoicePill(stringResource(R.string.wb_app_limits), !reels, { reels = false }, Modifier.weight(1f))
            ChoicePill(stringResource(R.string.wb_short_videos), reels, { reels = true }, Modifier.weight(1f))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FeatureHero(
                stringResource(if (reels) R.string.wb_reels_insights_eyebrow else R.string.wb_insights_eyebrow),
                stringResource(if (reels) R.string.wb_reels_insights_hero else R.string.wb_insights_hero),
                stringResource(if (reels) R.string.wb_reels_insights_body else R.string.wb_insights_body),
                if (reels) C.Coral else C.Blue
            )
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoicePill(stringResource(R.string.wb_today), !week, { week = false; selectedBar = 3 }, Modifier.weight(1f))
                    ChoicePill(stringResource(R.string.wb_this_week), week, { week = true; selectedBar = 3 }, Modifier.weight(1f))
                }
                if (reels) {
                    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
                    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
                    val realReelsData = remember(liveLimit, liveViewed, week) {
                        val totalViewed = if (week) (liveViewed * 4).coerceAtLeast(liveViewed) else liveViewed
                        SampleReelsToday.copy(
                            viewed = totalViewed,
                            dailyLimit = liveLimit,
                            excess = maxOf(0, totalViewed - liveLimit),
                            currentStreak = ReelsStreakStore.getCurrentStreak(),
                            longestStreak = maxOf(ReelsStreakStore.getLongestStreak(), ReelsStreakStore.getCurrentStreak()),
                            lostStreak = ReelsStreakStore.getLostStreak()
                        )
                    }
                    ReelsInsightsPanel(week, realReelsData) { navController.navigate(ReelsSetupRoute) { launchSingleTop = true } }
                } else {
                    val context = LocalContext.current
                    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
                    val todayScreenTime = remember { UsageStatsHelper.getTodayTotalScreenTimeMinutes(context) }
                    val weeklyScreenTime = remember { UsageStatsHelper.getWeeklyScreenTimeMinutes(context) }
                    val topApps = remember { UsageStatsHelper.getTodayTopApps(context, limit = 5) }

                    FeatureCard {
                        Eyebrow(stringResource(R.string.wb_screen_time))
                        Text(
                            stringResource(R.string.wb_minutes, if (week) weeklyScreenTime.sum() else todayScreenTime),
                            style = MaterialTheme.typography.displaySmall,
                            color = C.White
                        )
                        SmallInfo(Icons.Outlined.SouthEast, stringResource(R.string.wb_sample_comparison), C.Green)
                        Spacer(Modifier.height(4.dp))
                        val amounts = if (week) weeklyScreenTime else listOf(
                            (todayScreenTime * 0.05).toInt(),
                            (todayScreenTime * 0.12).toInt(),
                            (todayScreenTime * 0.28).toInt(),
                            (todayScreenTime * 0.35).toInt(),
                            (todayScreenTime * 0.15).toInt(),
                            (todayScreenTime * 0.05).toInt()
                        )
                        val labels = stringResource(if (week) R.string.wb_day_labels else R.string.wb_hour_labels).split(",")
                        val selection = selectedBar.coerceIn(amounts.indices)
                        UsageBarChart(amounts, labels, selection, { selectedBar = it })
                        Text(stringResource(R.string.wb_chart_item, labels[selection], amounts[selection]), style = MaterialTheme.typography.bodySmall, color = C.Blue, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MetricCard(liveViewed.toString(), stringResource(R.string.wb_reels_recorded), C.Coral, Modifier.weight(1f))
                        val focusEstimate = if (week) (weeklyScreenTime.sum() / 4) else (todayScreenTime / 4)
                        MetricCard(focusEstimate.toString(), stringResource(R.string.wb_focus_minutes), C.Green, Modifier.weight(1f))
                    }
                    SectionTitle(stringResource(R.string.wb_most_used))
                    FeatureCard {
                        val displayApps = if (topApps.isNotEmpty()) {
                            topApps
                        } else {
                            listOf(PreviewApps[0].packageName to 0, PreviewApps[1].packageName to 0, PreviewApps[2].packageName to 0)
                        }
                        val maxMinutes = displayApps.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                        displayApps.forEachIndexed { index, (pkg, minutes) ->
                            val app = appForPackage(pkg)
                            Surface(onClick = dropUnlessStarted { navController.navigate(LimitSetupRoute(app.packageName)) { launchSingleTop = true } }, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AppIcon(app, size = 40)
                                    Column(Modifier.weight(1f)) {
                                        Text(app.name, style = MaterialTheme.typography.titleSmall, color = C.White)
                                        LinearProgressIndicator(progress = { (minutes.toFloat() / maxMinutes).coerceIn(0f, 1f) }, color = app.color, trackColor = C.Outline.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp).clip(CircleShape))
                                    }
                                    Text(stringResource(R.string.wb_minutes, minutes), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                                }
                            }
                            if (index < displayApps.lastIndex) HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                        }
                    }
                    Text(stringResource(R.string.wb_stats_action_hint), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MetricCard(value: String, label: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier, color = accent.copy(alpha = 0.08f), shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, accent.copy(alpha = 0.2f))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = accent)
            Text(label, style = MaterialTheme.typography.bodySmall, color = C.Muted)
        }
    }
}

@Composable
fun BlockPreviewScreen(navController: NavController, kind: String) {
    if (kind == "reels") {
        NullWaveBrandTheme {
            ReelsBlockOverlay(
                isVisible = true,
                viewed = 10,
                limit = 10,
                onNegotiateQuota = dropUnlessStarted {
                    navController.navigate(ReelsSetupRoute) { launchSingleTop = true }
                },
                onDismiss = dropUnlessStarted { navController.popBackStack() }
            )
        }
        return
    }
    val focus = kind == "focus"
    FeatureScreen(navController, footer = {
        OnboardingPrimaryButton(stringResource(R.string.wb_close_preview), { navController.popBackStack() })
    }) {
        FeatureHeader(stringResource(R.string.wb_preview_title), onBack = dropUnlessStarted { navController.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Eyebrow(stringResource(if (focus) R.string.wb_focus_eyebrow else R.string.wb_enough_for_today), C.Green)
            Box(Modifier.size(216.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { if (focus) 0.65f else 1f }, modifier = Modifier.fillMaxSize(), color = C.Green, strokeWidth = 3.dp, trackColor = C.Outline)
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageResource(R.drawable.ic_block_content)
                            (drawable as? android.graphics.drawable.Animatable)?.start()
                        }
                    },
                    modifier = Modifier.size(168.dp)
                )
            }
            Text(stringResource(if (focus) R.string.wb_block_focus_title else R.string.wb_block_app_title), style = MaterialTheme.typography.displaySmall, color = C.White, textAlign = TextAlign.Center)
            Text(stringResource(if (focus) R.string.wb_block_focus_body else R.string.wb_block_app_body), style = MaterialTheme.typography.bodyMedium, color = C.Muted, textAlign = TextAlign.Center)
            FeatureCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (focus) Icons.Outlined.Schedule else Icons.Outlined.SlowMotionVideo, null, tint = C.Blue)
                    Text(stringResource(if (focus) R.string.wb_sample_remaining else R.string.wb_sample_app_done), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Preview(name = "Focus hub", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun FocusHubPreview() { FocusHubScreen(rememberNavController(), null) }

@Preview(name = "App selection", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun FocusSetupPreview() { FocusSetupScreen(rememberNavController(), null, onSaveDraft = {}) }

@Preview(name = "Daily limits", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun LimitsPreview() { LimitsScreen(rememberNavController(), WellbeingDrafts()) }

@Preview(name = "Short videos", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun ReelsPreview() { LimitsScreen(rememberNavController(), WellbeingDrafts(), true) }

@Preview(name = "Usage insights", widthDp = 390, heightDp = 844, locale = "vi")
@Preview(name = "Insights compact", widthDp = 320, heightDp = 640, fontScale = 1.3f, locale = "vi")
@Composable
private fun InsightsPreview() { InsightsScreen(rememberNavController()) }

@Preview(name = "Reels insights", widthDp = 390, heightDp = 844, locale = "vi")
@Preview(name = "Reels insights compact", widthDp = 320, heightDp = 640, fontScale = 1.3f, locale = "vi")
@Composable
private fun ReelsInsightsPreview() { InsightsScreen(rememberNavController(), initialReels = true) }

@Preview(name = "Video budget setup", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun ReelsSetupPreview() { ReelsSetupScreen(rememberNavController(), null, {}) }

@Preview(name = "App allowance setup", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun LimitSetupPreview() { LimitSetupScreen(rememberNavController(), PreviewApps[0].packageName, null, {}, {}) }

@Preview(name = "Blocking screen preview", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun BlockingPreview() { BlockPreviewScreen(rememberNavController(), "reels") }
