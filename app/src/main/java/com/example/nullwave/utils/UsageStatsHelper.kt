package com.example.nullwave.utils

import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.nullwave.permissions.PermissionManager
import java.util.Calendar

object UsageStatsHelper {

    private val ignoredPackages = setOf(
        "com.android.systemui",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.sec.android.app.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher"
    )

    fun hasUsagePermission(context: Context): Boolean {
        return PermissionManager(context).read().usage
    }

    private fun getTodayStartMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun getTodayAppUsageMinutes(context: Context, packageName: String): Int {
        if (!hasUsagePermission(context)) return 0
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return 0
            val start = getTodayStartMillis()
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return 0
            val pkgStats = stats.filter { it.packageName == packageName }
            val totalMs = pkgStats.sumOf { it.totalTimeInForeground }
            (totalMs / 60_000L).toInt()
        }.getOrDefault(0)
    }

    fun getTodayTopApps(context: Context, limit: Int = 5): List<Pair<String, Int>> {
        if (!hasUsagePermission(context)) return emptyList()
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
            val start = getTodayStartMillis()
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return emptyList()

            // Group by packageName in case of multiple interval entries
            val usageByPkg = mutableMapOf<String, Long>()
            for (stat in stats) {
                val pkg = stat.packageName
                if (pkg !in ignoredPackages && !pkg.contains("launcher") && !pkg.contains("inputmethod")) {
                    usageByPkg[pkg] = (usageByPkg[pkg] ?: 0L) + stat.totalTimeInForeground
                }
            }

            usageByPkg.entries
                .filter { it.value > 60_000L } // at least 1 minute
                .sortedByDescending { it.value }
                .take(limit)
                .map { it.key to (it.value / 60_000L).toInt() }
        }.getOrDefault(emptyList())
    }

    fun getTodayTotalScreenTimeMinutes(context: Context): Int {
        if (!hasUsagePermission(context)) return 0
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return 0
            val start = getTodayStartMillis()
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return 0

            val totalMs = stats
                .filter { it.packageName !in ignoredPackages }
                .sumOf { it.totalTimeInForeground }
            (totalMs / 60_000L).toInt()
        }.getOrDefault(0)
    }

    /**
     * Returns screen time usage in minutes for each of the last 7 days (index 0 is 6 days ago, index 6 is today).
     */
    fun getWeeklyScreenTimeMinutes(context: Context): List<Int> {
        if (!hasUsagePermission(context)) return List(7) { 0 }
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return List(7) { 0 }
            val now = System.currentTimeMillis()
            val result = MutableList(7) { 0 }

            for (i in 0 until 7) {
                val cal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -(6 - i))
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val start = cal.timeInMillis
                val end = if (i == 6) now else (start + 24 * 60 * 60 * 1000L)
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: emptyList()
                val dayTotalMs = stats.filter { it.packageName !in ignoredPackages }.sumOf { it.totalTimeInForeground }
                result[i] = (dayTotalMs / 60_000L).toInt()
            }
            result
        }.getOrDefault(List(7) { 0 })
    }
}
