package com.arsh.keepby

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.arsh.keepby.ui.lock.LockSession
import com.arsh.keepby.ui.lock.LockedScreen
import com.arsh.keepby.ui.lock.Request
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.arsh.keepby.core.di.DeepLinkTarget
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.domain.reminder.NotificationHelper
import com.arsh.keepby.ui.home.LaunchWordmark
import com.arsh.keepby.ui.navigation.KeepByNavHost
import com.arsh.keepby.ui.theme.KeepByTheme

/**
 * Single-activity edge-to-edge host for KeepBy.
 * Handles share sheet ingestion, notification deep links, UMP consent, and GMA Next-Gen init.
 */
class MainActivity : FragmentActivity() {
    private val session by viewModels<LockSession>()
    private lateinit var prompt: BiometricPrompt
    private var lockEnabled = true
    private var consentStarted = false

    private fun authenticate(request: Request) {
        if (session.pending != null) return
        val methods = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(methods) != BiometricManager.BIOMETRIC_SUCCESS) {
            Toast.makeText(this, "Set up a screen lock in Android Settings and try again.", Toast.LENGTH_LONG).show()
            return
        }
        session.pending = request
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle(request.title).setAllowedAuthenticators(methods).build())
    }

    private var hasStartedOnce = false
    private var backgroundedAtMs = 0L

    override fun onStart() {
        super.onStart()
        com.arsh.keepby.ads.PlacementReport.visit(this)
        // App Open ads: only on foreground return after >=5min away, never on
        // first start, and never when returning directly from a share/deep-link
        // intent (AdController additionally caps at 2/day + post-onboarding).
        val wasAwayLongEnough = backgroundedAtMs > 0L &&
            System.currentTimeMillis() - backgroundedAtMs >= APP_OPEN_MIN_BACKGROUND_MS
        val isExternalReturn = intent?.action == Intent.ACTION_VIEW || intent?.action == Intent.ACTION_SEND ||
            intent?.action == Intent.ACTION_SEND_MULTIPLE ||
            intent?.hasExtra(NotificationHelper.EXTRA_OPEN_ROUTE) == true
        if (!lockEnabled && hasStartedOnce && wasAwayLongEnough && !isExternalReturn) {
            (application as KeepByApp).container.adController.tryShowAppOpen(this) {}
        }
        hasStartedOnce = true
    }

    override fun onStop() {
        backgroundedAtMs = System.currentTimeMillis()
        if (!isChangingConfigurations) session.background()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val launcherStart = savedInstanceState == null && intent.action == Intent.ACTION_MAIN &&
            !intent.hasExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
        splash.setOnExitAnimationListener { it.remove() }

        val appContainer = (application as KeepByApp).container
        prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    session.authenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    session.pending = null
                    Toast.makeText(this@MainActivity, errString, Toast.LENGTH_SHORT).show()
                }
            })
        if (savedInstanceState == null) acceptIntent(intent)

        setContent {
            // Theme switching (Settings > Theme): persisted mode drives the
            // whole app immediately; "system" follows the OS setting.
            val prefs by appContainer.prefsStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val darkTheme = when (prefs?.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            androidx.compose.runtime.SideEffect {
                lockEnabled = prefs?.appLockEnabled != false
                if (lockEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !darkTheme
                bars.isAppearanceLightNavigationBars = !darkTheme
            }
            KeepByTheme(darkTheme = darkTheme) {
                val holder = rememberSaveableStateHolder()
                val settings = prefs ?: run {
                    if (launcherStart) LaunchWordmark(target = null) { 0f }
                    return@KeepByTheme
                }
                if (settings.appLockEnabled && !session.unlocked) {
                    LockedScreen { authenticate(Request.OPEN) }
                } else {
                    LaunchedEffect(Unit) {
                        if (!consentStarted) {
                            consentStarted = true
                            appContainer.consentManager.requestConsentUpdate(this@MainActivity) { allowed ->
                                if (allowed) appContainer.adController.initializeSdkIfNeeded(this@MainActivity)
                            }
                        }
                    }
                    holder.SaveableStateProvider("session") {
                        KeepByNavHost(
                            container = appContainer,
                            animateLaunch = launcherStart && !settings.appLockEnabled,
                            onAppLock = { enable -> authenticate(if (enable) Request.ENABLE else Request.DISABLE) },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptIntent(intent)
    }

    private fun acceptIntent(intent: Intent) {
        val appContainer = (application as KeepByApp).container
        extractSharedUris(intent).takeIf { it.isNotEmpty() }?.let { uris ->
            appContainer.pendingIngestQueue.emit(uris, IngestSource.SHARE_SHEET)
        }
        forwardDeepLink(intent, appContainer)
    }

    private fun forwardDeepLink(intent: Intent?, appContainer: com.arsh.keepby.core.di.AppContainer) {
        val route = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE) ?: return
        val captureId = intent.getStringExtra(NotificationHelper.EXTRA_CAPTURE_ID)
        appContainer.pendingDeepLink.emit(DeepLinkTarget(route = route, captureId = captureId))
    }

    @Suppress("DEPRECATION")
    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val streams = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            else -> return emptyList()
        }
        return streams.ifEmpty {
            intent.clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }.orEmpty()
        }.filter { it.scheme == "content" && it.authority?.startsWith(packageName) == false }.distinct()
    }

    private companion object {
        const val APP_OPEN_MIN_BACKGROUND_MS = 5 * 60_000L
    }
}
