package com.arsh.keepby.ads

import android.app.Activity
import android.content.Context
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Google UMP SDK 4.0.0 consent gate. Must run requestConsentInfoUpdate on every launch.
 */
data class ConsentState(val allowed: Boolean = false, val privacyRequired: Boolean = false)

class ConsentManager(context: Context) {
    private val current = kotlinx.coroutines.flow.MutableStateFlow(ConsentState())
    val state: kotlinx.coroutines.flow.StateFlow<ConsentState> = current

    private fun refresh() {
        current.value = ConsentState(consentInformation.canRequestAds(), isPrivacyOptionsRequired)
    }

    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    val canRequestAds: Boolean
        get() = current.value.allowed

    val isPrivacyOptionsRequired: Boolean
        get() = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun requestConsentUpdate(activity: Activity, onComplete: (Boolean) -> Unit) {
        current.value = ConsentState()
        val params = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    refresh()
                    onComplete(canRequestAds)
                }
            },
            {
                refresh()
                onComplete(canRequestAds)
            },
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit) {
        current.value = current.value.copy(allowed = false)
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            refresh()
            onDismissed()
        }
    }
}
