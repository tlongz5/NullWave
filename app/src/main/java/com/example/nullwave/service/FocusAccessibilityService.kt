package com.example.nullwave.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.nullwave.MainActivity
import com.example.nullwave.ui.screen.overlay.ReelsBlockOverlay
import com.example.nullwave.ui.screen.overlay.ReelsCounterOverlayView
import com.example.nullwave.ui.theme.NullWaveBrandTheme
import com.example.nullwave.data.ReelsHistoryStore
import com.example.nullwave.data.ReelsQuotaStore
import com.example.nullwave.utils.PreferenceUtils
import com.example.nullwave.utils.detector.ReelsCountPolicy
import com.example.nullwave.utils.detector.ReelsDetectorV2
import com.example.nullwave.utils.logd
import com.example.nullwave.utils.loge
import com.example.nullwave.utils.logw
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

private const val REELS_LOG_TAG = "ReelsDebug"
private const val BLOCK_ACTION_COOLDOWN_MS = 1200L
// Pause overlay look: black dim outside the card, white glass alpha of the card
private const val BLOCK_OVERLAY_DIM = 0.40f // black outside
private const val BLOCK_CARD_ALPHA_BLURRED = 0.60f
private const val BLOCK_CARD_ALPHA_SHARP = 0.82f
private const val BLOCK_OVERLAY_BLUR_DP = 50
object ReelsQuotaManager {
    const val EXTRA_NEGOTIATE_QUOTA = "extra_negotiate_quota"

    private val _limit = MutableStateFlow(ReelsQuotaStore.DEFAULT_BASE_LIMIT)
    val limit = _limit.asStateFlow()

    private val _viewed = MutableStateFlow(0)
    val viewed = _viewed.asStateFlow()

    private val _baseLimit = MutableStateFlow(ReelsQuotaStore.DEFAULT_BASE_LIMIT)
    val baseLimit = _baseLimit.asStateFlow()

    private val _bonusViews = MutableStateFlow(0)
    val bonusViews = _bonusViews.asStateFlow()

    fun syncFromPrefs(): Boolean {
        var dayReset = false
        runCatching {
            dayReset = ReelsQuotaStore.ensureDaySynced()
            _baseLimit.value = ReelsQuotaStore.getBaseLimit()
            _bonusViews.value = ReelsQuotaStore.getTodayBonus()
            _limit.value = ReelsQuotaStore.getTotalLimit()
            _viewed.value = ReelsQuotaStore.getTodayViewed()
            ReelsHistoryStore.syncDaySnapshot(
                dateKey = ReelsHistoryStore.todayKey(),
                viewed = _viewed.value,
                limit = _limit.value
            )
        }
        return dayReset
    }

    fun updateBaseLimit(newBaseLimit: Int, lockCommitment: Boolean = true) {
        ReelsQuotaStore.setBaseLimit(newBaseLimit, lockCommitment = lockCommitment)
        syncFromPrefs()
    }

    fun addBonusQuota(extraViews: Int): Int {
        val newTotal = ReelsQuotaStore.addBonusViews(extraViews)
        syncFromPrefs()
        return newTotal
    }

    fun updateLimit(newLimit: Int) {
        updateBaseLimit(newLimit)
    }

    internal fun updateViewed(count: Int) {
        _viewed.value = count
    }
}

object WindowPackageMonitor {
    private val observedPackage = MutableStateFlow<String?>(null)
    val latestPackage = observedPackage.asStateFlow()
    internal fun update(packageName: String?) {
        observedPackage.value = packageName
    }
}

class FocusAccessibilityService : AccessibilityService(), SavedStateRegistryOwner {
    private val supportedPackages = setOf(
        // YouTube Shorts
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "app.rvx.android.youtube",
        // TikTok, TikTok Lite, Douyin, CapCut
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.aweme.lite",
        "com.lemon.lvoverseas",
        "com.bd.nproject",
        // Meta (Instagram, Facebook, Threads) — standalone messaging apps (Messenger/Zalo) excluded in v1
        "com.instagram.android",
        "com.instagram.lite",
        "com.instagram.barcelona",
        "com.facebook.katana",
        "com.facebook.lite",
        // Other Social Platforms (Snapchat Spotlight, X, Reddit)
        "com.snapchat.android",
        "com.twitter.android",
        "com.reddit.frontpage"
    )

    // Apps where the short-video feed IS the main home screen (BACK would exit the app or do nothing)
    private val homeFirstShortVideoPackages = setOf(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.aweme.lite"
    )

    private val ignoredSystemPackages = setOf(
        "com.android.systemui",
        "com.samsung.android.honeyboard",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.app.cocktailbarservice"
    )

    // handle system lifecycle
    private val serviceLifecycle = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = serviceLifecycle

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    private lateinit var overlayWindowManager: WindowManager
    private var reelsDetector: ReelsDetectorV2? = null
    private var monitorEngine: ReelsMonitorEngine? = null
    private var counterView: ReelsCounterOverlayView? = null
    private var counterLayoutParams: WindowManager.LayoutParams? = null
    private var overlayYOffsetPx: Int = -1
    private var blockOverlayView: ComposeView? = null
    private var blockOverlayParams: WindowManager.LayoutParams? = null
    private var isBlockOverlayVisible by mutableStateOf(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val counterHideFallbackRunnable = Runnable {
        if (!isOverlayVisible && counterView != null) {
            logd(REELS_LOG_TAG) { "[OVERLAY] hide fallback triggered -> removing counter view" }
            removeCounterViewImmediately()
        }
    }

    private val reelsViewed: Int
        get() = ReelsQuotaManager.viewed.value
    private var isOverlayVisible = false
    private val reelsLimit: Int
        get() = ReelsQuotaManager.limit.value
    private var lastBlockActionElapsedMs = 0L
    private var activeReelsPkg: String? = null
    private var activeReelsStartElapsedMs = 0L

    private fun flushActiveReelsWatchTime(clearPkg: Boolean = true) {
        val pkg = activeReelsPkg
        val start = activeReelsStartElapsedMs
        val now = SystemClock.elapsedRealtime()
        if (clearPkg) {
            activeReelsPkg = null
            activeReelsStartElapsedMs = 0L
        } else if (pkg != null) {
            activeReelsStartElapsedMs = now
        }
        if (pkg != null && start > 0L) {
            val elapsedSeconds = ((now - start) / 1000L).toInt().coerceIn(0, 3600)
            if (elapsedSeconds >= 1) {
                ReelsHistoryStore.recordWatchSeconds(
                    dateKey = ReelsHistoryStore.todayKey(),
                    pkg = pkg,
                    seconds = elapsedSeconds,
                    totalLimitToday = reelsLimit
                )
            }
        }
    }

    // Receives date/time changes and screen state so quota automatically resets across midnight
    private val timeAndScreenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    flushActiveReelsWatchTime(clearPkg = true)
                    blockOverlayView?.visibility = View.GONE
                    counterView?.visibility = View.GONE
                }
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_SCREEN_ON -> {
                    blockOverlayView?.visibility = View.VISIBLE
                    counterView?.visibility = View.VISIBLE
                    val dayReset = ReelsQuotaManager.syncFromPrefs()
                    if (dayReset && isBlockOverlayVisible && reelsViewed <= reelsLimit) {
                        hideBlockOverlay()
                    }
                }
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    logd(REELS_LOG_TAG) { "[RECEIVER] date/time changed (${intent.action}) -> syncing quota" }
                    val dayReset = ReelsQuotaManager.syncFromPrefs()
                    if (dayReset && isBlockOverlayVisible && reelsViewed <= reelsLimit) {
                        hideBlockOverlay()
                    }
                }
            }
        }
    }

    // Main thread view of the foreground package, used to drop stale show results from the worker
    private var foregroundPackage: String? = null

    private val engineListener = object : ReelsMonitorEngine.Listener {
        override fun onReelsVisible(pkg: String, countedNewReel: Boolean, signature: String) {
            val foreground = foregroundPackage
            val stillForeground = foreground == null || foreground == pkg

            // Always ensure day rollover has taken effect before checking quota or counting
            val dayReset = ReelsQuotaManager.syncFromPrefs()
            if (dayReset && isBlockOverlayVisible && reelsViewed <= reelsLimit) {
                hideBlockOverlay()
            }

            if (countedNewReel) {
                val newCount = ReelsQuotaStore.recordReelViewed(pkg)
                ReelsQuotaManager.updateViewed(newCount)
                logd(REELS_LOG_TAG) { "[S6] COUNT: pkg=$pkg viewed=$reelsViewed limit=$reelsLimit signature='$signature'" }
            }
            if (!stillForeground) {
                logd(REELS_LOG_TAG) { "[S5] SKIP_SHOW: stale result pkg=$pkg foreground=$foreground" }
                return
            }

            if (reelsViewed > reelsLimit) {
                flushActiveReelsWatchTime(clearPkg = true)
                logd(REELS_LOG_TAG) { "[S6] LIMIT_REACHED: viewed=$reelsViewed limit=$reelsLimit -> blocking $pkg" }
                blockShortVideo(pkg)
            } else {
                val now = SystemClock.elapsedRealtime()
                when {
                    activeReelsPkg != pkg -> {
                        flushActiveReelsWatchTime(clearPkg = true)
                        activeReelsPkg = pkg
                        activeReelsStartElapsedMs = now
                    }
                    activeReelsStartElapsedMs > 0L && (now - activeReelsStartElapsedMs) >= 15_000L -> {
                        flushActiveReelsWatchTime(clearPkg = false)
                    }
                    activeReelsStartElapsedMs == 0L -> {
                        activeReelsStartElapsedMs = now
                    }
                }
                showCounter(animateBounce = countedNewReel)
            }
        }

        override fun onReelsHidden(pkg: String) {
            flushActiveReelsWatchTime(clearPkg = true)
            logd(REELS_LOG_TAG) { "[S4] HIDE: not_in_reels pkg=$pkg" }
            hideCounter()
        }
    }

    override fun onCreate() {
        super.onCreate()
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onCreate: preparing Compose owners" }
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        serviceLifecycle.currentState = Lifecycle.State.CREATED
        ReelsQuotaManager.syncFromPrefs()
        ContextCompat.registerReceiver(
            this,
            timeAndScreenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onCreate: state=${serviceLifecycle.currentState}" }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceLifecycle.currentState = Lifecycle.State.RESUMED
        overlayWindowManager = getSystemService(WindowManager::class.java)
        ReelsQuotaManager.syncFromPrefs()

        val metrics = resources.displayMetrics
        val detector = ReelsDetectorV2(
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels
        )
        reelsDetector = detector
        val audioManager = getSystemService(AudioManager::class.java)

        monitorEngine?.stop()
        monitorEngine = ReelsMonitorEngine(
            detector = detector,
            policy = ReelsCountPolicy(),
            rootProvider = { rootInActiveWindow },
            musicActiveProvider = { audioManager?.isMusicActive == true },
            listener = engineListener
        ).also { it.start() }

        logd(REELS_LOG_TAG) {
            "[LIFECYCLE] connected: detector ready, screen=${metrics.widthPixels}x${metrics.heightPixels}"
        }
        logd("FocusAccessibilityService connected")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (w, h) = currentScreenSize()
        reelsDetector?.updateScreenSize(w, h)
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onConfigurationChanged: screen=${w}x${h}" }
    }

    private fun currentScreenSize(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ::overlayWindowManager.isInitialized) {
            val bounds = runCatching { overlayWindowManager.currentWindowMetrics.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val metrics = resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.isPassword) return

        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            return
        }

        val pkg = event.packageName?.toString() ?: return

        // Ignore transient system UI (status bar, volume panel, keyboards) and our own overlay/app
        if (pkg == packageName || isIgnoredSystemPackage(pkg)) {
            return
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            WindowPackageMonitor.update(pkg)
            foregroundPackage = pkg
            val dayReset = ReelsQuotaManager.syncFromPrefs()
            if (dayReset && isBlockOverlayVisible && reelsViewed <= reelsLimit) {
                hideBlockOverlay()
            }
        }

        if (!isSupportedApp(pkg)) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                logd(REELS_LOG_TAG) { "[S2] LEAVE_SUPPORTED_APP: switched to pkg=$pkg -> hiding counter" }
                flushActiveReelsWatchTime(clearPkg = true)
                hideCounter()
                monitorEngine?.onLeftSupportedApps()
            }
            return
        }

        // Keep foregroundPackage synced when actively receiving events from a supported app
        if (foregroundPackage != pkg) {
            foregroundPackage = pkg
            WindowPackageMonitor.update(pkg)
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && counterView != null) {
            // Video progress thay doi lien tuc every second nen return de optimize
            val eventClass = event.className?.toString().orEmpty()
            if (eventClass.contains("SeekBar") || eventClass.contains("ProgressBar")) {
                return
            }
        }

        monitorEngine?.submit(event)
    }

    private fun showCounter(animateBounce: Boolean = false) {
        if (getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) return
        mainHandler.removeCallbacks(counterHideFallbackRunnable)
        isOverlayVisible = true
        val existing = counterView
        if (existing != null) {
            existing.updateState(viewed = reelsViewed, limit = reelsLimit, animateBounce = animateBounce)
            existing.show()
            return
        }
        logd(REELS_LOG_TAG) { "[OVERLAY] creating ReelsCounterOverlayView, viewed=$reelsViewed limit=$reelsLimit" }

        val screenHeight = resources.displayMetrics.heightPixels
        if (overlayYOffsetPx < 0) {
            // Default position: ~65% of screen height along the right edge
            overlayYOffsetPx = (screenHeight * 0.65f).roundToInt()
        }

        val view = ReelsCounterOverlayView(
            context = this,
            onDragVertical = { deltaY ->
                updateOverlayVerticalPosition(deltaY)
            },
            onExitFinished = {
                if (!isOverlayVisible) {
                    removeCounterViewImmediately()
                }
            }
        ).apply {
            updateState(viewed = reelsViewed, limit = reelsLimit, animateBounce = animateBounce)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 0
            y = overlayYOffsetPx
        }

        runCatching {
            overlayWindowManager.addView(view, params)
            counterView = view
            counterLayoutParams = params
            view.show()
            logd(REELS_LOG_TAG) { "[OVERLAY] attached: x=${params.x} y=${params.y}" }
        }.onFailure { e ->
            loge(REELS_LOG_TAG, e) { "[OVERLAY] failed to attach overlay" }
        }
    }

    private fun updateOverlayVerticalPosition(deltaY: Float) {
        val view = counterView ?: return
        val params = counterLayoutParams ?: return
        val screenHeight = resources.displayMetrics.heightPixels
        val minY = (screenHeight * 0.1f).roundToInt()
        val maxY = (screenHeight * 0.9f).roundToInt()
        val newY = (params.y + deltaY.roundToInt()).coerceIn(minY, maxY)
        if (newY == params.y) return
        params.y = newY
        overlayYOffsetPx = newY
        runCatching {
            overlayWindowManager.updateViewLayout(view, params)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun blockShortVideo(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockActionElapsedMs < BLOCK_ACTION_COOLDOWN_MS) {
            return
        }
        lastBlockActionElapsedMs = now

        isOverlayVisible = false
        removeCounterViewImmediately()

        if (pkg in homeFirstShortVideoPackages) {
            logd(REELS_LOG_TAG) { "[BLOCK] requesting HOME for pkg=$pkg" }
            performGlobalAction(GLOBAL_ACTION_HOME)
        } else {
            logd(REELS_LOG_TAG) { "[BLOCK] requesting BACK for pkg=$pkg" }
            performGlobalAction(GLOBAL_ACTION_BACK)
        }

        // show block content
        mainHandler.postDelayed({
            showBlockOverlay()
        }, 240L)
    }

    private fun showBlockOverlay() {
        isBlockOverlayVisible = true
        if (blockOverlayView != null) {
            return
        }
        logd(REELS_LOG_TAG) { "[BLOCK_OVERLAY] showing pause overlay viewed=$reelsViewed limit=$reelsLimit" }
        // Live OS blur of the screen behind (API 31+, when the device has it enabled). Nothing is captured.
        val osBlurAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            overlayWindowManager.isCrossWindowBlurEnabled
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FocusAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@FocusAccessibilityService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                val currentLimit by ReelsQuotaManager.limit.collectAsState()
                val currentViewed by ReelsQuotaManager.viewed.collectAsState()
                NullWaveBrandTheme {
                    ReelsBlockOverlay(
                        isVisible = isBlockOverlayVisible,
                        viewed = currentViewed,
                        limit = currentLimit,
                        onNegotiateQuota = {
                            openAppForQuotaNegotiation()
                        },
                        onDismiss = {
                            hideBlockOverlay()
                        },
                        onExitFinished = {
                            if (!isBlockOverlayVisible) {
                                removeBlockOverlayImmediately()
                            }
                        },
                        outsideDim = BLOCK_OVERLAY_DIM,
                        // Without blur the sharp content behind needs a denser card to keep text readable
                        cardAlpha = if (osBlurAvailable) BLOCK_CARD_ALPHA_BLURRED else BLOCK_CARD_ALPHA_SHARP,
                        onProgressChanged = { progress ->
                            if (osBlurAvailable) updateBlockOverlayBlur(progress)
                        }
                    )
                }
            }
        }
        if (getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) {
            view.visibility = View.GONE
        }

        val useOsBlur = osBlurAvailable
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (useOsBlur) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (useOsBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Starts at 0 and follows the enter/exit animation via updateBlockOverlayBlur()
                blurBehindRadius = 0
            }
        }
        blockOverlayParams = params

        runCatching {
            overlayWindowManager.addView(view, params)
            blockOverlayView = view
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                view.post {
                    if (view.isAttachedToWindow) {
                        runCatching { view.viewTreeObserver.registerFrameCommitCallback {} }
                        view.invalidate()
                    }
                }
            }
        }.onFailure { e ->
            loge(REELS_LOG_TAG, e) { "[BLOCK_OVERLAY] failed to attach block overlay" }
        }
    }

    private fun updateBlockOverlayBlur(progress: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val view = blockOverlayView ?: return
        val params = blockOverlayParams ?: return
        val radius = (dp(BLOCK_OVERLAY_BLUR_DP) * progress.coerceIn(0f, 1f)).roundToInt()
        if (radius == params.blurBehindRadius) return
        params.blurBehindRadius = radius
        runCatching { overlayWindowManager.updateViewLayout(view, params) }
    }

    private fun hideBlockOverlay() {
        if (blockOverlayView == null) return
        isBlockOverlayVisible = false
    }

    private fun removeBlockOverlayImmediately() {
        val view = blockOverlayView ?: return
        blockOverlayView = null
        blockOverlayParams = null
        isBlockOverlayVisible = false

        runCatching {
            overlayWindowManager.removeView(view)
        }.onFailure { e ->
            logw(REELS_LOG_TAG, e) { "[BLOCK_OVERLAY] removeView warning" }
        }
        runCatching {
            view.disposeComposition()
        }
        logd(REELS_LOG_TAG) { "[BLOCK_OVERLAY] removed and composition disposed" }
    }

    private fun openAppForQuotaNegotiation() {
        removeBlockOverlayImmediately()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(ReelsQuotaManager.EXTRA_NEGOTIATE_QUOTA, true)
        }
        runCatching {
            startActivity(intent)
        }.onFailure { e ->
            loge(REELS_LOG_TAG, e) { "[BLOCK_OVERLAY] failed to launch MainActivity" }
        }
    }

    private fun isSupportedApp(pkg: String): Boolean {
        return pkg in supportedPackages
    }

    private fun isIgnoredSystemPackage(pkg: String): Boolean {
        return pkg in ignoredSystemPackages || pkg.contains("inputmethod") || pkg.contains("keyboard")
    }

    override fun onInterrupt() {
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onInterrupt" }
    }

    private fun hideCounter() {
        val view = counterView ?: return
        if (!isOverlayVisible) return
        isOverlayVisible = false
        view.hide()
        mainHandler.removeCallbacks(counterHideFallbackRunnable)
        mainHandler.postDelayed(counterHideFallbackRunnable, 360L)
    }

    private fun removeCounterViewImmediately() {
        mainHandler.removeCallbacks(counterHideFallbackRunnable)
        val view = counterView ?: return
        counterView = null
        counterLayoutParams = null

        view.cleanup()
        runCatching {
            overlayWindowManager.removeView(view)
        }.onFailure { e ->
            logw(REELS_LOG_TAG, e) { "[OVERLAY] removeView warning" }
        }
        logd(REELS_LOG_TAG) { "[OVERLAY] removed counter view" }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onUnbind" }
        flushActiveReelsWatchTime(clearPkg = true)
        mainHandler.removeCallbacksAndMessages(null)
        monitorEngine?.stop()
        monitorEngine = null
        removeCounterViewImmediately()
        removeBlockOverlayImmediately()
        serviceLifecycle.currentState = Lifecycle.State.CREATED
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        logd(REELS_LOG_TAG) { "[LIFECYCLE] onDestroy" }
        flushActiveReelsWatchTime(clearPkg = true)
        runCatching { unregisterReceiver(timeAndScreenReceiver) }
        mainHandler.removeCallbacksAndMessages(null)
        monitorEngine?.stop()
        monitorEngine = null
        removeCounterViewImmediately()
        removeBlockOverlayImmediately()
        serviceLifecycle.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }
}
