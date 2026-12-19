package com.example.connectivity

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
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
import java.util.UUID

/**
 * Genuine Bluetooth Classic RFCOMM voice calling manager.
 * Works completely offline (no SIM mobile data or internet needed).
 */
class BluetoothVoiceManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val audioEngine: VoiceAudioEngine,
    private val onCallStateChanged: (ActiveCallState) -> Unit,
    private val onCallEndedRecord: (peerName: String, address: String, direction: CallDirection, durationSec: Long) -> Unit
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("f47ac10b-58cc-4372-a567-0e02b2c3d479")
        const val SERVICE_NAME = "TarongoCallBT"
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _isEnabled = MutableStateFlow(adapter?.isEnabled == true)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _localDeviceName = MutableStateFlow(Build.MODEL ?: "Android")
    val localDeviceName: StateFlow<String> = _localDeviceName.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var activeSocket: BluetoothSocket? = null
    private var activeWriter: VoiceProtocol.Writer? = null
    private var acceptJob: Job? = null
    private var callJob: Job? = null
    private var currentDirection: CallDirection = CallDirection.OUTGOING
    private var currentPeerName: String = ""
    private var currentPeerAddress: String = ""
    private var connectedAtMillis: Long = 0L
    private var receiverRegistered = false

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = state == BluetoothAdapter.STATE_ON
                    _isEnabled.value = enabled
                    if (enabled) {
                        refreshPairedDevices()
                    } else {
                        stopListening()
                        _isScanning.value = false
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
                BluetoothDevice.ACTION_FOUND -> {
                    if (!PermissionsHelper.hasBluetoothConnect(context)) return
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    device ?: return
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        .takeIf { it != Short.MIN_VALUE }?.toInt()
                    val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "ব্লুটুথ ডিভাইস"
                    val address = device.address ?: return
                    val isPaired = runCatching {
                        device.bondState == BluetoothDevice.BOND_BONDED
                    }.getOrDefault(false)
                    addOrUpdatePeer(
                        DiscoveredPeer(
                            id = "bt_$address",
                            name = name,
                            address = address,
                            channel = CallChannel.BLUETOOTH,
                            isPaired = isPaired,
                            rssi = rssi
                        )
                    )
                }
            }
        }
    }

    fun register() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(btReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(btReceiver, filter)
        }
        receiverRegistered = true
        refreshState()
    }

    fun unregister() {
        stopScan()
        stopListening()
        hangup(sendSignal = false)
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(btReceiver) }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        _isEnabled.value = adapter?.isEnabled == true
        if (PermissionsHelper.hasBluetoothConnect(context)) {
            runCatching { adapter?.name }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                _localDeviceName.value = it
            }
            refreshPairedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val bt = adapter ?: return
        if (!bt.isEnabled || !PermissionsHelper.hasBluetoothConnect(context)) return
        val paired = runCatching { bt.bondedDevices }.getOrNull().orEmpty()
        paired.forEach { device ->
            val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "পেয়ার ডিভাইস"
            val address = device.address ?: return@forEach
            addOrUpdatePeer(
                DiscoveredPeer(
                    id = "bt_$address",
                    name = name,
                    address = address,
                    channel = CallChannel.BLUETOOTH,
                    isPaired = true
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan(): Boolean {
        val bt = adapter ?: return false
        if (!bt.isEnabled || !PermissionsHelper.hasBluetooth(context)) return false
        refreshPairedDevices()
        return try {
            if (bt.isDiscovering) bt.cancelDiscovery()
            val started = bt.startDiscovery()
            _isScanning.value = started
            started
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!PermissionsHelper.hasBluetooth(context)) return
        runCatching {
            if (adapter?.isDiscovering == true) adapter.cancelDiscovery()
        }
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    fun startListening(): Boolean {
        val bt = adapter ?: return false
        if (!bt.isEnabled || !PermissionsHelper.hasBluetoothConnect(context)) return false
        if (_isListening.value) return true
        return try {
            val server = bt.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
            serverSocket = server
            _isListening.value = true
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
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    @SuppressLint("MissingPermission")
    fun startOutgoingCall(peer: DiscoveredPeer, callerName: String) {
        val bt = adapter ?: return
        if (!bt.isEnabled || !PermissionsHelper.hasBluetoothConnect(context)) return
        stopScan()
        currentDirection = CallDirection.OUTGOING
        currentPeerName = peer.name
        currentPeerAddress = peer.address
        connectedAtMillis = 0L

        onCallStateChanged(
            ActiveCallState(
                phase = CallPhase.CONNECTING,
                channel = CallChannel.BLUETOOTH,
                peerName = peer.name,
                peerAddress = peer.address,
                direction = CallDirection.OUTGOING,
                statusMessage = "ব্লুটুথে সংযুক্ত হচ্ছে…"
            )
        )

        callJob?.cancel()
        callJob = scope.launch(Dispatchers.IO) {
            try {
                val device = bt.getRemoteDevice(peer.address)
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                activeSocket = socket
                socket.connect()

                val writer = VoiceProtocol.Writer(socket.outputStream)
                activeWriter = writer
                writer.writeControl(VoiceProtocol.TYPE_RING, callerName)

                onCallStateChanged(
                    ActiveCallState(
                        phase = CallPhase.OUTGOING_RINGING,
                        channel = CallChannel.BLUETOOTH,
                        peerName = peer.name,
                        peerAddress = peer.address,
                        direction = CallDirection.OUTGOING,
                        statusMessage = "কল যাচ্ছে…"
                    )
                )

                readLoop(socket, writer)
            } catch (e: Exception) {
                finishCall("সংযোগ ব্যর্থ হয়েছে (${e.localizedMessage ?: "ডিভাইসটি অ্যাপে প্রস্তুত নয়"})")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleIncomingSocket(socket: BluetoothSocket) {
        activeSocket = socket
        currentDirection = CallDirection.INCOMING
        currentPeerAddress = socket.remoteDevice?.address.orEmpty()
        currentPeerName = runCatching { socket.remoteDevice?.name }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "ব্লুটুথ কলার"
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

    private fun readLoop(socket: BluetoothSocket, writer: VoiceProtocol.Writer) {
        val reader = VoiceProtocol.Reader(socket.inputStream)
        while (activeSocket === socket && socket.isConnected) {
            val frame = reader.readFrame()
            when (frame.type) {
                VoiceProtocol.TYPE_RING -> {
                    val incomingName = frame.payloadAsString().ifBlank { currentPeerName }
                    currentPeerName = incomingName
                    onCallStateChanged(
                        ActiveCallState(
                            phase = CallPhase.INCOMING_RINGING,
                            channel = CallChannel.BLUETOOTH,
                            peerName = incomingName,
                            peerAddress = currentPeerAddress,
                            direction = CallDirection.INCOMING,
                            statusMessage = "ব্লুটুথ কল আসছে…"
                        )
                    )
                }
                VoiceProtocol.TYPE_ACCEPT -> {
                    startAudioSession(writer)
                }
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
                                channel = CallChannel.BLUETOOTH,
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
                channel = CallChannel.BLUETOOTH,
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
                            channel = CallChannel.BLUETOOTH,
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
            onError = {
                finishCall("অডিও সংযোগ বিচ্ছিন্ন হয়েছে")
            }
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
                    channel = CallChannel.BLUETOOTH,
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

    private fun addOrUpdatePeer(peer: DiscoveredPeer) {
        val list = _peers.value.toMutableList()
        val index = list.indexOfFirst { it.address == peer.address }
        if (index >= 0) {
            val existing = list[index]
            list[index] = peer.copy(
                name = if (peer.name == "ব্লুটুথ ডিভাইস" && existing.name.isNotBlank()) existing.name else peer.name,
                isPaired = peer.isPaired || existing.isPaired
            )
        } else {
            list.add(peer)
        }
        _peers.value = list.sortedByDescending { it.isPaired }
    }
}
