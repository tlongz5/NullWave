package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsQuotaStore
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.OnboardingColors as C

@Composable
fun ReelsSetupScreen(
    navController: NavController,
    initial: ReelsGoalDraft?,
    onSaveDraft: (ReelsGoalDraft) -> Unit
) {
    LaunchedEffect(Unit) { ReelsQuotaManager.syncFromPrefs() }
    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
    val baseLimit by ReelsQuotaManager.baseLimit.collectAsStateWithLifecycle()
    val bonusViews by ReelsQuotaManager.bonusViews.collectAsStateWithLifecycle()
    var lockRemainingMs by remember { mutableLongStateOf(ReelsQuotaStore.getLockRemainingMs()) }
    val isLocked = lockRemainingMs > 0L
    val lockFormatted = remember(lockRemainingMs) { ReelsQuotaStore.formatLockRemainingTime(lockRemainingMs) }

    var platforms by rememberSaveable { mutableStateOf(initial?.packages ?: listOf(PreviewApps[1].packageName, PreviewApps[2].packageName)) }
    var baseViews by rememberSaveable { mutableIntStateOf(initial?.views ?: baseLimit) }
    var cap by rememberSaveable { mutableStateOf(initial?.minutes != 0) }
    var minutes by rememberSaveable { mutableIntStateOf(initial?.minutes?.takeIf { it > 0 } ?: 15) }

    FeatureScreen(navController, selected = WellbeingTab.REELS, footer = {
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
            FeatureHero(
                stringResource(R.string.wb_reels_eyebrow),
                stringResource(R.string.wb_reels_setup_hero),
                stringResource(R.string.wb_reels_setup_body),
                C.Coral
            )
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
                        Surface(
                            onClick = {
                                platforms = if (app.packageName in platforms) platforms - app.packageName else platforms + app.packageName
                            },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIcon(app, size = 40)
                                Column(Modifier.weight(1f)) {
                                    Text(app.name, style = MaterialTheme.typography.titleSmall, color = C.White)
                                    Text(
                                        when (app) {
                                            PreviewApps[1] -> "Reels"
                                            PreviewApps[2] -> "Shorts"
                                            else -> stringResource(R.string.wb_short_feed)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = C.Muted
                                    )
                                }
                                Checkbox(app.packageName in platforms, onCheckedChange = null)
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.wb_reels_support_preview),
                        style = MaterialTheme.typography.bodySmall,
                        color = C.Blue
                    )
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
                                        color = C.White,
                                        modifier = Modifier.weight(1f)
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
