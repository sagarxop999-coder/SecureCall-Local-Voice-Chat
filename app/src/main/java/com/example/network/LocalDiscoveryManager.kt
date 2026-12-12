package com.example.network

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.DiscoveredHost
import com.example.model.WifiDirectPeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Handles local-network host discovery via mDNS/NSD (_securecall._tcp.),
 * Wi-Fi Direct peer/group management where supported, and optional LocalOnlyHotspot.
 */
class LocalDiscoveryManager(private val context: Context) {

    companion object {
        const val SERVICE_TYPE = "_securecall._tcp."
    }

    private val nsdManager: NsdManager? =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val wifiP2pManager: WifiP2pManager? =
        context.applicationContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager

    private var p2pChannel: WifiP2pManager.Channel? = null
    private var p2pReceiver: BroadcastReceiver? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var localOnlyHotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = _discoveredHosts.asStateFlow()

    private val _wifiDirectPeers = MutableStateFlow<List<WifiDirectPeer>>(emptyList())
    val wifiDirectPeers: StateFlow<List<WifiDirectPeer>> = _wifiDirectPeers.asStateFlow()

    private val _wifiDirectStatus = MutableStateFlow<String?>(null)
    val wifiDirectStatus: StateFlow<String?> = _wifiDirectStatus.asStateFlow()

    private val _localHotspotCredentials = MutableStateFlow<Pair<String, String>?>(null)
    val localHotspotCredentials: StateFlow<Pair<String, String>?> = _localHotspotCredentials.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    fun registerHostService(hostName: String, sessionId: String, port: Int) {
        unregisterHostService()
        val manager = nsdManager ?: return
        try {
            acquireMulticastLock()
            val cleanHost = hostName.replace("|", "_").take(24).ifBlank { "Host" }
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "SecureCall-$cleanHost-$sessionId"
                serviceType = SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {}
                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(info: NsdServiceInfo) {}
                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            }
            registrationListener = listener
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
        }
    }

    fun unregisterHostService() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        try {
            manager.unregisterService(listener)
        } catch (_: Exception) {
        }
        releaseMulticastLock()
    }

    fun startNsdDiscovery() {
        stopNsdDiscovery()
        val manager = nsdManager ?: return
        _discoveredHosts.value = emptyList()
        try {
            acquireMulticastLock()
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    _isScanning.value = true
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!serviceInfo.serviceType.contains("securecall")) return
                    resolveNsdService(serviceInfo)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    _discoveredHosts.value = _discoveredHosts.value.filterNot {
                        it.serviceName == serviceInfo.serviceName
                    }
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    _isScanning.value = false
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    _isScanning.value = false
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    _isScanning.value = false
                }
            }
            discoveryListener = listener
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
            _isScanning.value = false
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNsdService(serviceInfo: NsdServiceInfo) {
        val manager = nsdManager ?: return
        try {
            manager.resolveService(
                serviceInfo,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val ip = info.host?.hostAddress ?: return
                        if (ip.contains(":")) return // prefer IPv4
                        val rawName = info.serviceName.removePrefix("SecureCall-")
                        val parts = rawName.split("-")
                        val hostLabel = parts.firstOrNull().orEmpty().ifBlank { "SecureCall Host" }
                        val sid = parts.lastOrNull().orEmpty()
                        val item = DiscoveredHost(
                            serviceName = info.serviceName,
                            hostName = hostLabel,
                            ipAddress = ip,
                            port = info.port,
                            sessionId = sid
                        )
                        val existing = _discoveredHosts.value.filterNot {
                            it.ipAddress == item.ipAddress && it.port == item.port
                        }
                        _discoveredHosts.value = existing + item
                    }
                }
            )
        } catch (_: Exception) {
        }
    }

    fun stopNsdDiscovery() {
        val manager = nsdManager
        val listener = discoveryListener
        discoveryListener = null
        _isScanning.value = false
        if (manager != null && listener != null) {
            try {
                manager.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        releaseMulticastLock()
    }

    @SuppressLint("MissingPermission")
    fun initWifiDirectAndDiscover(onGroupOwnerIpReady: ((String) -> Unit)? = null) {
        val manager = wifiP2pManager ?: run {
            _wifiDirectStatus.value = "Wi-Fi Direct unavailable on this hardware"
            return
        }
        if (p2pChannel == null) {
            p2pChannel = manager.initialize(context.applicationContext, Looper.getMainLooper(), null)
        }
        registerWifiDirectReceiver(manager, onGroupOwnerIpReady)
        val channel = p2pChannel ?: return
        try {
            manager.discoverPeers(
                channel,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        _wifiDirectStatus.value = "Scanning Wi-Fi Direct peers..."
                    }

                    override fun onFailure(reason: Int) {
                        _wifiDirectStatus.value = "Wi-Fi Direct unavailable (code $reason) — use Hotspot or Wi-Fi"
                    }
                }
            )
        } catch (e: SecurityException) {
            _wifiDirectStatus.value = "Nearby Wi-Fi permission required for Wi-Fi Direct"
        }
    }

    @SuppressLint("MissingPermission")
    fun createWifiDirectGroup(onResult: (Boolean, String) -> Unit) {
        val manager = wifiP2pManager ?: run {
            onResult(false, "Wi-Fi Direct not supported")
            return
        }
        if (p2pChannel == null) {
            p2pChannel = manager.initialize(context.applicationContext, Looper.getMainLooper(), null)
        }
        val channel = p2pChannel ?: run {
            onResult(false, "Wi-Fi Direct channel unavailable")
            return
        }
        registerWifiDirectReceiver(manager, null)
        try {
            manager.createGroup(
                channel,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        _wifiDirectStatus.value = "Wi-Fi Direct Group active (192.168.49.1)"
                        onResult(true, "192.168.49.1")
                    }

                    override fun onFailure(reason: Int) {
                        _wifiDirectStatus.value = "Wi-Fi Direct busy (code $reason). Use Android Hotspot."
                        onResult(false, "Code $reason")
                    }
                }
            )
        } catch (e: SecurityException) {
            onResult(false, "Permission required")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectWifiDirectPeer(deviceAddress: String) {
        val manager = wifiP2pManager ?: return
        val channel = p2pChannel ?: return
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
        }
        try {
            manager.connect(
                channel,
                config,
                object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        _wifiDirectStatus.value = "Connecting via Wi-Fi Direct..."
                    }

                    override fun onFailure(reason: Int) {
                        _wifiDirectStatus.value = "Wi-Fi Direct connect failed ($reason)"
                    }
                }
            )
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    fun stopWifiDirect() {
        val manager = wifiP2pManager
        val channel = p2pChannel
        if (manager != null && channel != null) {
            try {
                manager.stopPeerDiscovery(channel, null)
                manager.removeGroup(channel, null)
            } catch (_: Exception) {
            }
        }
        p2pReceiver?.let {
            try {
                context.applicationContext.unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        p2pReceiver = null
        _wifiDirectPeers.value = emptyList()
        _wifiDirectStatus.value = null
    }

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot(onResult: (Boolean, String) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onResult(false, "Requires Android 8.0+. Enable Portable Hotspot in Settings.")
            return
        }
        val wm = wifiManager ?: run {
            onResult(false, "Wi-Fi service unavailable")
            return
        }
        stopLocalOnlyHotspot()
        try {
            wm.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        localOnlyHotspotReservation = reservation
                        @Suppress("DEPRECATION")
                        val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            reservation.softApConfiguration?.ssid ?: "SecureCall-AP"
                        } else {
                            reservation.wifiConfiguration?.SSID ?: "SecureCall-AP"
                        }
                        @Suppress("DEPRECATION")
                        val pass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            reservation.softApConfiguration?.passphrase ?: ""
                        } else {
                            reservation.wifiConfiguration?.preSharedKey ?: ""
                        }
                        _localHotspotCredentials.value = ssid to pass
                        onResult(true, ssid)
                    }

                    override fun onStopped() {
                        _localHotspotCredentials.value = null
                    }

                    override fun onFailed(reason: Int) {
                        _localHotspotCredentials.value = null
                        onResult(false, "Android Hotspot restricted ($reason). Use System Hotspot.")
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (e: Exception) {
            onResult(false, e.localizedMessage ?: "Use System Portable Hotspot")
        }
    }

    fun stopLocalOnlyHotspot() {
        try {
            localOnlyHotspotReservation?.close()
        } catch (_: Exception) {
        }
        localOnlyHotspotReservation = null
        _localHotspotCredentials.value = null
    }

    @SuppressLint("MissingPermission")
    private fun registerWifiDirectReceiver(
        manager: WifiP2pManager,
        onGroupOwnerIpReady: ((String) -> Unit)?
    ) {
        if (p2pReceiver != null) return
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val channel = p2pChannel ?: return
                when (intent?.action) {
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        try {
                            manager.requestPeers(channel) { list ->
                                _wifiDirectPeers.value = list.deviceList.map { dev ->
                                    WifiDirectPeer(
                                        deviceName = dev.deviceName ?: "Android Device",
                                        deviceAddress = dev.deviceAddress ?: "",
                                        statusLabel = when (dev.status) {
                                            android.net.wifi.p2p.WifiP2pDevice.CONNECTED -> "Connected"
                                            android.net.wifi.p2p.WifiP2pDevice.INVITED -> "Invited"
                                            android.net.wifi.p2p.WifiP2pDevice.AVAILABLE -> "Available"
                                            else -> "Unavailable"
                                        },
                                        isConnected = dev.status == android.net.wifi.p2p.WifiP2pDevice.CONNECTED
                                    )
                                }
                            }
                        } catch (_: SecurityException) {
                        }
                    }

                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        manager.requestConnectionInfo(channel) { info: WifiP2pInfo? ->
                            val ownerIp = info?.groupOwnerAddress?.hostAddress
                            if (info?.groupFormed == true && !ownerIp.isNullOrBlank()) {
                                _wifiDirectStatus.value = if (info.isGroupOwner) {
                                    "Wi-Fi Direct Group Owner ($ownerIp)"
                                } else {
                                    "Connected to Wi-Fi Direct Host ($ownerIp)"
                                }
                                onGroupOwnerIpReady?.invoke(ownerIp)
                            }
                        }
                    }
                }
            }
        }
        p2pReceiver = receiver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.applicationContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.applicationContext.registerReceiver(receiver, filter)
        }
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("SecureCallMdnsLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    fun releaseAll() {
        stopNsdDiscovery()
        unregisterHostService()
        stopWifiDirect()
        stopLocalOnlyHotspot()
    }
}
