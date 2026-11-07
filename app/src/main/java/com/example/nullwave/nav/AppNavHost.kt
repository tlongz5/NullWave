package com.example.nullwave.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.nullwave.data.PermissionSetupStore
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.intro.IntroScreen
import com.example.nullwave.ui.screen.language.LanguageScreen
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.splash.SplashScreen
import com.example.nullwave.ui.screen.wellbeing.*
import com.example.nullwave.viewmodel.WellbeingViewModel

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = SplashRoute,
    openNegotiateQuota: Boolean = false,
    onNegotiateHandled: () -> Unit = {}
) {
    val wellbeingUi = remember { WellbeingUiState() }
    val wellbeingViewModel: WellbeingViewModel = hiltViewModel()
    val appsState by wellbeingViewModel.appsState.collectAsStateWithLifecycle()

    LaunchedEffect(openNegotiateQuota) {
        if (openNegotiateQuota) {
            navController.navigate(HomeRoute) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
            navController.navigate(LimitsRoute(reels = true)) {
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
        composable<FocusHubRoute> {
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { wellbeingViewModel.loadApps() }
            FocusHubScreen(navController, wellbeingUi.drafts.focus, appsState.apps)
        }
        composable<FocusSetupRoute> {
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { wellbeingViewModel.loadApps() }
            FocusSetupScreen(
                navController,
                wellbeingUi.drafts.focus,
                catalog = appsState.apps,
                isLoading = appsState.isLoading,
                loadFailed = appsState.loadFailed,
                isPreview = false,
                onRetry = wellbeingViewModel::loadApps
            ) { draft ->
                wellbeingUi.drafts = wellbeingUi.drafts.copy(focus = draft)
            }
        }
        composable<LimitsRoute> { entry ->
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { wellbeingViewModel.loadApps() }
            LimitsScreen(navController, wellbeingUi.drafts, entry.toRoute<LimitsRoute>().reels, appsState.apps)
        }
        composable<LimitSetupRoute> { entry ->
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { wellbeingViewModel.loadApps() }
            val pkg = entry.toRoute<LimitSetupRoute>().packageName
            LimitSetupScreen(
                navController,
                pkg,
                wellbeingUi.drafts.limits.firstOrNull { it.packageName == pkg },
                onSaveDraft = { draft ->
                    wellbeingUi.drafts = wellbeingUi.drafts.copy(
                        limits = wellbeingUi.drafts.limits.filterNot { it.packageName == draft.packageName } + draft
                    )
                },
                onRemoveDraft = { removed ->
                    wellbeingUi.drafts = wellbeingUi.drafts.copy(
                        limits = wellbeingUi.drafts.limits.filterNot { it.packageName == removed }
                    )
                },
                catalog = appsState.apps,
                isLoading = appsState.isLoading,
                loadFailed = appsState.loadFailed,
                isPreview = false,
                onRetry = wellbeingViewModel::loadApps
            )
        }
        composable<ReelsSetupRoute> {
            ReelsSetupScreen(navController, wellbeingUi.drafts.reels) { draft ->
                wellbeingUi.drafts = wellbeingUi.drafts.copy(reels = draft)
            }
        }
        composable<InsightsRoute> { entry ->
            InsightsScreen(navController, entry.toRoute<InsightsRoute>().reels)
        }
        composable<BlockPreviewRoute> { entry ->
            BlockPreviewScreen(navController, entry.toRoute<BlockPreviewRoute>().kind)
        }
    }
}

fun homeEntryRoute(): Any =
    if (PermissionSetupStore.hasReviewed()) HomeRoute else AccessibilityGuideRoute
