package org.ecovision.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PickupReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduledDate = intent.getStringExtra(EXTRA_DATE) ?: "Today"
        val timeSlot = intent.getStringExtra(EXTRA_SLOT) ?: "Morning"
        val address = intent.getStringExtra(EXTRA_ADDRESS) ?: "your doorstep"
        NotificationHelper.ensureChannels(context)
        NotificationHelper.showPushNotification(
            context = context,
            title = "EcoVision Pickup Reminder (5:00 AM)",
            message = "Your doorstep waste pickup is scheduled for today ($scheduledDate • $timeSlot) at $address."
        )
    }

    companion object {
        private const val EXTRA_DATE = "scheduled_date"
        private const val EXTRA_SLOT = "time_slot"
        private const val EXTRA_ADDRESS = "pickup_address"

        fun scheduleMorning5AmReminder(
            context: Context,
            requestId: String,
            scheduledDateYmd: String,
            timeSlot: String,
            address: String
        ) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val parsedDate = sdf.parse(scheduledDateYmd) ?: return
                val cal = Calendar.getInstance().apply {
                    time = parsedDate
                    set(Calendar.HOUR_OF_DAY, 5)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val triggerAtMs = if (cal.timeInMillis <= System.currentTimeMillis()) {
                    // If 5 AM today already passed and it's scheduled for today, fire in 15s as immediate morning reminder
                    val todayYmd = sdf.format(Calendar.getInstance().time)
                    if (scheduledDateYmd == todayYmd) System.currentTimeMillis() + 15_000L else return
                } else {
                    cal.timeInMillis
                }

                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, PickupReminderReceiver::class.java).apply {
                    putExtra(EXTRA_DATE, scheduledDateYmd)
                    putExtra(EXTRA_SLOT, timeSlot)
                    putExtra(EXTRA_ADDRESS, address)
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    requestId.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
            } catch (_: Exception) {}
        }
    }
}
