# 05 — Deterministic OCR Parser Specification

Pure Kotlin (`domain/parser/`), zero Android dependencies, executed on `Dispatchers.Default`.

## Pipeline Stages

1. **Normalize:** Trim lines, collapse repeated spaces, lowercase copy for keyword scoring.
2. **Extract Signals:**
   - Dates (`DateExtractor`) — ISO `yyyy-MM-dd`, slash/dash numeric (`dd/MM` vs `MM/dd`), month-name formats (`14 Jan 2027`, `Jan 14, 2027`).
   - Money (`MoneyExtractor`) — `₹`, `Rs.`, `INR`, `$`, `USD`, `£`, `GBP`, `€`, `EUR`; ranks labelled totals above other amounts, including amounts directly below a standalone total label.
   - Identifiers — Order/Invoice ID, Serial/IMEI, Promo/PNR Code, URL.
3. **Deadline detection.** Check English renewal, payment and coupon labels before the original keyword scoring. Prefer labeled due dates and charges over invoice dates and prior balances. Read a value on the following line when the label stands alone. Keep gift cards, OTPs and tracking codes separate. A coupon discount line on a receipt does not make the whole receipt a coupon.
   - For bills, subscriptions and coupons, store the end of the local due day. Require a date in review if no label yields a valid date.
   - Suggest a repeat only when explicit cadence wording is present. The review editor supports corrections and disabling repeat. General reminders remain manual.
   - Existing code records keep their original categories.
4. **Category Scoring (Highest hit count wins; ties prefer `WARRANTY` -> `EVENT_TICKET` -> `TEMP_CODE` -> `RETURN_REFUND`):**
   - `WARRANTY`: `warranty`, `guarantee`, `serial`, `imei`, `service center`, `months coverage`
   - `RETURN_REFUND`: `return`, `refund`, `exchange`, `invoice`, `receipt`, `order`, `subtotal`, `tax`, `gst`
   - `EVENT_TICKET`: `ticket`, `seat`, `gate`, `venue`, `boarding`, `pnr`, `admit`, `showtime`, `flight`, `train`
   - `TEMP_CODE`: `coupon`, `promo`, `voucher`, `wi-fi`, `wifi`, `password`, `otp`, `tracking`, `gift card`
5. **Expiry Calculation Defaults:**
   - Date-only deadlines remain valid through the end of the selected local day, including daylight-saving transitions.
   - `RETURN_REFUND`: Prefer a labelled return, exchange or refund deadline. Otherwise add a printed window, retailer rule or user default to the purchase date. A dispatch date is not a deadline.
   - `WARRANTY`: Prefer an explicit warranty end date, otherwise add the retailer or default warranty period to the purchase date.
   - `EVENT_TICKET`: Use the labelled event date for calendar entries and alerts. Keep imported tickets until the next local midnight. Editing the date moves both timestamps.
   - `TEMP_CODE`: `capturedDate + 7 days`.
6. **Confidence Score:**
   - `0.80`+ when at least one key signal (date, amount, code/serial) extracted.
   - `< 0.50` triggers visual "Needs quick check" highlight badge inside `CaptureReview`.

## Fixture Contract (`app/src/test/resources/fixtures/*.json`)

Every parser bug fix or retailer edge case MUST add a failing fixture before editing regexes:
- `id`: unique snake_case fixture identifier
- `locale`: BCP-47 tag (`en-US`, `en-IN`, `en-GB`, `de-DE`)
- `capturedEpochMs`: deterministic anchor timestamp
- `inputText`: realistic raw ML Kit OCR dump
- `expectedCategory`, `expectedCurrency`, `expectedAmountMinor`, `expectedOrderId` / `expectedSerial` / `expectedCode`

Target pre-launch corpus: **40+ real anonymized receipt/ticket OCR dumps** across US, UK, EU, and India formats.

## December 2026 Implementation Updates

- **Weighted Keyword Classifier:** `WARRANTY` signals (`warranty`, `guarantee`, `serial`, `imei`, `s/n`, `service center`, `months coverage`) carry weight `2` plus a `+2` bonus when a valid serial/IMEI pattern is matched, preventing tax invoices with warranty terms from misclassifying as `RETURN_REFUND`.
- **Multi-Token Order/Invoice & Serial Regexes:** Supports `Invoice No:`, `Inv #:`, `Order Number:`, `Receipt #:`, `Serial No:`, requiring at least one digit inside the matched ID to avoid grabbing prose tokens like `"Invoice"`.
- **Locale-Aware Date Extraction:** Supports ISO (`yyyy-MM-dd`), dotted EU (`dd.MM.yyyy`), slash/dash (`MM/dd` for `en-US`, `dd/MM` otherwise), and month-name formats (`14 Jan 2027`, `Jan 14, 2027`).
- **Currency & Total-Line Prioritization:** Supports prefix and suffix symbols/codes (`$`, `₹`, `Rs.`, `£`, `€`, `INR`, `USD`, `GBP`, `EUR`), EU comma decimals (`89,99 €`, `€ 1.299,00`), and prioritizes `total` / `grand total` / `amount paid` / `net payable` / `gesamt` lines over `subtotal`, `tax`, `gst`, `vat`, `discount`, and `mrp`.
- **Retailer Rule Overrides:** Matches bundled `assets/retailers.json` (16 global merchants) and user custom overrides from Room 3 before applying default return/warranty windows via `LocalDate.plusDays` / `plusMonths`.
- **Test Fixture Coverage:** `app/src/test/resources/fixtures/sample_captures.json` contains 50 fixtures including synthetic regression cases across `en-US`, `en-IN`, `en-GB`, `de-DE`, `en-CA`, and `en-AU` asserted by `CaptureParserTest`.

## Import review

- Correct EXIF rotation and mirroring for bounded image decoding before OCR and thumbnail generation. Keep original bytes unchanged.
- Compare same-size attachments with SHA-256. Also check normalized OCR containing a digit and at least 32 non-whitespace characters, or a vendor and order ID pair. Comparisons cover the current batch and saved captures. A possible duplicate is advisory and never overwrites a record.
- On initial parsing, show the date source in Review. Hide the hint when the user edits the date or changes category.
