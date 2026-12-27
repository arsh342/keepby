# 06 — AdMob Monetization & Google Play Compliance

## Verified SDK Baseline (December 2026)

- **GMA Next-Gen SDK:** `com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0` (Legacy `play-services-ads` deprecates June 30, 2027).
- **UMP SDK:** `com.google.android.ump:user-messaging-platform:4.0.0`.
- **Mandatory Manifest Entry:** `com.google.android.gms.ads.APPLICATION_ID` meta-data is still required by UMP `4.0.0`, and `InitializationConfig.Builder(appId)` takes the App ID programmatically for GMA Next-Gen.
- **Background Init:** Call `MobileAds.initialize(...)` on `Dispatchers.IO` before any ad load to prevent ANRs and `UninitializedPropertyAccessException`.

## Release IDs

Set the following properties in the ignored Android project `local.properties` or configure matching CI environment variables. Environment values take precedence.

| Property | Purpose |
|---|---|
| `ADMOB_APP_ID` | App ID with a tilde, shared by the manifest and SDK |
| `AD_UNIT_BANNER` | Inline adaptive banner |
| `AD_UNIT_INTERSTITIAL` | Standard interstitial |
| `AD_UNIT_REWARDED` | Opt-in rewarded ad |
| `AD_UNIT_APP_OPEN` | Foreground return |
| `AD_UNIT_REWARDED_INTERSTITIAL` | Reserved, no placement or requests |
| `AD_UNIT_NATIVE` | Reserved for Native Advanced, no placement or requests |

Run `./gradlew :app:checkReleaseAds` before packaging. Release builds validate the required keys, publisher consistency and distinct unit IDs. A checkout with no IDs uses samples and prints a warning. Never submit that build as a monetized release. Debug always uses [Google sample units](https://developers.google.com/admob/android/next-gen/test-ads).

## Ad Placement Matrix & Guardrails

| Format | Allowed Placements | Forbidden Placements | Frequency Cap / Gate |
|---|---|---|---|
| **Rewarded Video** (Primary eCPM) | (1) Warranty Claim PDF Dossier export, (2) Bulk batch import >5 items per sweep, (3) Custom retailer rule slots beyond free 2, (4) Daily triage streak recovery | Blocking basic single-item capture, viewing saved receipts, or reading countdowns | Strictly user opt-in with value disclosure sheet |
| **Interstitial** | End of a full completed daily triage queue; end of completed batch import summary | App launch, camera/scanner launch, editing dates, tapping Calendar/Copy chips | Minimum `240s` (4 min) cooldown; skipped on first session |
| **App Open** | Foreground return after ≥5 min in background (`MainActivity.onStart`; shipped implementation) | First start ever; immediately returning from Share-sheet/deep-link intents; while a consent form is pending | Max `2` impressions per calendar day; post-onboarding only (also skipped on first install session) |
| **Inline adaptive banner** | Home after three records when a fourth follows, populated Vault below categories, Insights below populated summaries, completed Cleanup statistics when the interstitial is skipped | Empty states, search, filters, active Cleanup deck, streak recovery offer, Quick add, Review, Detail and Settings | One slot per screen, up to 120dp high. Wait for full clearance from floating controls before loading. Hide during focused search, split detail and the reminder offer. |

## Invalid Traffic Rules (Hackathon Rule 10.1 / 10.2)

- Debug builds (`applicationIdSuffix = ".debug"`) MUST use Google sample test IDs exclusively.
- Register developer physical devices as test devices in AdMob UI before smoke-testing production ads.
- Never tap, incentivize clicks on, or repeatedly reload live ads.

## `app-ads.txt` & Domain Setup

1. Check the developer website in the public Play listing. [Google’s instructions](https://support.google.com/admob/answer/9363762?hl=en) specify the root of that website.
2. Use [KeepBy on Vercel](https://keepbyapp.vercel.app/) as the Google Play developer website and [the privacy page](https://keepbyapp.vercel.app/privacy.html) as the privacy policy. The deployment root is `site/` in this repository.
3. Check [the root app-ads.txt](https://keepbyapp.vercel.app/app-ads.txt) for HTTP 200 and the expected DIRECT publisher line. After the website is visible on Google Play, request a recheck in AdMob. A successful HTTP response alone does not confirm AdMob approval.

## Google Play Policy & February 2027 Enforcement Checklist

- [ ] `targetSdk = 36` (Android 16; required since Aug 31, 2026) and `compileSdk = 37`.
- [ ] Check calendar permission rationale and privacy disclosures. Deny both calendar permissions and verify manual export. Test opt-in with an isolated calendar and verify category and date only.
- [ ] Zero forbidden permissions in merged release manifest (`READ_MEDIA_IMAGES`, `USE_EXACT_ALARM`, `CAMERA`, `ACCESS_FINE_LOCATION`, `READ_CONTACTS`, `READ_CALL_LOG`).
- [ ] Inspect merged release manifest for transitive permissions added by GMA Next-Gen `1.7.0` (`READ_PHONE_STATE`, `ACCESS_COARSE_LOCATION`, `READ_BASIC_PHONE_STATE`, `WAKE_LOCK`) and match Play Console **Data Safety** disclosures accurately.
- [ ] **16 KB page size check (enforced Feb 1, 2027):** Open release APK/AAB in Android Studio `Build -> Analyze APK -> lib/` and check alignment column (especially `libdatastore_shared_counter.so` from DataStore). Run `bundletool` / `zipalign -c -P 16 -v 4` before upload.
- [ ] **DEX optimization / memory budgets (Feb 2027):** Release build has `isMinifyEnabled = true` and `isShrinkResources = true`.
- [ ] **Trader status declaration (due Feb 1, 2027):** Complete in Play Console.
- [ ] **Large-screen resilience:** Do NOT lock portrait orientation; test phone, unfolded foldable (`>= 600dp`), and folded ratios.

### Debug payment diagnostics

When the SDK provides a paid event for a test ad, debug builds log its format, value in micros, currency and precision under `KeepByAds`. These callbacks do not measure production revenue. The diagnostic adds no backend or persistent storage. Use AdMob reports for live revenue.

## Placement evaluation

The release still uses the original four formats. Settings → Local diagnostics is opt-in. Toggle it off to delete its records. No report is sent to the developer. Debug events are test data. For publisher-wide performance use AdMob reporting and Play Console retention reports. Home, Vault, Insights and Cleanup results share a banner unit ID. Local diagnostics separate the four placements. Separate unit IDs would be needed for placement-level comparisons in standard AdMob ad unit reports.

- The device report records SDK impressions, reward grants and estimated paid callbacks by placement. Amounts are summed in micros per currency. Grant rate uses earned rewards divided by impressions, without credit for loads or failed shows. Partial windows and late callbacks can distort estimates.
- Compare the fraction of active days followed by another visit exactly one or seven local dates later. Exclude dates whose follow-up window is still open. These are observations on one installation. They do not measure a causal effect or retention across a cohort.
- Keep a baseline for the current formats first. Compare return visits, crashes, and report quality before attempting a randomized, consent-aware experiment. Use sample ads in development. Never use staff ad clicks or artificial traffic to measure results.

### Additional formats under evaluation

The Android tests use placeholders only. Neither candidate makes SDK requests or ships in the app.

| Candidate | Trial | Decision |
| --- | --- | --- |
| Native | Substitute a clearly labeled sample in the existing long Vault list slot. Confirm filtering and search remove the placement. | Hold until there is a baseline. Before SDK testing, provide AdChoices space, asset attribution, safe scrolling and media lifecycle handling. Replace the banner in the trial arm. |
| Rewarded interstitial | After completed cleanup, offer an optional streak recovery with a visible Skip control. The skip test must leave cleanup complete. | Hold. The existing interstitial and voluntary recovery overlap here. Never stack them. Validate actual reward callbacks, intro, declining, failures, consent and cooldown with test inventory before considering release. |

References include [paid callbacks](https://developers.google.com/admob/android/next-gen/impression-level-ad-revenue) and [rewarded interstitial guidance](https://developers.google.com/admob/android/rewarded-interstitial).
