package com.example.data.hardware

import com.example.data.model.AncProfile
import com.example.data.model.MedicineSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Esp32HardwareStatus(
    val hardwareId: String,
    val rtcStatus: String,
    val deviceTimeText: String,
    val activeAlarmSlot: Int,
    val activeAlarmLabel: String,
    val lastEventText: String
)

/**
 * Direct local LAN HTTP sync client compatible with MomCare_Reminder-1.ino
 * hardware parameters:
 * - medicineHour[3] & medicineMinute[3]
 * - ancDay, ancMonth, ancYear (9:00 AM today/tomorrow alerts)
 * - DS3231 RTC time & active alarm dismissal
 */
class Esp32SyncClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun normalizeBaseUrl(ipOrHost: String): String {
        val cleaned = ipOrHost.trim().removeSuffix("/")
        require(cleaned.isNotEmpty()) { "ESP32 IP address is not configured" }
        return if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
            cleaned
        } else {
            "http://$cleaned"
        }
    }

    suspend fun fetchStatus(ipAddress: String, pairingCode: String): Result<Esp32HardwareStatus> =
        withContext(Dispatchers.IO) {
            try {
                val baseUrl = normalizeBaseUrl(ipAddress)
                val request = Request.Builder()
                    .url("$baseUrl/api/status")
                    .header("X-MomCare-Pairing-Code", pairingCode)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("ESP32 responded with HTTP ${response.code}")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    Result.success(
                        Esp32HardwareStatus(
                            hardwareId = json.optString("hardwareId", "ESP32-MOMCARE"),
                            rtcStatus = json.optString("rtcStatus", "OK"),
                            deviceTimeText = json.optString("deviceTime", ""),
                            activeAlarmSlot = json.optInt("activeAlarm", -1),
                            activeAlarmLabel = json.optString("activeAlarmLabel", ""),
                            lastEventText = json.optString("lastEvent", "Status checked")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun pushSchedulesAndAnc(
        ipAddress: String,
        pairingCode: String,
        schedules: List<MedicineSchedule>,
        ancProfile: AncProfile?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeBaseUrl(ipAddress)
            val slotsArray = JSONArray()
            for (slot in 1..3) {
                val match = schedules.firstOrNull { it.slotNumber.toInt() == slot }
                slotsArray.put(
                    JSONObject().apply {
                        put("slot", slot)
                        put("name", match?.medicineName ?: "")
                        put("hour", match?.hour?.toInt() ?: (8 + (slot - 1) * 6))
                        put("minute", match?.minute?.toInt() ?: 0)
                        put("active", match?.active ?: false)
                    }
                )
            }

            val payload = JSONObject().apply {
                put("schedules", slotsArray)
                if (ancProfile != null) {
                    put("ancDay", ancProfile.ancDay.toInt())
                    put("ancMonth", ancProfile.ancMonth.toInt())
                    put("ancYear", ancProfile.ancYear.toInt())
                }
                put("syncEpochSec", System.currentTimeMillis() / 1000L)
            }

            val request = Request.Builder()
                .url("$baseUrl/api/sync")
                .header("X-MomCare-Pairing-Code", pairingCode)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("ESP32 sync rejected (HTTP ${response.code})")
                    )
                }
                Result.success("Synced ${schedules.count { it.active }} active slot(s) to ESP32")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun dismissActiveAlarm(ipAddress: String, pairingCode: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val baseUrl = normalizeBaseUrl(ipAddress)
                val request = Request.Builder()
                    .url("$baseUrl/api/alarm/dismiss")
                    .header("X-MomCare-Pairing-Code", pairingCode)
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("ESP32 dismiss failed (HTTP ${response.code})")
                        )
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
