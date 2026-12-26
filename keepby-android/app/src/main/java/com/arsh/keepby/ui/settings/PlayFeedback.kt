package com.arsh.keepby.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.arsh.keepby.BuildConfig
import com.google.android.play.core.review.ReviewManagerFactory
import java.time.LocalDate

internal object PlayFeedback {
    fun share(context: Context) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "KeepBy helps me remember returns, warranties and bills. https://keepbyapp.vercel.app/")
        }
        context.startActivity(Intent.createChooser(send, "Share KeepBy"))
    }

    fun afterSave(activity: Activity) {
        if (BuildConfig.DEBUG || activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences("play_review", Context.MODE_PRIVATE)
        val today = LocalDate.now().toEpochDay()
        val first = prefs.getLong("first", today)
        val count = prefs.getInt("saves", 0) + 1
        val due = count >= 5 && today - first >= 3 && today - prefs.getLong("last", 0) >= 120
        prefs.edit {
            putLong("first", first)
            putInt("saves", if (due) 0 else count)
            if (due) putLong("last", today)
        }
        if (!due) return
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnSuccessListener(activity) { info ->
            if (!activity.isFinishing && !activity.isDestroyed && activity.hasWindowFocus()) {
                manager.launchReviewFlow(activity, info)
            }
        }
    }
}
