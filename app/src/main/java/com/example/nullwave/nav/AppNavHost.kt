package com.example.nullwave.nav

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.intro.IntroScreen
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.splash.SplashScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = SplashRoute
) {
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val isOnboarding = if (destination == null) {
        startDestination == SplashRoute || startDestination == IntroRoute
    } else {
        destination.hasRoute<SplashRoute>() || destination.hasRoute<IntroRoute>()
    }
    val view = LocalView.current
    // Keep white system icons over the branded screens, then restore the app's normal styling.
    DisposableEffect(view, isOnboarding) {
        val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        val lightStatusBars = controller?.isAppearanceLightStatusBars
        val lightNavigationBars = controller?.isAppearanceLightNavigationBars
        if (isOnboarding) {
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (isOnboarding) {
                lightStatusBars?.let { controller?.isAppearanceLightStatusBars = it }
                lightNavigationBars?.let { controller?.isAppearanceLightNavigationBars = it }
            }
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
        composable<QuizScanRoute> {
            QuizScanScreen(navController, modifier)
        }
        composable<AccessibilityGuideRoute> {
            AccessibilityGuideScreen(navController, modifier)
        }
    }
}
