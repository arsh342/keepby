# KeepBy: Receipts & Screenshots (`com.arsh.keepby`)

Offline-first Android utility built in Kotlin + Jetpack Compose + Room 3 (`3.0.3`) + ML Kit on-device OCR/Document Scanner + GMA Next-Gen (`1.7.0`) + UMP (`4.0.0`).

## Open and build

Open this directory in Android Studio and sync Gradle. See the [repository setup guide](../README.md#run-the-android-app) for SDK versions and build commands. Use [local.properties.example](local.properties.example) for optional release settings.

See `MANIFEST_INDEX.md` and `docs/01`–`08` for full architectural contracts and Play compliance checklists.

## Vault backup and restore

On Android 8 or newer, open **Settings → Vault backup → Create backup**. Enter and confirm a password of at least 12 characters, then choose a local destination outside KeepBy’s private storage. Keep the password separately. KeepBy cannot recover a forgotten password. Wait for the success message before moving or deleting anything. Cancelled or failed exports may leave an empty or incomplete file.

Choose **Restore**, enter the same password and select the file. Restore adds missing records and keeps the local version of any matching ID, even if the copy in the file is newer. A record you deleted since export may return. Independently imported copies have different IDs. Allow enough space for all attachments during restore, including copies that will be skipped. Restore only files you trust.

The encrypted file covers saved captures, manual deadlines, notes, OCR text, original attachments, available thumbnails, repeat schedules and alert choices. It excludes drafts, deleted entries, retailer rules, cleanup logs, device preferences, app lock and ad state. The system picker requests local files only. KeepBy has no automatic cloud sync.

The v1 format uses a random 16-byte salt, PBKDF2-HMAC-SHA256 with 600,000 iterations and Tink streaming AES-GCM-HKDF encryption. Restore validates the entire stream before inserting records. File paths are generated locally. Limits are 10,000 entries, 64 MiB per attachment, 4 GiB total media, 1 MiB metadata per entry and 16 MiB total metadata.

## Version 2.0.0 (6)

- Dialogs now open directly at the bottom of the screen without briefly appearing in the center.

## Version 1.0.5 (5)

- Field labels stay visible while you type in Quick add, Review and Details.
- Dialogs open at the bottom of the screen and keep actions visible while you scroll. Date and time pickers follow the same layout.
- Retailer rules open with the store name field focused and use the number keypad for return and warranty periods.

## Version 1.0.3 (4)

- Scan can open the phone camera if the document scanner is unavailable. KeepBy includes the on-device text recognition model for image and PDF imports.
- Return reminders now calculate the days left when the notification is sent.
- Home and Vault adapt to smaller screens and larger fonts. Calendar dates are centered, and the launch animation transitions directly into Home.

## Version 1.0.2 (3)

- Review flags possible duplicates from matching file contents, normalized OCR text or merchant and order number. You can discard the new draft or save both. The existing Vault item stays intact.
- Receipt review shows the basis for suggested return and warranty deadlines. Check the date before saving. A printed deadline takes priority over a retailer estimate.


- An empty Home offers shortcuts for returns, bills and renewals. Each opens an editable form and never creates example records. After a successful save or import, Android 13+ users without notification permission get one optional explanation. Settings → Notifications reports blocked channels and links to Android settings.
- Home → Insights shows a locale-based week or calendar month. Scheduled costs use current records, with separate totals per currency and a bill/subscription breakdown. Edits and deletions can change prior periods. Cleanup totals come from the cleanup log. No payment history is inferred.
- Settings → Privacy & home screen offers Next 7 days, Today and Payments widgets. Each opens Home and shows counts without item details. Long-press a widget and choose Edit, or use Settings to customize the content, week strip, color, transparency and highlight blur independently. Updates follow record changes and periodic launcher refreshes, so a date change can take time to appear.
- App lock is optional. Enabling, disabling and unlocking use Android biometrics or the device screen lock. Returning from the background requires authentication. The lock hides widget counts, redacts reminder content and blocks screenshots of the app. It controls UI access and does not add database encryption. Exported copies remain outside KeepBy.


- Tap the calendar on Home to browse monthly deadlines, including projected repeat dates. Select a day to see entries or add a new one. Editing an occurrence edits the saved series.
- Screenshot review now suggests bills, subscriptions and coupons from on-device OCR. Verify the date, amount, currency, alert and repeat interval before saving. If the due date is unclear, choose it manually. Repeat suggestions require explicit cadence wording.

- Use Quick add for bills, subscriptions, coupons and general reminders. Bills and subscriptions start on a monthly schedule. Choose Never for one-time entries. Repeat every 1–365 days, weeks, months or years.
- Optional costs use a three-letter currency code. Home totals scheduled charges for the next seven local dates separately by currency. These are estimates based on saved entries. KeepBy does not connect to payment providers or confirm payment.
- Room schema 4 adds nullable schedule settings. After each due day, Home or the background sweep advances repeating entries from their original date. Existing records stay one-time.
- Per-entry alerts use the existing inexact WorkManager sweep and require Android notification permission. The daily digest remains a separate setting. Choosing Never stops future repeats in KeepBy and leaves the current deadline intact. It does not cancel an external subscription.

- Home shows upcoming deadlines and links to Scan, Import and Quick add. Cleanup retains the swipe review queue. Vault combines search and category filters with warranty totals.
- Quick add saves a local deadline without media through the same repository as scanned captures. Return, event and warranty reminders use the existing notification rules. Codes appear in Home and the optional digest.

- Room schema 3 adds a nullable triage date. Snoozing pauses triage and leaves actual deadlines and deadline notifications intact. Historical deadlines overwritten by older builds cannot be recovered automatically.
- Android instrumentation uses isolated databases for migration and FTS tests. Use the debug application ID for device verification. Do not uninstall a tester’s existing app to run tests.
- Vercel serves the root repository’s `site/` at https://keepbyapp.vercel.app/. Retailer updates default to https://keepbyapp.vercel.app/retailers.json and retain local overrides. Settings links to https://keepbyapp.vercel.app/privacy.html.
- Launcher and splash use a folded white receipt on a blue gradient with clock hands forming a checkmark. The adaptive icon has a monochrome themed variant. Check scanner handoff on rotation after changing ML Kit, which contributes a portrait lock that the app manifest removes.

## Reminder and release improvements

- Choose a weekly outlook day in Settings → Notifications. Off is the default. Weekly and daily summaries share a local delivery time. WorkManager may delay delivery. A weekly notification requires at least one upcoming deadline.
- Select warranty warnings from Off, 7, 14 or 30 days. The snooze choices are 1, 3 or 6 hours. A reminder offers Snooze only when time remains. Done stops further individual alerts for that occurrence. App lock disables notification actions and redacts details.
- Monthly recap compares recorded scheduled amounts in each currency. Neither paid status nor historical exchange rates are inferred.
- Confirm deletion and choose Undo during the grace period to keep the file. Leaving the confirmation before its timer finishes cancels deletion. Claim export opens a paged PDF preview before sharing.
- Settings includes a share link and an optional local placement report. See [ad measurement](docs/06_ADMOB_AND_PLAY_COMPLIANCE.md). Google Play may offer a review after five successful save actions across at least three elapsed days, with a 120-day cooldown. Debug builds do not request reviews.

[Store listing materials and English demo](../store-listing-assets/README.md)

## Optional automation

Settings → Automation starts with every option off. Share or open images and PDFs to review them. When automatic saving is enabled, the entire shared batch must pass the deadline and duplicate checks. Quick add and reviewed imports keep their existing alert preferences.

Choose one folder in Android’s system picker to scan new or modified files. Use a dedicated local folder. Android can restrict roots such as Downloads. Only immediate children are checked, up to ten files per run, 64 MB each and the first two PDF pages. WorkManager requests a 15-minute interval. Battery restrictions can delay it. Check now queues an extra pass. An unreadable file gets one retry after new files. A second failure skips that version until it changes. Share skipped or existing files manually to review them. Stop releases access without removing saved items.

Automatic reminder settings apply to future auto-saves. Calendar export applies to all new saves with current or future dates except temporary codes. It writes one all-day event per entry to a selected writable calendar. Repeating entries export only their initial date. There is no two-way sync, backfill or automatic retry. Check failed exports in your calendar before adding an event manually.
