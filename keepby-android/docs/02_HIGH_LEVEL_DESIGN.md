# 02 — High-Level Design (HLD)

## Architectural Style

Single-module (`:app`), offline-capable **MVVM + Unidirectional Data Flow (UDF)** with strict layer separation:
`UI (Compose) -> ViewModel (StateFlow) -> Domain (Use cases / OCR / Parser / PDF / Reminders) -> Data (Room 3 / DataStore / Private Files / Static JSON)`.

Why single-module for v1: Faster Gradle configuration/builds and minimal boilerplate for a 3-week shipping sprint while maintaining clean package boundaries ready for future multi-module extraction if needed.

## C4 Context Diagram

```mermaid
flowchart TB
    User["Everyday Android User"]
    KeepBy["KeepBy App (com.arsh.keepby)\nKotlin + Compose + bundled OCR"]
    PlayServices["Google Play Services\n(ML Kit Document Scanner)"]
    CalendarApp["Default Calendar App\n(e.g., Samsung Calendar)"]
    AdMob["Google AdMob + UMP\n(Consent & Ad Serving)"]
    StaticHost["Static Edge Host\n(Cloudflare / Vercel)"]

    User -->|"Shares/scans receipts & screenshots; triages queue"| KeepBy
    KeepBy -->|"Document scan UI"| PlayServices
    KeepBy -->|"Scanner unavailable"| Camera["System camera via TakePicture"]
    KeepBy -->|"ACTION_INSERT event handoff"| CalendarApp
    KeepBy -->|"Consent check & ad requests (HTTPS)"| AdMob
    KeepBy -->|"Optional ETag fetch: retailers.json"| StaticHost
    AdMob -.->|"Crawls app-ads.txt"| StaticHost
```

## C4 Container / Internal Architecture Diagram

```mermaid
flowchart LR
    subgraph UI["ui/ (Jetpack Compose + Material 3)"]
        Screens["Inbox | Triage | Warranty | Capture | Detail | Settings"]
        VMs["ViewModels (StateFlow)"]
    end

    subgraph Domain["domain/ (Pure Kotlin + Android Framework Adapters)"]
        OCR["MlKitOcrEngine + PdfRasterizer"]
        Parser["CaptureParser + DateExtractor + MoneyExtractor"]
        Export["PdfClaimGenerator"]
        Reminder["AlertScheduler + NotificationHelper + CalendarIntentLauncher"]
    end

    subgraph Data["data/ (Local Persistence)"]
        Repo["CaptureRepository"]
        Room["Room 3.0.3 (BundledSQLiteDriver + FTS5)"]
        Files["PrivateMediaStore (filesDir/captures)"]
        Prefs["DataStore 1.3.0 (Preferences)"]
        Remote["RetailerRulesRemoteSource (Optional JSON)"]
    end

    subgraph Ads["ads/ (Isolated Monetization)"]
        UMP["ConsentManager (UMP 4.0.0)"]
        GMA["AdController (GMA Next-Gen 1.7.0)"]
        Banner["AdaptiveBannerSlot"]
    end

    Screens --> VMs
    VMs --> Repo
    VMs --> OCR
    VMs --> Parser
    VMs --> Export
    VMs --> Reminder
    VMs --> GMA
    Screens --> Banner
    Repo --> Room
    Repo --> Files
    Repo --> Prefs
    Repo --> Remote
    GMA --> UMP
```

## Privacy & Data Boundary

- **Stays strictly on-device:** Original images, scanned pages, PDF invoices, OCR raw text, order IDs, serial numbers, amounts, personal notes, calendar drafts.
- **Leaves device (HTTPS):** Only Google UMP consent checks, Google Mobile Ads SDK auction/telemetry requests (governed by user consent), and optional unauthenticated GET for `retailers.json` (zero user data sent).
- **Backup exclusions:** `captures/` and SQLite database excluded from cloud backup (`backup_rules.xml` / `data_extraction_rules.xml`) so sensitive receipts do not silently sync off-device without user consent.

## Non-Functional Requirements (NFRs)

| Attribute | Target | Mechanism |
|---|---|---|
| Cold start to Inbox | `< 1.5 s` mid-range Android | Background `MobileAds.initialize`, Room lazy init, no blocking startup network calls |
| OCR + parse per screenshot | `< 2.0 s` | Bundled ML Kit Latin model; pure Kotlin regex parser (`< 2 ms`) |
| Crash-free sessions | `>= 99.5%` | Null-safe parsing, stream closing with `.use`, explicit fallback when RAM `< 1.7 GB` (Doc Scanner) |
| Release APK size / DEX | Minimal; R8 enabled | `isMinifyEnabled = true`, `isShrinkResources = true` (meets Feb 2027 DEX optimization rules) |
| 16 KB page alignment | Compliant | Pure Kotlin app + check `libdatastore_shared_counter.so` & AAR `.so` files in APK Analyzer |
| Adaptive layout support | Phone, Fold, Tablet | `WindowSizeClass` + Material 3 Adaptive (`adaptive:1.3.0`); no portrait lock on `>= 600dp` |
| Offline resilience | 100% core utility works offline | Capture, OCR, parse, Room, triage and alerts work locally. PDF generation is local but its rewarded unlock requires an available ad |
