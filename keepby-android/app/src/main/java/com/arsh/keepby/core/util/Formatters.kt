package com.arsh.keepby.core.util

import com.arsh.keepby.R
import com.arsh.keepby.core.model.CaptureCategory
import com.arsh.keepby.core.model.CaptureStatus
import com.arsh.keepby.core.model.UrgencyLevel
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

object Formatters {
    private val SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val DAY_MONTH_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

    fun formatMinorCurrency(
        amountMinor: Long,
        currencyCode: String,
        locale: Locale = Locale.getDefault(),
    ): String {
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull()
        val fractionDigits = currency?.defaultFractionDigits?.coerceAtLeast(0) ?: 2
        val formatter = NumberFormat.getCurrencyInstance(locale).apply {
            if (currency != null) this.currency = currency
        }
        formatter.minimumFractionDigits = fractionDigits
        formatter.maximumFractionDigits = fractionDigits
        return formatter.format(java.math.BigDecimal.valueOf(amountMinor, fractionDigits))
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.0f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }

    fun formatIsoDateKey(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toString()

    fun formatShortDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().format(SHORT_DATE_FMT)

    fun formatCountdown(
        expiryEpochMs: Long?,
        nowEpochMs: Long,
        category: CaptureCategory,
        status: CaptureStatus,
        zoneId: ZoneId = ZoneId.systemDefault(),
        resources: android.content.res.Resources? = null,
    ): String {
        fun text(id: Int, english: String, vararg args: Any) = resources?.getString(id, *args) ?: english
        if (expiryEpochMs == null) {
            return if (status == CaptureStatus.PROTECTED_WARRANTY) text(R.string.protected_label, "Protected") else text(R.string.no_date, "No date")
        }
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val target = Instant.ofEpochMilli(expiryEpochMs).atZone(zoneId).toLocalDate()
        val diffHours = (expiryEpochMs - nowEpochMs) / 3_600_000L
        val diffDays = ChronoUnit.DAYS.between(today, target)

        return when {
            expiryEpochMs <= nowEpochMs -> if (diffDays < 0L) text(R.string.expired_label, "Expired") else text(R.string.ended_label, "Ended")
            category == CaptureCategory.WARRANTY -> if (diffDays == 0L) text(R.string.ends_today, "Ends today") else text(R.string.days_left, "${diffDays}d left", diffDays)
            diffHours < 24L -> text(R.string.hours_left, "${diffHours.coerceAtLeast(1L)}h left", diffHours.coerceAtLeast(1L))
            diffDays == 0L -> text(R.string.today, "Today")
            diffDays <= 60L -> text(R.string.days_left, "${diffDays}d left", diffDays)
            else -> target.format(DAY_MONTH_FMT)
        }
    }

    fun urgencyLevel(
        expiryEpochMs: Long?,
        nowEpochMs: Long,
        category: CaptureCategory,
        status: CaptureStatus,
    ): UrgencyLevel {
        if (expiryEpochMs == null) {
            return if (status == CaptureStatus.PROTECTED_WARRANTY) UrgencyLevel.PROTECTED else UrgencyLevel.SAFE
        }
        val diffMs = expiryEpochMs - nowEpochMs
        val dayMs = 86_400_000L
        return when {
            diffMs < 0L -> UrgencyLevel.EXPIRED
            status == CaptureStatus.PROTECTED_WARRANTY || category == CaptureCategory.WARRANTY -> {
                if (diffMs <= 14L * dayMs) UrgencyLevel.SOON else UrgencyLevel.PROTECTED
            }
            diffMs <= 2L * dayMs -> UrgencyLevel.URGENT
            diffMs <= 7L * dayMs -> UrgencyLevel.SOON
            else -> UrgencyLevel.SAFE
        }
    }

    fun isYesterday(dateKey: String?, todayKey: String): Boolean {
        if (dateKey.isNullOrBlank()) return false
        return runCatching {
            val prev = LocalDate.parse(dateKey)
            val today = LocalDate.parse(todayKey)
            ChronoUnit.DAYS.between(prev, today) == 1L
        }.getOrDefault(false)
    }
}
