package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages daily Reels/Shorts viewing quota with a clear separation between:
 * - [baseLimit]: The persistent user-configured daily target (from slider/setup).
 * - [todayBonus]: Temporary extra views won today from the Lucky Wheel (resets at midnight).
 * - [todayViewed]: Number of short videos actually watched today (resets at midnight).
 *
 * Total allowed views for today = baseLimit + todayBonus.
 */
object ReelsQuotaStore {
    const val PREF_KEY_REELS_BASE_LIMIT = "reels_daily_limit_v2"
    private const val KEY_REELS_DATE = "reels_quota_date"
    private const val KEY_REELS_TODAY_BONUS = "reels_today_bonus_views"
    private const val KEY_REELS_TODAY_VIEWED = "reels_today_viewed_count"
    private const val KEY_BASE_LIMIT_LOCKED_UNTIL = "reels_base_limit_locked_until_v1"

    const val DEFAULT_BASE_LIMIT = 10
    const val MAX_LIMIT_CAP = 500
    const val MAX_BASE_SLIDER_LIMIT = 200
    const val COMMITMENT_LOCK_DURATION_MS = 3 * 24 * 60 * 60 * 1000L // 3 days

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun computeTotalLimitRaw(): Int {
        val base = PreferenceUtils.getValue(PREF_KEY_REELS_BASE_LIMIT, DEFAULT_BASE_LIMIT).coerceAtLeast(1)
        val bonus = PreferenceUtils.getValue(KEY_REELS_TODAY_BONUS, 0).coerceAtLeast(0)
        return (base + bonus).coerceAtMost(MAX_LIMIT_CAP)
    }

    @Synchronized
    fun ensureDaySynced(): Boolean {
        return runCatching {
            val today = todayKey()
            val savedDate = PreferenceUtils.getValue(KEY_REELS_DATE, "")
            if (savedDate != today) {
                if (savedDate.isNotEmpty()) {
                    val prevViewed = PreferenceUtils.getValue(KEY_REELS_TODAY_VIEWED, 0).coerceAtLeast(0)
                    val prevLimit = computeTotalLimitRaw()
                    ReelsHistoryStore.syncDaySnapshot(savedDate, prevViewed, prevLimit)
                    ReelsStreakStore.evaluateStreakForToday()
                }
                // New day: reset today's counters back to zero atomically
                // apply updates memory atomically without waiting for disk on service callbacks.
                PreferenceUtils.edit { editor ->
                    editor.putString(KEY_REELS_DATE, today)
                    editor.putInt(KEY_REELS_TODAY_VIEWED, 0)
                    editor.putInt(KEY_REELS_TODAY_BONUS, 0)
                }
                val freshBase = PreferenceUtils.getValue(PREF_KEY_REELS_BASE_LIMIT, DEFAULT_BASE_LIMIT)
                    .coerceIn(1, MAX_LIMIT_CAP)
                ReelsHistoryStore.syncDaySnapshot(today, 0, freshBase)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun getBaseLimit(): Int = runCatching {
        PreferenceUtils.getValue(PREF_KEY_REELS_BASE_LIMIT, DEFAULT_BASE_LIMIT).coerceAtLeast(1)
    }.getOrDefault(DEFAULT_BASE_LIMIT)

    fun getLockRemainingMs(): Long = runCatching {
        val lockedUntil = PreferenceUtils.getValue(KEY_BASE_LIMIT_LOCKED_UNTIL, 0L)
        (lockedUntil - System.currentTimeMillis()).coerceAtLeast(0L)
    }.getOrDefault(0L)

    fun isBaseLimitLocked(): Boolean = getLockRemainingMs() > 0L

    fun lockBaseLimitFor3Days() {
        runCatching {
            PreferenceUtils.setValue(
                KEY_BASE_LIMIT_LOCKED_UNTIL,
                System.currentTimeMillis() + COMMITMENT_LOCK_DURATION_MS
            )
        }
    }

    fun setBaseLimit(limit: Int, lockCommitment: Boolean = true) {
        val coerced = limit.coerceIn(1, MAX_LIMIT_CAP)
        runCatching {
            PreferenceUtils.setValue(PREF_KEY_REELS_BASE_LIMIT, coerced)
            if (lockCommitment) {
                lockBaseLimitFor3Days()
            }
        }
    }

    fun getTodayBonus(): Int = runCatching {
        ensureDaySynced()
        PreferenceUtils.getValue(KEY_REELS_TODAY_BONUS, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    fun getTodayViewed(): Int = runCatching {
        ensureDaySynced()
        PreferenceUtils.getValue(KEY_REELS_TODAY_VIEWED, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    fun getTotalLimit(): Int {
        ensureDaySynced()
        return (getBaseLimit() + getTodayBonus()).coerceAtMost(MAX_LIMIT_CAP)
    }

    @Synchronized
    fun recordReelViewed(pkg: String = ""): Int = runCatching {
        ensureDaySynced()
        val next = getTodayViewed() + 1
        PreferenceUtils.edit { editor ->
            editor.putInt(KEY_REELS_TODAY_VIEWED, next)
        }
        ReelsHistoryStore.recordReelView(
            dateKey = todayKey(),
            pkg = pkg,
            totalViewedToday = next,
            totalLimitToday = computeTotalLimitRaw()
        )
        next
    }.getOrDefault(getTodayViewed() + 1)

    /**
     * Adds bonus views on top of whichever is higher: the current total limit or the current viewed count.
     * Guarantees that after winning [extra] views, the user always has at least [extra] views remaining,
     * regardless of how many times they have spun the wheel today.
     */
    @Synchronized
    fun addBonusViews(extra: Int): Int {
        if (extra <= 0) return getTotalLimit()
        ensureDaySynced()

        val currentTotal = getTotalLimit()
        val currentViewed = getTodayViewed()
        val baseForBonus = maxOf(currentTotal, currentViewed)
        val newTotal = (baseForBonus + extra).coerceAtMost(MAX_LIMIT_CAP)
        val baseLimit = getBaseLimit()
        val newBonus = (newTotal - baseLimit).coerceAtLeast(0)

        runCatching {
            PreferenceUtils.edit { editor ->
                editor.putInt(KEY_REELS_TODAY_BONUS, newBonus)
            }
        }
        return newTotal
    }

    fun formatLockRemainingTime(remainingMs: Long): String {
        if (remainingMs <= 0L) return ""
        val totalMinutes = (remainingMs + 59_999L) / 60_000L
        val days = totalMinutes / (24 * 60L)
        val hours = (totalMinutes % (24 * 60L)) / 60L
        val minutes = totalMinutes % 60L

        return when {
            days > 0 && hours > 0 -> "${days}d ${hours}h"
            days > 0 -> "${days}d"
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes.coerceAtLeast(1)}m"
        }
    }
}
