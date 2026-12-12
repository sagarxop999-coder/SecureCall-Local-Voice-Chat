package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceCallEngine
import com.example.data.local.CallHistoryEntity
import com.example.data.local.SecureCallDatabase
import com.example.data.prefs.UserPreferencesStore
import com.example.data.repository.SecureCallRepository
import com.example.model.ActiveCallState
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.ConnectionStatus
import com.example.model.DiscoveredHost
import com.example.model.PeerUser
import com.example.model.QrSessionPayload
import com.example.model.SessionRole
import com.example.model.UserProfilePrefs
import com.example.model.WifiDirectPeer
import com.example.network.LocalDiscoveryManager
import com.example.network.LocalSessionManager
import com.example.network.QrCodeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SecureCallViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SecureCallDatabase.getInstance(application)
    private val repository = SecureCallRepository(db.callHistoryDao(), db.contactNicknameDao())
    private val prefsStore = UserPreferencesStore(application)

    private val discoveryManager = LocalDiscoveryManager(application)
    private val voiceEngine = VoiceCallEngine(application)
    private val sessionManager = LocalSessionManager(application, discoveryManager, voiceEngine)

    val userPrefs: StateFlow<UserProfilePrefs> = prefsStore.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserProfilePrefs()
    )

    val role: StateFlow<SessionRole> = sessionManager.role
    val connectionStatus: StateFlow<ConnectionStatus> = sessionManager.connectionStatus
    val statusMessage: StateFlow<String?> = sessionManager.statusMessage
    val peers: StateFlow<List<PeerUser>> = sessionManager.peers
    val chatMessages: StateFlow<List<ChatMessage>> = sessionManager.chatMessages
    val qrPayload: StateFlow<QrSessionPayload?> = sessionManager.qrPayload
    val activeCall: StateFlow<ActiveCallState> = sessionManager.activeCall

    val qrBitmap: StateFlow<Bitmap?> = sessionManager.qrPayload
        .map { payload ->
            payload?.let { QrCodeUtils.generateQrBitmap(QrCodeUtils.encodePayload(it), 520) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val discoveredHosts: StateFlow<List<DiscoveredHost>> = discoveryManager.discoveredHosts
    val wifiDirectPeers: StateFlow<List<WifiDirectPeer>> = discoveryManager.wifiDirectPeers
    val wifiDirectStatus: StateFlow<String?> = discoveryManager.wifiDirectStatus
    val localHotspotCredentials: StateFlow<Pair<String, String>?> = discoveryManager.localHotspotCredentials
    val isScanning: StateFlow<Boolean> = discoveryManager.isScanning

    val callHistory: StateFlow<List<CallHistoryEntity>> = repository.callHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val nicknamesMap: StateFlow<Map<String, String>> = repository.nicknamesMap.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    init {
        viewModelScope.launch {
            sessionManager.callLogEvents.collect { event ->
                val nick = nicknamesMap.value[SecureCallRepository.normalizePeerKey(event.peerName)].orEmpty()
                repository.recordCall(
                    peerDisplayName = event.peerName,
                    peerNickname = nick,
                    direction = event.direction,
                    durationSeconds = event.durationSeconds,
                    wasEncrypted = event.wasEncrypted
                )
            }
        }
    }

    fun updateIdentity(displayName: String, phone: String) {
        viewModelScope.launch {
            prefsStore.updateIdentity(displayName, phone)
        }
    }

    fun setSharePhoneWithPeers(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setSharePhoneWithPeers(enabled)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsStore.setLanguage(language)
        }
    }

    fun setBatteryOptimization(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setBatteryOptimization(enabled)
        }
    }

    fun startHostSession() {
        val prefs = userPrefs.value
        sessionManager.startHostSession(
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Host" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers
        )
    }

    fun startLocalOnlyHotspot(onNotice: (String) -> Unit) {
        discoveryManager.startLocalOnlyHotspot { ok, info ->
            if (ok) {
                onNotice("Local AP active: $info")
            } else {
                onNotice(info)
            }
        }
    }

    fun createWifiDirectGroup(onNotice: (String) -> Unit) {
        discoveryManager.createWifiDirectGroup { ok, info ->
            if (ok) {
                onNotice("Wi-Fi Direct Group ready ($info)")
            } else {
                onNotice(info)
            }
        }
    }

    fun scanNearbyHosts() {
        discoveryManager.startNsdDiscovery()
    }

    fun stopNearbyScan() {
        discoveryManager.stopNsdDiscovery()
    }

    fun discoverWifiDirectPeers() {
        discoveryManager.initWifiDirectAndDiscover { ownerIp ->
            val prefs = userPrefs.value
            if (role.value == SessionRole.NONE) {
                sessionManager.joinHostSession(
                    hostIp = ownerIp,
                    hostPort = 8989,
                    displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
                    selfPhone = prefs.selfPhoneNumber,
                    sharePhone = prefs.sharePhoneWithPeers
                )
            }
        }
    }

    fun connectWifiDirectPeer(deviceAddress: String) {
        discoveryManager.connectWifiDirectPeer(deviceAddress)
    }

    fun joinByQrOrAddress(rawInput: String): Boolean {
        val parsed = QrCodeUtils.parsePayload(rawInput) ?: return false
        val prefs = userPrefs.value
        sessionManager.joinHostSession(
            hostIp = parsed.ip,
            hostPort = parsed.port,
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers,
            expectedSessionId = parsed.sessionId
        )
        return true
    }

    fun joinDiscoveredHost(host: DiscoveredHost) {
        val prefs = userPrefs.value
        sessionManager.joinHostSession(
            hostIp = host.ipAddress,
            hostPort = host.port,
            displayName = prefs.displayName.ifBlank { android.os.Build.MODEL ?: "Peer" },
            selfPhone = prefs.selfPhoneNumber,
            sharePhone = prefs.sharePhoneWithPeers,
            expectedSessionId = host.sessionId
        )
    }

    fun kickPeer(peerId: String) {
        sessionManager.kickPeer(peerId)
    }

    fun endOrLeaveSession() {
        sessionManager.endOrLeaveSession()
    }

    fun sendChatMessage(text: String, recipientId: String? = null) {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.sendChatMessage(text, selfName, recipientId)
    }

    fun startVoiceCall(peer: PeerUser) {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.startVoiceCall(peer, selfName)
    }

    fun acceptIncomingCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.acceptIncomingCall(selfName)
    }

    fun rejectIncomingCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.rejectIncomingCall(selfName)
    }

    fun endCurrentCall() {
        val selfName = userPrefs.value.displayName.ifBlank { android.os.Build.MODEL ?: "Me" }
        sessionManager.endCurrentCall(selfName)
    }

    fun toggleMute() = sessionManager.toggleMute()

    fun toggleSpeaker() = sessionManager.toggleSpeaker()

    fun clearStatusMessage() = sessionManager.clearStatusMessage()

    fun saveNickname(peerDisplayName: String, nickname: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveNickname(peerDisplayName, nickname)
        }
    }

    fun deleteCallHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCall(id)
        }
    }

    fun clearCallHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCallHistory()
        }
    }

    override fun onCleared() {
        sessionManager.releaseAll()
        super.onCleared()
    }
}
