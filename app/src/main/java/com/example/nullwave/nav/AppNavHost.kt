package com.example.nullwave.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.splash.SplashScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = HomeRoute
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable<HomeRoute> {
            HomeScreen(navController)
        }
        composable<SplashRoute> {
            SplashScreen(navController)
        }
        composable<QuizScanRoute> {
            QuizScanScreen(navController)
        }
        composable<AccessibilityGuideRoute> {
            AccessibilityGuideScreen(navController)
        }
    }
}
