package com.example.nullwave

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.nullwave.nav.AppNavHost
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.screen.overlay.InAppCharacterPreviewController
import com.example.nullwave.ui.screen.overlay.InAppCharacterPreviewOverlay
import com.example.nullwave.ui.theme.NullWaveTheme
import com.example.nullwave.utils.ensureWindowContentRoot
import dagger.hilt.android.AndroidEntryPoint
import com.example.nullwave.ads.RewardedAdManager

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private var openNegotiateQuota by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleQuotaIntent(intent)
        window.ensureWindowContentRoot()
        setContent {
            NullWaveTheme {
                Box(Modifier.fillMaxSize()) {
                    AppNavHost(
                        openNegotiateQuota = openNegotiateQuota,
                        onNegotiateHandled = { openNegotiateQuota = false }
                    )
                    InAppCharacterPreviewOverlay()
                }
            }
        }
        hideSystemBars()
        RewardedAdManager.initWithConsent(this)
    }

    override fun onStop() {
        super.onStop()
        InAppCharacterPreviewController.hideImmediately()
    }

    override fun onDestroy() {
        InAppCharacterPreviewController.hideImmediately()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuotaIntent(intent)
    }

    private fun handleQuotaIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ReelsQuotaManager.EXTRA_NEGOTIATE_QUOTA, false) == true) {
            intent.removeExtra(ReelsQuotaManager.EXTRA_NEGOTIATE_QUOTA)
            openNegotiateQuota = true
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.apply {
            // hide Status Bar and Navigation Bar
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
