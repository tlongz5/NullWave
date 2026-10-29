package com.example.nullwave.ui.screen.accessibility

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.PermissionSetupStore
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.nav.HomeRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.permissions.PermissionSnapshot
import com.example.nullwave.permissions.SetupPermission
import com.example.nullwave.ui.components.OnboardingPrimaryButton
import com.example.nullwave.ui.theme.NullWaveWordmark
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.ui.theme.OnboardingBackground
import com.example.nullwave.ui.theme.OnboardingColors

@Composable
fun AccessibilityGuideScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val manager = remember(context) { PermissionManager(context) }
    var status by remember { mutableStateOf(manager.read()) }
    var error by rememberSaveable { mutableStateOf(false) }
    var explanation by rememberSaveable { mutableStateOf<String?>(null) }
    var leaving by remember { mutableStateOf(false) }
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
    }
    val notificationRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = manager.read()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = manager.read() }
    val openSettings: (SetupPermission) -> Unit = { permission ->
        error = !manager.openSettings(permission)
    }

    PermissionGuideContent(
        status = status,
        error = error,
        leaving = leaving,
        onAction = { permission ->
            error = false
            if (permission == SetupPermission.NOTIFICATIONS) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                    (!PermissionSetupStore.hasRequestedNotifications() || (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)))) {
                    PermissionSetupStore.markNotificationsRequested()
                    notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else openSettings(permission)
            } else if (status.granted(permission) && permission != SetupPermission.BATTERY) {
                openSettings(permission)
            } else {
                explanation = permission.name
            }
        },
        onAppSettings = { error = !manager.openAppDetails() },
        onContinue = {
            if (!leaving) {
                leaving = true
                PermissionSetupStore.markReviewed()
                navController.navigate(HomeRoute) {
                    popUpTo(AccessibilityGuideRoute) { inclusive = true }
                    launchSingleTop = true
                }
            }
        },
        onBack = if (navController.previousBackStackEntry != null) ({ navController.popBackStack(); Unit }) else null,
        modifier = modifier
    )

    val permission = explanation?.let { SetupPermission.valueOf(it) }
    if (permission != null) {
        val details = permissionDetails(permission)
        NullWaveBrandTheme {
            AlertDialog(
                onDismissRequest = { explanation = null },
                title = { Text(stringResource(details.title), style = MaterialTheme.typography.headlineSmall) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (permission == SetupPermission.ACCESSIBILITY) {
                            Text(stringResource(R.string.permission_accessibility_disclosure), style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(18.dp))
                        }
                        details.steps?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                        if (permission == SetupPermission.BATTERY) {
                            Spacer(Modifier.height(18.dp))
                            Text(stringResource(R.string.permission_battery_note), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { explanation = null; openSettings(permission) }) {
                        Text(stringResource(if (permission == SetupPermission.ACCESSIBILITY) R.string.permission_accessibility_accept else R.string.permission_open_settings))
                    }
                },
                dismissButton = { TextButton(onClick = { explanation = null }) { Text(stringResource(R.string.permission_not_now)) } },
                containerColor = OnboardingColors.Navy,
                titleContentColor = OnboardingColors.White,
                textContentColor = OnboardingColors.Muted
            )
        }
    }
}

private data class PermissionDetails(val title: Int, val body: Int, val badge: Int, val steps: Int?, val icon: ImageVector)

private fun permissionDetails(permission: SetupPermission) = when (permission) {
    SetupPermission.ACCESSIBILITY -> PermissionDetails(R.string.permission_accessibility_title, R.string.permission_accessibility_body, R.string.permission_for_blocking, R.string.permission_accessibility_steps, Icons.Outlined.AccessibilityNew)
    SetupPermission.USAGE -> PermissionDetails(R.string.permission_usage_title, R.string.permission_usage_body, R.string.permission_for_blocking, R.string.permission_usage_steps, Icons.Outlined.BarChart)
    SetupPermission.NOTIFICATIONS -> PermissionDetails(R.string.permission_notifications_title, R.string.permission_notifications_body, R.string.permission_recommended, null, Icons.Outlined.NotificationsActive)
    SetupPermission.EXACT_ALARMS -> PermissionDetails(R.string.permission_alarms_title, R.string.permission_alarms_body, R.string.permission_for_schedules, R.string.permission_alarms_steps, Icons.Outlined.Alarm)
    SetupPermission.BATTERY -> PermissionDetails(R.string.permission_battery_title, R.string.permission_battery_body, R.string.permission_recommended, R.string.permission_battery_steps, Icons.Outlined.BatteryChargingFull)
}

@Composable
private fun PermissionGuideContent(
    status: PermissionSnapshot,
    error: Boolean,
    leaving: Boolean,
    onAction: (SetupPermission) -> Unit,
    onAppSettings: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val coreCount = listOf(status.accessibility, status.usage).count { it }
    OnboardingBackground(modifier) {
        Column(Modifier.safeDrawingPadding().widthIn(max = 540.dp).fillMaxSize().align(Alignment.Center)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.quiz_back), tint = OnboardingColors.White) }
                } else Spacer(Modifier.size(48.dp))
                NullWaveWordmark()
                Spacer(Modifier.size(48.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(stringResource(R.string.permission_eyebrow), style = MaterialTheme.typography.labelSmall, color = OnboardingColors.Coral)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineLarge, color = OnboardingColors.White)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.permission_intro), style = MaterialTheme.typography.bodyMedium, color = OnboardingColors.Muted)
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.permission_progress, coreCount), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Green, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { coreCount / 2f }, color = OnboardingColors.Green, trackColor = OnboardingColors.Outline, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(6.dp)))
                Spacer(Modifier.height(24.dp))
                SetupPermission.entries.forEach { permission ->
                    PermissionCard(permission, status, onAction = { onAction(permission) }, onAppSettings = onAppSettings)
                    Spacer(Modifier.height(12.dp))
                }
                Text(stringResource(R.string.permission_background_info), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.permission_battery_note), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (error) {
                    Text(stringResource(R.string.permission_settings_error), color = OnboardingColors.Coral, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
                }
                OnboardingPrimaryButton(text = stringResource(if (status.coreReady) R.string.permission_go_home else R.string.permission_timer_only), onClick = onContinue, enabled = !leaving)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.permission_optional_note), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PermissionCard(permission: SetupPermission, status: PermissionSnapshot, onAction: () -> Unit, onAppSettings: () -> Unit) {
    val details = permissionDetails(permission)
    val granted = status.granted(permission)
    Surface(color = OnboardingColors.Surface, contentColor = OnboardingColors.White, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, OnboardingColors.Outline)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text(stringResource(details.badge), style = MaterialTheme.typography.labelSmall, color = OnboardingColors.Muted)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(OnboardingColors.Green.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                    Icon(details.icon, null, tint = if (granted) OnboardingColors.Green else OnboardingColors.Blue, modifier = Modifier.size(22.dp))
                }
                Text(stringResource(details.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (granted) Icon(Icons.Outlined.CheckCircle, null, tint = OnboardingColors.Green, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(details.body), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Muted)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusLabel = if (permission == SetupPermission.BATTERY) {
                    if (granted) R.string.permission_battery_exempt else R.string.permission_battery_not_exempt
                } else if (granted) R.string.permission_enabled else R.string.permission_disabled
                Text(stringResource(statusLabel), style = MaterialTheme.typography.bodySmall, color = if (granted) OnboardingColors.Green else OnboardingColors.Coral, modifier = Modifier.weight(1f))
                TextButton(onClick = onAction) { Text(stringResource(if (granted) R.string.permission_manage else R.string.permission_enable)) }
            }
            if (permission == SetupPermission.BATTERY) {
                if (status.batterySaverOn) Text(stringResource(R.string.permission_saver_on), style = MaterialTheme.typography.bodySmall, color = OnboardingColors.Coral)
                TextButton(onClick = onAppSettings) { Text(stringResource(R.string.permission_app_settings)) }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun PermissionPreview() {
    PermissionGuideContent(PermissionSnapshot(), error = false, leaving = false, onAction = {}, onAppSettings = {}, onContinue = {})
}
