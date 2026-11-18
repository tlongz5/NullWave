package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal data class StreakEvaluation(
    val currentStreak: Int,
    val longestStreak: Int,
    val brokenStreak: Int
)

object ReelsStreakStore {
    private const val KEY_STREAK_CURRENT = "reels_streak_current_days"
    private const val KEY_STREAK_LONGEST = "reels_streak_longest_days"
    private const val KEY_STREAK_LAST_DATE = "reels_streak_last_date"
    private const val KEY_STREAK_LOST = "reels_streak_lost_days"
    private const val KEY_STREAK_RESTORED = "reels_streak_restored_v1" // Legacy UI-only flag
    private const val KEY_FORGIVEN_BREAK_DATES = "reels_streak_forgiven_dates_v1"
    private const val KEY_RESTORED_DATE = "reels_streak_restored_date_v1"
    private const val KEY_RESTORED_DAYS = "reels_streak_restored_days_v1"
    private const val MAX_FORGIVEN_DATES = 365
    private const val MAX_RESTORE_GAP_DAYS = 60

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak.asStateFlow()

    private val _longestStreak = MutableStateFlow(0)
    val longestStreak: StateFlow<Int> = _longestStreak.asStateFlow()

    private val _lostStreak = MutableStateFlow(0)
    val lostStreak: StateFlow<Int> = _lostStreak.asStateFlow()

    private val _restoredDaysToday = MutableStateFlow(0)
    val restoredDaysToday: StateFlow<Int> = _restoredDaysToday.asStateFlow()

    init {
        syncFromPrefs()
    }

    fun syncFromPrefs() {
        val history = ReelsHistoryStore.history.value
        val todayDate = Date()
        val todayKeyStr = dateKey(todayDate)
        if (history.keys.any { it < todayKeyStr }) {
            evaluateStreakForToday(historyMap = history, todayDate = todayDate)
        } else {
            refreshFlows(todayKeyStr)
        }
    }

    private fun refreshFlows(todayKeyStr: String = dateKey(Date())) {
        _currentStreak.value = getCurrentStreak()
        _longestStreak.value = getLongestStreak()
        _lostStreak.value = getLostStreak()
        _restoredDaysToday.value = getRestoredDaysForDate(todayKeyStr)
    }

    private fun dateKey(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    private fun middayCalendar(date: Date): Calendar = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun parseMiddayCalendar(key: String): Calendar? = runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key) ?: return@runCatching null
        middayCalendar(parsed)
    }.getOrNull()

    private fun isConsecutiveDay(prev: Calendar, next: Calendar): Boolean {
        val expectedNext = (prev.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return expectedNext.get(Calendar.YEAR) == next.get(Calendar.YEAR) &&
            expectedNext.get(Calendar.DAY_OF_YEAR) == next.get(Calendar.DAY_OF_YEAR)
    }

    private fun allDatesBetweenForgiven(
        prev: Calendar,
        next: Calendar,
        forgivenDates: Set<String>
    ): Boolean {
        if (forgivenDates.isEmpty()) return false
        val probe = (prev.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        var steps = 0
        while (steps < 400 &&
            (probe.get(Calendar.YEAR) < next.get(Calendar.YEAR) ||
                (probe.get(Calendar.YEAR) == next.get(Calendar.YEAR) &&
                    probe.get(Calendar.DAY_OF_YEAR) < next.get(Calendar.DAY_OF_YEAR)))
        ) {
            if (dateKey(probe.time) !in forgivenDates) return false
            probe.add(Calendar.DAY_OF_YEAR, 1)
            steps++
        }
        return steps > 0
    }

    private fun isGoalMet(record: DailyReelsRecord): Boolean =
        record.viewed <= record.limit.coerceAtLeast(1)

    internal fun getForgivenDates(): Set<String> = runCatching {
        PreferenceUtils.getValue(KEY_FORGIVEN_BREAK_DATES, "")
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }.getOrDefault(emptySet())

    private fun saveForgivenDates(dates: Set<String>) {
        val trimmed = dates.sorted().takeLast(MAX_FORGIVEN_DATES).joinToString(",")
        PreferenceUtils.commit { editor ->
            editor.putString(KEY_FORGIVEN_BREAK_DATES, trimmed)
        }
    }

    fun getRestoredDaysForDate(todayKeyStr: String = dateKey(Date())): Int = runCatching {
        val restoredDate = PreferenceUtils.getValue(KEY_RESTORED_DATE, "")
        if (restoredDate == todayKeyStr) {
            PreferenceUtils.getValue(KEY_RESTORED_DAYS, 0).coerceAtLeast(0)
        } else {
            0
        }
    }.getOrDefault(0)

    /**
     * Computes current, longest, and broken streak counts purely from finished days
     * strictly before [todayDate], verifying `viewed <= limit` for each day.
     * Days in [forgivenDates] bridge across a missed/over-limit day without adding +1 themselves.
     */
    internal fun calculateStreakFromHistory(
        historyMap: Map<String, DailyReelsRecord>,
        todayDate: Date = Date(),
        forgivenDates: Set<String> = emptySet()
    ): StreakEvaluation {
        val todayKeyStr = dateKey(todayDate)
        val cursor = middayCalendar(todayDate)

        // Walk backward from yesterday across unbroken finished days (or forgiven break dates).
        cursor.add(Calendar.DAY_OF_YEAR, -1)
        var current = 0
        var steps = 0
        while (steps < 4000) {
            val key = dateKey(cursor.time)
            val record = historyMap[key]
            if (record != null && isGoalMet(record)) {
                current++
            } else if (key in forgivenDates) {
                // Restored break day bridges to the prior passing run without inflating count.
            } else {
                break
            }
            cursor.add(Calendar.DAY_OF_YEAR, -1)
            steps++
        }

        // If yesterday failed or was missed, count the passing run that ended right before it.
        var broken = 0
        if (current == 0) {
            val beforeBreak = middayCalendar(todayDate).apply { add(Calendar.DAY_OF_YEAR, -2) }
            var breakSteps = 0
            while (breakSteps < 4000) {
                val key = dateKey(beforeBreak.time)
                val record = historyMap[key]
                if (record != null && isGoalMet(record)) {
                    broken++
                } else if (key in forgivenDates) {
                    // Preserve continuity across any previously restored break day.
                } else {
                    break
                }
                beforeBreak.add(Calendar.DAY_OF_YEAR, -1)
                breakSteps++
            }
        }

        // Compute the longest unbroken run across all finished records (< todayKeyStr).
        var longest = current
        var running = 0
        var prevCal: Calendar? = null
        val finishedRecords = historyMap.values
            .filter { it.dateKey < todayKeyStr }
            .sortedBy { it.dateKey }
        for (record in finishedRecords) {
            val recCal = parseMiddayCalendar(record.dateKey) ?: continue
            if (isGoalMet(record)) {
                val connected = prevCal != null && (
                    isConsecutiveDay(prevCal, recCal) ||
                        allDatesBetweenForgiven(prevCal, recCal, forgivenDates)
                    )
                running = if (connected) running + 1 else 1
                if (running > longest) longest = running
                prevCal = recCal
            } else if (record.dateKey in forgivenDates) {
                // Keep running streak intact across a forgiven failure day.
                if (running > 0) prevCal = recCal
            } else {
                running = 0
                prevCal = recCal
            }
        }

        return StreakEvaluation(
            currentStreak = current,
            longestStreak = longest,
            brokenStreak = broken
        )
    }

    /**
     * Finds the consecutive non-passing day(s) immediately preceding [todayDate] back to the most
     * recent passing run so a streak restoration bridges directly back to that real history.
     */
    internal fun findBreakDatesToForgive(
        historyMap: Map<String, DailyReelsRecord>,
        todayDate: Date = Date(),
        existingForgiven: Set<String> = emptySet()
    ): Set<String> {
        val cursor = middayCalendar(todayDate).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val gapDates = linkedSetOf<String>()
        var foundPriorPassingDay = false
        for (i in 0 until MAX_RESTORE_GAP_DAYS) {
            val key = dateKey(cursor.time)
            val record = historyMap[key]
            if (record != null && isGoalMet(record)) {
                foundPriorPassingDay = true
                break
            }
            if (key !in existingForgiven) {
                gapDates.add(key)
            }
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return if (foundPriorPassingDay) gapDates else emptySet()
    }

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
    fun restoreLostStreak(
        historyMap: Map<String, DailyReelsRecord> = ReelsHistoryStore.history.value,
        todayDate: Date = Date()
    ): Boolean {
        return runCatching {
            val existingForgiven = getForgivenDates()
            val gapDates = findBreakDatesToForgive(historyMap, todayDate, existingForgiven)
            if (gapDates.isEmpty()) return@runCatching false

            val updatedForgiven = existingForgiven + gapDates
            saveForgivenDates(updatedForgiven)

            val todayKeyStr = dateKey(todayDate)
            evaluateStreakForToday(historyMap = historyMap, todayDate = todayDate)
            val restoredCount = getCurrentStreak()
            if (restoredCount > 0) {
                PreferenceUtils.commit { editor ->
                    editor.putString(KEY_RESTORED_DATE, todayKeyStr)
                    editor.putInt(KEY_RESTORED_DAYS, restoredCount)
                    editor.remove(KEY_STREAK_RESTORED)
                }
                _restoredDaysToday.value = restoredCount
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    @Synchronized
    fun evaluateStreakForToday(
        historyMap: Map<String, DailyReelsRecord> = ReelsHistoryStore.history.value,
        todayDate: Date = Date()
    ) {
        runCatching {
            val todayKeyStr = dateKey(todayDate)
            val lastRecorded = PreferenceUtils.getValue(KEY_STREAK_LAST_DATE, "")
            val previousCurrent = getCurrentStreak()
            val forgiven = getForgivenDates()
            val evaluation = calculateStreakFromHistory(historyMap, todayDate, forgiven)

            val current = evaluation.currentStreak
            val longest = maxOf(getLongestStreak(), evaluation.longestStreak, current)
            val isNewBreak = current == 0 && lastRecorded != todayKeyStr &&
                (previousCurrent > 0 || evaluation.brokenStreak > 0)
            val lost = when {
                current > 0 -> 0
                isNewBreak -> maxOf(previousCurrent, evaluation.brokenStreak)
                else -> maxOf(getLostStreak(), evaluation.brokenStreak)
            }

            PreferenceUtils.commit { editor ->
                editor.remove(KEY_STREAK_RESTORED)
                if (isNewBreak) {
                    editor.remove(KEY_RESTORED_DATE)
                    editor.remove(KEY_RESTORED_DAYS)
                }
                editor.putInt(KEY_STREAK_CURRENT, current)
                editor.putInt(KEY_STREAK_LONGEST, longest)
                editor.putInt(KEY_STREAK_LOST, lost)
                editor.putString(KEY_STREAK_LAST_DATE, todayKeyStr)
            }
            _currentStreak.value = current
            _longestStreak.value = longest
            _lostStreak.value = lost
            _restoredDaysToday.value = getRestoredDaysForDate(todayKeyStr)
        }
    }
}
