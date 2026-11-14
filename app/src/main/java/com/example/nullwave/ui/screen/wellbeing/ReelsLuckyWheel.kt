package com.example.nullwave.ui.screen.wellbeing

import android.app.Activity
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nullwave.R
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.ui.theme.OnboardingColors as C
import com.example.nullwave.utils.PreferenceUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

const val MAX_DAILY_WHEEL_SPINS = 10
const val AD_REWARD_COOLDOWN_MS = 20_000L // 20 seconds minimum between reward ad views

private object ReelsWheelSpinStore {
    private const val KEY_SPIN_DATE = "reels_wheel_spin_date"
    private const val KEY_SPINS_USED = "reels_wheel_spins_used_today"
    private const val KEY_AVAILABLE_SPINS = "reels_wheel_available_spins"
    private const val KEY_LAST_AD_TIME_MS = "reels_wheel_last_ad_ms"

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun ensureTodaySynced() {
        runCatching {
            val today = todayKey()
            val savedDate = PreferenceUtils.getValue(KEY_SPIN_DATE, "")
            if (savedDate != today) {
                PreferenceUtils.setValue(KEY_SPIN_DATE, today)
                PreferenceUtils.setValue(KEY_SPINS_USED, 0)
                PreferenceUtils.setValue(KEY_AVAILABLE_SPINS, 0)
            }
        }
    }

    fun getSpinsUsedToday(): Int = runCatching {
        ensureTodaySynced()
        PreferenceUtils.getValue(KEY_SPINS_USED, 0).coerceIn(0, MAX_DAILY_WHEEL_SPINS)
    }.getOrDefault(0)

    fun getAvailableSpins(): Int = runCatching {
        ensureTodaySynced()
        PreferenceUtils.getValue(KEY_AVAILABLE_SPINS, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    fun getLastAdTimestampMs(): Long = runCatching {
        PreferenceUtils.getValue(KEY_LAST_AD_TIME_MS, 0L)
    }.getOrDefault(0L)

    fun recordAdRewardEarned(nowMs: Long = System.currentTimeMillis()): Int {
        val nextAvailable = (getAvailableSpins() + 1).coerceAtMost(1)
        runCatching {
            ensureTodaySynced()
            PreferenceUtils.setValue(KEY_AVAILABLE_SPINS, nextAvailable)
            PreferenceUtils.setValue(KEY_LAST_AD_TIME_MS, nowMs)
        }
        return nextAvailable
    }

    fun consumeSpin(): Pair<Int, Int> {
        val used = (getSpinsUsedToday() + 1).coerceAtMost(MAX_DAILY_WHEEL_SPINS)
        val avail = (getAvailableSpins() - 1).coerceAtLeast(0)
        runCatching {
            ensureTodaySynced()
            PreferenceUtils.setValue(KEY_SPINS_USED, used)
            PreferenceUtils.setValue(KEY_AVAILABLE_SPINS, avail)
        }
        return used to avail
    }
}

enum class PrizeTier {
    NORMAL,
    MEDIUM,
    HIGH_PRIZE,
    JACKPOT
}

data class WheelSlice(
    val bonusViews: Int,
    val tier: PrizeTier,
    val primaryColor: Color,
    val secondaryColor: Color,
    val textColor: Color = Color.White,
    val weight: Int
)

/**
 * 10 slices arranged in scrambled (non-sorted) order around the wheel, max +50 views.
 * High-reward slices (+20, +25, +35, +50) have vibrant "Jackpot / Prize" colors so they stand out.
 */
val ReelsWheelSlices: List<WheelSlice> = listOf(
    WheelSlice(
        bonusViews = 5,
        tier = PrizeTier.NORMAL,
        primaryColor = Color(0xFF1F2D4A),
        secondaryColor = Color(0xFF182238),
        weight = 18
    ),
    WheelSlice(
        bonusViews = 25,
        tier = PrizeTier.HIGH_PRIZE,
        primaryColor = Color(0xFFA855F7), // Neon Purple Prize
        secondaryColor = Color(0xFF6B21A8),
        weight = 7
    ),
    WheelSlice(
        bonusViews = 3,
        tier = PrizeTier.NORMAL,
        primaryColor = Color(0xFF283A5E),
        secondaryColor = Color(0xFF1E2C47),
        weight = 20
    ),
    WheelSlice(
        bonusViews = 15,
        tier = PrizeTier.MEDIUM,
        primaryColor = Color(0xFF2563EB), // Vibrant Royal Blue
        secondaryColor = Color(0xFF1D4ED8),
        weight = 11
    ),
    WheelSlice(
        bonusViews = 50,
        tier = PrizeTier.JACKPOT,
        primaryColor = Color(0xFFFFD700), // Gold Jackpot
        secondaryColor = Color(0xFFFF8C00),
        textColor = Color(0xFF1A1200),
        weight = 3
    ),
    WheelSlice(
        bonusViews = 2,
        tier = PrizeTier.NORMAL,
        primaryColor = Color(0xFF1F2D4A),
        secondaryColor = Color(0xFF182238),
        weight = 20
    ),
    WheelSlice(
        bonusViews = 20,
        tier = PrizeTier.HIGH_PRIZE,
        primaryColor = Color(0xFFF43F5E), // Radiant Rose Prize
        secondaryColor = Color(0xFFBE123C),
        weight = 8
    ),
    WheelSlice(
        bonusViews = 8,
        tier = PrizeTier.NORMAL,
        primaryColor = Color(0xFF283A5E),
        secondaryColor = Color(0xFF1E2C47),
        weight = 16
    ),
    WheelSlice(
        bonusViews = 35,
        tier = PrizeTier.HIGH_PRIZE,
        primaryColor = Color(0xFFFF6B35), // Fiery Orange-Red Prize
        secondaryColor = Color(0xFFD9381E),
        weight = 5
    ),
    WheelSlice(
        bonusViews = 10,
        tier = PrizeTier.MEDIUM,
        primaryColor = Color(0xFF10B981), // Emerald Prize
        secondaryColor = Color(0xFF047857),
        weight = 12
    )
)

private fun pickWeightedSliceIndex(slices: List<WheelSlice>): Int {
    val totalWeight = slices.sumOf { it.weight }
    var roll = Random.nextInt(totalWeight)
    slices.forEachIndexed { index, slice ->
        if (roll < slice.weight) return index
        roll -= slice.weight
    }
    return 0
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelsQuotaWheelSection(
    liveViewed: Int,
    currentLimit: Int,
    onBonusGranted: (Int) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var spinsUsedToday by remember { mutableIntStateOf(ReelsWheelSpinStore.getSpinsUsedToday()) }
    var availableSpins by remember { mutableIntStateOf(ReelsWheelSpinStore.getAvailableSpins()) }
    var lastAdTimeMs by remember { mutableLongStateOf(ReelsWheelSpinStore.getLastAdTimestampMs()) }
    var cooldownRemainingSec by remember { mutableIntStateOf(0) }

    var isSpinning by remember { mutableStateOf(false) }
    var lastWonSlice by remember { mutableStateOf<WheelSlice?>(null) }
    var isLoadingAd by remember { mutableStateOf(false) }

    val wheelRotation = remember { Animatable(0f) }

    // Tick every 250ms to update the 20s cooldown accurately
    LaunchedEffect(lastAdTimeMs) {
        if (lastAdTimeMs <= 0L) {
            cooldownRemainingSec = 0
            return@LaunchedEffect
        }
        while (true) {
            val elapsed = System.currentTimeMillis() - lastAdTimeMs
            val remainingMs = AD_REWARD_COOLDOWN_MS - elapsed
            if (remainingMs <= 0L) {
                cooldownRemainingSec = 0
                break
            } else {
                cooldownRemainingSec = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
                delay(250L)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "WheelGlow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GlowPulse"
    )

    val dailyQuotaRemaining = (MAX_DAILY_WHEEL_SPINS - spinsUsedToday).coerceAtLeast(0)
    // User can only click the Watch Ad button when:
    // - daily spins < 10
    // - no unused spin currently pending
    // - 20s cooldown has finished (cooldownRemainingSec == 0)
    // - not currently spinning or loading an ad
    val canWatchAd = dailyQuotaRemaining > 0 &&
        availableSpins == 0 &&
        cooldownRemainingSec == 0 &&
        !isSpinning &&
        !isLoadingAd

    val canSpinNow = availableSpins > 0 && !isSpinning && dailyQuotaRemaining > 0

    // Animate watch-ad button color: only lights up with vibrant color when clickable!
    val watchAdButtonBgColor by animateColorAsState(
        targetValue = if (canWatchAd) C.Green else C.Outline.copy(alpha = 0.38f),
        animationSpec = tween(350),
        label = "WatchAdBtnBg"
    )
    val watchAdButtonContentColor by animateColorAsState(
        targetValue = if (canWatchAd) C.Navy else C.Muted.copy(alpha = 0.55f),
        animationSpec = tween(350),
        label = "WatchAdBtnContent"
    )

    fun grantOneSpinWithCooldown() {
        val now = System.currentTimeMillis()
        availableSpins = ReelsWheelSpinStore.recordAdRewardEarned(now)
        lastAdTimeMs = now
        lastWonSlice = null
    }

    fun triggerSpin() {
        if (!canSpinNow) return
        isSpinning = true
        lastWonSlice = null

        val targetIndex = pickWeightedSliceIndex(ReelsWheelSlices)
        val sliceCount = ReelsWheelSlices.size
        val sliceSweep = 360f / sliceCount

        val currentMod = ((wheelRotation.value % 360f) + 360f) % 360f
        val desiredMod = ((360f - targetIndex * sliceSweep) % 360f + 360f) % 360f
        val deltaToTarget = ((desiredMod - currentMod) + 360f) % 360f
        val jitter = (Random.nextFloat() - 0.5f) * (sliceSweep * 0.52f)
        val fullSpins = 6 * 360f
        val targetRotation = wheelRotation.value + fullSpins + deltaToTarget + jitter

        scope.launch {
            wheelRotation.animateTo(
                targetValue = targetRotation,
                animationSpec = tween(
                    durationMillis = 3900,
                    easing = CubicBezierEasing(0.12f, 0.82f, 0.16f, 1.0f)
                )
            )
            val (used, avail) = ReelsWheelSpinStore.consumeSpin()
            spinsUsedToday = used
            availableSpins = avail

            val wonSlice = ReelsWheelSlices[targetIndex]
            lastWonSlice = wonSlice
            isSpinning = false
            onBonusGranted(wonSlice.bonusViews)
        }
    }

    FeatureCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Casino,
                    contentDescription = null,
                    tint = Color(0xFFFFD700),
                    modifier = Modifier.size(20.dp)
                )
                Eyebrow(stringResource(R.string.wb_wheel_eyebrow), Color(0xFFFFD700))
            }
            Surface(
                color = C.Coral.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, C.Coral.copy(alpha = 0.45f))
            ) {
                Text(
                    text = stringResource(R.string.wb_wheel_max_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = C.Coral,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Text(
            text = stringResource(R.string.wb_negotiate_body, liveViewed, currentLimit),
            style = MaterialTheme.typography.bodySmall,
            color = C.Muted
        )

        // Daily spins counter bar (Max 10 spins / day, 1 Ad = 1 Spin)
        DailySpinQuotaBar(
            spinsUsedToday = spinsUsedToday,
            maxDailySpins = MAX_DAILY_WHEEL_SPINS,
            availableSpins = availableSpins
        )

        // Watch 1 Ad -> Get 1 Spin Button (Only colored & enabled when 20s cooldown is 0 and no pending spin)
        Button(
            onClick = {
                if (!canWatchAd) return@Button
                isLoadingAd = true
                RewardedAdManager.showRewardedAd(
                    activity = activity,
                    onRewardEarned = {
                        isLoadingAd = false
                        grantOneSpinWithCooldown()
                    },
                    onAdClosedWithoutReward = {
                        isLoadingAd = false
                    },
                    onFallbackRequired = {
                        isLoadingAd = false
                        grantOneSpinWithCooldown()
                    }
                )
            },
            enabled = canWatchAd,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = watchAdButtonBgColor,
                contentColor = watchAdButtonContentColor,
                disabledContainerColor = watchAdButtonBgColor,
                disabledContentColor = watchAdButtonContentColor
            )
        ) {
            val icon = when {
                dailyQuotaRemaining <= 0 -> Icons.Outlined.Lock
                cooldownRemainingSec > 0 -> Icons.Outlined.Timer
                availableSpins > 0 -> Icons.Outlined.Casino
                else -> Icons.Outlined.PlayCircleOutline
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            val buttonLabel = when {
                dailyQuotaRemaining <= 0 -> stringResource(
                    R.string.wb_wheel_daily_limit_reached,
                    MAX_DAILY_WHEEL_SPINS
                )
                availableSpins > 0 -> stringResource(R.string.wb_wheel_use_spin_first)
                cooldownRemainingSec > 0 -> stringResource(
                    R.string.wb_wheel_cooldown_wait,
                    cooldownRemainingSec
                )
                isLoadingAd -> stringResource(R.string.wb_wheel_loading_ad)
                else -> stringResource(
                    R.string.wb_wheel_watch_1ad_for_1spin,
                    spinsUsedToday + 1,
                    MAX_DAILY_WHEEL_SPINS
                )
            }
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Quick test helper so developer can test granting 1 spin + triggering the 20s cooldown without waiting for AdMob video
        if (canWatchAd) {
            TextButton(
                onClick = { grantOneSpinWithCooldown() },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Casino,
                    contentDescription = null,
                    tint = Color(0xFFFFB800),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.wb_wheel_quick_test_grant),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFFB800)
                )
            }
        }

        // Legend for prize tiers
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PrizeLegendChip(
                label = stringResource(R.string.wb_wheel_legend_jackpot),
                color = Color(0xFFFFD700)
            )
            PrizeLegendChip(
                label = stringResource(R.string.wb_wheel_legend_high),
                color = Color(0xFFF43F5E)
            )
            PrizeLegendChip(
                label = stringResource(R.string.wb_wheel_legend_normal),
                color = C.Blue
            )
        }

        // 10-Slice Lucky Wheel Canvas + Center Spin Button
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LuckyWheelCanvas(
                slices = ReelsWheelSlices,
                rotationDegrees = wheelRotation.value,
                glowPulse = glowPulse,
                canSpin = canSpinNow,
                isSpinning = isSpinning,
                onSpinClick = { triggerSpin() }
            )

            // Winning banner after spin finishes
            AnimatedVisibility(
                visible = lastWonSlice != null,
                enter = fadeIn() + expandVertically() + scaleIn(
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ),
                exit = fadeOut()
            ) {
                lastWonSlice?.let { won ->
                    WonRewardBanner(
                        slice = won,
                        cooldownRemainingSec = cooldownRemainingSec,
                        dailyQuotaRemaining = dailyQuotaRemaining
                    )
                }
            }

            // Explicit Spin action button when the user has 1 available spin
            AnimatedVisibility(
                visible = availableSpins > 0 || isSpinning,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut()
            ) {
                Button(
                    onClick = { triggerSpin() },
                    enabled = canSpinNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFFB800),
                        contentColor = Color(0xFF1A1200),
                        disabledContainerColor = C.Outline.copy(alpha = 0.45f),
                        disabledContentColor = C.Muted
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSpinning) {
                            stringResource(R.string.wb_wheel_spinning)
                        } else {
                            stringResource(R.string.wb_wheel_spin_btn)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DailySpinQuotaBar(
    spinsUsedToday: Int,
    maxDailySpins: Int,
    availableSpins: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.Navy.copy(alpha = 0.65f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.wb_wheel_daily_spins_label),
                style = MaterialTheme.typography.labelMedium,
                color = C.White,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Surface(
                color = if (availableSpins > 0) Color(0xFFFFD700).copy(alpha = 0.15f) else C.Green.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (availableSpins > 0) Color(0xFFFFD700).copy(alpha = 0.35f) else C.Green.copy(alpha = 0.3f)
                )
            ) {
                Text(
                    text = stringResource(
                        R.string.wb_wheel_daily_spins_value,
                        spinsUsedToday,
                        maxDailySpins,
                        availableSpins
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (availableSpins > 0) Color(0xFFFFD700) else C.Green,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(maxDailySpins) { index ->
                val isUsed = index < spinsUsedToday
                val isReadySpin = index == spinsUsedToday && availableSpins > 0
                val barColor = when {
                    isReadySpin -> Color(0xFFFFD700)
                    isUsed -> C.Green
                    else -> C.Outline.copy(alpha = 0.55f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }
}

@Composable
private fun PrizeLegendChip(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = C.White,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun LuckyWheelCanvas(
    slices: List<WheelSlice>,
    rotationDegrees: Float,
    glowPulse: Float,
    canSpin: Boolean,
    isSpinning: Boolean,
    onSpinClick: () -> Unit
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val subLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    val centerHubTopColor by animateColorAsState(
        targetValue = if (canSpin) Color(0xFFFFE066) else Color(0xFF425274),
        animationSpec = tween(300),
        label = "HubTopColor"
    )
    val centerHubBottomColor by animateColorAsState(
        targetValue = if (canSpin) Color(0xFFFF9F1C) else Color(0xFF28344E),
        animationSpec = tween(300),
        label = "HubBottomColor"
    )
    val centerHubTextColor by animateColorAsState(
        targetValue = if (canSpin) Color(0xFF1A1200) else C.Muted,
        animationSpec = tween(300),
        label = "HubTextColor"
    )

    Box(
        modifier = Modifier
            .size(300.dp)
            .padding(top = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(284.dp)) {
            val diameter = min(size.width, size.height)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRingRadius = radius * 0.96f
            val wheelRadius = radius * 0.89f
            val sliceCount = slices.size
            val sliceSweep = 360f / sliceCount

            // 1. Subtle outer glow when ready to spin
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFB800).copy(alpha = (if (canSpin) 0.30f else 0.12f) * glowPulse),
                        Color(0xFFF43F5E).copy(alpha = (if (canSpin) 0.16f else 0.06f) * glowPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.04f
                ),
                radius = radius * 1.04f,
                center = center
            )

            // 2. Outer metallic/gold casing rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF3E4E72),
                        Color(0xFF1A2236),
                        Color(0xFF3E4E72)
                    )
                ),
                radius = outerRingRadius,
                center = center
            )
            drawCircle(
                color = if (canSpin) Color(0xFFFFD700).copy(alpha = 0.85f) else Color(0xFFFFD700).copy(alpha = 0.4f),
                radius = outerRingRadius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // 3. Rotate wheel slices
            rotate(degrees = rotationDegrees, pivot = center) {
                val arcTopLeft = Offset(center.x - wheelRadius, center.y - wheelRadius)
                val arcSize = Size(wheelRadius * 2f, wheelRadius * 2f)

                slices.forEachIndexed { index, slice ->
                    val startAngle = -90f - (sliceSweep / 2f) + index * sliceSweep

                    drawArc(
                        brush = Brush.radialGradient(
                            colors = listOf(slice.secondaryColor, slice.primaryColor),
                            center = center,
                            radius = wheelRadius
                        ),
                        startAngle = startAngle,
                        sweepAngle = sliceSweep,
                        useCenter = true,
                        topLeft = arcTopLeft,
                        size = arcSize
                    )

                    if (slice.tier == PrizeTier.JACKPOT || slice.tier == PrizeTier.HIGH_PRIZE) {
                        val rimHighlightColor = if (slice.tier == PrizeTier.JACKPOT) {
                            Color(0xFFFFF3B0)
                        } else {
                            Color(0xFFFFD1DC)
                        }
                        drawArc(
                            color = rimHighlightColor.copy(alpha = 0.85f),
                            startAngle = startAngle + 1.5f,
                            sweepAngle = sliceSweep - 3f,
                            useCenter = false,
                            topLeft = Offset(
                                center.x - wheelRadius + 3.dp.toPx(),
                                center.y - wheelRadius + 3.dp.toPx()
                            ),
                            size = Size(
                                (wheelRadius - 3.dp.toPx()) * 2f,
                                (wheelRadius - 3.dp.toPx()) * 2f
                            ),
                            style = Stroke(width = 3.5.dp.toPx())
                        )
                    }

                    val rad = Math.toRadians(startAngle.toDouble())
                    val lineEnd = Offset(
                        x = center.x + (wheelRadius * cos(rad)).toFloat(),
                        y = center.y + (wheelRadius * sin(rad)).toFloat()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = center,
                        end = lineEnd,
                        strokeWidth = 1.5.dp.toPx()
                    )

                    val midAngle = startAngle + sliceSweep / 2f
                    rotate(degrees = midAngle + 90f, pivot = center) {
                        val textRadius = wheelRadius * 0.68f
                        val textY = center.y - textRadius

                        val isBigPrize = slice.tier == PrizeTier.JACKPOT || slice.tier == PrizeTier.HIGH_PRIZE
                        labelPaint.color = slice.textColor.toArgb()
                        labelPaint.textSize = if (slice.tier == PrizeTier.JACKPOT) {
                            16.sp.toPx()
                        } else if (isBigPrize) {
                            15.sp.toPx()
                        } else {
                            13.5.sp.toPx()
                        }

                        val prefix = when (slice.tier) {
                            PrizeTier.JACKPOT -> "★+"
                            PrizeTier.HIGH_PRIZE -> "✦+"
                            else -> "+"
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            "$prefix${slice.bonusViews}",
                            center.x,
                            textY,
                            labelPaint
                        )

                        subLabelPaint.color = slice.textColor.copy(alpha = 0.82f).toArgb()
                        subLabelPaint.textSize = 9.sp.toPx()
                        val subText = if (slice.tier == PrizeTier.JACKPOT) "JACKPOT" else "REELS"
                        drawContext.canvas.nativeCanvas.drawText(
                            subText,
                            center.x,
                            textY + 11.dp.toPx(),
                            subLabelPaint
                        )
                    }
                }
            }

            // 4. Decorative LED pegs around the outer casing
            val pegCount = sliceCount * 2
            val pegRadius = (outerRingRadius + wheelRadius) / 2f
            for (i in 0 until pegCount) {
                val angleRad = Math.toRadians((i * (360.0 / pegCount)) - 90.0)
                val pegCenter = Offset(
                    x = center.x + (pegRadius * cos(angleRad)).toFloat(),
                    y = center.y + (pegRadius * sin(angleRad)).toFloat()
                )
                val isGoldPeg = i % 2 == 0
                drawCircle(
                    color = if (isGoldPeg) Color(0xFFFFD700) else Color.White.copy(alpha = 0.85f),
                    radius = if (isGoldPeg) 3.dp.toPx() else 2.dp.toPx(),
                    center = pegCenter
                )
            }

            // 5. Top pointer indicator (at 12 o'clock)
            val pointerWidth = 24.dp.toPx()
            val pointerHeight = 28.dp.toPx()
            val pointerTopY = center.y - outerRingRadius - 6.dp.toPx()
            val pointerPath = Path().apply {
                moveTo(center.x, pointerTopY + pointerHeight)
                lineTo(center.x - pointerWidth / 2f, pointerTopY)
                lineTo(center.x + pointerWidth / 2f, pointerTopY)
                close()
            }
            drawPath(
                path = pointerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFD700), Color(0xFFFF5722))
                )
            )
            drawPath(
                path = pointerPath,
                color = Color.White,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // 6. Center Spin Hub Button
        Box(
            modifier = Modifier
                .size(70.dp)
                .shadow(if (canSpin) 10.dp else 2.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(centerHubTopColor, centerHubBottomColor)
                    )
                )
                .border(
                    width = 3.dp,
                    color = if (canSpin) Color.White else C.Outline,
                    shape = CircleShape
                )
                .clickable(
                    enabled = canSpin,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSpinClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isSpinning -> "..."
                    canSpin -> stringResource(R.string.wb_wheel_center_spin)
                    else -> stringResource(R.string.wb_wheel_center_locked)
                },
                style = MaterialTheme.typography.labelLarge,
                color = centerHubTextColor,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                fontSize = if (canSpin || isSpinning) 13.sp else 10.sp
            )
        }
    }
}

@Composable
private fun WonRewardBanner(
    slice: WheelSlice,
    cooldownRemainingSec: Int,
    dailyQuotaRemaining: Int
) {
    val isBigPrize = slice.tier == PrizeTier.JACKPOT || slice.tier == PrizeTier.HIGH_PRIZE
    val accentColor = when (slice.tier) {
        PrizeTier.JACKPOT -> Color(0xFFFFD700)
        PrizeTier.HIGH_PRIZE -> Color(0xFFF43F5E)
        PrizeTier.MEDIUM -> C.Green
        PrizeTier.NORMAL -> C.Blue
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = accentColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isBigPrize) Icons.Outlined.Stars else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (slice.tier == PrizeTier.JACKPOT) {
                        stringResource(R.string.wb_wheel_won_jackpot_title)
                    } else if (isBigPrize) {
                        stringResource(R.string.wb_wheel_won_big_title)
                    } else {
                        stringResource(R.string.wb_wheel_won_normal_title)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(
                text = stringResource(R.string.wb_wheel_won_body, slice.bonusViews),
                style = MaterialTheme.typography.bodyMedium,
                color = C.White,
                textAlign = TextAlign.Center
            )

            if (dailyQuotaRemaining > 0 && cooldownRemainingSec > 0) {
                Text(
                    text = stringResource(R.string.wb_wheel_next_ad_hint, cooldownRemainingSec),
                    style = MaterialTheme.typography.bodySmall,
                    color = C.Muted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
