package com.arsh.keepby.domain.reminder

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.util.Formatters
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Each action refers to one occurrence. A recurring deadline gets a fresh stage mask. */
class ReminderAction : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("capture") ?: return
        val expiry = intent.getLongExtra("expiry", 0)
        val stage = intent.getIntExtra("stage", 0)
        val done = intent.getBooleanExtra("done", false)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ExpirySweepWorker.sweepMutex.withLock {
                    val container = (context.applicationContext as KeepByApp).container
                    val prefs = container.prefsStore.snapshot()
                    val item = container.repository.getById(id) ?: return@withLock
                    if (prefs.appLockEnabled || !current(expiry, DeadlinePolicy.alertDeadline(item.expiryEpochMs, item.eventStartEpochMs), stage, item.reminderStageSent,
                            container.clock.nowEpochMs())) return@withLock
                    val manager = WorkManager.getInstance(context)
                    val key = "snooze-$id-$expiry"
                    if (done) {
                        container.repository.updateSweepState(item,
                            com.arsh.keepby.core.model.CaptureStatus.valueOf(item.status),
                            item.reminderStageSent or AlertScheduler.STAGE_DONE)
                        manager.cancelUniqueWork(key).result.get()
                    } else {
                        if (expiry - container.clock.nowEpochMs() <= prefs.snoozeHours * 3_600_000L) return@withLock
                        val work = OneTimeWorkRequestBuilder<SnoozeWorker>()
                            .setInputData(workDataOf("capture" to id, "expiry" to expiry, "mask" to item.reminderStageSent))
                            .setInitialDelay(prefs.snoozeHours.toLong(), TimeUnit.HOURS).build()
                        manager.enqueueUniqueWork(key, ExistingWorkPolicy.REPLACE, work).result.get()
                    }
                    NotificationManagerCompat.from(context).cancel(abs(id.hashCode()))
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        internal fun current(expiry: Long, actual: Long?, stage: Int, mask: Int, now: Long) =
            actual == expiry && now < expiry && stage != 0 && mask and stage == stage &&
                mask and AlertScheduler.STAGE_DONE == 0

        fun pending(context: Context, id: String, expiry: Long, stage: Int, done: Boolean): PendingIntent {
            val action = Intent(context, ReminderAction::class.java)
                .setData(Uri.Builder().scheme("keepby").authority("reminder").appendPath(id)
                    .appendPath("$expiry-$stage-$done").build())
                .putExtra("capture", id).putExtra("expiry", expiry).putExtra("stage", stage).putExtra("done", done)
            return PendingIntent.getBroadcast(context, 0, action, PendingIntent.FLAG_IMMUTABLE)
        }
    }
}

class SnoozeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = ExpirySweepWorker.sweepMutex.withLock {
        val id = inputData.getString("capture") ?: return Result.failure()
        val expiry = inputData.getLong("expiry", 0)
        val mask = inputData.getInt("mask", 0)
        val container = (applicationContext as KeepByApp).container
        val item = container.repository.getById(id) ?: return Result.success()
        val prefs = container.prefsStore.snapshot()
        if (item.leadDays == -1 || mask != item.reminderStageSent || !ReminderAction.current(expiry, DeadlinePolicy.alertDeadline(item.expiryEpochMs, item.eventStartEpochMs), mask,
                item.reminderStageSent, container.clock.nowEpochMs())) return Result.success()
        if (item.category == CaptureCategory.WARRANTY.name && prefs.warrantyLead == 0) return Result.success()
        container.prefsStore.withLockSetting { locked ->
            container.notificationHelper.postDeadlineAlert(abs(id.hashCode()), id,
                if (locked) "KeepBy reminder" else item.title,
                if (locked) "Unlock KeepBy to view details" else "Due on ${Formatters.formatShortDate(expiry)}",
                expiry, mask, if (locked) 0 else prefs.snoozeHours)
        }
        Result.success()
    }
}
