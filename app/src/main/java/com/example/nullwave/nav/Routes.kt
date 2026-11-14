package com.example.nullwave.nav

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object SplashRoute

@Serializable
object LanguageRoute

@Serializable
object IntroRoute

@Serializable
object QuizScanRoute

@Serializable
object AccessibilityGuideRoute

@Serializable
object ReelsSetupRoute

@Serializable
object InsightsRoute

@Serializable
object SettingsRoute

@Serializable
data class BlockPreviewRoute(val kind: String = "reels")
