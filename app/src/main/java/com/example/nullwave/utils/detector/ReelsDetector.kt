package com.example.nullwave.utils.detector

import android.graphics.Rect
import android.media.AudioManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

data class ReelDetectionResult(
    val isReelsDetected: Boolean,
    val videoSignature: String,
    val isSubPanelOpen: Boolean
)

class ReelsDetector(
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val audioManager: AudioManager
){

    fun inspectWindow(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo
    ): ReelDetectionResult {
        val scrolledNode = event.source ?: return ReelDetectionResult(false,"",false)
        if(!isCheckVerticalPager(scrolledNode)) return ReelDetectionResult(false,"",true)

//        if(isHorizontalSwipe(event, scrolledNode)){
//            scrolledNode.recycle()
//            return ReelDetectionResult(false,"",false)
//        }

        if(hasAnyOverlayOnTopOfPager(rootNode, scrolledNode)){
            scrolledNode.recycle()
            return ReelDetectionResult(true,"",true)
        }

        val hasVideoOrAudio = audioManager.isMusicActive || containsVideoSurface(scrolledNode)
        if(!hasVideoOrAudio){
            scrolledNode.recycle()
            return ReelDetectionResult(false,"",false)
        }

        val signature = extractStableVideoSignature(scrolledNode)
        scrolledNode.recycle()

        return ReelDetectionResult(
            isReelsDetected = signature.isNotBlank(),
            videoSignature = signature,
            isSubPanelOpen = false
        )
    }

    private fun extractStableVideoSignature(scrolledNode: AccessibilityNodeInfo): String {
        val childRowIndex = (0 until scrolledNode.childCount)
            .mapNotNull { scrolledNode.getChild(it) }
            .firstOrNull { it.isVisibleToUser }
            ?.collectionItemInfo?.rowIndex

        return childRowIndex.toString()
    }

    private fun hasAnyOverlayOnTopOfPager(
        rootNode: AccessibilityNodeInfo,
        mainPager: AccessibilityNodeInfo
    ): Boolean {
        fun searchOtherScrollable(current: AccessibilityNodeInfo): Boolean {
            if (current != mainPager && current.isScrollable && current.isVisibleToUser) {
                val rect = Rect()
                current.getBoundsInScreen(rect)
                if (rect.height() > screenHeight * 0.15f && rect.width() > screenWidth * 0.5f) {
                    return true
                }
            }
            for (i in 0 until current.childCount) {
                val child = current.getChild(i) ?: continue
                val found = searchOtherScrollable(child)
                child.recycle()
                if (found) return true
            }
            return false
        }
        return searchOtherScrollable(rootNode)
    }

    private fun isHorizontalSwipe(
        event: AccessibilityEvent,
        scrolledNode: AccessibilityNodeInfo
    ): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            if ( kotlin.math.abs(event.scrollDeltaX) > kotlin.math.abs(event.scrollDeltaY) && event.scrollDeltaX != 0) {
                return true
            }
        }
        // Nếu maxScrollX lớn hơn chiều rộng màn hình trong khi maxScrollY == 0 -> Cuộn ngang
        if (event.maxScrollX > 0 && event.maxScrollY <= 0) {
            return true
        }
        return false
    }


    private fun isCheckVerticalPager(node: AccessibilityNodeInfo): Boolean {
        if (!node.isScrollable) return false

        val rect = Rect()
        node.getBoundsInScreen(rect)

        val isFullScreen = rect.width() >=screenWidth*0.8f && rect.height()>=0.7f*screenHeight
        if (!isFullScreen) return false

        val actions = node.actionList
        val canScrollVertical = actions.any{
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id ||
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id
        }
        val canScrollHorizontal = actions.any{
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.id ||
            it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id
        }
        if (canScrollHorizontal && !canScrollVertical) return false

        // check every view in screen is full screen or not
        var fullScreenChildCount = 0
        for(i in 0 until node.childCount){
            val child = node.getChild(i)?: continue
            if (child.isVisibleToUser){
                val childRect = Rect()
                child.getBoundsInScreen(childRect)
                if (childRect.height() >= screenHeight * 0.7f) fullScreenChildCount++
            }
            child.recycle()
        }

        return fullScreenChildCount in 1..2

    }

    private fun containsVideoSurface(node: AccessibilityNodeInfo): Boolean {
        val cls = node.className?.toString() ?: ""
        if (cls.contains("SurfaceView") || cls.contains("TextureView") || cls.contains("PlayerView")) {
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = containsVideoSurface(child)
            child.recycle()
            if (found) return true
        }
        return false
    }
}