package com.example.nullwave.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RewardedAdManager {
    private const val TAG = "RewardedAdManager"

    // Official Google AdMob Test Rewarded Ad Unit ID
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    private var rewardedAd: RewardedAd? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    fun preload(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (rewardedAd != null || _isLoading.value) return@post
            _isLoading.value = true
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                TEST_REWARDED_AD_UNIT_ID,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        Log.d(TAG, "RewardedAd loaded successfully")
                        rewardedAd = ad
                        _isLoading.value = false
                        _isAdReady.value = true
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        Log.w(TAG, "RewardedAd failed to load: ${loadAdError.message}")
                        rewardedAd = null
                        _isLoading.value = false
                        _isAdReady.value = false
                    }
                }
            )
        }
    }

    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onAdClosedWithoutReward: () -> Unit = {},
        onFallbackRequired: () -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onFallbackRequired()
            return
        }

        val currentAd = rewardedAd
        if (currentAd != null) {
            presentAd(activity, currentAd, onRewardEarned, onAdClosedWithoutReward, onFallbackRequired)
            return
        }

        // Try loading on-demand if not preloaded yet
        _isLoading.value = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            activity.applicationContext,
            TEST_REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    _isLoading.value = false
                    rewardedAd = ad
                    _isAdReady.value = true
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        presentAd(activity, ad, onRewardEarned, onAdClosedWithoutReward, onFallbackRequired)
                    } else {
                        onFallbackRequired()
                    }
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w(TAG, "On-demand RewardedAd failed: ${loadAdError.message}, using fallback short ad")
                    _isLoading.value = false
                    rewardedAd = null
                    _isAdReady.value = false
                    onFallbackRequired()
                }
            }
        )
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        onRewardEarned: () -> Unit,
        onAdClosedWithoutReward: () -> Unit,
        onFallbackRequired: () -> Unit
    ) {
        var rewardGranted = false
        rewardedAd = null
        _isAdReady.value = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "RewardedAd dismissed, rewardGranted=$rewardGranted")
                preload(activity.applicationContext)
                if (rewardGranted) {
                    onRewardEarned()
                } else {
                    onAdClosedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "RewardedAd failed to show: ${adError.message}")
                preload(activity.applicationContext)
                onFallbackRequired()
            }
        }

        ad.show(activity) { rewardItem ->
            Log.d(TAG, "User earned reward: ${rewardItem.amount} ${rewardItem.type}")
            rewardGranted = true
        }
    }
}
