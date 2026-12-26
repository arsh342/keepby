# 03 — Low-Level Design (LLD)

## Package Tree Responsibility Map (`com.arsh.keepby`)

| Package | Responsibility | Dependencies Allowed |
|---|---|---|
| `core.di` | `AppContainer` manual DI graph + `PendingShareQueue` | All layers (composition root) |
| `core.model` | Immutable enums/DTOs (`CaptureCategory`, `CaptureStatus`, `ParsedCaptureResult`) | Kotlin stdlib only |
| `core.time` | `ClockProvider` interface for deterministic unit testing | `java.time` |
| `core.util` | Currency and byte formatters | `java.text`, `java.util` |
| `data.db` | Room 3.0.3 entities, FTS5 table, DAOs, database class | `androidx.room3`, `kotlinx.coroutines` |
| `data.files` | `PrivateMediaStore` copying URIs to `filesDir/captures/`, safe deletions, `cacheDir/exports/` | Android `ContentResolver`, `Dispatchers.IO` |
| `data.prefs` | `UserPrefsStore` (`DataStore<Preferences>`) keys for defaults, streak, cooldowns, remote ETag | `androidx.datastore` |
| `data.remote` | `RetailerRulesRemoteSource` static JSON schema + bundled fallback | `kotlinx.serialization` |
| `data.repository` | `CaptureRepository` coordinating DB writes, file deletes, FTS query sanitization, triage logs | `data.*`, `core.*` |
| `domain.ocr` | `MlKitOcrEngine`, `PdfRasterizer` | ML Kit, Android `PdfRenderer` |
| `domain.parser` | `CaptureParser`, `DateExtractor`, `MoneyExtractor` | Pure Kotlin + `java.time` ONLY |
| `domain.export` | `PdfClaimGenerator` (`android.graphics.pdf.PdfDocument`) | Android PDF graphics, `Dispatchers.IO` |
| `domain.reminder` | `NotificationHelper`, `AlertScheduler`, `ExpirySweepWorker`, `CalendarIntentLauncher` | WorkManager, `CalendarContract` |
| `ads` | `ConsentManager`, `AdController`, `AdaptiveBannerSlot` | GMA Next-Gen `1.7.0`, UMP `4.0.0`, Compose |
| `ui.theme` | `KeepByTheme`, `KeepByColors`, `KeepByTypography`, `KeepByShapes`, `KeepByIcons` | Compose Material 3 |
| `ui.navigation` | `Route` sealed serializable destinations + `KeepByNavHost` | Navigation Compose `2.10.2` |
| `ui.components` | Shared design-language composables (`CaptureCard`, `CountdownPill`, `SwipeDeckCard`, etc.) | `ui.theme`, `core.model` |
| `ui.<feature>` | `inbox`, `triage`, `warranty`, `capture`, `detail`, `settings` screens + ViewModels | `ui.*`, `core.*`, `data.repository`, `domain.*`, `ads` |

## Room 3.0.3 Schema & Entity-Relationship Diagram

```mermaid
erDiagram
    CAPTURES {
        string id PK
        string title
        string vendor
        string category
        string status
        string ingest_source
        string media_path
        string thumbnail_path
        string mime_type
        long file_size_bytes
        string ocr_text
        string order_id
        string serial_or_imei
        string code_value
        string detected_url
        long amount_minor
        string currency_code
        long purchase_epoch_ms
        long expiry_epoch_ms
        long event_start_epoch_ms
        float confidence
        int reminder_stage_sent
        boolean calendar_exported
        string notes
        long created_at_epoch_ms
        long updated_at_epoch_ms
    }

    CAPTURES_FTS {
        string title
        string vendor
        string ocr_text
        string order_id
        string code_value
    }

    RETAILER_RULES {
        string merchantKey PK
        string display_name
        int return_days
        int warranty_months
        boolean is_user_override
        long updated_at_epoch_ms
    }

    TRIAGE_LOG {
        long rowId PK
        string date_key
        int items_reviewed
        int items_deleted
        long bytes_reclaimed
        long completed_at_epoch_ms
    }

    CAPTURES ||--|| CAPTURES_FTS : "indexed by FTS5 contentEntity"
```

## Indexes & Query Performance

- `captures(status, expiry_epoch_ms)` — powers active vault sorting and triage queue queries.
- `captures(category, status)` — powers Warranty tab and category chip filters.
- `captures(created_at_epoch_ms)` — powers recent history views.
- `captures_fts` (`@Fts5`) — prefix search sanitized by appending `*` per whitespace-separated token.

## Concurrency & Threading Model

- **Main thread:** Compose rendering, Navigation, Intent launches, Dialogs, UMP consent form display.
- **`Dispatchers.IO`:** `PrivateMediaStore` stream copy/delete, `PdfRasterizer`, `PdfClaimGenerator`, `MobileAds.initialize(...)`, optional `retailers.json` network GET.
- **`Dispatchers.Default`:** `CaptureParser` execution on multi-item batches, bitmap thumbnail scaling.
- **Room 3.0.3 coroutines:** All mutating DAO methods are `suspend`; queries return cold `Flow<T>` collected via `collectAsStateWithLifecycle()`.

## Reminder Stage Bitmask (`reminder_stage_sent`)

Prevents duplicate notifications across repeated `ExpirySweepWorker` runs:
- `0x01` (1): 72-hour return cutoff warning sent
- `0x02` (2): 24-hour return cutoff warning sent
- `0x04` (4): 14-day warranty expiration warning sent
- `0x08` (8): Event day / pre-event alert sent
- `0x10` (16): Expired / purge-queued transition sent

## Error Handling & Graceful Degradation

| Failure Mode | Recovery Behavior |
|---|---|
| ML Kit Document Scanner unsupported (`RAM < 1.7 GB` / `MlKitException`) | Hide scanner CTA or route transparently to Photo Picker + file chooser |
| OCR returns empty text / low confidence (`< 0.5`) | Open `CaptureReview` sheet with manual category chips + editable date/amount fields |
| PDF password-protected or corrupt | Catch `SecurityException`/`IOException`; show inline non-blocking error banner with "Select another file" action |
| `POST_NOTIFICATIONS` denied on API 33+ | App functions normally; show compact in-app banner explaining countdown cards remain active inside Inbox |
| AdMob fails to fill / no internet | Collapse banner gracefully or unlock rewarded gate? **Never grant rewarded feature silently on ad failure**—offer retry button when connected or limit to free daily quota |
| Revoked external `content://` URI | Mitigated proactively by copying all ingested media into `filesDir/captures/` immediately on import |
