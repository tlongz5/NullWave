package com.example.nullwave.data

import com.example.nullwave.ui.screen.wellbeing.DailyLimitDraft
import com.example.nullwave.ui.screen.wellbeing.FocusPlanDraft
import com.example.nullwave.ui.screen.wellbeing.ReelsGoalDraft
import com.example.nullwave.utils.PreferenceUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json


object WellbeingStore {
    private const val KEY_FOCUS_PLAN = "wellbeing_focus_plan_v1"
    private const val KEY_APP_LIMITS = "wellbeing_app_limits_v1"
    private const val KEY_REELS_GOAL = "wellbeing_reels_goal_v1"

    private val json = Json { ignoreUnknownKeys = true }

    private val _focusPlan = MutableStateFlow<FocusPlanDraft?>(null)
    val focusPlan: StateFlow<FocusPlanDraft?> = _focusPlan.asStateFlow()

    private val _appLimits = MutableStateFlow<List<DailyLimitDraft>>(emptyList())
    val appLimits: StateFlow<List<DailyLimitDraft>> = _appLimits.asStateFlow()

    private val _reelsGoal = MutableStateFlow<ReelsGoalDraft?>(null)
    val reelsGoal: StateFlow<ReelsGoalDraft?> = _reelsGoal.asStateFlow()

    init {
        syncFromPrefs()
    }

    fun syncFromPrefs() {
        runCatching {
            val focusJson = PreferenceUtils.getValue(KEY_FOCUS_PLAN, "")
            _focusPlan.value = if (focusJson.isNotEmpty()) {
                json.decodeFromString<FocusPlanDraft>(focusJson)
            } else null

            val limitsJson = PreferenceUtils.getValue(KEY_APP_LIMITS, "")
            _appLimits.value = if (limitsJson.isNotEmpty()) {
                json.decodeFromString<List<DailyLimitDraft>>(limitsJson)
            } else emptyList()

            val reelsJson = PreferenceUtils.getValue(KEY_REELS_GOAL, "")
            _reelsGoal.value = if (reelsJson.isNotEmpty()) {
                json.decodeFromString<ReelsGoalDraft>(reelsJson)
            } else null
        }
    }

    fun saveFocusPlan(plan: FocusPlanDraft) {
        _focusPlan.value = plan
        runCatching {
            PreferenceUtils.setValue(KEY_FOCUS_PLAN, json.encodeToString(plan))
        }
    }

    fun removeFocusPlan() {
        _focusPlan.value = null
        runCatching {
            PreferenceUtils.removeValue(KEY_FOCUS_PLAN)
        }
    }

    fun saveDailyLimit(limit: DailyLimitDraft) {
        val updated = _appLimits.value.filterNot { it.packageName == limit.packageName } + limit
        _appLimits.value = updated
        runCatching {
            PreferenceUtils.setValue(KEY_APP_LIMITS, json.encodeToString(updated))
        }
    }

    fun removeDailyLimit(packageName: String) {
        val updated = _appLimits.value.filterNot { it.packageName == packageName }
        _appLimits.value = updated
        runCatching {
            PreferenceUtils.setValue(KEY_APP_LIMITS, json.encodeToString(updated))
        }
    }

    fun saveReelsGoal(goal: ReelsGoalDraft) {
        _reelsGoal.value = goal
        runCatching {
            PreferenceUtils.setValue(KEY_REELS_GOAL, json.encodeToString(goal))
        }
    }
}
