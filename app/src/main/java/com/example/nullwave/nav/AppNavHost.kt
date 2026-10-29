package com.example.nullwave.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.data.PermissionSetupStore
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.intro.IntroScreen
import com.example.nullwave.ui.screen.language.LanguageScreen
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.splash.SplashScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = SplashRoute
) {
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
    }
}

fun homeEntryRoute(): Any =
    if (PermissionSetupStore.hasReviewed()) HomeRoute else AccessibilityGuideRoute
