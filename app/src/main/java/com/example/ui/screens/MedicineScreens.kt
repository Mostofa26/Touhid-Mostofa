package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DateUtils
import com.example.data.model.MedicineSchedule
import com.example.data.model.SyncStatus
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.TealContainer

@Composable
fun MedicineSchedulesScreen(
    strings: MomCareStrings,
    schedules: List<MedicineSchedule>,
    hasPairedDevice: Boolean,
    onAddOrEditSlot: (Int) -> Unit,
    onToggleSlot: (MedicineSchedule, Boolean) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onSyncWithEsp32: () -> Unit,
    onOpenReminder: (Int) -> Unit
) {
    val isBn = strings.isBn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isBn) "ESP32 হার্ডওয়্যার ৩-স্লট সময়সূচি" else "ESP32 3-Slot Medicine System",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isBn) "MomCare_Reminder-1.ino হার্ডওয়্যার সর্বোচ্চ ৩টি দৈনিক ওষুধের সময়সূচি (Slot 1, 2, 3) সাপোর্ট করে।"
                        else "Your ESP32 firmware supports strictly 3 daily medicine slots (Slot 1, 2, and 3) stored in Preferences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasPairedDevice) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onSyncWithEsp32,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sync_schedules_esp32_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.syncNow)
                        }
                    }
                }
            }
        }

        if (schedules.isEmpty()) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.Medication,
                    message = strings.emptyMedicines
                )
            }
        }

        items(3) { index ->
            val slot = index + 1
            val schedule = schedules.firstOrNull { it.slotNumber.toInt() == slot }

            if (schedule == null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Slot $slot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) "খালি স্লট — ওষুধ যোগ করুন" else "Empty hardware slot",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onAddOrEditSlot(slot) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_slot_${slot}_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "যোগ করুন" else "Add")
                        }
                    }
                }
            } else {
                val syncEnum = SyncStatus.fromRaw(schedule.syncStatus)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Slot $slot • ${schedule.medicineName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = schedule.formattedTime12h(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Switch(
                                checked = schedule.active,
                                onCheckedChange = { onToggleSlot(schedule, it) },
                                modifier = Modifier.testTag("toggle_slot_${slot}_switch")
                            )
                        }
                        if (schedule.instructions.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = schedule.instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = if (isBn) syncEnum.labelBn else syncEnum.labelEn,
                                containerColor = if (syncEnum == SyncStatus.SYNCED) TealContainer else AmberContainer,
                                contentColor = if (syncEnum == SyncStatus.SYNCED) OnTealContainer else OnAmberContainer
                            )
                            Row {
                                TextButton(onClick = { onOpenReminder(slot) }) {
                                    Text(if (isBn) "গ্রহণ" else "Log")
                                }
                                IconButton(
                                    onClick = { onAddOrEditSlot(slot) },
                                    modifier = Modifier.testTag("edit_slot_${slot}_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Slot $slot")
                                }
                                IconButton(
                                    onClick = { onDeleteSlot(slot) },
                                    modifier = Modifier.testTag("delete_slot_${slot}_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete Slot $slot",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMedicineSlotScreen(
    strings: MomCareStrings,
    slotNumber: Int,
    existing: MedicineSchedule?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        slotNumber: Int,
        medicineName: String,
        hour: Int,
        minute: Int,
        instructions: String,
        active: Boolean
    ) -> Unit
) {
    val isBn = strings.isBn
    val defaultHour = existing?.hour?.toInt() ?: (8 + (slotNumber - 1) * 6).coerceIn(0, 23)
    val defaultMin = existing?.minute?.toInt() ?: 0

    var medicineName by remember(existing, slotNumber) { mutableStateOf(existing?.medicineName ?: "") }
    var instructions by remember(existing, slotNumber) { mutableStateOf(existing?.instructions ?: "") }
    var active by remember(existing, slotNumber) { mutableStateOf(existing?.active ?: true) }
    var hour by remember(existing, slotNumber) { mutableIntStateOf(defaultHour) }
    var minute by remember(existing, slotNumber) { mutableIntStateOf(defaultMin) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (existing == null) {
                    if (isBn) "স্লট $slotNumber: ওষুধ যোগ করুন" else "Add Medicine (Slot $slotNumber)"
                } else {
                    if (isBn) "স্লট $slotNumber সম্পাদনা" else "Edit Slot $slotNumber"
                },
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = medicineName,
                onValueChange = { medicineName = it },
                label = { Text(if (isBn) "ওষুধের নাম *" else "Medicine Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("med_name_input")
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isBn) "নির্ধারিত সময় (ESP32 RTC)" else "Scheduled Time",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateUtils.formatTime12h(hour, minute),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { showTimeDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("pick_medicine_time_button")
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "সময় পরিবর্তন" else "Change Time")
                    }
                }
            }

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text(if (isBn) "নির্দেশনা (যেমন: খাওয়ার পর)" else "Instructions (e.g. After meal)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("med_instructions_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "রিমাইন্ডার সক্রিয় রাখুন" else "Schedule Active",
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(checked = active, onCheckedChange = { active = it })
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (medicineName.isBlank()) {
                        validationError = if (isBn) "ওষুধের নাম লিখুন।" else "Please enter medicine name."
                    } else {
                        validationError = null
                        onSave(slotNumber, medicineName, hour, minute, instructions, active)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_medicine_button")
            ) {
                Text(strings.save)
            }
        }
    }

    if (showTimeDialog) {
        val timeState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text(if (isBn) "ওষুধের সময় নির্বাচন করুন" else "Select Medicine Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        hour = timeState.hour
                        minute = timeState.minute
                        showTimeDialog = false
                    }
                ) {
                    Text(if (isBn) "নিশ্চিত" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun MedicineReminderScreen(
    strings: MomCareStrings,
    schedule: MedicineSchedule?,
    onBack: () -> Unit,
    onMarkTaken: (MedicineSchedule) -> Unit,
    onMarkMissed: (MedicineSchedule) -> Unit
) {
    val isBn = strings.isBn
    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "ওষুধের রিমাইন্ডার" else "Medicine Reminder",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        if (schedule == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.Medication,
                    message = strings.emptyMedicines
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Dose ${schedule.slotNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = schedule.medicineName,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = schedule.formattedTime12h(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (schedule.instructions.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = schedule.instructions,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Text(
                    text = if (isBn) "ESP32 বক্সে OK বাটন (Pin 14) চাপলে অথবা নিচে নিশ্চিত করলে অ্যালার্ম বন্ধ হবে এবং ইতিহাস সংরক্ষিত হবে।"
                    else "Confirm below or press the OK button (Pin 14) on your ESP32 box to record intake.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { onMarkTaken(schedule); onBack() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("reminder_taken_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "ওষুধ খেয়েছি (Taken)" else "Mark as Taken")
                }

                OutlinedButton(
                    onClick = { onMarkMissed(schedule); onBack() },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("reminder_missed_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "মিস হয়েছে (Missed)" else "Mark as Missed")
                }
            }
        }
    }
}
