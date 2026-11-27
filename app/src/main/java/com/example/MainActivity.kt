package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PregnantWoman
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.firebase.MomCareRepository
import com.example.data.hardware.Esp32SyncClient
import com.example.data.model.UiState
import com.example.notifications.MomCareNotificationHelper
import com.example.ui.MomCareStrings
import com.example.ui.components.MomCareTopHeader
import com.example.ui.screens.AncDashboardScreen
import com.example.ui.screens.AncReminderScreen
import com.example.ui.screens.AncSetupScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DeviceManagementScreen
import com.example.ui.screens.DevicePairingScreen
import com.example.ui.screens.EditMedicineSlotScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MedicineHistoryScreen
import com.example.ui.screens.MedicineReminderScreen
import com.example.ui.screens.MedicineSchedulesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileRegistrationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.theme.MomCareTheme
import com.example.ui.viewmodel.MomCareViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private enum class MainTab(val icon: ImageVector) {
    HOME(Icons.Filled.Home),
    MEDICINES(Icons.Filled.Medication),
    ANC(Icons.Filled.PregnantWoman),
    HISTORY(Icons.Filled.History),
    PROFILE(Icons.Filled.Person)
}

private sealed interface SubDestination {
    data object None : SubDestination
    data class EditMedicine(val slotNumber: Int) : SubDestination
    data class MedicineReminder(val slotNumber: Int) : SubDestination
    data object AncSetup : SubDestination
    data object AncReminder : SubDestination
    data object DeviceManagement : SubDestination
    data object DevicePairing : SubDestination
    data object Notifications : SubDestination
    data object Settings : SubDestination
    data object HelpSupport : SubDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MomCareNotificationHelper.ensureChannels(this)
        setContent {
            MomCareTheme {
                MomCareRoot()
            }
        }
    }
}

@Composable
fun MomCareRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var splashFinished by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
        delay(850L)
        splashFinished = true
    }

    when {
        !splashFinished -> SplashScreen()
        currentUser == null -> AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
        else -> {
            val user = currentUser!!
            key(user.uid) {
                MomCareAuthenticatedShell(
                    currentUserId = user.uid,
                    authDisplayName = user.displayName ?: "",
                    authEmail = user.email ?: "",
                    onSignOut = {
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                )
            }
        }
    }
}

@Composable
private fun MomCareAuthenticatedShell(
    currentUserId: String,
    authDisplayName: String,
    authEmail: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: MomCareViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MomCareViewModel(
                    repository = MomCareRepository(db),
                    esp32Client = Esp32SyncClient(),
                    appContext = app,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val ancState by viewModel.ancProfileState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val syncLogsState by viewModel.syncLogsState.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.bannerMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var hasNotifPermission by remember {
        mutableStateOf(MomCareNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }
    val requestNotifPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    when (val profileRes = userProfileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        is UiState.Success -> {
            if (profileRes.data == null) {
                ProfileRegistrationScreen(
                    defaultName = authDisplayName,
                    defaultEmail = authEmail,
                    isSaving = isBusy,
                    onSaveProfile = { fullName, email, phone, emergency, lang ->
                        viewModel.saveUserProfile(
                            fullName = fullName,
                            email = email,
                            phoneNumber = phone,
                            emergencyContact = emergency,
                            preferredLanguage = lang,
                            notificationsEnabled = true
                        )
                    }
                )
                return
            }
        }
        is UiState.Error -> {
            // Fall through with snackbar error visibility if needed, or show profile setup fallback
        }
    }

    val userProfile = (userProfileState as? UiState.Success)?.data
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val ancProfile = (ancState as? UiState.Success)?.data
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val syncLogs = (syncLogsState as? UiState.Success)?.data.orEmpty()

    val strings = remember(userProfile?.preferredLanguage) {
        MomCareStrings(isBn = (userProfile?.preferredLanguage ?: "bn") == "bn")
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var subDestination by remember { mutableStateOf<SubDestination>(SubDestination.None) }

    if (subDestination != SubDestination.None) {
        BackHandler { subDestination = SubDestination.None }
    }

    when (val dest = subDestination) {
        is SubDestination.EditMedicine -> {
            EditMedicineSlotScreen(
                strings = strings,
                slotNumber = dest.slotNumber,
                existing = schedules.firstOrNull { it.slotNumber.toInt() == dest.slotNumber },
                isBusy = isBusy,
                onBack = { subDestination = SubDestination.None },
                onSave = { slot, name, hour, min, instr, active ->
                    viewModel.saveMedicineSchedule(slot, name, hour, min, instr, active) {
                        subDestination = SubDestination.None
                    }
                }
            )
            return
        }
        is SubDestination.MedicineReminder -> {
            MedicineReminderScreen(
                strings = strings,
                schedule = schedules.firstOrNull { it.slotNumber.toInt() == dest.slotNumber },
                onBack = { subDestination = SubDestination.None },
                onMarkTaken = { viewModel.markMedicineStatus(it, "TAKEN", "MOBILE_APP") },
                onMarkMissed = { viewModel.markMedicineStatus(it, "MISSED", "MOBILE_APP") }
            )
            return
        }
        SubDestination.AncSetup -> {
            AncSetupScreen(
                strings = strings,
                existing = ancProfile,
                isBusy = isBusy,
                onBack = { subDestination = SubDestination.None },
                onSave = { lmpMs, d, m, y, notes ->
                    viewModel.saveAncProfile(lmpMs, d, m, y, notes) {
                        subDestination = SubDestination.None
                    }
                }
            )
            return
        }
        SubDestination.AncReminder -> {
            AncReminderScreen(
                strings = strings,
                ancProfile = ancProfile,
                currentTimeMs = currentTimeMs,
                onBack = { subDestination = SubDestination.None },
                onEditAnc = { subDestination = SubDestination.AncSetup }
            )
            return
        }
        SubDestination.DeviceManagement -> {
            DeviceManagementScreen(
                strings = strings,
                devices = devices,
                schedules = schedules,
                syncLogs = syncLogs,
                isBusy = isBusy,
                onBack = { subDestination = SubDestination.None },
                onOpenPairDevice = { subDestination = SubDestination.DevicePairing },
                onSyncDevice = { viewModel.refreshDeviceAndSync(it) },
                onUnpairDevice = { id -> viewModel.unpairDevice(id) }
            )
            return
        }
        SubDestination.DevicePairing -> {
            DevicePairingScreen(
                strings = strings,
                isBusy = isBusy,
                onBack = { subDestination = SubDestination.DeviceManagement },
                onPairDevice = { name, hwId, ip, code ->
                    viewModel.pairDevice(name, hwId, ip, code) {
                        subDestination = SubDestination.DeviceManagement
                    }
                }
            )
            return
        }
        SubDestination.Notifications -> {
            NotificationsScreen(
                strings = strings,
                notifications = notifications,
                onBack = { subDestination = SubDestination.None },
                onMarkRead = { viewModel.markNotificationRead(it) }
            )
            return
        }
        SubDestination.Settings -> {
            SettingsScreen(
                strings = strings,
                userProfile = userProfile,
                authEmail = authEmail,
                hasNotificationPermission = hasNotifPermission,
                onRequestNotificationPermission = requestNotifPermission,
                onUpdateSettings = { lang, enabled ->
                    viewModel.saveUserProfile(
                        fullName = userProfile?.fullName?.ifBlank { authDisplayName } ?: authDisplayName,
                        email = authEmail,
                        phoneNumber = userProfile?.phoneNumber ?: "",
                        emergencyContact = userProfile?.emergencyContact ?: "",
                        preferredLanguage = lang,
                        notificationsEnabled = enabled
                    )
                },
                onBack = { subDestination = SubDestination.None }
            )
            return
        }
        SubDestination.HelpSupport -> {
            HelpSupportScreen(
                strings = strings,
                onBack = { subDestination = SubDestination.None }
            )
            return
        }
        SubDestination.None -> Unit
    }

    val useRail = LocalConfiguration.current.screenWidthDp >= 600
    val isDeviceConnected = devices.any { it.connectionStatus == "CONNECTED" }
    val unreadNotifs = notifications.count { !it.read }
    val tabLabels = listOf(
        strings.navHome,
        strings.navMedicines,
        strings.navAnc,
        strings.navHistory,
        strings.navProfile
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!useRail) {
                NavigationBar {
                    MainTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tabLabels[index]) },
                            label = { Text(tabLabels[index], maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useRail) {
                NavigationRail(modifier = Modifier.padding(top = 8.dp)) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        NavigationRailItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tabLabels[index]) },
                            label = { Text(tabLabels[index]) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                MomCareTopHeader(
                    userName = userProfile?.fullName ?: authDisplayName,
                    isDeviceConnected = isDeviceConnected,
                    unreadNotifications = unreadNotifs,
                    onDeviceClick = { subDestination = SubDestination.DeviceManagement },
                    onNotificationsClick = { subDestination = SubDestination.Notifications }
                )

                when (MainTab.entries[selectedTab]) {
                    MainTab.HOME -> HomeDashboardScreen(
                        strings = strings,
                        userProfile = userProfile,
                        currentTimeMs = currentTimeMs,
                        schedules = schedules,
                        ancProfile = ancProfile,
                        history = history,
                        devices = devices,
                        nextSchedule = viewModel.nextMedicineSchedule(schedules, currentTimeMs),
                        activeReminderSchedule = viewModel.activeReminderSchedule(schedules, history, currentTimeMs),
                        hasNotificationPermission = hasNotifPermission,
                        onRequestNotificationPermission = requestNotifPermission,
                        onMarkMedicineTaken = { viewModel.markMedicineStatus(it, "TAKEN", "MOBILE_APP") },
                        onMarkMedicineMissed = { viewModel.markMedicineStatus(it, "MISSED", "MOBILE_APP") },
                        onOpenMedicineReminder = { slot -> subDestination = SubDestination.MedicineReminder(slot) },
                        onOpenMedicines = { selectedTab = 1 },
                        onOpenAnc = { selectedTab = 2 },
                        onOpenAncReminder = { subDestination = SubDestination.AncReminder },
                        onOpenDevices = { subDestination = SubDestination.DeviceManagement },
                        onOpenHistory = { selectedTab = 3 }
                    )
                    MainTab.MEDICINES -> MedicineSchedulesScreen(
                        strings = strings,
                        schedules = schedules,
                        hasPairedDevice = devices.isNotEmpty(),
                        onAddOrEditSlot = { slot -> subDestination = SubDestination.EditMedicine(slot) },
                        onToggleSlot = { sched, active -> viewModel.toggleMedicineActive(sched, active) },
                        onDeleteSlot = { slot -> viewModel.deleteMedicineSchedule(slot) },
                        onSyncWithEsp32 = {
                            devices.firstOrNull()?.let { viewModel.refreshDeviceAndSync(it) }
                        },
                        onOpenReminder = { slot -> subDestination = SubDestination.MedicineReminder(slot) }
                    )
                    MainTab.ANC -> AncDashboardScreen(
                        strings = strings,
                        ancProfile = ancProfile,
                        currentTimeMs = currentTimeMs,
                        hasPairedDevice = devices.isNotEmpty(),
                        onSetupOrEditAnc = { subDestination = SubDestination.AncSetup },
                        onOpenAncReminder = { subDestination = SubDestination.AncReminder },
                        onSyncWithEsp32 = {
                            devices.firstOrNull()?.let { viewModel.refreshDeviceAndSync(it) }
                        }
                    )
                    MainTab.HISTORY -> MedicineHistoryScreen(
                        strings = strings,
                        history = history,
                        currentTimeMs = currentTimeMs
                    )
                    MainTab.PROFILE -> UserProfileScreen(
                        strings = strings,
                        userProfile = userProfile,
                        authEmail = authEmail,
                        isBusy = isBusy,
                        onSaveProfile = { name, email, phone, emergency, lang, notif ->
                            viewModel.saveUserProfile(name, email, phone, emergency, lang, notif)
                        },
                        onOpenDevices = { subDestination = SubDestination.DeviceManagement },
                        onOpenNotifications = { subDestination = SubDestination.Notifications },
                        onOpenSettings = { subDestination = SubDestination.Settings },
                        onOpenHelp = { subDestination = SubDestination.HelpSupport },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
