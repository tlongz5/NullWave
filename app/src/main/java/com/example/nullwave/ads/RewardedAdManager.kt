package com.example.nullwave.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.nullwave.BuildConfig
import com.example.nullwave.utils.logd
import com.example.nullwave.utils.logw
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object RewardedAdManager {
    private const val TAG = "RewardedAdManager"

    // Debug builds use Google's official test unit ID; release builds use the production AdMob unit ID.
    private val rewardedAdUnitId: String
        get() = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID

    private var rewardedAd: RewardedAd? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isMobileAdsInitializeCalled = AtomicBoolean(false)
    private var initialized = false
    private val pendingInitActions = mutableListOf<() -> Unit>()
    private var activeShowToken: Any? = null

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /**
     * Checks UMP consent status, shows the consent form if required (e.g. EEA/UK/CH),
     * and initializes MobileAds only when [canRequestAds] is true.
     * Should only be called from user-facing Activity, never from the AccessibilityService.
     */
    fun initWithConsent(activity: Activity) {
        val appContext = activity.applicationContext
        val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)
        refreshPrivacyOptionsStatus(appContext)
        val params = ConsentRequestParameters.Builder().build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                refreshPrivacyOptionsStatus(appContext)
                if (!activity.isFinishing && !activity.isDestroyed) {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { loadAndShowError ->
                        if (loadAndShowError != null) {
                            logw(TAG) { "UMP consent form notice: ${loadAndShowError.message}" }
                        }
                        refreshPrivacyOptionsStatus(appContext)
                        if (consentInfo.canRequestAds()) {
                            startAdMob(appContext)
                        }
                    }
                } else if (consentInfo.canRequestAds()) {
                    startAdMob(appContext)
                }
            },
            { requestError ->
                logw(TAG) { "UMP consent update failed: ${requestError.message}" }
                refreshPrivacyOptionsStatus(appContext)
                if (consentInfo.canRequestAds()) {
                    startAdMob(appContext)
                }
            }
        )

        // Fast path on repeat app opens when consent is already cached.
        if (consentInfo.canRequestAds()) {
            startAdMob(appContext)
        }
    }

    fun canRequestAds(context: Context): Boolean = runCatching {
        UserMessagingPlatform.getConsentInformation(context.applicationContext).canRequestAds()
    }.getOrDefault(false)

    fun isPrivacyOptionsRequired(context: Context): Boolean = runCatching {
        UserMessagingPlatform.getConsentInformation(context.applicationContext)
            .privacyOptionsRequirementStatus == PrivacyOptionsRequirementStatus.REQUIRED
    }.getOrDefault(false)

    fun refreshPrivacyOptionsStatus(context: Context) {
        _privacyOptionsRequired.value = isPrivacyOptionsRequired(context)
    }

    fun showPrivacyForm(activity: Activity, onDismissed: () -> Unit = {}) {
        val appContext = activity.applicationContext
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                logw(TAG) { "UMP privacy options form notice: ${formError.message}" }
            }
            refreshPrivacyOptionsStatus(appContext)
            if (canRequestAds(appContext)) {
                startAdMob(appContext)
            }
            onDismissed()
        }
    }

    private fun startAdMob(appContext: Context, onInitialized: (() -> Unit)? = null) {
        mainHandler.post {
            if (initialized) {
                onInitialized?.invoke()
                return@post
            }
            if (onInitialized != null) {
                pendingInitActions.add(onInitialized)
            }
        }
        if (isMobileAdsInitializeCalled.getAndSet(true)) return

        initScope.launch {
            MobileAds.initialize(appContext) {
                mainHandler.post {
                    initialized = true
                    val actions = pendingInitActions.toList()
                    pendingInitActions.clear()
                    if (actions.isEmpty()) {
                        preload(appContext)
                    } else {
                        actions.forEach { it() }
                        if (rewardedAd == null) preload(appContext)
                    }
                }
            }
        }
    }

    fun preload(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (!initialized || !canRequestAds(appContext)) return@post
            if (rewardedAd != null || _isLoading.value) return@post
            _isLoading.value = true
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                rewardedAdUnitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        logd(TAG) { "RewardedAd loaded successfully" }
                        rewardedAd = ad
                        _isLoading.value = false
                        _isAdReady.value = true
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        logw(TAG) { "RewardedAd failed to load: ${loadAdError.message}" }
                        rewardedAd = null
                        _isLoading.value = false
                        _isAdReady.value = false
                    }
                }
            )
        }
    }

    fun cancelPendingShow(requestToken: Any?) {
        mainHandler.post {
            if (requestToken != null && activeShowToken === requestToken) {
                activeShowToken = null
            }
        }
    }

    fun showRewardedAd(
        activity: Activity?,
        requestToken: Any? = null,
        isRequestActive: () -> Boolean = { true },
        onPersistReward: () -> Unit,
        onAdDismissedAfterReward: () -> Unit = {},
        onAdClosedWithoutReward: () -> Unit = {},
        onAdFailed: () -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onAdFailed()
            return
        }
        val appContext = activity.applicationContext
        if (!canRequestAds(appContext)) {
            initWithConsent(activity)
            onAdFailed()
            return
        }
        mainHandler.post {
            activeShowToken = requestToken
            if (!initialized) {
                startAdMob(appContext) {
                    if (!isRequestActive() || (requestToken != null && activeShowToken !== requestToken)) {
                        return@startAdMob
                    }
                    if (activity.isFinishing || activity.isDestroyed) {
                        onAdFailed()
                        return@startAdMob
                    }
                    val readyAd = rewardedAd
                    if (readyAd != null) {
                        presentAd(
                            activity = activity,
                            ad = readyAd,
                            onPersistReward = onPersistReward,
                            onAdDismissedAfterReward = onAdDismissedAfterReward,
                            onAdClosedWithoutReward = onAdClosedWithoutReward,
                            onAdFailed = onAdFailed
                        )
                    } else {
                        loadAndShow(
                            activity = activity,
                            requestToken = requestToken,
                            isRequestActive = isRequestActive,
                            onPersistReward = onPersistReward,
                            onAdDismissedAfterReward = onAdDismissedAfterReward,
                            onAdClosedWithoutReward = onAdClosedWithoutReward,
                            onAdFailed = onAdFailed
                        )
                    }
                }
                return@post
            }

            val currentAd = rewardedAd
            if (currentAd != null) {
                presentAd(
                    activity = activity,
                    ad = currentAd,
                    onPersistReward = onPersistReward,
                    onAdDismissedAfterReward = onAdDismissedAfterReward,
                    onAdClosedWithoutReward = onAdClosedWithoutReward,
                    onAdFailed = onAdFailed
                )
                return@post
            }

            loadAndShow(
                activity = activity,
                requestToken = requestToken,
                isRequestActive = isRequestActive,
                onPersistReward = onPersistReward,
                onAdDismissedAfterReward = onAdDismissedAfterReward,
                onAdClosedWithoutReward = onAdClosedWithoutReward,
                onAdFailed = onAdFailed
            )
        }
    }

    private fun loadAndShow(
        activity: Activity,
        requestToken: Any?,
        isRequestActive: () -> Boolean,
        onPersistReward: () -> Unit,
        onAdDismissedAfterReward: () -> Unit,
        onAdClosedWithoutReward: () -> Unit,
        onAdFailed: () -> Unit
    ) {
        _isLoading.value = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            activity.applicationContext,
            rewardedAdUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    _isLoading.value = false
                    rewardedAd = ad
                    _isAdReady.value = true
                    val stillSameRequest = isRequestActive() &&
                        (requestToken == null || activeShowToken === requestToken)
                    if (!stillSameRequest) {
                        logd(TAG) { "RewardedAd loaded after caller left; keeping cached" }
                        return
                    }
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        presentAd(
                            activity = activity,
                            ad = ad,
                            onPersistReward = onPersistReward,
                            onAdDismissedAfterReward = onAdDismissedAfterReward,
                            onAdClosedWithoutReward = onAdClosedWithoutReward,
                            onAdFailed = onAdFailed
                        )
                    } else {
                        activeShowToken = null
                        onAdFailed()
                    }
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    logw(TAG) { "On-demand RewardedAd failed: ${loadAdError.message}" }
                    _isLoading.value = false
                    rewardedAd = null
                    _isAdReady.value = false
                    val stillSameRequest = isRequestActive() &&
                        (requestToken == null || activeShowToken === requestToken)
                    if (stillSameRequest) {
                        activeShowToken = null
                        onAdFailed()
                    }
                }
            }
        )
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        onPersistReward: () -> Unit,
        onAdDismissedAfterReward: () -> Unit,
        onAdClosedWithoutReward: () -> Unit,
        onAdFailed: () -> Unit
    ) {
        var rewardPersisted = false
        rewardedAd = null
        _isAdReady.value = false
        activeShowToken = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                logd(TAG) { "RewardedAd dismissed, rewardPersisted=$rewardPersisted" }
                preload(activity.applicationContext)
                if (rewardPersisted) {
                    onAdDismissedAfterReward()
                } else {
                    onAdClosedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                logw(TAG) { "RewardedAd failed to show: ${adError.message}" }
                preload(activity.applicationContext)
                if (rewardPersisted) {
                    onAdDismissedAfterReward()
                } else {
                    onAdFailed()
                }
            }
        }

        // Persist the reward immediately when the SDK confirms eligibility so process/UI loss cannot drop it.
        ad.show(activity) { rewardItem ->
            logd(TAG) { "User earned reward: ${rewardItem.amount} ${rewardItem.type}" }
            if (!rewardPersisted) {
                rewardPersisted = true
                onPersistReward()
            }
        }
    }
}
