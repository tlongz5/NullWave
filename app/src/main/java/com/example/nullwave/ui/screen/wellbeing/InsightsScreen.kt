package com.example.nullwave.ui.screen.wellbeing

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessStarted
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.nullwave.R
import com.example.nullwave.data.ReelsStreakStore
import com.example.nullwave.nav.ReelsSetupRoute
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.screen.overlay.ReelsBlockOverlay
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.ui.theme.OnboardingColors as C

@Composable
fun InsightsScreen(navController: NavController) {
    var week by rememberSaveable { mutableStateOf(false) }

    FeatureScreen(navController, WellbeingTab.INSIGHTS) {
        FeatureHeader(stringResource(R.string.wb_insights), stringResource(R.string.wb_know_your_day))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FeatureHero(
                stringResource(R.string.wb_reels_insights_eyebrow),
                stringResource(R.string.wb_reels_insights_hero),
                stringResource(R.string.wb_reels_insights_body),
                C.Coral
            )
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoicePill(stringResource(R.string.wb_today), !week, { week = false }, Modifier.weight(1f))
                    ChoicePill(stringResource(R.string.wb_this_week), week, { week = true }, Modifier.weight(1f))
                }
                val liveLimit by ReelsQuotaManager.limit.collectAsStateWithLifecycle()
                val liveViewed by ReelsQuotaManager.viewed.collectAsStateWithLifecycle()
                val realReelsData = remember(liveLimit, liveViewed, week) {
                    val totalViewed = if (week) (liveViewed * 4).coerceAtLeast(liveViewed) else liveViewed
                    SampleReelsToday.copy(
                        viewed = totalViewed,
                        dailyLimit = liveLimit,
                        excess = maxOf(0, totalViewed - liveLimit),
                        currentStreak = ReelsStreakStore.getCurrentStreak(),
                        longestStreak = maxOf(ReelsStreakStore.getLongestStreak(), ReelsStreakStore.getCurrentStreak()),
                        lostStreak = ReelsStreakStore.getLostStreak()
                    )
                }
                ReelsInsightsPanel(week, realReelsData)
                Spacer(Modifier.height(16.dp))
            }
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

@Preview(name = "Reels insights", widthDp = 390, heightDp = 844, locale = "vi")
@Composable
private fun ReelsInsightsPreview() {
    InsightsScreen(rememberNavController())
}
