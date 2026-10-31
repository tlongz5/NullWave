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
object FocusHubRoute
@Serializable
object FocusSetupRoute
@Serializable
data class LimitsRoute(val reels: Boolean = false)
@Serializable
data class LimitSetupRoute(val packageName: String = "")
@Serializable
object ReelsSetupRoute
@Serializable
data class InsightsRoute(val reels: Boolean = false)
@Serializable
data class BlockPreviewRoute(val kind: String = "focus")
