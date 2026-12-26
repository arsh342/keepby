package com.arsh.keepby

import android.app.Application
import com.arsh.keepby.core.di.AppContainer

/**
 * Application entry point for KeepBy (com.arsh.keepby).
 * Responsibilities:
 * 1. Instantiate manual DI AppContainer (zero Hilt/Dagger reflection overhead).
 * 2. Create notification channels on API 26+.
 * 3. Schedule periodic daily digest + status-transition WorkManager jobs.
 *
 * Note: GMA Next-Gen MobileAds.initialize() runs on a background coroutine after UMP consent
 * state is checked in MainActivity (see docs/06_ADMOB_AND_PLAY_COMPLIANCE.md).
 */
class KeepByApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.arsh.keepby.widget.WeekWidget.observeIfPinned(this)
        container.notificationHelper.createChannels()
        container.alertScheduler.ensureDailyDigestScheduled()
    }
}
