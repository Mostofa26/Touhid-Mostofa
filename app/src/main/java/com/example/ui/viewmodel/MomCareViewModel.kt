package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MomCareRepository
import com.example.data.hardware.Esp32SyncClient
import com.example.data.model.AncProfile
import com.example.data.model.AppNotification
import com.example.data.model.DateUtils
import com.example.data.model.Esp32Device
import com.example.data.model.MedicineHistoryEvent
import com.example.data.model.MedicineSchedule
import com.example.data.model.SyncLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.notifications.MomCareNotificationHelper
import com.example.notifications.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class MomCareViewModel(
    private val repository: MomCareRepository,
    private val esp32Client: Esp32SyncClient,
    private val appContext: Context,
    private val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("user profile")

    val schedulesState: StateFlow<UiState<List<MedicineSchedule>>> =
        repository.observeMedicineSchedules(currentUserId).toUiState("medicine schedules")

    val ancProfileState: StateFlow<UiState<AncProfile?>> =
        repository.observeAncProfile(currentUserId).toUiState("ANC profile")

    val historyState: StateFlow<UiState<List<MedicineHistoryEvent>>> =
        repository.observeMedicineHistory(currentUserId).toUiState("medicine history")

    val devicesState: StateFlow<UiState<List<Esp32Device>>> =
        repository.observeDevices(currentUserId).toUiState("ESP32 devices")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    val syncLogsState: StateFlow<UiState<List<SyncLog>>> =
        repository.observeSyncLogs(currentUserId).toUiState("sync logs")

    private val _currentTimeMs = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bannerMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val bannerMessage: SharedFlow<String> = _bannerMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            while (true) {
                _currentTimeMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
        viewModelScope.launch {
            schedulesState.collect { state ->
                if (state is UiState.Success) {
                    ReminderScheduler.scheduleMedicineReminders(appContext, state.data)
                }
            }
        }
        viewModelScope.launch {
            ancProfileState.collect { state ->
                if (state is UiState.Success) {
                    ReminderScheduler.scheduleAncReminder(appContext, state.data)
                }
            }
        }
    }

    fun saveUserProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        emergencyContact: String,
        preferredLanguage: String,
        notificationsEnabled: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUserProfile(
                fullName = fullName,
                email = email,
                phoneNumber = phoneNumber,
                emergencyContact = emergencyContact,
                preferredLanguage = preferredLanguage,
                notificationsEnabled = notificationsEnabled
            )
            _isBusy.value = false
            result.onSuccess {
                _bannerMessage.tryEmit("প্রোফাইল সংরক্ষিত হয়েছে / Profile saved")
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to save profile")
            }
        }
    }

    fun saveMedicineSchedule(
        slotNumber: Int,
        medicineName: String,
        hour: Int,
        minute: Int,
        instructions: String,
        active: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMedicineSchedule(
                slotNumber = slotNumber,
                medicineName = medicineName,
                hour = hour,
                minute = minute,
                instructions = instructions,
                active = active,
                syncStatus = "PENDING_SYNC"
            )
            result.onSuccess {
                repository.addSyncLog(
                    deviceId = currentDeviceOrDefault(),
                    direction = "APP_TO_FIREBASE",
                    status = "SUCCESS",
                    summary = "Slot $slotNumber ($medicineName) saved for %02d:%02d".format(hour, minute)
                )
                syncCurrentStateToEsp32Internal(silentIfNoIp = true)
                _bannerMessage.tryEmit("ওষুধের সময়সূচি সংরক্ষিত হয়েছে / Schedule saved")
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to save medicine schedule")
            }
            _isBusy.value = false
        }
    }

    fun toggleMedicineActive(schedule: MedicineSchedule, active: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleMedicineActive(schedule.slotNumber.toInt(), active)
            result.onSuccess {
                syncCurrentStateToEsp32Internal(silentIfNoIp = true)
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to update slot")
            }
        }
    }

    fun deleteMedicineSchedule(slotNumber: Int, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteMedicineSchedule(slotNumber)
            _isBusy.value = false
            result.onSuccess {
                syncCurrentStateToEsp32Internal(silentIfNoIp = true)
                _bannerMessage.tryEmit("স্লট $slotNumber মুছে ফেলা হয়েছে / Slot removed")
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Delete failed")
            }
        }
    }

    fun markMedicineStatus(
        schedule: MedicineSchedule,
        status: String,
        confirmationSource: String = "MOBILE_APP"
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val nowMs = System.currentTimeMillis()
            val todayKey = DateUtils.todayDateKey(nowMs)
            val completedMs = if (status == "TAKEN") nowMs else 0L

            val result = repository.recordMedicineEvent(
                schedule = schedule,
                dateKey = todayKey,
                status = status,
                confirmationSource = confirmationSource,
                completedAtMs = completedMs
            )

            result.onSuccess {
                val eventKey = "${schedule.id}_${todayKey}_$status"
                if (status == "MISSED") {
                    repository.addNotificationIfNew(
                        category = "MISSED_MEDICINE",
                        title = "ওষুধ মিস হয়েছে • ${schedule.medicineName}",
                        body = "ডোজ ${schedule.slotNumber} (${schedule.formattedTime12h()}) মিস হিসেবে রেকর্ড হয়েছে।",
                        eventKey = eventKey
                    )
                }
                val primaryDevice = (devicesState.value as? UiState.Success)?.data?.firstOrNull()
                if (primaryDevice != null && primaryDevice.localIpAddress.isNotBlank()) {
                    esp32Client.dismissActiveAlarm(primaryDevice.localIpAddress, primaryDevice.pairingCode)
                }
                _bannerMessage.tryEmit(
                    if (status == "TAKEN") "ওষুধ গ্রহণ নিশ্চিত হয়েছে" else "অবস্থা আপডেট হয়েছে"
                )
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to record event")
            }
            _isBusy.value = false
        }
    }

    fun saveAncProfile(
        lmpTimestampMs: Long,
        ancDay: Int,
        ancMonth: Int,
        ancYear: Int,
        notes: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val eddMs = DateUtils.calculateEddFromLmp(lmpTimestampMs)
            val result = repository.saveAncProfile(
                lmpTimestampMs = lmpTimestampMs,
                eddTimestampMs = eddMs,
                ancDay = ancDay,
                ancMonth = ancMonth,
                ancYear = ancYear,
                notes = notes,
                syncStatus = "PENDING_SYNC"
            )
            result.onSuccess {
                val formattedDate = "%02d/%02d/%04d".format(ancDay, ancMonth, ancYear)
                repository.addSyncLog(
                    deviceId = currentDeviceOrDefault(),
                    direction = "APP_TO_FIREBASE",
                    status = "SUCCESS",
                    summary = "ANC date updated to $formattedDate (9:00 AM alert)"
                )
                val tempAnc = AncProfile(
                    ancDay = ancDay.toLong(),
                    ancMonth = ancMonth.toLong(),
                    ancYear = ancYear.toLong()
                )
                val days = tempAnc.daysUntilAnc()
                if (days == 0L || days == 1L) {
                    val isToday = days == 0L
                    val title = if (isToday) "আজ এএনসি (ANC) চেকআপ!" else "আগামীকাল এএনসি (ANC) চেকআপ"
                    val body = "তারিখ: $formattedDate (সকাল ৯:০০ টার রিমাইন্ডার)"
                    val key = "anc_${if (isToday) "today" else "tomorrow"}_${DateUtils.todayDateKey()}"
                    repository.addNotificationIfNew(
                        category = if (isToday) "ANC_TODAY" else "ANC_TOMORROW",
                        title = title,
                        body = body,
                        eventKey = key
                    )
                    MomCareNotificationHelper.showNotification(
                        context = appContext,
                        channelId = MomCareNotificationHelper.CHANNEL_ANC,
                        notificationId = 3100,
                        title = title,
                        body = body,
                        eventKey = key
                    )
                }
                syncCurrentStateToEsp32Internal(silentIfNoIp = true)
                _bannerMessage.tryEmit("ANC তথ্য সংরক্ষিত হয়েছে / ANC info saved")
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to save ANC profile")
            }
            _isBusy.value = false
        }
    }

    fun pairDevice(
        deviceName: String,
        hardwareId: String,
        localIpAddress: String,
        pairingCode: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val cleanDocId = hardwareId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "esp32_primary" }
            var connectionStatus = "DISCONNECTED"
            var rtcStatus = "UNKNOWN"
            var deviceTimeText = ""
            var syncStatus = "PENDING"
            var lastEvent = "Device paired; awaiting connection"
            var lastSeenMs = 0L

            if (localIpAddress.isNotBlank()) {
                val ping = esp32Client.fetchStatus(localIpAddress, pairingCode)
                ping.onSuccess { status ->
                    connectionStatus = "CONNECTED"
                    rtcStatus = status.rtcStatus
                    deviceTimeText = status.deviceTimeText
                    syncStatus = "SYNCED"
                    lastEvent = status.lastEventText
                    lastSeenMs = System.currentTimeMillis()
                }.onFailure { err ->
                    lastEvent = "Offline/Unreachable: ${err.localizedMessage ?: "LAN timeout"}"
                }
            }

            val result = repository.pairOrUpdateDevice(
                deviceId = cleanDocId,
                deviceName = deviceName,
                hardwareId = hardwareId,
                localIpAddress = localIpAddress,
                pairingCode = pairingCode,
                connectionStatus = connectionStatus,
                rtcStatus = rtcStatus,
                deviceTimeText = deviceTimeText,
                syncStatus = syncStatus,
                lastEventText = lastEvent,
                lastSeenMs = lastSeenMs
            )
            _isBusy.value = false
            result.onSuccess {
                repository.addSyncLog(
                    deviceId = cleanDocId,
                    direction = "ESP32_TO_APP",
                    status = if (connectionStatus == "CONNECTED") "SUCCESS" else "QUEUED",
                    summary = lastEvent
                )
                _bannerMessage.tryEmit(
                    if (connectionStatus == "CONNECTED") "ESP32 সংযুক্ত হয়েছে" else "ডিভাইস পেয়ার হয়েছে (অফলাইন/LAN অপেক্ষায়)"
                )
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Device pairing failed")
            }
        }
    }

    fun refreshDeviceAndSync(device: Esp32Device) {
        viewModelScope.launch {
            _isBusy.value = true
            if (device.localIpAddress.isBlank()) {
                repository.pairOrUpdateDevice(
                    deviceId = device.id,
                    deviceName = device.deviceName,
                    hardwareId = device.hardwareId,
                    localIpAddress = "",
                    pairingCode = device.pairingCode,
                    connectionStatus = "DISCONNECTED",
                    rtcStatus = device.rtcStatus,
                    deviceTimeText = device.deviceTimeText,
                    syncStatus = "PENDING",
                    lastEventText = "Local IP not set; ESP32 running offline RTC",
                    lastSeenMs = device.lastSeenMs
                )
                _isBusy.value = false
                _bannerMessage.tryEmit("ESP32 লোকাল IP দেওয়া নেই — হার্ডওয়্যার অফলাইনে RTC অনুযায়ী চলছে")
                return@launch
            }

            val statusResult = esp32Client.fetchStatus(device.localIpAddress, device.pairingCode)
            statusResult.onSuccess { hwStatus ->
                val schedules = (schedulesState.value as? UiState.Success)?.data.orEmpty()
                val anc = (ancProfileState.value as? UiState.Success)?.data
                val pushResult = esp32Client.pushSchedulesAndAnc(
                    ipAddress = device.localIpAddress,
                    pairingCode = device.pairingCode,
                    schedules = schedules,
                    ancProfile = anc
                )
                pushResult.onSuccess { summary ->
                    schedules.forEach { s ->
                        repository.updateMedicineSyncStatus(s.slotNumber.toInt(), "SYNCED")
                    }
                    if (anc != null) {
                        repository.saveAncProfile(
                            lmpTimestampMs = anc.lmpTimestampMs,
                            eddTimestampMs = anc.eddTimestampMs,
                            ancDay = anc.ancDay.toInt(),
                            ancMonth = anc.ancMonth.toInt(),
                            ancYear = anc.ancYear.toInt(),
                            notes = anc.notes,
                            syncStatus = "SYNCED"
                        )
                    }
                    repository.pairOrUpdateDevice(
                        deviceId = device.id,
                        deviceName = device.deviceName,
                        hardwareId = device.hardwareId,
                        localIpAddress = device.localIpAddress,
                        pairingCode = device.pairingCode,
                        connectionStatus = "CONNECTED",
                        rtcStatus = hwStatus.rtcStatus,
                        deviceTimeText = hwStatus.deviceTimeText,
                        syncStatus = "SYNCED",
                        lastEventText = summary,
                        lastSeenMs = System.currentTimeMillis()
                    )
                    repository.addSyncLog(device.id, "APP_TO_ESP32", "SUCCESS", summary)
                    repository.addNotificationIfNew(
                        category = "SYNC_SUCCESS",
                        title = "ESP32 সিঙ্ক সম্পন্ন",
                        body = summary,
                        eventKey = "sync_ok_${System.currentTimeMillis() / 60000L}"
                    )
                    _bannerMessage.tryEmit("ESP32 সিঙ্ক সফল হয়েছে")
                }.onFailure { pushErr ->
                    val msg = pushErr.localizedMessage ?: "Sync failed"
                    repository.pairOrUpdateDevice(
                        deviceId = device.id,
                        deviceName = device.deviceName,
                        hardwareId = device.hardwareId,
                        localIpAddress = device.localIpAddress,
                        pairingCode = device.pairingCode,
                        connectionStatus = "DISCONNECTED",
                        rtcStatus = hwStatus.rtcStatus,
                        deviceTimeText = hwStatus.deviceTimeText,
                        syncStatus = "FAILED",
                        lastEventText = msg,
                        lastSeenMs = device.lastSeenMs
                    )
                    repository.addSyncLog(device.id, "APP_TO_ESP32", "FAILED", msg)
                    _bannerMessage.tryEmit("ESP32 সিঙ্ক ব্যর্থ: $msg")
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "ESP32 unreachable on LAN"
                repository.pairOrUpdateDevice(
                    deviceId = device.id,
                    deviceName = device.deviceName,
                    hardwareId = device.hardwareId,
                    localIpAddress = device.localIpAddress,
                    pairingCode = device.pairingCode,
                    connectionStatus = "DISCONNECTED",
                    rtcStatus = "UNKNOWN",
                    deviceTimeText = device.deviceTimeText,
                    syncStatus = "FAILED",
                    lastEventText = msg,
                    lastSeenMs = device.lastSeenMs
                )
                repository.addSyncLog(device.id, "ESP32_TO_APP", "FAILED", msg)
                repository.addNotificationIfNew(
                    category = "DEVICE_DISCONNECTED",
                    title = "ESP32 সংযোগ বিচ্ছিন্ন",
                    body = "${device.deviceName}: $msg",
                    eventKey = "disc_${device.id}_${DateUtils.todayDateKey()}"
                )
                _bannerMessage.tryEmit("ESP32 সংযুক্ত নয় ($msg)")
            }
            _isBusy.value = false
        }
    }

    fun unpairDevice(deviceId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.unpairDevice(deviceId)
            _isBusy.value = false
            result.onSuccess {
                _bannerMessage.tryEmit("ডিভাইস আনপেয়ার করা হয়েছে")
                onComplete()
            }.onFailure { err ->
                _bannerMessage.tryEmit(err.localizedMessage ?: "Failed to unpair")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    private suspend fun syncCurrentStateToEsp32Internal(silentIfNoIp: Boolean) {
        val device = (devicesState.value as? UiState.Success)?.data?.firstOrNull() ?: return
        if (device.localIpAddress.isBlank()) {
            if (!silentIfNoIp) {
                _bannerMessage.tryEmit("ESP32 IP কনফিগার করা হয়নি")
            }
            return
        }
        val schedules = (schedulesState.value as? UiState.Success)?.data.orEmpty()
        val anc = (ancProfileState.value as? UiState.Success)?.data
        val push = esp32Client.pushSchedulesAndAnc(device.localIpAddress, device.pairingCode, schedules, anc)
        push.onSuccess { summary ->
            schedules.forEach { s -> repository.updateMedicineSyncStatus(s.slotNumber.toInt(), "SYNCED") }
            repository.addSyncLog(device.id, "APP_TO_ESP32", "SUCCESS", summary)
        }.onFailure { err ->
            repository.addSyncLog(
                device.id,
                "APP_TO_ESP32",
                "QUEUED",
                "Offline/queued for next ESP32 connection: ${err.localizedMessage ?: "Unreachable"}"
            )
        }
    }

    private fun currentDeviceOrDefault(): String =
        (devicesState.value as? UiState.Success)?.data?.firstOrNull()?.id ?: "cloud_only"

    fun nextMedicineSchedule(schedules: List<MedicineSchedule>, nowMs: Long): MedicineSchedule? {
        val active = schedules.filter { it.active }
        if (active.isEmpty()) return null
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return active.minByOrNull { s ->
            val schedMinutes = s.hour.toInt() * 60 + s.minute.toInt()
            val diff = (schedMinutes - nowMinutes + 1440) % 1440
            if (diff == 0) 1440 else diff
        }
    }

    fun activeReminderSchedule(schedules: List<MedicineSchedule>, history: List<MedicineHistoryEvent>, nowMs: Long): MedicineSchedule? {
        val todayKey = DateUtils.todayDateKey(nowMs)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return schedules.firstOrNull { s ->
            if (!s.active) return@firstOrNull false
            val schedMinutes = s.hour.toInt() * 60 + s.minute.toInt()
            val withinWindow = nowMinutes >= schedMinutes && (nowMinutes - schedMinutes) <= 15
            val alreadyHandled = history.any {
                it.scheduleId == s.id && it.scheduledDateKey == todayKey &&
                    (it.status == "TAKEN" || it.status == "MISSED")
            }
            withinWindow && !alreadyHandled
        }
    }

    private companion object {
        const val TAG = "MomCareVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
