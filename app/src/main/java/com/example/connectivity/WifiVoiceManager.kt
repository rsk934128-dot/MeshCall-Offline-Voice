package com.example.connectivity

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import com.example.audio.VoiceAudioEngine
import com.example.audio.VoiceProtocol
import com.example.core.PermissionsHelper
import com.example.data.model.ActiveCallState
import com.example.data.model.CallChannel
import com.example.data.model.CallDirection
import com.example.data.model.CallPhase
import com.example.data.model.DiscoveredPeer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * Genuine Wi-Fi Direct (P2P) + Local Wi-Fi / Hotspot LAN TCP voice calling manager.
 * Operates completely offline with SIM mobile data turned OFF.
 */
class WifiVoiceManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val audioEngine: VoiceAudioEngine,
    private val onCallStateChanged: (ActiveCallState) -> Unit,
    private val onCallEndedRecord: (peerName: String, address: String, direction: CallDirection, durationSec: Long) -> Unit
) {
    companion object {
        const val PORT = DiscoveredPeer.WIFI_CALL_PORT
        const val NSD_SERVICE_TYPE = "_tarongocall._tcp."
    }

    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val p2pManager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var p2pChannel: WifiP2pManager.Channel? = null

    private val _isWifiEnabled = MutableStateFlow(wifiManager?.isWifiEnabled == true)
    val isWifiEnabled: StateFlow<Boolean> = _isWifiEnabled.asStateFlow()

    private val _localIpAddress = MutableStateFlow<String?>(null)
    val localIpAddress: StateFlow<String?> = _localIpAddress.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _statusHint = MutableStateFlow("")
    val statusHint: StateFlow<String> = _statusHint.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var activeWriter: VoiceProtocol.Writer? = null
    private var acceptJob: Job? = null
    private var callJob: Job? = null
    private var currentDirection: CallDirection = CallDirection.OUTGOING
    private var currentPeerName: String = ""
    private var currentPeerAddress: String = ""
    private var connectedAtMillis: Long = 0L

    private var nsdRegistered = false
    private var nsdDiscovering = false
    private var p2pReceiverRegistered = false
    private var registeredServiceName = "Tarongo-${Build.MODEL?.take(12) ?: "Phone"}"

    private val p2pReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    _isWifiEnabled.value = wifiManager?.isWifiEnabled == true
                    refreshLocalIp()
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    if (PermissionsHelper.hasWifiDirect(context)) {
                        requestP2pPeers()
                    }
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    p2pChannel?.let { channel ->
                        p2pManager?.requestConnectionInfo(channel) { info ->
                            if (info?.groupFormed == true) {
                                val ownerIp = info.groupOwnerAddress?.hostAddress
                                if (!ownerIp.isNullOrBlank() && !info.isGroupOwner) {
                                    addOrUpdatePeer(
                                        DiscoveredPeer(
                                            id = "wifi_p2p_$ownerIp",
                                            name = "ওয়াই-ফাই ডিরেক্ট হোস্ট",
                                            address = ownerIp,
                                            channel = CallChannel.WIFI,
                                            isWifiDirect = true,
                                            port = PORT
                                        )
                                    )
                                }
                                refreshLocalIp()
                            }
                        }
                    }
                }
            }
        }
    }

    private val registrationListener = object : NsdManager.RegistrationListener {
        override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
            nsdRegistered = false
        }

        override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
            nsdRegistered = false
        }

        override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) {
            nsdRegistered = true
            registeredServiceName = serviceInfo?.serviceName ?: registeredServiceName
        }

        override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) {
            nsdRegistered = false
        }
    }

    private val discoveryListener = object : NsdManager.DiscoveryListener {
        override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
            nsdDiscovering = false
            _isScanning.value = false
        }

        override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
            nsdDiscovering = false
            _isScanning.value = false
        }

        override fun onDiscoveryStarted(serviceType: String?) {
            nsdDiscovering = true
            _isScanning.value = true
        }

        override fun onDiscoveryStopped(serviceType: String?) {
            nsdDiscovering = false
            _isScanning.value = false
        }

        override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
            val info = serviceInfo ?: return
            if (info.serviceName == registeredServiceName) return
            resolveNsdService(info)
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo?) {
            val name = serviceInfo?.serviceName ?: return
            _peers.value = _peers.value.filterNot { it.name == name && !it.isWifiDirect }
        }
    }

    fun register() {
        if (!p2pReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(p2pReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(p2pReceiver, filter)
            }
            p2pReceiverRegistered = true
        }
        val manager = p2pManager
        if (p2pChannel == null && manager != null) {
            p2pChannel = runCatching {
                manager.initialize(context, Looper.getMainLooper(), null)
            }.getOrNull()
        }
        refreshLocalIp()
    }

    fun unregister() {
        stopScan()
        stopListening()
        hangup(sendSignal = false)
        if (p2pReceiverRegistered) {
            runCatching { context.unregisterReceiver(p2pReceiver) }
            p2pReceiverRegistered = false
        }
    }

    fun refreshLocalIp() {
        _isWifiEnabled.value = wifiManager?.isWifiEnabled == true
        _localIpAddress.value = findLocalIpv4Address()
    }

    @SuppressLint("MissingPermission")
    fun startScan(): Boolean {
        refreshLocalIp()
        _isScanning.value = true
        var anyStarted = false

        // 1. NSD Local Wi-Fi / Hotspot discovery (zero location permission needed)
        val nsd = nsdManager
        if (!nsdDiscovering && nsd != null) {
            runCatching {
                nsd.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
                anyStarted = true
            }
        }

        // 2. Wi-Fi Direct peer discovery (when permission granted)
        val channel = p2pChannel
        val p2p = p2pManager
        if (p2p != null && channel != null && PermissionsHelper.hasWifiDirect(context)) {
            runCatching {
                p2p.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        requestP2pPeers()
                    }

                    override fun onFailure(reason: Int) {
                        _statusHint.value = "ওয়াই-ফাই ডিরেক্ট চালু না থাকলে হটস্পট ব্যবহার করুন"
                    }
                })
                anyStarted = true
            }
        }

        if (!anyStarted) {
            _isScanning.value = false
        }
        return anyStarted
    }

    fun stopScan() {
        val nsd = nsdManager
        if (nsdDiscovering && nsd != null) {
            runCatching { nsd.stopServiceDiscovery(discoveryListener) }
            nsdDiscovering = false
        }
        p2pChannel?.let { channel ->
            runCatching { p2pManager?.stopPeerDiscovery(channel, null) }
        }
        _isScanning.value = false
    }

    fun startListening(deviceName: String): Boolean {
        if (_isListening.value) return true
        refreshLocalIp()
        return try {
            val server = ServerSocket(PORT)
            serverSocket = server
            _isListening.value = true
            registerNsdService(deviceName)

            acceptJob = scope.launch(Dispatchers.IO) {
                while (_isListening.value) {
                    try {
                        val incoming = server.accept() ?: break
                        if (activeSocket != null) {
                            runCatching { incoming.close() }
                            continue
                        }
                        handleIncomingSocket(incoming)
                    } catch (_: IOException) {
                        break
                    }
                }
            }
            true
        } catch (_: Exception) {
            _isListening.value = false
            false
        }
    }

    fun stopListening() {
        _isListening.value = false
        acceptJob?.cancel()
        acceptJob = null
        unregisterNsdService()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    @SuppressLint("MissingPermission")
    fun connectOrCallPeer(peer: DiscoveredPeer, callerName: String) {
        if (peer.isWifiDirect && !peer.address.contains(".")) {
            val channel = p2pChannel ?: return
            if (!PermissionsHelper.hasWifiDirect(context)) return
            val config = WifiP2pConfig().apply { deviceAddress = peer.address }
            _statusHint.value = "${peer.name} এর সাথে ওয়াই-ফাই ডিরেক্ট সংযোগ হচ্ছে…"
            runCatching {
                p2pManager?.connect(channel, config, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        _statusHint.value = "সংযুক্ত! কল বাটনে আবার চাপুন"
                    }

                    override fun onFailure(reason: Int) {
                        _statusHint.value = "ওয়াই-ফাই ডিরেক্ট সংযোগ ব্যর্থ হয়েছে"
                    }
                })
            }
        } else {
            startOutgoingCall(peer, callerName)
        }
    }

    fun startOutgoingCall(peer: DiscoveredPeer, callerName: String) {
        val targetIp = peer.address.trim()
        if (targetIp.isBlank()) return
        currentDirection = CallDirection.OUTGOING
        currentPeerName = peer.name.ifBlank { targetIp }
        currentPeerAddress = targetIp
        connectedAtMillis = 0L

        onCallStateChanged(
            ActiveCallState(
                phase = CallPhase.CONNECTING,
                channel = CallChannel.WIFI,
                peerName = currentPeerName,
                peerAddress = targetIp,
                direction = CallDirection.OUTGOING,
                statusMessage = "ওয়াই-ফাই সংযোগ হচ্ছে…"
            )
        )

        callJob?.cancel()
        callJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(targetIp, peer.port), 6000)
                activeSocket = socket

                val writer = VoiceProtocol.Writer(socket.outputStream)
                activeWriter = writer
                writer.writeControl(VoiceProtocol.TYPE_RING, callerName)

                onCallStateChanged(
                    ActiveCallState(
                        phase = CallPhase.OUTGOING_RINGING,
                        channel = CallChannel.WIFI,
                        peerName = currentPeerName,
                        peerAddress = targetIp,
                        direction = CallDirection.OUTGOING,
                        statusMessage = "কল যাচ্ছে…"
                    )
                )

                readLoop(socket, writer)
            } catch (e: Exception) {
                finishCall("সংযোগ ব্যর্থ (${e.localizedMessage ?: "অপর ফোনে অ্যাপ চালু রাখুন"})")
            }
        }
    }

    private fun handleIncomingSocket(socket: Socket) {
        socket.tcpNoDelay = true
        activeSocket = socket
        currentDirection = CallDirection.INCOMING
        currentPeerAddress = socket.inetAddress?.hostAddress.orEmpty()
        currentPeerName = currentPeerAddress.ifBlank { "ওয়াই-ফাই কলার" }
        connectedAtMillis = 0L

        callJob?.cancel()
        callJob = scope.launch(Dispatchers.IO) {
            try {
                val writer = VoiceProtocol.Writer(socket.outputStream)
                activeWriter = writer
                readLoop(socket, writer)
            } catch (_: Exception) {
                finishCall("কল বিচ্ছিন্ন হয়েছে")
            }
        }
    }

    fun acceptIncomingCall() {
        val writer = activeWriter ?: return
        scope.launch(Dispatchers.IO) {
            try {
                writer.writeControl(VoiceProtocol.TYPE_ACCEPT)
                startAudioSession(writer)
            } catch (_: Exception) {
                finishCall("কল রিসিভ করা যায়নি")
            }
        }
    }

    fun rejectIncomingCall() {
        scope.launch(Dispatchers.IO) {
            runCatching { activeWriter?.writeControl(VoiceProtocol.TYPE_REJECT) }
            finishCall("কল কাটা হয়েছে")
        }
    }

    fun hangup(sendSignal: Boolean = true) {
        val writer = activeWriter
        if (sendSignal && writer != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { writer.writeControl(VoiceProtocol.TYPE_HANGUP) }
                finishCall("কল শেষ হয়েছে")
            }
        } else {
            finishCall("কল শেষ হয়েছে")
        }
    }

    private fun readLoop(socket: Socket, writer: VoiceProtocol.Writer) {
        val reader = VoiceProtocol.Reader(socket.inputStream)
        while (activeSocket === socket && !socket.isClosed) {
            val frame = reader.readFrame()
            when (frame.type) {
                VoiceProtocol.TYPE_RING -> {
                    val incomingName = frame.payloadAsString().ifBlank { currentPeerName }
                    currentPeerName = incomingName
                    onCallStateChanged(
                        ActiveCallState(
                            phase = CallPhase.INCOMING_RINGING,
                            channel = CallChannel.WIFI,
                            peerName = incomingName,
                            peerAddress = currentPeerAddress,
                            direction = CallDirection.INCOMING,
                            statusMessage = "ওয়াই-ফাই কল আসছে…"
                        )
                    )
                }
                VoiceProtocol.TYPE_ACCEPT -> startAudioSession(writer)
                VoiceProtocol.TYPE_REJECT -> {
                    finishCall("অপর প্রান্ত কল কেটে দিয়েছে")
                    return
                }
                VoiceProtocol.TYPE_HANGUP -> {
                    finishCall("কল শেষ হয়েছে")
                    return
                }
                VoiceProtocol.TYPE_AUDIO -> {
                    val remoteLevel = audioEngine.playRemoteAudio(frame.payload)
                    if (connectedAtMillis > 0L) {
                        val elapsed = (System.currentTimeMillis() - connectedAtMillis) / 1000L
                        onCallStateChanged(
                            ActiveCallState(
                                phase = CallPhase.CONNECTED,
                                channel = CallChannel.WIFI,
                                peerName = currentPeerName,
                                peerAddress = currentPeerAddress,
                                direction = currentDirection,
                                startedAtMillis = connectedAtMillis,
                                durationSeconds = elapsed,
                                isMuted = audioEngine.isMuted(),
                                remoteAudioLevel = remoteLevel,
                                statusMessage = "কথা চলছে"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun startAudioSession(writer: VoiceProtocol.Writer) {
        connectedAtMillis = System.currentTimeMillis()
        onCallStateChanged(
            ActiveCallState(
                phase = CallPhase.CONNECTED,
                channel = CallChannel.WIFI,
                peerName = currentPeerName,
                peerAddress = currentPeerAddress,
                direction = currentDirection,
                startedAtMillis = connectedAtMillis,
                durationSeconds = 0L,
                isMuted = audioEngine.isMuted(),
                statusMessage = "কথা চলছে"
            )
        )
        audioEngine.start(
            writer = writer,
            onLocalLevel = { level ->
                if (connectedAtMillis > 0L) {
                    val elapsed = (System.currentTimeMillis() - connectedAtMillis) / 1000L
                    onCallStateChanged(
                        ActiveCallState(
                            phase = CallPhase.CONNECTED,
                            channel = CallChannel.WIFI,
                            peerName = currentPeerName,
                            peerAddress = currentPeerAddress,
                            direction = currentDirection,
                            startedAtMillis = connectedAtMillis,
                            durationSeconds = elapsed,
                            isMuted = audioEngine.isMuted(),
                            localAudioLevel = level,
                            statusMessage = "কথা চলছে"
                        )
                    )
                }
            },
            onError = { finishCall("অডিও সংযোগ বিচ্ছিন্ন হয়েছে") }
        )
    }

    private fun finishCall(message: String) {
        val hadSession = activeSocket != null || connectedAtMillis > 0L
        val duration = if (connectedAtMillis > 0L) {
            ((System.currentTimeMillis() - connectedAtMillis) / 1000L).coerceAtLeast(1L)
        } else 0L
        val peerNameSnapshot = currentPeerName
        val peerAddressSnapshot = currentPeerAddress
        val directionSnapshot = if (currentDirection == CallDirection.INCOMING && connectedAtMillis == 0L) {
            CallDirection.MISSED
        } else {
            currentDirection
        }

        audioEngine.stop()
        runCatching { activeSocket?.close() }
        activeSocket = null
        activeWriter = null
        connectedAtMillis = 0L

        if (hadSession && peerAddressSnapshot.isNotBlank()) {
            onCallEndedRecord(peerNameSnapshot, peerAddressSnapshot, directionSnapshot, duration)
            onCallStateChanged(
                ActiveCallState(
                    phase = CallPhase.ENDED,
                    channel = CallChannel.WIFI,
                    peerName = peerNameSnapshot,
                    peerAddress = peerAddressSnapshot,
                    direction = directionSnapshot,
                    durationSeconds = duration,
                    statusMessage = message
                )
            )
        } else {
            onCallStateChanged(ActiveCallState(phase = CallPhase.IDLE))
        }
    }

    private fun registerNsdService(deviceName: String) {
        val nsd = nsdManager ?: return
        if (nsdRegistered) return
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "Tarongo-$deviceName".take(32)
            serviceType = NSD_SERVICE_TYPE
            port = PORT
        }
        runCatching {
            nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        }
    }

    private fun unregisterNsdService() {
        val nsd = nsdManager ?: return
        if (!nsdRegistered) return
        runCatching { nsd.unregisterService(registrationListener) }
        nsdRegistered = false
    }

    @Suppress("DEPRECATION")
    private fun resolveNsdService(serviceInfo: NsdServiceInfo) {
        val manager = nsdManager ?: return
        runCatching {
            manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit

                override fun onServiceResolved(resolved: NsdServiceInfo?) {
                    val hostIp = resolved?.host?.hostAddress ?: return
                    if (hostIp == _localIpAddress.value) return
                    val displayName = resolved.serviceName.removePrefix("Tarongo-").ifBlank { hostIp }
                    addOrUpdatePeer(
                        DiscoveredPeer(
                            id = "wifi_nsd_$hostIp",
                            name = displayName,
                            address = hostIp,
                            channel = CallChannel.WIFI,
                            isWifiDirect = false,
                            port = resolved.port.takeIf { it > 0 } ?: PORT
                        )
                    )
                }
            })
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestP2pPeers() {
        val channel = p2pChannel ?: return
        p2pManager?.requestPeers(channel) { list ->
            list?.deviceList?.forEach { device ->
                addOrUpdatePeer(
                    DiscoveredPeer(
                        id = "wifi_p2p_${device.deviceAddress}",
                        name = device.deviceName.ifBlank { "ওয়াই-ফাই ডিরেক্ট ফোন" },
                        address = device.deviceAddress,
                        channel = CallChannel.WIFI,
                        isWifiDirect = true,
                        port = PORT
                    )
                )
            }
        }
    }

    private fun addOrUpdatePeer(peer: DiscoveredPeer) {
        val list = _peers.value.toMutableList()
        val index = list.indexOfFirst { it.address == peer.address }
        if (index >= 0) {
            list[index] = peer
        } else {
            list.add(peer)
        }
        _peers.value = list
    }

    private fun findLocalIpv4Address(): String? {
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
}
