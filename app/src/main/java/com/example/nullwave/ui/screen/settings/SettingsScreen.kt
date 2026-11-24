package com.example.nullwave.ui.screen.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.data.HomeGuideStore
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.nav.HomeRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.ui.components.StreakFlamePreviewDialog
import com.example.nullwave.ui.components.StreakFlameTier
import com.example.nullwave.ui.screen.overlay.CharacterPreviewDialog
import com.example.nullwave.ui.screen.overlay.InAppCharacterPreviewController
import com.example.nullwave.ui.screen.wellbeing.FeatureHeader
import com.example.nullwave.ui.screen.wellbeing.FeatureScreen
import com.example.nullwave.utils.findActivity
import com.example.nullwave.ui.theme.OnboardingColors as C

private const val SUPPORT_EMAIL = "btlong2610@gmail.com"
private const val PRIVACY_URL = "https://nullwave-15s.pages.dev/"

@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionsReady by remember { mutableStateOf(permissionManager.read().coreReady) }
    var showStreakPreviewDialog by rememberSaveable { mutableStateOf(false) }
    var showCharacterPreviewDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        ReelsStreakStore.syncFromPrefs()
        RewardedAdManager.refreshPrivacyOptionsStatus(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionsReady = permissionManager.read().coreReady
        ReelsStreakStore.syncFromPrefs()
        RewardedAdManager.refreshPrivacyOptionsStatus(context)
    }
    val currentStreak by ReelsStreakStore.currentStreak.collectAsStateWithLifecycle()
    val showAdPrivacyButton by RewardedAdManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    val streakTier = StreakFlameTier.forDays(currentStreak)

    FeatureScreen(navController, selected = null) {
        FeatureHeader(
            title = stringResource(R.string.settings_title),
            onBack = { navController.popBackStack() }
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section: Feedback & Support
            SettingsSectionHeader(stringResource(R.string.settings_section_feedback))
            SettingsCard {
                SettingsItem(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    iconTint = C.Coral,
                    title = stringResource(R.string.settings_email_support_title),
                    subtitle = null,
                    onClick = {
                        sendEmail(
                            context = context,
                            subject = context.getString(R.string.settings_email_support_subject),
                            body = context.getString(R.string.settings_email_support_body, deviceInfo())
                        )
                    }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.Lightbulb,
                    iconTint = Color(0xFFFFD700),
                    title = stringResource(R.string.settings_email_feedback_title),
                    subtitle = null,
                    onClick = {
                        sendEmail(
                            context = context,
                            subject = context.getString(R.string.settings_email_feedback_subject),
                            body = context.getString(R.string.settings_email_feedback_body)
                        )
                    }
                )
            }

            // Section: App & Experience
            SettingsSectionHeader(stringResource(R.string.settings_section_app))
            SettingsCard {
                SettingsItem(
                    icon = Icons.Outlined.Whatshot,
                    iconTint = streakTier.accent,
                    title = stringResource(R.string.settings_streak_preview_title),
                    subtitle = null,
                    onClick = { showStreakPreviewDialog = true }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = if (InAppCharacterPreviewController.isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    iconTint = if (InAppCharacterPreviewController.isVisible) C.Coral else C.Blue,
                    title = stringResource(R.string.wb_character_preview_title),
                    subtitle = null,
                    onClick = { showCharacterPreviewDialog = true }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.Explore,
                    iconTint = C.Green,
                    title = stringResource(R.string.settings_home_guide_title),
                    subtitle = null,
                    onClick = {
                        HomeGuideStore.requestReplay()
                        if (!navController.popBackStack<HomeRoute>(inclusive = false)) {
                            navController.navigate(HomeRoute) { launchSingleTop = true }
                        }
                    }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.Star,
                    iconTint = Color(0xFFFFB800),
                    title = stringResource(R.string.settings_rate_title),
                    subtitle = null,
                    onClick = { openPlayStore(context) }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.PrivacyTip,
                    iconTint = C.Green,
                    title = stringResource(R.string.settings_privacy_title),
                    subtitle = null,
                    onClick = { openPrivacyPolicy(context) }
                )
            }

            // Section: System & Options
            SettingsSectionHeader(stringResource(R.string.settings_section_system))
            SettingsCard {
                SettingsItem(
                    icon = Icons.Outlined.Translate,
                    iconTint = C.Blue,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = null,
                    onClick = { navController.navigate(LanguageRoute) { launchSingleTop = true } }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.AccessibilityNew,
                    iconTint = if (permissionsReady) C.Green else C.Coral,
                    title = stringResource(R.string.settings_permissions_title),
                    subtitle = stringResource(
                        if (permissionsReady) R.string.settings_permissions_ready
                        else R.string.settings_permissions_needed
                    ),
                    onClick = { navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true } }
                )
                if (showAdPrivacyButton) {
                    HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                    SettingsItem(
                        icon = Icons.Outlined.Policy,
                        iconTint = C.Green,
                        title = stringResource(R.string.settings_ad_privacy_title),
                        subtitle = stringResource(R.string.settings_ad_privacy_subtitle),
                        onClick = {
                            context.findActivity()?.let { activity ->
                                RewardedAdManager.showPrivacyForm(activity)
                            }
                        }
                    )
                }
            }

            // Version info footer
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_version_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = C.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showStreakPreviewDialog) {
        StreakFlamePreviewDialog(
            currentDays = currentStreak,
            onDismiss = { showStreakPreviewDialog = false }
        )
    }

    if (showCharacterPreviewDialog) {
        CharacterPreviewDialog(
            onDismiss = { showCharacterPreviewDialog = false }
        )
    }

}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = C.Muted,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = C.Surface.copy(alpha = 0.94f),
        contentColor = C.White,
        border = BorderStroke(1.dp, C.Outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = C.White)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                null,
                tint = C.Muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun openPrivacyPolicy(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "URL: $PRIVACY_URL", Toast.LENGTH_LONG).show()
    }
}

private fun deviceInfo(): String =
    "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"

private fun sendEmail(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.settings_email_chooser_title)))
    }.onFailure {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("email", SUPPORT_EMAIL))
        Toast.makeText(
            context,
            context.getString(R.string.settings_email_copied, SUPPORT_EMAIL),
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun openPlayStore(context: Context) {
    val pkg = context.packageName
    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
    }
    runCatching {
        context.startActivity(marketIntent)
    }.recoverCatching {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
    }.onFailure {
        Toast.makeText(context, "Google Play Store: $pkg", Toast.LENGTH_SHORT).show()
    }
}
