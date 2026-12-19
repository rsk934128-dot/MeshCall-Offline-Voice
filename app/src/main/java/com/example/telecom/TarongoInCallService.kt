package com.example.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SystemInCallSnapshot(
    val hasActiveCall: Boolean = false,
    val number: String = "",
    val stateCode: Int = Call.STATE_DISCONNECTED,
    val isMuted: Boolean = false,
    val audioRoute: Int = CallAudioState.ROUTE_EARPIECE
)

/**
 * Official Android InCallService active when the user sets "তরঙ্গ কল" as
 * the System Default Dialer (ROLE_DIALER).
 * Gives genuine OS-level answer, reject, end, mute, and speaker control over native SIM calls.
 */
class TarongoInCallService : InCallService() {

    companion object {
        private var currentService: TarongoInCallService? = null
        private var currentCall: Call? = null

        private val _snapshot = MutableStateFlow(SystemInCallSnapshot())
        val snapshot: StateFlow<SystemInCallSnapshot> = _snapshot.asStateFlow()

        fun answerCall(): Boolean {
            val call = currentCall ?: return false
            return runCatching {
                call.answer(0)
                true
            }.getOrDefault(false)
        }

        fun disconnectCall(): Boolean {
            val call = currentCall ?: return false
            return runCatching {
                call.disconnect()
                true
            }.getOrDefault(false)
        }

        fun setCallMuted(muted: Boolean): Boolean {
            val service = currentService ?: return false
            return runCatching {
                service.setMuted(muted)
                _snapshot.value = _snapshot.value.copy(isMuted = muted)
                true
            }.getOrDefault(false)
        }

        fun setSpeakerRoute(speaker: Boolean): Boolean {
            val service = currentService ?: return false
            val route = if (speaker) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
            return runCatching {
                service.setAudioRoute(route)
                _snapshot.value = _snapshot.value.copy(audioRoute = route)
                true
            }.getOrDefault(false)
        }
    }

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call?, state: Int) {
            publish(call, state)
        }
    }

    override fun onCreate() {
        super.onCreate()
        currentService = this
    }

    override fun onDestroy() {
        super.onDestroy()
        if (currentService === this) currentService = null
    }

    override fun onCallAdded(call: Call?) {
        super.onCallAdded(call)
        call ?: return
        currentCall = call
        call.registerCallback(callCallback)
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details?.state ?: Call.STATE_RINGING
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
        publish(call, state)
    }

    override fun onCallRemoved(call: Call?) {
        super.onCallRemoved(call)
        call?.unregisterCallback(callCallback)
        if (currentCall === call) {
            currentCall = null
            _snapshot.value = SystemInCallSnapshot()
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        audioState ?: return
        _snapshot.value = _snapshot.value.copy(
            isMuted = audioState.isMuted,
            audioRoute = audioState.route
        )
    }

    private fun publish(call: Call?, state: Int) {
        val number = call?.details?.handle?.schemeSpecificPart.orEmpty()
        _snapshot.value = _snapshot.value.copy(
            hasActiveCall = call != null && state != Call.STATE_DISCONNECTED,
            number = number,
            stateCode = state
        )
    }
}
