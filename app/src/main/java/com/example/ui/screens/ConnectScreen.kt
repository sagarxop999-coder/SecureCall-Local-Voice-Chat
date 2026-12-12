package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.localization.AppStrings
import com.example.model.ConnectionStatus
import com.example.model.DiscoveredHost
import com.example.model.QrSessionPayload
import com.example.model.SessionRole
import com.example.model.UserProfilePrefs
import com.example.model.WifiDirectPeer
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.HostQrShareCard
import com.example.ui.components.SecureCallLogoMark
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EncryptedEmerald
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite

@Composable
fun ConnectScreen(
    prefs: UserProfilePrefs,
    role: SessionRole,
    connectionStatus: ConnectionStatus,
    statusMessage: String?,
    qrPayload: QrSessionPayload?,
    qrBitmap: Bitmap?,
    discoveredHosts: List<DiscoveredHost>,
    wifiDirectPeers: List<WifiDirectPeer>,
    wifiDirectStatus: String?,
    localHotspotCredentials: Pair<String, String>?,
    isScanning: Boolean,
    strings: AppStrings,
    onUpdateIdentity: (String, String) -> Unit,
    onStartHost: () -> Unit,
    onStartLocalAp: () -> Unit,
    onCreateWifiDirectGroup: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onScanNearby: () -> Unit,
    onDiscoverWifiDirect: () -> Unit,
    onConnectWifiDirectPeer: (String) -> Unit,
    onJoinHost: (DiscoveredHost) -> Unit,
    onJoinManualAddress: (String) -> Unit,
    onEndSession: () -> Unit,
    onNavigateToSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nameInput by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }
    var phoneInput by remember(prefs.selfPhoneNumber) { mutableStateOf(prefs.selfPhoneNumber) }
    var manualIpInput by rememberSaveable { mutableStateOf("") }

    val nearbyPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }

    var pendingNearbyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingNearbyAction?.invoke()
        }
        pendingNearbyAction = null
    }

    fun runWithNearbyPermission(action: () -> Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(context, nearbyPermission) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            action()
        } else {
            pendingNearbyAction = action
            nearbyPermissionLauncher.launch(nearbyPermission)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                listOf(DeepSpace, ObsidianBlack)
                            ),
                            shape = MaterialTheme.shapes.large
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SecureCallLogoMark(size = 44.dp)
                            Column {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = PureWhite
                                )
                                Text(
                                    text = strings.offlineBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ConnectionStatusBadge(
                            status = connectionStatus,
                            strings = strings,
                            lowBatteryMode = prefs.batteryOptimizationMode,
                            modifier = Modifier.testTag("connection_status_badge")
                        )

                        if (role != SessionRole.NONE) {
                            FilledTonalButton(
                                onClick = onNavigateToSession,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElectricBlue.copy(alpha = 0.2f),
                                    contentColor = CyanPulse
                                ),
                                modifier = Modifier.testTag("open_active_session_button")
                            ) {
                                Text(strings.navSession)
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedSlate,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Local Identity Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = ElectricBlue
                            )
                            Text(
                                text = strings.yourLocalIdentity,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                        }

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                onUpdateIdentity(it, phoneInput)
                            },
                            label = { Text(strings.displayNameLabel) },
                            placeholder = { Text(strings.displayNamePlaceholder) },
                            singleLine = true,
                            colors = secureFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("display_name_input")
                        )

                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = {
                                phoneInput = it
                                onUpdateIdentity(nameInput, it)
                            },
                            label = { Text(strings.phoneNumberLabel) },
                            placeholder = { Text(strings.phoneNumberPlaceholder) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = secureFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_number_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DeepSpace,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (prefs.sharePhoneWithPeers) {
                                            Icons.Rounded.Visibility
                                        } else {
                                            Icons.Rounded.VisibilityOff
                                        },
                                        contentDescription = null,
                                        tint = if (prefs.sharePhoneWithPeers) CyanPulse else EncryptedEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (prefs.sharePhoneWithPeers) {
                                            strings.phoneSharedOptIn
                                        } else {
                                            strings.phoneHiddenByDefault
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (prefs.sharePhoneWithPeers) CyanPulse else EncryptedEmerald
                                    )
                                }
                                Text(
                                    text = strings.unverifiedPhoneDisclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSilver
                                )
                            }
                        }
                    }
                }
            }

            // Host QR Card if currently hosting
            if (role == SessionRole.HOST && qrPayload != null) {
                item {
                    HostQrShareCard(
                        payload = qrPayload,
                        qrBitmap = qrBitmap,
                        strings = strings
                    )
                }
            }

            // Host Mode Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = null,
                                tint = NeonPurple
                            )
                            Text(
                                text = strings.hostModeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                        }

                        Text(
                            text = strings.hostModeDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )

                        if (localHotspotCredentials != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ElevatedSlate
                            ) {
                                Text(
                                    text = "Local AP: ${localHotspotCredentials.first}  |  Pass: ${localHotspotCredentials.second}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPulse,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val tetherIntent = Intent(Settings.ACTION_WIRELESS_SETTINGS)
                                    try {
                                        context.startActivity(tetherIntent)
                                    } catch (_: Exception) {
                                    }
                                },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_hotspot_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SettingsInputAntenna,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.openHotspotSettings, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    runWithNearbyPermission { onStartLocalAp() }
                                },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_local_ap_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Router,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.startLocalHotspot, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (role == SessionRole.HOST) onEndSession() else onStartHost()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (role == SessionRole.HOST) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        NeonPurple
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("start_host_session_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (role == SessionRole.HOST) {
                                        strings.endSessionButton
                                    } else {
                                        strings.startHostSession
                                    }
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    runWithNearbyPermission { onCreateWifiDirectGroup() }
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("wifi_direct_host_button")
                            ) {
                                Text(strings.createWifiDirectGroup)
                            }
                        }
                    }
                }
            }

            // Join Mode Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = ElectricBlue
                            )
                            Text(
                                text = strings.joinModeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite
                            )
                        }

                        Text(
                            text = strings.joinModeDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenQrScanner,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("scan_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.scanQrCode, maxLines = 1)
                            }

                            FilledTonalButton(
                                onClick = onScanNearby,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = CyanPulse
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("scan_nearby_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.scanNearbyHosts, maxLines = 1)
                            }
                        }

                        if (isScanning) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = CyanPulse,
                                trackColor = ElevatedSlate
                            )
                            Text(
                                text = strings.scanningNearby,
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanPulse
                            )
                        }

                        if (discoveredHosts.isEmpty()) {
                            Text(
                                text = strings.noNearbyHosts,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSilver
                            )
                        } else {
                            discoveredHosts.forEach { host ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ElevatedSlate,
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJoinHost(host) }
                                        .testTag("discovered_host_${host.ipAddress}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CellTower,
                                                contentDescription = null,
                                                tint = CyanPulse
                                            )
                                            Column {
                                                Text(
                                                    text = host.hostName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = PureWhite
                                                )
                                                Text(
                                                    text = "${host.ipAddress}:${host.port}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MutedSilver
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = strings.encryptedTag,
                                            tint = EncryptedEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Manual IP[:Port] Quick Join
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualIpInput,
                                onValueChange = { manualIpInput = it },
                                label = { Text(strings.manualIpLabel) },
                                singleLine = true,
                                colors = secureFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_ip_input")
                            )
                            Button(
                                onClick = { onJoinManualAddress(manualIpInput) },
                                enabled = manualIpInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("manual_join_button")
                            ) {
                                Text(strings.joinByIpButton)
                            }
                        }

                        // Wi-Fi Direct Peer Discovery (where hardware supports)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.wifiDirectPeersTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            OutlinedButton(
                                onClick = {
                                    runWithNearbyPermission { onDiscoverWifiDirect() }
                                },
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("discover_wifi_direct_button")
                            ) {
                                Text(strings.discoverWifiDirect)
                            }
                        }

                        if (!wifiDirectStatus.isNullOrBlank()) {
                            Text(
                                text = wifiDirectStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSilver
                            )
                        }

                        wifiDirectPeers.forEach { p2p ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepSpace,
                                border = BorderStroke(1.dp, BorderSlate),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConnectWifiDirectPeer(p2p.deviceAddress) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = p2p.deviceName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PureWhite
                                        )
                                        Text(
                                            text = p2p.deviceAddress,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSilver
                                        )
                                    }
                                    Text(
                                        text = p2p.statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (p2p.isConnected) EncryptedEmerald else CyanPulse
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

@Composable
private fun secureFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricBlue,
    unfocusedBorderColor = BorderSlate,
    focusedLabelColor = CyanPulse,
    unfocusedLabelColor = MutedSilver,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    cursorColor = CyanPulse
)
