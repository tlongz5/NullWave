package com.example.nullwave.model

import kotlinx.serialization.Serializable

@Serializable
enum class ScrollMoment { STUDYING, BREAKS, BEDTIME, HABIT, RARELY }

@Serializable
enum class TimeSinkApp { TIKTOK, INSTAGRAM, YOUTUBE, FACEBOOK, GAMES, OTHER }

@Serializable
enum class DailyAppTime { UNDER_30_MIN, HALF_TO_ONE_HOUR, ONE_TO_TWO_HOURS, OVER_TWO_HOURS, UNSURE }

@Serializable
enum class FocusGoal { STUDY_TIME, DAILY_LIMIT, BOTH, UNDERSTAND_HABITS }

//provide the user's answer
@Serializable
data class FocusProfile(
    val scrollMoment: ScrollMoment,
    val topApp: TimeSinkApp,
    val dailyTime: DailyAppTime,
    val goal: FocusGoal
) {
    fun toAnswers(): List<String> = listOf(scrollMoment.name, topApp.name, dailyTime.name, goal.name)

    companion object {
        fun fromAnswers(answers: List<String>): FocusProfile? = runCatching {
            require(answers.size == 4)
            FocusProfile(
                ScrollMoment.valueOf(answers[0]),
                TimeSinkApp.valueOf(answers[1]),
                DailyAppTime.valueOf(answers[2]),
                FocusGoal.valueOf(answers[3])
            )
        }.getOrNull()
    }
}
