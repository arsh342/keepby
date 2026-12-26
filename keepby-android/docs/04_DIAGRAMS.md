# 04 — System & UML Diagrams (Mermaid)

All diagrams use Mermaid so they render natively in GitHub, VS Code, IntelliJ/Android Studio plugins, and parse cleanly for AI coding agents.

## 1. Use Case Diagram

```mermaid
flowchart LR
    User(("Android User"))
    OS(("Android OS\nShare / Picker"))
    Calendar(("Default Calendar\n(Samsung Calendar)"))
    AdMob(("AdMob + UMP"))

    subgraph KeepBy["KeepBy System Boundary"]
        UC1["Import Screenshot / Photo / PDF"]
        UC2["Scan Paper Receipt"]
        UC3["Review & Edit Parsed Deadline"]
        UC4["Receive 72h / 24h / 14d Alerts"]
        UC5["Add Ticket/Event to Calendar"]
        UC6["Copy Coupon / OTP / Tracking Code"]
        UC7["Complete 60s Swipe-to-Purge Triage"]
        UC8["Export Warranty Claim PDF (Rewarded)"]
        UC9["Bulk Batch Scan >5 Items (Rewarded)"]
        UC10["Manage Custom Retailer Rules & Privacy"]
    end

    User --> UC1
    User --> UC2
    User --> UC3
    User --> UC4
    User --> UC5
    User --> UC6
    User --> UC7
    User --> UC8
    User --> UC9
    User --> UC10

    OS --> UC1
    UC5 --> Calendar
    UC8 --> AdMob
    UC9 --> AdMob
    UC10 --> AdMob
```

## 2. Sequence Diagram — Capture, OCR, Parse, Persist, Alert

```mermaid
sequenceDiagram
    actor User
    participant OS as Share Sheet / Picker / Scanner
    participant UI as CaptureReviewScreen
    participant Media as PrivateMediaStore
    participant PDF as PdfRasterizer
    participant OCR as MlKitOcrEngine
    participant Parser as CaptureParser
    participant Repo as CaptureRepository
    participant DB as Room 3 (captures + FTS5)
    participant WM as AlertScheduler (WorkManager)

    User->>OS: Shares/picks image or PDF receipt
    OS->>UI: Delivers content:// Uri list
    UI->>Media: importUri(uri, ext) on Dispatchers.IO
    Media-->>UI: ImportedMedia(id, privatePath, sizeBytes)
    alt MimeType == application/pdf
        UI->>PDF: renderPages(file, maxPages=2)
        PDF-->>UI: List<Bitmap>
        UI->>OCR: recognize(bitmap)
    else Image
        UI->>OCR: recognize(privateFileUri)
    end
    OCR-->>UI: rawText (on-device ML Kit)
    UI->>Parser: parse(rawText, Locale.getDefault(), nowMs)
    Parser-->>UI: ParsedCaptureResult(category, vendor, dates, money, confidence)
    UI->>User: Shows pre-filled CaptureReview sheet
    User->>UI: Confirms / tweaks category or expiry date
    UI->>Repo: save(CaptureEntity)
    Repo->>DB: upsert(entity) [auto-indexes FTS5]
    UI->>WM: ensureDailyDigestScheduled()
    Repo-->>User: Appears in Inbox Vault with countdown pill
```

## 3. Sequence Diagram — Cold Launch, UMP Consent & GMA Next-Gen Init

```mermaid
sequenceDiagram
    actor User
    participant Act as MainActivity
    participant UMP as ConsentManager (UMP 4.0.0)
    participant Ads as AdController (GMA Next-Gen 1.7.0)
    participant Prefs as UserPrefsStore

    User->>Act: Launches KeepBy
    Act->>UMP: requestConsentUpdate(activity)
    UMP->>UMP: requestConsentInfoUpdate() + loadAndShowConsentFormIfRequired()
    UMP-->>Act: onComplete(canRequestAds)
    alt canRequestAds == true
        Act->>Ads: initializeSdkIfNeeded(activity)
        par Background Thread (Dispatchers.IO)
            Ads->>Ads: MobileAds.initialize(appContext, InitializationConfig(appId))
        end
        Ads->>Prefs: Check appOpenCountToday < 2 and !firstInstall
        alt Eligible for App Open Ad
            Ads-->>User: Shows App Open Ad on cold/warm resume
        end
    else Consent declined or unavailable
        Act-->>User: Core app works normally; ad loads suppressed
    end
```

## 4. Sequence Diagram — Daily 60-Second Swipe-to-Purge Triage

```mermaid
sequenceDiagram
    actor User
    participant Notif as ExpirySweepWorker
    participant Triage as TriageScreen
    participant Repo as CaptureRepository
    participant Media as PrivateMediaStore
    participant Ads as AdController

    Notif-->>User: Digest: "1 return closes in 2d, 4 expired, 32 MB ready"
    User->>Triage: Opens Triage deck
    loop Each card in queue
        alt Swipe Left (Delete / Done)
            Triage->>Repo: deleteAndReclaim(entity)
            Repo->>Media: deleteFile(mediaPath, thumbPath)
            Repo->>Repo: hardDelete(id) + add bytesReclaimed
        else Swipe Right (Snooze +7d)
            Triage->>Repo: update expiryEpochMs += 7 days
        else Swipe Up (Protect as Warranty)
            Triage->>Repo: promoteToWarranty(id)
        end
    end
    Triage->>Repo: recordTriageSession(dateKey, reviewed, deleted, bytes, streak+1)
    Triage-->>User: Summary card ("32 MB reclaimed · Streak: 5 days")
    Triage->>Ads: Try show Interstitial (only if cooldown >= 240s)
```

## 5. Sequence Diagram — Rewarded Ad Gate (Warranty Claim PDF Export)

```mermaid
sequenceDiagram
    actor User
    participant Detail as Warranty / DetailScreen
    participant Ads as AdController
    participant PDF as PdfClaimGenerator
    participant Share as Android FileProvider Share Sheet

    User->>Detail: Taps "Export Claim PDF"
    Detail->>User: Value sheet ("Watch short video to generate formatted Claim PDF")
    User->>Detail: Confirms "Watch & Export"
    Detail->>Ads: showRewardedAd(activity)
    alt Ad completed & reward earned
        Ads-->>Detail: onRewardEarned()
        Detail->>PDF: generate(entity, cacheDir/exports/claim_<id>.pdf)
        PDF-->>Detail: outputFile
        Detail->>Share: Launch ACTION_SEND (application/pdf, grantUriPermission)
    else Ad unavailable / closed early
        Ads-->>Detail: onDismissedWithoutReward()
        Detail-->>User: Shows non-blocking retry message (PDF not generated)
    end
```

## 6. State Machine Diagram — `CaptureItem` Lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Ingest + OCR parse
    DRAFT --> ACTIVE: User confirms & saves
    DRAFT --> DELETED: User cancels import
    ACTIVE --> EXPIRING_SOON: now >= expiry - window\n(72h return / 14d warranty)
    ACTIVE --> PROTECTED_WARRANTY: User promotes / category=WARRANTY
    EXPIRING_SOON --> PROTECTED_WARRANTY: User promotes to Warranty
    EXPIRING_SOON --> EXPIRED: now > expiry
    PROTECTED_WARRANTY --> EXPIRING_SOON: now >= warrantyEnd - 14d
    EXPIRED --> PURGE_QUEUED: 24h grace period elapsed
    PURGE_QUEUED --> ACTIVE: User snoozes (+7d)
    PURGE_QUEUED --> PROTECTED_WARRANTY: User promotes
    PURGE_QUEUED --> DELETED: User swipes Delete (files purged)
    ACTIVE --> DELETED: User deletes manually
    DELETED --> [*]
```

## 7. Activity Diagram — Locale-Aware OCR Date Resolution

```mermaid
flowchart TD
    Start(["OCR Raw Text"]) --> ISO{"Matches ISO\nyyyy-MM-dd?"}
    ISO -->|Yes| ValidISO["Parse directly as LocalDate"]
    ISO -->|No| Slash{"Matches numeric\na/b/yy(yy)?"}
    Slash -->|Yes| GT12A{"a > 12?"}
    GT12A -->|Yes| DMY["Interpret as dd/MM/yyyy"]
    GT12A -->|No| GT12B{"b > 12?"}
    GT12B -->|Yes| MDY["Interpret as MM/dd/yyyy"]
    GT12B -->|No| Locale{"Locale.country == US?"}
    Locale -->|Yes| MDY
    Locale -->|No| DMY
    ValidISO --> Sort["Deduplicate & sort ascending"]
    DMY --> Sort
    MDY --> Sort
    Slash -->|No| Fallback["Use capture timestamp + category default window"]
    Sort --> Return(["Return epoch millis list"])
    Fallback --> Return
```

## 8. Navigation Graph Diagram

```mermaid
flowchart LR
    Inbox["Route.Inbox\n(Vault + Filter Chips + Banner)"]
    Triage["Route.Triage\n(60s Swipe Deck, NO Banner)"]
    Warranty["Route.Warranty\n(Protected Vault + Banner)"]
    Capture["Route.CaptureReview\n(Post-OCR Sheet, NO Banner)"]
    Detail["Route.Detail(captureId)\n(Edit / Calendar / Copy / Claim PDF)"]
    Settings["Route.Settings\n(Digest / Defaults / UMP Privacy)"]

    Inbox --> Triage
    Inbox --> Warranty
    Inbox --> Capture
    Inbox --> Detail
    Inbox --> Settings
    Warranty --> Detail
    Capture --> Inbox
    Detail --> Inbox
```

## 9. Release & Deployment Pipeline

```mermaid
flowchart LR
    Dev["Android Studio Dev\n(Debug + Test Ad IDs)"] --> Unit["./gradlew testDebugUnitTest\n(Parser JSON fixtures)"]
    Unit --> R8["./gradlew bundleRelease\n(R8 + shrinkResources + Prod IDs)"]
    R8 --> Check["16 KB / APK Analyzer Audit\n(lib/ alignment + manifest perms)"]
    Check --> Play["Google Play Console\nProduction Track (IN + Global Tier-1)"]
    Play --> AdMobCrawl["app-ads.txt Crawl & Live Ad Check"]
    AdMobCrawl --> Submit["Hackathon Form Submission\n(URLs + App/Pub ID + <=3m Video)"]
```
