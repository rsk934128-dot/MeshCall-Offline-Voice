package com.example.ui

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TarongoApplication
import com.example.audio.VoiceAudioEngine
import com.example.connectivity.BluetoothVoiceManager
import com.example.connectivity.BridgeConnectionState
import com.example.connectivity.BridgeHostStatus
import com.example.connectivity.BridgeRole
import com.example.connectivity.BridgeUiState
import com.example.connectivity.SimBridgeManager
import com.example.connectivity.WifiVoiceManager
import com.example.core.AppPreferences
import com.example.core.AudioQualityPreset
import com.example.core.AudioSettings
import com.example.core.PermissionsHelper
import com.example.data.local.CallLogEntity
import com.example.data.local.SavedPeerEntity
import com.example.data.model.ActiveCallState
import com.example.data.model.CallChannel
import com.example.data.model.CallDirection
import com.example.data.model.CallPhase
import com.example.data.model.DiscoveredPeer
import com.example.data.model.SimCallState
import com.example.service.VoiceCallService
import com.example.telecom.SystemSupportManager
import com.example.telecom.SystemSupportState
import com.example.telecom.TarongoInCallService
import com.example.telephony.SimCallEventBus
import com.example.telephony.SimCallManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    CONNECT,
    NEARBY,
    SIM_CALL,
    HISTORY
}

enum class NearbyPeerFilter {
    ALL,
    BLUETOOTH,
    WIFI_DIRECT,
    READY
}

data class PermissionSnapshot(
    val bluetooth: Boolean = false,
    val wifiDirect: Boolean = false,
    val audio: Boolean = false,
    val sim: Boolean = false,
    val notifications: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TarongoApplication
    private val repository = app.callRepository
    private val audioEngine = VoiceAudioEngine(application)
    private val systemAudioManager = application.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val simCallManager = SimCallManager(application)
    val systemSupportManager = SystemSupportManager(application)
    val systemSupportState: StateFlow<SystemSupportState> = systemSupportManager.state

    private var callTimerJob: Job? = null
    private var lastSimCallNumber: String = ""
    private var lastSimCallDirection: CallDirection = CallDirection.OUTGOING
    private var simConnectedAtMillis: Long = 0L

    val appPreferences = AppPreferences(application)
    val language: StateFlow<String> = appPreferences.language
    val audioSettings: StateFlow<AudioSettings> = appPreferences.audioSettings

    private val _showCallForwarding = MutableStateFlow(false)
    val showCallForwarding: StateFlow<Boolean> = _showCallForwarding.asStateFlow()

    private val _lastMeshPeer = MutableStateFlow<DiscoveredPeer?>(null)
    val lastMeshPeer: StateFlow<DiscoveredPeer?> = _lastMeshPeer.asStateFlow()

    private val _isCallScreenMinimized = MutableStateFlow(false)
    val isCallScreenMinimized: StateFlow<Boolean> = _isCallScreenMinimized.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.CONNECT)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showSimBridge = MutableStateFlow(false)
    val showSimBridge: StateFlow<Boolean> = _showSimBridge.asStateFlow()

    private val _showSystemSupport = MutableStateFlow(false)
    val showSystemSupport: StateFlow<Boolean> = _showSystemSupport.asStateFlow()

    val isDarkTheme: StateFlow<Boolean> = appPreferences.darkTheme

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _activeCall = MutableStateFlow(ActiveCallState())
    val activeCall: StateFlow<ActiveCallState> = _activeCall.asStateFlow()

    private val _dialedNumber = MutableStateFlow("")
    val dialedNumber: StateFlow<String> = _dialedNumber.asStateFlow()

    private val _historyFilter = MutableStateFlow<CallChannel?>(null)
    val historyFilter: StateFlow<CallChannel?> = _historyFilter.asStateFlow()

    private val _nearbyFilter = MutableStateFlow(NearbyPeerFilter.ALL)
    val nearbyFilter: StateFlow<NearbyPeerFilter> = _nearbyFilter.asStateFlow()

    private val _nearbySearchQuery = MutableStateFlow("")
    val nearbySearchQuery: StateFlow<String> = _nearbySearchQuery.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _isListeningMode = MutableStateFlow(false)
    val isListeningMode: StateFlow<Boolean> = _isListeningMode.asStateFlow()

    private val _deviceDisplayName = MutableStateFlow(Build.MODEL ?: "Android Phone")
    val deviceDisplayName: StateFlow<String> = _deviceDisplayName.asStateFlow()

    val callLogs: StateFlow<List<CallLogEntity>> = repository.callLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedPeers: StateFlow<List<SavedPeerEntity>> = repository.savedPeers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val simState: StateFlow<SimCallState> = simCallManager.state

    private val bluetoothManager = BluetoothVoiceManager(
        context = application,
        scope = viewModelScope,
        audioEngine = audioEngine,
        onCallStateChanged = ::handleCallStateUpdate,
        onCallEndedRecord = { name, address, direction, duration ->
            viewModelScope.launch {
                repository.recordCall(name, address, CallChannel.BLUETOOTH, direction, duration)
                if (duration > 0L) {
                    repository.savePeer(name, address, CallChannel.BLUETOOTH)
                }
            }
        }
    )

    private val wifiManager = WifiVoiceManager(
        context = application,
        scope = viewModelScope,
        audioEngine = audioEngine,
        onCallStateChanged = ::handleCallStateUpdate,
        onCallEndedRecord = { name, address, direction, duration ->
            viewModelScope.launch {
                repository.recordCall(name, address, CallChannel.WIFI, direction, duration)
                if (duration > 0L) {
                    repository.savePeer(name, address, CallChannel.WIFI)
                }
            }
        }
    )

    val btEnabled: StateFlow<Boolean> = bluetoothManager.isEnabled
    val btScanning: StateFlow<Boolean> = bluetoothManager.isScanning
    val btListening: StateFlow<Boolean> = bluetoothManager.isListening
    val btPeers: StateFlow<List<DiscoveredPeer>> = bluetoothManager.peers

    val wifiEnabled: StateFlow<Boolean> = wifiManager.isWifiEnabled
    val wifiLocalIp: StateFlow<String?> = wifiManager.localIpAddress
    val wifiScanning: StateFlow<Boolean> = wifiManager.isScanning
    val wifiListening: StateFlow<Boolean> = wifiManager.isListening
    val wifiPeers: StateFlow<List<DiscoveredPeer>> = wifiManager.peers
    val wifiStatusHint: StateFlow<String> = wifiManager.statusHint

    private val simBridgeManager = SimBridgeManager(
        context = application,
        scope = viewModelScope,
        onRemoteDialRequest = { number, slot ->
            viewModelScope.launch {
                simCallManager.selectSim(slot)
                placeSimCall(number)
                emitToast("সঙ্গী ফোন থেকে সিম কল: $number")
            }
        },
        onRemoteAcceptCall = {
            viewModelScope.launch {
                acceptIncomingSimCall()
                emitToast("সঙ্গী ফোন থেকে কল রিসিভ নির্দেশ")
            }
        },
        onRemoteEndCall = {
            viewModelScope.launch {
                endSimCall()
                emitToast("সঙ্গী ফোন থেকে কল কাটা নির্দেশ")
            }
        },
        onRemoteInternetRequest = {
            viewModelScope.launch {
                _showSimBridge.value = true
                emitToast("সঙ্গী ফোন হটস্পট/নেট চালু করতে বলেছে!")
            }
        },
        onHostCallStateBroadcast = { state, number, carrier ->
            viewModelScope.launch {
                handleRemoteHostCallEvent(state, number, carrier)
            }
        }
    )

    val bridgeState: StateFlow<BridgeUiState> = simBridgeManager.state

    init {
        refreshPermissions()
        bluetoothManager.register()
        wifiManager.register()
        simCallManager.refreshStatus()

        viewModelScope.launch {
            bluetoothManager.localDeviceName.collect { name ->
                if (name.isNotBlank()) {
                    _deviceDisplayName.value = name
                    simBridgeManager.updateDeviceName(name)
                }
            }
        }

        viewModelScope.launch {
            SimCallEventBus.events.collect { event ->
                event ?: return@collect
                simCallManager.onPhoneStateEvent(event.state, event.number)
                handleSimPhoneStateForActiveScreen(event.state, event.number)
                val carrier = simState.value.sims.getOrNull(simState.value.selectedSimIndex)?.carrierName.orEmpty()
                simBridgeManager.broadcastHostCallEvent(event.state, event.number, carrier)
            }
        }

        viewModelScope.launch {
            appPreferences.audioSettings.collect { settings ->
                audioEngine.applySettings(settings)
            }
        }

        // Start passive local Wi-Fi listener if desired; safe even with mobile data OFF
        startListeningIfReady()
    }

    fun selectTab(tab: AppTab) {
        _showSimBridge.value = false
        _showSystemSupport.value = false
        _showCallForwarding.value = false
        _selectedTab.value = tab
        if (tab == AppTab.SIM_CALL) {
            simCallManager.refreshStatus()
        } else if (tab == AppTab.CONNECT || tab == AppTab.NEARBY) {
            refreshConnectivity()
        }
    }

    fun openSimBridge() {
        simCallManager.refreshStatus()
        simBridgeManager.refreshHostIp()
        _showSystemSupport.value = false
        _showCallForwarding.value = false
        _showSimBridge.value = true
    }

    fun closeSimBridge() {
        _showSimBridge.value = false
    }

    fun openSystemSupport() {
        systemSupportManager.refresh()
        _showSimBridge.value = false
        _showCallForwarding.value = false
        _showSystemSupport.value = true
    }

    fun closeSystemSupport() {
        _showSystemSupport.value = false
    }

    fun openCallForwarding() {
        simCallManager.refreshStatus()
        _showSimBridge.value = false
        _showSystemSupport.value = false
        _showCallForwarding.value = true
    }

    fun closeCallForwarding() {
        _showCallForwarding.value = false
    }

    fun setLanguage(lang: String) {
        appPreferences.setLanguage(lang)
    }

    fun setAudioQuality(preset: AudioQualityPreset) {
        appPreferences.updateAudioSettings { it.copy(quality = preset) }
    }

    fun setEchoCanceler(enabled: Boolean) {
        appPreferences.updateAudioSettings { it.copy(echoCancelerEnabled = enabled) }
    }

    fun setNoiseSuppressor(enabled: Boolean) {
        appPreferences.updateAudioSettings { it.copy(noiseSuppressorEnabled = enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        appPreferences.updateAudioSettings { it.copy(autoReconnectEnabled = enabled) }
    }

    fun dialMmiCode(code: String) {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) return
        val started = simCallManager.placeSimCall(cleaned)
        if (!started) {
            emitToast(
                if (language.value == AppPreferences.LANG_EN) "Could not launch MMI code"
                else "MMI কোড ডায়াল করা যায়নি"
            )
        }
    }

    fun refreshSystemSupport() {
        systemSupportManager.refresh()
        refreshPermissions()
    }

    fun registerVirtualPhoneAccount() {
        val ok = systemSupportManager.registerVirtualPhoneAccount()
        emitToast(if (ok) "ভার্চুয়াল কলিং অ্যাকাউন্ট যুক্ত হয়েছে ✓" else "অ্যাকাউন্ট নিবন্ধন ব্যর্থ")
    }

    fun unregisterVirtualPhoneAccount() {
        systemSupportManager.unregisterVirtualPhoneAccount()
        emitToast("ভার্চুয়াল অ্যাকাউন্ট সরানো হয়েছে")
    }

    fun openCallingAccountsSettings() {
        systemSupportManager.openCallingAccountsSettings()
    }

    fun openBatterySettings() {
        systemSupportManager.openBatteryOptimizationSettings()
    }

    fun setBridgeRole(role: BridgeRole) {
        simBridgeManager.setRole(role)
    }

    fun startBridgeHost() {
        simBridgeManager.startHostServer { buildCurrentHostStatus() }
    }

    fun connectBridgeClient(hostIp: String) {
        simBridgeManager.connectToHost(hostIp)
    }

    fun stopBridge() {
        simBridgeManager.stopAll()
    }

    fun sendBridgeRemoteDial(number: String, slotIndex: Int = 0) {
        if (bridgeState.value.connectionState != BridgeConnectionState.CONNECTED) {
            emitToast("প্রথমে সিম হোস্টের সাথে সংযুক্ত হন")
            return
        }
        simBridgeManager.sendRemoteDial(number, slotIndex)
        emitToast("হোস্ট ফোনে কল নির্দেশ পাঠানো হয়েছে")
    }

    fun sendBridgeRemoteAccept() {
        simBridgeManager.sendRemoteAccept()
    }

    fun sendBridgeRemoteEnd() {
        simBridgeManager.sendRemoteEnd()
    }

    fun requestHostInternet() {
        if (bridgeState.value.connectionState != BridgeConnectionState.CONNECTED) {
            emitToast("প্রথমে সিম হোস্টের সাথে সংযুক্ত হন")
            return
        }
        simBridgeManager.sendInternetRequest()
        emitToast("হোস্ট ফোনে ইন্টারনেট/হটস্পট অনুরোধ পাঠানো হয়েছে")
    }

    fun openHotspotSettingsFromBridge() {
        simBridgeManager.openHotspotSettings()
        if (bridgeState.value.role == BridgeRole.HOST) {
            simBridgeManager.acknowledgeInternetRequest("হোস্ট হটস্পট সেটিংস খুলেছে")
        }
    }

    fun openMobileDataSettingsFromBridge() {
        simBridgeManager.openMobileDataSettings()
        if (bridgeState.value.role == BridgeRole.HOST) {
            simBridgeManager.acknowledgeInternetRequest("হোস্ট মোবাইল ডেটা সেটিংস খুলেছে")
        }
    }

    fun openWifiSettingsFromBridge() {
        simBridgeManager.openWifiSettings()
    }

    fun dismissBridgeInternetRequest() {
        simBridgeManager.clearInternetRequestBanner()
    }

    fun guessBridgeGatewayIp(): String = simBridgeManager.guessGatewayIp()

    private fun buildCurrentHostStatus(): BridgeHostStatus {
        simCallManager.refreshStatus()
        val s = simState.value
        val carrier = s.sims.getOrNull(s.selectedSimIndex)?.carrierName.orEmpty()
        val callState = when {
            s.isRinging -> TelephonyManager.EXTRA_STATE_RINGING
            s.isOffHook -> TelephonyManager.EXTRA_STATE_OFFHOOK
            else -> TelephonyManager.EXTRA_STATE_IDLE
        }
        return BridgeHostStatus(
            hostName = _deviceDisplayName.value,
            hostIp = simBridgeManager.findLocalIpv4().orEmpty(),
            hasSim = s.hasSimCard,
            carrierName = carrier,
            simSlotCount = s.sims.size,
            mobileDataOn = s.isMobileDataEnabled,
            hotspotActive = simBridgeManager.isHotspotLikelyActive(),
            callState = callState,
            callNumber = s.phoneNumber
        )
    }

    private fun handleRemoteHostCallEvent(stateStr: String, rawNumber: String, carrier: String) {
        val number = rawNumber.ifBlank { "অজানা নম্বর" }
        val label = if (carrier.isNotBlank()) "হোস্ট সিম • $carrier" else "হোস্ট সিম (রিমোট)"
        when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                emitToast("হোস্ট সিমে কল আসছে: $number")
                viewModelScope.launch {
                    repository.recordCall(number, number, CallChannel.SIM, CallDirection.INCOMING, 0L)
                }
                if (_activeCall.value.phase == CallPhase.IDLE) {
                    _isCallScreenMinimized.value = false
                    handleCallStateUpdate(
                        ActiveCallState(
                            phase = CallPhase.INCOMING_RINGING,
                            channel = CallChannel.SIM,
                            peerName = number,
                            peerAddress = label,
                            direction = CallDirection.INCOMING,
                            statusMessage = "হোস্ট সিমে ইনকামিং কল"
                        )
                    )
                }
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (_activeCall.value.channel == CallChannel.SIM && _activeCall.value.phase != CallPhase.CONNECTED) {
                    handleCallStateUpdate(
                        ActiveCallState(
                            phase = CallPhase.CONNECTED,
                            channel = CallChannel.SIM,
                            peerName = number,
                            peerAddress = label,
                            direction = CallDirection.INCOMING,
                            startedAtMillis = System.currentTimeMillis(),
                            statusMessage = "হোস্ট সিম কল চলছে"
                        )
                    )
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (_activeCall.value.channel == CallChannel.SIM &&
                    bridgeState.value.role == BridgeRole.CLIENT &&
                    _activeCall.value.phase != CallPhase.IDLE
                ) {
                    handleCallStateUpdate(
                        ActiveCallState(
                            phase = CallPhase.ENDED,
                            channel = CallChannel.SIM,
                            peerName = number,
                            peerAddress = label,
                            statusMessage = "হোস্ট সিম কল শেষ হয়েছে"
                        )
                    )
                }
            }
        }
    }

    fun setNearbyFilter(filter: NearbyPeerFilter) {
        _nearbyFilter.value = filter
    }

    fun setNearbySearchQuery(query: String) {
        _nearbySearchQuery.value = query
    }

    fun stopScanNearby() {
        bluetoothManager.stopScan()
        wifiManager.stopScan()
    }

    fun refreshPairedPeers() {
        bluetoothManager.refreshPairedDevices()
        wifiManager.refreshLocalIp()
        emitToast("ডিভাইস তালিকা হালনাগাদ হয়েছে")
    }

    fun toggleTheme() {
        appPreferences.setDarkTheme(!isDarkTheme.value)
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        _permissions.value = PermissionSnapshot(
            bluetooth = PermissionsHelper.hasBluetooth(ctx),
            wifiDirect = PermissionsHelper.hasWifiDirect(ctx),
            audio = PermissionsHelper.hasAudio(ctx),
            sim = PermissionsHelper.hasSimAll(ctx),
            notifications = PermissionsHelper.hasAll(ctx, PermissionsHelper.notificationPermissions())
        )
        refreshConnectivity()
    }

    fun refreshConnectivity() {
        bluetoothManager.refreshState()
        wifiManager.refreshLocalIp()
        simCallManager.refreshStatus()
    }

    fun setListeningMode(enabled: Boolean) {
        _isListeningMode.value = enabled
        if (enabled) {
            val btOk = bluetoothManager.startListening()
            val wifiOk = wifiManager.startListening(_deviceDisplayName.value)
            if (btOk || wifiOk) {
                emitToast("ইনকামিং কল রিসিভ মোড চালু হয়েছে")
            } else {
                emitToast("ব্লুটুথ বা ওয়াই-ফাই চালু করে আবার চেষ্টা করুন")
            }
        } else {
            bluetoothManager.stopListening()
            wifiManager.stopListening()
            VoiceCallService.stop(getApplication())
            emitToast("ইনকামিং কল রিসিভ মোড বন্ধ")
        }
    }

    private fun startListeningIfReady() {
        val btOk = bluetoothManager.startListening()
        val wifiOk = wifiManager.startListening(_deviceDisplayName.value)
        _isListeningMode.value = btOk || wifiOk
    }

    fun scanAllNearby() {
        val btStarted = bluetoothManager.startScan()
        val wifiStarted = wifiManager.startScan()
        if (!btStarted && !wifiStarted) {
            emitToast("ব্লুটুথ বা ওয়াই-ফাই চালু করে অনুমতি দিন")
        }
    }

    fun callPeer(peer: DiscoveredPeer) {
        if (!PermissionsHelper.hasAudio(getApplication())) {
            emitToast("কথা বলার জন্য মাইক্রোফোন অনুমতি দিন")
            return
        }
        if (peer.channel != CallChannel.SIM) {
            _lastMeshPeer.value = peer
        }
        when (peer.channel) {
            CallChannel.BLUETOOTH -> {
                if (!PermissionsHelper.hasBluetoothConnect(getApplication())) {
                    emitToast("ব্লুটুথ অনুমতি দিন")
                    return
                }
                bluetoothManager.startOutgoingCall(peer, _deviceDisplayName.value)
            }
            CallChannel.WIFI -> {
                wifiManager.connectOrCallPeer(peer, _deviceDisplayName.value)
            }
            CallChannel.SIM -> {
                placeSimCall(peer.address)
            }
        }
    }

    fun retryLastMeshCall() {
        val peer = _lastMeshPeer.value ?: return
        _activeCall.value = ActiveCallState(phase = CallPhase.IDLE)
        callPeer(peer)
    }

    fun callManualWifiIp(ip: String, customName: String) {
        val trimmed = ip.trim()
        if (trimmed.isEmpty()) {
            emitToast("সঠিক আইপি ঠিকানা লিখুন")
            return
        }
        val peer = DiscoveredPeer(
            id = "wifi_manual_$trimmed",
            name = customName.trim().ifBlank { trimmed },
            address = trimmed,
            channel = CallChannel.WIFI,
            port = DiscoveredPeer.WIFI_CALL_PORT
        )
        callPeer(peer)
    }

    fun callSavedPeer(saved: SavedPeerEntity) {
        val channel = runCatching { CallChannel.valueOf(saved.channel) }.getOrDefault(CallChannel.WIFI)
        callPeer(
            DiscoveredPeer(
                id = "${saved.channel}_${saved.address}",
                name = saved.name,
                address = saved.address,
                channel = channel,
                port = saved.port
            )
        )
    }

    fun removeSavedPeer(address: String) {
        viewModelScope.launch {
            repository.removeSavedPeer(address)
        }
    }

    fun acceptActiveCall() {
        if (!PermissionsHelper.hasAudio(getApplication())) {
            emitToast("মাইক্রোফোন অনুমতি দিন")
            return
        }
        when (_activeCall.value.channel) {
            CallChannel.BLUETOOTH -> bluetoothManager.acceptIncomingCall()
            CallChannel.WIFI -> wifiManager.acceptIncomingCall()
            CallChannel.SIM -> acceptIncomingSimCall()
        }
    }

    fun rejectActiveCall() {
        when (_activeCall.value.channel) {
            CallChannel.BLUETOOTH -> bluetoothManager.rejectIncomingCall()
            CallChannel.WIFI -> wifiManager.rejectIncomingCall()
            CallChannel.SIM -> endSimCall()
        }
    }

    fun endActiveCall() {
        when (_activeCall.value.channel) {
            CallChannel.BLUETOOTH -> bluetoothManager.hangup(sendSignal = true)
            CallChannel.WIFI -> wifiManager.hangup(sendSignal = true)
            CallChannel.SIM -> endSimCall()
        }
    }

    fun toggleMute() {
        val current = _activeCall.value
        val next = !current.isMuted
        if (current.channel == CallChannel.SIM) {
            val handledBySystem = TarongoInCallService.setCallMuted(next)
            if (!handledBySystem) {
                runCatching { systemAudioManager.isMicrophoneMute = next }
            }
        } else {
            audioEngine.setMuted(next)
        }
        _activeCall.value = current.copy(isMuted = next)
    }

    fun toggleSpeaker() {
        val current = _activeCall.value
        val next = !current.isSpeakerOn
        if (current.channel == CallChannel.SIM) {
            val handledBySystem = TarongoInCallService.setSpeakerRoute(next)
            if (!handledBySystem) audioEngine.setSpeakerphoneOn(next)
        } else {
            audioEngine.setSpeakerphoneOn(next)
        }
        _activeCall.value = current.copy(isSpeakerOn = next)
    }

    fun minimizeCallScreen() {
        _isCallScreenMinimized.value = true
    }

    fun expandCallScreen() {
        _isCallScreenMinimized.value = false
    }

    fun dismissEndedCall() {
        if (_activeCall.value.phase == CallPhase.ENDED) {
            _isCallScreenMinimized.value = false
            _activeCall.value = ActiveCallState(phase = CallPhase.IDLE)
        }
    }

    // SIM Dialer actions
    fun appendDialDigit(digit: String) {
        if (_dialedNumber.value.length < 22) {
            _dialedNumber.value += digit
        }
    }

    fun backspaceDialDigit() {
        if (_dialedNumber.value.isNotEmpty()) {
            _dialedNumber.value = _dialedNumber.value.dropLast(1)
        }
    }

    fun clearDialNumber() {
        _dialedNumber.value = ""
    }

    fun setDialNumber(number: String) {
        _dialedNumber.value = number
    }

    fun selectSimSlot(index: Int) {
        simCallManager.selectSim(index)
    }

    fun placeSimCall(number: String = _dialedNumber.value) {
        val cleaned = number.trim()
        if (cleaned.isEmpty()) {
            emitToast("একটি ফোন নম্বর লিখুন")
            return
        }
        val started = simCallManager.placeSimCall(cleaned)
        if (started) {
            lastSimCallNumber = cleaned
            lastSimCallDirection = CallDirection.OUTGOING
            viewModelScope.launch {
                repository.recordCall(cleaned, cleaned, CallChannel.SIM, CallDirection.OUTGOING, 0L)
            }
        } else {
            emitToast("কল শুরু করা যায়নি")
        }
    }

    fun acceptIncomingSimCall() {
        if (bridgeState.value.role == BridgeRole.CLIENT &&
            bridgeState.value.connectionState == BridgeConnectionState.CONNECTED
        ) {
            sendBridgeRemoteAccept()
            return
        }
        if (TarongoInCallService.answerCall()) return
        if (!simCallManager.acceptIncomingSimCall()) {
            emitToast("সরাসরি রিসিভের জন্য ডিফল্ট ফোন অ্যাপ বা ফোন অনুমতি দিন")
        }
    }

    fun endSimCall() {
        if (bridgeState.value.role == BridgeRole.CLIENT &&
            bridgeState.value.connectionState == BridgeConnectionState.CONNECTED
        ) {
            sendBridgeRemoteEnd()
            return
        }
        if (TarongoInCallService.disconnectCall()) return
        if (!simCallManager.endCurrentSimCall()) {
            emitToast("কল কাটার জন্য অনুমতি দিন")
        }
    }

    // History actions
    fun setHistoryFilter(channel: CallChannel?) {
        _historyFilter.value = channel
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch {
            repository.deleteCallLog(id)
        }
    }

    fun clearAllCallLogs() {
        viewModelScope.launch {
            repository.clearAllCallLogs()
        }
    }

    fun callFromHistory(log: CallLogEntity) {
        val channel = runCatching { CallChannel.valueOf(log.channel) }.getOrDefault(CallChannel.SIM)
        if (channel == CallChannel.SIM) {
            _dialedNumber.value = log.peerAddress
            placeSimCall(log.peerAddress)
        } else {
            callPeer(
                DiscoveredPeer(
                    id = "${log.channel}_${log.peerAddress}",
                    name = log.peerName,
                    address = log.peerAddress,
                    channel = channel
                )
            )
        }
    }

    private fun handleSimPhoneStateForActiveScreen(stateStr: String, rawNumber: String) {
        val current = _activeCall.value
        val meshActive = current.phase != CallPhase.IDLE &&
            current.phase != CallPhase.ENDED &&
            current.channel != CallChannel.SIM
        if (meshActive) return

        val resolvedNumber = rawNumber.ifBlank { lastSimCallNumber }.ifBlank { "অজানা নম্বর" }
        val selectedSlot = simState.value.sims.getOrNull(simState.value.selectedSimIndex)
        val simLabel = selectedSlot?.let { "${it.displayName} • ${it.carrierName}" } ?: "সিম নেটওয়ার্ক"

        when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                lastSimCallNumber = resolvedNumber
                lastSimCallDirection = CallDirection.INCOMING
                simConnectedAtMillis = 0L
                _isCallScreenMinimized.value = false
                handleCallStateUpdate(
                    ActiveCallState(
                        phase = CallPhase.INCOMING_RINGING,
                        channel = CallChannel.SIM,
                        peerName = resolvedNumber,
                        peerAddress = simLabel,
                        direction = CallDirection.INCOMING,
                        statusMessage = "সিম কল আসছে…"
                    )
                )
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                lastSimCallNumber = resolvedNumber
                if (simConnectedAtMillis == 0L) {
                    simConnectedAtMillis = System.currentTimeMillis()
                }
                _isCallScreenMinimized.value = false
                handleCallStateUpdate(
                    ActiveCallState(
                        phase = CallPhase.CONNECTED,
                        channel = CallChannel.SIM,
                        peerName = resolvedNumber,
                        peerAddress = simLabel,
                        direction = lastSimCallDirection,
                        startedAtMillis = simConnectedAtMillis,
                        durationSeconds = ((System.currentTimeMillis() - simConnectedAtMillis) / 1000L).coerceAtLeast(0L),
                        isMuted = runCatching { systemAudioManager.isMicrophoneMute }.getOrDefault(false),
                        isSpeakerOn = current.isSpeakerOn,
                        statusMessage = "সিম কল চলছে"
                    )
                )
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (current.channel == CallChannel.SIM && current.phase != CallPhase.IDLE && current.phase != CallPhase.ENDED) {
                    val duration = if (simConnectedAtMillis > 0L) {
                        ((System.currentTimeMillis() - simConnectedAtMillis) / 1000L).coerceAtLeast(1L)
                    } else 0L
                    val finalDirection = if (lastSimCallDirection == CallDirection.INCOMING && simConnectedAtMillis == 0L) {
                        CallDirection.MISSED
                    } else lastSimCallDirection

                    if (duration > 0L || finalDirection == CallDirection.MISSED) {
                        viewModelScope.launch {
                            repository.recordCall(resolvedNumber, resolvedNumber, CallChannel.SIM, finalDirection, duration)
                        }
                    }

                    runCatching { systemAudioManager.isMicrophoneMute = false }
                    simConnectedAtMillis = 0L
                    lastSimCallNumber = ""
                    handleCallStateUpdate(
                        ActiveCallState(
                            phase = CallPhase.ENDED,
                            channel = CallChannel.SIM,
                            peerName = resolvedNumber,
                            peerAddress = simLabel,
                            direction = finalDirection,
                            durationSeconds = duration,
                            statusMessage = "কল শেষ হয়েছে"
                        )
                    )
                }
            }
        }
    }

    private fun startCallTimerIfNeeded(phase: CallPhase) {
        if (phase == CallPhase.CONNECTED) {
            if (callTimerJob?.isActive == true) return
            callTimerJob = viewModelScope.launch {
                while (_activeCall.value.phase == CallPhase.CONNECTED) {
                    delay(1000L)
                    val cur = _activeCall.value
                    if (cur.phase == CallPhase.CONNECTED && cur.startedAtMillis > 0L) {
                        val elapsed = ((System.currentTimeMillis() - cur.startedAtMillis) / 1000L).coerceAtLeast(0L)
                        _activeCall.value = cur.copy(durationSeconds = elapsed)
                    }
                }
            }
        } else {
            callTimerJob?.cancel()
            callTimerJob = null
        }
    }

    private fun handleCallStateUpdate(next: ActiveCallState) {
        val current = _activeCall.value
        val merged = if (next.phase == CallPhase.CONNECTED && current.phase == CallPhase.CONNECTED) {
            next.copy(
                isMuted = current.isMuted,
                isSpeakerOn = current.isSpeakerOn,
                localAudioLevel = if (next.localAudioLevel > 0f) next.localAudioLevel else current.localAudioLevel * 0.7f,
                remoteAudioLevel = if (next.remoteAudioLevel > 0f) next.remoteAudioLevel else current.remoteAudioLevel * 0.7f
            )
        } else {
            next
        }

        if (current.phase == CallPhase.IDLE && merged.phase != CallPhase.IDLE) {
            _isCallScreenMinimized.value = false
        }

        _activeCall.value = merged
        startCallTimerIfNeeded(merged.phase)

        val ctx = getApplication<Application>()
        when (merged.phase) {
            CallPhase.CONNECTED -> {
                if (current.phase != CallPhase.CONNECTED) {
                    val channelLabel = when (merged.channel) {
                        CallChannel.BLUETOOTH -> "ব্লুটুথ কল"
                        CallChannel.WIFI -> "ওয়াই-ফাই কল"
                        CallChannel.SIM -> "সিম কল"
                    }
                    VoiceCallService.startCallNotification(ctx, merged.peerName, channelLabel)
                }
            }
            CallPhase.ENDED -> {
                VoiceCallService.stop(ctx)
                _isCallScreenMinimized.value = false
                val offerRetry = audioSettings.value.autoReconnectEnabled &&
                    merged.channel != CallChannel.SIM &&
                    _lastMeshPeer.value != null
                val dismissDelay = if (offerRetry) 4500L else 1800L
                viewModelScope.launch {
                    delay(dismissDelay)
                    if (_activeCall.value.phase == CallPhase.ENDED) {
                        _activeCall.value = ActiveCallState(phase = CallPhase.IDLE)
                    }
                }
            }
            CallPhase.IDLE -> {
                _isCallScreenMinimized.value = false
                VoiceCallService.stop(ctx)
            }
            else -> Unit
        }
    }

    private fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        callTimerJob?.cancel()
        runCatching { systemAudioManager.isMicrophoneMute = false }
        simBridgeManager.stopAll()
        bluetoothManager.unregister()
        wifiManager.unregister()
        audioEngine.stop()
        VoiceCallService.stop(getApplication())
    }
}
