# 01 — Product & Hackathon Context

## What KeepBy Is

KeepBy (`KeepBy: Receipts & Screenshots`, package `com.arsh.keepby`) is an Android utility that turns disposable visual captures—screenshots, paper bills, and PDF invoices—into tracked deadlines, calendar events, quick-copy chips, and scheduled photo cleanup.

**Core Thesis:** Every screenshot, receipt, or invoice you save has an expiration date. Traditional photo galleries store everything permanently and remind you of nothing. KeepBy extracts the deadline on-device and reminds you both *to act before expiry* and *to delete after expiry*.

## Why This Product Exists (Validated Daily Friction)

1. **Screenshot Graveyard:** Users screenshot tickets, coupon codes, Wi-Fi passwords, and return policies so they remember them—then bury them under thousands of personal photos.
2. **Missed Return Windows & Lost Warranties:** Consumers miss 7/14/30-day return cutoffs or cannot locate purchase bills/serial numbers when claiming hardware warranties.
3. **App Bloat Fatigue:** Users reject mandatory account creation, cloud uploads of personal bills, and recurring subscriptions for simple reminder tasks.

## Hackathon Alignment (Google AdMob App Incubator — Emerging Publishers)

- **Track:** Emerging Publishers (first public Play Store publication on or after 1 January 2026).
- **Eligibility:** Brand-new package ID `com.arsh.keepby` with zero prior AdMob revenue; India download availability enabled alongside global Tier-1 markets (US, UK, Canada, Australia, Germany, Singapore).
- **Gate 1 (Revenue Selection):** Top 8 apps per track advance to the finale ranked by total AdMob revenue. Passive utilities risk low daily impressions, so KeepBy pairs deadline tracking with a **daily 60-second swipe-to-purge triage loop** (storage reclaimed + streak).
- **Gate 2 (Judging Criteria):** Creativity & innovation, UI/UX quality, Ad monetization fit, Global market size, and Retention decide winners once judges receive the anonymized ordinal revenue ranking.

## Four Supported Categories (v1)

| Category | Typical Capture | Action Generated | Expiry / Purge Rule |
|---|---|---|---|
| `RETURN_REFUND` | Shopping screenshot, PDF invoice, paper receipt | Return countdown card; 72h & 24h alerts | Prompts "Keep as Warranty" or "Purge" after window ends |
| `WARRANTY` | Electronics bill, appliance invoice, serial sticker | Protected Warranty Vault entry; 14-day pre-expiry alert; Claim PDF export | Excluded from auto-purge |
| `EVENT_TICKET` | Concert/flight/movie ticket screenshot | 1-tap `ACTION_INSERT` Calendar handoff (e.g., Samsung Calendar) | Purge-queued 24h after event date |
| `TEMP_CODE` | Coupon, OTP, tracking number, Wi-Fi, URL | 1-tap Copy Code / Open Link chips | Purge-queued 7 days after capture |

## Strict v1 Scope Cuts (Ship by Mid-January 2027)

Included in v1:
- OS Share Sheet (`ACTION_SEND`, `ACTION_SEND_MULTIPLE`), ML Kit Document Scanner, Android Photo Picker, PDF page 1–2 rasterizer.
- On-device ML Kit Latin OCR + deterministic Kotlin parser (`USD`, `INR`, `GBP`, `EUR`; locale-aware dates).
- Room 3.0.3 + FTS5 search, private file store, `WorkManager` deadline & daily digest alerts, `ACTION_INSERT` calendar export, Claim PDF export.
- Daily swipe triage deck, streak counter, reclaimed MB tracker.
- GMA Next-Gen `1.7.0` + UMP `4.0.0` ads.

Explicitly CUT from v1:
- User accounts / cloud sync / login walls.
- Gmail OAuth / bank scraping (verification exceeds hackathon timeline).
- Expense budgeting charts / accounting categories.
- Non-Latin OCR packs (Devanagari/CJK deferred to post-v1 updates).
- LLM/cloud OCR APIs.
- Background gallery auto-scan (`READ_MEDIA_IMAGES` deferred/avoided to prevent Play rejection).
