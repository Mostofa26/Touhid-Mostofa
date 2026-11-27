package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.UserProfile
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareEmptyStateCard
import com.example.ui.components.SubScreenTopBar

@Composable
fun NotificationsScreen(
    strings: MomCareStrings,
    notifications: List<AppNotification>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    val isBn = strings.isBn
    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "নোটিফিকেশন" else "Notifications",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notifications.isEmpty()) {
                item {
                    MomCareEmptyStateCard(
                        icon = Icons.Filled.Notifications,
                        message = strings.emptyNotifications
                    )
                }
            } else {
                items(notifications.size) { index ->
                    val notif = notifications[index]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.read) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!notif.read) onMarkRead(notif.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = notif.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(text = notif.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserProfileScreen(
    strings: MomCareStrings,
    userProfile: UserProfile?,
    authEmail: String,
    isBusy: Boolean,
    onSaveProfile: (
        fullName: String,
        email: String,
        phoneNumber: String,
        emergencyContact: String,
        preferredLanguage: String,
        notificationsEnabled: Boolean
    ) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onSignOut: () -> Unit
) {
    val isBn = strings.isBn
    var fullName by remember(userProfile) { mutableStateOf(userProfile?.fullName ?: "") }
    var phone by remember(userProfile) { mutableStateOf(userProfile?.phoneNumber ?: "") }
    var emergency by remember(userProfile) { mutableStateOf(userProfile?.emergencyContact ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBn) "ব্যবহারকারীর প্রোফাইল" else "Account Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = authEmail.ifBlank { userProfile?.email ?: "" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (isBn) "পূর্ণ নাম" else "Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(if (isBn) "মোবাইল নম্বর" else "Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergency,
                    onValueChange = { emergency = it },
                    label = { Text(if (isBn) "জরুরি যোগাযোগ" else "Emergency Contact") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (fullName.isNotBlank()) {
                            onSaveProfile(
                                fullName,
                                authEmail.ifBlank { userProfile?.email ?: "" },
                                phone,
                                emergency,
                                userProfile?.preferredLanguage ?: "bn",
                                userProfile?.notificationsEnabled ?: true
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                ) {
                    Text(strings.save)
                }
            }
        }

        ProfileNavRow(
            icon = Icons.Filled.Devices,
            title = if (isBn) "ESP32 ডিভাইস ম্যানেজমেন্ট ও স্ট্যাটাস" else "ESP32 Device Management & Status",
            onClick = onOpenDevices
        )
        ProfileNavRow(
            icon = Icons.Filled.Notifications,
            title = if (isBn) "নোটিফিকেশন ইনবক্স" else "Notifications",
            onClick = onOpenNotifications
        )
        ProfileNavRow(
            icon = Icons.Filled.Settings,
            title = if (isBn) "অ্যাপ সেটিংস (ভাষা ও অ্যালার্ট)" else "Settings (Language & Alerts)",
            onClick = onOpenSettings
        )
        ProfileNavRow(
            icon = Icons.AutoMirrored.Filled.Help,
            title = if (isBn) "সহায়তা ও ESP32 হার্ডওয়্যার গাইড" else "Help & ESP32 Hardware Guide",
            onClick = onOpenHelp
        )

        Spacer(Modifier.height(4.dp))

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "সাইন আউট করুন" else "Sign Out")
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(text = title, style = MaterialTheme.typography.titleSmall)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun SettingsScreen(
    strings: MomCareStrings,
    userProfile: UserProfile?,
    authEmail: String,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onUpdateSettings: (preferredLanguage: String, notificationsEnabled: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val isBn = strings.isBn
    val currentLang = userProfile?.preferredLanguage ?: "bn"
    val notifEnabled = userProfile?.notificationsEnabled ?: true

    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "সেটিংস" else "Settings",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isBn) "অ্যাপের ভাষা / App Language" else "App Language",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = currentLang == "bn",
                            onClick = { onUpdateSettings("bn", notifEnabled) },
                            label = { Text("বাংলা") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = currentLang == "en",
                            onClick = { onUpdateSettings("en", notifEnabled) },
                            label = { Text("English") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                text = if (isBn) "মোবাইল রিমাইন্ডার নোটিফিকেশন" else "Mobile Reminder Notifications",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (hasNotificationPermission) {
                                    if (isBn) "সিস্টেম অনুমতি চালু আছে" else "Android permission granted"
                                } else {
                                    if (isBn) "সিস্টেম অনুমতি বন্ধ আছে" else "Android permission needed"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notifEnabled,
                            onCheckedChange = { onUpdateSettings(currentLang, it) }
                        )
                    }
                    if (!hasNotificationPermission) {
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRequestNotificationPermission) {
                            Text(if (isBn) "অনুমতি চালু করুন" else "Grant Notification Permission")
                        }
                    }
                }
            }

            Text(
                text = "Signed in as: ${authEmail.ifBlank { userProfile?.email ?: "" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HelpSupportScreen(
    strings: MomCareStrings,
    onBack: () -> Unit
) {
    val isBn = strings.isBn
    Scaffold(
        topBar = {
            SubScreenTopBar(
                title = if (isBn) "সহায়তা ও ESP32 গাইড" else "Help & Hardware Guide",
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
            HelpCard(
                title = if (isBn) "MomCare ESP32 হার্ডওয়্যার বাটন" else "ESP32 Physical Buttons",
                body = if (isBn) {
                    "• MODE (Pin 32): সেটিংস মেনুতে যান অথবা পরবর্তী মেনুতে স্কিপ করুন।\n" +
                    "• UP (Pin 33): ঘড়ি, তারিখ, ওষুধের সময় বা ANC তারিখ বাড়ান।\n" +
                    "• OK (Pin 14): সক্রিয় অ্যালার্ম বন্ধ করুন অথবা পরবর্তী ফিল্ডে সেভ করুন।"
                } else {
                    "• MODE (Pin 32): Enter settings menu or skip to next screen.\n" +
                    "• UP (Pin 33): Increment selected hour/minute/date field.\n" +
                    "• OK (Pin 14): Stop active alarm or confirm & save setting."
                }
            )
            HelpCard(
                title = if (isBn) "অফলাইন নির্ভরযোগ্যতা (DS3231 RTC)" else "Offline Reliability",
                body = if (isBn) {
                    "ইন্টারনেট না থাকলেও ESP32 বক্সটি DS3231 RTC, 20×4 LCD, Buzzer (Pin 25), LED (Pin 27) এবং ISD1820 ভয়েস মডিউল (Pin 13) দিয়ে নির্ধারিত ৩টি ওষুধ ও সকাল ৯:০০ টার ANC রিমাইন্ডার চালাতে থাকবে।"
                } else {
                    "Even without Wi-Fi or internet, your ESP32 hardware runs autonomously using DS3231 RTC, Preferences flash storage, 20x4 I2C LCD, Buzzer, LED, and ISD1820 voice playback."
                }
            )
            HelpCard(
                title = if (isBn) "লোকাল Wi-Fi HTTP সিঙ্ক প্রোটোকল" else "ESP32 Local LAN Sync Endpoints",
                body = "GET /api/status — returns hardwareId, rtcStatus, deviceTime, activeAlarm, lastEvent.\n" +
                    "POST /api/sync — updates 3 medicine slots (hour, minute, active) + ancDay/ancMonth/ancYear.\n" +
                    "POST /api/alarm/dismiss — stops active buzzer/LED alert remotely."
            )
        }
    }
}

@Composable
private fun HelpCard(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
