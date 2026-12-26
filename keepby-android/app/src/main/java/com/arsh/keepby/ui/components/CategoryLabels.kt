package com.arsh.keepby.ui.components

import androidx.annotation.StringRes
import com.arsh.keepby.R
import com.arsh.keepby.core.model.CaptureCategory

@get:StringRes
internal val CaptureCategory.labelRes: Int
    get() = when (this) {
        CaptureCategory.RETURN_REFUND -> R.string.cat_return
        CaptureCategory.WARRANTY -> R.string.cat_warranty
        CaptureCategory.EVENT_TICKET -> R.string.cat_event
        CaptureCategory.TEMP_CODE -> R.string.cat_temp
        CaptureCategory.BILL -> R.string.cat_bill
        CaptureCategory.SUBSCRIPTION -> R.string.cat_subscription
        CaptureCategory.COUPON -> R.string.cat_coupon
        CaptureCategory.REMINDER -> R.string.cat_reminder
    }
