package com.example.nullwave.utils.detector

import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.example.nullwave.utils.logd
import kotlin.math.abs

private const val V2_LOG_TAG = "ReelsDebug"

// so node va do sau cua cay toi da tren 1 man hinh, binh thuong man hinh cho short toi da chi co 2-300 node, do sau cua cay khoang 20-30
private const val MAX_SNAPSHOT_NODES = 1000
private const val MAX_SNAPSHOT_DEPTH = 60

// lay khoang 200 ki tu dau lam signature
private const val MAX_TEXT_LENGTH = 200

// che do dang o trong 1 page video , dang luot, hoac khong xac dinh
enum class SettleState { SETTLED, MOVING, UNKNOWN }


data class ReelsScanResult(
    val isReelsDetected: Boolean,
    val videoSignature: String,
    val isSubPanelOpen: Boolean,
    val settleState: SettleState,
    val isPagerScroll: Boolean,
    val isAd: Boolean,
    val reason: String,
    val nodeCount: Int,
    val elapsedMs: Long
)

class ReelsDetectorV2(
    @Volatile private var screenWidth: Int,
    @Volatile private var screenHeight: Int
) {

    fun updateScreenSize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            screenWidth = width
            screenHeight = height
        }
    }

    fun scan(
        root: AccessibilityNodeInfo,
        scrollSource: AccessibilityNodeInfo?,
        musicActive: () -> Boolean,
        pkg: String = root.packageName?.toString().orEmpty()
    ): ReelsScanResult {
        val startNs = SystemClock.elapsedRealtimeNanos()
        // tiktok, instagram, facebook, and snapchat rules
        val isTikTok = pkg in TIKTOK_PACKAGES
        val isInstagram = pkg in INSTAGRAM_PACKAGES
        val isFacebook = pkg in FACEBOOK_PACKAGES
        val isSnapchat = pkg == SNAPCHAT_PACKAGE
        val w = screenWidth.toFloat()
        val h = screenHeight.toFloat()
        fun elapsed() = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000

        if (w <= 0f || h <= 0f || w >= h) {
            return notReels("non_portrait_screen", 0, elapsed())
        }

        val nodes = takeSnapshot(root)
        val count = nodes.size

        if (count == 0) {
            return notReels("empty_snapshot", count, elapsed())
        }

        // detect for special app like youtube, instagram
        val anchorIdxs = ArrayList<Int>(4)
        var anchorMaxHeight = 0
        var knownPagerIdx = -1
        for (i in 0 until count) {
            val nd = nodes[i]
            if (nd.viewId in KNOWN_REELS_CONTAINER_IDS && nd.height >= h * 0.7f) {
                anchorIdxs.add(i)
                if (nd.height > anchorMaxHeight) anchorMaxHeight = nd.height
                if (nd.viewId in KNOWN_REELS_PAGER_IDS && knownPagerIdx == -1) knownPagerIdx = i
            }
        }

        // NOTEEEEEE lay text
        val actionItems = ArrayList<ActionItem>(16)
        var hasLargeVideo = false
        for (i in 0 until count) {
            val nd = nodes[i]
            if (!hasLargeVideo && isVideoSurfaceClass(nd.className) &&
                nd.width.toLong() * nd.height >= (w * h * 0.35f).toLong()
            ) {
                hasLargeVideo = true
            }
            val kind = actionKind(nd, w, h) ?: continue
            actionItems.add(ActionItem(i, kind.first, kind.second, nd.centerX, nd.centerY))
        }

        // check vertical page (or horizontal for snapchat)
        var pagerIdx = -1
        var pagerActionScore = -1
        for (i in 0 until count) {
            val nd = nodes[i]
            val eligibleScroll = if (isSnapchat) {
                nd.scrollable
            } else {
                nd.scrollable && nd.verticalScroll && !nd.horizontalOnly
            }
            if (!eligibleScroll) continue
            if (isCaptionLikeId(nd.viewIdLower)) continue
            val maxTop = if (isSnapchat) h * 0.25f else h * 0.18f
            if (nd.top > maxTop || nd.width < w * 0.85f || nd.height < h * 0.65f) continue

            var pages = 0
            var maxPageSpan = 0
            for (j in i + 1 until count) {
                val child = nodes[j]
                if (child.parent != i) continue
                if (isSnapchat) {
                    if (child.width >= w * 0.4f && child.height >= nd.height * 0.1f) {
                        pages++
                        val span = maxOf(child.width, child.height)
                        if (span > maxPageSpan) maxPageSpan = span
                    }
                } else {
                    if (child.width >= w * 0.8f && child.height >= nd.height * 0.1f) {
                        pages++
                        if (child.height > maxPageSpan) maxPageSpan = child.height
                    }
                }
            }
            if (isSnapchat && pages == 0) {
                for (j in i + 1 until count) {
                    val child = nodes[j]
                    val p = child.parent
                    if (p < 0 || nodes[p].parent != i) continue
                    if (child.width >= w * 0.4f && child.height >= nd.height * 0.1f) {
                        pages++
                        val span = maxOf(child.width, child.height)
                        if (span > maxPageSpan) maxPageSpan = span
                    }
                }
            }
            val validPages = if (isSnapchat) {
                pages in 1..8 && maxPageSpan >= w * 0.6f
            } else {
                pages in 1..2 && maxPageSpan >= nd.height * 0.6f
            }
            if (!validPages) continue

            val mask = subtreeMask(nodes, listOf(i))
            val score = actionItems.count { mask[it.index] }
            val better = pagerIdx == -1 ||
                score > pagerActionScore ||
                (score == pagerActionScore && nd.depth > nodes[pagerIdx].depth)
            if (better) {
                pagerIdx = i
                pagerActionScore = score
            }
        }
        if (pagerIdx == -1 && knownPagerIdx != -1) pagerIdx = knownPagerIdx
        val pager = if (pagerIdx >= 0) nodes[pagerIdx] else null

        // Pages & settle state
        val isHorizontalPager = pager != null && isSnapchat && (pager.horizontalOnly || !pager.verticalScroll)
        val pageIdxs = ArrayList<Int>(3)
        if (pager != null) {
            for (j in pagerIdx + 1 until count) {
                val child = nodes[j]
                if (child.parent == pagerIdx) {
                    val isCandidate = if (isHorizontalPager) {
                        child.width >= w * 0.4f && child.height >= pager.height * 0.4f
                    } else {
                        child.width >= w * 0.6f && child.height >= pager.height * 0.1f
                    }
                    if (isCandidate) pageIdxs.add(j)
                }
            }
            if (isSnapchat && pageIdxs.isEmpty()) {
                for (j in pagerIdx + 1 until count) {
                    val child = nodes[j]
                    val p = child.parent
                    if (p >= 0 && nodes[p].parent == pagerIdx) {
                        val isCandidate = if (isHorizontalPager) {
                            child.width >= w * 0.4f && child.height >= pager.height * 0.4f
                        } else {
                            child.width >= w * 0.6f && child.height >= pager.height * 0.1f
                        }
                        if (isCandidate) pageIdxs.add(j)
                    }
                }
            }
        }
        if (pageIdxs.isEmpty()) {
            for (i in 0 until count) {
                val nd = nodes[i]
                if (nd.viewId in KNOWN_REELS_PAGE_IDS && nd.height >= h * 0.1f) pageIdxs.add(i)
            }
        }
        val dominantIdx: Int
        val settleState: SettleState
        if (isHorizontalPager) {
            var bestIdx = -1
            var maxVisW = -1
            for (idx in pageIdxs) {
                val child = nodes[idx]
                val visW = maxOf(0, minOf(child.right, w.toInt()) - maxOf(child.left, 0))
                if (visW > maxVisW) {
                    maxVisW = visW
                    bestIdx = idx
                }
            }
            dominantIdx = bestIdx
            val dominantVisW = if (dominantIdx >= 0) {
                val d = nodes[dominantIdx]
                maxOf(0, minOf(d.right, w.toInt()) - maxOf(d.left, 0))
            } else 0
            val otherVisW = pageIdxs.any {
                it != dominantIdx && (maxOf(0, minOf(nodes[it].right, w.toInt()) - maxOf(nodes[it].left, 0))) > w * 0.15f
            }
            settleState = when {
                dominantIdx == -1 -> SettleState.UNKNOWN
                dominantVisW >= w * 0.80f && !otherVisW -> SettleState.SETTLED
                else -> SettleState.MOVING
            }
        } else {
            val refHeight = pager?.height ?: anchorMaxHeight
            var bestIdx = -1
            for (idx in pageIdxs) {
                if (bestIdx == -1 || nodes[idx].height > nodes[bestIdx].height) bestIdx = idx
            }
            dominantIdx = bestIdx
            settleState = when {
                dominantIdx == -1 || refHeight <= 0 -> SettleState.UNKNOWN
                else -> {
                    val dominant = nodes[dominantIdx]
                    val otherVisiblePage = pageIdxs.any { it != dominantIdx && nodes[it].height > refHeight * 0.08f }
                    if (dominant.height >= refHeight * 0.85f && !otherVisiblePage) SettleState.SETTLED else SettleState.MOVING
                }
            }
        }
        val pagerIsFullPage = if (isHorizontalPager) {
            dominantIdx >= 0 && (minOf(nodes[dominantIdx].right, w.toInt()) - maxOf(nodes[dominantIdx].left, 0)) >= w * 0.80f
        } else {
            pager != null && dominantIdx >= 0 && nodes[dominantIdx].height >= pager.height * 0.85f
        }

        // Subtree masks (BFS order guarantees parent index < child index)
        val reelsRoots = ArrayList<Int>(anchorIdxs)
        if (pagerIdx >= 0) reelsRoots.add(pagerIdx)
        val reelsMask = subtreeMask(nodes, reelsRoots)
        val pageMask = if (dominantIdx >= 0) subtreeMask(nodes, listOf(dominantIdx)) else null
        val captionMask = BooleanArray(count)
        for (i in 0 until count) {
            val p = nodes[i].parent
            captionMask[i] = isCaptionLikeId(nodes[i].viewIdLower) || (p >= 0 && captionMask[p])
        }
        val pagerAncestors = HashSet<Int>()
        run {
            var p = pager?.parent ?: -1
            while (p >= 0) {
                pagerAncestors.add(p)
                p = nodes[p].parent
            }
        }

        val panelReason = findSubPanel(nodes, reelsMask, captionMask, pagerAncestors, pagerIdx, w, h, isSnapchat)

        val hasActionColumn = hasVerticalActionColumn(actionItems, w, h)
        val hasBottomDockActions = isTikTok && hasBottomActionDock(actionItems, w, h)
        val rowItems = if (pageMask != null) actionItems.filter { pageMask[it.index] } else actionItems
        val hasActionRow = hasHorizontalActionRow(rowItems, w, h)

        // Instagram Home/Profile/Explore normal post feeds use row_feed_* viewIds, Stories reel_tray,
        // selected feed_tab, or a horizontal [Like][Comment][Repost][Share]...[Save] bar below media.
        val hasInstagramFeedChrome = isInstagram && run {
            var hasFeedId = false
            var feedTabSelected = false
            var clipsTabSelected = false
            for (i in 0 until count) {
                val nd = nodes[i]
                val id = nd.viewIdLower
                if (id.contains("row_feed_") || id.contains("reel_tray") || id.contains("stories_tray")) {
                    hasFeedId = true
                }
                if (id.endsWith(":id/feed_tab") && nd.selected) feedTabSelected = true
                if (id.endsWith(":id/clips_tab") && nd.selected) clipsTabSelected = true
            }
            hasFeedId || (feedTabSelected && !clipsTabSelected)
        }

        // Facebook Home/Watch/Profile/Group feeds use a feed composer, news_feed/feed_story ids,
        // or a horizontal [Like][Comment][Share] bar beneath each post card instead of a right Reels column.
        val hasFacebookFeedChrome = isFacebook && run {
            if (hasHorizontalActionRow(actionItems, w, h)) return@run true
            for (i in 0 until count) {
                val nd = nodes[i]
                val id = nd.viewIdLower
                if (id.contains("news_feed") || id.contains("feed_story") || id.contains("feed_composer")) {
                    return@run true
                }
                val textLower = nd.text.lowercase()
                val descLower = nd.desc.lowercase()
                if (FACEBOOK_FEED_KEYWORDS.any { textLower.contains(it) || descLower.contains(it) }) {
                    return@run true
                }
            }
            false
        }

        val hasSnapchatTabs = isSnapchat && run {
            var tabCount = 0
            for (i in 0 until count) {
                val nd = nodes[i]
                if (nd.centerY >= h * 0.82f) {
                    val t = nd.text.lowercase()
                    val d = nd.desc.lowercase()
                    if (SNAPCHAT_NAV_KEYWORDS.any { t.contains(it) || d.contains(it) }) {
                        tabCount++
                    }
                }
            }
            tabCount >= 2
        }

        // decision
        val reason: String
        val isReels: Boolean
        when {
            anchorIdxs.isNotEmpty() -> { isReels = true; reason = "known_container" }
            isInstagram && (hasInstagramFeedChrome || !hasActionColumn) -> {
                isReels = false
                reason = "instagram_normal_feed(feedChrome=$hasInstagramFeedChrome,row=$hasActionRow,col=$hasActionColumn)"
            }
            isFacebook && (hasFacebookFeedChrome || hasActionRow || !hasActionColumn) -> {
                isReels = false
                reason = "facebook_normal_feed(feedChrome=$hasFacebookFeedChrome,row=$hasActionRow,col=$hasActionColumn)"
            }
            // TikTok article/comment detail screen ("Xem thêm"): either lacks the right action column
            // or pins the action buttons horizontally in the bottom dock bar next to "Add comment...".
            isTikTok && (hasBottomDockActions || !hasActionColumn) -> {
                isReels = false
                reason = "tiktok_detail_page(dock=$hasBottomDockActions,col=$hasActionColumn)"
            }
            isSnapchat && hasSnapchatTabs && !hasActionColumn -> {
                isReels = false
                reason = "snapchat_main_tabs"
            }
            isSnapchat && (hasActionColumn || (pager != null && (hasLargeVideo || hasActionRow || isHorizontalPager))) -> {
                isReels = true
                reason = "snapchat_reels(col=$hasActionColumn,pager=${pager != null},video=$hasLargeVideo,row=$hasActionRow,horiz=$isHorizontalPager)"
            }
            pager != null && hasActionColumn -> { isReels = true; reason = "pager+action_column" }
            pager != null && hasLargeVideo -> { isReels = true; reason = "pager+video_surface" }
            pager != null && pagerIsFullPage && hasActionRow -> {
                isReels = true; reason = "fullpage_pager+action_row"
            }
            pager == null && hasActionColumn && (hasLargeVideo || musicActive()) -> {
                isReels = true; reason = "action_column+media"
            }
            else -> {
                isReels = false
                reason = "no_evidence(pager=${pager != null},col=$hasActionColumn,row=$hasActionRow,video=$hasLargeVideo)"
            }
        }

        val pagerScroll = isScrollFromPager(scrollSource, pager, w, h, isSnapchat)
        val effSettleState = if (isSnapchat && settleState == SettleState.UNKNOWN && hasActionColumn) {
            SettleState.SETTLED
        } else {
            settleState
        }

        if (!isReels) {
            val ms = elapsed()
            logd(V2_LOG_TAG) {
                "[V2] NOT_REELS reason=$reason nodes=$count took=${ms}ms ipc=${lastSnapshotIpcStats} " +
                    "actions=${actionItems.take(8).joinToString { "${it.kind}@${it.cx},${it.cy}" }}"
            }
            return notReels(reason, count, ms, pagerScroll)
        }

        if (panelReason != null) {
            val ms = elapsed()
            logd(V2_LOG_TAG) { "[V2] SUB_PANEL $panelReason nodes=$count took=${ms}ms" }
            return ReelsScanResult(
                isReelsDetected = true,
                videoSignature = "",
                isSubPanelOpen = true,
                settleState = effSettleState,
                isPagerScroll = false,
                isAd = false,
                reason = "$reason|panel:$panelReason",
                nodeCount = count,
                elapsedMs = ms
            )
        }

        // ---------- 9. Signature of the dominant page ----------
        val actionNodeSet = HashSet<Int>(actionItems.size * 2)
        actionItems.forEach { actionNodeSet.add(it.index) }
        val (signature, isAd) = extractSignature(
            nodes = nodes,
            pageMask = pageMask,
            captionMask = captionMask,
            actionNodes = actionNodeSet,
            actionItems = actionItems,
            dominantIdx = dominantIdx,
            w = w,
            h = h,
            isSnapchat = isSnapchat,
            hasSnapchatTabs = hasSnapchatTabs
        )

        val ms = elapsed()
        logd(V2_LOG_TAG) {
            "[V2] REELS reason=$reason settle=$effSettleState pagerScroll=$pagerScroll ad=$isAd sig='$signature' nodes=$count took=${ms}ms ipc=$lastSnapshotIpcStats"
        }
        return ReelsScanResult(
            isReelsDetected = true,
            videoSignature = signature,
            isSubPanelOpen = false,
            settleState = effSettleState,
            isPagerScroll = pagerScroll,
            isAd = isAd,
            reason = reason,
            nodeCount = count,
            elapsedMs = ms
        )
    }

    // Snapshot
    private class QueueItem(val node: AccessibilityNodeInfo, val parent: Int, val depth: Int)

    private class SNode(
        val parent: Int,
        val depth: Int,
        val className: String,
        val viewId: String,
        val viewIdLower: String,
        val text: String,
        val desc: String,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val scrollable: Boolean,
        val selected: Boolean,
        val editable: Boolean,
        val hasRange: Boolean,
        val rowIndex: Int,
        val verticalScroll: Boolean,
        val horizontalOnly: Boolean
    ) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
        val centerX: Int get() = (left + right) / 2
        val centerY: Int get() = (top + bottom) / 2
    }

    @Volatile
    private var lastSnapshotIpcStats: String = ""

    private fun takeSnapshot(root: AccessibilityNodeInfo): List<SNode> {
        val out = ArrayList<SNode>(256)
        val queue = ArrayDeque<QueueItem>(64)
        queue.addLast(QueueItem(root, -1, 0))
        val rect = Rect()
        var childCalls = 0
        var childNsTotal = 0L
        var childNsMax = 0L

        try {
            while (queue.isNotEmpty() && out.size < MAX_SNAPSHOT_NODES) {
                val item = queue.removeFirst()
                val node = item.node
                try {
                    if (item.parent != -1 && !node.isVisibleToUser) continue
                    node.getBoundsInScreen(rect)
                    val index = out.size
                    out.add(copyNode(node, item.parent, item.depth, rect))

                    if (item.depth < MAX_SNAPSHOT_DEPTH) {
                        val childCount = node.childCount
                        for (i in 0 until childCount) {
                            // Bound IPC calls and queued nodes too, not just the output list.
                            if (childCalls >= MAX_SNAPSHOT_NODES - 1) break
                            val t0 = SystemClock.elapsedRealtimeNanos()
                            val child = node.getChild(i)
                            val dt = SystemClock.elapsedRealtimeNanos() - t0
                            childCalls++
                            childNsTotal += dt
                            if (dt > childNsMax) childNsMax = dt
                            if (child == null) continue
                            queue.addLast(QueueItem(child, index, item.depth + 1))
                        }
                    }
                } finally {
                    if (node !== root) recycleNode(node)
                }
            }
        } finally {
            // A stale node can throw mid-traversal; release all nodes already acquired.
            while (queue.isNotEmpty()) {
                val leftover = queue.removeFirst().node
                if (leftover !== root) recycleNode(leftover)
            }
        }
        lastSnapshotIpcStats = "calls=$childCalls total=${childNsTotal / 1_000_000}ms max=${childNsMax / 1_000_000}ms"
        return out
    }

    private fun copyNode(node: AccessibilityNodeInfo, parent: Int, depth: Int, rect: Rect): SNode {
        val viewId = node.viewIdResourceName.orEmpty()
        val scrollable = node.isScrollable
        var verticalScroll = false
        var horizontalOnly = false
        if (scrollable) {
            var hasUpDown = false
            var hasLeftRight = false
            var hasForwardBackward = false
            for (action in node.actionList) {
                when (action.id) {
                    ACTION_UP_ID, ACTION_DOWN_ID -> hasUpDown = true
                    ACTION_LEFT_ID, ACTION_RIGHT_ID -> hasLeftRight = true
                    ACTION_FORWARD_ID, ACTION_BACKWARD_ID -> hasForwardBackward = true
                }
            }
            verticalScroll = hasUpDown || hasForwardBackward
            horizontalOnly = hasLeftRight && !hasUpDown
        }
        val isPassword = node.isPassword
        val isEditable = node.isEditable
        val skipSensitiveText = isPassword || isEditable
        return SNode(
            parent = parent,
            depth = depth,
            className = node.className?.toString().orEmpty(),
            viewId = viewId,
            viewIdLower = viewId.lowercase(),
            text = if (skipSensitiveText) "" else node.text?.toString()?.trim()?.take(MAX_TEXT_LENGTH).orEmpty(),
            desc = if (skipSensitiveText) "" else node.contentDescription?.toString()?.trim()?.take(MAX_TEXT_LENGTH).orEmpty(),
            left = rect.left,
            top = rect.top,
            right = rect.right,
            bottom = rect.bottom,
            scrollable = scrollable,
            selected = node.isSelected,
            editable = isEditable,
            hasRange = node.rangeInfo != null,
            rowIndex = node.collectionItemInfo?.rowIndex ?: -1,
            verticalScroll = verticalScroll,
            horizontalOnly = horizontalOnly
        )
    }

    private fun subtreeMask(nodes: List<SNode>, roots: Collection<Int>): BooleanArray {
        val mask = BooleanArray(nodes.size)
        if (roots.isEmpty()) return mask
        var minRoot = Int.MAX_VALUE
        for (r in roots) {
            if (r >= 0) {
                mask[r] = true
                if (r < minRoot) minRoot = r
            }
        }
        if (minRoot == Int.MAX_VALUE) return mask
        for (i in minRoot + 1 until nodes.size) {
            val p = nodes[i].parent
            if (p >= 0 && mask[p]) mask[i] = true
        }
        return mask
    }

    // Sub-panel
    private fun findSubPanel(
        nodes: List<SNode>,
        reelsMask: BooleanArray,
        captionMask: BooleanArray,
        pagerAncestors: Set<Int>,
        pagerIdx: Int,
        w: Float,
        h: Float,
        isSnapchat: Boolean = false
    ): String? {
        for (i in nodes.indices) {
            val nd = nodes[i]
            if (nd.viewId in KNOWN_PANEL_IDS && nd.height >= h * 0.2f && nd.width >= w * 0.5f) {
                return "known_id:${nd.viewId}"
            }

            // Exclude full-screen wrappers like Instagram's bottom_sheet_camera_container (which starts near top = 0)
            if (nd.viewIdLower.contains("bottom_sheet") &&
                !nd.viewIdLower.contains("camera_container") &&
                !reelsMask[i] && i !in pagerAncestors &&
                nd.top >= h * 0.15f &&
                nd.bottom >= h * 0.72f &&
                nd.height >= h * 0.20f && nd.height <= h * 0.85f && nd.width >= w * 0.5f
            ) {
                return "bottom_sheet_id:${nd.viewId}"
            }

            // Comment panels/lists (e.g. comment_list, comments_sheet, comment_container) covering the lower screen
            if (nd.viewIdLower.contains("comment") &&
                i != pagerIdx && i !in pagerAncestors &&
                nd.top >= h * 0.10f &&
                nd.bottom >= h * 0.70f &&
                nd.height >= h * 0.20f && nd.height <= h * 0.88f && nd.width >= w * 0.5f
            ) {
                return "comment_panel:${nd.viewId}"
            }

            // Expanded scrollable caption ("Xem thêm" / "See more" long description scroll box)
            if (captionMask[i] && nd.scrollable && nd.verticalScroll && !nd.horizontalOnly &&
                nd.height >= h * 0.18f && nd.height <= h * 0.85f && nd.width >= w * 0.5f
            ) {
                return "expanded_caption:${nd.viewId}:${nd.top}-${nd.bottom}"
            }

            if (!nd.scrollable || i == pagerIdx || reelsMask[i] || captionMask[i] || i in pagerAncestors) continue
            val minSheetTop = if (isSnapchat) h * 0.25f else h * 0.15f
            val maxSheetHeight = if (isSnapchat) h * 0.75f else h * 0.85f
            // Comment lists sit above the "Add comment..." input box + emoji bar, so nd.bottom is often ~0.72h..0.90h
            val isBottomSheet =
                nd.top >= minSheetTop &&
                    nd.height >= h * 0.20f &&
                    nd.height <= maxSheetHeight &&
                    nd.width >= w * 0.5f &&
                    nd.bottom >= h * 0.72f
            if (isBottomSheet) {
                return "generic:${nd.className}:${nd.viewId}:${nd.top}-${nd.bottom}"
            }
        }
        return null
    }

    // Action bar vertical column or horizontal row
    private class ActionItem(val index: Int, val kind: String, val label: String, val cx: Int, val cy: Int)

    // Bottom attach with reels like comment , like share
    private fun actionKind(nd: SNode, w: Float, h: Float): Pair<String, String>? {
        if (nd.width <= 0 || nd.height <= 0) return null
        if (nd.width > w * 0.30f || nd.height > h * 0.15f) return null
        if (nd.editable || nd.hasRange) return null

        for (raw in arrayOf(nd.desc, nd.text)) {
            if (raw.isEmpty()) continue
            val label = raw.lowercase().trim()
            if (label.length > 60) continue
            if (COUNT_REGEX.matches(label)) return "count" to "$label@${nd.centerY / 24}"
            for ((kind, words) in ACTION_KEYWORDS) {
                if (words.any { label.contains(it) }) return kind to label
            }
        }
        // Language-independent viewId check (works across all system languages)
        val idLower = nd.viewIdLower
        if (idLower.isNotEmpty()) {
            for ((kind, words) in ACTION_VIEW_ID_KEYWORDS) {
                if (words.any { idLower.contains(it) }) return kind to "$kind:${nd.centerY / 24}"
            }
        }
        return null
    }

    private fun hasVerticalActionColumn(allItems: List<ActionItem>, w: Float, h: Float): Boolean {
        val items = allItems.filter { it.cy >= h * 0.15f && it.cy <= h * 0.92f }
        if (items.size < 3) return false
        val sorted = items.sortedBy { it.cx }
        val gap = w * 0.035f
        var start = 0
        for (i in 1..sorted.size) {
            if (i == sorted.size || sorted[i].cx - sorted[i - 1].cx > gap) {
                if (isQualifiedColumn(sorted.subList(start, i), w, h)) return true
                start = i
            }
        }
        return false
    }

    private fun isQualifiedColumn(group: List<ActionItem>, w: Float, h: Float): Boolean {
        if (group.size < 3) return false
        if (!hasEnoughDistinctActions(group)) return false
        val avgX = group.sumOf { it.cx }.toFloat() / group.size
        if (avgX < w * 0.75f && avgX > w * 0.25f) return false
        val minY = group.minOf { it.cy }
        val maxY = group.maxOf { it.cy }
        return (maxY - minY) >= h * 0.15f
    }

    /**
     * Detects TikTok's expanded post/comment detail dock bar at the bottom of the screen
     * (e.g. `[Add comment...] [♡ 4,035] [💬 506] [🔖 340] [↗ 131]`), which remains pinned
     * while the user scrolls through long descriptions and comments.
     */
    private fun hasBottomActionDock(items: List<ActionItem>, w: Float, h: Float): Boolean {
        val dockItems = items.filter { it.cy >= h * 0.82f && it.cx >= w * 0.45f }
        if (dockItems.size < 3) return false
        val spreadX = dockItems.maxOf { it.cx } - dockItems.minOf { it.cx }
        if (spreadX < w * 0.20f) return false
        return hasEnoughDistinctActions(dockItems)
    }

    private fun hasHorizontalActionRow(items: List<ActionItem>, w: Float, h: Float): Boolean {
        if (items.size < 3) return false
        val sorted = items.sortedBy { it.cy }
        val gap = h * 0.035f
        var start = 0
        for (i in 1..sorted.size) {
            if (i == sorted.size || sorted[i].cy - sorted[i - 1].cy > gap) {
                val group = sorted.subList(start, i)
                if (group.size >= 3 && hasEnoughDistinctActions(group)) {
                    val avgY = group.sumOf { it.cy }.toFloat() / group.size
                    val spreadX = group.maxOf { it.cx } - group.minOf { it.cx }
                    if (avgY >= h * 0.55f && spreadX >= w * 0.30f) return true
                }
                start = i
            }
        }
        return false
    }

    private fun hasEnoughDistinctActions(group: List<ActionItem>): Boolean {
        val labels = HashSet<String>()
        val kinds = HashSet<String>()
        var counters = 0
        for (item in group) {
            if (!labels.add(item.label)) continue
            if (item.kind == "count") counters++ else kinds.add(item.kind)
        }
        if (kinds.size + counters < 3) return false
        return kinds.size >= 2 || (kinds.size >= 1 && counters >= 2) || counters >= 3
    }


    private fun extractSignature(
        nodes: List<SNode>,
        pageMask: BooleanArray?,
        captionMask: BooleanArray,
        actionNodes: Set<Int>,
        actionItems: List<ActionItem> = emptyList(),
        dominantIdx: Int,
        w: Float = 0f,
        h: Float,
        isSnapchat: Boolean = false,
        hasSnapchatTabs: Boolean = false
    ): Pair<String, Boolean> {
        val candidates = ArrayList<Int>(32)
        val screenArea = nodes.firstOrNull()?.let { it.width.toLong() * it.height } ?: 0L
        val minTopFraction = if (isSnapchat) 0.04f else 0.22f
        val maxBottomFraction = if (isSnapchat && !hasSnapchatTabs) 0.94f else 0.86f
        for (i in nodes.indices) {
            val nd = nodes[i]
            if (nd.width <= 0 || nd.height <= 0) continue
            // Ignore top navigation chrome (y < 22%, or y < 4% for Snapchat) and bottom tab/comment bars
            if (nd.centerY < h * minTopFraction || nd.centerY > h * maxBottomFraction) continue
            // On Snapchat Spotlight, ignore right-edge action column buttons (avatar '+', '...', music icon)
            if (isSnapchat && w > 0f && nd.left >= w * 0.75f) continue
            val inRegion = if (isSnapchat) true else (pageMask?.get(i) ?: true)
            val skipCaption = !isSnapchat && captionMask[i]
            if (!inRegion || skipCaption || i in actionNodes || i == dominantIdx) continue
            if (nd.text.isEmpty() && nd.desc.isEmpty()) continue
            // Page/container labels such as TikTok's long_press_layout desc="Video" are identical on every page.
            if (screenArea > 0 && nd.width.toLong() * nd.height > screenArea * 0.4f) continue
            candidates.add(i)
        }
        // Prioritize bottom-of-page author/caption/sound metadata (largest top first) so static upper overlays never crowd out the video author.
        candidates.sortWith(compareByDescending<Int> { nodes[it].top }.thenBy { nodes[it].left })

        var handle: String? = null
        var isAd = false
        val texts = ArrayList<String>(4)
        var topLeftAuthorOrFirstLine: String? = null
        for (i in candidates) {
            val nd = nodes[i]
            for (raw in arrayOf(nd.text, nd.desc)) {
                if (raw.isEmpty()) continue
                val lower = raw.lowercase().trim()
                if (!isAd && isAdLabel(lower)) isAd = true
                if (handle == null) {
                    HANDLE_REGEX.find(raw)?.let { match ->
                        val hCandidate = "@" + match.groupValues[1].lowercase()
                        if (!hCandidate.matches(NUMERIC_HANDLE_REGEX)) {
                            handle = hCandidate
                        }
                    }
                }
            }
            if (nd.hasRange || nd.editable || isVideoChromeClass(nd.className)) continue
            val raw = if (nd.text.length >= 2) nd.text else nd.desc
            val candidate = normalizeCandidate(raw)
            if (candidate.length < 2 || isVolatileLabel(candidate)) continue
            val short = candidate.take(40)
            if (texts.size < 3 && short !in texts) {
                texts.add(short)
            }
            if (w <= 0f || nd.left < w * 0.55f) {
                topLeftAuthorOrFirstLine = short
            }
        }
        // When a caption expands ("Xem thêm"), bottom hashtags/lines may fill the first 3 slots;
        // preserve the top-most left-aligned metadata token (author name or opening line) so the video identity stays intact.
        if (topLeftAuthorOrFirstLine != null && topLeftAuthorOrFirstLine !in texts) {
            texts.add(topLeftAuthorOrFirstLine)
        }

        val sep = if (isSnapchat) "~" else "|"
        val snapCountFallback = if (isSnapchat && handle == null && texts.isEmpty()) {
            actionItems
                .filter { it.kind == "count" }
                .take(4)
                .joinToString("~") { it.label.substringBefore('@') }
        } else {
            ""
        }

        val sig = when {
            handle != null -> {
                val h0 = handle!!
                val rest = texts.filterNot { it.contains(h0.drop(1), ignoreCase = true) }.take(2)
                "h:$h0" + if (rest.isNotEmpty()) sep + rest.joinToString(sep) else ""
            }
            texts.isNotEmpty() -> "t:" + texts.joinToString(sep)
            snapCountFallback.isNotEmpty() -> "snap_counts:$snapCountFallback"
            dominantIdx >= 0 && nodes[dominantIdx].rowIndex >= 0 -> "row:${nodes[dominantIdx].rowIndex}"
            isSnapchat && dominantIdx >= 0 && nodes[dominantIdx].viewId.isNotEmpty() -> "snap:${nodes[dominantIdx].viewId}"
            else -> ""
        }
        return sig to isAd
    }

    private fun normalizeCandidate(raw: String): String {
        var cleaned = raw.trim()
        for (suffix in PROFILE_SUFFIXES) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) cleaned = cleaned.dropLast(suffix.length).trim()
        }
        for (suffix in EXPAND_COLLAPSE_SUFFIXES) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                cleaned = cleaned.dropLast(suffix.length).trimEnd('.', '…', ' ', '\t')
                break
            }
        }
        return cleaned
    }

    private fun isVolatileLabel(value: String): Boolean {
        val compact = value.replace(" ", "")
        if (COUNT_REGEX.matches(value.lowercase())) return true
        if (compact.matches(DURATION_REGEX)) return true
        if (compact.matches(INDEX_REGEX)) return true
        if (compact.matches(NUMERIC_HANDLE_REGEX)) return true

        val lower = value.lowercase()
        if (TIME_AGO_SUFFIXES.any { lower.endsWith(it) }) return true
        if (lower in VOLATILE_EXACT_LABELS) return true
        return VOLATILE_PREFIXES.any { lower.startsWith(it) }
    }

    private fun isAdLabel(lower: String): Boolean {
        if (lower in AD_EXACT_LABELS) return true
        return AD_PREFIXES.any { lower.startsWith(it) }
    }

    // Scroll source

    private fun isScrollFromPager(
        source: AccessibilityNodeInfo?,
        pager: SNode?,
        w: Float,
        h: Float,
        isSnapchat: Boolean = false
    ): Boolean {
        if (source == null) return false
        val id = source.viewIdResourceName.orEmpty()
        if (id in KNOWN_SWIPE_SOURCE_IDS) return true
        val idLower = id.lowercase()
        if (isCaptionLikeId(idLower) || idLower.contains("comment")) return false

        val rect = Rect()
        source.getBoundsInScreen(rect)
        if (pager != null &&
            id == pager.viewId &&
            source.className?.toString().orEmpty() == pager.className &&
            abs(rect.top - pager.top) <= 8 &&
            abs(rect.height() - pager.height) <= 16
        ) {
            return true
        }
        if (isSnapchat) {
            return rect.top <= h * 0.25f &&
                rect.width() >= w * 0.60f &&
                rect.height() >= h * 0.45f
        }
        return source.isScrollable &&
            rect.top <= h * 0.18f &&
            rect.width() >= w * 0.85f &&
            rect.height() >= h * 0.65f
    }

    // Helpers
    private fun notReels(reason: String, nodes: Int, ms: Long, pagerScroll: Boolean = false) = ReelsScanResult(
        isReelsDetected = false,
        videoSignature = "",
        isSubPanelOpen = false,
        settleState = SettleState.UNKNOWN,
        isPagerScroll = pagerScroll,
        isAd = false,
        reason = reason,
        nodeCount = nodes,
        elapsedMs = ms
    )

    private fun isCaptionLikeId(viewIdLower: String): Boolean {
        return viewIdLower.endsWith(":id/desc") ||
            viewIdLower.endsWith(":id/u6y") ||
            viewIdLower.contains("caption")
    }

    private fun isVideoSurfaceClass(cls: String): Boolean {
        return cls.contains("SurfaceView") || cls.contains("TextureView") ||
            cls.contains("PlayerView") || cls.contains("VideoView")
    }

    private fun isVideoChromeClass(cls: String): Boolean {
        return cls.contains("SeekBar") || cls.contains("ProgressBar")
    }

    @Suppress("DEPRECATION")
    private fun recycleNode(node: AccessibilityNodeInfo) {
        runCatching { node.recycle() }
    }

    private companion object {
        const val SNAPCHAT_PACKAGE = "com.snapchat.android"

        val SNAPCHAT_NAV_KEYWORDS = listOf(
            "map", "bản đồ", "chat", "trò chuyện", "camera", "máy ảnh", "stories", "tin"
        )

        val TIKTOK_PACKAGES = setOf(
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically",
            "com.zhiliaoapp.musically.go",
            "com.ss.android.ugc.aweme",
            "com.ss.android.ugc.aweme.lite"
        )

        val INSTAGRAM_PACKAGES = setOf(
            "com.instagram.android",
            "com.instagram.lite",
            "com.instagram.barcelona"
        )

        val FACEBOOK_PACKAGES = setOf(
            "com.facebook.katana",
            "com.facebook.lite"
        )

        val FACEBOOK_FEED_KEYWORDS = listOf(
            "what's on your mind", "bạn đang nghĩ gì", "write something", "viết gì đó",
            "create post", "tạo bài viết", "escribe algo", "que pensez-vous",
            "woran denkst du", "no que você está pensando", "apa yang anda pikirkan"
        )

        val ACTION_UP_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id
        val ACTION_DOWN_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id
        val ACTION_LEFT_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.id
        val ACTION_RIGHT_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id
        val ACTION_FORWARD_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD.id
        val ACTION_BACKWARD_ID = AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD.id

        val KNOWN_REELS_CONTAINER_IDS = setOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_player_underlay",
            "app.revanced.android.youtube:id/reel_recycler",
            "app.revanced.android.youtube:id/reel_player_page_container",
            "app.revanced.android.youtube:id/reel_player_underlay",
            "app.rvx.android.youtube:id/reel_recycler",
            "app.rvx.android.youtube:id/reel_player_page_container",
            "app.rvx.android.youtube:id/reel_player_underlay",
            "com.instagram.android:id/clips_viewer_view_pager"
        )
        val KNOWN_REELS_PAGER_IDS = setOf(
            "com.google.android.youtube:id/reel_recycler",
            "app.revanced.android.youtube:id/reel_recycler",
            "app.rvx.android.youtube:id/reel_recycler",
            "com.instagram.android:id/clips_viewer_view_pager"
        )
        val KNOWN_REELS_PAGE_IDS = setOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "app.revanced.android.youtube:id/reel_player_page_container",
            "app.rvx.android.youtube:id/reel_player_page_container"
        )

        val KNOWN_SWIPE_SOURCE_IDS = setOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_player_underlay",
            "app.revanced.android.youtube:id/reel_recycler",
            "app.revanced.android.youtube:id/reel_player_page_container",
            "app.revanced.android.youtube:id/reel_player_underlay",
            "app.rvx.android.youtube:id/reel_recycler",
            "app.rvx.android.youtube:id/reel_player_page_container",
            "app.rvx.android.youtube:id/reel_player_underlay",
            "com.instagram.android:id/clips_viewer_view_pager"
        )

        val KNOWN_PANEL_IDS = setOf(
            "com.google.android.youtube:id/app_engagement_panel",
            "app.revanced.android.youtube:id/app_engagement_panel",
            "app.rvx.android.youtube:id/app_engagement_panel"
        )

        val ACTION_KEYWORDS: List<Pair<String, List<String>>> = listOf(
            "dislike" to listOf(
                // EN, VI, ES, PT, FR, DE, IT, ID/MS, TH, ZH, JA, KO, RU, TR, AR, HI
                "dislike", "không thích", "no me gusta", "não gostei", "je n'aime pas",
                "mag ich nicht", "non mi piace", "tidak suka", "ไม่ชอบ",
                "不喜欢", "不喜歡", "低評価", "싫어요", "не нравится", "beğenme", "عدم إعجاب", "नापसंद"
            ),
            "like" to listOf(
                "like", "thích", "heart", "love", "thả tim",
                "me gusta", "curtir", "gostei", "j'aime", "gefällt mir", "mi piace",
                "suka", "ถูกใจ", "赞", "讚", "喜欢", "喜歡", "いいね", "좋아요",
                "нравится", "beğen", "إعجاب", "أعجبني", "पसंद", "सुंदर"
            ),
            "comment" to listOf(
                "comment", "bình luận",
                "comentar", "comentario", "commenter", "commentaire", "kommentieren", "kommentar",
                "commenta", "komentar", "ความคิดเห็น", "แสดงความคิดเห็น",
                "评论", "評論", "留言", "コメント", "댓글", "коммент", "yorum", "تعليق", "टिप्पणी", "कमेंट"
            ),
            "share" to listOf(
                "share", "chia sẻ", "send", "gửi đến", "repost", "đăng lại",
                "compartir", "compartilhar", "enviar", "partager", "envoyer", "teilen", "senden",
                "condividi", "bagikan", "kirim", "แชร์", "ส่ง",
                "分享", "转发", "轉發", "シェア", "共有", "공유", "поделиться", "отправить",
                "paylaş", "gönder", "مشاركة", "إرسال", "शेयर", "भेजें"
            ),
            "save" to listOf(
                "save", "lưu", "favorite", "favourite", "yêu thích", "bookmark",
                "guardar", "favorito", "salvar", "enregistrer", "favoris", "speichern", "favorit",
                "salva", "preferiti", "simpan", "favorit", "บันทึก", "รายการโปรด",
                "收藏", "保存", "お気に入り", "ブックマーク", "저장", "즐겨찾기",
                "сохранить", "избранное", "kaydet", "favori", "حفظ", "المفضلة", "सेव", "पसंदीदा"
            ),
            "remix" to listOf(
                "remix", "duet", "use this sound", "dùng âm thanh",
                "usar este audio", "usar este som", "utiliser ce son", "diesen sound verwenden",
                "gunakan suara ini", "ใช้เสียงนี้", "拍同款", "合拍", "この音源を使う", "이 사운드 사용"
            )
        )
        val ACTION_VIEW_ID_KEYWORDS: List<Pair<String, List<String>>> = listOf(
            "dislike" to listOf("dislike"),
            "like" to listOf("like", "digg", "heart"),
            "comment" to listOf("comment", "reply"),
            "share" to listOf("share", "repost", "forward"),
            "save" to listOf("collect", "favorite", "favourite", "bookmark", "save"),
            "remix" to listOf("remix", "duet")
        )

        // Matches compact numbers across global locales (e.g., 12.5K, 1.2M, 3.4万, 5천, 12 тыс., 15 rb, 20 mil)
        val COUNT_REGEX = Regex(
            "^\\p{Nd}[\\p{Nd}.,\\s]*\\s*(k|m|b|t|n|tr|nghìn|triệu|tỷ|万|萬|亿|億|천|만|억|mil|mio|mrd|tsd|rb|jt|тыс\\.?|млн\\.?|млрд\\.?|พัน|หมื่น|แสน|ล้าน|ألف|مليون|lakh|cr|mn|mr)?$"
        )
        val DURATION_REGEX = Regex("^[0-9]{1,2}:[0-9]{2}(/[0-9]{1,2}:[0-9]{2})?$")
        val INDEX_REGEX = Regex("^[0-9]{1,3}/[0-9]{1,3}$")
        val NUMERIC_HANDLE_REGEX = Regex("^@[0-9]+$")
        val HANDLE_REGEX = Regex("(?<![\\w@])@([A-Za-z0-9_.]{2,30})")

        val PROFILE_SUFFIXES = arrayOf(
            " profile", " hồ sơ", " perfil", " profil", " profilo",
            " プロフィール", " 프로필", " 个人主页", " 個人主頁", " 个人资料", " 個人資料",
            " профиль", " प्रोफ़ाइल", " प्रोफाइल"
        )
        val EXPAND_COLLAPSE_SUFFIXES = arrayOf(
            " xem thêm", " ẩn bớt", " thu gọn", " thêm",
            " see more", " see less", " show more", " show less", " more", " less",
            " ver más", " ver menos", " voir plus", " voir moins",
            " mehr anzeigen", " weniger anzeigen", " mehr", " weniger",
            " lihat selengkapnya", " lebih sedikit", " lainnya",
            " ещё", " меньше", " 展开", " 收起", " 更多",
            " もっと見る", " 一部を表示", " 더보기", " 간략히"
        )
        val TIME_AGO_SUFFIXES = arrayOf(
            " ago", " trước", " atrás", " lalu", " ที่แล้ว", "前", " 전", " назад", " önce", " पहले"
        )

        val VOLATILE_EXACT_LABELS = setOf(
            // Categories & Feed tabs
            "video", "community", "stem", "shorts", "reels", "live", "trực tiếp", "直播", "短视频", "短片",
            "for you", "dành cho bạn", "đề xuất", "para ti", "para você", "pour toi", "für dich", "untuk anda", "untukmu",
            "สำหรับคุณ", "推荐", "推薦", "おすすめ", "추천", "рекомендации", "для вас", "sana özel", "لك", "आपके लिए",
            // Follow / Following / Subscribe / Subscribed
            "follow", "following", "subscribe", "subscribed",
            "theo dõi", "đang theo dõi", "đăng ký", "đã đăng ký",
            "seguir", "siguiendo", "suscribirse", "suscrito", "suscríbete",
            "seguindo", "inscrever-se", "inscrito", "inscrita",
            "suivre", "abonné", "abonné(e)", "s'abonner",
            "folgen", "abonnieren", "folgt", "abonniert",
            "ikuti", "mengikuti", "langganan", "berlangganan",
            "подписаться", "подписки", "подписан", "вы подписаны",
            "关注", "已关注", "關注", "已關注", "订阅", "已订阅", "訂閱", "已訂閱",
            "フォロー", "フォロー中", "チャンネル登録", "登録済み",
            "팔로우", "팔로잉", "구독", "구독중",
            "फॉलो करें", "फ़ॉलो करें", "फॉलो कर रहे हैं", "फ़ॉलो कर रहे हैं", "सदस्यता लें", "सदस्य हैं", "सब्सक्राइब",
            "takip et", "takip ediliyor", "متابعة", "ติดตาม", "กำลังติดตาม",
            // Navigation tabs: Home
            "home", "trang chủ", "inicio", "início", "accueil", "startseite", "beranda",
            "главная", "首页", "首頁", "ホーム", "홈", "होम", "मुख्य पृष्ठ",
            // Navigation tabs: Search & Explore
            "search", "tìm kiếm", "buscar", "búsqueda", "pesquisar", "recherche", "rechercher", "suche", "suchen", "cari", "pencarian",
            "поиск", "搜索", "搜尋", "検索", "검색", "खोजें", "सर्च",
            "explore", "khám phá", "explorar", "découvrir", "explorer", "entdecken", "jelajahi", "eksplorasi",
            "интересное", "обзор", "探索", "发现", "發現", "見つける", "탐색", "एक्सप्लोर", "एक्सप्लोर करें",
            // Navigation tabs: Shop, Friends, Inbox, Profile
            "shop", "cửa hàng", "tienda", "loja", "boutique", "belanja", "toko", "магазин", "покупки", "商城", "购物", "購物", "ショッピング", "쇼핑", "शॉपिंग", "दुकान",
            "friends", "bạn bè", "amigos", "amis", "freunde", "teman", "друзья", "朋友", "好友", "友達", "友だち", "친구", "दोस्त", "मित्र",
            "inbox", "hộp thư", "buzón", "bandeja de entrada", "caixa de entrada", "boîte de réception", "posteingang", "kotak masuk",
            "входящие", "сообщения", "收件箱", "收件匣", "消息", "訊息", "受信トレイ", "받은편지함", "इनबॉक्स", "संदेश",
            "profile", "hồ sơ", "perfil", "profil", "профиль", "我的", "个人资料", "個人資料", "个人主页", "個人主頁", "プロフィール", "프로필", "प्रोफ़ाइल", "प्रोफाइल",
            // Stories, Spotlight, Camera, Map, Chat
            "map", "chat", "camera", "stories", "spotlight", "bản đồ", "trò chuyện", "máy ảnh", "tin",
            // Expand & Collapse (More / Less)
            "more", "less", "see more", "see less", "show more", "show less",
            "xem thêm", "ẩn bớt", "thu gọn", "thêm",
            "ver más", "ver menos", "más", "menos",
            "voir plus", "voir moins", "plus", "moins",
            "mehr", "weniger",
            "lainnya", "lebih sedikit",
            "ещё", "меньше", "скрыть",
            "更多", "收起", "隐藏", "隱藏",
            "もっと見る", "一部を表示", "閉じる",
            "더보기", "간략히", "접기",
            "और देखें", "कम देखें", "और",
            "เพิ่มเติม", "daha fazla", "المزيد",
            // Translation & Original
            "see translation", "see original",
            "xem bản dịch", "xem bản gốc",
            "ver traducción", "ver original",
            "voir la traduction", "voir l'original",
            "übersetzung anzeigen", "original anzeigen",
            "lihat terjemahan", "lihat aslinya",
            "показать перевод", "показать оригинал",
            "查看翻译", "查看翻譯", "查看原文", "显示翻译", "顯示翻譯",
            "翻訳を見る", "原文を見る",
            "번역 보기", "원문 보기",
            "अनुवाद देखें", "मूल देखें",
            "ดูคำแปล",
            // Comment input prompts
            "add comment...", "add a comment...", "leave a comment...",
            "thêm bình luận...", "viết bình luận...",
            "añadir un comentario...", "agregar un comentario...", "comentar...",
            "adicionar comentário...", "adicione um comentário...", "adicionar um comentário...",
            "ajouter un commentaire...",
            "kommentar hinzufügen...",
            "tambahkan komentar...", "tulis komentar...",
            "добавить комментарий...", "добавьте комментарий...", "оставьте комментарий...",
            "添加评论...", "添加評論...", "发表评论...", "發表留言...", "输入评论...",
            "コメントを追加...", "コメントを入力...",
            "댓글 추가...", "댓글 남기기...",
            "टिप्पणी जोड़ें...", "कमेंट जोड़ें...",
            // Controls: Mute / Unmute, Pause / Play, Full screen, Rotate camera
            "mute", "unmute", "tắt tiếng", "bật tiếng",
            "silenciar", "activar sonido", "desativar som", "ativar som", "couper le son", "activer le son", "stummschalten", "ton ein", "bisukan", "bunyikan",
            "выключить звук", "включить звук", "静音", "靜音", "取消静音", "取消靜音", "ミュート", "消音", "ミュート解除", "음소거", "음소거 해제", "म्यूट करें", "अनम्यूट करें",
            "pause", "play", "tạm dừng", "phát", "pausar", "reproducir", "lecture", "abspielen", "jeda", "putar", "пауза", "воспроизведение", "暂停", "暫停", "播放", "一時停止", "再生", "일시중지", "रोकें", "चलाएं",
            "full screen", "toàn màn hình", "pantalla completa", "tela cheia", "plein écran", "vollbild", "layar penuh", "полный экран", "во весь экран", "全屏", "全螢幕", "全画面表示", "全画面", "전체 화면", "फ़ुल स्क्रीन", "फुल स्क्रीन",
            "rotate camera", "xoay camera", "girar cámara", "pivoter la caméra", "kamera drehen", "putar kamera", "повернуть камеру", "翻转镜头", "カメラを回転", "카메라 회전", "कैमरा घुमाएं",
            // Ad labels in exact set
            "ad", "quảng cáo", "sponsored"
        )
        val VOLATILE_PREFIXES = listOf(
            // EN
            "follow ", "like video", "read or add comments", "share video", "add to favorites", "video progress", "seconds of",
            // VI
            "theo dõi ", "thích video", "đọc hoặc thêm bình luận", "chia sẻ video", "thêm vào yêu thích", "tiến trình video", "giây trong",
            // ES
            "seguir a ", "seguir ", "me gusta el video", "leer o agregar comentarios", "compartir video", "añadir a favoritos", "progreso del video", "segundos de",
            // PT
            "curtir vídeo", "curtir video", "ler ou adicionar comentários", "compartilhar vídeo", "compartilhar video", "adicionar aos favoritos", "progresso do vídeo",
            // FR
            "suivre ", "aimer la vidéo", "lire ou ajouter des commentaires", "partager la vidéo", "ajouter aux favoris", "progression de la vidéo", "secondes sur",
            // DE
            "folgen ", "video gefällt mir", "kommentare lesen oder hinzufügen", "video teilen", "zu favoriten hinzufügen", "videofortschritt", "sekunden von",
            // ID
            "ikuti ", "suka video", "baca atau tambahkan komentar", "bagikan video", "tambahkan ke favorit", "kemajuan video", "detik dari",
            // RU
            "подписаться на ", "подписаться ", "понравилось видео", "нравится видео", "читать или добавлять комментарии", "поделиться видео", "добавить в избранное", "ход воспроизведения видео", "секунд из",
            // ZH
            "关注 ", "点赞视频", "點讚影片", "喜欢视频", "喜歡影片", "查看或添加评论", "查看或新增留言", "分享视频", "分享影片", "添加到收藏", "加入收藏", "视频进度", "影片進度",
            // JA
            "フォロー ", "動画にいいね", "動画を高評価", "コメントを表示または追加", "動画を共有", "お気に入りに追加", "動画の進行状況", "秒 /",
            // KO
            "팔로우 ", "동영상 좋아요", "댓글 읽기 또는 추가", "동영상 공유", "즐겨찾기에 추가", "동영상 진행 상태", "초 /",
            // HI
            "फॉलो करें ", "फ़ॉलो करें ", "वीडियो पसंद करें", "वीडियो लाइक करें", "टिप्पणियां पढ़ें या जोड़ें", "वीडियो शेयर करें", "पसंदीदा में जोड़ें", "वीडियो प्रगति", "सेकंड का"
        )
        val AD_EXACT_LABELS = setOf(
            // Sponsored / Ad indicators
            // EN, VI, ES, PT, FR, DE, IT, ID, TH, ZH, JA, KO, RU, TR, AR, HI
            "sponsored", "ad", "ads", "quảng cáo", "được tài trợ", "tài trợ",
            "publicidad", "patrocinado", "sponsorisé", "anzeige", "gesponsert", "werbung", "sponsorizzato",
            "bersponsor", "iklan", "ได้รับการสนับสนุน", "โฆษณา", "广告", "廣告", "赞助", "贊助",
            "広告", "プロモーション", "スポンサー", "광고", "프로모션", "스폰서", "реклама", "спонсор", "спонсорский контент",
            "reklam", "sponsorlu", "إعلان", "مُموَّل", "प्रायोजित", "विज्ञापन",
            // Action / CTA buttons across all app languages
            // EN
            "shop now", "learn more", "install", "install now", "download", "sign up", "open app", "play now", "order now",
            // VI
            "mua ngay", "tìm hiểu thêm", "cài đặt", "cài đặt ngay", "tải xuống", "đăng ký ngay",
            // ES
            "comprar ahora", "más información", "instalar", "descargar", "registrarse",
            // PT
            "saiba mais", "baixar", "cadastre-se", "cadastrar-se",
            // FR
            "acheter", "acheter maintenant", "en savoir plus", "télécharger", "s'inscrire",
            // DE
            "jetzt kaufen", "mehr erfahren", "installieren", "herunterladen", "jetzt anmelden",
            // ID
            "beli sekarang", "pelajari selengkapnya", "instal", "unduh", "daftar sekarang",
            // RU
            "подробнее", "в магазин", "купить", "установить", "скачать", "зарегистрироваться",
            // ZH
            "立即购买", "立即購買", "了解详情", "了解詳情", "立即安装", "立即安裝", "下载", "下載", "立即注册", "立即註冊", "去逛逛", "查看详情", "查看詳情",
            // JA
            "詳しくはこちら", "今すぐ購入", "ダウンロード", "登録",
            // KO
            "자세히 알아보기", "지금 구매하기", "설치", "다운로드", "가입하기",
            // HI
            "अभी खरीदें", "अधिक जानें", "इंस्टॉल करें", "डाउनलोड करें", "साइन अप करें",
            // TH
            "ซื้อเลย", "เรียนรู้เพิ่มเติม"
        )
        val AD_PREFIXES = listOf(
            // EN
            "sponsored", "paid partnership",
            // VI
            "được tài trợ", "quảng cáo",
            // ES / PT
            "patrocinado", "colaboración pagada", "parceria paga",
            // FR
            "sponsorisé", "partenariat rémunéré",
            // DE
            "gesponsert", "bezahlte partnerschaft",
            // ID
            "bersponsor", "kemitraan berbayar",
            // RU
            "реклама", "оплаченное спонсорство",
            // ZH
            "广告", "廣告", "付费合作", "付費合作",
            // JA
            "広告", "プロモーション", "有償タイアップ", "タイアップ",
            // KO
            "광고", "프로모션", "유료 파트너십",
            // HI
            "प्रायोजित", "सशुल्क भागीदारी", "विज्ञापन",
            // TH
            "ได้รับการสนับสนุน"
        )
    }
}
