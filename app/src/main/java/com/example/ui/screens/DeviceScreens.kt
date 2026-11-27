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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Esp32Device
import com.example.data.model.MedicineSchedule
import com.example.data.model.SyncLog
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.TealContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceManagementScreen(
    strings: MomCareStrings,
    devices: List<Esp32Device>,
    schedules: List<MedicineSchedule>,
    syncLogs: List<SyncLog>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenPairDevice: () -> Unit,
    onSyncDevice: (Esp32Device) -> Unit,
    onUnpairDevice: (String) -> Unit
) {
    val isBn = strings.isBn
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "ESP32 ডিভাইস ও স্ট্যাটাস" else "ESP32 Device & Status",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (devices.isEmpty()) {
                item {
                    MomCareEmptyStateCard(
                        icon = Icons.Filled.Devices,
                        message = strings.emptyDevice,
                        actionLabel = if (isBn) "ESP32 পেয়ার করুন" else "Pair ESP32 Device",
                        onActionClick = onOpenPairDevice
                    )
                }
            } else {
                items(devices.size) { index ->
                    val dev = devices[index]
                    val isOnline = dev.connectionStatus == "CONNECTED"
                    val lastSeenText = if (dev.lastSeenMs > 0L) {
                        dateFmt.format(Date(dev.lastSeenMs))
                    } else {
                        if (isBn) "এখনো যোগাযোগ হয়নি" else "Never"
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Filled.Sensors else Icons.Filled.SensorsOff,
                                        contentDescription = null,
                                        tint = if (isOnline) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = dev.deviceName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = dev.hardwareId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                StatusPill(
                                    label = if (isOnline) strings.connected else strings.disconnected,
                                    containerColor = if (isOnline) TealContainer else AmberContainer,
                                    contentColor = if (isOnline) OnTealContainer else OnAmberContainer
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            DeviceStatRow(if (isBn) "সর্বশেষ যোগাযোগ" else "Last Seen", lastSeenText)
                            DeviceStatRow(if (isBn) "DS3231 RTC স্ট্যাটাস" else "RTC Status", dev.rtcStatus)
                            DeviceStatRow(
                                if (isBn) "ডিভাইসের সময়" else "Device Time",
                                dev.deviceTimeText.ifBlank { "--" }
                            )
                            DeviceStatRow(
                                if (isBn) "লোকাল IP (LAN)" else "Local LAN IP",
                                dev.localIpAddress.ifBlank { if (isBn) "সেট করা হয়নি" else "Not set" }
                            )
                            DeviceStatRow(if (isBn) "সিঙ্ক স্ট্যাটাস" else "Sync Status", dev.syncStatus)
                            DeviceStatRow(
                                if (isBn) "সক্রিয় ওষুধ স্লট" else "Active Slots",
                                "${schedules.count { it.active }} / 3"
                            )
                            DeviceStatRow(
                                if (isBn) "সর্বশেষ ইভেন্ট" else "Latest Event",
                                dev.lastEventText.ifBlank { "--" }
                            )

                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onSyncDevice(dev) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_esp32_button")
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isBn) "সিঙ্ক ও চেক" else "Check & Sync")
                                }
                                OutlinedButton(
                                    onClick = { onUnpairDevice(dev.id) },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("unpair_esp32_button")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "আনপেয়ার" else "Unpair")
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenPairDevice,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "নতুন ESP32 যোগ / IP আপডেট" else "Pair Another / Update IP")
                    }
                }
            }

            item {
                Text(
                    text = if (isBn) "সাম্প্রতিক সিঙ্ক লগ" else "Synchronization Logs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (syncLogs.isEmpty()) {
                item {
                    MomCareEmptyStateCard(
                        icon = Icons.Filled.Sync,
                        message = strings.emptySyncLogs
                    )
                }
            } else {
                items(syncLogs.size) { idx ->
                    val log = syncLogs[idx]
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = log.direction,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = log.status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (log.status == "SUCCESS") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(text = log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceStatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun DevicePairingScreen(
    strings: MomCareStrings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onPairDevice: (
        deviceName: String,
        hardwareId: String,
        localIpAddress: String,
        pairingCode: String
    ) -> Unit
) {
    val isBn = strings.isBn
    var deviceName by remember { mutableStateOf("MomCare ESP32 Box") }
    var hardwareId by remember { mutableStateOf("ESP32-MOMCARE-01") }
    var localIp by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "ESP32 ডিভাইস পেয়ারিং" else "Pair ESP32 Device",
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isBn) "আপনার ESP32 হার্ডওয়্যারের আইডি ও পেয়ারিং কোড দিয়ে অ্যাকাউন্টের সাথে সংযুক্ত করুন। একই Wi-Fi নেটওয়ার্কে সিঙ্ক করতে লোকাল IP দিন।"
                else "Link your MomCare ESP32 unit to your account. Enter its LAN IP address if connected on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text(if (isBn) "ডিভাইসের নাম *" else "Device Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_device_name")
            )
            OutlinedTextField(
                value = hardwareId,
                onValueChange = { hardwareId = it },
                label = { Text(if (isBn) "হার্ডওয়্যার আইডি *" else "Hardware ID *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_hardware_id")
            )
            OutlinedTextField(
                value = pairingCode,
                onValueChange = { pairingCode = it },
                label = { Text(if (isBn) "পেয়ারিং কোড (কমপক্ষে ৪ অক্ষর) *" else "Pairing Code (min 4 chars) *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_code_input")
            )
            OutlinedTextField(
                value = localIp,
                onValueChange = { localIp = it },
                label = { Text(if (isBn) "ESP32 লোকাল IP (যেমন 192.168.1.50)" else "Local LAN IP (optional, e.g. 192.168.1.50)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pair_ip_input")
            )

            if (errorText != null) {
                Text(
                    text = errorText ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    when {
                        deviceName.isBlank() -> errorText = "Device name is required"
                        hardwareId.trim().length < 3 -> errorText = "Hardware ID must be at least 3 characters"
                        pairingCode.trim().length < 4 -> errorText = "Pairing code must be at least 4 characters"
                        else -> {
                            errorText = null
                            onPairDevice(deviceName, hardwareId, localIp, pairingCode)
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("pair_submit_button")
            ) {
                Text(if (isBn) "ডিভাইস সংযুক্ত করুন" else "Pair Device")
            }
        }
    }
}
