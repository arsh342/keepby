package com.arsh.keepby.ui.capture

import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.db.schedule
import com.arsh.keepby.domain.reminder.RepeatSchedule
import com.arsh.keepby.domain.reminder.RepeatUnit
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Currency
import java.util.Locale

internal data class DeadlineOptions(
    val unit: RepeatUnit?,
    val interval: String = "1",
    val lead: Int = 1,
    val amount: String = "",
    val currency: String = defaultCurrency(),
) : java.io.Serializable {
    val minor: Long? get() {
        if (amount.length > 18 || !amount.matches(Regex("[0-9]+([.,][0-9]+)?"))) return null
        val digits = runCatching { Currency.getInstance(currency).defaultFractionDigits }.getOrNull() ?: return null
        if (digits < 0) return null
        return runCatching { BigDecimal(amount.replace(',', '.')).movePointRight(digits).longValueExact() }.getOrNull()
    }

    fun valid(category: CaptureCategory) =
        (!category.tracksCost || amount.isBlank() || minor != null) &&
            (!category.canRepeat || unit == null || interval.toIntOrNull() in 1..365)

    fun schedule(date: LocalDate) = unit?.let { RepeatSchedule(date, it, interval.toInt()) }

    fun applyTo(entity: CaptureEntity, expiry: Long?): CaptureEntity {
        val original = entity.schedule()
        val rule = if (unit == null || expiry == null) null
            else if (original?.unit == unit && original.interval == interval.toInt() && expiry == entity.expiryEpochMs) original
            else schedule(Instant.ofEpochMilli(expiry).atZone(ZoneId.systemDefault()).toLocalDate())
        return entity.copy(
            expiryEpochMs = expiry, repeatUnit = rule?.unit?.name, repeatInterval = rule?.interval,
            anchorDay = rule?.anchor?.toEpochDay(), leadDays = lead,
            amountMinor = minor, currencyCode = currency.takeIf { minor != null },
        )
    }

    companion object {
        private fun defaultCurrency() = runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrDefault("INR")

        fun defaults(category: CaptureCategory) = DeadlineOptions(
            unit = RepeatUnit.MONTH.takeIf { category.tracksCost },
            lead = if (category == CaptureCategory.REMINDER) 0 else 1,
        )

        fun forImport(draft: com.arsh.keepby.core.model.CaptureDraft): DeadlineOptions {
            val parsed = draft.parsed
            val frequency = if (parsed.category.canRepeat) {
                com.arsh.keepby.domain.parser.DeadlineSignals.frequency(draft.ocrText)
            } else null
            val amount = parsed.amountMinor?.let { BigDecimal.valueOf(it, 2).toPlainString() }
            return DeadlineOptions(
                unit = frequency?.first, interval = (frequency?.second ?: 1).toString(),
                amount = amount.orEmpty(), currency = parsed.currencyCode ?: defaultCurrency(),
            )
        }

        fun from(entity: CaptureEntity): DeadlineOptions {
            val code = entity.currencyCode ?: defaultCurrency()
            val rule = entity.schedule()
            val price = entity.amountMinor?.let {
                BigDecimal.valueOf(it, Currency.getInstance(code).defaultFractionDigits).toPlainString()
            }
            return DeadlineOptions(rule?.unit, (rule?.interval ?: 1).toString(), entity.leadDays ?: 1, price.orEmpty(), code)
        }
    }
}
