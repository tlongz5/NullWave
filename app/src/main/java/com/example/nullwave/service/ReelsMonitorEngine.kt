package com.example.nullwave.service

import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.nullwave.utils.detector.CountDecision
import com.example.nullwave.utils.detector.ReelsCountPolicy
import com.example.nullwave.utils.detector.ReelsDetectorV2
import com.example.nullwave.utils.detector.ScanTrigger
import com.example.nullwave.utils.logd
import com.example.nullwave.utils.loge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

private const val ENGINE_LOG_TAG = "ReelsDebug"
private const val SNAPCHAT_PACKAGE = "com.snapchat.android"

private const val CONTENT_ONLY_INTERVAL_ACTIVE_MS = 150L
private const val CONTENT_ONLY_INTERVAL_STABLE_MS = 1_000L

@Suppress("DEPRECATION")
class ReelsMonitorEngine(
    private val detector: ReelsDetectorV2,
    private val policy: ReelsCountPolicy,
    private val rootProvider: () -> AccessibilityNodeInfo?,
    private val musicActiveProvider: () -> Boolean,
    private val listener: Listener
) {

    interface Listener {
        fun onReelsVisible(pkg: String, countedNewReel: Boolean, signature: String)
        fun onReelsHidden(pkg: String)
    }

    private class PendingBatch(val pkg: String) {
        var hadWindowState = false
        var hadContent = false
        var scrollEvent: AccessibilityEvent? = null
    }

    private val lock = Any()
    private var pending: PendingBatch? = null

    private val wakeUp = Channel<Unit>(Channel.CONFLATED)
    private val leftSupportedApps = AtomicBoolean(false)

    // when service start, active scope + job, another thread to optimize time
    private var scope: CoroutineScope? = null
    private var workerJob: Job? = null

    fun start() {
        if (scope != null) return
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = newScope
        workerJob = newScope.launch { runWorker() }
        logd(ENGINE_LOG_TAG) { "[ENGINE] started" }
    }

    fun stop() {
        scope?.cancel()
        scope = null
        workerJob = null
        synchronized(lock) {
            pending?.scrollEvent?.recycle()
            pending = null
        }
        logd(ENGINE_LOG_TAG) { "[ENGINE] stopped" }
    }

    // send event to worker
    fun submit(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val type = event.eventType

        var scrollCopy: AccessibilityEvent? = null
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (pkg != SNAPCHAT_PACKAGE && isHorizontalScroll(event)) return
            scrollCopy = copyEvent(event) // keeps source id so the worker can resolve it later
        }

        synchronized(lock) {
            var batch = pending
            if (batch == null || batch.pkg != pkg) {
                batch?.scrollEvent?.recycle()
                batch = PendingBatch(pkg)
                pending = batch
            }
            when (type) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> batch.hadWindowState = true
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> batch.hadContent = true
            }
            if (scrollCopy != null) {
                batch.scrollEvent?.recycle()
                batch.scrollEvent = scrollCopy
            }
        }
        wakeUp.trySend(Unit)
    }

    fun onLeftSupportedApps() {
        leftSupportedApps.set(true)
        wakeUp.trySend(Unit)
    }

    // Worker
    private suspend fun runWorker() = withContext(Dispatchers.Default) {
        var nextTickAt: Long? = null
        var lastPkg: String? = null
        var lastScanAt = 0L
        var stable = false
        val retryPolicy = ScanRetryPolicy()

        while (isActive) {
            val now0 = SystemClock.elapsedRealtime()
            val tick = nextTickAt
            val signaled = when {
                tick == null -> { wakeUp.receive(); true }
                tick <= now0 -> false
                else -> withTimeoutOrNull(tick - now0) { wakeUp.receive(); true } ?: false
            }

            if (leftSupportedApps.getAndSet(false)) {
                policy.onLeftSupportedApps()
                nextTickAt = null
                lastPkg = null
                retryPolicy.reset()
            }

            var batch = takePending()
            if (batch != null && batch.scrollEvent == null && !batch.hadWindowState) {
                val interval = if (stable) CONTENT_ONLY_INTERVAL_STABLE_MS else CONTENT_ONLY_INTERVAL_ACTIVE_MS
                val since = SystemClock.elapsedRealtime() - lastScanAt
                if (since < interval) {
                    delay(interval - since)
                    batch = merge(batch, takePending())
                }
            }

            if (signaled && batch == null) continue

            val pkg = batch?.pkg ?: lastPkg
            if (pkg == null) {
                nextTickAt = null
                continue
            }
            if (batch != null) retryPolicy.reset()
            val trigger = when {
                batch == null -> ScanTrigger.TICK
                batch.hadWindowState -> ScanTrigger.WINDOW_STATE
                batch.scrollEvent != null -> ScanTrigger.SCROLL
                else -> ScanTrigger.CONTENT
            }

            lastPkg = pkg
            lastScanAt = SystemClock.elapsedRealtime()
            val decision = try {
                processScan(pkg, trigger, batch?.scrollEvent)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                loge(ENGINE_LOG_TAG, t) { "[ENGINE] scan failed" }
                null
            }
            nextTickAt = if (decision == null) {
                retryPolicy.nextRetryAt(SystemClock.elapsedRealtime())
            } else {
                retryPolicy.reset()
                decision.nextTickAtMs
            }
            stable = decision != null && decision.nextTickAtMs == null && !decision.countNewReel &&
                decision.reason == "same_signature"
        }
    }

    private suspend fun processScan(pkg: String, trigger: ScanTrigger, scrollEvent: AccessibilityEvent?): CountDecision? {
        var root: AccessibilityNodeInfo? = null
        var source: AccessibilityNodeInfo? = null
        try {
            val activeRoot = rootProvider()
            root = activeRoot
            if (activeRoot == null) {
                logd(ENGINE_LOG_TAG) { "[ENGINE] RETRY: active_root=null trigger=$trigger" }
                return null
            }
            val rootPkg = activeRoot.packageName?.toString()
            if (rootPkg != null && rootPkg != pkg) {
                logd(ENGINE_LOG_TAG) { "[ENGINE] STOP: package_mismatch event=$pkg root=$rootPkg trigger=$trigger" }
                return null
            }

            source = scrollEvent?.source
            val result = detector.scan(activeRoot, source, musicActiveProvider, pkg)
            val now = SystemClock.elapsedRealtime()
            val isSnapchatSwipe = pkg == SNAPCHAT_PACKAGE && result.isReelsDetected && !result.isSubPanelOpen
            if ((result.isPagerScroll || isSnapchatSwipe) && scrollEvent != null) {
                policy.onPagerSwipe(pkg, now)
            }
            val decision = policy.evaluate(pkg, result, trigger, now)
            logd(ENGINE_LOG_TAG) {
                "[ENGINE] pkg=$pkg trigger=$trigger decision=${decision.reason} count=${decision.countNewReel} " +
                    "nextTick=${decision.nextTickAtMs?.let { it - now }} scan=${result.elapsedMs}ms nodes=${result.nodeCount}"
            }
            dispatch(pkg, decision, result.videoSignature)
            return decision
        } finally {
            source?.let { runCatching { it.recycle() } }
            runCatching { root?.recycle() }
            scrollEvent?.recycle()
        }
    }

    private suspend fun dispatch(pkg: String, decision: CountDecision, signature: String) {
        if (!decision.showCounter && !decision.hideCounter) return
        withContext(Dispatchers.Main.immediate) {
            if (decision.hideCounter) {
                listener.onReelsHidden(pkg)
            } else {
                listener.onReelsVisible(pkg, decision.countNewReel, signature)
            }
        }
    }

    // Pending batch helpers
    private fun takePending(): PendingBatch? = synchronized(lock) {
        val batch = pending
        pending = null
        batch
    }

    private fun merge(older: PendingBatch, newer: PendingBatch?): PendingBatch {
        if (newer == null) return older
        if (newer.pkg != older.pkg) {
            older.scrollEvent?.recycle()
            return newer
        }
        newer.hadWindowState = newer.hadWindowState || older.hadWindowState
        newer.hadContent = newer.hadContent || older.hadContent
        if (newer.scrollEvent == null) {
            newer.scrollEvent = older.scrollEvent
        } else {
            older.scrollEvent?.recycle()
        }
        return newer
    }

    private fun isHorizontalScroll(event: AccessibilityEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (event.scrollDeltaX != 0 && abs(event.scrollDeltaX) > abs(event.scrollDeltaY)) return true
        }
        return event.maxScrollX > 0 && event.maxScrollY <= 0
    }

    private fun copyEvent(event: AccessibilityEvent): AccessibilityEvent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AccessibilityEvent(event)
        } else {
            AccessibilityEvent.obtain(event)
        }
    }
}
