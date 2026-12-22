package com.example

import android.app.AlarmManager
import android.content.Context
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Debt
import com.example.data.model.DebtCategory
import com.example.data.model.DebtDirection
import com.example.data.repository.DebtDraft
import com.example.data.repository.PaymentDraft
import com.example.notifications.ReminderScheduler
import com.example.ui.preview.PreviewData
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtDetailScreen
import com.example.ui.screens.LedgerListScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.sheets.AddEditDebtSheet
import com.example.ui.sheets.RecordPaymentSheet
import com.example.ui.theme.AstorTheme
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.viewmodel.HistoryFilter
import com.example.ui.viewmodel.LedgerFilter
import com.example.ui.viewmodel.LedgerSort
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun authScreen_rendersActiveSignInButtonInInspectionMode() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalInspectionMode provides true) {
        AstorTheme {
          AuthScreen(onAuthSuccess = {})
        }
      }
    }

    composeTestRule.onNodeWithTag("google_sign_in_button")
      .assertIsDisplayed()
      .assertIsEnabled()
  }

  @Test
  fun dashboardScreen_rendersPhpAmountsAndTriggersFilterCallback() {
    var selectedFilter: LedgerFilter? = null

    composeTestRule.setContent {
      AstorTheme {
        DashboardScreen(
          uiState = UiState.Success(PreviewData.snapshot),
          userInitial = "A",
          onRetry = {},
          onOpenAccountSheet = {},
          onOpenLedgerWithFilter = { selectedFilter = it },
          onOpenDebtDetail = {},
          onQuickPayDebt = {},
          onAddDebt = {},
        )
      }
    }

    composeTestRule.onNodeWithText("-₱14,800.00").assertIsDisplayed()
    composeTestRule.onNodeWithText("₱18,000.00").assertIsDisplayed()
    composeTestRule.onNodeWithTag("summary_card_i_owe").performClick()
    assertEquals(LedgerFilter.OWED_BY_ME, selectedFilter)
  }

  @Test
  fun ledgerListScreen_filtersAndUpdatesSearchQuery() {
    var lastFilter: LedgerFilter? = null
    var lastQuery: String? = null

    composeTestRule.setContent {
      AstorTheme {
        LedgerListScreen(
          uiState = UiState.Success(PreviewData.snapshot),
          selectedFilter = LedgerFilter.ALL,
          selectedSort = LedgerSort.DUE_DATE,
          searchQuery = "",
          onFilterChange = { lastFilter = it },
          onSortChange = {},
          onSearchChange = { lastQuery = it },
          onRetry = {},
          onOpenDebtDetail = {},
          onQuickPayDebt = {},
          onAddDebt = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("filter_chip_settled").performClick()
    assertEquals(LedgerFilter.SETTLED, lastFilter)

    composeTestRule.onNodeWithTag("ledger_search_input").performTextInput("Car")
    assertEquals("Car", lastQuery)
  }

  @Test
  fun debtDetailScreen_rendersPhpBalanceAndOpensRecordPayment() {
    var recordedDebtId: String? = null

    composeTestRule.setContent {
      AstorTheme {
        DebtDetailScreen(
          debt = PreviewData.debtOwedByMe,
          payments = PreviewData.snapshot.paymentsForDebt(PreviewData.debtOwedByMe.id),
          onNavigateBack = {},
          onEditDebt = {},
          onDeleteDebt = {},
          onRecordPayment = { recordedDebtId = it.id },
          onToggleReminder = { _, _ -> },
          onDeletePayment = {},
        )
      }
    }

    composeTestRule.onNodeWithText("₱9,500.00").assertIsDisplayed()
    composeTestRule.onNodeWithTag("detail_record_payment_button")
      .performScrollTo()
      .performClick()
    assertEquals(PreviewData.debtOwedByMe.id, recordedDebtId)
  }

  @Test
  fun paymentHistoryScreen_displaysPhpEntriesAndSwitchesFilter() {
    var selectedFilter: HistoryFilter? = null

    composeTestRule.setContent {
      AstorTheme {
        PaymentHistoryScreen(
          uiState = UiState.Success(PreviewData.snapshot),
          selectedFilter = HistoryFilter.ALL,
          onFilterChange = { selectedFilter = it },
          onRetry = {},
          onOpenDebtDetail = {},
          onDeletePayment = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("history_payment_pay_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("-₱3,000.00").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_filter_paid_out").performClick()
    assertEquals(HistoryFilter.PAID_OUT, selectedFilter)
  }

  @Test
  fun addEditDebtSheet_acceptsZeroAlreadyPaidAndSavesPhpDraft() {
    var savedDraft: DebtDraft? = null

    composeTestRule.setContent {
      CompositionLocalProvider(LocalInspectionMode provides true) {
        AstorTheme {
          AddEditDebtSheet(
            existingDebt = null,
            isSaving = false,
            onDismiss = {},
            onRequestNotificationPermission = {},
            onSave = { savedDraft = it },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("debt_title_input").performTextInput("Laptop Upgrade")
    composeTestRule.onNodeWithTag("debt_counterparty_input").performTextInput("Marco Reyes")
    composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("1500")
    composeTestRule.onNodeWithTag("debt_initial_paid_input").performTextInput("0")
    composeTestRule.onNodeWithTag("save_debt_button").performScrollTo().performClick()

    assertNotNull(savedDraft)
    assertEquals(150_000L, savedDraft?.totalAmountCents)
    assertEquals(0L, savedDraft?.initialPaidAmountCents)
  }

  @Test
  fun recordPaymentSheet_rejectsNaNAndSubmitsValidPhpPayment() {
    var submittedDraft: PaymentDraft? = null

    composeTestRule.setContent {
      CompositionLocalProvider(LocalInspectionMode provides true) {
        AstorTheme {
          RecordPaymentSheet(
            debt = PreviewData.debtOwedByMe,
            isSaving = false,
            onDismiss = {},
            onSubmit = { submittedDraft = it },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("payment_amount_input").performTextInput("NaN")
    composeTestRule.onNodeWithTag("confirm_payment_button").performScrollTo().performClick()
    composeTestRule.onNodeWithText("Enter a valid payment amount greater than ₱0.")
      .assertIsDisplayed()

    composeTestRule.onNodeWithTag("payment_amount_input").performTextClearance()
    composeTestRule.onNodeWithTag("payment_amount_input").performTextInput("500")
    composeTestRule.onNodeWithTag("confirm_payment_button").performScrollTo().performClick()

    assertNotNull(submittedDraft)
    assertEquals(50_000L, submittedDraft?.amountCents)
  }

  @Test
  fun ledgerListScreen_transitionsBetweenListAndEmptyStates() {
    var query by mutableStateOf("")

    composeTestRule.setContent {
      AstorTheme {
        LedgerListScreen(
          uiState = UiState.Success(PreviewData.snapshot),
          selectedFilter = LedgerFilter.ALL,
          selectedSort = LedgerSort.DUE_DATE,
          searchQuery = query,
          onFilterChange = {},
          onSortChange = {},
          onSearchChange = { query = it },
          onRetry = {},
          onOpenDebtDetail = {},
          onQuickPayDebt = {},
          onAddDebt = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Car repair loan").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ledger_search_input").performTextInput("zzznomatch")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("No Matching Entries").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ledger_search_input").performTextClearance()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Car repair loan").assertIsDisplayed()
  }

  @Test
  fun astorTheme_updatesReducedMotionWhenSystemScaleChanges() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolver = context.contentResolver
    val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
    val originalScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    try {
      Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

      composeTestRule.setContent {
        AstorTheme {
          Text(text = if (LocalReducedMotion.current) "reduced" else "normal")
        }
      }

      composeTestRule.onNodeWithText("normal").assertIsDisplayed()

      Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
      resolver.notifyChange(uri, null)
      ShadowLooper.idleMainLooper()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithText("reduced").assertIsDisplayed()
    } finally {
      Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, originalScale)
      resolver.notifyChange(uri, null)
    }
  }

  @Test
  fun reminderScheduler_syncsSchedulesAndClearsAllOnSignOut() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scheduler = ReminderScheduler(context)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val shadowAlarmManager = Shadows.shadowOf(alarmManager)
    val prefs = context.getSharedPreferences("astor_reminder_prefs", Context.MODE_PRIVATE)

    val futureDueMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(10)
    val activeDebt = Debt(
      id = "debt_future_1",
      userId = "user_1",
      title = "Condo Rent",
      counterparty = "Landlord",
      direction = DebtDirection.OWED_BY_ME.name,
      category = DebtCategory.RENT_BILLS.name,
      totalAmountCents = 1_500_000L,
      paidAmountCents = 0L,
      dueDateMillis = futureDueMillis,
      reminderEnabled = true,
      reminderDaysBefore = 1,
      settled = false,
    )

    scheduler.syncAllReminders(listOf(activeDebt))
    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    assertNotNull(prefs.getString("scheduled_reminders", null))

    // Calling syncAllReminders again with identical state must not duplicate or churn alarms
    scheduler.syncAllReminders(listOf(activeDebt))
    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

    // Clearing reminders (e.g. on sign-out) cancels alarms and wipes SharedPreferences
    scheduler.clearAllReminders()
    assertEquals(0, shadowAlarmManager.scheduledAlarms.size)
    assertNull(prefs.getString("scheduled_reminders", null))
  }
}
