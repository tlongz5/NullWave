package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ReelsStreakStore {
    private const val KEY_STREAK_CURRENT = "reels_streak_current_days"
    private const val KEY_STREAK_LONGEST = "reels_streak_longest_days"
    private const val KEY_STREAK_LAST_DATE = "reels_streak_last_date"
    private const val KEY_STREAK_LOST = "reels_streak_lost_days"

    private fun dateKey(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun getCurrentStreak(): Int = runCatching {
        PreferenceUtils.getValue(KEY_STREAK_CURRENT, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    fun getLongestStreak(): Int = runCatching {
        PreferenceUtils.getValue(KEY_STREAK_LONGEST, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    fun getLostStreak(): Int = runCatching {
        PreferenceUtils.getValue(KEY_STREAK_LOST, 0).coerceAtLeast(0)
    }.getOrDefault(0)

    @Synchronized
    fun evaluateStreakForToday() {
        runCatching {
            val today = Date()
            val todayKeyStr = dateKey(today)
            val lastRecorded = PreferenceUtils.getValue(KEY_STREAK_LAST_DATE, "")

            if (lastRecorded == todayKeyStr) {
                return // Already evaluated for today
            }

            val cal = Calendar.getInstance().apply {
                time = today
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val yesterdayKeyStr = dateKey(cal.time)

            var current = getCurrentStreak()
            var longest = getLongestStreak()

            if (lastRecorded == yesterdayKeyStr) {
                // Maintained streak consecutively
                current += 1
            } else if (lastRecorded.isNotEmpty()) {
                // Broken streak
                val lost = current
                PreferenceUtils.setValue(KEY_STREAK_LOST, lost)
                current = 1
            } else {
                current = 1
            }

            if (current > longest) {
                longest = current
            }

            PreferenceUtils.setValue(KEY_STREAK_CURRENT, current)
            PreferenceUtils.setValue(KEY_STREAK_LONGEST, longest)
            PreferenceUtils.setValue(KEY_STREAK_LAST_DATE, todayKeyStr)
        }
    }
}
