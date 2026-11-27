package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AncProfile
import com.example.data.model.MedicineSchedule
import java.util.Calendar

object MomCareNotificationHelper {
    const val CHANNEL_MEDICINE = "momcare_medicine_reminders"
    const val CHANNEL_ANC = "momcare_anc_reminders"
    const val CHANNEL_DEVICE = "momcare_device_sync"

    private val shownEventKeys = mutableSetOf<String>()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val medicineChannel = NotificationChannel(
                CHANNEL_MEDICINE,
                "Medicine Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Daily reminders for the 3 MomCare medicine schedules"
            }
            val ancChannel = NotificationChannel(
                CHANNEL_ANC,
                "ANC Checkup Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "9:00 AM today and tomorrow antenatal care reminders"
            }
            val deviceChannel = NotificationChannel(
                CHANNEL_DEVICE,
                "ESP32 Device & Sync",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "ESP32 hardware connection and synchronization status"
            }
            manager.createNotificationChannels(listOf(medicineChannel, ancChannel, deviceChannel))
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        eventKey: String? = null
    ) {
        if (eventKey != null && !shownEventKeys.add(eventKey)) {
            return // Prevent duplicate notifications for the same event
        }
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }
}

class ReminderBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        val channelId = intent.getStringExtra(EXTRA_CHANNEL) ?: MomCareNotificationHelper.CHANNEL_MEDICINE
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)
        val eventKey = intent.getStringExtra(EXTRA_EVENT_KEY)
        MomCareNotificationHelper.showNotification(context, channelId, notifId, title, body, eventKey)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_CHANNEL = "extra_channel"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_EVENT_KEY = "extra_event_key"
    }
}

object ReminderScheduler {
    fun scheduleMedicineReminders(context: Context, schedules: List<MedicineSchedule>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (slot in 1..3) {
            val schedule = schedules.firstOrNull { it.slotNumber.toInt() == slot }
            val requestCode = 2000 + slot
            val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
                putExtra(ReminderBroadcastReceiver.EXTRA_TITLE, "ওষুধ গ্রহণের সময় • ${schedule?.medicineName ?: "Slot $slot"}")
                putExtra(
                    ReminderBroadcastReceiver.EXTRA_BODY,
                    "ডোজ $slot (${schedule?.formattedTime12h() ?: ""}) — ${schedule?.instructions?.ifBlank { "সময়মতো ওষুধ গ্রহণ করুন" } ?: ""}"
                )
                putExtra(ReminderBroadcastReceiver.EXTRA_CHANNEL, MomCareNotificationHelper.CHANNEL_MEDICINE)
                putExtra(ReminderBroadcastReceiver.EXTRA_NOTIF_ID, requestCode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (schedule == null || !schedule.active) {
                alarmManager.cancel(pendingIntent)
                continue
            }

            val triggerCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, schedule.hour.toInt())
                set(Calendar.MINUTE, schedule.minute.toInt())
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerCal.timeInMillis,
                pendingIntent
            )
        }
    }

    fun scheduleAncReminder(context: Context, ancProfile: AncProfile?) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = 3001
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            val days = ancProfile?.daysUntilAnc() ?: -1L
            val title = if (days == 0L) "আজ এএনসি (ANC) চেকআপ!" else "আগামীকাল এএনসি (ANC) চেকআপ"
            val body = "নির্ধারিত তারিখ: ${ancProfile?.formattedAncDate() ?: ""} (সকাল ৯:০০ টার রিমাইন্ডার)"
            putExtra(ReminderBroadcastReceiver.EXTRA_TITLE, title)
            putExtra(ReminderBroadcastReceiver.EXTRA_BODY, body)
            putExtra(ReminderBroadcastReceiver.EXTRA_CHANNEL, MomCareNotificationHelper.CHANNEL_ANC)
            putExtra(ReminderBroadcastReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (ancProfile == null) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val ancCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, ancProfile.ancYear.toInt())
            set(Calendar.MONTH, (ancProfile.ancMonth.toInt() - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, ancProfile.ancDay.toInt().coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, ancProfile.reminderHour.toInt())
            set(Calendar.MINUTE, ancProfile.reminderMinute.toInt())
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Schedule 1 day before at 9:00 AM if in the future, otherwise day-of at 9:00 AM
        val tomorrowAlertMs = ancCal.timeInMillis - 24L * 60L * 60L * 1000L
        val targetMs = when {
            tomorrowAlertMs > System.currentTimeMillis() -> tomorrowAlertMs
            ancCal.timeInMillis > System.currentTimeMillis() -> ancCal.timeInMillis
            else -> {
                alarmManager.cancel(pendingIntent)
                return
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetMs, pendingIntent)
    }
}
