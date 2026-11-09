package com.example.nullwave.ui.screen.wellbeing

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.dropUnlessStarted
import com.example.nullwave.R
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.ui.components.StreakFlame
import com.example.nullwave.ui.components.StreakFlameTier
import com.example.nullwave.utils.PreferenceUtils
import com.example.nullwave.utils.rememberDebouncedClick
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.ui.theme.NullWaveBrandTheme

/** Display models and fixtures only; no video detection, quota calculation or storage. */
enum class ReelsDayStatus { WITHIN_LIMIT, OVER_LIMIT, TODAY, NO_DATA, UPCOMING }

/** A null view count is unavailable data; limit is the allowance saved for that day. */
data class ReelsDayUi(
    val viewed: Int?,
    val limit: Int,
    val excess: Int,
    val status: ReelsDayStatus = ReelsDayStatus.WITHIN_LIMIT,
    val dateMillis: Long? = null
)
data class ReelsPlatformUi(val packageName: String, val viewed: Int, val minutes: Int)
data class ReelsInsightsUi(
    val viewed: Int,
    val dailyLimit: Int,
    val excess: Int,
    val increase: Int,
    val daysOverLimit: Int,
    val days: List<ReelsDayUi>,
    val platforms: List<ReelsPlatformUi>,
    val currentStreak: Int? = null,
    val longestStreak: Int? = null,
    val lostStreak: Int = 0,
    val calendarDays: List<ReelsDayUi> = emptyList()
)

object StreakRecoveryState {
    private const val KEY_STREAK_RESTORED = "reels_streak_restored_v1"

    fun isRestored(): Boolean = runCatching {
        PreferenceUtils.getValue(KEY_STREAK_RESTORED, false)
    }.getOrDefault(false)

    fun setRestored(restored: Boolean) {
        runCatching {
            PreferenceUtils.setValue(KEY_STREAK_RESTORED, restored)
        }
    }
}

// Fixed illustrative dates, not a live usage history.
private val SampleCalendarEnd = GregorianCalendar(2026, Calendar.NOVEMBER, 3, 12, 0).timeInMillis
private fun sampleDate(offset: Int): Long = calendarAt(SampleCalendarEnd).apply { add(Calendar.DAY_OF_YEAR, offset) }.timeInMillis
private val SampleReelsDays = listOf(
    ReelsDayUi(58, 50, 8, ReelsDayStatus.OVER_LIMIT),
    ReelsDayUi(null, 50, 0, ReelsDayStatus.NO_DATA),
    ReelsDayUi(32, 50, 0),
    ReelsDayUi(50, 50, 0),
    ReelsDayUi(24, 30, 0),
    ReelsDayUi(40, 50, 0),
    ReelsDayUi(18, 50, 0, ReelsDayStatus.TODAY)
).mapIndexed { index, day -> day.copy(dateMillis = sampleDate(index - 6)) }
private val SampleCalendarDays = List(365) { index ->
    if (index >= 358) SampleReelsDays[index - 358]
    else {
        val missing = index < 75 || index % 13 == 0 || index % 13 == 11
        val over = index % 13 == 1 || index % 13 == 12
        val views = if (missing) null else if (over) 54 + index % 12 else 10 + index % 39
        ReelsDayUi(views, 50, if (over && !missing) (views ?: 50) - 50 else 0,
            if (missing) ReelsDayStatus.NO_DATA else if (over) ReelsDayStatus.OVER_LIMIT else ReelsDayStatus.WITHIN_LIMIT,
            dateMillis = sampleDate(index - 364))
    }
}
internal val SampleReelsToday = ReelsInsightsUi(
    viewed = 18, dailyLimit = 50, excess = 0, increase = -22, daysOverLimit = 0,
    days = SampleReelsDays,
    platforms = listOf(
        ReelsPlatformUi(PreviewApps[1].packageName, 8, 4),
        ReelsPlatformUi(PreviewApps[2].packageName, 6, 3),
        ReelsPlatformUi(PreviewApps[0].packageName, 4, 2)
    ),
    currentStreak = 0, longestStreak = 9, lostStreak = 7, calendarDays = SampleCalendarDays
)
internal val SampleReelsWeek = ReelsInsightsUi(
    viewed = 222, dailyLimit = 50, excess = 8, increase = 54, daysOverLimit = 1,
    days = SampleReelsDays,
    platforms = listOf(
        ReelsPlatformUi(PreviewApps[1].packageName, 96, 40),
        ReelsPlatformUi(PreviewApps[2].packageName, 78, 34),
        ReelsPlatformUi(PreviewApps[0].packageName, 48, 22)
    ),
    currentStreak = 0, longestStreak = 9, lostStreak = 7, calendarDays = SampleCalendarDays
)

@Composable
internal fun ReelsInsightsPanel(week: Boolean, data: ReelsInsightsUi, onEditGoal: () -> Unit) {
    var selectedDay by rememberSaveable { mutableIntStateOf(6) }
    val weekdayLabels = stringResource(R.string.wb_day_labels).split(",")
    val labels = data.days.mapIndexed { index, day -> weekdayLabels.getOrElse(day.dateMillis?.let(::weekdayIndex) ?: index) { "—" } }
    val selection = selectedDay.coerceIn(0, data.days.lastIndex.coerceAtLeast(0))
    val day = data.days.getOrNull(selection)
    FeatureCard {
        Eyebrow(stringResource(if (week) R.string.wb_reels_week_total else R.string.wb_reels_today_total), C.Coral)
        Text(stringResource(R.string.wb_views, data.viewed), style = MaterialTheme.typography.displaySmall)
        val comparison = if (data.increase < 0) {
            if (week) R.string.wb_reels_week_decrease else R.string.wb_reels_day_decrease
        } else {
            if (week) R.string.wb_reels_week_increase else R.string.wb_reels_day_increase
        }
        SmallInfo(
            if (data.increase < 0) Icons.Outlined.SouthEast else Icons.Outlined.NorthEast,
            stringResource(comparison, kotlin.math.abs(data.increase)),
            if (data.increase < 0) C.Green else C.Coral
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReelsStatTile(
                stringResource(R.string.wb_views, data.dailyLimit), stringResource(R.string.wb_reels_daily_goal), C.Blue,
                Modifier.weight(1f)
            )
            ReelsStatTile(
                stringResource(R.string.wb_reels_excess_number, data.excess),
                stringResource(if (week) R.string.wb_reels_summed_excess else R.string.wb_reels_over_today), C.Coral,
                Modifier.weight(1f)
            )
        }
        if (week) SmallInfo(Icons.Outlined.Info, stringResource(R.string.wb_reels_over_days, data.daysOverLimit), C.Coral)
        else SmallInfo(Icons.Outlined.Info, stringResource(R.string.wb_reels_today_comparison, data.viewed, data.dailyLimit), C.Coral)
    }
    ReelsStreakCalendar(data)
    if (day != null) FeatureCard {
        Text(stringResource(R.string.wb_reels_seven_day_trend), style = MaterialTheme.typography.titleLarge)
        SmallInfo(Icons.Outlined.HorizontalRule, stringResource(R.string.wb_reels_goal_line, data.dailyLimit), C.Blue)
        UsageBarChart(data.days.map { it.viewed }, labels, selection, { selectedDay = it }, coral = true, limit = data.dailyLimit, views = true)
        Surface(color = day.color.copy(alpha = 0.08f), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (day.viewed != null) stringResource(R.string.wb_reels_chart_item, labels[selection], day.viewed)
                    else stringResource(R.string.wb_chart_no_data, labels[selection]),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(reelsDayStatusLabel(day), style = MaterialTheme.typography.bodySmall, color = day.color)
            }
        }
    }
    SectionTitle(stringResource(R.string.wb_reels_by_platform))
    FeatureCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.wb_reels_table_platform), style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.weight(1.8f))
            Text(stringResource(R.string.wb_reels_table_watched), style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(stringResource(R.string.wb_reels_table_time), style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        data.platforms.forEach { row ->
            HorizontalDivider(color = C.Outline.copy(alpha = 0.4f))
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1.8f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(appForPackage(row.packageName), size = 30)
                    Text(when (row.packageName) { PreviewApps[1].packageName -> "Reels"; PreviewApps[2].packageName -> "Shorts"; else -> "TikTok" }, style = MaterialTheme.typography.bodySmall)
                }
                Text(row.viewed.toString(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(stringResource(R.string.wb_minutes, row.minutes), style = MaterialTheme.typography.bodySmall, color = C.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
        Text(stringResource(R.string.wb_reels_shared_goal_note), style = MaterialTheme.typography.bodySmall, color = C.Muted)
    }
    OutlinedButton(onClick = dropUnlessStarted(block = onEditGoal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, C.Coral.copy(alpha = 0.5f))) {
        Icon(Icons.Outlined.Tune, null, tint = C.Coral, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.wb_reels_adjust_goal), color = C.Coral, modifier = Modifier.padding(8.dp))
    }
}

@Composable
private fun ReelsStatTile(value: String, label: String, color: Color, modifier: Modifier) {
    Surface(modifier, color = color.copy(alpha = 0.08f), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, color = C.Muted)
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

@Composable
internal fun ReelsStreakQuickCard(
    lostStreakDays: Int = 7,
    longestStreakDays: Int = 9
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var isRestored by remember { mutableStateOf(StreakRecoveryState.isRestored()) }
    var showAdSuggestion by remember { mutableStateOf(false) }
    var isLoadingAd by remember { mutableStateOf(false) }

    val effectiveStreak = if (isRestored) lostStreakDays else 0
    val isStreakLostOver3Days = !isRestored && lostStreakDays > 3
    val tier = StreakFlameTier.forDays(effectiveStreak)

    // Show Ad Recovery Suggestion right next to the streak after ~3 seconds of entering the screen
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = effectiveStreak.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = C.White
                    )
                    // Ad suggestion appears right next to the streak after 3s when lostStreak > 3
                    AnimatedVisibility(
                        visible = showAdSuggestion && isStreakLostOver3Days,
                        enter = fadeIn(tween(320)) + expandHorizontally(tween(360)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        StreakRecoveryCalloutBadge(
                            isLoading = isLoadingAd,
                            onRestoreClick = {
                                if (isLoadingAd) return@StreakRecoveryCalloutBadge
                                isLoadingAd = true
                                RewardedAdManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = {
                                        isLoadingAd = false
                                        isRestored = true
                                        StreakRecoveryState.setRestored(true)
                                    },
                                    onAdClosedWithoutReward = {
                                        isLoadingAd = false
                                    },
                                    onFallbackRequired = {
                                        isLoadingAd = false
                                        isRestored = true
                                        StreakRecoveryState.setRestored(true)
                                    }
                                )
                            }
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
                        longestStreakDays,
                        longestStreakDays
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tier.accent
                )
                if (isRestored) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wb_streak_restored_success, lostStreakDays),
                            style = MaterialTheme.typography.labelSmall,
                            color = C.Green
                        )
                        Text(
                            text = stringResource(R.string.wb_streak_simulate_loss),
                            style = MaterialTheme.typography.labelSmall,
                            color = C.Coral,
                            modifier = Modifier.clickable {
                                isRestored = false
                                StreakRecoveryState.setRestored(false)
                            }
                        )
                    }
                }
            }
            StreakFlame(tier, Modifier.size(width = 96.dp, height = 128.dp))
        }
    }
}

@Composable
private fun StreakRecoveryCalloutBadge(
    isLoading: Boolean,
    onRestoreClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "StreakRestorePulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Surface(
        onClick = onRestoreClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF2B1C28),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFFFFB800), C.Coral)
            )
        ),
        modifier = Modifier.graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Whatshot,
                    contentDescription = null,
                    tint = Color(0xFFFFB800),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.wb_streak_lost_badge_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFFFFB800))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircleOutline,
                    contentDescription = null,
                    tint = Color(0xFF1A1200),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isLoading) {
                        stringResource(R.string.wb_wheel_loading_ad)
                    } else {
                        stringResource(R.string.wb_streak_restore_ad_cta)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF1A1200),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.5.sp
                )
            }
        }
    }
}

@Composable
private fun ReelsStreakCalendar(data: ReelsInsightsUi) {
    val context = LocalContext.current
    val activity = context as? Activity
    var isRestored by remember { mutableStateOf(StreakRecoveryState.isRestored()) }
    var showAdSuggestion by remember { mutableStateOf(false) }
    var isLoadingAd by remember { mutableStateOf(false) }

    val effectiveStreak = if (isRestored && data.lostStreak > 0) {
        data.lostStreak
    } else {
        data.currentStreak
    }
    val isStreakLostOver3Days = !isRestored && (effectiveStreak ?: 0) == 0 && data.lostStreak > 3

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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow(stringResource(R.string.wb_reels_streak_title), tier.accent)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(effectiveStreak?.toString() ?: "—", style = MaterialTheme.typography.displayLarge, color = C.White)
                    AnimatedVisibility(
                        visible = showAdSuggestion && isStreakLostOver3Days,
                        enter = fadeIn(tween(320)) + expandHorizontally(tween(360)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        exit = fadeOut() + shrinkHorizontally()
                    ) {
                        StreakRecoveryCalloutBadge(
                            isLoading = isLoadingAd,
                            onRestoreClick = {
                                if (isLoadingAd) return@StreakRecoveryCalloutBadge
                                isLoadingAd = true
                                RewardedAdManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = {
                                        isLoadingAd = false
                                        isRestored = true
                                        StreakRecoveryState.setRestored(true)
                                    },
                                    onAdClosedWithoutReward = {
                                        isLoadingAd = false
                                    },
                                    onFallbackRequired = {
                                        isLoadingAd = false
                                        isRestored = true
                                        StreakRecoveryState.setRestored(true)
                                    }
                                )
                            }
                        )
                    }
                }
                Text(stringResource(R.string.wb_streak_consecutive_days), style = MaterialTheme.typography.bodyMedium, color = C.Muted)
                Text(
                    if (data.longestStreak != null) pluralStringResource(R.plurals.wb_reels_streak_best, data.longestStreak, data.longestStreak)
                    else stringResource(R.string.wb_reels_streak_best_unknown),
                    style = MaterialTheme.typography.bodySmall, color = tier.accent
                )
                if (isRestored && data.lostStreak > 3) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wb_streak_restored_success, data.lostStreak),
                            style = MaterialTheme.typography.labelSmall,
                            color = C.Green
                        )
                        Text(
                            text = stringResource(R.string.wb_streak_simulate_loss),
                            style = MaterialTheme.typography.labelSmall,
                            color = C.Coral,
                            modifier = Modifier.clickable {
                                isRestored = false
                                StreakRecoveryState.setRestored(false)
                            }
                        )
                    }
                }
            }
            StreakFlame(tier, Modifier.size(width = 104.dp, height = 140.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StreakFlameTier.entries.filter { it != StreakFlameTier.QUIET }.forEach { level ->
                val unlocked = (effectiveStreak ?: 0) >= level.start
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (unlocked) level.accent else C.Outline))
                    Text("${level.start}+", style = MaterialTheme.typography.bodySmall, color = if (unlocked) level.accent else C.Muted)
                }
            }
        }
        Text(
            if (effectiveStreak == null) stringResource(R.string.wb_reels_streak_unknown)
            else if (next != null) stringResource(R.string.wb_streak_next_tier, next.start - effectiveStreak, next.start)
            else stringResource(R.string.wb_streak_top_tier),
            style = MaterialTheme.typography.bodySmall, color = C.Muted
        )
        HorizontalDivider(color = C.Outline.copy(alpha = 0.45f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.wb_streak_calendar_title), style = MaterialTheme.typography.titleSmall, color = C.White, modifier = Modifier.weight(1f))
            days.lastOrNull()?.dateMillis?.let { date ->
                val yearFormat = SimpleDateFormat("yyyy", Locale.getDefault())
                val endYear = yearFormat.format(Date(date))
                val startYear = yearFormat.format(Date(days.first().dateMillis ?: date))
                Text(if (startYear == endYear) endYear else "$startYear–$endYear", style = MaterialTheme.typography.bodySmall, color = C.Muted)
            }
        }
        if (days.isEmpty()) {
            Text(stringResource(R.string.wb_reels_history_empty), style = MaterialTheme.typography.bodySmall, color = C.Muted)
        } else {
            StreakHeatmap(days, selectedDate) { selectedDate = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarLegend(C.Green, stringResource(R.string.wb_streak_legend_met))
                CalendarLegend(C.Coral, stringResource(R.string.wb_streak_legend_over))
                CalendarLegend(C.Blue, stringResource(R.string.wb_today))
                CalendarLegend(C.Outline, stringResource(R.string.wb_reels_status_unknown))
            }
            if (selected != null) {
                Surface(color = C.Navy.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(selected.dateMillis ?: 0)), style = MaterialTheme.typography.bodySmall, color = C.White)
                            Text(reelsDayStatusLabel(selected), style = MaterialTheme.typography.bodySmall, color = selected.color)
                        }
                        Text("${selected.viewed ?: "—"} / ${selected.limit}", style = MaterialTheme.typography.titleSmall, color = selected.color)
                    }
                }
            }
        }
        Text(stringResource(R.string.wb_reels_streak_note), style = MaterialTheme.typography.bodySmall, color = C.Muted)
    }
}

@Composable
private fun CalendarLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Muted)
    }
}

@Composable
private fun StreakHeatmap(days: List<ReelsDayUi>, selectedDate: Long?, onSelect: (Long) -> Unit) {
    val firstDate = days.firstOrNull()?.dateMillis ?: return
    val leading = weekdayIndex(firstDate)
    val weeks = remember(days) { (List<ReelsDayUi?>(leading) { null } + days).chunked(7) }
    val scroll = rememberScrollState()
    LaunchedEffect(weeks.size, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    val cellSize = 18.dp
    val gap = 4.dp
    val pitch = cellSize + gap
    val weekdayLabels = stringResource(R.string.wb_day_labels).split(",")
    val months = stringResource(R.string.wb_streak_month_labels).split(",")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(7) { index ->
                Text(if (index % 2 == 0) weekdayLabels.getOrElse(index) { "" } else "", modifier = Modifier.width(24.dp).height(cellSize), style = MaterialTheme.typography.labelSmall, color = C.Muted)
            }
        }
        Column(Modifier.weight(1f).horizontalScroll(scroll)) {
            Box(Modifier.width(pitch * weeks.size + 22.dp).height(24.dp)) {
                weeks.forEachIndexed { column, week ->
                    val monthStart = week.firstOrNull { day -> day?.dateMillis?.let { calendarAt(it).get(Calendar.DAY_OF_MONTH) == 1 } == true }
                        ?: if (column == 0) week.firstOrNull { it != null } else null
                    monthStart?.dateMillis?.let { time ->
                        val month = calendarAt(time).get(Calendar.MONTH)
                        Text(months.getOrElse(month) { "" }, Modifier.offset(x = pitch * column).width(44.dp), style = MaterialTheme.typography.labelSmall, color = C.Muted, maxLines = 1)
                    }
                }
            }
            Row(Modifier.padding(end = 22.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(7) { row ->
                            val day = week.getOrNull(row)
                            val date = day?.dateMillis
                            if (day == null || date == null) Box(Modifier.size(cellSize))
                            else key(date) {
                                val color = when {
                                    day.viewed == null -> C.Outline.copy(alpha = 0.45f)
                                    day.status == ReelsDayStatus.TODAY && day.excess == 0 -> C.Blue
                                    day.excess > 0 -> C.Coral.copy(alpha = (0.55f + day.excess / day.limit.coerceAtLeast(1).toFloat()).coerceAtMost(1f))
                                    else -> C.Green.copy(alpha = 0.85f)
                                }
                                val label = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(date))
                                val description = stringResource(R.string.wb_streak_day_description, label, day.viewed?.toString() ?: "—", day.limit, reelsDayStatusLabel(day))
                                Surface(
                                    onClick = dropUnlessStarted { onSelect(date) },
                                    modifier = Modifier.size(cellSize).semantics { contentDescription = description; selected = date == selectedDate },
                                    color = color,
                                    shape = RoundedCornerShape(4.dp),
                                    border = if (date == selectedDate) BorderStroke(1.5.dp, C.Blue) else null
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

@Preview(name = "Streak calendar compact", widthDp = 320, heightDp = 700, fontScale = 1.2f, locale = "vi")
@Composable
private fun ReelsHistoryPreview() {
    NullWaveBrandTheme {
        Column(Modifier.background(C.Navy).padding(16.dp).verticalScroll(rememberScrollState())) {
            ReelsStreakCalendar(SampleReelsToday)
        }
    }
}

@Preview(name = "Streak calendar empty", widthDp = 320, heightDp = 560, locale = "en")
@Composable
private fun ReelsHistoryEmptyPreview() {
    NullWaveBrandTheme {
        Column(Modifier.background(C.Navy).padding(16.dp)) {
            ReelsStreakCalendar(SampleReelsToday.copy(days = emptyList(), calendarDays = emptyList(), currentStreak = null, longestStreak = null))
        }
    }
}
