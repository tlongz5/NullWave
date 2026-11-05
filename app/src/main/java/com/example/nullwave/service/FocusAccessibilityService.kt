package com.example.nullwave.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nullwave.ui.theme.OnboardingColors
import com.example.nullwave.utils.logd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.utils.detector.ReelsDetector

private lateinit var reelsDetector: ReelsDetector

private var reelsViewed by mutableIntStateOf(0)

private val reelsLimit = 50

private val previousSignatureByPackage = mutableMapOf<String, String>()
object WindowPackageMonitor {
    private val observedPackage = MutableStateFlow<String?>(null)
    val latestPackage = observedPackage.asStateFlow()
    internal fun update(packageName: String?) { observedPackage.value = packageName }
}

@Composable
fun ReelsCounterBadge(viewed: Int, limit: Int) {
    Surface(
        color = OnboardingColors.Navy,
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("🧠", fontSize = 22.sp)

            Text(
                text = "$viewed / $limit",
                color = OnboardingColors.Green,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

// SavedStateRegistryOwner: an owner of a SavedStateRegistry, save and state restoration in Adr
class FocusAccessibilityService : AccessibilityService(), SavedStateRegistryOwner {
    private val supportedPackages = setOf(
        "com.google.android.youtube",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.instagram.android",
        "com.facebook.katana",
        "com.whatsapp"
    )

    // lifecycle state management for accessibility service CREATED, STARTED, RESUMED, DESTROYED
    // to help CompoView when need to update its state
    private val serviceLifecycle = LifecycleRegistry(this)

    // save and restore state of sub view
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle : Lifecycle
        get() = serviceLifecycle

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    private lateinit var overlayWindowManager : WindowManager
    private var counterView: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        serviceLifecycle.currentState = Lifecycle.State.CREATED
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceLifecycle.currentState = Lifecycle.State.RESUMED
        overlayWindowManager = getSystemService(WindowManager::class.java)

        val metrics = resources.displayMetrics
        reelsDetector = ReelsDetector(
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            audioManager = getSystemService(AudioManager::class.java)
        )

        showCounter()
        logd("FocusAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        WindowPackageMonitor.update(pkg)
        if(pkg == packageName) return
        if(!isSupportedApp(pkg)) return

//        val eventName = when(event.eventType){
//            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "WINDOW_STATE_CHANGED"
//            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "WINDOW_CONTENT_CHANGED"
//            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "VIEW_SCROLLED"
//            else -> return
//        }

        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return
        val root = rootInActiveWindow ?: return

        val result = try {
            if (root.packageName?.toString()!= pkg) return
            if(root.windowId!= event.windowId) return

            reelsDetector.inspectWindow(event, root)
        }finally {
            root.recycle()
        }
        if (result.isSubPanelOpen || !result.isReelsDetected) return

        val signature = result.videoSignature
        if (signature.isBlank()) return

        if(previousSignatureByPackage[pkg]==signature) return
        previousSignatureByPackage[pkg] = signature

        reelsViewed++

        logd("app: $pkg")

    }

    private fun showCounter(){
        if(counterView != null) return

        val view = ComposeView(this).apply {
            // cho service quan li lifecycle
            setViewTreeLifecycleOwner(this@FocusAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@FocusAccessibilityService)

            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                NullWaveBrandTheme {
                    ReelsCounterBadge(
                        viewed = reelsViewed,
                        limit = reelsLimit
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(16)
            y = dp(120)
        }

        overlayWindowManager.addView(view, params)
        counterView = view

    }

    private fun dp(value:Int):Int{
        return (value*resources.displayMetrics.density).toInt()
    }

    private fun blockShortVideo(pkg: String){
        // block for tiktok, else for another app
        if (pkg == "com.ss.android.ugc.trill" || pkg == "com.zhiliaoapp.musically") {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    // check xem app co can phai luu y khong
    private fun isSupportedApp(pkg: String): Boolean {
        return pkg in supportedPackages
    }

    override fun onInterrupt() {}

    private fun hideCounter() {
        val view = counterView ?: return

        view.disposeComposition()
        overlayWindowManager.removeView(view)

        counterView = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        hideCounter()
        serviceLifecycle.currentState = Lifecycle.State.CREATED

        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideCounter()
        serviceLifecycle.currentState = Lifecycle.State.DESTROYED

        super.onDestroy()
    }
}
