package com.example.nullwave.data

import com.example.nullwave.ui.screen.wellbeing.ReelsGoalDraft
import com.example.nullwave.utils.PreferenceUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WellbeingStore {
    private const val KEY_REELS_GOAL = "wellbeing_reels_goal_v1"

    private val json = Json { ignoreUnknownKeys = true }

    private val _reelsGoal = MutableStateFlow<ReelsGoalDraft?>(null)
    val reelsGoal: StateFlow<ReelsGoalDraft?> = _reelsGoal.asStateFlow()

    init {
        syncFromPrefs()
    }

    fun syncFromPrefs() {
        runCatching {
            val reelsJson = PreferenceUtils.getValue(KEY_REELS_GOAL, "")
            _reelsGoal.value = if (reelsJson.isNotEmpty()) {
                json.decodeFromString<ReelsGoalDraft>(reelsJson)
            } else null
        }
    }

    fun saveReelsGoal(goal: ReelsGoalDraft) {
        _reelsGoal.value = goal
        runCatching {
            PreferenceUtils.setValue(KEY_REELS_GOAL, json.encodeToString(goal))
        }
    }
}
