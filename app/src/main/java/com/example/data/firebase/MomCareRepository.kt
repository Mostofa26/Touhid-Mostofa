package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AncProfile
import com.example.data.model.AppNotification
import com.example.data.model.Esp32Device
import com.example.data.model.MedicineHistoryEvent
import com.example.data.model.MedicineSchedule
import com.example.data.model.SyncLog
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MomCareRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.withFirestoreLogging(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- REALTIME SNAPSHOT OBSERVATION ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .withFirestoreLogging(uid, OperationType.GET, docRef.path)
        )
    }

    fun observeMedicineSchedules(userId: String): Flow<List<MedicineSchedule>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("medicineSchedules")
        emitAll(
            colRef.orderBy("slotNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MedicineSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .withFirestoreLogging(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeAncProfile(userId: String): Flow<AncProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val docRef = db.collection("users").document(uid).collection("ancProfiles").document("primary")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(AncProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .withFirestoreLogging(uid, OperationType.GET, docRef.path)
        )
    }

    fun observeMedicineHistory(userId: String): Flow<List<MedicineHistoryEvent>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("medicineHistory")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MedicineHistoryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .withFirestoreLogging(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeDevices(userId: String): Flow<List<Esp32Device>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("devices")
        emitAll(
            colRef.snapshots()
                .map { snap ->
                    snap.toObjects(Esp32Device::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .withFirestoreLogging(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("notifications")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .withFirestoreLogging(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeSyncLogs(userId: String): Flow<List<SyncLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("syncLogs")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SyncLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .withFirestoreLogging(uid, OperationType.LIST, colRef.path)
        )
    }

    // --- MUTATIONS ---

    suspend fun saveUserProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        emergencyContact: String,
        preferredLanguage: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Full name is required" }
            val cleanPhone = phoneNumber.trim().take(30)
            val cleanEmail = email.trim().take(120)
            val cleanEmergency = emergencyContact.trim().take(60)
            val lang = if (preferredLanguage == "en") "en" else "bn"

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("fullName", cleanName)
                    put("email", cleanEmail)
                    put("phoneNumber", cleanPhone)
                    if (cleanEmergency.isNotEmpty()) {
                        put("emergencyContact", cleanEmergency)
                    }
                    put("preferredLanguage", lang)
                    put("notificationsEnabled", notificationsEnabled)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("fullName", cleanName)
                    put("email", cleanEmail)
                    put("phoneNumber", cleanPhone)
                    if (cleanEmergency.isNotEmpty()) {
                        put("emergencyContact", cleanEmergency)
                    }
                    put("preferredLanguage", lang)
                    put("notificationsEnabled", notificationsEnabled)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMedicineSchedule(
        slotNumber: Int,
        medicineName: String,
        hour: Int,
        minute: Int,
        instructions: String,
        active: Boolean,
        syncStatus: String = "PENDING_SYNC"
    ): Result<Unit> {
        require(slotNumber in 1..3) { "Hardware supports only medicine slots 1, 2, or 3" }
        val scheduleId = "slot_$slotNumber"
        var docPath = "users/unknown/medicineSchedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val cleanName = medicineName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Medicine name is required" }
            val cleanHour = hour.coerceIn(0, 23).toLong()
            val cleanMinute = minute.coerceIn(0, 59).toLong()
            val cleanInstructions = instructions.trim().take(200)
            val validSync = if (syncStatus in listOf("PENDING_SYNC", "SYNCED", "SYNC_FAILED")) {
                syncStatus
            } else "PENDING_SYNC"

            val docRef = db.collection("users").document(uid)
                .collection("medicineSchedules").document(scheduleId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "medicineName" to cleanName,
                        "hour" to cleanHour,
                        "minute" to cleanMinute,
                        "instructions" to cleanInstructions,
                        "active" to active,
                        "syncStatus" to validSync,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "slotNumber" to slotNumber.toLong(),
                        "medicineName" to cleanName,
                        "hour" to cleanHour,
                        "minute" to cleanMinute,
                        "instructions" to cleanInstructions,
                        "active" to active,
                        "syncStatus" to validSync,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMedicineActive(slotNumber: Int, active: Boolean): Result<Unit> {
        val scheduleId = "slot_$slotNumber"
        var docPath = "users/unknown/medicineSchedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("medicineSchedules").document(scheduleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
                    "syncStatus" to "PENDING_SYNC",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicineSyncStatus(slotNumber: Int, syncStatus: String): Result<Unit> {
        val scheduleId = "slot_$slotNumber"
        var docPath = "users/unknown/medicineSchedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("medicineSchedules").document(scheduleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "syncStatus" to syncStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicineSchedule(slotNumber: Int): Result<Unit> {
        val scheduleId = "slot_$slotNumber"
        var docPath = "users/unknown/medicineSchedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("medicineSchedules").document(scheduleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAncProfile(
        lmpTimestampMs: Long,
        eddTimestampMs: Long,
        ancDay: Int,
        ancMonth: Int,
        ancYear: Int,
        notes: String,
        syncStatus: String = "PENDING_SYNC"
    ): Result<Unit> {
        var docPath = "users/unknown/ancProfiles/primary"
        return try {
            val uid = requireUserId()
            val validDay = ancDay.coerceIn(1, 31).toLong()
            val validMonth = ancMonth.coerceIn(1, 12).toLong()
            val validYear = ancYear.coerceIn(2026, 2060).toLong()
            val cleanNotes = notes.trim().take(300)

            val docRef = db.collection("users").document(uid)
                .collection("ancProfiles").document("primary")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "lmpTimestampMs" to lmpTimestampMs.coerceAtLeast(0L),
                        "eddTimestampMs" to eddTimestampMs.coerceAtLeast(0L),
                        "ancDay" to validDay,
                        "ancMonth" to validMonth,
                        "ancYear" to validYear,
                        "reminderHour" to 9L,
                        "reminderMinute" to 0L,
                        "notes" to cleanNotes,
                        "syncStatus" to syncStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "lmpTimestampMs" to lmpTimestampMs.coerceAtLeast(0L),
                        "eddTimestampMs" to eddTimestampMs.coerceAtLeast(0L),
                        "ancDay" to validDay,
                        "ancMonth" to validMonth,
                        "ancYear" to validYear,
                        "reminderHour" to 9L,
                        "reminderMinute" to 0L,
                        "notes" to cleanNotes,
                        "syncStatus" to syncStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMedicineEvent(
        schedule: MedicineSchedule,
        dateKey: String,
        status: String,
        confirmationSource: String,
        completedAtMs: Long
    ): Result<Unit> {
        val eventId = "${schedule.id}_$dateKey"
        var docPath = "users/unknown/medicineHistory/$eventId"
        return try {
            val uid = requireUserId()
            require(dateKey.length == 10) { "Date key must be YYYY-MM-DD" }
            val docRef = db.collection("users").document(uid)
                .collection("medicineHistory").document(eventId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "medicineName" to schedule.medicineName.take(80),
                        "scheduledHour" to schedule.hour,
                        "scheduledMinute" to schedule.minute,
                        "status" to status,
                        "confirmationSource" to confirmationSource,
                        "completedAtMs" to completedAtMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "scheduleId" to schedule.id,
                        "slotNumber" to schedule.slotNumber,
                        "medicineName" to schedule.medicineName.take(80),
                        "scheduledDateKey" to dateKey,
                        "scheduledHour" to schedule.hour,
                        "scheduledMinute" to schedule.minute,
                        "status" to status,
                        "confirmationSource" to confirmationSource,
                        "completedAtMs" to completedAtMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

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
    ): Result<Unit> {
        val safeDocId = deviceId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "esp32_primary" }
        var docPath = "users/unknown/devices/$safeDocId"
        return try {
            val uid = requireUserId()
            val cleanName = deviceName.trim().take(60)
            val cleanHwId = hardwareId.trim().take(64)
            val cleanCode = pairingCode.trim().take(32)
            require(cleanName.isNotEmpty() && cleanHwId.length >= 3 && cleanCode.length >= 4) {
                "Invalid device pairing fields"
            }
            val docRef = db.collection("users").document(uid)
                .collection("devices").document(safeDocId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "deviceName" to cleanName,
                        "localIpAddress" to localIpAddress.trim().take(45),
                        "pairingCode" to cleanCode,
                        "connectionStatus" to connectionStatus,
                        "rtcStatus" to rtcStatus,
                        "deviceTimeText" to deviceTimeText.take(40),
                        "syncStatus" to syncStatus,
                        "lastEventText" to lastEventText.take(120),
                        "lastSeenMs" to lastSeenMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to cleanName,
                        "hardwareId" to cleanHwId,
                        "localIpAddress" to localIpAddress.trim().take(45),
                        "pairingCode" to cleanCode,
                        "connectionStatus" to connectionStatus,
                        "rtcStatus" to rtcStatus,
                        "deviceTimeText" to deviceTimeText.take(40),
                        "syncStatus" to syncStatus,
                        "lastEventText" to lastEventText.take(120),
                        "lastSeenMs" to lastSeenMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unpairDevice(deviceId: String): Result<Unit> {
        var docPath = "users/unknown/devices/$deviceId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("devices").document(deviceId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addNotificationIfNew(
        category: String,
        title: String,
        body: String,
        eventKey: String
    ): Result<Unit> {
        val safeId = eventKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        var docPath = "users/unknown/notifications/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("notifications").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to category,
                        "title" to title.trim().take(100),
                        "body" to body.trim().take(300),
                        "eventKey" to eventKey.trim().take(80),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var docPath = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSyncLog(
        deviceId: String,
        direction: String,
        status: String,
        summary: String
    ): Result<Unit> {
        var docPath = "users/unknown/syncLogs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("syncLogs").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "deviceId" to deviceId.take(64).ifBlank { "cloud_only" },
                    "direction" to direction,
                    "status" to status,
                    "summary" to summary.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
