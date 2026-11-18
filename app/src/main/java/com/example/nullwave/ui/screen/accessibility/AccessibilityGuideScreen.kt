package com.example.nullwave.ui.screen.accessibility

import android.widget.ImageView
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.example.nullwave.ui.components.AnimatedWebpImage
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
    var activePromptPermission by rememberSaveable { mutableStateOf<SetupPermission?>(null) }
    var leaving by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val updated = manager.read()
        status = updated
        if (activePromptPermission?.let { updated.granted(it) } == true) {
            activePromptPermission = null
        }
    }
    val openSettings: (SetupPermission) -> Unit = { permission ->
        error = !manager.openSettings(permission)
    }

    PermissionGuideContent(
        status = status,
        error = error,
        leaving = leaving,
        onAction = { permission ->
            error = false
            when (permission) {
                SetupPermission.ACCESSIBILITY -> {
                    if (status.accessibility) openSettings(permission)
                    else activePromptPermission = SetupPermission.ACCESSIBILITY
                }
                SetupPermission.BATTERY -> {
                    if (status.batteryExempt) openSettings(permission)
                    else activePromptPermission = SetupPermission.BATTERY
                }
            }
        },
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

    activePromptPermission?.let { promptPermission ->
        PermissionStepPromptDialog(
            permission = promptPermission,
            batterySaverOn = status.batterySaverOn,
            onDismiss = { activePromptPermission = null },
            onConfirm = {
                activePromptPermission = null
                openSettings(promptPermission)
            }
        )
    }
}

@Composable
private fun PermissionStepPromptDialog(
    permission: SetupPermission,
    batterySaverOn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isBattery = permission == SetupPermission.BATTERY
    val titleRes = if (isBattery) R.string.permission_battery_title else R.string.permission_accessibility_title
    val stepsRes = if (isBattery) R.string.permission_battery_steps else R.string.permission_accessibility_steps
    val noteRes = if (isBattery) R.string.permission_battery_note else R.string.permission_accessibility_disclosure
    val confirmRes = if (isBattery) R.string.permission_open_settings else R.string.permission_accessibility_accept

    NullWaveBrandTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isBattery) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            OnboardingColors.Blue.copy(alpha = 0.24f),
                                            OnboardingColors.Green.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BatteryChargingFull,
                                contentDescription = null,
                                tint = OnboardingColors.Blue,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    } else {
                        AnimatedWebpImage(
                            resId = R.drawable.ic_accessibility,
                            contentDescription = null,
                            modifier = Modifier
                                .size(116.dp)
                                .graphicsLayer {
                                    scaleX = 1.18f
                                    scaleY = 1.18f
                                }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isBattery) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = OnboardingColors.Navy,
                            border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = stringResource(stepsRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnboardingColors.White,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Text(
                            text = stringResource(noteRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = OnboardingColors.Muted
                        )
                        if (batterySaverOn) {
                            Text(
                                text = stringResource(R.string.permission_saver_on),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnboardingColors.Coral
                            )
                        }
                    } else {
                        AccessibilityDisclosureContent()
                    }
                }
            },
            confirmButton = {
                if (isBattery) {
                    TextButton(onClick = onConfirm) {
                        Text(
                            text = stringResource(confirmRes),
                            color = OnboardingColors.Blue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OnboardingColors.Green,
                            contentColor = OnboardingColors.Navy
                        )
                    ) {
                        Text(
                            text = stringResource(confirmRes),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.permission_not_now), color = OnboardingColors.Muted)
                }
            },
            containerColor = OnboardingColors.Surface,
            titleContentColor = OnboardingColors.White,
            textContentColor = OnboardingColors.Muted,
            shape = RoundedCornerShape(28.dp)
        )
    }
}

@Composable
internal fun AccessibilityDisclosureContent(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Primary Prominent Disclosure card (required by Google Play Accessibility policy)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = OnboardingColors.Navy,
            border = BorderStroke(1.25.dp, OnboardingColors.Green.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.permission_accessibility_disclosure_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = OnboardingColors.Green,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.permission_accessibility_disclosure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnboardingColors.White
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = OnboardingColors.Navy.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, OnboardingColors.Outline.copy(alpha = 0.45f))
        ) {
            Text(
                text = stringResource(R.string.permission_accessibility_steps),
                style = MaterialTheme.typography.bodySmall,
                color = OnboardingColors.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

private data class PermissionDetails(
    val title: Int,
    val isCore: Boolean,
    val icon: ImageVector
)

private fun permissionDetails(permission: SetupPermission) = when (permission) {
    SetupPermission.ACCESSIBILITY -> PermissionDetails(
        R.string.permission_accessibility_title,
        true,
        Icons.Outlined.AccessibilityNew
    )
    SetupPermission.BATTERY -> PermissionDetails(
        R.string.permission_battery_title,
        false,
        Icons.Outlined.BatteryChargingFull
    )
}

@Composable
private fun PermissionGuideContent(
    status: PermissionSnapshot,
    error: Boolean,
    leaving: Boolean,
    onAction: (SetupPermission) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val coreCount = if (status.accessibility) 1 else 0
    OnboardingBackground(modifier) {
        Column(
            Modifier
                .safeDrawingPadding()
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .align(Alignment.Center)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.quiz_back),
                            tint = OnboardingColors.White
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                NullWaveWordmark()
                Spacer(Modifier.size(48.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large Hero illustration with ic_accessibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(216.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        if (status.coreReady) OnboardingColors.Green.copy(alpha = 0.24f)
                                        else OnboardingColors.Coral.copy(alpha = 0.22f),
                                        OnboardingColors.Blue.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                setImageResource(R.drawable.ic_accessibility)
                                (drawable as? android.graphics.drawable.Animatable)?.start()
                            }
                        },
                        modifier = Modifier
                            .size(228.dp)
                            .graphicsLayer {
                                // Trim internal transparent margin of 640x640 WebP so the mascot looks big & bold
                                scaleX = 1.22f
                                scaleY = 1.22f
                            }
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = OnboardingColors.White)) {
                            append(stringResource(R.string.permission_title))
                        }
                        append(' ')
                        withStyle(SpanStyle(color = OnboardingColors.Green)) {
                            append(stringResource(R.string.permission_title_highlight))
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(14.dp))

                // Compact progress bar row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { coreCount.toFloat() },
                        color = OnboardingColors.Green,
                        trackColor = OnboardingColors.Outline,
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Text(
                        text = stringResource(R.string.permission_progress, coreCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = OnboardingColors.Green,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SetupPermission.entries.forEach { permission ->
                        PermissionCard(
                            permission = permission,
                            status = status,
                            onAction = { onAction(permission) }
                        )
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (error) {
                    Text(
                        stringResource(R.string.permission_settings_error),
                        color = OnboardingColors.Coral,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                OnboardingPrimaryButton(
                    text = stringResource(
                        if (status.coreReady) R.string.permission_go_home
                        else R.string.permission_timer_only
                    ),
                    onClick = onContinue,
                    enabled = !leaving
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    permission: SetupPermission,
    status: PermissionSnapshot,
    onAction: () -> Unit
) {
    val details = permissionDetails(permission)
    val granted = status.granted(permission)
    val accentColor = when {
        granted -> OnboardingColors.Green
        details.isCore -> OnboardingColors.Coral
        else -> OnboardingColors.Blue
    }

    Surface(
        onClick = onAction,
        color = OnboardingColors.Surface,
        contentColor = OnboardingColors.White,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (granted) OnboardingColors.Green.copy(alpha = 0.35f)
            else if (details.isCore) OnboardingColors.Coral.copy(alpha = 0.32f)
            else OnboardingColors.Outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = details.icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(details.title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (details.isCore && !granted) {
                        Surface(
                            color = OnboardingColors.Coral.copy(alpha = 0.16f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = stringResource(R.string.permission_for_blocking),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnboardingColors.Coral,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = if (granted) OnboardingColors.Green.copy(alpha = 0.14f)
                else accentColor.copy(alpha = 0.16f),
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (granted) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = OnboardingColors.Green,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = stringResource(if (granted) R.string.permission_enabled else R.string.permission_enable),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (granted) OnboardingColors.Green else accentColor
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 640, fontScale = 1.3f)
@Composable
private fun PermissionPreview() {
    PermissionGuideContent(
        status = PermissionSnapshot(),
        error = false,
        leaving = false,
        onAction = {},
        onContinue = {}
    )
}
