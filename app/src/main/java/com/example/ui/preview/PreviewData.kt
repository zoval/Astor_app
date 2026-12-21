package com.example.ui.preview

import com.example.data.model.Debt
import com.example.data.model.DebtCategory
import com.example.data.model.DebtDirection
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.ui.viewmodel.LedgerSnapshot
import java.util.concurrent.TimeUnit

/**
 * Static sample data used only by Compose @Preview functions.
 * None of these objects touch Firebase, so they are safe to use in layoutlib.
 */
internal object PreviewData {
    // Fixed reference timestamp (2026-12-21T12:00:00Z) for deterministic previews and UI tests.
    private const val REFERENCE_MILLIS = 1_797_854_400_000L
    private fun daysFromNow(days: Int) = REFERENCE_MILLIS + TimeUnit.DAYS.toMillis(days.toLong())

    val debtOwedByMe = Debt(
        id = "debt_1",
        title = "Car repair loan",
        counterparty = "Marcus Hale",
        direction = DebtDirection.OWED_BY_ME.name,
        category = DebtCategory.LOAN.name,
        totalAmountCents = 1_500_000L,
        paidAmountCents = 550_000L,
        dueDateMillis = daysFromNow(3),
        reminderEnabled = true,
        reminderDaysBefore = 1,
        notes = "Paying back in monthly installments.",
    )

    val debtOwedToMe = Debt(
        id = "debt_2",
        title = "Concert tickets",
        counterparty = "Elena Park",
        direction = DebtDirection.OWED_TO_ME.name,
        category = DebtCategory.PERSONAL.name,
        totalAmountCents = 480_000L,
        paidAmountCents = 160_000L,
        dueDateMillis = daysFromNow(-2),
    )

    val debtRent = Debt(
        id = "debt_3",
        title = "May rent share",
        counterparty = "Jordan Wu",
        direction = DebtDirection.OWED_BY_ME.name,
        category = DebtCategory.RENT_BILLS.name,
        totalAmountCents = 850_000L,
        paidAmountCents = 0L,
        dueDateMillis = daysFromNow(14),
        reminderEnabled = true,
        reminderDaysBefore = 3,
    )

    val debtSettled = Debt(
        id = "debt_4",
        title = "Dinner split",
        counterparty = "Priya Shah",
        direction = DebtDirection.OWED_TO_ME.name,
        category = DebtCategory.OTHER.name,
        totalAmountCents = 125_000L,
        paidAmountCents = 125_000L,
        dueDateMillis = daysFromNow(-10),
        settled = true,
    )

    val debts = listOf(debtOwedByMe, debtOwedToMe, debtRent, debtSettled)

    val payments = listOf(
        Payment(
            id = "pay_1",
            debtId = debtOwedByMe.id,
            debtTitle = debtOwedByMe.title,
            counterparty = debtOwedByMe.counterparty,
            direction = DebtDirection.OWED_BY_ME.name,
            amountCents = 300_000L,
            paidAtMillis = daysFromNow(-5),
            method = PaymentMethod.BANK_TRANSFER.name,
            note = "April installment",
        ),
        Payment(
            id = "pay_2",
            debtId = debtOwedByMe.id,
            debtTitle = debtOwedByMe.title,
            counterparty = debtOwedByMe.counterparty,
            direction = DebtDirection.OWED_BY_ME.name,
            amountCents = 250_000L,
            paidAtMillis = daysFromNow(-35),
            method = PaymentMethod.CASH.name,
        ),
        Payment(
            id = "pay_3",
            debtId = debtOwedToMe.id,
            debtTitle = debtOwedToMe.title,
            counterparty = debtOwedToMe.counterparty,
            direction = DebtDirection.OWED_TO_ME.name,
            amountCents = 160_000L,
            paidAtMillis = daysFromNow(-1),
            method = PaymentMethod.CARD.name,
        ),
        Payment(
            id = "pay_4",
            debtId = debtSettled.id,
            debtTitle = debtSettled.title,
            counterparty = debtSettled.counterparty,
            direction = DebtDirection.OWED_TO_ME.name,
            amountCents = 125_000L,
            paidAtMillis = daysFromNow(-12),
            method = PaymentMethod.CASH.name,
        ),
    )

    val snapshot = LedgerSnapshot(debts = debts, payments = payments)
}
