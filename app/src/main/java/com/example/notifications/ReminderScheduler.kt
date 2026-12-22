package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.Debt
import com.example.data.model.DebtDirection
import com.example.data.model.LedgerFormatters
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appContext.getString(R.string.reminder_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncAllReminders(debts: List<Debt>) {
        ensureNotificationChannel()
        val previousRecords = loadStoredRecords()
        val previousById = previousRecords.associateBy { it.debtId }
        val activeIds = debts.map { it.id }.toSet()

        // Cancel alarms for deleted debts
        (previousById.keys - activeIds).forEach { removedId ->
            cancelAlarm(removedId)
        }

        val scheduledRecords = mutableListOf<ScheduledReminderRecord>()
        val now = System.currentTimeMillis()

        debts.forEach { debt ->
            val dueMillis = debt.dueDateMillis
            if (!debt.reminderEnabled || debt.settled || dueMillis == null || debt.id.isBlank()) {
                if (debt.id in previousById) {
                    cancelAlarm(debt.id)
                }
                return@forEach
            }

            val triggerAt = computeReminderTriggerMillis(dueMillis, debt.reminderDaysBefore)
            if (triggerAt <= now) {
                if (debt.id in previousById) {
                    cancelAlarm(debt.id)
                }
                return@forEach
            }

            val record = ScheduledReminderRecord(
                debtId = debt.id,
                title = debt.title,
                counterparty = debt.counterparty,
                direction = debt.direction,
                remainingAmountCents = debt.remainingAmountCents,
                dueDateMillis = dueMillis,
                triggerAtMillis = triggerAt,
            )
            if (previousById[debt.id] != record) {
                scheduleAlarm(record)
            }
            scheduledRecords.add(record)
        }

        if (scheduledRecords != previousRecords) {
            saveStoredRecords(scheduledRecords)
        }
    }

    fun clearAllReminders() {
        loadStoredRecords().forEach { record ->
            cancelAlarm(record.debtId)
        }
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    fun cancelReminder(debtId: String) {
        if (debtId.isBlank()) return
        cancelAlarm(debtId)
        val remaining = loadStoredRecords().filterNot { it.debtId == debtId }
        saveStoredRecords(remaining)
    }

    fun rescheduleStoredReminders() {
        ensureNotificationChannel()
        val now = System.currentTimeMillis()
        loadStoredRecords().forEach { record ->
            if (record.triggerAtMillis > now) {
                scheduleAlarm(record)
            }
        }
    }

    fun sendTestReminder(): Boolean {
        ensureNotificationChannel()
        if (!hasNotificationPermission()) return false
        showNotification(
            notificationId = TEST_NOTIFICATION_ID,
            title = "Astor Reminder Active",
            body = "You'll be notified at 9:00 AM ahead of upcoming debt and IOU due dates."
        )
        return true
    }

    internal fun showNotification(notificationId: Int, title: String, body: String) {
        ensureNotificationChannel()
        if (!hasNotificationPermission()) return

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_astor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    }

    private fun scheduleAlarm(record: ScheduledReminderRecord) {
        val pendingIntent = buildPendingIntent(record)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            record.triggerAtMillis,
            pendingIntent
        )
    }

    private fun cancelAlarm(debtId: String) {
        if (debtId.isBlank()) return
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            debtId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildPendingIntent(record: ScheduledReminderRecord): PendingIntent {
        val amountText = LedgerFormatters.formatCents(record.remainingAmountCents)
        val dueText = LedgerFormatters.formatShortDate(record.dueDateMillis)
        val directionVerb = if (DebtDirection.fromRaw(record.direction) == DebtDirection.OWED_BY_ME) {
            "Payment due to ${record.counterparty}"
        } else {
            "Payment expected from ${record.counterparty}"
        }

        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_ID, record.debtId.hashCode())
            putExtra(EXTRA_TITLE, "${record.title}: $amountText")
            putExtra(EXTRA_BODY, "$directionVerb on $dueText.")
        }
        return PendingIntent.getBroadcast(
            appContext,
            record.debtId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeReminderTriggerMillis(dueDateMillis: Long, daysBefore: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dueDateMillis - TimeUnit.DAYS.toMillis(daysBefore.toLong())
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun saveStoredRecords(records: List<ScheduledReminderRecord>) {
        val array = JSONArray()
        records.forEach { r ->
            array.put(
                JSONObject().apply {
                    put("debtId", r.debtId)
                    put("title", r.title)
                    put("counterparty", r.counterparty)
                    put("direction", r.direction)
                    put("remainingAmountCents", r.remainingAmountCents)
                    put("dueDateMillis", r.dueDateMillis)
                    put("triggerAtMillis", r.triggerAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_RECORDS, array.toString()).apply()
    }

    private fun loadStoredRecords(): List<ScheduledReminderRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ScheduledReminderRecord(
                            debtId = obj.optString("debtId"),
                            title = obj.optString("title"),
                            counterparty = obj.optString("counterparty"),
                            direction = obj.optString("direction"),
                            remainingAmountCents = obj.optLong("remainingAmountCents"),
                            dueDateMillis = obj.optLong("dueDateMillis"),
                            triggerAtMillis = obj.optLong("triggerAtMillis"),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private data class ScheduledReminderRecord(
        val debtId: String,
        val title: String,
        val counterparty: String,
        val direction: String,
        val remainingAmountCents: Long,
        val dueDateMillis: Long,
        val triggerAtMillis: Long,
    )

    companion object {
        const val CHANNEL_ID = "astor_payment_reminders"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        private const val TEST_NOTIFICATION_ID = 9001
        private const val PREFS_NAME = "astor_reminder_prefs"
        private const val KEY_RECORDS = "scheduled_reminders"
    }
}
