package com.example.nullwave.ui.screen.wellbeing

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import com.example.nullwave.R
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.ui.components.AnimatedWebpImage
import com.example.nullwave.ui.components.StreakFlame
import com.example.nullwave.ui.components.StreakFlamePreviewDialog
import com.example.nullwave.ui.components.StreakFlameTier
import com.example.nullwave.ui.screen.home.HomeGuideTarget
import com.example.nullwave.ui.screen.home.appGuideTarget
import com.example.nullwave.utils.findActivity
import com.example.nullwave.utils.rememberDebouncedClick
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.ui.theme.OnboardingColors as C

enum class ReelsDayStatus { WITHIN_LIMIT, OVER_LIMIT, TODAY, NO_DATA, UPCOMING }

/** A null view count indicates no tracked record exists for that calendar day. */
data class ReelsDayUi(
    val viewed: Int?,
    val limit: Int,
    val excess: Int,
    val status: ReelsDayStatus = ReelsDayStatus.WITHIN_LIMIT,
    val dateMillis: Long? = null
)

data class ReelsPlatformUi(
    val packageName: String,
    val viewed: Int,
    val minutes: Int,
    val seconds: Int = minutes * 60
)

data class ReelsInsightsUi(
    val viewed: Int,
    val dailyLimit: Int,
    val excess: Int,
    val increase: Int?,
    val daysOverLimit: Int,
    val days: List<ReelsDayUi>,
    val platforms: List<ReelsPlatformUi>,
    val currentStreak: Int? = null,
    val longestStreak: Int? = null,
    val lostStreak: Int = 0,
    val calendarDays: List<ReelsDayUi> = emptyList(),
    val recordedDaysInWeek: Int = 0,
    val daysOnGoalInWeek: Int = 0
)

@Composable
internal fun ReelsInsightsPanel(week: Boolean, data: ReelsInsightsUi) {
    OverviewMetricsCard(week = week, data = data)
    SevenDayChartCard(data = data)
    ReelsStreakCalendar(data = data)
    PlatformsBreakdownCard(data = data)
}

@Composable
private fun OverviewMetricsCard(week: Boolean, data: ReelsInsightsUi) {
    val isOverToday = !week && data.viewed > data.dailyLimit
    val isOverWeek = week && data.excess > 0
    val statusColor = when {
        isOverToday || isOverWeek -> C.Coral
        else -> C.Green
    }
    val statusLabel = when {
        isOverToday -> stringResource(R.string.wb_reels_status_over, data.excess)
        isOverWeek -> stringResource(R.string.wb_reels_over_days, data.daysOverLimit)
        else -> stringResource(R.string.wb_reels_status_within)
    }

    FeatureCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.weight(1f)) {
                Eyebrow(
                    stringResource(if (week) R.string.wb_reels_week_total else R.string.wb_reels_today_total),
                    C.Coral
                )
            }
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = data.viewed.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = C.White
                    )
                    Text(
                        text = if (week) {
                            stringResource(R.string.wb_reels_recorded)
                        } else {
                            stringResource(R.string.wb_insights_of_reels, data.dailyLimit)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = C.Muted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                ComparisonChip(week = week, increase = data.increase)
            }

            AnimatedWebpImage(
                resId = R.drawable.ic_insight,
                contentDescription = null,
                modifier = Modifier.size(92.dp)
            )
        }

        if (!week) {
            val rawRatio = data.viewed.toFloat() / data.dailyLimit.coerceAtLeast(1)
            val targetProgress = rawRatio.coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = tween(420),
                label = "quotaProgress"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(C.Outline.copy(alpha = 0.45f))
            ) {
                if (animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress)
                            .clip(RoundedCornerShape(999.dp))
                            .background(characterGradientBrush(topRatio = rawRatio, vertical = false))
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!week) {
                ReelsStatTile(
                    value = stringResource(R.string.wb_insights_reels, data.dailyLimit),
                    label = stringResource(R.string.wb_reels_daily_goal),
                    color = C.Blue,
                    modifier = Modifier.weight(1f)
                )
                val remaining = (data.dailyLimit - data.viewed).coerceAtLeast(0)
                ReelsStatTile(
                    value = if (data.excess > 0) {
                        stringResource(R.string.wb_reels_excess_number, data.excess)
                    } else {
                        stringResource(R.string.wb_insights_remaining_views, remaining)
                    },
                    label = stringResource(
                        if (data.excess > 0) R.string.wb_reels_over_today else R.string.wb_insights_remaining_label
                    ),
                    color = if (data.excess > 0) C.Coral else C.Green,
                    modifier = Modifier.weight(1f)
                )
            } else {
                val activeDays = data.recordedDaysInWeek.coerceAtLeast(1)
                val avgViews = (data.viewed.toFloat() / activeDays).toInt()
                ReelsStatTile(
                    value = stringResource(R.string.wb_insights_reels, avgViews),
                    label = stringResource(R.string.wb_insights_avg_per_day),
                    color = C.Blue,
                    modifier = Modifier.weight(1f)
                )
                ReelsStatTile(
                    value = stringResource(R.string.wb_insights_days_of_total, data.daysOnGoalInWeek, activeDays),
                    label = stringResource(R.string.wb_insights_days_on_goal),
                    color = if (data.daysOverLimit > 0) C.Coral else C.Green,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ComparisonChip(week: Boolean, increase: Int?) {
    val (icon, text, color) = when {
        increase == null -> Triple(
            Icons.Outlined.Schedule,
            stringResource(if (week) R.string.wb_insights_no_prior_week else R.string.wb_insights_no_prior_day),
            C.Muted
        )
        increase == 0 -> Triple(
            Icons.Outlined.HorizontalRule,
            stringResource(if (week) R.string.wb_insights_same_as_last_week else R.string.wb_insights_same_as_yesterday),
            C.Blue
        )
        increase < 0 -> Triple(
            Icons.Outlined.SouthEast,
            stringResource(
                if (week) R.string.wb_reels_week_decrease else R.string.wb_reels_day_decrease,
                kotlin.math.abs(increase)
            ),
            C.Green
        )
        else -> Triple(
            Icons.Outlined.NorthEast,
            stringResource(
                if (week) R.string.wb_reels_week_increase else R.string.wb_reels_day_increase,
                increase
            ),
            C.Coral
        )
    }
    SmallInfo(icon = icon, text = text, color = color)
}

@Composable
private fun SevenDayChartCard(data: ReelsInsightsUi) {
    if (data.days.isEmpty()) return
    var selectedDay by rememberSaveable(data.days.size) { mutableIntStateOf(data.days.lastIndex) }
    val weekdayLabels = stringResource(R.string.wb_day_labels).split(",")
    val labels = remember(data.days, weekdayLabels) {
        data.days.mapIndexed { index, day ->
            weekdayLabels.getOrElse(day.dateMillis?.let(::weekdayIndex) ?: index) { "—" }
        }
    }
    val selection = selectedDay.coerceIn(0, data.days.lastIndex)
    val selected = data.days.getOrNull(selection)

    FeatureCard(
        modifier = Modifier.appGuideTarget(HomeGuideTarget.INSIGHTS_CHART)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.wb_reels_seven_day_trend),
                style = MaterialTheme.typography.titleMedium,
                color = C.White,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = C.Blue.copy(alpha = 0.12f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .width(10.dp)
                            .height(2.dp)
                            .background(C.Blue)
                    )
                    Text(
                        text = stringResource(R.string.wb_insights_of_reels, data.dailyLimit).removePrefix("/ "),
                        style = MaterialTheme.typography.labelSmall,
                        color = C.Blue
                    )
                }
            }
        }

        UsageBarChart(
            values = data.days.map { it.viewed },
            labels = labels,
            selected = selection,
            onSelect = { selectedDay = it },
            coral = true,
            limit = data.dailyLimit,
            views = true
        )

        if (selected != null) {
            val locale = currentLocale()
            val formattedDate = selected.dateMillis?.let {
                SimpleDateFormat("EEE, dd MMM", locale).format(Date(it))
            } ?: labels[selection]

            Surface(
                color = C.Navy.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, selected.color.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(formattedDate, style = MaterialTheme.typography.titleSmall, color = C.White)
                        Text(reelsDayStatusLabel(selected), style = MaterialTheme.typography.bodySmall, color = selected.color)
                    }
                    Text(
                        text = if (selected.viewed != null) "${selected.viewed} / ${selected.limit}" else "—",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = selected.color
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformsBreakdownCard(data: ReelsInsightsUi) {
    FeatureCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.wb_reels_by_platform),
                style = MaterialTheme.typography.titleMedium,
                color = C.White,
                modifier = Modifier.weight(1f)
            )
            if (data.platforms.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.wb_insights_reels, data.platforms.sumOf { it.viewed }),
                    style = MaterialTheme.typography.labelMedium,
                    color = C.Muted
                )
            }
        }

        if (data.platforms.isEmpty()) {
            Surface(
                color = C.Navy.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.PlayCircleOutline,
                        contentDescription = null,
                        tint = C.Muted,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.wb_insights_no_views_period),
                        style = MaterialTheme.typography.bodySmall,
                        color = C.Muted
                    )
                }
            }
        } else {
            val totalPlatformViews = data.platforms.sumOf { it.viewed }.coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                data.platforms.forEach { row ->
                    val app = appForPackage(row.packageName)
                    val pct = ((row.viewed.toFloat() / totalPlatformViews) * 100f).toInt().coerceIn(1, 100)
                    val barRatio = (row.viewed.toFloat() / totalPlatformViews).coerceIn(0.04f, 1f)
                    val durationText = formatWatchDuration(row.seconds)

                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIcon(app, size = 34)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = C.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.wb_insights_share_pct, pct),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = C.Muted
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.wb_insights_reels, row.viewed),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = C.White
                                )
                                if (durationText != null) {
                                    Text(
                                        text = durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = C.Muted
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(C.Outline.copy(alpha = 0.35f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(barRatio)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(app.color)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatWatchDuration(totalSeconds: Int): String? {
    if (totalSeconds <= 0) return null
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return when {
        mins <= 0 -> stringResource(R.string.wb_insights_duration_sec, secs)
        secs == 0 -> stringResource(R.string.wb_minutes, mins)
        else -> stringResource(R.string.wb_insights_duration_min_sec, mins, secs)
    }
}

@Composable
private fun ReelsStatTile(value: String, label: String, color: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.09f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val ReelsDayUi.color: Color
    get() = when {
        viewed == null -> C.Muted
        status == ReelsDayStatus.TODAY && excess > 0 -> C.Coral
        else -> when (status) {
            ReelsDayStatus.WITHIN_LIMIT -> C.Green
            ReelsDayStatus.OVER_LIMIT -> C.Coral
            ReelsDayStatus.TODAY -> C.Blue
            ReelsDayStatus.NO_DATA, ReelsDayStatus.UPCOMING -> C.Muted
        }
    }

@Composable
private fun reelsDayStatusLabel(day: ReelsDayUi): String {
    if (day.viewed == null && day.status != ReelsDayStatus.UPCOMING) {
        return stringResource(R.string.wb_reels_status_unknown)
    }
    return when (day.status) {
        ReelsDayStatus.WITHIN_LIMIT -> stringResource(
            if (day.viewed == day.limit) R.string.wb_reels_status_goal else R.string.wb_reels_status_within
        )
        ReelsDayStatus.OVER_LIMIT -> stringResource(R.string.wb_reels_status_over, day.excess)
        ReelsDayStatus.TODAY -> if (day.excess > 0) stringResource(R.string.wb_reels_status_over, day.excess)
            else stringResource(R.string.wb_reels_status_today)
        ReelsDayStatus.NO_DATA -> stringResource(R.string.wb_reels_status_unknown)
        ReelsDayStatus.UPCOMING -> stringResource(R.string.wb_reels_status_upcoming)
    }
}

private class StreakRecoveryController(
    val restoredDaysToday: Int,
    val isLoadingAd: Boolean,
    val adLoadError: Boolean,
    val onRestoreClick: () -> Unit
)

@Composable
private fun rememberStreakRecoveryController(
    activity: Activity?,
    onRewardPersist: () -> Unit = { ReelsStreakStore.restoreLostStreak() }
): StreakRecoveryController {
    LaunchedEffect(Unit) { ReelsStreakStore.syncFromPrefs() }
    val restoredDaysToday by ReelsStreakStore.restoredDaysToday.collectAsStateWithLifecycle()
    var isLoadingAd by remember { mutableStateOf(false) }
    var adLoadError by remember { mutableStateOf(false) }
    var isScreenActive by remember { mutableStateOf(true) }
    val adRequestToken = remember { Any() }

    DisposableEffect(Unit) {
        onDispose {
            isScreenActive = false
            RewardedAdManager.cancelPendingShow(adRequestToken)
        }
    }

    LaunchedEffect(adLoadError) {
        if (adLoadError) {
            delay(4500L)
            adLoadError = false
        }
    }

    return StreakRecoveryController(
        restoredDaysToday = restoredDaysToday,
        isLoadingAd = isLoadingAd,
        adLoadError = adLoadError,
        onRestoreClick = {
            if (!isLoadingAd) {
                adLoadError = false
                isLoadingAd = true
                RewardedAdManager.showRewardedAd(
                    activity = activity,
                    requestToken = adRequestToken,
                    isRequestActive = { isScreenActive },
                    onPersistReward = onRewardPersist,
                    onAdDismissedAfterReward = { isLoadingAd = false },
                    onAdClosedWithoutReward = { isLoadingAd = false },
                    onAdFailed = {
                        isLoadingAd = false
                        adLoadError = true
                    }
                )
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReelsStreakQuickCard(
    lostStreakDays: Int = 7,
    longestStreakDays: Int = 9
) {
    val context = LocalContext.current
    var previewRestored by rememberSaveable { mutableStateOf(false) }
    val recovery = rememberStreakRecoveryController(
        activity = remember(context) { context.findActivity() },
        onRewardPersist = {
            if (!ReelsStreakStore.restoreLostStreak()) {
                previewRestored = true
            }
        }
    )
    val isRestored = recovery.restoredDaysToday > 0 || previewRestored
    var showAdSuggestion by remember { mutableStateOf(false) }

    val effectiveStreak = if (isRestored) lostStreakDays else 0
    val isStreakLostOver3Days = !isRestored && lostStreakDays > 3
    val tier = StreakFlameTier.forDays(effectiveStreak)

    LaunchedEffect(isStreakLostOver3Days) {
        if (isStreakLostOver3Days) {
            showAdSuggestion = false
            delay(3000L)
            showAdSuggestion = true
        } else {
            showAdSuggestion = false
        }
    }

    FeatureCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Eyebrow(stringResource(R.string.wb_reels_streak_title), tier.accent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = effectiveStreak.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = C.White
                    )
                    AnimatedVisibility(
                        visible = showAdSuggestion && isStreakLostOver3Days,
                        enter = fadeIn(tween(320)) + expandHorizontally(tween(360)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        StreakRecoveryCalloutBadge(
                            isLoading = recovery.isLoadingAd,
                            onRestoreClick = recovery.onRestoreClick
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.wb_streak_consecutive_days),
                    style = MaterialTheme.typography.bodyMedium,
                    color = C.Muted
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.wb_reels_streak_best,
                        maxOf(effectiveStreak, longestStreakDays),
                        maxOf(effectiveStreak, longestStreakDays)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tier.accent
                )
                if (isRestored && lostStreakDays > 3) {
                    Text(
                        text = stringResource(R.string.wb_streak_restored_success, lostStreakDays),
                        style = MaterialTheme.typography.labelSmall,
                        color = C.Green
                    )
                } else if (recovery.adLoadError) {
                    Text(
                        text = stringResource(R.string.wb_ad_load_failed),
                        style = MaterialTheme.typography.labelSmall,
                        color = C.Coral
                    )
                }
            }
            StreakFlame(
                tier = tier,
                modifier = Modifier.size(width = 88.dp, height = 116.dp)
            )
        }
    }
}

@Composable
private fun StreakRecoveryCalloutBadge(
    isLoading: Boolean,
    onRestoreClick: () -> Unit
) {
    val gold = Color(0xFFFFD166)
    val infiniteTransition = rememberInfiniteTransition(label = "calloutPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val debouncedRestore = rememberDebouncedClick(onClick = onRestoreClick)

    Surface(
        onClick = debouncedRestore,
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, gold.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = Modifier.graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
        }
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3E2414),
                            Color(0xFF28192C)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = gold,
                        strokeWidth = 2.dp
                    )
                } else {
                    Surface(
                        color = gold.copy(alpha = 0.2f),
                        shape = CircleShape
                    ) {
                        Icon(
                            Icons.Outlined.OndemandVideo,
                            contentDescription = null,
                            tint = gold,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.wb_streak_lost_badge_title),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = C.Muted
                    )
                    Text(
                        text = stringResource(R.string.wb_streak_restore_ad_cta),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = gold
                    )
                }
            }
        }
    }
}

@Composable
private fun currentLocale(): Locale {
    val locales = LocalConfiguration.current.locales
    return if (locales.isEmpty) Locale.US else locales[0]
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReelsStreakCalendar(data: ReelsInsightsUi) {
    val context = LocalContext.current
    val locale = currentLocale()
    val recovery = rememberStreakRecoveryController(remember(context) { context.findActivity() })
    val restoredDays = recovery.restoredDaysToday
    var showAdSuggestion by remember { mutableStateOf(false) }
    var showStreakPreview by rememberSaveable { mutableStateOf(false) }

    val effectiveStreak = data.currentStreak
    val isStreakLostOver3Days = restoredDays == 0 && (effectiveStreak ?: 0) == 0 && data.lostStreak > 3

    LaunchedEffect(isStreakLostOver3Days) {
        if (isStreakLostOver3Days) {
            showAdSuggestion = false
            delay(3000L)
            showAdSuggestion = true
        } else {
            showAdSuggestion = false
        }
    }

    val tier = StreakFlameTier.forDays(effectiveStreak)
    val days = data.calendarDays.ifEmpty { data.days }.filter { it.dateMillis != null }.sortedBy { it.dateMillis }
    var selectedDate by rememberSaveable(days.firstOrNull()?.dateMillis, days.lastOrNull()?.dateMillis) {
        mutableStateOf(days.lastOrNull()?.dateMillis)
    }
    val selected = days.firstOrNull { it.dateMillis == selectedDate }
    val next = StreakFlameTier.entries.firstOrNull { it.start > (effectiveStreak ?: 0) }

    FeatureCard {
        Row(
            Modifier
                .fillMaxWidth()
                .appGuideTarget(HomeGuideTarget.INSIGHTS_STREAK),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Eyebrow(stringResource(R.string.wb_reels_streak_title), tier.accent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        effectiveStreak?.toString() ?: "—",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = C.White
                    )
                    AnimatedVisibility(
                        visible = showAdSuggestion && isStreakLostOver3Days,
                        enter = fadeIn(tween(320)) + expandHorizontally(tween(360)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        StreakRecoveryCalloutBadge(
                            isLoading = recovery.isLoadingAd,
                            onRestoreClick = recovery.onRestoreClick
                        )
                    }
                }
                Text(stringResource(R.string.wb_streak_consecutive_days), style = MaterialTheme.typography.bodySmall, color = C.Muted)
                Surface(
                    color = tier.accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        if (data.longestStreak != null) pluralStringResource(R.plurals.wb_reels_streak_best, data.longestStreak, data.longestStreak)
                        else stringResource(R.string.wb_reels_streak_best_unknown),
                        style = MaterialTheme.typography.labelSmall,
                        color = tier.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (restoredDays > 0) {
                    Text(
                        text = stringResource(R.string.wb_streak_restored_success, restoredDays),
                        style = MaterialTheme.typography.labelSmall,
                        color = C.Green
                    )
                } else if (recovery.adLoadError) {
                    Text(
                        text = stringResource(R.string.wb_ad_load_failed),
                        style = MaterialTheme.typography.labelSmall,
                        color = C.Coral
                    )
                }
            }
            StreakFlame(
                tier = tier,
                modifier = Modifier
                    .size(width = 88.dp, height = 118.dp)
                    .clickable { showStreakPreview = true }
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StreakFlameTier.entries.filter { it != StreakFlameTier.QUIET }.forEach { level ->
                val unlocked = (effectiveStreak ?: 0) >= level.start
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (unlocked) level.accent else C.Outline.copy(alpha = 0.45f))
                    )
                    Text("${level.start}+", style = MaterialTheme.typography.labelSmall, color = if (unlocked) level.accent else C.Muted)
                }
            }
        }
        Text(
            if (effectiveStreak == null) stringResource(R.string.wb_reels_streak_unknown)
            else if (next != null) stringResource(R.string.wb_streak_next_tier, next.start - effectiveStreak, next.start)
            else stringResource(R.string.wb_streak_top_tier),
            style = MaterialTheme.typography.bodySmall,
            color = C.Muted
        )

        HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.wb_streak_calendar_title),
                style = MaterialTheme.typography.titleSmall,
                color = C.White,
                modifier = Modifier.weight(1f)
            )
            days.lastOrNull()?.dateMillis?.let { date ->
                val yearFormat = SimpleDateFormat("yyyy", locale)
                val endYear = yearFormat.format(Date(date))
                val startYear = yearFormat.format(Date(days.first().dateMillis ?: date))
                Text(if (startYear == endYear) endYear else "$startYear–$endYear", style = MaterialTheme.typography.labelSmall, color = C.Muted)
            }
        }
        if (days.isEmpty()) {
            Text(stringResource(R.string.wb_reels_history_empty), style = MaterialTheme.typography.bodySmall, color = C.Muted)
        } else {
            StreakHeatmap(days, selectedDate) { selectedDate = it }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegend(C.Green, stringResource(R.string.wb_streak_legend_met))
                CalendarLegend(C.Coral, stringResource(R.string.wb_streak_legend_over))
                CalendarLegend(C.Blue, stringResource(R.string.wb_today))
                CalendarLegend(C.Outline.copy(alpha = 0.35f), stringResource(R.string.wb_reels_status_unknown))
            }
            if (selected != null) {
                Surface(color = C.Navy.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                SimpleDateFormat("EEE, dd MMM yyyy", locale).format(Date(selected.dateMillis ?: 0)),
                                style = MaterialTheme.typography.bodySmall,
                                color = C.White
                            )
                            Text(reelsDayStatusLabel(selected), style = MaterialTheme.typography.labelSmall, color = selected.color)
                        }
                        Text("${selected.viewed ?: "—"} / ${selected.limit}", style = MaterialTheme.typography.titleSmall, color = selected.color)
                    }
                }
            }
        }
    }

    if (showStreakPreview) {
        StreakFlamePreviewDialog(
            currentDays = effectiveStreak ?: 0,
            onDismiss = { showStreakPreview = false }
        )
    }
}

@Composable
private fun CalendarLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Muted)
    }
}

@Composable
private fun StreakHeatmap(days: List<ReelsDayUi>, selectedDate: Long?, onSelect: (Long) -> Unit) {
    val locale = currentLocale()
    val firstDate = days.firstOrNull()?.dateMillis ?: return
    val leading = weekdayIndex(firstDate)
    val weeks = remember(days) { (List<ReelsDayUi?>(leading) { null } + days).chunked(7) }
    val scroll = rememberScrollState()
    LaunchedEffect(weeks.size, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    val cellSize = 15.dp
    val gap = 4.dp
    val pitch = cellSize + gap
    val weekdayLabels = stringResource(R.string.wb_day_labels).split(",")
    val months = stringResource(R.string.wb_streak_month_labels).split(",")

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(7) { index ->
                Text(
                    if (index % 2 == 0) weekdayLabels.getOrElse(index) { "" } else "",
                    modifier = Modifier.width(20.dp).height(cellSize),
                    style = MaterialTheme.typography.labelSmall,
                    color = C.Muted
                )
            }
        }
        Column(Modifier.weight(1f).horizontalScroll(scroll)) {
            Box(Modifier.width(pitch * weeks.size + 12.dp).height(20.dp)) {
                weeks.forEachIndexed { column, week ->
                    val monthStart = week.firstOrNull { day -> day?.dateMillis?.let { calendarAt(it).get(Calendar.DAY_OF_MONTH) == 1 } == true }
                        ?: if (column == 0) week.firstOrNull { it != null } else null
                    monthStart?.dateMillis?.let { time ->
                        val month = calendarAt(time).get(Calendar.MONTH)
                        Text(
                            months.getOrElse(month) { "" },
                            Modifier.offset(x = pitch * column).width(44.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = C.Muted,
                            maxLines = 1
                        )
                    }
                }
            }
            Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(7) { row ->
                            val day = week.getOrNull(row)
                            val date = day?.dateMillis
                            if (day == null || date == null) Box(Modifier.size(cellSize))
                            else key(date) {
                                val color = when {
                                    day.viewed == null -> C.Outline.copy(alpha = 0.24f)
                                    day.status == ReelsDayStatus.TODAY && day.excess == 0 -> C.Blue
                                    day.excess > 0 -> C.Coral.copy(alpha = (0.60f + day.excess / day.limit.coerceAtLeast(1).toFloat()).coerceAtMost(1f))
                                    else -> C.Green.copy(alpha = 0.85f)
                                }
                                val label = SimpleDateFormat("dd MMM yyyy", locale).format(Date(date))
                                val description = stringResource(R.string.wb_streak_day_description, label, day.viewed?.toString() ?: "—", day.limit, reelsDayStatusLabel(day))
                                Surface(
                                    onClick = dropUnlessStarted { onSelect(date) },
                                    modifier = Modifier.size(cellSize).semantics { contentDescription = description; selected = date == selectedDate },
                                    color = color,
                                    shape = RoundedCornerShape(4.dp),
                                    border = if (date == selectedDate) BorderStroke(1.5.dp, C.White) else null
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun calendarAt(time: Long): Calendar = Calendar.getInstance().apply { timeInMillis = time }
private fun weekdayIndex(time: Long): Int = (calendarAt(time).get(Calendar.DAY_OF_WEEK) + 5) % 7

@Preview(name = "Insights empty day", widthDp = 360, heightDp = 780, locale = "vi")
@Composable
private fun InsightsEmptyPreview() {
    val today = System.currentTimeMillis()
    val previewDays = List(7) { idx ->
        val millis = today - (6 - idx) * 86_400_000L
        if (idx == 6) ReelsDayUi(0, 10, 0, ReelsDayStatus.TODAY, millis)
        else ReelsDayUi(null, 10, 0, ReelsDayStatus.NO_DATA, millis)
    }
    NullWaveBrandTheme {
        Column(Modifier.background(C.Navy).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ReelsInsightsPanel(
                week = false,
                data = ReelsInsightsUi(
                    viewed = 0,
                    dailyLimit = 10,
                    excess = 0,
                    increase = null,
                    daysOverLimit = 0,
                    days = previewDays,
                    platforms = emptyList(),
                    currentStreak = 0,
                    longestStreak = 0,
                    calendarDays = previewDays
                )
            )
        }
    }
}
