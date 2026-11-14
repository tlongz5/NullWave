package com.example.nullwave.ui.screen.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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

@Composable
fun HomeScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionReady by remember { mutableStateOf(permissionManager.read().coreReady) }
    var streak by remember { mutableIntStateOf(ReelsStreakStore.getCurrentStreak()) }

    LaunchedEffect(Unit) {
        FocusProfileStore.markHomeEntered()
        ReelsQuotaManager.syncFromPrefs()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionReady = permissionManager.read().coreReady
        streak = ReelsStreakStore.getCurrentStreak()
        ReelsQuotaManager.syncFromPrefs()
    }

    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()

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
    OnboardingBackground(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 24.dp)
            ) {
                // Header Row
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NullWaveWordmark()
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onChangeLanguage) {
                            Icon(
                                Icons.Outlined.Translate,
                                contentDescription = stringResource(R.string.language_change),
                                tint = OnboardingColors.Muted
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = OnboardingColors.White
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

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

                HomeCompanion()

                Spacer(Modifier.height(18.dp))

                // Permission Status Card
                Surface(
                    onClick = onOpenPermissions,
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
                        body = stringResource(R.string.home_action_reels_body),
                        icon = Icons.Outlined.Tune,
                        onClick = onOpenReelsSetup,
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

                // Entry to Settings (Explicit user requirement)
                HomeSettingsEntryCard(onClick = onOpenSettings)

                Spacer(Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.home_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnboardingColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            bottomBar()
        }
    }
}

@Composable
private fun HomeReelsBudgetCard(
    viewed: Int,
    limit: Int,
    currentStreak: Int,
    onOpenSetup: () -> Unit,
    onOpenInsights: () -> Unit
) {
    val progress = if (limit > 0) (viewed.toFloat() / limit).coerceIn(0f, 1f) else 1f
    val isNearLimit = viewed >= (limit * 0.8f)
    val accentColor = if (viewed >= limit) OnboardingColors.Coral else if (isNearLimit) Color(0xFFFFB800) else OnboardingColors.Green

    Surface(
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(OnboardingColors.Coral.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        StreakFlame(tier = StreakFlameTier.forDays(currentStreak), modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.home_streak_tag, currentStreak),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnboardingColors.Coral,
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
                    modifier = Modifier.weight(1f),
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
                    modifier = Modifier.weight(1f),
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_settings_card_desc),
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
}

@Composable
private fun HomeQuickAction(
    title: String,
    body: String,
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
            Text(body, style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
        }
    }
}

@Composable
private fun HomeCompanion() {
    Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(168.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            OnboardingColors.Green.copy(alpha = 0.08f),
                            OnboardingColors.Navy.copy(alpha = 0f)
                        )
                    )
                )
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
