package com.example

import com.example.data.model.Debt
import com.example.data.model.DebtCategory
import com.example.data.model.DebtDirection
import com.example.data.model.DueUrgency
import com.example.data.model.LedgerFormatters
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.ui.viewmodel.LedgerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {

  @Test
  fun formatCents_formatsPhilippinePesoAndSigns() {
    assertEquals("₱0.00", LedgerFormatters.formatCents(0L))
    assertEquals("₱1,500.00", LedgerFormatters.formatCents(150_000L))
    assertEquals("-₱2,680.00", LedgerFormatters.formatCents(-268_000L))
    assertEquals("+₱500.50", LedgerFormatters.formatCents(50_050L, includePlusSign = true))
    assertEquals("₱500.50", LedgerFormatters.formatCents(50_050L, includePlusSign = false))
    assertEquals("₱1,000,000,000.00", LedgerFormatters.formatCents(100_000_000_000L))
  }

  @Test
  fun parsePesosToCents_parsesValidFormatsAndRejectsEdgeCases() {
    assertEquals(150_000L, LedgerFormatters.parsePesosToCents("1500"))
    assertEquals(150_025L, LedgerFormatters.parsePesosToCents("₱1,500.25"))
    assertEquals(150_025L, LedgerFormatters.parsePesosToCents("₱ 1,500.25"))
    assertEquals(25_050L, LedgerFormatters.parsePesosToCents("250.50 PHP"))
    assertEquals(25_050L, LedgerFormatters.parsePesosToCents("PHP 250.50"))
    assertEquals(10_000L, LedgerFormatters.parsePesosToCents("php 99.995"))
    assertEquals(50_000L, LedgerFormatters.parsePesosToCents("$500"))

    // Zero handling
    assertNull(LedgerFormatters.parsePesosToCents("0"))
    assertNull(LedgerFormatters.parsePesosToCents("0.00"))
    assertEquals(0L, LedgerFormatters.parsePesosToCents("0", allowZero = true))
    assertEquals(0L, LedgerFormatters.parsePesosToCents("0.00", allowZero = true))

    // Malformed, NaN, negative, scientific notation, mid-string currency, suffix, overflow
    assertNull(LedgerFormatters.parsePesosToCents(""))
    assertNull(LedgerFormatters.parsePesosToCents("   "))
    assertNull(LedgerFormatters.parsePesosToCents("-10"))
    assertNull(LedgerFormatters.parsePesosToCents("NaN"))
    assertNull(LedgerFormatters.parsePesosToCents("Infinity"))
    assertNull(LedgerFormatters.parsePesosToCents("1e5"))
    assertNull(LedgerFormatters.parsePesosToCents("1e-99999999"))
    assertNull(LedgerFormatters.parsePesosToCents("12php34"))
    assertNull(LedgerFormatters.parsePesosToCents("10$50"))
    assertNull(LedgerFormatters.parsePesosToCents("1.1234567"))
    assertNull(LedgerFormatters.parsePesosToCents("100d"))
    assertNull(LedgerFormatters.parsePesosToCents("100f"))
    assertNull(LedgerFormatters.parsePesosToCents("999999999999"))
  }

  @Test
  fun formatMediumDate_reflectsDefaultTimeZoneChanges() {
    val originalTimeZone = TimeZone.getDefault()
    val earlyUtcMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(2026, Calendar.DECEMBER, 21, 2, 0, 0)
    }.timeInMillis

    try {
      TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
      assertEquals("Dec 21, 2026", LedgerFormatters.formatMediumDate(earlyUtcMillis))

      TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
      assertEquals("Dec 20, 2026", LedgerFormatters.formatMediumDate(earlyUtcMillis))
    } finally {
      TimeZone.setDefault(originalTimeZone)
    }
  }

  @Test
  fun centsToInputText_formatsCleanDecimalStrings() {
    assertEquals("", LedgerFormatters.centsToInputText(0L))
    assertEquals("1500", LedgerFormatters.centsToInputText(150_000L))
    assertEquals("1500.05", LedgerFormatters.centsToInputText(150_005L))
    assertEquals("1500.50", LedgerFormatters.centsToInputText(150_050L))
  }

  @Test
  fun formatDueStatus_isDeterministicWithExplicitNow() {
    val base = fixedDayMillis(2026, Calendar.DECEMBER, 21)
    val twoDaysAgo = fixedDayMillis(2026, Calendar.DECEMBER, 19)
    val yesterday = fixedDayMillis(2026, Calendar.DECEMBER, 20)
    val tomorrow = fixedDayMillis(2026, Calendar.DECEMBER, 22)
    val inFiveDays = fixedDayMillis(2026, Calendar.DECEMBER, 26)
    val inTwentyDays = fixedDayMillis(2027, Calendar.JANUARY, 10)

    val settled = LedgerFormatters.formatDueStatus(twoDaysAgo, settled = true, nowMillis = base)
    assertEquals(DueUrgency.SETTLED, settled.urgency)
    assertEquals("Settled", settled.label)

    val overdue2 = LedgerFormatters.formatDueStatus(twoDaysAgo, settled = false, nowMillis = base)
    assertEquals(DueUrgency.OVERDUE, overdue2.urgency)
    assertEquals("Overdue 2 days", overdue2.label)

    val overdue1 = LedgerFormatters.formatDueStatus(yesterday, settled = false, nowMillis = base)
    assertEquals("Overdue 1 day", overdue1.label)

    val dueToday = LedgerFormatters.formatDueStatus(base, settled = false, nowMillis = base)
    assertEquals(DueUrgency.DUE_SOON, dueToday.urgency)
    assertEquals("Due today", dueToday.label)

    val dueTomorrow = LedgerFormatters.formatDueStatus(tomorrow, settled = false, nowMillis = base)
    assertEquals(DueUrgency.DUE_SOON, dueTomorrow.urgency)
    assertEquals("Due tomorrow", dueTomorrow.label)

    val dueSoon = LedgerFormatters.formatDueStatus(inFiveDays, settled = false, nowMillis = base)
    assertEquals(DueUrgency.DUE_SOON, dueSoon.urgency)
    assertEquals("Due in 5 days", dueSoon.label)

    val upcoming = LedgerFormatters.formatDueStatus(inTwentyDays, settled = false, nowMillis = base)
    assertEquals(DueUrgency.UPCOMING, upcoming.urgency)
    assertEquals("Due Jan 10", upcoming.label)
  }

  @Test
  fun ledgerSnapshot_computesTotalsLookupsAndDynamicOverdueCount() {
    val now = fixedDayMillis(2026, Calendar.DECEMBER, 21)
    val overdueDate = fixedDayMillis(2026, Calendar.DECEMBER, 18)
    val futureDate = fixedDayMillis(2026, Calendar.DECEMBER, 28)

    val owedByMe = Debt(
      id = "d1",
      title = "Loan",
      counterparty = "Bank",
      direction = DebtDirection.OWED_BY_ME.name,
      category = DebtCategory.LOAN.name,
      totalAmountCents = 1_000_000L,
      paidAmountCents = 250_000L,
      dueDateMillis = futureDate,
      reminderEnabled = true,
    )
    val owedToMeOverdue = Debt(
      id = "d2",
      title = "Tickets",
      counterparty = "Friend",
      direction = DebtDirection.OWED_TO_ME.name,
      category = DebtCategory.PERSONAL.name,
      totalAmountCents = 300_000L,
      paidAmountCents = 100_000L,
      dueDateMillis = overdueDate,
      reminderEnabled = false,
    )
    val settledDebt = Debt(
      id = "d3",
      title = "Lunch",
      counterparty = "Coworker",
      direction = DebtDirection.OWED_TO_ME.name,
      category = DebtCategory.OTHER.name,
      totalAmountCents = 50_000L,
      paidAmountCents = 50_000L,
      dueDateMillis = overdueDate,
      settled = true,
    )
    val p1 = Payment(
      id = "p1",
      debtId = "d1",
      debtTitle = "Loan",
      counterparty = "Bank",
      direction = DebtDirection.OWED_BY_ME.name,
      amountCents = 250_000L,
      paidAtMillis = now,
      method = PaymentMethod.BANK_TRANSFER.name,
    )

    val snapshot = LedgerSnapshot(
      debts = listOf(owedByMe, owedToMeOverdue, settledDebt),
      payments = listOf(p1),
    )

    assertEquals(2, snapshot.activeDebts.size)
    assertEquals(1, snapshot.settledDebts.size)
    assertEquals(750_000L, snapshot.totalOwedByMeCents)
    assertEquals(200_000L, snapshot.totalOwedToMeCents)
    assertEquals(-550_000L, snapshot.netStandingCents)
    assertEquals(1, snapshot.activeReminderCount)
    assertEquals(1, snapshot.overdueCount(nowMillis = now))
    assertEquals(2, snapshot.overdueCount(nowMillis = fixedDayMillis(2026, Calendar.DECEMBER, 30)))
    assertNotNull(snapshot.debtById("d1"))
    assertNull(snapshot.debtById("missing"))
    assertEquals(listOf(p1), snapshot.paymentsForDebt("d1"))
    assertEquals(emptyList<Payment>(), snapshot.paymentsForDebt("d2"))
  }

  private fun fixedDayMillis(year: Int, month: Int, day: Int): Long =
    Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
