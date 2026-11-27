package com.example.data

import com.example.data.firebase.MomCareRepository
import com.example.data.model.AncProfile
import com.example.data.model.AppNotification
import com.example.data.model.Esp32Device
import com.example.data.model.MedicineHistoryEvent
import com.example.data.model.MedicineSchedule
import com.example.data.model.SyncLog
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface MomCareDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeMedicineSchedules(userId: String): Flow<List<MedicineSchedule>>
    fun observeAncProfile(userId: String): Flow<AncProfile?>
    fun observeMedicineHistory(userId: String): Flow<List<MedicineHistoryEvent>>
    fun observeDevices(userId: String): Flow<List<Esp32Device>>
    fun observeNotifications(userId: String): Flow<List<AppNotification>>
    fun observeSyncLogs(userId: String): Flow<List<SyncLog>>

    suspend fun saveUserProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        emergencyContact: String,
        preferredLanguage: String,
        notificationsEnabled: Boolean
    ): Result<Unit>

    suspend fun saveMedicineSchedule(
        slotNumber: Int,
        medicineName: String,
        hour: Int,
        minute: Int,
        instructions: String,
        active: Boolean,
        syncStatus: String = "PENDING_SYNC"
    ): Result<Unit>

    suspend fun toggleMedicineActive(slotNumber: Int, active: Boolean): Result<Unit>
    suspend fun updateMedicineSyncStatus(slotNumber: Int, syncStatus: String): Result<Unit>
    suspend fun deleteMedicineSchedule(slotNumber: Int): Result<Unit>

    suspend fun saveAncProfile(
        lmpTimestampMs: Long,
        eddTimestampMs: Long,
        ancDay: Int,
        ancMonth: Int,
        ancYear: Int,
        notes: String,
        syncStatus: String = "PENDING_SYNC"
    ): Result<Unit>

    suspend fun recordMedicineEvent(
        schedule: MedicineSchedule,
        dateKey: String,
        status: String,
        confirmationSource: String,
        completedAtMs: Long
    ): Result<Unit>

    suspend fun pairOrUpdateDevice(
        deviceId: String,
        deviceName: String,
        hardwareId: String,
        localIpAddress: String,
        pairingCode: String,
        connectionStatus: String = "DISCONNECTED",
        rtcStatus: String = "UNKNOWN",
        deviceTimeText: String = "",
        syncStatus: String = "PENDING",
        lastEventText: String = "Paired in MomCare app",
        lastSeenMs: Long = 0L
    ): Result<Unit>

    suspend fun unpairDevice(deviceId: String): Result<Unit>

    suspend fun addNotificationIfNew(
        category: String,
        title: String,
        body: String,
        eventKey: String
    ): Result<Unit>

    suspend fun markNotificationRead(notificationId: String): Result<Unit>

    suspend fun addSyncLog(
        deviceId: String,
        direction: String,
        status: String,
        summary: String
    ): Result<Unit>
}

class FirestoreMomCareDataSource(
    private val repo: MomCareRepository
) : MomCareDataSource {
    override fun observeUserProfile(userId: String) = repo.observeUserProfile(userId)
    override fun observeMedicineSchedules(userId: String) = repo.observeMedicineSchedules(userId)
    override fun observeAncProfile(userId: String) = repo.observeAncProfile(userId)
    override fun observeMedicineHistory(userId: String) = repo.observeMedicineHistory(userId)
    override fun observeDevices(userId: String) = repo.observeDevices(userId)
    override fun observeNotifications(userId: String) = repo.observeNotifications(userId)
    override fun observeSyncLogs(userId: String) = repo.observeSyncLogs(userId)

    override suspend fun saveUserProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        emergencyContact: String,
        preferredLanguage: String,
        notificationsEnabled: Boolean
    ) = repo.saveUserProfile(fullName, email, phoneNumber, emergencyContact, preferredLanguage, notificationsEnabled)

    override suspend fun saveMedicineSchedule(
        slotNumber: Int,
        medicineName: String,
        hour: Int,
        minute: Int,
        instructions: String,
        active: Boolean,
        syncStatus: String
    ) = repo.saveMedicineSchedule(slotNumber, medicineName, hour, minute, instructions, active, syncStatus)

    override suspend fun toggleMedicineActive(slotNumber: Int, active: Boolean) =
        repo.toggleMedicineActive(slotNumber, active)

    override suspend fun updateMedicineSyncStatus(slotNumber: Int, syncStatus: String) =
        repo.updateMedicineSyncStatus(slotNumber, syncStatus)

    override suspend fun deleteMedicineSchedule(slotNumber: Int) =
        repo.deleteMedicineSchedule(slotNumber)

    override suspend fun saveAncProfile(
        lmpTimestampMs: Long,
        eddTimestampMs: Long,
        ancDay: Int,
        ancMonth: Int,
        ancYear: Int,
        notes: String,
        syncStatus: String
    ) = repo.saveAncProfile(lmpTimestampMs, eddTimestampMs, ancDay, ancMonth, ancYear, notes, syncStatus)

    override suspend fun recordMedicineEvent(
        schedule: MedicineSchedule,
        dateKey: String,
        status: String,
        confirmationSource: String,
        completedAtMs: Long
    ) = repo.recordMedicineEvent(schedule, dateKey, status, confirmationSource, completedAtMs)

    override suspend fun pairOrUpdateDevice(
        deviceId: String,
        deviceName: String,
        hardwareId: String,
        localIpAddress: String,
        pairingCode: String,
        connectionStatus: String,
        rtcStatus: String,
        deviceTimeText: String,
        syncStatus: String,
        lastEventText: String,
        lastSeenMs: Long
    ) = repo.pairOrUpdateDevice(
        deviceId, deviceName, hardwareId, localIpAddress, pairingCode,
        connectionStatus, rtcStatus, deviceTimeText, syncStatus, lastEventText, lastSeenMs
    )

    override suspend fun unpairDevice(deviceId: String) = repo.unpairDevice(deviceId)

    override suspend fun addNotificationIfNew(
        category: String,
        title: String,
        body: String,
        eventKey: String
    ) = repo.addNotificationIfNew(category, title, body, eventKey)

    override suspend fun markNotificationRead(notificationId: String) =
        repo.markNotificationRead(notificationId)

    override suspend fun addSyncLog(
        deviceId: String,
        direction: String,
        status: String,
        summary: String
    ) = repo.addSyncLog(deviceId, direction, status, summary)
}
