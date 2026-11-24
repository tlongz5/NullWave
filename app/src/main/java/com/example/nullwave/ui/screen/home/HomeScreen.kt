package com.example.nullwave.ui.screen.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable as ComposeAnimatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.FocusProfileStore
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.nav.InsightsRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.nav.ReelsSetupRoute
import com.example.nullwave.nav.SettingsRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.components.StreakFlame
import com.example.nullwave.ui.components.StreakFlameTier
import com.example.nullwave.ui.screen.wellbeing.WellbeingNavigation
import com.example.nullwave.ui.screen.wellbeing.WellbeingTab
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun HomeScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionReady by remember { mutableStateOf(permissionManager.read().coreReady) }

    LaunchedEffect(Unit) {
        FocusProfileStore.markHomeEntered()
        ReelsQuotaManager.syncFromPrefs()
        ReelsStreakStore.syncFromPrefs()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionReady = permissionManager.read().coreReady
        ReelsStreakStore.syncFromPrefs()
        ReelsQuotaManager.syncFromPrefs()
    }

    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
    val streak by ReelsStreakStore.currentStreak.collectAsStateWithLifecycle()

    HomeContent(
        permissionReady = permissionReady,
        viewed = liveViewed,
        limit = liveLimit,
        currentStreak = streak,
        onOpenPermissions = dropUnlessStarted { navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true } },
        onChangeLanguage = dropUnlessStarted { navController.navigate(LanguageRoute) { launchSingleTop = true } },
        onOpenSettings = dropUnlessStarted { navController.navigate(SettingsRoute) { launchSingleTop = true } },
        onOpenReelsSetup = dropUnlessStarted { navController.navigate(ReelsSetupRoute) { launchSingleTop = true } },
        onOpenInsights = dropUnlessStarted { navController.navigate(InsightsRoute) { launchSingleTop = true } },
        bottomBar = { WellbeingNavigation(WellbeingTab.HOME, navController) },
        modifier = modifier
    )
}

@Composable
private fun HomeContent(
    permissionReady: Boolean,
    viewed: Int,
    limit: Int,
    currentStreak: Int,
    onOpenPermissions: () -> Unit,
    onChangeLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReelsSetup: () -> Unit,
    onOpenInsights: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var scrollViewportRect by remember { mutableStateOf(Rect.Zero) }

    AppGuideScreenTracker(
        screen = AppGuideScreen.HOME,
        scrollState = scrollState,
        viewportRect = scrollViewportRect
    )

    OnboardingBackground(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            // Pinned Top Header Row
            Row(
                Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NullWaveWordmark(fontSize = 26.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HomeTopStreakPill(
                        days = currentStreak,
                        onClick = onOpenInsights
                    )
                    IconButton(
                        onClick = onChangeLanguage,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Translate,
                            contentDescription = stringResource(R.string.language_change),
                            tint = OnboardingColors.Muted
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            tint = OnboardingColors.White
                        )
                    }
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            val viewport = coords.boundsInRoot()
                            if (viewport.differsSignificantlyFrom(scrollViewportRect)) {
                                scrollViewportRect = viewport
                            }
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp)
                    .padding(top = 10.dp, bottom = 24.dp)
            ) {
                // Eyebrow & Title
                Text(
                    text = stringResource(R.string.home_today_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnboardingColors.Coral
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = OnboardingColors.White)) {
                            append(stringResource(R.string.home_title_first))
                        }
                        append('\n')
                        withStyle(SpanStyle(color = OnboardingColors.Green)) {
                            append(stringResource(R.string.home_title_highlight))
                        }
                    },
                    style = MaterialTheme.typography.displaySmall
                )

                HomeCompanion(
                    modifier = Modifier.appGuideTarget(HomeGuideTarget.HOME_COMPANION)
                )

                Spacer(Modifier.height(18.dp))

                // Permission Status Card
                Surface(
                    onClick = onOpenPermissions,
                    modifier = Modifier.appGuideTarget(HomeGuideTarget.PROTECTION_STATUS),
                    color = OnboardingColors.Surface,
                    contentColor = OnboardingColors.White,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (permissionReady) OnboardingColors.Green.copy(alpha = 0.35f)
                        else OnboardingColors.Coral.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (permissionReady) OnboardingColors.Green else OnboardingColors.Coral
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (permissionReady) R.string.permission_home_ready
                                    else R.string.permission_home_title
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    if (permissionReady) R.string.home_status_protecting
                                    else R.string.permission_home_body
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = OnboardingColors.Muted
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = OnboardingColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Primary Hero Card: Today's Reels Quota
                HomeReelsBudgetCard(
                    viewed = viewed,
                    limit = limit,
                    currentStreak = currentStreak,
                    onOpenSetup = onOpenReelsSetup,
                    onOpenInsights = onOpenInsights
                )

                Spacer(Modifier.height(16.dp))

                // Quick Action Cards
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HomeQuickAction(
                        title = stringResource(R.string.home_action_reels_title),
                        icon = Icons.Outlined.Tune,
                        onClick = onOpenReelsSetup,
                        modifier = Modifier.weight(1f)
                    )
                    HomeQuickAction(
                        title = stringResource(R.string.home_action_insights_title),
                        icon = Icons.Outlined.BarChart,
                        onClick = onOpenInsights,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Entry to Settings (Explicit user requirement)
                HomeSettingsEntryCard(onClick = onOpenSettings)
            }

            bottomBar()
        }
    }
}

@Composable
private fun HomeTopStreakPill(
    days: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tier = StreakFlameTier.forDays(days)
    val streakDescription = stringResource(R.string.home_streak_tag, days)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = tier.edge.copy(alpha = 0.16f),
        contentColor = tier.core,
        border = BorderStroke(1.dp, tier.accent.copy(alpha = 0.55f)),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = streakDescription
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)
        ) {
            StreakFlame(
                tier = tier,
                modifier = Modifier.size(width = 24.dp, height = 32.dp)
            )
            Text(
                text = days.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = tier.core,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeReelsBudgetCard(
    viewed: Int,
    limit: Int,
    currentStreak: Int,
    onOpenSetup: () -> Unit,
    onOpenInsights: () -> Unit,
    cardModifier: Modifier = Modifier,
    adjustButtonModifier: Modifier = Modifier,
    insightsButtonModifier: Modifier = Modifier
) {
    val progress = if (limit > 0) (viewed.toFloat() / limit).coerceIn(0f, 1f) else 1f
    val isNearLimit = viewed >= (limit * 0.8f)
    val accentColor = if (viewed >= limit) OnboardingColors.Coral else if (isNearLimit) Color(0xFFFFB800) else OnboardingColors.Green

    Surface(
        modifier = cardModifier,
        color = OnboardingColors.Surface.copy(alpha = 0.94f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Outlined.SlowMotionVideo,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.home_reels_today_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnboardingColors.Muted,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (currentStreak > 0) {
                    val streakTier = StreakFlameTier.forDays(currentStreak)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(streakTier.accent.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Whatshot,
                            contentDescription = null,
                            tint = streakTier.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_streak_tag, currentStreak),
                            style = MaterialTheme.typography.labelSmall,
                            color = streakTier.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Big Numbers
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$viewed",
                    style = MaterialTheme.typography.displayLarge,
                    color = OnboardingColors.White
                )
                Text(
                    text = stringResource(R.string.wb_of_views, limit),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnboardingColors.Muted,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            // Progress Indicator
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = accentColor,
                trackColor = OnboardingColors.Outline.copy(alpha = 0.4f)
            )

            // Action Buttons Row
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenSetup,
                    modifier = Modifier.weight(1f).then(adjustButtonModifier),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnboardingColors.Green,
                        contentColor = OnboardingColors.Navy
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_reels_adjust_button),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenInsights,
                    modifier = Modifier.weight(1f).then(insightsButtonModifier),
                    border = BorderStroke(1.dp, OnboardingColors.Outline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_reels_insights_button),
                        color = OnboardingColors.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSettingsEntryCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = OnboardingColors.Surface.copy(alpha = 0.9f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.65f))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(OnboardingColors.Blue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = OnboardingColors.Blue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_settings_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnboardingColors.White
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = OnboardingColors.Muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HomeQuickAction(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = OnboardingColors.Surface.copy(alpha = 0.9f),
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.65f))
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = OnboardingColors.Blue, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = OnboardingColors.White)
        }
    }
}

private data class CompanionParticle(
    val id: Long,
    val symbol: String,
    val color: Color,
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val targetScale: Float,
    val createdAtMs: Long,
    val lifetimeMs: Long = 1150L
)

@Composable
private fun HomeCompanion(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Localized mood messages paired with cute expressive kaomojis
    val moodMessages = listOf(
        "✨ " + stringResource(R.string.home_hero_caption),
        "(◕‿◕)♡ " + stringResource(R.string.home_session_done),
        "🌱 " + stringResource(R.string.home_focus_both),
        "(｡•̀ᴗ-)✧ " + stringResource(R.string.home_focus_limit),
        "♪(┌・。・)┌ " + stringResource(R.string.home_focus_study),
        "(≧◡≦)✨ " + stringResource(R.string.home_focus_understand),
        "♡ " + stringResource(R.string.home_footer_note)
    )

    var moodIndex by remember { mutableIntStateOf(0) }
    var comboCount by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var isPetting by remember { mutableStateOf(false) }

    // Physics animatables for squish, bounce, tilt, 360° celebratory spin, and elastic drag
    val scaleX = remember { ComposeAnimatable(1f) }
    val scaleY = remember { ComposeAnimatable(1f) }
    val jumpY = remember { ComposeAnimatable(0f) }
    val tiltDeg = remember { ComposeAnimatable(0f) }
    val spinY = remember { ComposeAnimatable(0f) }
    val dragX = remember { ComposeAnimatable(0f) }
    val dragY = remember { ComposeAnimatable(0f) }
    val rippleProgress = remember { ComposeAnimatable(1f) }

    // Continuous idle breathing & floating motion
    val infiniteTransition = rememberInfiniteTransition(label = "companionIdle")
    val idleFloatY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleFloatY"
    )
    val idleBreathScale by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleBreathScale"
    )
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    // Floating particle system (rendered in an isolated graphics layer so frame ticks never recompose HomeCompanion)
    val particles = remember { mutableStateListOf<CompanionParticle>() }
    var frameNowMs by remember { mutableLongStateOf(0L) }
    var nextParticleId by remember { mutableLongStateOf(1L) }
    var tapReactionJob by remember { mutableStateOf<Job?>(null) }
    var spinJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(particles.size) {
        if (particles.isEmpty()) return@LaunchedEffect
        while (particles.isNotEmpty()) {
            withFrameNanos { nanos ->
                val now = nanos / 1_000_000L
                frameNowMs = now
                particles.removeAll { now - it.createdAtMs >= it.lifetimeMs }
            }
        }
    }

    // Clear combo badge smoothly after user pauses tapping
    LaunchedEffect(lastTapTimeMs) {
        if (lastTapTimeMs > 0L) {
            delay(1800L)
            comboCount = 0
        }
    }

    fun spawnParticles(
        count: Int,
        originX: Float = 0f,
        originY: Float = -20f
    ) {
        val symbols = listOf("♥", "♪", "♫", "✦", "🌱", "★", "♡")
        val palette = listOf(
            OnboardingColors.Green,
            OnboardingColors.Coral,
            OnboardingColors.Blue,
            Color(0xFFFFD166)
        )
        val now = if (frameNowMs > 0L) frameNowMs else System.nanoTime() / 1_000_000L
        repeat(count) { i ->
            val angle = (-Math.PI * 0.85) + (Math.PI * 0.70 * (i.toFloat() / count.coerceAtLeast(1))) +
                (Random.nextFloat() - 0.5f) * 0.45f
            val speed = 65f + Random.nextFloat() * 75f
            particles.add(
                CompanionParticle(
                    id = nextParticleId++,
                    symbol = symbols.random(),
                    color = palette.random(),
                    startX = originX + (Random.nextFloat() - 0.5f) * 44f,
                    startY = originY + (Random.nextFloat() - 0.5f) * 24f,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat() - 35f,
                    targetScale = 0.85f + Random.nextFloat() * 0.55f,
                    createdAtMs = now
                )
            )
        }
    }

    fun triggerJoySpin() {
        spinJob?.cancel()
        spinJob = scope.launch {
            val remainder = spinY.value % 360f
            if (remainder == 0f) spinY.snapTo(0f)
            spinY.animateTo(
                targetValue = spinY.value + (360f - remainder),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            spinY.snapTo(0f)
        }
    }

    fun triggerTapReaction(isDoubleTap: Boolean = false) {
        val now = System.currentTimeMillis()
        val rapidChain = now - lastTapTimeMs < 550L
        comboCount = if (now - lastTapTimeMs < 1400L) comboCount + 1 else 1
        lastTapTimeMs = now
        moodIndex = (moodIndex + 1) % moodMessages.size

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        if (isDoubleTap || (rapidChain && comboCount >= 3)) {
            triggerJoySpin()
            spawnParticles(count = 8, originY = -30f)
        } else {
            spawnParticles(count = 5, originY = -20f)
        }

        val targetAngle = if (comboCount % 2 == 0) 11f else -11f
        val peakBounceY = if (isDoubleTap || comboCount >= 3) -32f else -24f

        tapReactionJob?.cancel()
        tapReactionJob = scope.launch {
            launch {
                rippleProgress.snapTo(0f)
                rippleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                )
            }
            launch {
                scaleX.animateTo(0.92f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh))
                scaleX.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                scaleY.animateTo(1.10f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh))
                scaleY.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                jumpY.animateTo(peakBounceY, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh))
                jumpY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                tiltDeg.animateTo(targetAngle, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh))
                tiltDeg.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }

    val auraPrimaryColor = when {
        isPetting -> OnboardingColors.Coral.copy(alpha = 0.22f)
        comboCount >= 3 -> OnboardingColors.Coral.copy(alpha = 0.20f)
        comboCount >= 2 -> OnboardingColors.Blue.copy(alpha = 0.18f)
        else -> OnboardingColors.Green.copy(alpha = 0.10f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft breathing radial aura + tap ripple ring
            Canvas(
                modifier = Modifier
                    .size(196.dp)
                    .align(Alignment.Center)
            ) {
                val baseRadius = (size.minDimension / 2f) * auraPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(auraPrimaryColor, OnboardingColors.Navy.copy(alpha = 0f)),
                        center = center,
                        radius = baseRadius.coerceAtLeast(1f)
                    ),
                    radius = baseRadius
                )

                val rp = rippleProgress.value
                if (rp < 1f) {
                    val rippleRadius = (size.minDimension * 0.28f) + (size.minDimension * 0.36f * rp)
                    val rippleAlpha = (1f - rp).coerceIn(0f, 1f) * 0.55f
                    drawCircle(
                        color = if (comboCount >= 3) OnboardingColors.Coral.copy(alpha = rippleAlpha)
                        else OnboardingColors.Green.copy(alpha = rippleAlpha),
                        radius = rippleRadius,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }

            // Interactive Mascot Character (0ms single-tap latency with tactile press-down squish + elastic spring release)
            Box(
                modifier = Modifier
                    .size(178.dp)
                    .align(Alignment.TopCenter)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                val pressJob = scope.launch {
                                    launch { scaleX.animateTo(1.10f, spring(stiffness = Spring.StiffnessHigh)) }
                                    launch { scaleY.animateTo(0.89f, spring(stiffness = Spring.StiffnessHigh)) }
                                    launch { jumpY.animateTo(8f, spring(stiffness = Spring.StiffnessHigh)) }
                                }
                                val released = tryAwaitRelease()
                                pressJob.cancel()
                                if (!released) {
                                    scope.launch {
                                        launch { scaleX.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                                        launch { scaleY.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                                        launch { jumpY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                                    }
                                }
                            },
                            onTap = {
                                triggerTapReaction(isDoubleTap = false)
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                moodIndex = (moodIndex + 1) % moodMessages.size
                                triggerJoySpin()
                                spawnParticles(count = 10, originY = -25f)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var dragStepCounter = 0
                        detectDragGestures(
                            onDragStart = {
                                isPetting = true
                                tapReactionJob?.cancel()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragStepCounter++
                                val nextX = (dragX.value + dragAmount.x * 0.55f).coerceIn(-68f, 68f)
                                val nextY = (dragY.value + dragAmount.y * 0.55f).coerceIn(-46f, 46f)
                                scope.launch {
                                    dragX.snapTo(nextX)
                                    dragY.snapTo(nextY)
                                    tiltDeg.snapTo((nextX * 0.22f).coerceIn(-18f, 18f))
                                    scaleX.snapTo(1.06f)
                                    scaleY.snapTo(0.95f)
                                }
                                if (dragStepCounter % 6 == 0) {
                                    spawnParticles(
                                        count = 1,
                                        originX = nextX * 0.5f,
                                        originY = nextY * 0.5f - 24f
                                    )
                                }
                            },
                            onDragEnd = {
                                isPetting = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                moodIndex = (moodIndex + 1) % moodMessages.size
                                spawnParticles(count = 6, originY = -20f)
                                scope.launch {
                                    launch {
                                        dragX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    launch {
                                        dragY.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    launch {
                                        tiltDeg.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    launch {
                                        scaleX.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    }
                                    launch {
                                        scaleY.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    }
                                }
                            },
                            onDragCancel = {
                                isPetting = false
                                scope.launch {
                                    dragX.animateTo(0f, spring())
                                    dragY.animateTo(0f, spring())
                                    tiltDeg.animateTo(0f, spring())
                                    scaleX.animateTo(1f, spring())
                                    scaleY.animateTo(1f, spring())
                                }
                            }
                        )
                    }
                    .graphicsLayer {
                        cameraDistance = 12f * density
                        translationX = dragX.value
                        translationY = idleFloatY + jumpY.value + dragY.value
                        this.scaleX = scaleX.value * idleBreathScale
                        this.scaleY = scaleY.value * idleBreathScale
                        rotationZ = tiltDeg.value
                        rotationY = spinY.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.img_home_companion),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            CompanionParticlesLayer(
                particles = particles,
                frameNowProvider = { frameNowMs }
            )

            // Combo badge when user taps multiple times
            if (comboCount >= 2 || isPetting) {
                Surface(
                    color = if (isPetting) OnboardingColors.Coral.copy(alpha = 0.22f)
                    else OnboardingColors.Green.copy(alpha = 0.20f),
                    contentColor = if (isPetting) OnboardingColors.Coral else OnboardingColors.Green,
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (isPetting) OnboardingColors.Coral.copy(alpha = 0.5f)
                        else OnboardingColors.Green.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 12.dp)
                ) {
                    Text(
                        text = if (isPetting) "♡ (≧◡≦)" else "Combo x$comboCount ⚡",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Interactive speech bubble / mood caption at the bottom
            Surface(
                onClick = { triggerTapReaction(isDoubleTap = false) },
                color = OnboardingColors.Surface.copy(alpha = 0.85f),
                contentColor = OnboardingColors.White,
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    if (comboCount > 0 || isPetting) OnboardingColors.Green.copy(alpha = 0.45f)
                    else OnboardingColors.Outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                AnimatedContent(
                    targetState = moodMessages[moodIndex],
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)))
                            .togetherWith(fadeOut(tween(120)))
                    },
                    label = "companionMoodCaption"
                ) { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (comboCount > 0 || isPetting) OnboardingColors.Green else OnboardingColors.Muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompanionParticlesLayer(
    particles: List<CompanionParticle>,
    frameNowProvider: () -> Long
) {
    particles.forEach { p ->
        key(p.id) {
            Text(
                text = p.symbol,
                color = p.color,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    val elapsed = (frameNowProvider() - p.createdAtMs).coerceAtLeast(0L)
                    val progress = (elapsed.toFloat() / p.lifetimeMs).coerceIn(0f, 1f)
                    val curX = p.startX + p.vx * progress
                    val curY = p.startY + p.vy * progress - (18f * progress * progress)
                    val fade = if (progress < 0.2f) progress / 0.2f else (1f - progress) / 0.8f
                    val scale = p.targetScale * (0.6f + 0.6f * sin(progress * Math.PI).toFloat())
                    translationX = curX * density
                    translationY = curY * density
                    scaleX = scale
                    scaleY = scale
                    alpha = fade.coerceIn(0f, 1f)
                }
            )
        }
    }
}

@Preview(name = "Home - Reels Focus", widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() {
    HomeContent(
        permissionReady = true,
        viewed = 18,
        limit = 30,
        currentStreak = 4,
        onOpenPermissions = {},
        onChangeLanguage = {},
        onOpenSettings = {},
        onOpenReelsSetup = {},
        onOpenInsights = {},
        bottomBar = {}
    )
}
