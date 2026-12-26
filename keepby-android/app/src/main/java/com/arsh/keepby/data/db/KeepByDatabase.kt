package com.arsh.keepby.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

@Database(
    entities = [
        CaptureEntity::class,
        CaptureFtsEntity::class,
        RetailerRuleEntity::class,
        TriageLogEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class KeepByDatabase : RoomDatabase() {
    abstract fun captureDao(): CaptureDao
    abstract fun retailerRuleDao(): RetailerRuleDao
    abstract fun triageLogDao(): TriageLogDao

    companion object {
        const val DB_NAME = "keepby.db"

        val MIGRATION_3_4 = Migration(3, 4) { connection ->
            connection.execSQL("ALTER TABLE captures ADD COLUMN repeat_unit TEXT")
            connection.execSQL("ALTER TABLE captures ADD COLUMN repeat_interval INTEGER")
            connection.execSQL("ALTER TABLE captures ADD COLUMN anchor_day INTEGER")
            connection.execSQL("ALTER TABLE captures ADD COLUMN lead_days INTEGER")
        }

        val MIGRATION_2_3 = Migration(2, 3) { connection ->
            connection.execSQL("ALTER TABLE captures ADD COLUMN triage_after_ms INTEGER")
        }

        /** v1 -> v2: add retailer_rules.aliases (comma-joined, '' for existing rows). */
        val MIGRATION_1_2: Migration = Migration(1, 2) { connection ->
            connection.execSQL("ALTER TABLE retailer_rules ADD COLUMN aliases TEXT NOT NULL DEFAULT ''")
        }
    }
}
