# MANIFEST_INDEX.md — KeepBy Android Complete Codebase

Package: `com.arsh.keepby` | Architecture: Pure Kotlin + Jetpack Compose + Room 3 (`3.0.3`) + ML Kit + GMA Next-Gen (`1.7.0`) + UMP (`4.0.0`).

## Completed App Modules
- **App Entry & Adaptive Host:** `KeepByApp.kt`, `MainActivity.kt` (edge-to-edge, UMP consent gate, share-sheet `ACTION_SEND`/`ACTION_SEND_MULTIPLE`, notification deep-link routing).
- **Theme & Icons:** `ui/theme/Theme.kt` (Ledger Clarity light/dark + `KeepBySemanticColors`), `ui/theme/KeepByIcons.kt` (custom rounded `ImageVector` paths, zero `material-icons-extended`).
- **Shared Components:** `ui/components/CaptureCard.kt`, `ui/components/KeepByComponents.kt` (`CountdownPill`, `CategoryTag`, `ThumbnailImage`, `TriageSwipeCard`, `ActionChipRow`, `EmptyStateView`, `OcrLoadingOverlay`, `RewardedUnlockDialog`).
- **Navigation:** `ui/navigation/KeepByNavHost.kt` (compact bottom nav vs `>= 600dp` `NavigationRail` + split Detail pane, ML Kit Document Scanner with low-RAM fallback, Photo Picker, PDF OpenDocument, `POST_NOTIFICATIONS` launcher, `PendingIngestQueue`, `PendingDeepLinkQueue`).
- **Screens & ViewModels:**
  - `ui/inbox/` (`InboxViewModel.kt`, `InboxScreen.kt`) — FTS5 search, category filter chips, triage callout, `AdaptiveBannerSlot`.
  - `ui/triage/` (`TriageViewModel.kt`, `TriageScreen.kt`) — swipe gesture physics + haptics, accessible buttons, streak recovery, cooldown-gated interstitial trigger, zero banners.
  - `ui/warranty/` (`WarrantyViewModel.kt`, `WarrantyScreen.kt`) — per-currency protected totals, expiry warning, Claim PDF export, `AdaptiveBannerSlot`.
  - `ui/capture/` (`CaptureViewModel.kt`, `CaptureReviewScreen.kt`) — local OCR/PDF pipeline, 5-item free batch limit + rewarded unlock, editable drafts, `DatePickerDialog`, zero banners.
  - `ui/detail/` (`DetailViewModel.kt`, `DetailScreen.kt`) — preview, `ActionChipRow` (Calendar `ACTION_INSERT`, Copy Code, Open URL, Rewarded Claim PDF), edit/promote/delete, raw OCR expander, zero banners.
  - `ui/settings/` (`SettingsViewModel.kt`, `SettingsScreen.kt`) — DataStore return/warranty defaults, digest toggle/hour, custom retailer rules (2 free + rewarded unlock), ETag rules sync, UMP Privacy Options.
- **Data & Domain:**
  - `data/db/` (`Entities.kt`, `Daos.kt`, `KeepByDatabase.kt`) — Room 3 + FTS5 + retailer rules + triage log.
  - `data/files/PrivateMediaStore.kt` — app-private import, MIME detection, bounded bitmap decoding, JPEG thumbnail generation.
  - `data/prefs/UserPrefsStore.kt` — DataStore preferences, streaks, ad cooldown timestamps, daily caps.
  - `data/remote/RetailerRulesRemoteSource.kt` — bundled `assets/retailers.json` fallback + conditional `If-None-Match` HTTPS sync.
  - `data/repository/CaptureRepository.kt` — unified data/file/prefs/rules coordination + sanitized FTS5 search.
  - `domain/ocr/` (`MlKitOcrEngine.kt`, `PdfRasterizer.kt`, `DocumentScannerHelper.kt`).
  - `domain/parser/` (`CaptureParser.kt`, `DateExtractor.kt`, `MoneyExtractor.kt`).
  - `domain/export/PdfClaimGenerator.kt` — styled multi-page A4 PDF dossier with embedded receipt image.
  - `domain/reminder/` (`AlertScheduler.kt`, `NotificationHelper.kt`, `CalendarIntentLauncher.kt`).
- **Monetization:** `ads/ConsentManager.kt`, `ads/AdController.kt` (cooldown/cap state machine + `AdSdkGateway` interface), `ads/AdaptiveBannerSlot.kt`.
- **Resources & Assets:** `app/src/main/assets/retailers.json`, `../site/{index.html,privacy.html,retailers.json,app-ads.txt}`, adaptive launcher icons + monochrome `ic_notification.xml`, expanded `strings.xml`.
- **Unit Tests & Fixtures:** `app/src/test/resources/fixtures/sample_captures.json` (41 fixtures), `CaptureParserTest.kt`, `FormattersTest.kt`.

## Remaining Device / External Verification Items
1. On-device smoke test of live ad loads/shows (`GmaNextGenGateway` + `AdaptiveBannerSlot` are wired against ads-mobile-sdk 1.7.0 and compile/R8-verified) using registered test devices — never self-click production ads.
2. Confirm `com.android.tools:desugar_jdk_libs:2.1.5` patch resolution and verify `libdatastore_shared_counter.so` 16 KB ELF page alignment in APK Analyzer before Feb 1, 2027.
3. Supply production `ADMOB_APP_ID`, ad unit IDs, and signing configuration in `local.properties` / CI, verify the deployed `../site/app-ads.txt` and `../site/privacy.html`, and run closed-track testing on physical phones and foldables.
