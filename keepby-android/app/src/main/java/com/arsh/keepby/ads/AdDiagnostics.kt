package com.arsh.keepby.ads

import android.util.Log
import com.arsh.keepby.BuildConfig
import com.google.android.libraries.ads.mobile.sdk.common.AdValue

/** Inspect sample callbacks in Logcat. Never send or persist receipt, user or device data. */
internal fun reportTestPayment(format: String, value: AdValue) {
    if (BuildConfig.DEBUG) {
        Log.d("KeepByAds", "Test $format · ${value.valueMicros} micros ${value.currencyCode} · ${value.precisionType}")
    }
}
