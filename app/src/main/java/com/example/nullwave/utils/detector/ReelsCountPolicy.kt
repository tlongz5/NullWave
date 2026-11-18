package com.example.nullwave.utils.detector

// xem event nao tac dong de goi day
// user open another tab , user scoll, view change, check isNextVideo
enum class ScanTrigger { WINDOW_STATE, SCROLL, CONTENT, TICK }

// check state event reels count
data class CountDecision(
    val showCounter: Boolean,
    val hideCounter: Boolean,
    val countNewReel: Boolean,
    val nextTickAtMs: Long?,
    val reason: String // in logcat
)


class ReelsCountPolicy(
    private val dwellMs: Long = 600L, // mo video dau tien du moi ++count
    private val swipeWindowMs: Long = 2_000L, // check event vuot cua user
    private val minFastCountIntervalMs: Long = 300L, // khong cho ++count consecutive
    private val swipeAfterCommitGuardMs: Long = 300L, // khi vuot view, type view scrolled goi lien tuc => fix cho khoang nghi
    private val lateSwipeWindowMs: Long = 1_500L, //
    private val unsettledRecheckMs: Long = 180L, // tu quet video khi da khop
    private val hideRecheckMs: Long = 400L, // check loi khung hinh, khi isReelsDetec = false khong cho icon thut vao luon ma check sau 400ms
    private val historySize: Int = 40, // luu toi da 40 signature de khi vuốt lại không bị tính vào reels mới
    private val countAds: Boolean = true
) {

    private class PackageState {
        var committed: String? = null // signature of cur video
        var committedAt = 0L
        var committedCounted = true //check xem duoc cong count chua
        val history = LinkedHashSet<String>()
        var fresh = true // video dau tien, ++count luon
        var lastSwipeAt = 0L
        var lastCommitAt = 0L
        var candidate: String? = null
        var candidateSince = 0L
        var notReelsStreak = 0 // 2 lan quet ra khong phai reel moi an nhan vat
    }

    private val states = HashMap<String, PackageState>()

    private fun state(pkg: String) = states.getOrPut(pkg) { PackageState() }

    fun onPagerSwipe(pkg: String, now: Long) {
        val s = state(pkg)
        if (s.lastCommitAt > 0 && now - s.lastCommitAt < swipeAfterCommitGuardMs) return
        s.lastSwipeAt = now
    }

    // khhi user roi khoi app
    fun onLeftSupportedApps() {
        for (s in states.values) {
            s.fresh = true
            s.candidate = null
            s.lastSwipeAt = 0L
            s.notReelsStreak = 0
        }
    }

    fun evaluate(pkg: String, result: ReelsScanResult, trigger: ScanTrigger, now: Long): CountDecision {
        val s = state(pkg)

        if (!result.isReelsDetected) {
            s.candidate = null
            s.notReelsStreak++
            val hideNow = trigger == ScanTrigger.WINDOW_STATE || s.notReelsStreak >= 3
            return if (hideNow) {
                s.fresh = true
                s.lastSwipeAt = 0L
                CountDecision(false, true, false, null, "not_reels(${result.reason})")
            } else {
                CountDecision(false, false, false, now + hideRecheckMs, "not_reels_grace")
            }
        }
        s.notReelsStreak = 0

        if (result.isSubPanelOpen) {
            s.candidate = null
            s.lastSwipeAt = 0L
            return show("sub_panel_open")
        }

        val sig = result.videoSignature
        val swipeRecent = s.lastSwipeAt > 0 && now - s.lastSwipeAt <= swipeWindowMs

        if (sig.isBlank()) {
            return show("blank_signature", if (swipeRecent) now + unsettledRecheckMs else null)
        }
        if (sig == s.committed) {
            s.candidate = null
            val lateSwipe = !s.committedCounted &&
                swipeRecent &&
                result.settleState != SettleState.MOVING &&
                now - s.committedAt <= lateSwipeWindowMs &&
                now - s.lastCommitAt >= minFastCountIntervalMs
            if (lateSwipe) {
                return commit(s, sig, result, now, "late_swipe_${now - s.committedAt}ms")
            }
            return show("same_signature")
        }

        // if no luot previous roi thi cho counted = true de khong bi dem laij 2 lan
        if (sig in s.history) {
            s.committed = sig
            s.committedAt = now
            s.committedCounted = true
            s.candidate = null
            return show("seen_before")
        }

        // bam xem them bi thay doi sig => giu nguyen trang thai counted cua video hien tai va doi sig
        val prevCommitted = s.committed
        val isSameVideoExpansion = prevCommitted != null && sharesPrimaryToken(prevCommitted, sig)
        if (!swipeRecent && !s.fresh && isSameVideoExpansion) {
            val wasCounted = s.committedCounted
            adopt(s, sig, now)
            s.committedCounted = wasCounted
            return show("adopt_without_swipe")
        }

        // check sau now + time cho doi cho do ton ram
        if (result.settleState == SettleState.MOVING) {
            return show("page_moving", now + unsettledRecheckMs)
        }

        // da dung vuot, moi vao reel, cach previous truoc khong qua minFastCountIntervalMs
        val fastPath = result.settleState == SettleState.SETTLED &&
            (swipeRecent || s.fresh) &&
            now - s.lastCommitAt >= minFastCountIntervalMs
        if (fastPath) {
            return commit(s, sig, result, now, if (s.fresh) "fresh_settled" else "fast_settled_swipe")
        }

        if (s.candidate != sig) {
            val prev = s.candidate
            //&& sharesPrimaryToken(prev, sig
            val sameVideoRefinement = prev != null
            s.candidate = sig
            if (!sameVideoRefinement) {
                s.candidateSince = now
            }
        }
        val waited = now - s.candidateSince
        if (waited >= dwellMs) {
            return commit(s, sig, result, now, "dwell_${waited}ms")
        }
        return show("dwell_wait", s.candidateSince + dwellMs)
    }

    //
    private fun sharesPrimaryToken(a: String, b: String): Boolean {
        val tokensA = a.substringAfter(':').split('|').map { it.trim() }.filter { it.length >= 3 }
        val tokensB = b.substringAfter(':').split('|').map { it.trim() }.filter { it.length >= 3 }
        if (tokensA.isEmpty() || tokensB.isEmpty()) return false
        for (ta in tokensA) {
            for (tb in tokensB) {
                if (ta.equals(tb, ignoreCase = true)) return true
                val minLen = minOf(ta.length, tb.length)
                if (minLen >= 8) {
                    val common = ta.commonPrefixWith(tb, ignoreCase = true).length
                    if (common >= 10 || common == minLen) return true
                }
            }
        }
        return false
    }

    // +1 reel
    private fun commit(s: PackageState, sig: String, result: ReelsScanResult, now: Long, reason: String): CountDecision {
        adopt(s, sig, now)
        s.committedCounted = true
        s.fresh = false
        s.candidate = null
        s.lastSwipeAt = 0L
        s.lastCommitAt = now
        val counted = countAds || !result.isAd
        return CountDecision(
            showCounter = true,
            hideCounter = false,
            countNewReel = counted,
            nextTickAtMs = null,
            reason = if (counted) reason else "$reason(ad_not_counted)"
        )
    }

    // save cur signature, not count
    private fun adopt(s: PackageState, sig: String, now: Long) {
        s.committed = sig
        s.committedAt = now
        s.candidate = null
        s.history.remove(sig)
        s.history.add(sig)
        while (s.history.size > historySize) {
            val oldest = s.history.iterator()
            oldest.next()
            oldest.remove()
        }
    }

    // just show, not count
    private fun show(reason: String, nextTick: Long? = null) =
        CountDecision(showCounter = true, hideCounter = false, countNewReel = false, nextTickAtMs = nextTick, reason = reason)
}
