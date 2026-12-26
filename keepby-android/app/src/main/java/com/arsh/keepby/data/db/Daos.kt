package com.arsh.keepby.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CaptureDao {
    @Query(
        "SELECT * FROM captures WHERE status != 'DELETED' " +
            "ORDER BY CASE WHEN expiry_epoch_ms IS NULL THEN 1 ELSE 0 END, expiry_epoch_ms ASC"
    )
    fun observeActiveVault(): Flow<List<CaptureEntity>>

    @Query("SELECT * FROM captures WHERE category = 'WARRANTY' AND status != 'DELETED' ORDER BY expiry_epoch_ms ASC")
    fun observeWarranties(): Flow<List<CaptureEntity>>

    @Query(
        "SELECT * FROM captures WHERE status IN ('EXPIRING_SOON', 'EXPIRED', 'PURGE_QUEUED') " +
            "AND (ingest_source != 'MANUAL' OR status != 'EXPIRING_SOON') " +
            "AND repeat_unit IS NULL AND triage_after_ms IS NULL ORDER BY expiry_epoch_ms ASC"
    )
    fun observeTriageQueue(): Flow<List<CaptureEntity>>

    @Query("SELECT * FROM captures WHERE status != 'DELETED' AND status != 'DRAFT'")
    suspend fun listForSweep(): List<CaptureEntity>

    @Query("SELECT * FROM captures WHERE id = :id AND status != 'DELETED' LIMIT 1")
    suspend fun getById(id: String): CaptureEntity?

    @Query("SELECT * FROM captures WHERE id = :id AND status != 'DELETED' LIMIT 1")
    fun observeById(id: String): Flow<CaptureEntity?>

    @Query(
        "SELECT c.* FROM captures c JOIN captures_fts f ON c.rowid = f.rowid " +
            "WHERE captures_fts MATCH :ftsQuery AND c.status != 'DELETED' " +
            "ORDER BY CASE WHEN c.expiry_epoch_ms IS NULL THEN 1 ELSE 0 END, c.expiry_epoch_ms ASC"
    )
    fun search(ftsQuery: String): Flow<List<CaptureEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entities: List<CaptureEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CaptureEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CaptureEntity>)

    @Update
    suspend fun update(entity: CaptureEntity)

    @Query("SELECT * FROM captures WHERE status = 'DELETED'")
    suspend fun pendingRemoval(): List<CaptureEntity>

    @Query("UPDATE captures SET status = 'DELETED' WHERE id = :id AND status != 'DELETED'")
    suspend fun markDeleted(id: String): Int

    @Query("UPDATE captures SET triage_after_ms = :untilMs WHERE id = :id")
    suspend fun snooze(id: String, untilMs: Long)

    @Query("UPDATE captures SET triage_after_ms = NULL WHERE triage_after_ms <= :now")
    suspend fun wakeSnoozed(now: Long)

    @Query("SELECT * FROM captures WHERE repeat_unit IS NOT NULL AND expiry_epoch_ms < :now AND status != 'DELETED'")
    suspend fun elapsedRepeats(now: Long): List<CaptureEntity>

    @Query("UPDATE captures SET expiry_epoch_ms = :expiry, reminder_stage_sent = 0, status = :status, " +
        "updated_at_epoch_ms = :now, triage_after_ms = NULL WHERE id = :id AND status != 'DELETED' " +
        "AND updated_at_epoch_ms = :expected AND expiry_epoch_ms < :now AND repeat_unit IS NOT NULL")
    suspend fun advance(id: String, expiry: Long, status: String, now: Long, expected: Long): Int

    @Query("UPDATE captures SET reminder_stage_sent = :stage, status = :status, updated_at_epoch_ms = :updatedAt " +
        "WHERE id = :id AND status != 'DELETED' AND updated_at_epoch_ms = :expected")
    suspend fun updateSweepState(id: String, status: String, stage: Int, updatedAt: Long, expected: Long)

    @Query("UPDATE captures SET calendar_exported = 1, updated_at_epoch_ms = :updatedAt WHERE id = :id")
    suspend fun markCalendarExported(id: String, updatedAt: Long)

    @Query("DELETE FROM captures WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface RetailerRuleDao {
    @Query("SELECT * FROM retailer_rules ORDER BY display_name ASC")
    fun observeAll(): Flow<List<RetailerRuleEntity>>

    @Query("SELECT * FROM retailer_rules")
    suspend fun listAll(): List<RetailerRuleEntity>

    @Query("SELECT COUNT(*) FROM retailer_rules WHERE is_user_override = 1")
    suspend fun countUserOverrides(): Int

    @Query("SELECT * FROM retailer_rules WHERE merchantKey = :key LIMIT 1")
    suspend fun findByKey(key: String): RetailerRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RetailerRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<RetailerRuleEntity>)

    @Query("DELETE FROM retailer_rules WHERE merchantKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface TriageLogDao {
    @Query("SELECT COALESCE(SUM(bytes_reclaimed), 0) FROM triage_log")
    fun observeTotalBytesReclaimed(): Flow<Long>

    @Query("SELECT COALESCE(SUM(bytes_reclaimed), 0) FROM triage_log WHERE completed_at_epoch_ms >= :start AND completed_at_epoch_ms < :until")
    fun observeBytesBetween(start: Long, until: Long): Flow<Long>

    @Query("SELECT * FROM triage_log ORDER BY completed_at_epoch_ms DESC LIMIT 60")
    fun observeRecentLogs(): Flow<List<TriageLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: TriageLogEntity)
}
