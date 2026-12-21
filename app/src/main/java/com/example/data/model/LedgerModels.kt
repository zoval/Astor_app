package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class DebtDirection(val displayLabel: String, val shortBadge: String) {
    OWED_BY_ME("I Owe", "I OWE"),
    OWED_TO_ME("Owed to Me", "OWED TO ME");

    companion object {
        fun fromRaw(raw: String?): DebtDirection =
            entries.firstOrNull { it.name == raw } ?: OWED_BY_ME
    }
}

enum class DebtCategory(val displayLabel: String) {
    PERSONAL("Personal IOU"),
    LOAN("Loan"),
    CREDIT("Credit Card"),
    RENT_BILLS("Rent & Bills"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): DebtCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class PaymentMethod(val displayLabel: String) {
    BANK_TRANSFER("Bank Transfer"),
    CASH("Cash"),
    CARD("Card"),
    CHECK("Check"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: BANK_TRANSFER
    }
}

@Keep
@IgnoreExtraProperties
data class Debt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val counterparty: String = "",
    val direction: String = DebtDirection.OWED_BY_ME.name,
    val category: String = DebtCategory.PERSONAL.name,
    val totalAmountCents: Long = 0L,
    val paidAmountCents: Long = 0L,
    val dueDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderDaysBefore: Int = 1,
    val notes: String = "",
    val settled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val directionEnum: DebtDirection
        get() = DebtDirection.fromRaw(direction)

    val categoryEnum: DebtCategory
        get() = DebtCategory.fromRaw(category)

    val remainingAmountCents: Long
        get() = (totalAmountCents - paidAmountCents).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (totalAmountCents <= 0L) 0f
        else (paidAmountCents.toFloat() / totalAmountCents.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val debtId: String = "",
    val debtTitle: String = "",
    val counterparty: String = "",
    val direction: String = DebtDirection.OWED_BY_ME.name,
    val amountCents: Long = 0L,
    val paidAtMillis: Long = 0L,
    val method: String = PaymentMethod.BANK_TRANSFER.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val directionEnum: DebtDirection
        get() = DebtDirection.fromRaw(direction)

    val methodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(method)
}

object LedgerFormatters {
    private val LEADING_CURRENCY_REGEX = Regex("^(?:(?i)php|[₱$])\\s*")
    private val TRAILING_CURRENCY_REGEX = Regex("\\s*(?:(?i)php|[₱$])$")
    private val PLAIN_DECIMAL_REGEX = Regex("^(?:\\d+(?:\\.\\d{1,6})?|\\.\\d{1,6})$")
    private val MAX_PESOS = BigDecimal("1000000000")

    private val phpCurrencyFormat: ThreadLocal<DecimalFormat> = threadLocal {
        DecimalFormat("₱#,##0.00", DecimalFormatSymbols(Locale.US))
    }

    private val shortDateFormat: ThreadLocal<SimpleDateFormat> = threadLocal {
        SimpleDateFormat("MMM d", Locale.US)
    }

    private val mediumDateFormat: ThreadLocal<SimpleDateFormat> = threadLocal {
        SimpleDateFormat("MMM d, yyyy", Locale.US)
    }

    private val monthYearFormat: ThreadLocal<SimpleDateFormat> = threadLocal {
        SimpleDateFormat("MMMM yyyy", Locale.US)
    }

    fun formatCents(cents: Long, includePlusSign: Boolean = false): String {
        val absolutePesos = BigDecimal.valueOf(cents).abs().movePointLeft(2)
        val formatted = phpCurrencyFormat.get()!!.format(absolutePesos)
        return when {
            cents < 0L -> "-$formatted"
            cents > 0L && includePlusSign -> "+$formatted"
            else -> formatted
        }
    }

    fun centsToInputText(cents: Long): String {
        if (cents <= 0L) return ""
        val pesos = cents / 100
        val centavos = cents % 100
        return if (centavos == 0L) {
            pesos.toString()
        } else {
            String.format(Locale.US, "%d.%02d", pesos, centavos)
        }
    }

    fun parsePesosToCents(raw: String, allowZero: Boolean = false): Long? {
        val cleaned = raw.trim()
            .replace(LEADING_CURRENCY_REGEX, "")
            .replace(TRAILING_CURRENCY_REGEX, "")
            .replace(",", "")
        if (!PLAIN_DECIMAL_REGEX.matches(cleaned)) return null
        val parsed = cleaned.toBigDecimalOrNull() ?: return null
        if (parsed < BigDecimal.ZERO || parsed > MAX_PESOS) return null
        if (!allowZero && parsed.compareTo(BigDecimal.ZERO) == 0) return null
        val cents = try {
            parsed.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: ArithmeticException) {
            return null
        }
        return if (allowZero && cents >= 0L) cents else if (cents > 0L) cents else null
    }

    fun formatShortDate(millis: Long): String = formatDate(shortDateFormat, millis)

    fun formatMediumDate(millis: Long): String = formatDate(mediumDateFormat, millis)

    fun formatMonthYear(millis: Long): String = formatDate(monthYearFormat, millis)

    private fun formatDate(formatter: ThreadLocal<SimpleDateFormat>, millis: Long): String =
        formatter.get()!!.apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))

    private fun <T> threadLocal(create: () -> T): ThreadLocal<T> =
        object : ThreadLocal<T>() {
            override fun initialValue(): T = create()
        }

    fun daysUntilDue(dueDateMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        val startToday = startOfDayMillis(nowMillis)
        val startDue = startOfDayMillis(dueDateMillis)
        return TimeUnit.MILLISECONDS.toDays(startDue - startToday)
    }

    fun formatDueStatus(
        dueDateMillis: Long,
        settled: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): DueStatus {
        if (settled) {
            return DueStatus(
                label = "Settled",
                urgency = DueUrgency.SETTLED,
            )
        }
        val days = daysUntilDue(dueDateMillis, nowMillis)
        return when {
            days < 0L -> DueStatus(
                label = if (days == -1L) "Overdue 1 day" else "Overdue ${abs(days)} days",
                urgency = DueUrgency.OVERDUE,
            )
            days == 0L -> DueStatus(
                label = "Due today",
                urgency = DueUrgency.DUE_SOON,
            )
            days == 1L -> DueStatus(
                label = "Due tomorrow",
                urgency = DueUrgency.DUE_SOON,
            )
            days <= 7L -> DueStatus(
                label = "Due in $days days",
                urgency = DueUrgency.DUE_SOON,
            )
            else -> DueStatus(
                label = "Due ${formatShortDate(dueDateMillis)}",
                urgency = DueUrgency.UPCOMING,
            )
        }
    }

    fun reminderLeadLabel(daysBefore: Int): String = when (daysBefore) {
        0 -> "On due date"
        1 -> "1 day before"
        3 -> "3 days before"
        7 -> "1 week before"
        else -> "$daysBefore days before"
    }

    private fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}

enum class DueUrgency {
    OVERDUE,
    DUE_SOON,
    UPCOMING,
    SETTLED,
}

data class DueStatus(
    val label: String,
    val urgency: DueUrgency,
)
