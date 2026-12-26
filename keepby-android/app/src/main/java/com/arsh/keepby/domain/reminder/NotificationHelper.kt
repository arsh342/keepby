package com.arsh.keepby.domain.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.arsh.keepby.MainActivity
import com.arsh.keepby.R

class NotificationHelper(private val context: Context) {
    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val deadlineChannel = NotificationChannel(
            CHANNEL_DEADLINES,
            context.getString(R.string.channel_deadlines_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_deadlines_desc)
        }
        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_digest_desc)
        }
        mgr.createNotificationChannels(listOf(deadlineChannel, digestChannel))
    }

    fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun channelEnabled(id: String): Boolean {
        val manager = NotificationManagerCompat.from(context)
        return canPostNotifications() && manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 26 || manager.getNotificationChannel(id)?.importance != NotificationManager.IMPORTANCE_NONE)
    }

    fun postDeadlineAlert(notificationId: Int, captureId: String, title: String, body: String,
        expiry: Long, stage: Int, snoozeHours: Int,
    ): Boolean {
        if (!canPostNotifications()) return false
        val notification = deadlineNotification(notificationId, captureId, title, body, expiry, stage, snoozeHours)
        return post(notificationId, notification, CHANNEL_DEADLINES)
    }

    internal fun deadlineNotification(
        notificationId: Int, captureId: String, title: String, body: String,
        expiry: Long, stage: Int, snoozeHours: Int,
    ): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_DETAIL)
            putExtra(EXTRA_CAPTURE_ID, captureId)
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_DEADLINES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .apply {
                if (snoozeHours > 0) {
                    fun action(done: Boolean) = ReminderAction.pending(context, captureId, expiry, stage, done)
                    if (expiry - System.currentTimeMillis() > snoozeHours * 3_600_000L) {
                        addAction(0, "Snooze ${snoozeHours}h", action(false))
                    }
                    addAction(0, "Done", action(true))
                }
            }
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
    }

    fun postDailyDigest(title: String, body: String, route: String, id: Int = DIGEST_NOTIFICATION_ID): Boolean {
        if (!canPostNotifications()) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, route)
        }
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        return post(id, notification, CHANNEL_DIGEST)
    }

    private fun post(id: Int, notification: android.app.Notification, channel: String): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!channelEnabled(channel)) return false
        return try {
            manager.notify(id, notification)
            true
        } catch (_: SecurityException) {
            // Permission can change between the check and the binder call.
            false
        }
    }

    companion object {
        const val CHANNEL_DEADLINES = "keepby_deadlines"
        const val CHANNEL_DIGEST = "keepby_digest"
        const val WEEKLY_NOTIFICATION_ID = 9002
        const val DIGEST_NOTIFICATION_ID = 9001
        const val EXTRA_OPEN_ROUTE = "keepby_open_route"
        const val EXTRA_CAPTURE_ID = "keepby_capture_id"
        const val ROUTE_ADD = "add"
        const val ROUTE_CALENDAR = "calendar"
        const val ROUTE_VAULT = "vault"
        const val ROUTE_INSIGHTS = "insights"
        const val ROUTE_HOME = "home"
        const val ROUTE_DETAIL = "detail"
        const val ROUTE_TRIAGE = "triage"
    }
}
