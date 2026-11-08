package com.example.nullwave

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.nullwave.nav.AppNavHost
import com.example.nullwave.service.ReelsQuotaManager
import com.example.nullwave.ui.theme.NullWaveTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private var openNegotiateQuota by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        handleQuotaIntent(intent)
        setContent {
            NullWaveTheme {
                AppNavHost(
                    openNegotiateQuota = openNegotiateQuota,
                    onNegotiateHandled = { openNegotiateQuota = false }
                )
            }
        }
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
