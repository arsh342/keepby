# AGENTS.md — Authoritative Operating Manual for AI Coding Agents

Read this file first before creating, editing, or refactoring any file in `com.arsh.keepby`.

## 1. Project Identity

- **Name:** KeepBy (`KeepBy: Receipts & Screenshots`)
- **Application ID:** `com.arsh.keepby`
- **Problem:** Users screenshot receipts, return policies, warranties, event tickets, and temporary codes so they do not forget them—then lose them in photo galleries and miss deadlines.
- **Solution:** Every disposable capture has an expiration date. KeepBy ingests via OS Share Sheet, ML Kit Document Scanner, Android Photo Picker, and PDF import; runs on-device ML Kit OCR; deterministically classifies into 4 buckets (`RETURN_REFUND`, `WARRANTY`, `EVENT_TICKET`, `TEMP_CODE`); generates reminders, calendar handoffs, quick-copy actions, and Claim PDF dossiers; and drives daily retention through a 60-second swipe-to-purge triage queue.
- **Business Goal:** Google AdMob App Incubator Hackathon (Emerging Publishers track). AdMob revenue is Gate 1 (top 8 finalists per track); Creativity, UX, Ad Fit, Market Size, and Retention decide winners at Gate 2.

## 2. Hard Architectural Invariants (Never Violate)

1. **Pure Kotlin Android-only:** No Rust, no NDK/JNI, no Flutter, no React Native, no iOS target, no KMP.
2. **Zero backend database / zero accounts:** Do not add Firebase Auth, Firestore, Cloud Storage, or remote OCR/LLM APIs. Private photos and PDFs must never leave the device.
3. **One source of truth:** Room 3 (`androidx.room3:room3-runtime:3.0.3`) with `BundledSQLiteDriver()` (`androidx.sqlite:sqlite-bundled:2.7.1`) is the sole structured store. Use `suspend` DAO calls and `Flow` reads only. Do NOT switch back to `AndroidSQLiteDriver()`: framework SQLite lacks the FTS5 module on some devices/emulators and crashes DB creation (`no such module: FTS5`); the bundled build is compiled with `SQLITE_ENABLE_FTS5`.
4. **No legacy Play Services Ads:** Use `com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0` (GMA Next-Gen). Do NOT import `com.google.android.gms:play-services-ads`.
5. **No deprecated Material Icons:** Do NOT add `material-icons-core` or `material-icons-extended`. Add Material Symbols Rounded Compose `ImageVector`s to `ui/theme/KeepByIcons.kt`.
6. **Consent before SDK init:** Call `ConsentManager.requestConsentUpdate(activity)` before calling `MobileAds.initialize(...)`. Always run `MobileAds.initialize(...)` on `Dispatchers.IO`.
7. **Manual DI via `AppContainer`:** Do not introduce Hilt/Dagger/Koin unless explicitly requested; keep build fast and transparent.
8. **Do not break `targetSdk = 36`:** Keep `compileSdk = 37` and `targetSdk = 36` for v1. Do not raise `targetSdk` to 37 before verifying API 37 runtime behavior.

## 3. Forbidden Permissions (Manifest Guardrail)

Never add any of the following to `app/src/main/AndroidManifest.xml`:
- `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE` (use Android Photo Picker)
- `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` (use `WorkManager` + inexact notifications)
- `CAMERA` (ML Kit Document Scanner handles capture out-of-process)
- `ACCESS_FINE_LOCATION` / `READ_CONTACTS` / `READ_CALL_LOG`

Calendar exception. Request `READ_CALENDAR` and `WRITE_CALENDAR` only for explicit automatic export to a user-selected writable calendar. Never read existing events. Keep manual export permission-free via ACTION_INSERT.

## 4. Coding & Dependency Rules (December 2026 Baseline)

- **AGP 9.5 built-in Kotlin:** Do NOT apply `org.jetbrains.kotlin.android` in `app/build.gradle.kts`.
- **Core artifact:** Use `androidx.core:core:1.20.0` (not `core-ktx`, merged as of `1.19.0`).
- **KSP2:** Pinned at `2.3.12`. Do NOT bump to `2.3.15` (known concurrent-execution defect #3286).
- **Room 3 package:** Imports come from `androidx.room3.*`, NOT `androidx.room.*`. No `SupportSQLiteDatabase`.
- **UI Consistency:** All colors, spacing, shapes, typography, and component anatomy MUST follow `docs/07_DESIGN_LANGUAGE.md`. Do not hardcode hex values outside `ui/theme/Theme.kt`.
- **Ad Isolation:** Banner slots (`AdaptiveBannerSlot`) are permitted ONLY on `Inbox`, `Warranty`, and archive/stats surfaces—never adjacent to swipe cards, scanner CTA, or copy-code chips.
- **No accidental live-ad traffic:** Debug builds use Google sample test IDs strictly. Never put production ad unit IDs in code or commit `local.properties`.

## 5. Task Execution Workflow for AI Agents

1. Before editing UI -> inspect `docs/07_DESIGN_LANGUAGE.md`.
2. Before editing parser/dates/money -> inspect `docs/05_OCR_PARSER_SPEC.md` and update JSON fixtures in `app/src/test/resources/fixtures/`.
3. Before editing DB entities -> bump `KeepByDatabase` version, write a `Migration`, and keep Room schema export enabled (`app/schemas`).
4. Before editing AdMob/UMP -> inspect `docs/06_ADMOB_AND_PLAY_COMPLIANCE.md`.
5. Run `./gradlew testDebugUnitTest` after domain/parser changes and `./gradlew assembleDebug` after manifest/UI/Gradle changes.
