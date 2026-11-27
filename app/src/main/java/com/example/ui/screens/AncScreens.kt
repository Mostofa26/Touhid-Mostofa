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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PregnantWoman
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AncProfile
import com.example.data.model.DateUtils
import com.example.data.model.SyncStatus
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.TealContainer
import java.util.Calendar
import java.util.TimeZone

@Composable
fun AncDashboardScreen(
    strings: MomCareStrings,
    ancProfile: AncProfile?,
    currentTimeMs: Long,
    hasPairedDevice: Boolean,
    onSetupOrEditAnc: () -> Unit,
    onOpenAncReminder: () -> Unit,
    onSyncWithEsp32: () -> Unit
) {
    val isBn = strings.isBn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (ancProfile == null) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.PregnantWoman,
                    message = strings.emptyAnc,
                    actionLabel = if (isBn) "ANC তথ্য সেটআপ করুন" else "Set Up ANC Care",
                    onActionClick = onSetupOrEditAnc
                )
            }
        } else {
            val daysUntil = ancProfile.daysUntilAnc(currentTimeMs)
            val weekDay = ancProfile.pregnancyWeekAndDay(currentTimeMs)
            val syncEnum = SyncStatus.fromRaw(ancProfile.syncStatus)

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "গর্ভাবস্থার বর্তমান অবস্থা" else "Pregnancy Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                label = if (isBn) syncEnum.labelBn else syncEnum.labelEn,
                                containerColor = if (syncEnum == SyncStatus.SYNCED) TealContainer else AmberContainer,
                                contentColor = if (syncEnum == SyncStatus.SYNCED) OnTealContainer else OnAmberContainer
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        if (weekDay != null) {
                            Text(
                                text = if (isBn) "${weekDay.first} সপ্তাহ ${weekDay.second} দিন"
                                else "Week ${weekDay.first}, Day ${weekDay.second}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = if (isBn) "LMP তারিখ সেট করা হয়নি" else "LMP date not set",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (isBn) "LMP (শুরুর তারিখ): ${DateUtils.formatDateDdMmYyyy(ancProfile.lmpTimestampMs)}"
                            else "LMP Start Date: ${DateUtils.formatDateDdMmYyyy(ancProfile.lmpTimestampMs)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isBn) "সম্ভাব্য ডেলিভারির তারিখ (EDD): ${DateUtils.formatDateDdMmYyyy(ancProfile.eddTimestampMs)}"
                            else "Expected Delivery (EDD): ${DateUtils.formatDateDdMmYyyy(ancProfile.eddTimestampMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = if (isBn) "পরবর্তী এএনসি (ANC) চেকআপ ও হার্ডওয়্যার অ্যালার্ট"
                            else "Next ANC Visit & Hardware Alert",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = ancProfile.formattedAncDate(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                daysUntil == 0L -> if (isBn) "আজ ANC চেকআপ! ESP32 সকাল ৯:০০ টায় অ্যালার্ম ও ভয়েস প্লে করবে।"
                                else "ANC visit is TODAY! ESP32 triggers 9:00 AM alert + voice."
                                daysUntil == 1L -> if (isBn) "আগামীকাল ANC চেকআপ! সকাল ৯:০০ টায় রিমাইন্ডার সক্রিয় হবে।"
                                else "ANC visit is TOMORROW! ESP32 triggers 9:00 AM alert + voice."
                                daysUntil > 1L -> if (isBn) "$daysUntil দিন বাকি • চেকআপের আগের দিন ও নির্ধারিত দিনে সকাল ৯:০০ টায় রিমাইন্ডার"
                                else "$daysUntil days remaining • 9:00 AM alerts on day-before & visit day"
                                else -> if (isBn) "নির্ধারিত তারিখ অতিক্রম হয়েছে — নতুন ANC তারিখ সেট করুন"
                                else "Visit date has passed — please update next ANC visit date"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (ancProfile.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = ancProfile.notes,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSetupOrEditAnc,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_anc_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.edit)
                            }
                            OutlinedButton(
                                onClick = onOpenAncReminder,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "রিমাইন্ডার" else "Reminder")
                            }
                        }
                        if (hasPairedDevice) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onSyncWithEsp32,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.syncNow)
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
fun AncSetupScreen(
    strings: MomCareStrings,
    existing: AncProfile?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        lmpTimestampMs: Long,
        ancDay: Int,
        ancMonth: Int,
        ancYear: Int,
        notes: String
    ) -> Unit
) {
    val isBn = strings.isBn
    var lmpMs by remember(existing) { mutableLongStateOf(existing?.lmpTimestampMs ?: 0L) }
    var ancDay by remember(existing) { mutableIntStateOf(existing?.ancDay?.toInt() ?: 1) }
    var ancMonth by remember(existing) { mutableIntStateOf(existing?.ancMonth?.toInt() ?: 12) }
    var ancYear by remember(existing) { mutableIntStateOf(existing?.ancYear?.toInt() ?: 2026) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    var showLmpPicker by remember { mutableStateOf(false) }
    var showAncPicker by remember { mutableStateOf(false) }

    val eddMs = DateUtils.calculateEddFromLmp(lmpMs)

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "ANC তথ্য ও তারিখ সেটআপ" else "ANC Care Setup",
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
            Card(
                shape = RoundedCornerShape(16.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "শেষ মাসিকের প্রথম দিন (LMP)" else "Pregnancy Start / LMP Date",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = if (lmpMs > 0L) DateUtils.formatDateDdMmYyyy(lmpMs) else "--/--/----",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (eddMs > 0L) {
                            Text(
                                text = "EDD: ${DateUtils.formatDateDdMmYyyy(eddMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Button(
                        onClick = { showLmpPicker = true },
                        modifier = Modifier.testTag("pick_lmp_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "নির্বাচন" else "Pick")
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "পরবর্তী ANC ভিজিটের তারিখ (ESP32)" else "Next ANC Reminder Date (ESP32)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "%02d/%02d/%04d".format(ancDay, ancMonth, ancYear),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isBn) "সকাল ৯:০০ টায় আজ ও আগামীকালের অ্যালার্ট"
                            else "Triggers 9:00 AM today/tomorrow alerts on ESP32",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAncPicker = true },
                        modifier = Modifier.testTag("pick_anc_date_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "তারিখ দিন" else "Set Date")
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (isBn) "ক্লিনিক / ডাক্তার নোট (ঐচ্ছিক)" else "Clinic / Visit Notes (Optional)") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("anc_notes_input")
            )

            Button(
                onClick = { onSave(lmpMs, ancDay, ancMonth, ancYear, notes) },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_anc_button")
            ) {
                Text(strings.save)
            }
        }
    }

    if (showLmpPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (lmpMs > 0L) lmpMs else System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showLmpPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { lmpMs = it }
                        showLmpPicker = false
                    }
                ) { Text(if (isBn) "নিশ্চিত" else "Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showLmpPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showAncPicker) {
        val initCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(ancYear, ancMonth - 1, ancDay, 12, 0, 0)
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initCal.timeInMillis
        )
        DatePickerDialog(
            onDismissRequest = { showAncPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            ancDay = cal.get(Calendar.DAY_OF_MONTH)
                            ancMonth = cal.get(Calendar.MONTH) + 1
                            ancYear = cal.get(Calendar.YEAR).coerceIn(2026, 2060)
                        }
                        showAncPicker = false
                    }
                ) { Text(if (isBn) "নিশ্চিত" else "Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showAncPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun AncReminderScreen(
    strings: MomCareStrings,
    ancProfile: AncProfile?,
    currentTimeMs: Long,
    onBack: () -> Unit,
    onEditAnc: () -> Unit
) {
    val isBn = strings.isBn
    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "ANC রিমাইন্ডার বিবরণ" else "ANC Reminder",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (ancProfile == null) {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.PregnantWoman,
                    message = strings.emptyAnc,
                    actionLabel = if (isBn) "ANC সেটআপ করুন" else "Set Up ANC",
                    onActionClick = onEditAnc
                )
            } else {
                val days = ancProfile.daysUntilAnc(currentTimeMs)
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
                            imageVector = Icons.Filled.PregnantWoman,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = when {
                                days == 0L -> if (isBn) "আজ আপনার ANC ভিজিট!" else "ANC VISIT TODAY!"
                                days == 1L -> if (isBn) "আগামীকাল আপনার ANC ভিজিট" else "ANC VISIT TOMORROW"
                                else -> if (isBn) "নির্ধারিত ANC ভিজিট" else "Scheduled ANC Visit"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ancProfile.formattedAncDate(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isBn) "হার্ডওয়্যার রিমাইন্ডার সময়: সকাল ০৯:০০ AM (LCD + Buzzer + ISD1820 Voice)"
                            else "Hardware Alert Time: 09:00 AM (LCD + Buzzer + ISD1820 Voice)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Button(
                    onClick = onEditAnc,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isBn) "পরবর্তী ANC তারিখ পরিবর্তন করুন" else "Update Next ANC Date")
                }
            }
        }
    }
}
