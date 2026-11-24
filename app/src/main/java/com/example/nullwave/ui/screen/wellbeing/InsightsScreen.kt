package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsHistoryStore
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.ReelsSetupRoute
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.screen.home.AppGuideScreen
import com.example.nullwave.ui.screen.home.AppGuideScreenTracker
import com.example.nullwave.ui.screen.home.differsSignificantlyFrom
import com.example.nullwave.ui.screen.overlay.ReelsBlockOverlay
import com.example.nullwave.ui.theme.NullWaveBrandTheme

@Composable
fun InsightsScreen(navController: NavController) {
    var week by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ReelsQuotaManager.syncFromPrefs()
        ReelsStreakStore.syncFromPrefs()
        ReelsHistoryStore.syncFromPrefs()
    }

    val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
    val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
    val liveStreak by ReelsStreakStore.currentStreak.collectAsStateWithLifecycle()
    val longestStreak by ReelsStreakStore.longestStreak.collectAsStateWithLifecycle()
    val lostStreak by ReelsStreakStore.lostStreak.collectAsStateWithLifecycle()
    val historyMap by ReelsHistoryStore.history.collectAsStateWithLifecycle()

    val realReelsData = remember(historyMap, liveLimit, liveViewed, liveStreak, longestStreak, lostStreak, week) {
        ReelsHistoryStore.buildInsightsUi(
            week = week,
            liveViewed = liveViewed,
            liveLimit = liveLimit,
            currentStreak = liveStreak,
            longestStreak = longestStreak,
            lostStreak = lostStreak,
            historyMap = historyMap
        )
    }

    val scrollState = rememberScrollState()
    var scrollViewportRect by remember { mutableStateOf(Rect.Zero) }

    AppGuideScreenTracker(
        screen = AppGuideScreen.INSIGHTS,
        scrollState = scrollState,
        viewportRect = scrollViewportRect
    )

    FeatureScreen(navController, WellbeingTab.INSIGHTS) {
        FeatureHeader(
            title = stringResource(R.string.wb_insights),
            subtitle = stringResource(R.string.wb_know_your_day)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        val viewport = coords.boundsInRoot()
                        if (viewport.differsSignificantlyFrom(scrollViewportRect)) {
                            scrollViewportRect = viewport
                        }
                    }
                }
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SegmentedControl(
                labels = listOf(
                    stringResource(R.string.wb_today),
                    stringResource(R.string.wb_this_week)
                ),
                selected = if (week) 1 else 0,
                onSelect = { week = it == 1 }
            )
            ReelsInsightsPanel(week = week, data = realReelsData)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun BlockPreviewScreen(navController: NavController, kind: String = "reels") {
    NullWaveBrandTheme {
        ReelsBlockOverlay(
            isVisible = true,
            viewed = 20,
            limit = 20,
            onNegotiateQuota = dropUnlessStarted {
                navController.navigate(ReelsSetupRoute) { launchSingleTop = true }
            },
            onDismiss = dropUnlessStarted { navController.popBackStack() }
        )
    }
}
