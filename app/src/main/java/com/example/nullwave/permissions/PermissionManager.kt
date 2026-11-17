package com.example.nullwave.permissions

import android.app.Activity
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import com.example.nullwave.service.FocusAccessibilityService

enum class SetupPermission { ACCESSIBILITY, NOTIFICATIONS, BATTERY }

data class PermissionSnapshot(
    val accessibility: Boolean = false,
    val notifications: Boolean = false,
    val batteryExempt: Boolean = false,
    val batterySaverOn: Boolean = false
) {
    val coreReady: Boolean get() = accessibility
    fun granted(permission: SetupPermission): Boolean = when (permission) {
        SetupPermission.ACCESSIBILITY -> accessibility
        SetupPermission.NOTIFICATIONS -> notifications
        SetupPermission.BATTERY -> batteryExempt
    }
}

class PermissionManager(private val context: Context) {
    fun read(): PermissionSnapshot {
        val power = context.getSystemService(PowerManager::class.java)
        return PermissionSnapshot(
            accessibility = accessibilityEnabled(),
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            batteryExempt = power?.isIgnoringBatteryOptimizations(context.packageName) ?: false,
            batterySaverOn = power?.isPowerSaveMode ?: false
        )
    }

    private fun accessibilityEnabled(): Boolean {
        val component = ComponentName(context, FocusAccessibilityService::class.java)
        return context.getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { info ->
                val service = info.resolveInfo.serviceInfo
                ComponentName(service.packageName, service.name) == component
            } ?: false
    }

    fun openSettings(permission: SetupPermission): Boolean {
        val intent = when (permission) {
            SetupPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SetupPermission.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else return openAppDetails()
            // Open this app directly so the user does not have to find it in a device-wide list
            SetupPermission.BATTERY -> return openAppDetails() ||
                launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        return launch(intent) || openAppDetails()
    }

    fun openAppDetails(): Boolean = launch(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )

    private fun launch(intent: Intent): Boolean = runCatching {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
