package com.example.data.model

enum class CallChannel {
    BLUETOOTH,
    WIFI,
    SIM
}

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED
}

enum class CallPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    CONNECTING,
    CONNECTED,
    ENDED
}

data class DiscoveredPeer(
    val id: String,
    val name: String,
    val address: String,
    val channel: CallChannel,
    val isPaired: Boolean = false,
    val isWifiDirect: Boolean = false,
    val rssi: Int? = null,
    val port: Int = WIFI_CALL_PORT
) {
    companion object {
        const val WIFI_CALL_PORT = 49152
    }
}

data class ActiveCallState(
    val phase: CallPhase = CallPhase.IDLE,
    val channel: CallChannel = CallChannel.BLUETOOTH,
    val peerName: String = "",
    val peerAddress: String = "",
    val direction: CallDirection = CallDirection.OUTGOING,
    val startedAtMillis: Long = 0L,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val localAudioLevel: Float = 0f,
    val remoteAudioLevel: Float = 0f,
    val statusMessage: String = ""
)

data class SimSlotInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val number: String = ""
)

data class SimCallState(
    val isRinging: Boolean = false,
    val isOffHook: Boolean = false,
    val phoneNumber: String = "",
    val sims: List<SimSlotInfo> = emptyList(),
    val selectedSimIndex: Int = 0,
    val isMobileDataEnabled: Boolean = false,
    val isAirplaneMode: Boolean = false,
    val hasSimCard: Boolean = false,
    val statusMessage: String = ""
)
