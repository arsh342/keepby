package com.arsh.keepby.data.repository

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import com.arsh.keepby.core.model.CaptureDraft
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.CaptureSummary
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.core.util.Formatters
import com.arsh.keepby.data.remote.RetailerRuleAliases
import com.arsh.keepby.domain.parser.RetailerRuleHint
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.db.schedule
import com.arsh.keepby.data.db.KeepByDatabase
import com.arsh.keepby.data.db.RetailerRuleEntity
import com.arsh.keepby.data.db.TriageLogEntity
import com.arsh.keepby.data.files.PrivateMediaStore
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.arsh.keepby.data.remote.RetailerRulesRemoteSource
import com.arsh.keepby.data.remote.RulesSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single source of truth coordinating Room 3 records, app-private media, DataStore, and rules JSON.
 */
class CaptureRepository(
    private val database: KeepByDatabase,
    private val mediaStore: PrivateMediaStore,
    private val prefsStore: UserPrefsStore,
    private val retailerRulesRemote: RetailerRulesRemoteSource,
    private val clock: ClockProvider,
    private val onCreated: suspend (List<CaptureEntity>) -> Unit = {},
    private val onDeadlineChanged: () -> Unit,
) {
    fun observeActiveVault(): Flow<List<CaptureEntity>> = database.captureDao().observeActiveVault()
    fun observeWarranties(): Flow<List<CaptureEntity>> = database.captureDao().observeWarranties()
    fun observeTriageQueue(): Flow<List<CaptureEntity>> = database.captureDao().observeTriageQueue()
    fun observeBytesBetween(start: Long, until: Long) = database.triageLogDao().observeBytesBetween(start, until)
    fun observeTotalBytesReclaimed(): Flow<Long> = database.triageLogDao().observeTotalBytesReclaimed()
    fun observeRecentTriageLogs(): Flow<List<TriageLogEntity>> = database.triageLogDao().observeRecentLogs()
    fun observeById(id: String): Flow<CaptureEntity?> = database.captureDao().observeById(id)
    fun observeRetailerRules(): Flow<List<RetailerRuleEntity>> = database.retailerRuleDao().observeAll()

    fun search(query: String): Flow<List<CaptureEntity>> {
        val sanitized = sanitizeFtsQuery(query)
        return if (sanitized.isBlank()) observeActiveVault() else database.captureDao().search(sanitized)
    }

    suspend fun getById(id: String): CaptureEntity? = database.captureDao().getById(id)

    suspend fun advanceRepeats(now: Long): Boolean {
        val dao = database.captureDao()
        var changed = false
        for (item in dao.elapsedRepeats(now)) {
            val expiry = item.schedule()?.nextExpiry(now) ?: continue
            val status = DeadlinePolicy.status(CaptureCategory.valueOf(item.category), expiry, now)
            if (dao.advance(item.id, expiry, status.name, now, item.updatedAtEpochMs) > 0) changed = true
        }
        return changed
    }

    suspend fun listForSweep(): List<CaptureEntity> {
        advanceRepeats(clock.nowEpochMs())
        database.captureDao().pendingRemoval().forEach { removeFiles(it) }
        database.captureDao().wakeSnoozed(clock.nowEpochMs())
        return database.captureDao().listForSweep()
    }

    suspend fun listRetailerRules(): List<RetailerRuleEntity> = database.retailerRuleDao().listAll()

    suspend fun save(entity: CaptureEntity) {
        val previous = getById(entity.id) ?: return
        val changed = previous.expiryEpochMs != entity.expiryEpochMs || previous.category != entity.category ||
            previous.eventStartEpochMs != entity.eventStartEpochMs ||
            previous.schedule() != entity.schedule() || previous.leadDays != entity.leadDays
        val next = if (changed) {
            val category = CaptureCategory.valueOf(entity.category)
            entity.copy(
                status = DeadlinePolicy.status(category, entity.expiryEpochMs, clock.nowEpochMs()).name,
                reminderStageSent = 0,
                triageAfterMs = null,
            )
        } else previous.copy(title = entity.title, notes = entity.notes, updatedAtEpochMs = entity.updatedAtEpochMs)
        val edited = next.copy(amountMinor = entity.amountMinor, currencyCode = entity.currencyCode, codeValue = entity.codeValue)
        database.captureDao().update(edited)
        if (changed) onDeadlineChanged()
    }

    suspend fun saveDrafts(drafts: List<CaptureDraft>) {
        val now = clock.nowEpochMs()
        val entities = drafts.map { draft ->
            val p = draft.parsed
            val status = DeadlinePolicy.status(p.category, p.expiryEpochMs, now)
            CaptureEntity(
                id = draft.id,
                title = p.title.trim().ifBlank { p.category.displayLabel },
                vendor = p.vendor?.trim()?.ifBlank { null },
                category = p.category.name,
                status = status.name,
                ingestSource = draft.ingestSource.name,
                repeatUnit = draft.schedule?.unit?.name,
                repeatInterval = draft.schedule?.interval,
                anchorDay = draft.schedule?.anchor?.toEpochDay(),
                leadDays = draft.leadDays,
                mediaPath = draft.mediaPath,
                thumbnailPath = draft.thumbnailPath,
                mimeType = draft.mimeType,
                fileSizeBytes = draft.fileSizeBytes,
                ocrText = draft.ocrText,
                orderId = p.orderId,
                serialOrImei = p.serialOrImei,
                codeValue = p.codeValue,
                detectedUrl = p.detectedUrl,
                amountMinor = p.amountMinor,
                currencyCode = p.currencyCode,
                purchaseEpochMs = p.purchaseEpochMs,
                expiryEpochMs = p.expiryEpochMs,
                eventStartEpochMs = p.eventStartEpochMs,
                confidence = p.confidence,
                reminderStageSent = 0,
                calendarExported = false,
                notes = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        }
        database.captureDao().upsertAll(entities)
        onDeadlineChanged()
        onCreated(entities)
        try {
            prefsStore.setOnboardingCompleted(true)
        } catch (_: java.io.IOException) {
            // The Room transaction succeeded. A future save can retry the preference.
        }
    }

    suspend fun promoteToWarranty(id: String) {
        val existing = database.captureDao().getById(id) ?: return
        if (CaptureCategory.valueOf(existing.category).customAlert) return snoozeByDays(existing)
        if (existing.category == CaptureCategory.WARRANTY.name) {
            snoozeByDays(existing)
            return
        }
        val rule = retailerRuleHints().firstOrNull { it.displayName.equals(existing.vendor, ignoreCase = true) }
        val months = rule?.warrantyMonths?.takeIf { it > 0 } ?: prefsStore.snapshot().defaultWarrantyMonths
        val purchase = existing.purchaseEpochMs ?: existing.createdAtEpochMs
        val zone = java.time.ZoneId.systemDefault()
        val end = java.time.Instant.ofEpochMilli(purchase).atZone(zone).toLocalDate().plusMonths(months.toLong())
        val expiry = DeadlinePolicy.manualDeadline(end, null, zone)
        save(existing.copy(
            category = CaptureCategory.WARRANTY.name,
            expiryEpochMs = expiry,
            eventStartEpochMs = null,
            updatedAtEpochMs = clock.nowEpochMs(),
        ))
    }

    suspend fun snoozeByDays(entity: CaptureEntity, days: Int = 7) {
        val now = clock.nowEpochMs()
        val until = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault())
            .plusDays(days.toLong()).toInstant().toEpochMilli()
        database.captureDao().snooze(entity.id, until)
    }

    suspend fun updateSweepState(entity: CaptureEntity, status: CaptureStatus, stageMask: Int) {
        database.captureDao().updateSweepState(entity.id, status.name, stageMask, clock.nowEpochMs(), entity.updatedAtEpochMs)
    }

    suspend fun markCalendarExported(id: String) {
        database.captureDao().markCalendarExported(id, clock.nowEpochMs())
    }

    suspend fun deleteAndReclaim(entity: CaptureEntity): Long {
        if (database.captureDao().markDeleted(entity.id) == 0) return 0
        return removeFiles(entity)
    }

    // Keep a hidden row until both files are gone. A later sweep retries failed deletes.
    private suspend fun removeFiles(entity: CaptureEntity): Long {
        val bytes = mediaStore.deleteFile(entity.mediaPath) + mediaStore.deleteFile(entity.thumbnailPath)
        if (!mediaStore.exists(entity.mediaPath) && !mediaStore.exists(entity.thumbnailPath)) {
            database.captureDao().hardDelete(entity.id)
        }
        if (bytes > 0) {
            val now = clock.nowEpochMs()
            database.triageLogDao().insert(TriageLogEntity(
                dateKey = Formatters.formatIsoDateKey(now),
                itemsReviewed = 1,
                itemsDeleted = 1,
                bytesReclaimed = bytes,
                completedAtEpochMs = now,
            ))
        }
        return bytes
    }

    suspend fun recordTriageSession(reviewedWithoutDeletes: Int): Int {
        val now = clock.nowEpochMs()
        val todayKey = Formatters.formatIsoDateKey(now)
        val prefs = prefsStore.snapshot()
        val nextStreak = when {
            prefs.lastTriageDate == todayKey -> prefs.currentStreak.coerceAtLeast(1)
            Formatters.isYesterday(prefs.lastTriageDate, todayKey) -> prefs.currentStreak + 1
            else -> 1
        }
        if (reviewedWithoutDeletes > 0) database.triageLogDao().insert(
            TriageLogEntity(
                dateKey = todayKey,
                itemsReviewed = reviewedWithoutDeletes,
                itemsDeleted = 0,
                bytesReclaimed = 0L,
                completedAtEpochMs = now,
            ),
        )
        prefsStore.updateStreak(nextStreak, todayKey)
        return nextStreak
    }

    suspend fun seedRetailerRulesIfEmpty() {
        val existing = database.retailerRuleDao().listAll()
        if (existing.isNotEmpty()) {
            backfillRetailerRuleAliasesIfNeeded(existing)
            return
        }
        val bundled = retailerRulesRemote.loadBundledFallback()
        val now = clock.nowEpochMs()
        database.retailerRuleDao().upsertAll(
            bundled.retailers.map {
                RetailerRuleEntity(
                    merchantKey = it.merchantKey,
                    displayName = it.displayName,
                    aliases = RetailerRuleAliases.encode(it.aliases),
                    returnDays = it.returnDays,
                    warrantyMonths = it.warrantyMonths,
                    isUserOverride = false,
                    updatedAtEpochMs = now,
                )
            },
        )
    }

    /**
     * Rows created before DB v2 have a blank aliases column (migration default).
     * Repopulate them from the bundled retailers.json by merchant key; user
     * overrides and unknown keys are left untouched.
     */
    private suspend fun backfillRetailerRuleAliasesIfNeeded(existing: List<RetailerRuleEntity>) {
        val stale = existing.filter { !it.isUserOverride && it.aliases.isBlank() }
        if (stale.isEmpty()) return
        val bundledByKey = retailerRulesRemote.loadBundledFallback().retailers
            .associateBy { it.merchantKey }
        val now = clock.nowEpochMs()
        stale.forEach { row ->
            val dto = bundledByKey[row.merchantKey] ?: return@forEach
            database.retailerRuleDao().upsert(
                row.copy(
                    aliases = RetailerRuleAliases.encode(dto.aliases),
                    updatedAtEpochMs = now,
                ),
            )
        }
    }

    /** Parser-ready rules with the full effective alias set (stored + display name + spaced key). */
    suspend fun retailerRuleHints(): List<RetailerRuleHint> =
        listRetailerRules().map { rule ->
            RetailerRuleHint(
                merchantKey = rule.merchantKey,
                displayName = rule.displayName,
                aliases = RetailerRuleAliases.effective(rule.aliases, rule.displayName, rule.merchantKey),
                returnDays = rule.returnDays,
                warrantyMonths = rule.warrantyMonths,
            )
        }

    suspend fun syncRetailerRules(): RulesSyncResult {
        val currentEtag = prefsStore.snapshot().rulesEtag
        val result = retailerRulesRemote.fetchRemoteIfChanged(currentEtag)
        if (result is RulesSyncResult.Updated) {
            val now = clock.nowEpochMs()
            val userOverrides = database.retailerRuleDao().listAll()
                .filter { it.isUserOverride }
                .map { it.merchantKey }
                .toSet()
            val toUpsert = result.payload.retailers
                .filterNot { it.merchantKey in userOverrides }
                .map {
                    RetailerRuleEntity(
                        merchantKey = it.merchantKey,
                        displayName = it.displayName,
                        aliases = RetailerRuleAliases.encode(it.aliases),
                        returnDays = it.returnDays,
                        warrantyMonths = it.warrantyMonths,
                        isUserOverride = false,
                        updatedAtEpochMs = now,
                    )
                }
            database.retailerRuleDao().upsertAll(toUpsert)
            prefsStore.setRulesEtag(result.etag)
        }
        return result
    }

    suspend fun countUserCustomRules(): Int = database.retailerRuleDao().countUserOverrides()

    suspend fun saveCustomRetailerRule(displayName: String, returnDays: Int, warrantyMonths: Int) {
        val key = displayName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        if (key.isBlank()) return
        database.retailerRuleDao().upsert(
            RetailerRuleEntity(
                merchantKey = key,
                displayName = displayName.trim(),
                aliases = RetailerRuleAliases.encode(listOf(displayName.trim())),
                returnDays = returnDays.coerceIn(1, 730),
                warrantyMonths = warrantyMonths.coerceIn(0, 120),
                isUserOverride = true,
                updatedAtEpochMs = clock.nowEpochMs(),
            ),
        )
    }

    suspend fun deleteRetailerRule(merchantKey: String) {
        database.retailerRuleDao().deleteByKey(merchantKey)
    }

    fun CaptureEntity.toSummary(): CaptureSummary = CaptureSummary(
        id = id,
        title = title,
        vendor = vendor,
        category = runCatching { CaptureCategory.valueOf(category) }.getOrDefault(CaptureCategory.RETURN_REFUND),
        status = runCatching { CaptureStatus.valueOf(status) }.getOrDefault(CaptureStatus.ACTIVE),
        thumbnailPath = thumbnailPath ?: mediaPath.takeIf { mimeType.startsWith("image/") },
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        expiryEpochMs = expiryEpochMs,
        fileSizeBytes = fileSizeBytes,
        createdAtEpochMs = createdAtEpochMs,
        eventStartEpochMs = eventStartEpochMs,
        schedule = schedule(),
    )

    fun observeActiveSummaries(): Flow<List<CaptureSummary>> =
        observeActiveVault().map { list -> list.map { it.toSummary() } }

    internal fun sanitizeFtsQuery(raw: String): String =
        raw.trim()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { "$it*" }
}