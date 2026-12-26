# 07 — Design Language Specification (Samsung One UI style)

Authoritative UI/UX contract for every screen in `com.arsh.keepby`. Chrome
follows the Samsung One UI system as implemented in Pods and GameVault
(foundational tokens shared by both apps; KeepBy file references in §11).
Content semantics (deadline urgency, capture categories) stay KeepBy-specific
on top of the One UI chrome. No component may introduce ad-hoc hex colors,
arbitrary corner radii, unapproved fonts, or inconsistent spacing.

## 1. Visual Personality & Principles

1. **Calm One UI, Not Loud Utility:** grey page (`#F1F1F3`) with near-white
   raised blocks and a single Samsung blue accent. Flat tone separation —
   cards/blocks carry no border and no elevation; only floating chrome
   (tab pill, FAB, dragged triage card) casts a shadow.
2. **Deadline-First Hierarchy:** every card answers three questions in under
   1 second: *What is it? When does it expire? What action matters?*
3. **One-Handed Speed:** primary actions sit in the lower thumb zone;
   destructive purge lives behind deliberate horizontal swipe thresholds or
   confirmed dialogs.
4. **Honest Ad Separation:** ad slots sit visibly separated from functional
   controls using tonal container steps — never disguised as content rows.

## 2. Color System (WCAG AA >= 4.5:1 text contrast)

Fixed One UI schemes mapped onto Material 3 roles (`ui/theme/Theme.kt`,
`KeepByColors`). No dynamic colour. Same values as Pods/GameVault.

| Token | Light | Dark |
|---|---|---|
| `primary` | `#225FDB` | `#3168DF` |
| `onPrimary` | `#FFFFFF` | `#FFFFFF` |
| `primaryContainer` / `onPrimaryContainer` | `#DCEBFF` / `#00264D` | `#073B77` / `#DCEBFF` |
| `background` (page) | `#F1F1F3` | `#010102` |
| `surface` (blocks/cards) | `#FCFCFF` | `#17171A` |
| `surfaceContainerLow` | `#FCFCFF` | `#17171A` |
| `surfaceContainerHigh` | `#ECECEE` | `#17171A` |
| `surfaceContainerHighest` | `#EAEAEA` | `#252528` |
| `onSurface` | `#1C1C1E` | `#F5F5F5` |
| `onSurfaceVariant` | `#606069` | `#98989C` |
| `outline` / `outlineVariant` | `#79747E` / `#CAC4D0` | `#8F8F8F` / `#48484A` |
| `secondary` / `secondaryContainer` | `#4C6F96` / `#DCEBFF` | `#8DBBFF` / `#073B77` |
| `error` / `errorContainer` | `#BA1A1A` / `#FFDAD6` | `#FFB4AB` / `#93000A` |

### Semantic urgency & category accents (KeepBy content layer)

| Semantic State | Hex (Light Tint Bg / Text) | Rule |
|---|---|---|
| **Urgent (`<= 48h` / Overdue)** | `#FCE8E6` / `#B3261E` | Return cutoff closing inside 48h or already expired |
| **Soon (`3–7 days`)** | `#FEF3C7` / `#B45309` | Upcoming return window or warranty expiring within 14d |
| **Safe (`> 7 days` / Protected)** | `#E6F4EF` / `#1B6B4F` | Healthy remaining window |
| **Warranty Category Tag** | `#E8ECF9` / `#34479C` | Protected hardware proof pill |
| **Event Category Tag** | `#E0F2F4` / `#0E6470` | Ticket / Calendar handoff pill |
| **Temp Code Category Tag** | `#EDF0F2` / `#4B5563` | Coupon / OTP / tracking pill |

*(Rule: Never rely on color alone for urgency. Every status pill pairs color
with explicit text such as "2d left", "Expired", or "Protected".)*

## 3. Typography Scale

Font family: system sans (Roboto / One UI Sans where the device provides
`sec`). **Tabular numerals** (`fontFeatureSettings = "tnum"`) mandatory for
countdown timers, dates, monetary values, and MB reclaimed counters.

| Style | Size / Line Height | Weight | Usage |
|---|---|---|---|
| `displaySmall` | `38sp / 46sp` | SemiBold | Large display text |
| `headlineLarge` | `32sp / 40sp` | SemiBold | Reserved for large page titles |
| `headlineMedium` | `31sp / 39sp` | SemiBold | Screen headers (KeepBy, Vault, Cleanup) |
| `headlineSmall` | `24sp / 32sp` | SemiBold | Sub-headers, detail titles |
| `titleLarge` | `22sp / 28sp` | SemiBold | Top-app-bar titles |
| `titleMedium` | `16sp / 24sp` | SemiBold (+0.15sp) | Capture card title, emphasis rows |
| `titleSmall` | `14sp / 20sp` | Medium | Section titles above grouped blocks (onSurfaceVariant) |
| `bodyLarge` | `17sp / 23sp` | Normal | List row names, sheet copy, field inputs |
| `bodyMedium` | `14sp / 20sp` | Normal | Vendor, amount, order ID metadata |
| `labelLarge` | `14sp / 20sp` | SemiBold (+0.1sp) | Buttons, primary action chips |
| `labelMedium` | `12sp / 16sp` | Medium (+0.5sp) | Navbar labels (tracking overridden to 0 there) |
| `labelSmall` | `11sp / 13sp` | Medium (+0.5sp) | Countdown pills, category tags, ad disclosure |

## 4. Spacing, Shape & Elevation

- **Base Grid:** `4dp` multiples strictly (`4, 8, 12, 16, 20, 24, 32`).
- **Screen Horizontal Padding:** `12dp` on each outer edge of the content pane, matching the floating phone tabs. Use `KeepByThemeTokens.pageMargin`.
- **Card/Block Padding:** `20dp` horizontal, `12dp` vertical (list cards);
  grouped settings blocks use `20dp × 16dp`.
- **Minimum Touch Target:** `48dp x 48dp` for every tappable icon, chip, and action; navbar items are 48dp tall.
- **Corner Radii (`KeepByShapes`):**
  - `extraSmall`: `28dp` (text fields)
  - `small`: `8dp` (inline badges)
  - `medium`: `20dp` (secondary containers, streak chip)
  - `large`: `28dp` — the signature One UI block radius: capture cards,
    grouped settings blocks, dialogs, search field
  - `extraLarge`: `28dp` (triage swipe deck card, modal bottom sheets)
  - `full`/`CircleShape`: pills, filter/action chips, FAB, swipe-deck image
- **Elevation:** flat tonal layering (`surface` blocks on grey `background`,
  no borders, no shadow). Shadow reserved strictly for floating chrome:
  navbar pill + FAB (6dp), active dragged Cleanup card.

## 5. Iconography System

Three sources, no icon font, no `material-icons-extended`:

1. **One UI Icons library** (`io.github.oneuiproject:icons:1.1.0`, MIT;
   `dev.oneuiproject.oneui.R as OneUiR`) — 24dp vector glyphs.
   Naming: `<name>` = filled silhouette (selected state),
   `<name>_outline` = stroked (transparent fill, ≈1.5 stroke, round cap/join,
   unselected state). Always pass an explicit Compose `tint`; library paints
   are placeholders. Used for: navbar/rail glyphs, FAB (`ic_oui_camera`),
   search field (`ic_oui_search`).
2. **Local vector pairs and outlines** for glyphs the library lacks, following the
   Pods pattern: 24dp vector XML in `res/drawable/`, transparent fill, 1.5
   stroke, round cap/join, an open doorway for Home and a tilted broom for Cleanup.
3. **Custom `ImageVector`s** in `ui/theme/KeepByIcons.kt` for KeepBy-specific
   actions (scan, snooze, export, warranty shield, ticket/tag fallbacks).

Sizes: 24dp in the navbar, FAB and icon buttons; 22dp in list rows.
Selection is carried by filled↔outline swap + label weight — never by tint
colour change.

Navbar glyph pairing:

| Tab | Selected (filled) | Unselected (outline) |
|---|---|---|
| Home | `ic_oui_home` | `ic_tab_home_outline` |
| Cleanup | `ic_tab_cleanup` | `ic_tab_cleanup_outline` |
| Vault | `ic_oui_lock` | `ic_oui_lock_outline` |
| Settings | `ic_oui_settings` | `ic_oui_settings_outline` |

## 6. Adaptive Layout & Navigation (`WindowSizeClass`)

| Width Class | Navigation Chrome | Layout Pattern |
|---|---|---|
| Compact (`< 600dp`, phones, folded) | Samsung One UI floating capsule navbar (4 destinations: `Home`, `Cleanup`, `Vault`, `Settings`) + circular add action on Home and Vault | Single pane vertical list |
| Medium / Expanded (`>= 600dp`, unfolded foldables, tablets) | Vertical floating capsule in the bottom trailing corner when height is at least 360dp | Centered empty states. Populated lists can show detail alongside the list. |

Edge-to-edge enabled (`enableEdgeToEdge()`); the floating pill is a true
overlay inside the content area (content scrolls behind it), with the system
navigation-bar inset + 2dp below it — never docked in Scaffold `bottomBar`
space, so no tinted strip sits behind it. Lists reserve 152dp bottom padding
(pill + FAB stack); Cleanup/Settings reserve 96dp.

### Floating pill navbar spec (`FloatingTabs.kt`)

- Keep the main content inside safe drawing insets. Hide tabs and the camera action during keyboard input, including the inset animation.
- The vertical capsule is 56 × 200dp with four 48dp icon targets and accessible destination names. Place a 56dp search circle 8dp below the capsule, 12dp from the bottom and trailing safe edges. Search opens Vault, clears the category filter and focuses the search field. Place the add action beside search when available. Overlay the controls on full-width content. Keep scroll-end clearance for trailing actions without reserving a sidebar.
- Settings uses independently scrolling preferences and retailer rules when its usable area reaches 620 × 460dp.

- **Container:** full capsule (`CircleShape`) with Haze glass —
  `blurRadius = 12.dp`, `backgroundColor = barColor`,
  `tints = [barColor @ 0.9f]`, `noiseFactor = 0f`;
  `barColor` = white (light) / `#252527` (dark, `KeepByColors.NavBar*`);
  shadow 6dp, no border. The bar is a true overlay: content extends behind
  it to the screen bottom (no reserved empty band above the pill);
  scroll-end clearance lives inside the lists themselves.
- **Phone geometry:** total height **56dp** (4dp inner padding + 48dp items),
  max content width from 12dp side margins, positioned at system
  nav-bar inset + 2dp above the screen bottom like Pods (Scaffold's
  `innerPadding` already reserves the inset — do not add
  `navigationBarsPadding()` again or the bar floats ~24dp too high).
- **Highlight:** full-item-width capsule in `onSurface @ 11%`, slides between
  tabs with `animateDpAsState` tween **250ms `FastOutSlowInEasing`** — the
  only filled background in the bar.
- **Items:** 24dp One UI glyph (filled when selected, outline when not),
  tint `onSurface` in both states; label `labelMedium` with tracking
  overridden to 0, weight Medium selected / Normal unselected, one line.
- **FAB:** circle, primary container, 24dp add icon, floats above the
  pill on Home and Vault, including empty states. Open the shared add sheet with Quick add, Scan a receipt, Choose photos and Import a PDF. Hide while typing or viewing split detail.
- Use 12dp gaps between Home cards. Keep the week panel inset 16dp on all sides. Tall week widgets switch to a month grid at 408dp of available height and 260dp of width after font scaling.

## 7. Core Component Specifications

### Monthly calendar

- The Home calendar button opens a full-screen month view with locale-specific weekday order, colored deadline markers, month navigation and a Today shortcut.
- Select a day to open its records. Add on the selected day prefills Quick add for today or future dates. On wide windows the month and list scroll independently. The calendar and review editor are ad-free.
- A repeating marker represents an occurrence of one saved series. The details screen edits the entire series. Calendar dates are projections, not a history of paid bills.

### Home, Vault and Quick add

- Show bill and subscription costs for seven days grouped by currency. Include every occurrence in the day counts but show each series only once in Upcoming.
- Share repeat, amount and alert controls between Quick add and Details. Hide the category grid while the keyboard is open so Vault matches stay visible. Show copy for saved coupon codes.
- Keep repeating entries out of Cleanup. One-time bills, coupons and reminders can be snoozed or deleted after expiry.

- Home shows seven local calendar days from today. Dots indicate deadlines.
  Tap a day to filter the list and tap again to see every upcoming item.
  The summary and actions sit side by side on wide screens.
- Vault searches all saved records. The category tiles show counts for the
  current search. Tap the selected category again to clear the filter.
  The warranty view shows coverage totals by currency and the 14-day count.
- Quick add accepts a title and date without a file. Events include local
  start time. Other categories remain valid through the selected day.
  Codes can include a copyable value. Keep the editor ad-free.


### 7.1 `CaptureCard`
- Height: dynamic, min `84dp`.
- Shape: `large` (28dp), flat `surface` on grey page, no border (1.5dp
  primary border only for the wide-pane selected item).
- Left: `56dp x 56dp` rounded (`8dp`) thumbnail (fallback tinted category icon tile).
- Center: 1-line truncated `titleMedium`, 1-line `bodyMedium`
  (`Vendor · Amount` with `tnum`), compact category tag (`labelSmall`).
- Right: Single semantic countdown pill (`"2d left"`, `"Expired"`, `"11 mo"`). Max 1 pill per card.
- Padding: `20dp` horizontal × `12dp` vertical.

### 7.2 `TriageSwipeCard`
- Aspect/height: fills upper deck container up to `maxWidth 640dp` centered on tablets/foldables.
- Shape: `extraLarge` (28dp); image top corners clipped at 28dp.
- Large legible image preview on top + bottom metadata block (`Vendor`, `Amount`, `Expiry reason`).
- Gesture thresholds: `> 30%` card width horizontal commits **Left = Delete (UrgentRed tint + trash glyph)** or **Right = Snooze +7d (SafeEmerald tint + snooze glyph)**; `> 20%` upward commits **Warranty Protect (WarrantyIndigo tint + shield glyph)**.
- Accessible fallback buttons below card (`Delete`, `Keep Warranty`, `Snooze`) with `16dp` clearance from bottom edge and ZERO banners on this screen.

### 7.3 `ActionChipRow` (Detail Screen)
- Max 3 primary horizontal pills: category-aware (`Add to Calendar` / `Copy Code` / `Export Claim PDF` with tiny video-icon indicator when rewarded).

### 7.4 AdaptiveBannerSlot

- Show one inline adaptive banner after record five when at least six records exist. Home and Vault share the same keyed list item.
- Hide banners in empty, filtered, and search states. Keep the primary import action separate. Hide the duplicate floating camera button on empty screens.
- Use the measured width. Skip placements below 300dp and allow 120dp height with 16dp vertical padding. Skip the slot while consent or SDK initialization is pending.
- Compact windows use a single pane. Use two panes when at least 760dp wide and 480dp high with populated lists.

### 7.6 Page headings and edge fades

- Use [Samsung’s One UI visual hierarchy](https://design.samsung.com/global/contents/one-ui-7/) with compact top-left titles. Use `PageHeading` with heading semantics and place Home actions on the trailing edge. Root list headings scroll with content.
- Quick add and review use a single Category dropdown. Repeat and Alert follow the same pattern.
- Editors and detail pages use compact headings with 48dp back controls. Keep actions usable when text wraps.
- **Progressive edge fades** begin at the physical top and bottom edges.
  `SystemBarFades` draws one gradient per edge over the scrolling content,
  ending 6dp beyond the system inset. Leave the viewport full-height.
  Put top and bottom clearance inside the scroll content and inset fixed
  controls separately. Hide the bottom gradient when the keyboard is open.
- **Theme switching:** Settings → Theme (System/Light/Dark segments) persists
  in DataStore (`theme_mode`) and applies immediately via
  `MainActivity` → `KeepByTheme(darkTheme = …)`. "System" follows the OS.

### 7.5 Grouped settings blocks
Section title (`titleSmall`, onSurfaceVariant, start 20dp / bottom 8dp) sits
*above* one flat 28dp `surface` block — no border, no elevation, content
padded 20dp × 16dp. Same block language for detail meta summaries and
capture-review editor cards.

## 8. Motion & Haptics

- **Navbar highlight slide:** tween 250ms `FastOutSlowInEasing` (slide, no bounce).
- **Card swipe spring:** damped snappy spring (`dampingRatio = 0.8f`, `stiffness = Spring.StiffnessMediumLow`).
- **Predictive Back:** enabled via Navigation Compose `2.10.2` transitions.
- Screens fade in over 180ms with a short upward movement over 260ms. The tab background slides while the selected glyph springs into place.
- Buttons and capture cards use a 4% press scale. Theme, durations and category filters use a 56dp track, a sliding 48dp selection and a 250ms transition. Groups can wrap to keep text readable. Settings uses a themed time input for daily digests.
- Trigger platform haptics on explicit actions. Use SegmentTick for tab and choice changes, ToggleOn or ToggleOff for the digest switch and ContextClick for action buttons. Provide visual feedback independently of vibration.
- Use Compose animation primitives with system duration scaling.

## 9. Empty, Loading & Error States

- Keep empty states text-only. Use a short heading, optional guidance and a text action when helpful. Omit decorative artwork and looping animation.
- Center the empty state in usable space with a single action. Empty lists and filtered results never show an ad. Display a streak or reclaimed total only when it has a meaningful value.
- **OCR Loading:** Determinate step label ("Reading receipt on device...") over dimmed preview thumbnail—never an unbounded blank spinner.
- **Inline Errors:** Concise actionable copy ("Couldn't read that PDF. Try another file or capture a photo.").

## 10. Microcopy Voice

- Short, factual, verb-led, zero fluff, zero emojis inside core utility chrome.
- Buttons name the exact outcome: `"Save deadline"`, `"Delete & free 4.2 MB"`, `"Watch video & export PDF"`.

## 11. Implementation References

| Concern | File |
|---|---|
| Buttons, fields, choices, press feedback and import actions | `ui/components/OneUiControls.kt` |
| Page headings and empty text | `ui/components/PageHeading.kt` and `ui/components/KeepByComponents.kt` |
| Shared sliding selector | `ui/components/KeepBySegments.kt` |
| Colour/type/shape tokens | `ui/theme/Theme.kt` |
| Custom action glyphs | `ui/theme/KeepByIcons.kt` |
| One UI glyphs (library) | `io.github.oneuiproject:icons` (`OneUiR.drawable.ic_oui_*`) |
| Local tab glyphs | `res/drawable/ic_tab_*.xml` |
| Floating pill navbar + FAB overlay | `ui/navigation/FloatingTabs.kt` and `ui/navigation/KeepByNavHost.kt` |
| Shared components | `ui/components/KeepByComponents.kt`, `CaptureCard.kt` |
| Reference implementations | Pods `docs/ONE_UI_DESIGN_LANGUAGE.md`; GameVault `docs/design/DESIGN_LANGUAGE.md` §9 |

### Home screen widgets

Next 7 days, Today and Payments use the Home card gradient by default. Let users change the topic, compact or weekly layout, palette, transparency and highlight blur per widget. Blur applies to the card artwork. Week markers disappear in compact spaces or when App Lock is enabled. Settings provides editing when the launcher lacks a reconfigure action.

## Shared controls and responsive widgets

Use the same top-left PageHeading, 12 dp page margins and section gaps, 48 dp minimum controls, themed cards and SwitchRow for grouped settings. The whole row toggles with one accessible switch and haptic feedback. Use a 40 × 22 dp solid gray or primary blue track with an 18 dp white thumb, 2 dp inset and 150 ms slide. Use an 18 dp rounded slider track and a 24 dp thumb with a 2 dp primary ring. Keep a 48 dp minimum touch target and give haptic feedback at the endpoints. Keep the same type hierarchy across the editor and app. Widgets use a capsule with a radius of half the short edge for a single row (up to 100 dp tall) or column (up to 110 dp wide). Align the center of the 48 dp add button with the center of the rounded end. Use inline weekdays and dates in columns. Larger cards use a 32 dp corner radius. Narrow cards show a date strip and Calendar shortcut, expanding into a daily list as height grows. Widgets use launcher-provided sizes, then fall back to orientation-specific bounds. Show the week, shortcuts, counts and agenda only as space allows at the current font scale. Clear all data and actions when locked.

References include [Apple layout](https://developer.apple.com/design/human-interface-guidelines/layout), [Compose design systems](https://developer.android.com/develop/ui/compose/designsystems), [Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3) and [responsive widgets](https://developer.android.com/develop/ui/views/appwidgets/layouts).
