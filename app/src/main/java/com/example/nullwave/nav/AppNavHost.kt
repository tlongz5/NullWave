package com.example.nullwave.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.data.PermissionSetupStore
import com.example.nullwave.data.WellbeingStore
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.intro.IntroScreen
import com.example.nullwave.ui.screen.language.LanguageScreen
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.settings.SettingsScreen
import com.example.nullwave.ui.screen.splash.SplashScreen
import com.example.nullwave.ui.screen.wellbeing.BlockPreviewScreen
import com.example.nullwave.ui.screen.wellbeing.InsightsScreen
import com.example.nullwave.ui.screen.wellbeing.ReelsSetupScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = SplashRoute,
    openNegotiateQuota: Boolean = false,
    onNegotiateHandled: () -> Unit = {}
) {
    val reelsGoal by WellbeingStore.reelsGoal.collectAsStateWithLifecycle()

    LaunchedEffect(openNegotiateQuota) {
        if (openNegotiateQuota) {
            navController.navigate(HomeRoute) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
            navController.navigate(ReelsSetupRoute) {
                launchSingleTop = true
            }
            onNegotiateHandled()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable<HomeRoute> {
            HomeScreen(navController, modifier)
        }
        composable<SplashRoute> {
            SplashScreen(navController, modifier)
        }
        composable<IntroRoute> {
            IntroScreen(navController, modifier)
        }
        composable<LanguageRoute> {
            LanguageScreen(navController, modifier)
        }
        composable<QuizScanRoute> {
            QuizScanScreen(navController, modifier)
        }
        composable<AccessibilityGuideRoute> {
            AccessibilityGuideScreen(navController, modifier)
        }
        composable<ReelsSetupRoute> {
            ReelsSetupScreen(navController, reelsGoal) { draft ->
                WellbeingStore.saveReelsGoal(draft)
            }
        }
        composable<InsightsRoute> {
            InsightsScreen(navController)
        }
        composable<SettingsRoute> {
            SettingsScreen(navController)
        }
        composable<BlockPreviewRoute> {
            BlockPreviewScreen(navController)
        }
    }
}

fun homeEntryRoute(): Any =
    if (PermissionSetupStore.hasReviewed()) HomeRoute else AccessibilityGuideRoute
