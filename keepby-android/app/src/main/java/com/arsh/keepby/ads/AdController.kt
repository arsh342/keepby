package com.arsh.keepby.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.arsh.keepby.BuildConfig
import com.arsh.keepby.core.model.RewardPlacement
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Abstraction separating cooldown/reward business rules from GMA Next-Gen SDK bindings.
 * Allows unit testing ad policy caps and verifying exact ads-mobile-sdk:1.7.0 overloads on sync.
 */
interface AdSdkGateway {
    fun initialize(appId: String, onReady: () -> Unit)
    fun preloadInterstitial(adUnitId: String, onStateChanged: (Boolean) -> Unit)
    fun preloadRewarded(adUnitId: String, onStateChanged: (Boolean) -> Unit)
    fun preloadAppOpen(adUnitId: String, onStateChanged: (Boolean) -> Unit)
    fun showInterstitial(activity: Activity, onDismissed: () -> Unit)
    fun showRewarded(activity: Activity, placement: RewardPlacement, onRewardEarned: () -> Unit, onDismissedWithoutReward: () -> Unit)
    fun showAppOpen(activity: Activity, onDismissed: () -> Unit)
}

/**
 * Default GMA Next-Gen SDK (ads-mobile-sdk 1.7.0) adapter.
 * Initialize strictly on Dispatchers.IO before any ad load (see [AdController]).
 * Load/show always run on the main thread; each loaded ad is single-use and is
 * cleared before showing. Rewarded completion is reported only on dismissal,
 * after the reward listener has fired — never on load/show failure.
 */
class GmaNextGenGateway(private val appContext: Context) : AdSdkGateway {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var appOpenAd: AppOpenAd? = null

    private fun postToMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }

    override fun initialize(appId: String, onReady: () -> Unit) {
        val config = InitializationConfig.Builder(appId).build()
        MobileAds.initialize(appContext, config) {
            onReady()
        }
    }

    override fun preloadInterstitial(adUnitId: String, onStateChanged: (Boolean) -> Unit) {
        if (interstitialAd != null) {
            onStateChanged(true)
            return
        }
        postToMain {
            InterstitialAd.load(
                AdRequest.Builder(adUnitId).build(),
                object : AdLoadCallback<InterstitialAd> {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        onStateChanged(true)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        interstitialAd = null
                        onStateChanged(false)
                    }
                },
            )
        }
    }

    override fun preloadRewarded(adUnitId: String, onStateChanged: (Boolean) -> Unit) {
        if (rewardedAd != null) {
            onStateChanged(true)
            return
        }
        postToMain {
            RewardedAd.load(
                AdRequest.Builder(adUnitId).build(),
                object : AdLoadCallback<RewardedAd> {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        onStateChanged(true)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        rewardedAd = null
                        onStateChanged(false)
                    }
                },
            )
        }
    }

    override fun preloadAppOpen(adUnitId: String, onStateChanged: (Boolean) -> Unit) {
        if (appOpenAd != null) {
            onStateChanged(true)
            return
        }
        postToMain {
            AppOpenAd.load(
                AdRequest.Builder(adUnitId).build(),
                object : AdLoadCallback<AppOpenAd> {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        appOpenAd = ad
                        onStateChanged(true)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        appOpenAd = null
                        onStateChanged(false)
                    }
                },
            )
        }
    }

    override fun showInterstitial(activity: Activity, onDismissed: () -> Unit) {
        val ad = interstitialAd ?: run {
            onDismissed()
            return
        }
        interstitialAd = null
        var completed = false
        fun completeOnce() {
            if (completed) return
            completed = true
            onDismissed()
        }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdImpression() = PlacementReport.impression(activity, "Cleanup · interstitial")
            override fun onAdPaid(value: AdValue) = PlacementReport.paid(activity, "Cleanup · interstitial", value)

            override fun onAdDismissedFullScreenContent() = completeOnce()

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = completeOnce()
        }
        postToMain {
            runCatching { ad.show(activity) }.onFailure { completeOnce() }
        }
    }

    override fun showRewarded(
        activity: Activity,
        placement: RewardPlacement,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
    ) {
        // Never grant a reward when no ad is loaded (see docs/03_LOW_LEVEL_DESIGN.md).
        val ad = rewardedAd ?: run {
            onDismissedWithoutReward()
            return
        }
        rewardedAd = null
        var rewardEarned = false
        var completed = false
        fun completeOnce() {
            if (completed) return
            completed = true
            if (rewardEarned) {
                PlacementReport.reward(activity, "Reward · ${placement.title}")
                onRewardEarned()
            } else onDismissedWithoutReward()
        }
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdImpression() = PlacementReport.impression(activity, "Reward · ${placement.title}")
            override fun onAdPaid(value: AdValue) = PlacementReport.paid(activity, "Reward · ${placement.title}", value)

            override fun onAdDismissedFullScreenContent() = completeOnce()

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = completeOnce()
        }
        postToMain {
            runCatching {
                ad.show(
                    activity,
                    object : OnUserEarnedRewardListener {
                        override fun onUserEarnedReward(reward: RewardItem) {
                            rewardEarned = true
                        }
                    },
                )
            }.onFailure { completeOnce() }
        }
    }

    override fun showAppOpen(activity: Activity, onDismissed: () -> Unit) {
        val ad = appOpenAd ?: run {
            onDismissed()
            return
        }
        appOpenAd = null
        var completed = false
        fun completeOnce() {
            if (completed) return
            completed = true
            onDismissed()
        }
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdImpression() = PlacementReport.impression(activity, "Resume · app open")
            override fun onAdPaid(value: AdValue) = PlacementReport.paid(activity, "Resume · app open", value)

            override fun onAdDismissedFullScreenContent() = completeOnce()

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = completeOnce()
        }
        postToMain {
            runCatching { ad.show(activity) }.onFailure { completeOnce() }
        }
    }
}

/**
 * Policy-enforcing AdMob controller.
 * Rules:
 * - ConsentManager.canRequestAds must be true before initialization.
 * - Interstitials enforce 240s cooldown and never run on first install session.
 * - App Open ads skip first install launch and cap at 2/day.
 * - Rewarded ads never grant value on ad load failure; show retry prompt instead.
 */
class AdController(
    @Suppress("UnusedPrivateProperty") private val appContext: Context,
    private val consentManager: ConsentManager,
    private val prefsStore: UserPrefsStore,
    private val clock: ClockProvider,
    private val gateway: AdSdkGateway,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initStarted = false

    @Volatile var allowAppOpen = false
    @Volatile private var returningUser = false

    init {
        scope.launch { returningUser = prefsStore.snapshot().onboardingCompleted }
    }

    private val _sdkReady = MutableStateFlow(false)
    val sdkReady: StateFlow<Boolean> = _sdkReady.asStateFlow()

    private val _rewardedReady = MutableStateFlow(false)
    val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

    private val _interstitialReady = MutableStateFlow(false)
    val interstitialReady: StateFlow<Boolean> = _interstitialReady.asStateFlow()

    private val _appOpenReady = MutableStateFlow(false)
    val appOpenReady: StateFlow<Boolean> = _appOpenReady.asStateFlow()

    fun initializeSdkIfNeeded(@Suppress("UnusedFormalParameter") activity: Activity) {
        if (!consentManager.canRequestAds) return
        if (_sdkReady.value) return preloadAll()
        if (initStarted || MobileAds.isInitialized) return
        initStarted = true
        scope.launch {
            gateway.initialize(BuildConfig.ADMOB_APP_ID) {
                _sdkReady.value = true
                preloadAll()
            }
        }
    }

    private val loading = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun preload(
        ready: MutableStateFlow<Boolean>,
        unit: String,
        load: (String, (Boolean) -> Unit) -> Unit,
        attempt: Int = 0,
    ) {
        if (!consentManager.canRequestAds || ready.value || !loading.add(unit)) return
        load(unit) { success ->
            ready.value = success
            loading.remove(unit)
            if (!success && attempt < 3) {
                scope.launch {
                    kotlinx.coroutines.delay(30_000L shl attempt)
                    preload(ready, unit, load, attempt + 1)
                }
            }
        }
    }

    fun preloadAll() {
        if (!consentManager.canRequestAds) return
        preload(_interstitialReady, BuildConfig.AD_UNIT_INTERSTITIAL, gateway::preloadInterstitial)
        preload(_rewardedReady, BuildConfig.AD_UNIT_REWARDED, gateway::preloadRewarded)
        preload(_appOpenReady, BuildConfig.AD_UNIT_APP_OPEN, gateway::preloadAppOpen)
    }

    fun tryShowInterstitial(activity: Activity, onSkipped: () -> Unit) {
        scope.launch {
            val prefs = prefsStore.snapshot()
            val lastMs = prefsStore.getLastInterstitialMs()
            val nowMs = clock.nowEpochMs()
            val allowed = consentManager.canRequestAds &&
                returningUser && prefs.onboardingCompleted &&
                _interstitialReady.value &&
                (nowMs - lastMs >= INTERSTITIAL_COOLDOWN_MS)

            if (!allowed || activity.isDestroyed || activity.isFinishing) {
                if (!activity.isDestroyed && !activity.isFinishing) activity.runOnUiThread(onSkipped)
                return@launch
            }
            prefsStore.setLastInterstitialMs(nowMs)
            activity.runOnUiThread {
                _interstitialReady.value = false
                gateway.showInterstitial(activity) {
                    preload(_interstitialReady, BuildConfig.AD_UNIT_INTERSTITIAL, gateway::preloadInterstitial)
                }
            }
        }
    }

    fun tryShowAppOpen(activity: Activity, onComplete: () -> Unit) {
        scope.launch {
            val prefs = prefsStore.snapshot()
            val todayKey = Formatters.formatIsoDateKey(clock.nowEpochMs())
            val (savedDate, savedCount) = prefsStore.getAppOpenState()
            val countToday = if (savedDate == todayKey) savedCount else 0
            val allowed = consentManager.canRequestAds &&
                returningUser && prefs.onboardingCompleted &&
                allowAppOpen && _appOpenReady.value &&
                countToday < APP_OPEN_DAILY_CAP

            if (!allowed || activity.isDestroyed || activity.isFinishing) {
                activity.runOnUiThread(onComplete)
                return@launch
            }
            prefsStore.recordAppOpen(todayKey, countToday + 1)
            activity.runOnUiThread {
                _appOpenReady.value = false
                gateway.showAppOpen(activity) {
                    preload(_appOpenReady, BuildConfig.AD_UNIT_APP_OPEN, gateway::preloadAppOpen)
                    onComplete()
                }
            }
        }
    }

    fun showRewarded(
        activity: Activity,
        placement: RewardPlacement,
        onRewardEarned: () -> Unit,
        onUnavailableOrDismissed: () -> Unit,
    ) {
        if (!consentManager.canRequestAds || !_rewardedReady.value) {
            onUnavailableOrDismissed()
            return
        }
        _rewardedReady.value = false
        gateway.showRewarded(
            activity = activity,
            placement = placement,
            onRewardEarned = {
                preload(_rewardedReady, BuildConfig.AD_UNIT_REWARDED, gateway::preloadRewarded)
                onRewardEarned()
            },
            onDismissedWithoutReward = {
                preload(_rewardedReady, BuildConfig.AD_UNIT_REWARDED, gateway::preloadRewarded)
                onUnavailableOrDismissed()
            },
        )
    }

    companion object {
        const val INTERSTITIAL_COOLDOWN_MS = 240_000L
        const val APP_OPEN_DAILY_CAP = 2
        const val FREE_BATCH_LIMIT = 5
        const val FREE_CUSTOM_RULES_LIMIT = 2
    }
}
