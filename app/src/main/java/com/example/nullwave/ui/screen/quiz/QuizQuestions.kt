package com.example.nullwave.ui.screen.quiz

import androidx.annotation.StringRes
import com.example.nullwave.R
import com.example.nullwave.model.DailyAppTime
import com.example.nullwave.model.FocusGoal
import com.example.nullwave.model.ScrollMoment
import com.example.nullwave.model.TimeSinkApp

internal data class QuizOption(val id: String, @param:StringRes val label: Int)
internal data class QuizQuestion(@param:StringRes val title: Int, @param:StringRes val hint: Int, val options: List<QuizOption>)

internal val quizQuestions = listOf(
    QuizQuestion(R.string.quiz_moment_title, R.string.quiz_moment_hint, listOf(
        QuizOption(ScrollMoment.STUDYING.name, R.string.quiz_moment_studying),
        QuizOption(ScrollMoment.BREAKS.name, R.string.quiz_moment_breaks),
        QuizOption(ScrollMoment.BEDTIME.name, R.string.quiz_moment_bedtime),
        QuizOption(ScrollMoment.HABIT.name, R.string.quiz_moment_habit),
        QuizOption(ScrollMoment.RARELY.name, R.string.quiz_moment_rarely)
    )),
    QuizQuestion(R.string.quiz_app_title, R.string.quiz_app_hint, listOf(
        QuizOption(TimeSinkApp.TIKTOK.name, R.string.quiz_app_tiktok),
        QuizOption(TimeSinkApp.INSTAGRAM.name, R.string.quiz_app_instagram),
        QuizOption(TimeSinkApp.YOUTUBE.name, R.string.quiz_app_youtube),
        QuizOption(TimeSinkApp.FACEBOOK.name, R.string.quiz_app_facebook),
        QuizOption(TimeSinkApp.GAMES.name, R.string.quiz_app_games),
        QuizOption(TimeSinkApp.OTHER.name, R.string.quiz_app_other)
    )),
    QuizQuestion(R.string.quiz_time_title, R.string.quiz_time_hint, listOf(
        QuizOption(DailyAppTime.UNDER_30_MIN.name, R.string.quiz_time_under_30),
        QuizOption(DailyAppTime.HALF_TO_ONE_HOUR.name, R.string.quiz_time_half_hour),
        QuizOption(DailyAppTime.ONE_TO_TWO_HOURS.name, R.string.quiz_time_one_hour),
        QuizOption(DailyAppTime.OVER_TWO_HOURS.name, R.string.quiz_time_over_two),
        QuizOption(DailyAppTime.UNSURE.name, R.string.quiz_time_unsure)
    )),
    QuizQuestion(R.string.quiz_goal_title, R.string.quiz_goal_hint, listOf(
        QuizOption(FocusGoal.STUDY_TIME.name, R.string.quiz_goal_study),
        QuizOption(FocusGoal.DAILY_LIMIT.name, R.string.quiz_goal_limit),
        QuizOption(FocusGoal.BOTH.name, R.string.quiz_goal_both),
        QuizOption(FocusGoal.UNDERSTAND_HABITS.name, R.string.quiz_goal_understand)
    ))
)
