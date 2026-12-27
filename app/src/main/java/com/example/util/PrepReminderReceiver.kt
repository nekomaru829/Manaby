package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LocalManabyStore
import java.util.Calendar

object PrepReminderScheduler {
    const val ACTION_PREP_REMINDER = "com.example.manaby.ACTION_PREP_REMINDER"
    private const val REQUEST_CODE = 2040

    fun scheduleOrCancel(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, PrepReminderReceiver::class.java).apply {
            action = ACTION_PREP_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            am.cancel(pi)
            return
        }

        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pi)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, next.timeInMillis, pi)
        }
    }
}

class PrepReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = LocalManabyStore(context)
        val state = store.load()

        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            PrepReminderScheduler.scheduleOrCancel(
                context = context,
                enabled = state.prepReminderEnabled,
                hour = state.prepReminderHour,
                minute = state.prepReminderMinute
            )
            return
        }

        if (intent.action == PrepReminderScheduler.ACTION_PREP_REMINDER && state.prepReminderEnabled) {
            val uncheckedCount = state.tasks.count { !it.checked }
            ManabyNotificationHelper.sendChecklistReminder(
                context = context,
                uncheckedCount = uncheckedCount,
                soundEnabled = true,
                vibrateEnabled = true
            )
            // Schedule next day's reminder
            PrepReminderScheduler.scheduleOrCancel(
                context = context,
                enabled = true,
                hour = state.prepReminderHour,
                minute = state.prepReminderMinute
            )
        }
    }
}
