package com.example.connectivity

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.telephony.TelephonyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

enum class BridgeRole {
    HOST,
    CLIENT
}

enum class BridgeConnectionState {
    DISCONNECTED,
    LISTENING,
    CONNECTING,
    CONNECTED
}

data class BridgeHostStatus(
    val hostName: String = "",
    val hostIp: String = "",
    val hasSim: Boolean = false,
    val carrierName: String = "",
    val simSlotCount: Int = 0,
    val mobileDataOn: Boolean = false,
    val hotspotActive: Boolean = false,
    val callState: String = "IDLE",
    val callNumber: String = ""
)

data class BridgeEventEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val text: String
)

data class BridgeUiState(
    val role: BridgeRole = BridgeRole.HOST,
    val connectionState: BridgeConnectionState = BridgeConnectionState.DISCONNECTED,
    val peerName: String = "",
    val peerAddress: String = "",
    val hostIp: String = "",
    val hostStatus: BridgeHostStatus = BridgeHostStatus(),
    val internetRequestPending: Boolean = false,
    val statusMessage: String = "",
    val events: List<BridgeEventEntry> = emptyList()
)

/**
 * Real two-phone TCP control bridge (Port 49153) over Wi-Fi Hotspot / Local LAN.
 * Allows a SIM Host phone (Phone 1) to sync incoming SIM calls, accept remote
 * dial / answer / reject commands, and share mobile-data/hotspot readiness with
 * a Companion phone (Phone 2) without needing cloud servers.
 */
class SimBridgeManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onRemoteDialRequest: (number: String, simSlot: Int) -> Unit,
    private val onRemoteAcceptCall: () -> Unit,
    private val onRemoteEndCall: () -> Unit,
    private val onRemoteInternetRequest: () -> Unit,
    private val onHostCallStateBroadcast: (state: String, number: String, carrier: String) -> Unit
) {
    companion object {
        const val BRIDGE_PORT = 49153
    }

    private val _state = MutableStateFlow(BridgeUiState())
    val state: StateFlow<BridgeUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var writer: BufferedWriter? = null
    private var serverJob: Job? = null
    private var readJob: Job? = null
    private var statusPollJob: Job? = null
    private var deviceName: String = "Tarongo"

    fun setRole(role: BridgeRole) {
        if (_state.value.role == role) return
        stopAll()
        _state.value = BridgeUiState(
            role = role,
            hostIp = findLocalIpv4().orEmpty()
        )
    }

    fun updateDeviceName(name: String) {
        if (name.isNotBlank()) deviceName = name
    }

    fun refreshHostIp() {
        _state.value = _state.value.copy(hostIp = findLocalIpv4().orEmpty())
    }

    fun startHostServer(getCurrentStatus: () -> BridgeHostStatus) {
        if (_state.value.connectionState == BridgeConnectionState.LISTENING ||
            _state.value.connectionState == BridgeConnectionState.CONNECTED
        ) return

        val ip = findLocalIpv4().orEmpty()
        _state.value = _state.value.copy(
            role = BridgeRole.HOST,
            hostIp = ip,
            connectionState = BridgeConnectionState.LISTENING,
            statusMessage = "সঙ্গী ফোনের সংযোগের অপেক্ষায়…"
        )
        addEvent("সিম হোস্ট সার্ভার চালু (পোর্ট $BRIDGE_PORT)")

        serverJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(BRIDGE_PORT)
                serverSocket = server
                while (!server.isClosed) {
                    val socket = server.accept() ?: break
                    handleNewConnection(socket, isHost = true, getCurrentStatus = getCurrentStatus)
                }
            } catch (_: Exception) {
                if (_state.value.connectionState != BridgeConnectionState.DISCONNECTED) {
                    _state.value = _state.value.copy(
                        connectionState = BridgeConnectionState.DISCONNECTED,
                        statusMessage = "হোস্ট সার্ভার বন্ধ হয়েছে"
                    )
                }
            }
        }
    }

    fun connectToHost(hostIpInput: String) {
        val targetIp = hostIpInput.trim()
        if (targetIp.isEmpty()) {
            _state.value = _state.value.copy(statusMessage = "সঠিক হোস্ট আইপি দিন")
            return
        }
        stopAll()
        _state.value = _state.value.copy(
            role = BridgeRole.CLIENT,
            connectionState = BridgeConnectionState.CONNECTING,
            peerAddress = targetIp,
            statusMessage = "$targetIp এর সাথে সংযুক্ত হচ্ছে…"
        )
        addEvent("হোস্টে সংযোগের চেষ্টা: $targetIp")

        readJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(targetIp, BRIDGE_PORT), 6000)
                handleNewConnection(socket, isHost = false, getCurrentStatus = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    connectionState = BridgeConnectionState.DISCONNECTED,
                    statusMessage = "সংযোগ ব্যর্থ: হোস্ট ফোনে সিম ব্রিজ চালু রাখুন"
                )
                addEvent("সংযোগ ব্যর্থ (${e.localizedMessage ?: "সময় শেষ"})")
            }
        }
    }

    private fun handleNewConnection(
        socket: Socket,
        isHost: Boolean,
        getCurrentStatus: (() -> BridgeHostStatus)?
    ) {
        runCatching { activeSocket?.close() }
        activeSocket = socket
        val remoteIp = socket.inetAddress?.hostAddress.orEmpty()
        val bw = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        writer = bw

        _state.value = _state.value.copy(
            connectionState = BridgeConnectionState.CONNECTED,
            peerAddress = remoteIp,
            statusMessage = if (isHost) "সঙ্গী ফোন সংযুক্ত!" else "সিম হোস্ট সংযুক্ত!"
        )
        addEvent(if (isHost) "সঙ্গী ফোন যুক্ত হয়েছে: $remoteIp" else "হোস্ট ফোনের সাথে যুক্ত: $remoteIp")

        sendRaw("HELLO|${sanitize(deviceName)}|${if (isHost) "HOST" else "CLIENT"}")

        if (isHost && getCurrentStatus != null) {
            sendHostStatus(getCurrentStatus())
            statusPollJob?.cancel()
            statusPollJob = scope.launch(Dispatchers.IO) {
                while (activeSocket === socket && !socket.isClosed) {
                    delay(4000L)
                    sendHostStatus(getCurrentStatus())
                }
            }
        }

        val readerJob = scope.launch(Dispatchers.IO) {
            try {
                val br = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (activeSocket === socket && !socket.isClosed) {
                    val line = br.readLine() ?: break
                    processIncomingLine(line, isHost)
                }
            } catch (_: Exception) {
                // Socket disconnected
            } finally {
                if (activeSocket === socket) {
                    activeSocket = null
                    writer = null
                    statusPollJob?.cancel()
                    val nextState = if (isHost && serverSocket != null && serverSocket?.isClosed == false) {
                        BridgeConnectionState.LISTENING
                    } else {
                        BridgeConnectionState.DISCONNECTED
                    }
                    _state.value = _state.value.copy(
                        connectionState = nextState,
                        peerName = "",
                        statusMessage = if (nextState == BridgeConnectionState.LISTENING) {
                            "সঙ্গী ফোন বিচ্ছিন্ন — আবার অপেক্ষায়…"
                        } else {
                            "সংযোগ বিচ্ছিন্ন হয়েছে"
                        }
                    )
                    addEvent("সংযোগ বিচ্ছিন্ন")
                }
            }
        }
        if (isHost) {
            readJob = readerJob
        }
    }

    private fun processIncomingLine(line: String, isHost: Boolean) {
        val parts = line.split("|")
        val cmd = parts.firstOrNull() ?: return
        when (cmd) {
            "HELLO" -> {
                val remoteName = parts.getOrNull(1).orEmpty().ifBlank { "সংযুক্ত ফোন" }
                _state.value = _state.value.copy(peerName = remoteName)
                addEvent("পরিচয় প্রাপ্ত: $remoteName")
            }
            "STATUS" -> if (!isHost) {
                val status = BridgeHostStatus(
                    hostName = parts.getOrNull(1).orEmpty(),
                    hostIp = parts.getOrNull(2).orEmpty(),
                    hasSim = parts.getOrNull(3) == "1",
                    carrierName = parts.getOrNull(4).orEmpty(),
                    simSlotCount = parts.getOrNull(5)?.toIntOrNull() ?: 0,
                    mobileDataOn = parts.getOrNull(6) == "1",
                    hotspotActive = parts.getOrNull(7) == "1",
                    callState = parts.getOrNull(8).orEmpty().ifBlank { "IDLE" },
                    callNumber = parts.getOrNull(9).orEmpty()
                )
                _state.value = _state.value.copy(hostStatus = status)
            }
            "CALL_EVENT" -> if (!isHost) {
                val callState = parts.getOrNull(1).orEmpty()
                val number = parts.getOrNull(2).orEmpty()
                val carrier = parts.getOrNull(3).orEmpty()
                _state.value = _state.value.copy(
                    hostStatus = _state.value.hostStatus.copy(
                        callState = callState,
                        callNumber = number,
                        carrierName = carrier.ifBlank { _state.value.hostStatus.carrierName }
                    )
                )
                if (callState == TelephonyManager.EXTRA_STATE_RINGING) {
                    addEvent("হোস্ট সিমে কল আসছে: ${number.ifBlank { "অজানা নম্বর" }}")
                } else if (callState == TelephonyManager.EXTRA_STATE_OFFHOOK) {
                    addEvent("হোস্ট সিম কল চলছে")
                } else {
                    addEvent("হোস্ট সিম কল শেষ")
                }
                onHostCallStateBroadcast(callState, number, carrier)
            }
            "CMD_DIAL" -> if (isHost) {
                val number = parts.getOrNull(1).orEmpty()
                val slot = parts.getOrNull(2)?.toIntOrNull() ?: 0
                if (number.isNotBlank()) {
                    addEvent("সঙ্গী ফোন থেকে কল অনুরোধ: $number")
                    onRemoteDialRequest(number, slot)
                }
            }
            "CMD_ACCEPT" -> if (isHost) {
                addEvent("সঙ্গী ফোন থেকে কল রিসিভ অনুরোধ")
                onRemoteAcceptCall()
            }
            "CMD_END" -> if (isHost) {
                addEvent("সঙ্গী ফোন থেকে কল কাটার অনুরোধ")
                onRemoteEndCall()
            }
            "CMD_NET_REQ" -> if (isHost) {
                _state.value = _state.value.copy(internetRequestPending = true)
                addEvent("সঙ্গী ফোন হটস্পট/ইন্টারনেট চালু করতে বলেছে")
                onRemoteInternetRequest()
            }
            "ACK_NET" -> if (!isHost) {
                val msg = parts.getOrNull(1).orEmpty().ifBlank { "হোস্ট সাড়া দিয়েছে" }
                addEvent(msg)
                _state.value = _state.value.copy(statusMessage = msg)
            }
        }
    }

    fun sendHostStatus(status: BridgeHostStatus) {
        if (_state.value.role != BridgeRole.HOST || activeSocket == null) return
        val line = listOf(
            "STATUS",
            sanitize(status.hostName),
            sanitize(status.hostIp),
            if (status.hasSim) "1" else "0",
            sanitize(status.carrierName),
            status.simSlotCount.toString(),
            if (status.mobileDataOn) "1" else "0",
            if (status.hotspotActive) "1" else "0",
            sanitize(status.callState),
            sanitize(status.callNumber)
        ).joinToString("|")
        sendRaw(line)
    }

    fun broadcastHostCallEvent(callState: String, number: String, carrier: String) {
        if (_state.value.role != BridgeRole.HOST || activeSocket == null) return
        sendRaw("CALL_EVENT|${sanitize(callState)}|${sanitize(number)}|${sanitize(carrier)}")
    }

    fun sendRemoteDial(number: String, simSlot: Int = 0) {
        val cleaned = number.trim()
        if (cleaned.isEmpty()) return
        sendRaw("CMD_DIAL|${sanitize(cleaned)}|$simSlot")
        addEvent("হোস্টে কল নির্দেশ পাঠানো হয়েছে: $cleaned")
    }

    fun sendRemoteAccept() {
        sendRaw("CMD_ACCEPT")
        addEvent("হোস্টে কল রিসিভ নির্দেশ পাঠানো হয়েছে")
    }

    fun sendRemoteEnd() {
        sendRaw("CMD_END")
        addEvent("হোস্টে কল কাটার নির্দেশ পাঠানো হয়েছে")
    }

    fun sendInternetRequest() {
        sendRaw("CMD_NET_REQ")
        addEvent("হোস্টে ইন্টারনেট/হটস্পট অনুরোধ পাঠানো হয়েছে")
    }

    fun acknowledgeInternetRequest(message: String = "হোস্ট হটস্পট/ডেটা সেটিংস খুলেছে") {
        _state.value = _state.value.copy(internetRequestPending = false)
        sendRaw("ACK_NET|${sanitize(message)}")
    }

    fun clearInternetRequestBanner() {
        _state.value = _state.value.copy(internetRequestPending = false)
    }

    fun stopAll() {
        statusPollJob?.cancel()
        statusPollJob = null
        readJob?.cancel()
        readJob = null
        serverJob?.cancel()
        serverJob = null
        runCatching { activeSocket?.close() }
        activeSocket = null
        writer = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = _state.value.copy(
            connectionState = BridgeConnectionState.DISCONNECTED,
            peerName = "",
            internetRequestPending = false,
            statusMessage = "সিম ব্রিজ বন্ধ"
        )
    }

    fun openHotspotSettings() {
        val intents = listOf(
            Intent().apply {
                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openMobileDataSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun openWifiSettings() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun checkLocalInternetReachable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return runCatching {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    fun isHotspotLikelyActive(): Boolean {
        val ip = findLocalIpv4() ?: return false
        return ip.startsWith("192.168.43.") || ip.startsWith("192.168.137.") || ip.endsWith(".1")
    }

    private fun sendRaw(line: String) {
        val bw = writer ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                bw.write(line)
                bw.write("\n")
                bw.flush()
            }
        }
    }

    private fun addEvent(text: String) {
        val updated = (listOf(BridgeEventEntry(text = text)) + _state.value.events).take(8)
        _state.value = _state.value.copy(events = updated)
    }

    private fun sanitize(value: String): String = value.replace("|", " ").replace("\n", " ").trim()

    fun findLocalIpv4(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.flatMap { intf ->
                intf.inetAddresses?.toList().orEmpty()
            }?.firstOrNull { addr ->
                !addr.isLoopbackAddress && addr is Inet4Address &&
                    (addr.hostAddress?.startsWith("192.168.") == true ||
                        addr.hostAddress?.startsWith("10.") == true ||
                        addr.hostAddress?.startsWith("172.") == true)
            }?.hostAddress
        }.getOrNull()
    }

    fun guessGatewayIp(): String {
        val local = findLocalIpv4() ?: return "192.168.43.1"
        return local.substringBeforeLast(".") + ".1"
    }
}
