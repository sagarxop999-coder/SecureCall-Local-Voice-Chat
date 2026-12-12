package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.SecureCallRepository
import com.example.localization.StringsProvider
import com.example.model.CallPhase
import com.example.model.PeerUser
import com.example.model.SessionRole
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.QrScannerOverlay
import com.example.ui.screens.SessionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecureCallTheme
import com.example.viewmodel.SecureCallViewModel
import kotlinx.coroutines.launch

object SecureCallRoutes {
    const val ROUTE_CONNECT = "connect"
    const val ROUTE_SESSION = "session"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SecureCallTheme {
                SecureCallApp()
            }
        }
    }
}

@Composable
fun SecureCallApp(
    viewModel: SecureCallViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val role by viewModel.role.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val qrPayload by viewModel.qrPayload.collectAsStateWithLifecycle()
    val qrBitmap by viewModel.qrBitmap.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val discoveredHosts by viewModel.discoveredHosts.collectAsStateWithLifecycle()
    val wifiDirectPeers by viewModel.wifiDirectPeers.collectAsStateWithLifecycle()
    val wifiDirectStatus by viewModel.wifiDirectStatus.collectAsStateWithLifecycle()
    val localHotspotCredentials by viewModel.localHotspotCredentials.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val nicknamesMap by viewModel.nicknamesMap.collectAsStateWithLifecycle()

    val strings = remember(prefs.language) { StringsProvider.get(prefs.language) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }

    // Microphone permission gate before starting or accepting any voice call
    var pendingCallAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingCallAction?.invoke()
        } else {
            uiScope.launch {
                snackbarHostState.showSnackbar(strings.micPermissionRequired)
            }
        }
        pendingCallAction = null
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingCallAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val tabs = remember(strings) {
        listOf(
            NavTab(SecureCallRoutes.ROUTE_CONNECT, strings.navConnect, Icons.Rounded.Hub),
            NavTab(SecureCallRoutes.ROUTE_SESSION, strings.navSession, Icons.Rounded.Groups),
            NavTab(SecureCallRoutes.ROUTE_HISTORY, strings.navHistory, Icons.Rounded.History),
            NavTab(SecureCallRoutes.ROUTE_SETTINGS, strings.navSettings, Icons.Rounded.Settings)
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SecureCallRoutes.ROUTE_CONNECT

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(SecureCallRoutes.ROUTE_CONNECT) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Scaffold(
                containerColor = ObsidianBlack,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = DeepSpace,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        if (tab.route == SecureCallRoutes.ROUTE_SESSION && peers.isNotEmpty()) {
                                            BadgedBox(badge = {
                                                Badge(containerColor = CyanPulse, contentColor = ObsidianBlack) {
                                                    Text(peers.size.toString())
                                                }
                                            }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PureWhite,
                                        selectedTextColor = CyanPulse,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.28f),
                                        unselectedIconColor = MutedSilver,
                                        unselectedTextColor = MutedSilver
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = DeepSpace,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = PureWhite,
                                        selectedTextColor = CyanPulse,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.28f),
                                        unselectedIconColor = MutedSilver,
                                        unselectedTextColor = MutedSilver
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = SecureCallRoutes.ROUTE_CONNECT,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(SecureCallRoutes.ROUTE_CONNECT) {
                            ConnectScreen(
                                prefs = prefs,
                                role = role,
                                connectionStatus = connectionStatus,
                                statusMessage = statusMessage,
                                qrPayload = qrPayload,
                                qrBitmap = qrBitmap,
                                discoveredHosts = discoveredHosts,
                                wifiDirectPeers = wifiDirectPeers,
                                wifiDirectStatus = wifiDirectStatus,
                                localHotspotCredentials = localHotspotCredentials,
                                isScanning = isScanning,
                                strings = strings,
                                onUpdateIdentity = viewModel::updateIdentity,
                                onStartHost = {
                                    viewModel.startHostSession()
                                },
                                onStartLocalAp = {
                                    viewModel.startLocalOnlyHotspot { msg ->
                                        uiScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onCreateWifiDirectGroup = {
                                    viewModel.createWifiDirectGroup { msg ->
                                        uiScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onOpenQrScanner = { showQrScanner = true },
                                onScanNearby = viewModel::scanNearbyHosts,
                                onDiscoverWifiDirect = viewModel::discoverWifiDirectPeers,
                                onConnectWifiDirectPeer = viewModel::connectWifiDirectPeer,
                                onJoinHost = { host ->
                                    viewModel.joinDiscoveredHost(host)
                                    navigateTo(SecureCallRoutes.ROUTE_SESSION)
                                },
                                onJoinManualAddress = { raw ->
                                    val ok = viewModel.joinByQrOrAddress(raw)
                                    if (ok) {
                                        navigateTo(SecureCallRoutes.ROUTE_SESSION)
                                    } else {
                                        uiScope.launch {
                                            snackbarHostState.showSnackbar("Invalid IP or QR payload")
                                        }
                                    }
                                },
                                onEndSession = viewModel::endOrLeaveSession,
                                onNavigateToSession = { navigateTo(SecureCallRoutes.ROUTE_SESSION) }
                            )
                        }

                        composable(SecureCallRoutes.ROUTE_SESSION) {
                            SessionScreen(
                                role = role,
                                peers = peers,
                                chatMessages = chatMessages,
                                nicknamesMap = nicknamesMap,
                                qrPayload = qrPayload,
                                qrBitmap = qrBitmap,
                                strings = strings,
                                onCallPeer = { peer: PeerUser ->
                                    runWithMicPermission {
                                        viewModel.startVoiceCall(peer)
                                    }
                                },
                                onKickPeer = viewModel::kickPeer,
                                onEndOrLeaveSession = {
                                    viewModel.endOrLeaveSession()
                                    navigateTo(SecureCallRoutes.ROUTE_CONNECT)
                                },
                                onSendChatMessage = viewModel::sendChatMessage,
                                onSaveNickname = viewModel::saveNickname,
                                onGoToConnect = { navigateTo(SecureCallRoutes.ROUTE_CONNECT) }
                            )
                        }

                        composable(SecureCallRoutes.ROUTE_HISTORY) {
                            HistoryScreen(
                                history = callHistory,
                                strings = strings,
                                onDeleteItem = viewModel::deleteCallHistoryItem,
                                onClearAll = viewModel::clearCallHistory
                            )
                        }

                        composable(SecureCallRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                prefs = prefs,
                                strings = strings,
                                onSelectLanguage = viewModel::setLanguage,
                                onToggleSharePhone = viewModel::setSharePhoneWithPeers,
                                onToggleBatteryOpt = viewModel::setBatteryOptimization
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Overlays
        if (showQrScanner) {
            QrScannerOverlay(
                strings = strings,
                onQrDetected = { raw ->
                    showQrScanner = false
                    val ok = viewModel.joinByQrOrAddress(raw)
                    if (ok) {
                        navigateTo(SecureCallRoutes.ROUTE_SESSION)
                    } else {
                        uiScope.launch {
                            snackbarHostState.showSnackbar("Unrecognized SecureCall QR code")
                        }
                    }
                },
                onClose = { showQrScanner = false }
            )
        }

        val callNick = nicknamesMap[SecureCallRepository.normalizePeerKey(activeCall.peerName)]
        when (activeCall.phase) {
            CallPhase.INCOMING_RINGING -> {
                IncomingCallOverlay(
                    callState = activeCall,
                    nickname = callNick,
                    strings = strings,
                    lowBatteryMode = prefs.batteryOptimizationMode,
                    onAccept = {
                        runWithMicPermission {
                            viewModel.acceptIncomingCall()
                        }
                    },
                    onReject = viewModel::rejectIncomingCall
                )
            }

            CallPhase.OUTGOING_RINGING, CallPhase.ACTIVE -> {
                ActiveCallOverlay(
                    callState = activeCall,
                    nickname = callNick,
                    strings = strings,
                    onToggleMute = viewModel::toggleMute,
                    onToggleSpeaker = viewModel::toggleSpeaker,
                    onEndCall = viewModel::endCurrentCall
                )
            }

            else -> Unit
        }
    }
}
