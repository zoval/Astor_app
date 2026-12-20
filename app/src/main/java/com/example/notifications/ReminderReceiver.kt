package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, 1001)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Astor Payment Reminder"
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY)
            ?: "You have an upcoming due date in your Astor ledger."
        ReminderScheduler(context).showNotification(notificationId, title, body)
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler(context).rescheduleStoredReminders()
        }
    }
}
