package com.arsh.keepby.domain.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.prefs.UserPrefsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Policy-safe reminder scheduling via WorkManager 2.12.0 (omits USE_EXACT_ALARM completely).
 * Transitions captures deterministically through ACTIVE -> EXPIRING_SOON -> EXPIRED -> PURGE_QUEUED
 * and fires deduplicated alerts tracked via the reminder_stage_sent bitmask.
 *
 * Scheduling: one unique periodic sweep every 12h, initial delay aligned so a run
 * targets the user-configured digest time (see [DigestSchedule]). Deadline
 * alerts use every sweep; the daily digest notification is posted at most once per
 * local day, at the first sweep at/after the configured time (gated in the worker
 * via UserPrefsStore.lastDigestDateKey). Disabling the digest keeps the sweep for
 * deadline alerts and only suppresses the digest post.
 */
class AlertScheduler(
    private val context: Context,
    private val prefsStore: UserPrefsStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Reads the configured digest time and enqueues the sweep if not already scheduled. */
    fun ensureDailyDigestScheduled() {
        scope.launch {
            val prefs = prefsStore.snapshot()
            enqueueSweep(prefs.digestHour, prefs.digestMinute, ExistingPeriodicWorkPolicy.KEEP)
        }
    }

    fun ensureDailyDigestScheduled(hour: Int, minute: Int) {
        enqueueSweep(hour, minute, ExistingPeriodicWorkPolicy.KEEP)
    }

    /** Re-aligns the sweep after the user changes digest hour/minute in Settings. */
    fun rescheduleDailyDigest(hour: Int, minute: Int) {
        enqueueSweep(hour, minute, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
    }

    private fun enqueueSweep(hour: Int, minute: Int, policy: ExistingPeriodicWorkPolicy) {
        val delayMs = DigestSchedule.initialDelayMs(System.currentTimeMillis(), hour, minute)
        val work = PeriodicWorkRequestBuilder<ExpirySweepWorker>(12, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_DAILY_SWEEP,
            policy,
            work,
        )
    }

    fun triggerImmediateSweep() {
        val work = OneTimeWorkRequestBuilder<ExpirySweepWorker>().build()
        WorkManager.getInstance(context).enqueue(work)
    }

    companion object {
        const val UNIQUE_DAILY_SWEEP = "keepby_daily_expiry_sweep"
        const val STAGE_RETURN_72H = 0x01
        const val STAGE_RETURN_24H = 0x02
        const val STAGE_WARRANTY_14D = 0x04
        const val STAGE_EVENT_24H = 0x08
        const val STAGE_CUSTOM = 0x20
        const val STAGE_EXPIRED_PURGE = 0x10
    }
}

class ExpirySweepWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    // A save or permission change can enqueue a sweep while periodic work is running.
    // Serialize the read/post/mark sequence in KeepBy's single application process.
    private companion object {
        val sweepMutex = Mutex()
    }

    override suspend fun doWork(): Result = sweepMutex.withLock { sweep() }

    private suspend fun sweep(): Result {
        val container = (applicationContext as? KeepByApp)?.container ?: return Result.retry()
        val repo = container.repository
        val notifier = container.notificationHelper
        val now = container.clock.nowEpochMs()
        val prefs = container.prefsStore.snapshot()
        val captures = repo.listForSweep()
        var expiringCount = 0
        var expiredCount = 0
        var reclaimableBytes = 0L

        for (entity in captures) {
            val expiry = entity.expiryEpochMs ?: continue
            val category = runCatching { CaptureCategory.valueOf(entity.category) }
                .getOrDefault(CaptureCategory.RETURN_REFUND)
            val currentStatus = runCatching { CaptureStatus.valueOf(entity.status) }
                .getOrDefault(CaptureStatus.ACTIVE)
            val nextStatus = DeadlinePolicy.status(category, expiry, now)
            var stageMask = entity.reminderStageSent
            val stage = if (category.customAlert) {
                if (reminderDue(expiry, now, entity.leadDays ?: 1)) AlertScheduler.STAGE_CUSTOM else 0
            } else DeadlinePolicy.stage(category, expiry, entity.eventStartEpochMs, now)
            if (stage != 0 && stageMask and stage == 0) {
                val date = Formatters.formatShortDate(expiry)
                val (title, body) = when (stage) {
                    AlertScheduler.STAGE_CUSTOM -> when (category) {
                        CaptureCategory.SUBSCRIPTION -> "Subscription renewal" to "Renews on $date."
                        CaptureCategory.BILL -> "Bill reminder" to "Due on $date."
                        CaptureCategory.COUPON -> "Coupon reminder" to "Use by $date."
                        else -> "Reminder" to "Due on $date."
                    }
                    AlertScheduler.STAGE_WARRANTY_14D -> "Warranty ending soon" to "Expires on $date."
                    AlertScheduler.STAGE_EVENT_24H -> "Upcoming event" to "Your ticket is ready in KeepBy."
                    AlertScheduler.STAGE_RETURN_24H -> "Final 24h" to "Return window closes $date."
                    else -> "Closing in 3 days" to "Return window closes $date."
                }
                val posted = container.prefsStore.withLockSetting { locked ->
                    notifier.postDeadlineAlert(
                        abs(entity.id.hashCode()), entity.id,
                        if (locked) "KeepBy reminder" else "$title: ${entity.title}",
                        if (locked) "Unlock KeepBy to view details" else body,
                    )
                }
                if (posted) {
                    stageMask = stageMask or stage
                }
            }
            if (entity.triageAfterMs == null) {
                when (nextStatus) {
                    CaptureStatus.EXPIRING_SOON -> expiringCount++
                    CaptureStatus.EXPIRED, CaptureStatus.PURGE_QUEUED -> {
                        expiredCount++
                        reclaimableBytes += entity.fileSizeBytes
                    }
                    else -> Unit
                }
            }

            if (nextStatus != currentStatus || stageMask != entity.reminderStageSent) {
                repo.updateSweepState(entity, nextStatus, stageMask)
            }
        }

        val digestDue = prefs.digestEnabled &&
            (expiringCount > 0 || expiredCount > 0) &&
            DigestSchedule.isDigestDue(
                nowEpochMs = now,
                hour = prefs.digestHour,
                minute = prefs.digestMinute,
                lastDigestDateKey = prefs.lastDigestDateKey,
            )
        if (digestDue) {
            val parts = buildList {
                if (expiringCount > 0) add("$expiringCount expiring soon")
                if (expiredCount > 0) add("$expiredCount ready for cleanup")
                if (reclaimableBytes > 0L) add("${Formatters.formatBytes(reclaimableBytes)} reclaimable")
            }
            val posted = container.prefsStore.withLockSetting { locked ->
                notifier.postDailyDigest(
                    title = "KeepBy daily summary",
                    route = digestRoute(expiringCount),
                    body = if (locked) "Unlock KeepBy to view details" else parts.joinToString(" • "),
                )
            }
            if (posted) container.prefsStore.setLastDigestDateKey(DigestSchedule.todayKey(now))
        }

        return Result.success()
    }
}
