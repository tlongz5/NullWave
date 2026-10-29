package com.example.nullwave.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.nullwave.service.FocusAccessibilityService

enum class SetupPermission { ACCESSIBILITY, USAGE, NOTIFICATIONS, EXACT_ALARMS, BATTERY }

data class PermissionSnapshot(
    val accessibility: Boolean = false,
    val usage: Boolean = false,
    val notifications: Boolean = false,
    val exactAlarms: Boolean = false,
    val batteryExempt: Boolean = false,
    val batterySaverOn: Boolean = false
) {
    val coreReady: Boolean get() = accessibility && usage
    fun granted(permission: SetupPermission): Boolean = when (permission) {
        SetupPermission.ACCESSIBILITY -> accessibility
        SetupPermission.USAGE -> usage
        SetupPermission.NOTIFICATIONS -> notifications
        SetupPermission.EXACT_ALARMS -> exactAlarms
        SetupPermission.BATTERY -> batteryExempt
    }
}

class PermissionManager(private val context: Context) {
    fun read(): PermissionSnapshot {
        val power = context.getSystemService(PowerManager::class.java)
        return PermissionSnapshot(
            accessibility = accessibilityEnabled(),
            usage = usageAllowed(),
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
            batteryExempt = power.isIgnoringBatteryOptimizations(context.packageName),
            batterySaverOn = power.isPowerSaveMode
        )
    }

    private fun accessibilityEnabled(): Boolean {
        val component = ComponentName(context, FocusAccessibilityService::class.java)
        return context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo.serviceInfo
                ComponentName(service.packageName, service.name) == component
            }
    }

    private fun usageAllowed(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED ||
            (mode == AppOpsManager.MODE_DEFAULT && ContextCompat.checkSelfPermission(context, Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED)
    }

    fun openSettings(permission: SetupPermission): Boolean {
        val intent = when (permission) {
            SetupPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SetupPermission.USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            SetupPermission.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else return openAppDetails()
            SetupPermission.EXACT_ALARMS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            } else return true
            SetupPermission.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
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
