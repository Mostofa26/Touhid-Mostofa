package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ConfirmationSource
import com.example.data.model.DateUtils
import com.example.data.model.HistoryStatus
import com.example.data.model.MedicineHistoryEvent
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.TealContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class HistoryRangeFilter(val labelBn: String, val labelEn: String) {
    TODAY("আজ", "Today"),
    WEEK("সপ্তাহ", "Weekly"),
    MONTH("মাস", "Monthly"),
    ALL("সব", "All")
}

private enum class HistoryStatusFilter(val labelBn: String, val labelEn: String) {
    ALL("সব", "All"),
    TAKEN("গৃহীত", "Taken"),
    MISSED("মিস", "Missed"),
    PENDING("বাকি", "Pending")
}

@Composable
fun MedicineHistoryScreen(
    strings: MomCareStrings,
    history: List<MedicineHistoryEvent>,
    currentTimeMs: Long
) {
    val isBn = strings.isBn
    var rangeFilter by remember { mutableStateOf(HistoryRangeFilter.ALL) }
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }

    val todayKey = DateUtils.todayDateKey(currentTimeMs)
    val filtered = remember(history, rangeFilter, statusFilter, todayKey, currentTimeMs) {
        history.filter { ev ->
            val createdMs = ev.createdAt?.toDate()?.time ?: currentTimeMs
            val ageDays = TimeUnit.MILLISECONDS.toDays((currentTimeMs - createdMs).coerceAtLeast(0L))
            val matchesRange = when (rangeFilter) {
                HistoryRangeFilter.TODAY -> ev.scheduledDateKey == todayKey
                HistoryRangeFilter.WEEK -> ageDays <= 7
                HistoryRangeFilter.MONTH -> ageDays <= 30
                HistoryRangeFilter.ALL -> true
            }
            val matchesStatus = when (statusFilter) {
                HistoryStatusFilter.ALL -> true
                HistoryStatusFilter.TAKEN -> ev.status == "TAKEN"
                HistoryStatusFilter.MISSED -> ev.status == "MISSED"
                HistoryStatusFilter.PENDING -> ev.status == "PENDING" || ev.status == "REMINDER_ACTIVE"
            }
            matchesRange && matchesStatus
        }
    }

    val completionFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryRangeFilter.entries.forEach { rf ->
                        FilterChip(
                            selected = rangeFilter == rf,
                            onClick = { rangeFilter = rf },
                            label = { Text(if (isBn) rf.labelBn else rf.labelEn) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryStatusFilter.entries.forEach { sf ->
                        FilterChip(
                            selected = statusFilter == sf,
                            onClick = { statusFilter = sf },
                            label = { Text(if (isBn) sf.labelBn else sf.labelEn) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                MomCareEmptyStateCard(
                    icon = Icons.Filled.History,
                    message = strings.emptyHistory
                )
            }
        } else {
            items(filtered.size) { index ->
                val event = filtered[index]
                val statusEnum = HistoryStatus.fromRaw(event.status)
                val sourceEnum = ConfirmationSource.fromRaw(event.confirmationSource)
                val completedText = if (event.completedAtMs > 0L) {
                    completionFormat.format(Date(event.completedAtMs))
                } else null

                Card(
                    shape = RoundedCornerShape(18.dp),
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
                                    text = "Slot ${event.slotNumber} • ${event.medicineName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${event.scheduledDateKey} • ${DateUtils.formatTime12h(event.scheduledHour.toInt(), event.scheduledMinute.toInt())}",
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
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                append(if (isBn) "নিশ্চিতকরণ: ${sourceEnum.labelBn}" else "Source: ${sourceEnum.labelEn}")
                                if (completedText != null) {
                                    append(if (isBn) " • সময়: $completedText" else " • Completed: $completedText")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
