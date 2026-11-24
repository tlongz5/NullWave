package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsQuotaStore
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.nav.HomeRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.permissions.SetupPermission
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.components.AnimatedWebpImage
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.screen.accessibility.AccessibilityDisclosureContent
import com.example.nullwave.ui.screen.home.AppGuideScreen
import com.example.nullwave.ui.screen.home.AppGuideScreenTracker
import com.example.nullwave.ui.screen.home.HomeGuideTarget
import com.example.nullwave.ui.screen.home.appGuideTarget
import com.example.nullwave.ui.screen.home.differsSignificantlyFrom
import com.example.nullwave.ui.theme.OnboardingColors as C

@Composable
fun ReelsSetupScreen(
    navController: NavController,
    initial: ReelsGoalDraft?,
    onSaveDraft: (ReelsGoalDraft) -> Unit
) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionSnapshot by remember { mutableStateOf(permissionManager.read()) }
    var showPermissionPrompt by rememberSaveable { mutableStateOf(false) }
    var pendingCommitLockOnPermission by rememberSaveable { mutableStateOf(false) }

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

    val finishAndReturn: () -> Unit = {
        if (!navController.popBackStack()) {
            navController.navigate(HomeRoute) { launchSingleTop = true }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val refreshed = permissionManager.read()
        permissionSnapshot = refreshed
        if (refreshed.coreReady) {
            showPermissionPrompt = false
            if (pendingCommitLockOnPermission) {
                pendingCommitLockOnPermission = false
                ReelsQuotaManager.updateBaseLimit(baseViews, lockCommitment = true)
                onSaveDraft(ReelsGoalDraft(platforms, baseViews, if (cap) minutes else 0))
                lockRemainingMs = ReelsQuotaStore.getLockRemainingMs()
                finishAndReturn()
                return@LifecycleEventEffect
            }
        } else if (!showPermissionPrompt) {
            // Returned from AccessibilityGuideRoute without granting permission: do NOT lock goal
            pendingCommitLockOnPermission = false
        }
        lockRemainingMs = ReelsQuotaStore.getLockRemainingMs()
    }

    val scrollState = rememberScrollState()
    var scrollViewportRect by remember { mutableStateOf(Rect.Zero) }

    AppGuideScreenTracker(
        screen = AppGuideScreen.REELS_SETUP,
        scrollState = scrollState,
        viewportRect = scrollViewportRect
    )

    FeatureScreen(navController, selected = WellbeingTab.REELS, footer = {
        OnboardingPrimaryButton(
            text = if (isLocked) stringResource(R.string.wb_reels_locked_btn, lockFormatted) else stringResource(R.string.wb_save_reels),
            onClick = {
                val latestPerms = permissionManager.read()
                permissionSnapshot = latestPerms
                if (latestPerms.coreReady) {
                    ReelsQuotaManager.updateBaseLimit(baseViews, lockCommitment = true)
                    lockRemainingMs = ReelsQuotaStore.getLockRemainingMs()
                    onSaveDraft(ReelsGoalDraft(platforms, baseViews, if (cap) minutes else 0))
                    finishAndReturn()
                } else {
                    // Save preferred quota without locking 3-day commitment until Accessibility is actually enabled
                    ReelsQuotaManager.updateBaseLimit(baseViews, lockCommitment = false)
                    onSaveDraft(ReelsGoalDraft(platforms, baseViews, if (cap) minutes else 0))
                    pendingCommitLockOnPermission = true
                    showPermissionPrompt = true
                }
            },
            enabled = !isLocked && platforms.isNotEmpty()
        )
    }) {
        FeatureHeader(stringResource(R.string.wb_short_videos), onBack = { finishAndReturn() })
        Column(
            Modifier
                .weight(1f)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        val viewport = coords.boundsInRoot()
                        if (viewport.differsSignificantlyFrom(scrollViewportRect)) {
                            scrollViewportRect = viewport
                        }
                    }
                }
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            FeatureHero(
                stringResource(R.string.wb_reels_eyebrow),
                stringResource(R.string.wb_reels_setup_hero),
                stringResource(R.string.wb_reels_setup_body),
                C.Coral,
                mascotRes = R.drawable.ic_reels
            )
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (!permissionSnapshot.coreReady) {
                    Surface(
                        onClick = {
                            pendingCommitLockOnPermission = false
                            showPermissionPrompt = true
                        },
                        color = C.Coral.copy(alpha = 0.14f),
                        contentColor = C.White,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, C.Coral.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(C.Coral.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessibilityNew,
                                    contentDescription = null,
                                    tint = C.Coral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.permission_reels_banner_missing),
                                style = MaterialTheme.typography.bodySmall,
                                color = C.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = C.Coral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                ReelsQuotaWheelSection(
                    liveViewed = liveViewed,
                    currentLimit = liveLimit,
                    onBonusGranted = { bonus ->
                        ReelsQuotaManager.addBonusQuota(bonus)
                    },
                    wheelModifier = Modifier.appGuideTarget(HomeGuideTarget.LUCKY_WHEEL)
                )
                /*
                 * Temporarily commented out for v1: FocusAccessibilityService currently monitors all
                 * supportedPackages regardless of platform toggles. Re-enable in v2 when wired to service.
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
                }
                 */
                FeatureCard(
                    modifier = Modifier.appGuideTarget(HomeGuideTarget.REELS_LIMIT_CARD)
                ) {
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
                            Row(
                                modifier = Modifier.padding(12.dp),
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
                /*
                 * Temporarily commented out for v1: Time allowance enforcement is not yet wired into
                 * FocusAccessibilityService (see docs/REELS_TIME_ALLOWANCE_NOTE.md). Re-enable in v2.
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
                 */
                Spacer(Modifier.height(4.dp))
            }
        }
    }

    if (showPermissionPrompt) {
        ReelsPermissionPromptDialog(
            dailyLimit = baseViews,
            onOpenAccessibility = {
                val opened = permissionManager.openSettings(SetupPermission.ACCESSIBILITY)
                if (!opened) {
                    showPermissionPrompt = false
                    navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true }
                }
            },
            onOpenFullGuide = {
                showPermissionPrompt = false
                navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true }
            },
            onDismissLater = {
                showPermissionPrompt = false
                pendingCommitLockOnPermission = false
            }
        )
    }
}

@Composable
private fun ReelsPermissionPromptDialog(
    dailyLimit: Int,
    onOpenAccessibility: () -> Unit,
    onOpenFullGuide: () -> Unit,
    onDismissLater: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissLater,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = C.Surface,
            contentColor = C.White,
            border = BorderStroke(1.dp, C.Coral.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        C.Coral.copy(alpha = 0.22f),
                                        C.Green.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    AnimatedWebpImage(
                        resId = R.drawable.ic_accessibility,
                        contentDescription = null,
                        modifier = Modifier
                            .size(108.dp)
                            .graphicsLayer {
                                scaleX = 1.18f
                                scaleY = 1.18f
                            }
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.permission_reels_prompt_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = C.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.permission_reels_prompt_body, dailyLimit),
                        style = MaterialTheme.typography.bodyMedium,
                        color = C.Muted,
                        textAlign = TextAlign.Center
                    )
                }

                AccessibilityDisclosureContent()

                Button(
                    onClick = onOpenAccessibility,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = C.Green,
                        contentColor = C.Navy
                    )
                ) {
                    Text(
                        text = stringResource(R.string.permission_accessibility_accept),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onOpenFullGuide) {
                        Text(
                            text = stringResource(R.string.permission_reels_prompt_full_guide),
                            color = C.Blue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = onDismissLater) {
                        Text(
                            text = stringResource(R.string.permission_not_now),
                            color = C.Muted
                        )
                    }
                }
            }
        }
    }
}
