package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.concurrent.TimeUnit

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppLanguage(val code: String, val labelBn: String, val labelEn: String) {
    BENGALI("bn", "বাংলা", "Bengali"),
    ENGLISH("en", "English", "English");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code == raw } ?: BENGALI
    }
}

enum class SyncStatus(val labelBn: String, val labelEn: String) {
    PENDING_SYNC("সিঙ্ক বাকি", "Pending Sync"),
    SYNCED("সিঙ্ক সম্পন্ন", "Synced"),
    SYNC_FAILED("সিঙ্ক ব্যর্থ", "Sync Failed");

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_SYNC
    }
}

enum class HistoryStatus(val labelBn: String, val labelEn: String) {
    TAKEN("গৃহীত", "Taken"),
    MISSED("মিস হয়েছে", "Missed"),
    PENDING("বাকি আছে", "Pending"),
    REMINDER_ACTIVE("রিমাইন্ডার চলছে", "Reminder Active");

    companion object {
        fun fromRaw(raw: String?): HistoryStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ConfirmationSource(val labelBn: String, val labelEn: String) {
    MOBILE_APP("মোবাইল অ্যাপ", "Mobile App"),
    ESP32_OK_BUTTON("ESP32 OK বাটন", "ESP32 OK Button"),
    TIMEOUT_AUTO("সময় শেষ (অটো)", "Alarm Timeout"),
    NONE("অপেক্ষমান", "Pending");

    companion object {
        fun fromRaw(raw: String?): ConfirmationSource =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val emergencyContact: String = "",
    val preferredLanguage: String = "bn",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MedicineSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotNumber: Long = 1L,
    val medicineName: String = "",
    val hour: Long = 8L,
    val minute: Long = 0L,
    val instructions: String = "",
    val active: Boolean = true,
    val syncStatus: String = "PENDING_SYNC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedTime(): String =
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formattedTime12h(): String {
        val h = hour.toInt().coerceIn(0, 23)
        val m = minute.toInt().coerceIn(0, 59)
        val amPm = if (h < 12) "AM" else "PM"
        val displayH = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "%02d:%02d %s".format(displayH, m, amPm)
    }
}

@Keep
@IgnoreExtraProperties
data class AncProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lmpTimestampMs: Long = 0L,
    val eddTimestampMs: Long = 0L,
    val ancDay: Long = 1L,
    val ancMonth: Long = 12L,
    val ancYear: Long = 2026L,
    val reminderHour: Long = 9L,
    val reminderMinute: Long = 0L,
    val notes: String = "",
    val syncStatus: String = "PENDING_SYNC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedAncDate(): String =
        "%02d/%02d/%04d".format(
            ancDay.coerceIn(1, 31),
            ancMonth.coerceIn(1, 12),
            ancYear.coerceIn(2026, 2060)
        )

    /**
     * Matches MomCare_Reminder-1.ino ANC remaining days calculation:
     * remainingDays == 0 -> ANC VISIT TODAY (9:00 AM)
     * remainingDays == 1 -> ANC VISIT TOMORROW (9:00 AM)
     */
    fun daysUntilAnc(nowMs: Long = System.currentTimeMillis()): Long {
        val ancCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, ancYear.toInt())
            set(Calendar.MONTH, (ancMonth.toInt() - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, ancDay.toInt().coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(ancCal.timeInMillis - todayCal.timeInMillis)
    }

    fun pregnancyWeekAndDay(nowMs: Long = System.currentTimeMillis()): Pair<Int, Int>? {
        if (lmpTimestampMs <= 0L || nowMs < lmpTimestampMs) return null
        val totalDays = TimeUnit.MILLISECONDS.toDays(nowMs - lmpTimestampMs).toInt()
        val weeks = (totalDays / 7).coerceIn(0, 45)
        val days = totalDays % 7
        return weeks to days
    }
}

@Keep
@IgnoreExtraProperties
data class MedicineHistoryEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scheduleId: String = "slot_1",
    val slotNumber: Long = 1L,
    val medicineName: String = "",
    val scheduledDateKey: String = "",
    val scheduledHour: Long = 8L,
    val scheduledMinute: Long = 0L,
    val status: String = "PENDING",
    val confirmationSource: String = "NONE",
    val completedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Esp32Device(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val hardwareId: String = "",
    val localIpAddress: String = "",
    val pairingCode: String = "",
    val connectionStatus: String = "DISCONNECTED",
    val rtcStatus: String = "UNKNOWN",
    val deviceTimeText: String = "",
    val syncStatus: String = "PENDING",
    val lastEventText: String = "",
    val lastSeenMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "MEDICINE_REMINDER",
    val title: String = "",
    val body: String = "",
    val eventKey: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val direction: String = "APP_TO_FIREBASE",
    val status: String = "SUCCESS",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object DateUtils {
    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatDateDdMmYyyy(epochMs: Long): String {
        if (epochMs <= 0L) return "--/--/----"
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return "%02d/%02d/%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    fun formatTime12h(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h < 12) "AM" else "PM"
        val displayH = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "%02d:%02d %s".format(displayH, m, amPm)
    }

    fun calculateEddFromLmp(lmpMs: Long): Long {
        return if (lmpMs > 0L) lmpMs + TimeUnit.DAYS.toMillis(280) else 0L
    }
}
