package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PregnantWoman
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AncProfile
import com.example.data.model.ConfirmationSource
import com.example.data.model.DateUtils
import com.example.data.model.Esp32Device
import com.example.data.model.HistoryStatus
import com.example.data.model.MedicineHistoryEvent
import com.example.data.model.MedicineSchedule
import com.example.data.model.UserProfile
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.NotificationPermissionBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.MagentaHeroEnd
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.PlumDeep
import com.example.ui.theme.TealContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    strings: MomCareStrings,
    userProfile: UserProfile?,
    currentTimeMs: Long,
    schedules: List<MedicineSchedule>,
    ancProfile: AncProfile?,
    history: List<MedicineHistoryEvent>,
    devices: List<Esp32Device>,
    nextSchedule: MedicineSchedule?,
    activeReminderSchedule: MedicineSchedule?,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onMarkMedicineTaken: (MedicineSchedule) -> Unit,
    onMarkMedicineMissed: (MedicineSchedule) -> Unit,
    onOpenMedicineReminder: (Int) -> Unit,
    onOpenMedicines: () -> Unit,
    onOpenAnc: () -> Unit,
    onOpenAncReminder: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val isBn = strings.isBn
    val todayKey = DateUtils.todayDateKey(currentTimeMs)
    val dateFormat = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
    val timeFormat = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    val formattedDate = dateFormat.format(Date(currentTimeMs))
    val formattedTime = timeFormat.format(Date(currentTimeMs))

    val activeSchedules = schedules.filter { it.active }
    val todayEvents = history.filter { it.scheduledDateKey == todayKey }
    val completedToday = activeSchedules.count { sched ->
        todayEvents.any { it.scheduleId == sched.id && it.status == "TAKEN" }
    }
    val remainingToday = (activeSchedules.size - completedToday).coerceAtLeast(0)
    val progress = if (activeSchedules.isEmpty()) 0f else completedToday.toFloat() / activeSchedules.size.toFloat()

    val primaryDevice = devices.firstOrNull()
    val isConnected = primaryDevice?.connectionStatus == "CONNECTED"
    val ancDays = ancProfile?.daysUntilAnc(currentTimeMs)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasNotificationPermission) {
            item {
                NotificationPermissionBanner(
                    isBn = isBn,
                    onRequestPermission = onRequestNotificationPermission
                )
            }
        }

        // Hero Greeting & Live Clock Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(PlumDeep, MagentaHeroEnd)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = if (isBn) "স্বাগতম, ${userProfile?.fullName?.ifBlank { "মা" } ?: "মা"}"
                            else "Hello, ${userProfile?.fullName?.ifBlank { "Mom" } ?: "Mom"}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(onClick = onOpenDevices)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isConnected) Icons.Filled.Sensors else Icons.Filled.SensorsOff,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            primaryDevice == null -> strings.emptyDevice
                                            isConnected -> strings.connected
                                            else -> strings.disconnected
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Reminder Alert (if a medicine time is currently active within 15 min)
        if (activeReminderSchedule != null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMedicineReminder(activeReminderSchedule.slotNumber.toInt()) }
                        .testTag("active_medicine_alert_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isBn) "এখন ওষুধ গ্রহণের সময়! (ডোজ ${activeReminderSchedule.slotNumber})"
                                else "Medicine Reminder Active (Slot ${activeReminderSchedule.slotNumber})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${activeReminderSchedule.medicineName} • ${activeReminderSchedule.formattedTime12h()}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onMarkMedicineTaken(activeReminderSchedule) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_mark_taken_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "খেয়েছি" else "Taken")
                            }
                            OutlinedButton(
                                onClick = { onMarkMedicineMissed(activeReminderSchedule) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_mark_missed_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "মিস" else "Missed")
                            }
                        }
                    }
                }
            }
        }

        // Next Medicine & Today's Progress Row (Strictly computed from real data)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenMedicines)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isBn) "পরবর্তী ওষুধ" else "Next Medicine",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = nextSchedule?.formattedTime12h() ?: "--:--",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = nextSchedule?.medicineName ?: (if (isBn) "কোনো সক্রিয় স্লট নেই" else "No active slot"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenMedicines)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isBn) "আজকের অগ্রগতি" else "Today's Progress",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "$completedToday / ${activeSchedules.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isBn) "সম্পন্ন: $completedToday • বাকি: $remainingToday"
                            else "Done: $completedToday • Left: $remainingToday",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Today's Medicine Schedule Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "আজকের ওষুধের সময়সূচি (৩টি স্লট)" else "Today's Medicine Schedule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenMedicines) {
                    Text(if (isBn) "সব দেখুন" else "Manage")
                }
            }
        }

        if (schedules.isEmpty()) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.Medication,
                    message = strings.emptyMedicines,
                    actionLabel = if (isBn) "ওষুধ যোগ করুন" else "Add Medicine",
                    onActionClick = onOpenMedicines
                )
            }
        } else {
            items(schedules.size) { index ->
                val sched = schedules[index]
                val eventToday = todayEvents.firstOrNull { it.scheduleId == sched.id }
                val statusEnum = HistoryStatus.fromRaw(eventToday?.status)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMedicineReminder(sched.slotNumber.toInt()) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Slot ${sched.slotNumber} • ${sched.medicineName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${sched.formattedTime12h()}${if (sched.instructions.isNotBlank()) " • ${sched.instructions}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        when {
                            !sched.active -> StatusPill(
                                label = if (isBn) "নিষ্ক্রিয়" else "Paused",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            eventToday != null -> StatusPill(
                                label = if (isBn) statusEnum.labelBn else statusEnum.labelEn,
                                containerColor = if (statusEnum == HistoryStatus.TAKEN) TealContainer else AmberContainer,
                                contentColor = if (statusEnum == HistoryStatus.TAKEN) OnTealContainer else OnAmberContainer
                            )
                            else -> TextButton(onClick = { onMarkMedicineTaken(sched) }) {
                                Text(if (isBn) "খেয়েছি" else "Take")
                            }
                        }
                    }
                }
            }
        }

        // Upcoming ANC Reminder Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "আসন্ন এএনসি (ANC) রিমাইন্ডার" else "Upcoming ANC Reminder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenAnc) {
                    Text(if (isBn) "বিস্তারিত" else "View")
                }
            }
        }

        if (ancProfile == null) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.PregnantWoman,
                    message = strings.emptyAnc,
                    actionLabel = if (isBn) "ANC তথ্য যোগ করুন" else "Set Up ANC",
                    onActionClick = onOpenAnc
                )
            }
        } else {
            item {
                val weekDay = ancProfile.pregnancyWeekAndDay(currentTimeMs)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAncReminder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "পরবর্তী ANC ভিজিট" else "Next ANC Visit",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val badgeText = when (ancDays) {
                                0L -> if (isBn) "আজ সকাল ৯টা" else "Today 9:00 AM"
                                1L -> if (isBn) "আগামীকাল ৯টা" else "Tomorrow 9:00 AM"
                                else -> if (isBn) "${ancDays ?: 0} দিন বাকি" else "${ancDays ?: 0} days left"
                            }
                            StatusPill(
                                label = badgeText,
                                containerColor = if (ancDays == 0L || ancDays == 1L) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ancProfile.formattedAncDate(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (weekDay != null) {
                            Text(
                                text = if (isBn) "গর্ভাবস্থা: ${weekDay.first} সপ্তাহ ${weekDay.second} দিন"
                                else "Pregnancy: Week ${weekDay.first}, Day ${weekDay.second}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Recent Medicine History Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "সাম্প্রতিক ওষুধের ইতিহাস" else "Recent Medicine History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenHistory) {
                    Text(if (isBn) "ইতিহাস দেখুন" else "All History")
                }
            }
        }

        if (history.isEmpty()) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.History,
                    message = strings.emptyHistory
                )
            }
        } else {
            val recent = history.take(3)
            items(recent.size) { idx ->
                val item = recent[idx]
                val statusEnum = HistoryStatus.fromRaw(item.status)
                val sourceEnum = ConfirmationSource.fromRaw(item.confirmationSource)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.medicineName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${item.scheduledDateKey} • ${DateUtils.formatTime12h(item.scheduledHour.toInt(), item.scheduledMinute.toInt())} • ${if (isBn) sourceEnum.labelBn else sourceEnum.labelEn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (isBn) statusEnum.labelBn else statusEnum.labelEn,
                            containerColor = if (statusEnum == HistoryStatus.TAKEN) TealContainer else AmberContainer,
                            contentColor = if (statusEnum == HistoryStatus.TAKEN) OnTealContainer else OnAmberContainer
                        )
                    }
                }
            }
        }
    }
}
