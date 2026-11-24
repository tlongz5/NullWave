package com.example.nullwave.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.data.HomeGuideStore
import com.example.nullwave.data.PermissionSetupStore
import com.example.nullwave.data.WellbeingStore
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.ui.screen.accessibility.AccessibilityGuideScreen
import com.example.nullwave.ui.screen.home.AppGuideRegistry
import com.example.nullwave.ui.screen.home.AppGuideScreen
import com.example.nullwave.ui.screen.home.HomeGuideSpotlightOverlay
import com.example.nullwave.ui.screen.home.HomeScreen
import com.example.nullwave.ui.screen.home.LocalAppGuideRegistry
import com.example.nullwave.ui.screen.home.buildHomeGuideSteps
import com.example.nullwave.ui.screen.intro.IntroScreen
import com.example.nullwave.ui.screen.language.LanguageScreen
import com.example.nullwave.ui.screen.overlay.InAppCharacterPreviewController
import com.example.nullwave.ui.screen.quiz.QuizScanScreen
import com.example.nullwave.ui.screen.settings.SettingsScreen
import com.example.nullwave.ui.screen.splash.SplashScreen
import com.example.nullwave.ui.screen.wellbeing.BlockPreviewScreen
import com.example.nullwave.ui.screen.wellbeing.InsightsScreen
import com.example.nullwave.ui.screen.wellbeing.ReelsSetupScreen
import com.example.nullwave.ui.screen.wellbeing.WellbeingTab
import com.example.nullwave.ui.screen.wellbeing.navigateWellbeingTab
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import kotlinx.coroutines.delay

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = SplashRoute,
    openNegotiateQuota: Boolean = false,
    onNegotiateHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionReady by remember { mutableStateOf(permissionManager.read().coreReady) }

    val reelsGoal by WellbeingStore.reelsGoal.collectAsStateWithLifecycle()
    val pendingGuideReplay by HomeGuideStore.pendingReplay.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    val currentGuideScreen = when {
        navBackStackEntry?.destination?.hasRoute<HomeRoute>() == true -> AppGuideScreen.HOME
        navBackStackEntry?.destination?.hasRoute<ReelsSetupRoute>() == true -> AppGuideScreen.REELS_SETUP
        navBackStackEntry?.destination?.hasRoute<InsightsRoute>() == true -> AppGuideScreen.INSIGHTS
        else -> null
    }

    val guideRegistry = remember { AppGuideRegistry() }
    val guideSteps = remember(permissionReady) { buildHomeGuideSteps(permissionReady) }
    var showAppGuide by rememberSaveable { mutableStateOf(false) }
    var guideStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionReady = permissionManager.read().coreReady
    }

    LaunchedEffect(openNegotiateQuota) {
        if (openNegotiateQuota) {
            showAppGuide = false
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

    // Trigger tour on first arrival at HomeScreen or when replayed from Settings
    LaunchedEffect(currentGuideScreen, pendingGuideReplay, openNegotiateQuota) {
        if (openNegotiateQuota || currentGuideScreen != AppGuideScreen.HOME) {
            return@LaunchedEffect
        }
        permissionReady = permissionManager.read().coreReady
        if (HomeGuideStore.consumeReplay()) {
            InAppCharacterPreviewController.hideImmediately()
            guideStepIndex = 0
            showAppGuide = true
        } else if (!showAppGuide && !HomeGuideStore.hasCompleted()) {
            delay(300L)
            if (!HomeGuideStore.hasCompleted() && !openNegotiateQuota) {
                permissionReady = permissionManager.read().coreReady
                InAppCharacterPreviewController.hideImmediately()
                guideStepIndex = 0
                showAppGuide = true
            }
        }
    }

    // Keep shared target registry & active screen synchronized with the current tour step
    LaunchedEffect(showAppGuide, guideStepIndex, guideSteps) {
        guideRegistry.isTourVisible = showAppGuide
        val step = if (showAppGuide) guideSteps.getOrNull(guideStepIndex) else null
        guideRegistry.activeStep = step
        if (step != null && currentGuideScreen != step.screen) {
            val targetTab = when (step.screen) {
                AppGuideScreen.HOME -> WellbeingTab.HOME
                AppGuideScreen.REELS_SETUP -> WellbeingTab.REELS
                AppGuideScreen.INSIGHTS -> WellbeingTab.INSIGHTS
            }
            navController.navigateWellbeingTab(targetTab)
        }
    }

    val finishGuide: () -> Unit = {
        HomeGuideStore.markCompleted()
        showAppGuide = false
        if (currentGuideScreen != AppGuideScreen.HOME) {
            navController.navigateWellbeingTab(WellbeingTab.HOME)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    rootOriginInRoot = coords.positionInRoot()
                }
            }
    ) {
        CompositionLocalProvider(LocalAppGuideRegistry provides guideRegistry) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize()
            ) {
                composable<HomeRoute> {
                    HomeScreen(navController, Modifier)
                }
                composable<SplashRoute> {
                    SplashScreen(navController, Modifier)
                }
                composable<IntroRoute> {
                    IntroScreen(navController, Modifier)
                }
                composable<LanguageRoute> {
                    LanguageScreen(navController, Modifier)
                }
                composable<QuizScanRoute> {
                    QuizScanScreen(navController, Modifier)
                }
                composable<AccessibilityGuideRoute> {
                    AccessibilityGuideScreen(navController, Modifier)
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

        AnimatedVisibility(
            visible = showAppGuide && currentGuideScreen != null,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            NullWaveBrandTheme {
                HomeGuideSpotlightOverlay(
                    steps = guideSteps,
                    stepIndex = guideStepIndex,
                    currentScreen = currentGuideScreen,
                    targetRects = guideRegistry.targetRects,
                    rootOriginInRoot = rootOriginInRoot,
                    onPrevious = { guideStepIndex = (guideStepIndex - 1).coerceAtLeast(0) },
                    onNext = {
                        guideStepIndex = (guideStepIndex + 1).coerceAtMost(guideSteps.lastIndex)
                    },
                    onSkip = finishGuide,
                    onFinish = finishGuide
                )
            }
        }
    }
}

fun homeEntryRoute(): Any =
    if (PermissionSetupStore.hasReviewed()) HomeRoute else AccessibilityGuideRoute
