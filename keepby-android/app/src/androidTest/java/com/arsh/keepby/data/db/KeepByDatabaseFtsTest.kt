package com.arsh.keepby.data.db

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsh.keepby.core.di.AppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression guard for the emulator crash "no such module: FTS5".
 *
 * Uses the production [AppContainer] database wiring (BundledSQLiteDriver):
 * opening the DB must create the FTS5 virtual table and prefix search must work.
 * With the framework AndroidSQLiteDriver this test crashes on DB creation.
 */
@RunWith(AndroidJUnit4::class)
class KeepByDatabaseFtsTest {
    @Test fun recapIncludesStartExcludesEndAndDoesNotTruncateAtSixty() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "review-${java.util.UUID.randomUUID()}.db"
        val container = AppContainer(context, name)
        try {
            repeat(65) {
                container.database.triageLogDao().insert(TriageLogEntity(
                    dateKey = "2026-12-01", itemsReviewed = 1, itemsDeleted = 1,
                    bytesReclaimed = 10, completedAtEpochMs = it.toLong(),
                ))
            }
            assertEquals(620L, container.repository.observeBytesBetween(1, 63).first())
            assertEquals(0L, container.repository.observeBytesBetween(70, 80).first())
        } finally {
            container.database.close()
            context.deleteDatabase(name)
        }
    }


    @Test
    fun appDatabaseCreatesFts5TableAndSearchesContent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testDb = "fts-${java.util.UUID.randomUUID()}.db"
        val container = AppContainer(context, testDb)
        try {
            val dao = container.database.captureDao()
            dao.upsert(sampleEntity())

            val hits = withTimeout(10_000) { dao.search("amazon*").first() }
            assertEquals(listOf("fts-test-1"), hits.map { it.id })

            val misses = withTimeout(10_000) { dao.search("nonexistentterm*").first() }
            assertTrue(misses.isEmpty())

            val manual = sampleEntity().copy(ingestSource = "MANUAL", mediaPath = "", status = "EXPIRING_SOON")
            dao.upsert(manual)
            assertTrue(dao.observeTriageQueue().first().isEmpty())
            val receipt = manual.copy(expiryEpochMs = 123L, status = "EXPIRED")
            dao.upsert(receipt)
            container.repository.snoozeByDays(receipt)
            assertEquals(123L, dao.getById(receipt.id)?.expiryEpochMs)
            assertTrue(dao.observeTriageQueue().first().isEmpty())
            dao.wakeSnoozed(Long.MAX_VALUE)
            assertEquals(receipt.id, dao.observeTriageQueue().first().single().id)
        } finally {
            container.database.close()
            context.deleteDatabase(testDb)
        }
        Unit
    }

    @Test
    fun migrationPreservesDeadlinesAndSearch() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-${java.util.UUID.randomUUID()}.db"
        val receipt = sampleEntity().copy(expiryEpochMs = 123456L)
        try {
            val original = AppContainer(context, name).database
            try {
                original.captureDao().upsert(receipt)
            } finally {
                original.close()
            }
            // v2 had the same columns, indices and FTS table except for triage_after_ms.
            val connection = BundledSQLiteDriver().open(context.getDatabasePath(name).absolutePath)
            try {
                for (column in listOf("repeat_unit", "repeat_interval", "anchor_day", "lead_days", "triage_after_ms")) {
                    connection.execSQL("ALTER TABLE captures DROP COLUMN $column")
                }
                connection.execSQL("PRAGMA user_version = 2")
            } finally {
                connection.close()
            }
            val migrated = AppContainer(context, name).database
            try {
                assertEquals(receipt, migrated.captureDao().getById(receipt.id))
                assertEquals(receipt, migrated.captureDao().search("amazon*").first().single())
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun recurringBillAdvancesOnceAndRemainsSearchable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "repeat-${java.util.UUID.randomUUID()}.db"
        val container = AppContainer(context, name)
        val dao = container.database.captureDao()
        val zone = java.time.ZoneId.systemDefault()
        val anchor = java.time.LocalDate.of(2027, 1, 31)
        fun end(day: java.time.LocalDate) = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        try {
            val item = sampleEntity().copy(
                ingestSource = "MANUAL", category = "BILL", mediaPath = "", status = "EXPIRED",
                expiryEpochMs = end(anchor), repeatUnit = "MONTH", repeatInterval = 1,
                anchorDay = anchor.toEpochDay(), leadDays = 3, reminderStageSent = 32,
            )
            dao.upsert(item)
            assertTrue(dao.observeTriageQueue().first().isEmpty())
            val feb = end(anchor) + 1
            assertTrue(container.repository.advanceRepeats(feb))
            assertTrue(!container.repository.advanceRepeats(feb))
            val advanced = dao.search("amazon*").first().single()
            assertEquals(end(anchor.plusMonths(1)), advanced.expiryEpochMs)
            assertEquals(0, advanced.reminderStageSent)
            assertEquals(3, advanced.leadDays)
            assertTrue(container.repository.advanceRepeats(end(anchor.plusMonths(1)) + 1))
            assertEquals(end(anchor.plusMonths(2)), dao.getById(item.id)?.expiryEpochMs)
            dao.markDeleted(item.id)
            assertTrue(!container.repository.advanceRepeats(end(anchor.plusYears(1))))
        } finally {
            container.database.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 26)
    fun encryptedVaultRoundTripProtectsEditsAndRejectsInvalidFiles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "archive-${java.util.UUID.randomUUID()}.db"
        val container = AppContainer(context, name)
        val archive = container.vaultBackup
        val dao = container.database.captureDao()
        val source = container.mediaStore.newRestoreFile("pdf")
        val bytes = ByteArray(170_000) { it.toByte() }
        source.writeBytes(bytes)
        val item = sampleEntity().copy(id = java.util.UUID.randomUUID().toString(),
            mediaPath = source.path, mimeType = "application/pdf", fileSizeBytes = bytes.size.toLong(), notes = "private notes")
        val manual = item.copy(id = java.util.UUID.randomUUID().toString(), title = "Monthly pass",
            ingestSource = "MANUAL", mediaPath = "", fileSizeBytes = 0, mimeType = "text/plain", category = "SUBSCRIPTION",
            repeatUnit = "MONTH", repeatInterval = 1, anchorDay = 21000L, expiryEpochMs = 1814400000000L)
        val password = "example backup password".toCharArray()
        val folder = source.parentFile!!
        val initial = folder.listFiles().orEmpty().toSet()
        try {
            dao.upsertAll(listOf(item, manual))
            val index = com.arsh.keepby.domain.automation.DuplicateIndex(listOf(item))
            val unrecognized = com.arsh.keepby.core.model.CaptureDraft("copy", source.path, null, "application/pdf",
                source.length(), com.arsh.keepby.core.model.IngestSource.PDF_IMPORT, "", container.captureParser.parse("", java.util.Locale.US, 0L))
            index.compareFiles(listOf(unrecognized))
            assertTrue(index.warnings(listOf(unrecognized)).containsKey("copy"))
            val out = java.io.ByteArrayOutputStream()
            assertEquals(2, archive.export(out, password))
            val data = out.toByteArray()
            assertTrue(!data.decodeToString().contains("private notes"))
            dao.hardDelete(item.id)
            dao.hardDelete(manual.id)
            for ((bad, key) in listOf(data to "incorrect password".toCharArray(), data.copyOf(data.size - 2) to password)) {
                assertTrue(runCatching { archive.restore(bad.inputStream(), key) }.isFailure)
                assertTrue(dao.listForSweep().isEmpty())
                assertEquals(initial, folder.listFiles().orEmpty().toSet())
            }
            assertEquals(2, archive.restore(data.inputStream(), password).added)
            val recovered = requireNotNull(dao.getById(item.id))
            assertEquals(item.notes, recovered.notes)
            assertTrue(recovered.mediaPath != source.path)
            assertTrue(java.io.File(recovered.mediaPath).readBytes().contentEquals(bytes))
            assertEquals(manual.schedule(), dao.getById(manual.id)?.schedule())
            assertTrue(dao.search("amazon*").first().any { it.id == item.id })
            dao.update(recovered.copy(title = "Edited after restore"))
            val prior = folder.listFiles().orEmpty().toSet()
            assertEquals(2, archive.restore(data.inputStream(), password).skipped)
            assertEquals("Edited after restore", dao.getById(item.id)?.title)
            assertEquals(prior, folder.listFiles().orEmpty().toSet())
        } finally {
            dao.listForSweep().forEach { if (it.mediaPath.isNotEmpty()) java.io.File(it.mediaPath).delete() }
            source.delete()
            container.database.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test fun duplicateWarningUsesMerchantAndOrderOrMatchingOcr() {
        val index = com.arsh.keepby.domain.automation.DuplicateIndex(listOf(sampleEntity()))
        val parser = com.arsh.keepby.domain.parser.CaptureParser(
            com.arsh.keepby.domain.parser.DateExtractor(), com.arsh.keepby.domain.parser.MoneyExtractor())
        val text = "Amazon\nReceipt #OD123456\nAmount paid USD 348.00"
        val draft = com.arsh.keepby.core.model.CaptureDraft("a", "", null, "image/jpeg", 0,
            com.arsh.keepby.core.model.IngestSource.PHOTO_PICKER, text, parser.parse(text, java.util.Locale.US, 0L))
        assertTrue(index.warnings(listOf(draft)).containsKey("a"))
        val other = draft.copy(id = "b", parsed = draft.parsed.copy(vendor = "Different store"))
        assertTrue(index.warnings(listOf(other)).isEmpty())
        val later = other.copy(id = "c", ocrText = text.lowercase())
        assertEquals(setOf("c"), index.warnings(listOf(other, later)).keys)
        assertTrue(index.warnings(listOf(later)).isEmpty())
    }

    @Test fun automaticCalendarOnlyWritesCategoryAndOneDayToSelectedCalendar() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val export = com.arsh.keepby.domain.automation.CalendarExport(context)
        val target = com.arsh.keepby.domain.automation.CalendarExport.Target(23, "Test", "key")
        val now = System.currentTimeMillis()
        val item = sampleEntity().copy(expiryEpochMs = now + 86_400_000L)
        val values = requireNotNull(export.eventValues(target, item, now))
        org.junit.Assert.assertEquals(23L, values.getAsLong("calendar_id").toLong())
        org.junit.Assert.assertEquals("KeepBy · Return", values.getAsString("title"))
        org.junit.Assert.assertEquals(86_400_000L, values.getAsLong("dtend") - values.getAsLong("dtstart"))
        org.junit.Assert.assertEquals(0L, values.getAsLong("dtstart") % 86_400_000L)
        assertTrue(!values.toString().contains("Amazon"))
        assertTrue(export.eventValues(target, item.copy(calendarExported = true), now) == null)
        assertTrue(export.eventValues(target, item.copy(category = "TEMP_CODE"), now) == null)
        assertTrue(export.eventValues(target, item.copy(expiryEpochMs = now - 172_800_000L), now) == null)
    }

    private fun sampleEntity(): CaptureEntity = CaptureEntity(
        id = "fts-test-1",
        title = "Amazon headphones",
        vendor = "Amazon",
        category = "RETURN_REFUND",
        status = "ACTIVE",
        ingestSource = "PHOTO_PICKER",
        mediaPath = "/nonexistent/receipt.jpg",
        thumbnailPath = null,
        mimeType = "image/jpeg",
        fileSizeBytes = 1234L,
        ocrText = "Amazon order confirmation total paid",
        orderId = "OD123456",
        serialOrImei = null,
        codeValue = null,
        detectedUrl = null,
        amountMinor = 34800L,
        currencyCode = "USD",
        purchaseEpochMs = 0L,
        expiryEpochMs = null,
        eventStartEpochMs = null,
        confidence = 0.9f,
        reminderStageSent = 0,
        calendarExported = false,
        notes = null,
        createdAtEpochMs = 0L,
        updatedAtEpochMs = 0L,
    )
}
