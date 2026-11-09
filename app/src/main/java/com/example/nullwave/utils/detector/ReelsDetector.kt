package com.example.nullwave.utils.detector

import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.abs

private const val REELS_LOG_TAG = "ReelsDebug"

data class ReelDetectionResult(
    val isReelsDetected: Boolean,
    val videoSignature: String,
    val isSubPanelOpen: Boolean
)

class ReelsDetector(
    @Volatile private var screenWidth: Int,
    @Volatile private var screenHeight: Int,
    private val audioManager: AudioManager
) {

    fun updateScreenSize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            screenWidth = width
            screenHeight = height
        }
    }

    fun inspectWindow(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo
    ): ReelDetectionResult {
        val eventType = event.eventType
        Log.d(
            REELS_LOG_TAG,
            "[D1] START pkg=${event.packageName} type=${AccessibilityEvent.eventTypeToString(eventType)} time=${event.eventTime} window=${event.windowId}"
        )

        val sourceNode = event.source
        var pagerNode: AccessibilityNodeInfo? = null
        var shouldRecyclePager = false

        try {
            if (sourceNode != null) {
                Log.d(
                    REELS_LOG_TAG,
                    "[D1] SOURCE class=${sourceNode.className} id=${sourceNode.viewIdResourceName} children=${sourceNode.childCount} visible=${sourceNode.isVisibleToUser}"
                )

                if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && isHorizontalSwipe(event)) {
                    Log.d(REELS_LOG_TAG, "[D1] STOP: horizontal_swipe_ignored")
                    return ReelDetectionResult(isReelsDetected = false, videoSignature = "", isSubPanelOpen = false)
                }

                if (isCheckVerticalPager(sourceNode)) {
                    pagerNode = sourceNode
                } else if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    Log.d(REELS_LOG_TAG, "[D2] STOP: scrolled_node_not_vertical_pager class=${sourceNode.className} id=${sourceNode.viewIdResourceName}")
                    return ReelDetectionResult(isReelsDetected = false, videoSignature = "", isSubPanelOpen = false)
                }
            } else {
                if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    Log.d(REELS_LOG_TAG, "[D1] STOP: scroll_event_with_null_source_ignored")
                    return ReelDetectionResult(isReelsDetected = true, videoSignature = "", isSubPanelOpen = true)
                }
                Log.d(REELS_LOG_TAG, "[D1] SOURCE: event.source=null, searching rootNode for vertical pager")
            }

            if (pagerNode == null) {
                pagerNode = findVerticalPager(rootNode)
                shouldRecyclePager = true
            }

            val activePager = pagerNode
            if (activePager == null) {
                Log.d(REELS_LOG_TAG, "[D2] STOP: no_vertical_pager_found")
                return ReelDetectionResult(isReelsDetected = false, videoSignature = "", isSubPanelOpen = false)
            }
            Log.d(REELS_LOG_TAG, "[D2] PASS: vertical_pager class=${activePager.className} id=${activePager.viewIdResourceName}")

            if (hasSubPanelOverlayOnPager(rootNode, activePager)) {
                Log.d(REELS_LOG_TAG, "[D3] STOP: sub_panel_overlay_detected")
                return ReelDetectionResult(isReelsDetected = true, videoSignature = "", isSubPanelOpen = true)
            }
            Log.d(REELS_LOG_TAG, "[D3] PASS: no_panel_match")

            val musicActive = audioManager.isMusicActive
            val hasVideoOrAudio = musicActive || containsVideoSurface(activePager) || containsVideoSurface(rootNode)
            Log.d(
                REELS_LOG_TAG,
                "[D4] MEDIA musicActive=$musicActive hasVideoOrAudio=$hasVideoOrAudio"
            )
            if (!hasVideoOrAudio) {
                Log.d(REELS_LOG_TAG, "[D4] STOP: no_audio_or_video_surface")
                return ReelDetectionResult(isReelsDetected = false, videoSignature = "", isSubPanelOpen = false)
            }

            val signature = extractStableVideoSignature(event, activePager)
            Log.d(REELS_LOG_TAG, "[D5] RESULT signature='$signature' detected=${signature.isNotBlank()} panel=false")

            return ReelDetectionResult(
                isReelsDetected = signature.isNotBlank(),
                videoSignature = signature,
                isSubPanelOpen = false
            )
        } finally {
            if (shouldRecyclePager && pagerNode != null && pagerNode !== sourceNode) {
                @Suppress("DEPRECATION")
                pagerNode.recycle()
            }
            if (sourceNode != null) {
                @Suppress("DEPRECATION")
                sourceNode.recycle()
            }
        }
    }

    private fun findVerticalPager(rootNode: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (isCheckVerticalPager(rootNode)) {
            return AccessibilityNodeInfo.obtain(rootNode)
        }
        for (i in 0 until rootNode.childCount) {
            val child = rootNode.getChild(i) ?: continue
            if (isCheckVerticalPager(child)) {
                return child
            }
            val nested = findVerticalPager(child)
            @Suppress("DEPRECATION")
            child.recycle()
            if (nested != null) return nested
        }
        return null
    }

    private fun extractStableVideoSignature(
        event: AccessibilityEvent,
        scrolledNode: AccessibilityNodeInfo
    ): String {
        var visibleChild: AccessibilityNodeInfo? = null
        try {
            for (i in 0 until scrolledNode.childCount) {
                val child = scrolledNode.getChild(i) ?: continue
                val childRect = Rect()
                child.getBoundsInScreen(childRect)
                val mostlyVisible = child.isVisibleToUser && childRect.height() >= screenHeight * 0.5f
                if (mostlyVisible && visibleChild == null) {
                    visibleChild = child
                } else {
                    @Suppress("DEPRECATION")
                    child.recycle()
                }
            }

            val rowIndex = visibleChild?.collectionItemInfo?.rowIndex
            if (rowIndex != null && rowIndex >= 0) {
                Log.d(
                    REELS_LOG_TAG,
                    "[D5] SIGNATURE via rowIndex=$rowIndex childClass=${visibleChild?.className} childId=${visibleChild?.viewIdResourceName}"
                )
                return "row:$rowIndex"
            }

            // Fallback 1: extract stable text / content description from visible child or pager
            val textTarget = visibleChild ?: scrolledNode
            val snippets = mutableListOf<String>()
            collectSignatureTexts(textTarget, snippets, maxItems = 3)
            if (snippets.isNotEmpty()) {
                val combined = snippets.joinToString("|")
                Log.d(REELS_LOG_TAG, "[D5] SIGNATURE via text='$combined'")
                return "txt:$combined"
            }

            // Fallback 2: use scroll event indices if available
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                val fromIdx = event.fromIndex
                val toIdx = event.toIndex
                val itemCnt = event.itemCount
                if (fromIdx >= 0 || toIdx >= 0) {
                    val idxSig = "idx:$fromIdx:$toIdx:$itemCnt"
                    Log.d(REELS_LOG_TAG, "[D5] SIGNATURE via eventIndex='$idxSig'")
                    return idxSig
                }
            }

            // Fallback 3: child viewId + bounds center if video surface is active
            if (visibleChild != null) {
                val fallbackSig = "node:${visibleChild.className}:${visibleChild.viewIdResourceName}:${visibleChild.childCount}"
                Log.d(REELS_LOG_TAG, "[D5] SIGNATURE via fallbackNode='$fallbackSig'")
                return fallbackSig
            }

            Log.d(REELS_LOG_TAG, "[D5] STOP: could_not_extract_signature")
            return ""
        } finally {
            if (visibleChild != null) {
                @Suppress("DEPRECATION")
                visibleChild.recycle()
            }
        }
    }

    private fun collectSignatureTexts(
        node: AccessibilityNodeInfo,
        out: MutableList<String>,
        maxItems: Int
    ) {
        if (out.size >= maxItems) return
        val nodeId = node.viewIdResourceName?.lowercase().orEmpty()
        if (isCaptionOrDescriptionNodeId(nodeId)) {
            return
        }

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val rawCandidate = if (text.length >= 2) text else if (desc.length >= 2) desc else ""
        val candidate = normalizeSignatureCandidate(rawCandidate)

        if (candidate.length >= 2 && !isVolatileCounterOrActionLabel(candidate) && candidate !in out) {
            out.add(candidate.take(40))
            if (out.size >= maxItems) return
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            val child = node.getChild(i) ?: continue
            val childId = child.viewIdResourceName?.lowercase().orEmpty()
            // whose visible text changes when the user expands, scrolls, or translates the caption.
            if (child.isVisibleToUser && !isCaptionOrDescriptionNodeId(childId)) {
                collectSignatureTexts(child, out, maxItems)
            }
            @Suppress("DEPRECATION")
            child.recycle()
        }
    }

    private fun isCaptionOrDescriptionNodeId(viewId: String): Boolean {
        return viewId.endsWith(":id/desc") ||
            viewId.endsWith(":id/u6y") ||
            viewId.contains("caption") ||
            viewId.contains("comment")
    }

    private fun normalizeSignatureCandidate(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.endsWith(" profile", ignoreCase = true)) {
            cleaned = cleaned.dropLast(" profile".length).trim()
        }
        return cleaned
    }

    private fun isVolatileCounterOrActionLabel(value: String): Boolean {
        val compact = value.replace(" ", "")
        if (compact.matches(Regex("^[0-9.,]+[KMBkmb]?$"))) return true
        if (compact.matches(Regex("^[0-9]{1,2}:[0-9]{2}(/[0-9]{1,2}:[0-9]{2})?$"))) return true
        if (compact.matches(Regex("^@[0-9]+$"))) return true

        val lower = value.lowercase()
        // Ignore relative timestamps ("20 hrs ago", "3d ago", "2 giờ trước")
        if (lower.endsWith(" ago") || lower.endsWith(" trước")) return true

        // Ignore UI action buttons, navigation tabs, and expandable caption toggles
        if (lower == "follow" ||
            lower == "following" ||
            lower == "search" ||
            lower == "home" ||
            lower == "shop" ||
            lower == "friends" ||
            lower == "inbox" ||
            lower == "profile" ||
            lower == "more" ||
            lower == "less" ||
            lower == "xem thêm" ||
            lower == "ẩn bớt" ||
            lower == "see translation" ||
            lower == "see original" ||
            lower.startsWith("follow ") ||
            lower.startsWith("like video") ||
            lower.startsWith("read or add comments") ||
            lower.startsWith("share video") ||
            lower.startsWith("add to favorites")
        ) {
            return true
        }
        return false
    }

    /**
     * Checks if a bottom sheet / sub-panel (such as comments or share sheet) is open on top of the pager.
     * Excludes ancestors of [mainPager] (such as outer horizontal ViewPagers in TikTok/Instagram),
     * full-screen containers, and inline video caption containers (such as TikTok's u6y).
     */
    private fun hasSubPanelOverlayOnPager(
        rootNode: AccessibilityNodeInfo,
        mainPager: AccessibilityNodeInfo
    ): Boolean {
        fun containsTarget(current: AccessibilityNodeInfo, target: AccessibilityNodeInfo): Boolean {
            if (current == target) return true
            for (i in 0 until current.childCount) {
                val child = current.getChild(i) ?: continue
                val found = containsTarget(child, target)
                @Suppress("DEPRECATION")
                child.recycle()
                if (found) return true
            }
            return false
        }

        fun searchSubPanel(current: AccessibilityNodeInfo): Boolean {
            if (current == mainPager) return false

            val currentId = current.viewIdResourceName?.lowercase().orEmpty()
            if (isCaptionOrDescriptionNodeId(currentId)) {
                return false
            }

            if (current.isScrollable && current.isVisibleToUser) {
                val rect = Rect()
                current.getBoundsInScreen(rect)
                val isBottomSheetOverlay =
                    rect.height() >= screenHeight * 0.20f &&
                        rect.height() <= screenHeight * 0.85f &&
                        rect.width() >= screenWidth * 0.5f &&
                        rect.bottom >= screenHeight * 0.90f

                if (isBottomSheetOverlay && !containsTarget(current, mainPager)) {
                    Log.d(
                        REELS_LOG_TAG,
                        "[D3] PANEL_CANDIDATE class=${current.className} id=${current.viewIdResourceName} bounds=$rect"
                    )
                    return true
                }
            }

            for (i in 0 until current.childCount) {
                val child = current.getChild(i) ?: continue
                val found = searchSubPanel(child)
                @Suppress("DEPRECATION")
                child.recycle()
                if (found) return true
            }
            return false
        }

        return searchSubPanel(rootNode)
    }

    private fun isHorizontalSwipe(event: AccessibilityEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (abs(event.scrollDeltaX) > abs(event.scrollDeltaY) && event.scrollDeltaX != 0) {
                return true
            }
        }
        if (event.maxScrollX > 0 && event.maxScrollY <= 0) {
            return true
        }
        return false
    }

    private fun isCheckVerticalPager(node: AccessibilityNodeInfo): Boolean {
        if (!node.isScrollable || !node.isVisibleToUser) {
            return false
        }

        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        if (isCaptionOrDescriptionNodeId(viewId)) {
            return false
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)

        // A true short-video vertical pager starts at the top of the screen (rect.top <= 8% of screenHeight)
        // and spans almost the full screen height (>= 82%), unlike expanded caption overlays (e.g. top=213, height=79%).
        val isFullScreen =
            rect.top <= screenHeight * 0.08f &&
                rect.width() >= screenWidth * 0.85f &&
                rect.height() >= screenHeight * 0.82f
        if (!isFullScreen) {
            return false
        }

        val actions = node.actionList
        val canScrollVertical = actions.any {
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id ||
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id ||
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD.id ||
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD.id
        }
        val canScrollHorizontalOnly = actions.any {
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.id ||
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id
        } && actions.none {
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id ||
                it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id
        }

        if (canScrollHorizontalOnly || !canScrollVertical) {
            return false
        }

        var fullScreenChildCount = 0
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (child.isVisibleToUser) {
                val childRect = Rect()
                child.getBoundsInScreen(childRect)
                if (childRect.height() >= screenHeight * 0.72f && childRect.width() >= screenWidth * 0.80f) {
                    fullScreenChildCount++
                }
            }
            @Suppress("DEPRECATION")
            child.recycle()
        }

        Log.d(
            REELS_LOG_TAG,
            "[D2] PAGER_CHECK class=${node.className} id=${node.viewIdResourceName} bounds=$rect fullScreenChildren=$fullScreenChildCount"
        )
        return fullScreenChildCount in 1..3
    }

    private fun containsVideoSurface(node: AccessibilityNodeInfo): Boolean {
        val cls = node.className?.toString().orEmpty()
        if (cls.contains("SurfaceView") || cls.contains("TextureView") || cls.contains("PlayerView") || cls.contains("VideoView")) {
            Log.d(REELS_LOG_TAG, "[D4] VIDEO_SURFACE class=$cls id=${node.viewIdResourceName}")
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = containsVideoSurface(child)
            @Suppress("DEPRECATION")
            child.recycle()
            if (found) return true
        }
        return false
    }
}
