package com.example.model

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    NE("ne", "नेपाली")
}

enum class SessionRole {
    NONE,
    HOST,
    CLIENT
}

enum class ConnectionStatus {
    OFFLINE,
    STARTING,
    HOSTING,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}

enum class CallDirection {
    OUTGOING,
    INCOMING,
    MISSED
}

enum class CallPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    ACTIVE,
    ENDED
}

data class PeerUser(
    val peerId: String,
    val displayName: String,
    val sharedPhoneNumber: String = "",
    val ipAddress: String,
    val udpAudioPort: Int,
    val isHost: Boolean = false,
    val isSelf: Boolean = false,
    val joinedAtMillis: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val recipientId: String? = null, // null = session broadcast
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isMine: Boolean = false,
    val isEncrypted: Boolean = true
)

data class ActiveCallState(
    val callId: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val peerIp: String = "",
    val peerUdpPort: Int = 0,
    val phase: CallPhase = CallPhase.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val durationSeconds: Long = 0L,
    val isEncrypted: Boolean = true,
    val localAudioLevel: Float = 0f,
    val remoteAudioLevel: Float = 0f,
    val endReason: String? = null
)

data class DiscoveredHost(
    val serviceName: String,
    val hostName: String,
    val ipAddress: String,
    val port: Int,
    val sessionId: String = ""
)

data class WifiDirectPeer(
    val deviceName: String,
    val deviceAddress: String,
    val statusLabel: String,
    val isConnected: Boolean = false
)

data class QrSessionPayload(
    val ip: String,
    val port: Int,
    val sessionKeyBase64: String,
    val hostName: String,
    val sessionId: String,
    val wifiSsidHint: String = ""
)

data class UserProfilePrefs(
    val displayName: String = "",
    val selfPhoneNumber: String = "",
    val sharePhoneWithPeers: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val batteryOptimizationMode: Boolean = false
)
