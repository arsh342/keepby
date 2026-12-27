# 08 — Test Plan & Release Roadmap

## First save and return visits

- On a fresh Android 13+ debug install, try a Home shortcut and cancel it. No entry or permission request should appear. Save a bill or import a receipt. Decline the reminder offer and save again after a restart. The offer should stay dismissed.
- On a separate fresh install, continue through the reminder offer. Check both Android permission outcomes. In Settings, check the displayed status with the app, deadline and digest channels individually disabled. Re-enable notifications and return to the app.
- Check a digest containing a manual bill or repeat. It should open Home. A digest containing only expired items should open Cleanup. Confirm overlapping immediate and periodic checks produce one alert per stage.
- With test ads, compare three and four records on Home. Verify one slot after record three only when a fourth follows. On Vault compare zero, one and four records. Only populated unfiltered lists show one slot above the saved count. Test Cleanup with an empty queue, active cards and a completed session. Only completed results without an interstitial or recovery offer can show a banner. Check Insights on phone and tablet with populated and empty weeks and months. Only populated periods show one slot below the summary. Scroll slowly past the floating controls on compact and expanded windows. Check that a focused empty search, category filters, split detail and the keyboard suppress the banner. Never interact with live ads during verification.

## Receipt review and local backup

- Import an upright and rotated copy of a receipt. Verify the suggested title, total and return date against the original. Check that discarding one draft clears a batch-only duplicate warning.
- Export a small test Vault with a PDF, a photo and a repeating bill to local storage. Confirm a successful completion before leaving. On another test installation, restore the file and verify search, previews, recurrence, notes and the ability to open the original. Repeat after editing a restored item. The local edit must remain.
- Test incorrect passwords and incomplete files with isolated records. Check that no rows or attachments remain from failed restores. Check picker cancellation, rotation, app lock and low storage separately.

## Automated Verification Commands

```bash
# Pure Kotlin unit tests (OCR parser, dates, currencies, fixtures)
./gradlew testDebugUnitTest

# Debug APK compile & manifest verification
./gradlew assembleDebug

# Release signed AAB (requires local.properties prod AdMob IDs & keystore)
# ndk.debugSymbolLevel = "SYMBOL_TABLE" embeds native debug symbols in the AAB
# (BUNDLE-METADATA/.../*.so.sym) so Play Console can symbolicate native crashes
# and the "no debug symbols uploaded" warning does not appear. For APK builds
# the same symbols are written to app/build/outputs/native-debug-symbols/release/
# native-debug-symbols.zip for manual upload. NDK is pinned
# (ndkVersion in app/build.gradle.kts) so AGP finds the strip/symbol tools.
# Signed CLI builds: add storeFile/storePassword/keyAlias/keyPassword to
# local.properties (gitignored) — see signingConfigs in app/build.gradle.kts.
./gradlew bundleRelease

# 16 KB page-size alignment verification (before Play upload)
zipalign -c -P 16 -v 4 app/build/outputs/apk/release/app-release.apk
```

## QA Test Matrix

| Area | Test Case | Pass Criteria |
|---|---|---|
| Calendar | Browse January 31 to February, add an entry, rotate and return | Month-end clamps to the last valid day. Quick add preserves the selected date. Recurring entries open the saved series |
| OCR review | Import a bill with an issue date, price and due date, then an undated coupon | Review suggests the due date and amount. Save waits for a coupon date. No banner appears in review |
| Recurrence | Create a monthly subscription on January 31, change price and advance past February | The next date returns to March 31. Alerts reset once and Vault search keeps a single result |
| Costs | Add bills in two currencies and a repeating daily charge | Week totals remain separate by currency and reflect all occurrences |
| Alerts | Test Off, on-day and advance alerts with notification permission granted and denied | One eligible alert per cycle, with no per-entry alert when disabled. Test the digest independently |
| Coupons | Save, copy, edit and search a coupon code | Code persists across restart and cannot be converted to a warranty |
| Quick add | Save a timed event, a code and a return without attachments | Records survive restart, appear on the selected date, are searchable and can be deleted without file access |
| Home and Vault | Filter by day, then by category and search text | Counts match saved items. Clearing filters restores all results. No ads appear in filtered lists |
| Share Sheet | Share 1 screenshot, 5 screenshots, 1 PDF invoice | Copies to `filesDir/captures/`; parses & opens `CaptureReview`; revoking source URI does not break view |
| OCR / Locale | US `03/04/2027` vs IN/UK `03/04/2027` | US parses Mar 4; IN/UK parses Apr 3 |
| Low-RAM Fallback | Device/emulator `< 1.7 GB` RAM | Scanner falls back gracefully to Photo Picker without crash |
| Calendar | Tap "Add to Calendar" on `EVENT_TICKET` | Opens default calendar (e.g., Samsung Calendar) pre-filled with title & start/end time; zero calendar permissions |
| Triage | Swipe Left / Right / Up + accessible buttons | File deleted on disk, `bytes_reclaimed` increments, streak persists across app restart |
| UMP & Ads | EEA debug geography test + India default | Consent form shown once; `MobileAds.initialize` fires after consent; test ads load; zero live ads in debug |
| Rewarded Gate | Dismiss rewarded video early vs complete | Early close does NOT export PDF; completed reward exports valid A4 PDF via `FileProvider` |
| Responsive | Phone portrait, folded cover, unfolded `>= 600dp`, dark mode | No clipping, no overlap with gesture bar/banners, floating tabs change axis and hide during keyboard input |
| R8 Release | Run signed release AAB via Play Internal Testing | OCR, Scanner, Room 3 FTS5, DataStore, UMP, GMA Next-Gen all work minified |

## Import and reminder regression checks

Use synthetic files and an isolated test calendar with the debug package. Keep the Play installation and personal calendars untouched.

| Scenario | Expected result |
| --- | --- |
| Import a return or warranty at noon on its printed final day | The deadline remains active until the end of that local day. |
| Import a ticket with separate booking and show dates | The show date appears in review and the agenda. A date correction moves the alert cutoff and the following midnight together, including daylight-saving changes. |
| Snooze a ticket close to its start | The action disappears if the delay would reach the start. Old actions cannot schedule a reminder for a changed event. |
| Import empty or unreadable images | The source remains intact. KeepBy removes the failed copy. |
| Select a folder, add 11 items and make one temporarily unreadable | Existing items stay excluded. Each check handles at most ten files. New files take priority over one retry of a failed version. |
| Stop watching during OCR, then restart the app | No future files from that folder should be saved. Verify Android released the grant. |
| Revoke calendar permission before a batch save | Vault entries remain saved. The calendar failure appears in Settings. Restoring access does not backfill old events. |
| Use a calendar provider that rejects one event | Remaining eligible events still export unless calendar access is lost. Check for duplicate events manually before repeating an export. |

Previously saved dates and previously exported events are unchanged. Verify a manual date correction on a pre-update entry before rollout.

## Schedule (Dec 24, 2026 – End of Apr 2027)

1. **Dec 24 – Dec 31, 2026 (Foundation):** Hackathon registration. Lock `com.arsh.keepby`, host `../site/` (`app-ads.txt`, `privacy.html`, `retailers.json`). Complete Room 3 schema, `CaptureParser` + 40 real OCR fixtures, `PrivateMediaStore`, and unit tests.
2. **Jan 1 – Jan 10, 2027 (Features + UI + Ads):** Build Share Sheet ingestion, Doc Scanner, Photo Picker, `PdfRasterizer`, Compose screens per `docs/07_DESIGN_LANGUAGE.md`, `PdfClaimGenerator`, `WorkManager` alerts, UMP `4.0.0`, and GMA Next-Gen `1.7.0` (test IDs).
3. **Jan 11 – Jan 18, 2027 (QA + Play Production Upload):** Full QA matrix, 16 KB alignment & Data Safety audit, store screenshots (phone + tablet/foldable), submit **public production release** (India + US/UK/CA/AU/DE/SG) immediately to absorb review & AdMob readiness delays.
4. **Late Jan – Feb 2027 Deadline:** Verify live ads serve on external devices (never self-click). Record `<= 3 min` English demo video (no copyrighted audio). Submit store URL, Publisher ID, App ID before deadline.
5. **Mar – Apr 2027 (Incubation & Optimization):** Ship iterative updates tuning return-window defaults, OCR regex misses, rewarded unlock conversion, and UA campaigns focused on highest-ROAS Tier-1 regions.
