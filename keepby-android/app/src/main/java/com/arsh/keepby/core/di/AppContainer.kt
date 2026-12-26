package com.arsh.keepby.core.di

import android.content.Context
import android.net.Uri
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arsh.keepby.ads.AdController
import com.arsh.keepby.ads.ConsentManager
import com.arsh.keepby.ads.GmaNextGenGateway
import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.core.time.SystemClockProvider
import com.arsh.keepby.data.db.KeepByDatabase
import com.arsh.keepby.data.files.PrivateMediaStore
import com.arsh.keepby.data.prefs.UserPrefsStore
import com.arsh.keepby.data.remote.RetailerRulesRemoteSource
import com.arsh.keepby.data.repository.CaptureRepository
import com.arsh.keepby.domain.export.PdfClaimGenerator
import com.arsh.keepby.domain.ocr.DocumentScannerHelper
import com.arsh.keepby.domain.ocr.MlKitOcrEngine
import com.arsh.keepby.domain.ocr.PdfRasterizer
import com.arsh.keepby.domain.parser.CaptureParser
import com.arsh.keepby.domain.parser.DateExtractor
import com.arsh.keepby.domain.parser.MoneyExtractor
import com.arsh.keepby.domain.reminder.AlertScheduler
import com.arsh.keepby.domain.reminder.CalendarIntentLauncher
import com.arsh.keepby.domain.reminder.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manual dependency container scoped to Application lifecycle.
 * Chosen over Hilt for v1 to keep build overhead low and the dependency graph explicit.
 */
class AppContainer(context: Context, databaseName: String = KeepByDatabase.DB_NAME) {
    val appContext: Context = context.applicationContext
    val clock = SystemClockProvider()

    val database: KeepByDatabase by lazy {
        Room.databaseBuilder<KeepByDatabase>(
            context = appContext,
            name = databaseName,
        )
            // Bundled driver: framework SQLite (AndroidSQLiteDriver) has no FTS5 module on
            // some devices/emulators and crashed DB creation ("no such module: FTS5").
            .setDriver(BundledSQLiteDriver())
            .addMigrations(KeepByDatabase.MIGRATION_1_2, KeepByDatabase.MIGRATION_2_3, KeepByDatabase.MIGRATION_3_4)
            .build()
    }

    val mediaStore = PrivateMediaStore(appContext)
    val prefsStore = UserPrefsStore(appContext)
    val retailerRulesRemote = RetailerRulesRemoteSource(appContext)

    val ocrEngine = MlKitOcrEngine(appContext)
    val pdfRasterizer = PdfRasterizer(appContext)
    val documentScannerHelper = DocumentScannerHelper(appContext)
    val captureParser = CaptureParser(
        dateExtractor = DateExtractor(),
        moneyExtractor = MoneyExtractor(),
    )

    internal val automation = com.arsh.keepby.domain.automation.Automation(this)

    val repository: CaptureRepository = CaptureRepository(
        database = database,
        mediaStore = mediaStore,
        prefsStore = prefsStore,
        retailerRulesRemote = retailerRulesRemote,
        onCreated = automation::export,
        onDeadlineChanged = { alertScheduler.triggerImmediateSweep() },
        clock = clock,
    )

    val pdfClaimGenerator = PdfClaimGenerator(appContext)
    val notificationHelper = NotificationHelper(appContext)
    val alertScheduler = AlertScheduler(appContext, prefsStore)
    val vaultBackup = com.arsh.keepby.data.backup.VaultBackup(database.captureDao(), mediaStore, clock)
    val calendarLauncher = CalendarIntentLauncher()

    val consentManager = ConsentManager(appContext)
    val adController = AdController(
        appContext = appContext,
        consentManager = consentManager,
        prefsStore = prefsStore,
        clock = clock,
        gateway = GmaNextGenGateway(appContext),
    )

    val pendingIngestQueue = PendingIngestQueue()
    val pendingDeepLink = PendingDeepLinkQueue()
}

data class PendingIngestBatch(
    val uris: List<Uri>,
    val source: IngestSource,
)

class PendingIngestQueue {
    private val _batch = MutableStateFlow<PendingIngestBatch?>(null)
    val batch: StateFlow<PendingIngestBatch?> = _batch.asStateFlow()

    fun emit(uris: List<Uri>, source: IngestSource) {
        if (uris.isNotEmpty()) _batch.value = PendingIngestBatch(uris = uris, source = source)
    }

    fun consume(): PendingIngestBatch? = _batch.value.also { _batch.value = null }
}

data class DeepLinkTarget(
    val route: String,
    val captureId: String? = null,
)

class PendingDeepLinkQueue {
    private val _target = MutableStateFlow<DeepLinkTarget?>(null)
    val target: StateFlow<DeepLinkTarget?> = _target.asStateFlow()

    fun emit(target: DeepLinkTarget) {
        _target.value = target
    }

    fun consume(): DeepLinkTarget? = _target.value.also { _target.value = null }
}
