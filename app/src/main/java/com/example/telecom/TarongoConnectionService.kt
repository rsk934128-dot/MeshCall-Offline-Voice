package com.example.telecom

import android.net.Uri
import android.os.Build
import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.DisconnectCause
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Official Android self-managed ConnectionService.
 * Registers "তরঙ্গ ভার্চুয়াল কল" inside the OS Telecom framework so offline
 * Bluetooth/Wi-Fi mesh calls gain real system call focus, audio routing, and
 * headset/lock-screen integration.
 */
class TarongoConnectionService : ConnectionService() {

    companion object {
        const val ACCOUNT_ID = "tarongo_virtual_mesh_account"
        const val ACCOUNT_LABEL = "তরঙ্গ ভার্চুয়াল কল"

        private val _activeConnection = MutableStateFlow<TarongoVirtualConnection?>(null)
        val activeConnection: StateFlow<TarongoVirtualConnection?> = _activeConnection.asStateFlow()

        private val _lastStatus = MutableStateFlow("প্রস্তুত")
        val lastStatus: StateFlow<String> = _lastStatus.asStateFlow()

        fun clearActiveConnection() {
            _activeConnection.value?.setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
            _activeConnection.value?.destroy()
            _activeConnection.value = null
        }
    }

    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val address = request?.address
        val conn = TarongoVirtualConnection(
            onStateUpdate = { stateText -> _lastStatus.value = stateText },
            onClosed = { if (_activeConnection.value?.id == it.id) _activeConnection.value = null }
        ).apply {
            setAddress(address, TelecomManager.PRESENTATION_ALLOWED)
            setCallerDisplayName(
                request?.extras?.getString(TelecomManager.EXTRA_CALL_SUBJECT)
                    ?: address?.schemeSpecificPart.orEmpty(),
                TelecomManager.PRESENTATION_ALLOWED
            )
            setInitializing()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                connectionProperties = Connection.PROPERTY_SELF_MANAGED
            }
            connectionCapabilities = Connection.CAPABILITY_MUTE or Connection.CAPABILITY_SUPPORT_HOLD
            setDialing()
        }
        _activeConnection.value = conn
        _lastStatus.value = "আউটগোয়িং ভার্চুয়াল কল"
        return conn
    }

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        val address = request?.address
        val conn = TarongoVirtualConnection(
            onStateUpdate = { stateText -> _lastStatus.value = stateText },
            onClosed = { if (_activeConnection.value?.id == it.id) _activeConnection.value = null }
        ).apply {
            setAddress(address, TelecomManager.PRESENTATION_ALLOWED)
            setCallerDisplayName(
                request?.extras?.getString(TelecomManager.EXTRA_CALL_SUBJECT)
                    ?: address?.schemeSpecificPart.orEmpty(),
                TelecomManager.PRESENTATION_ALLOWED
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                connectionProperties = Connection.PROPERTY_SELF_MANAGED
            }
            connectionCapabilities = Connection.CAPABILITY_MUTE or Connection.CAPABILITY_SUPPORT_HOLD
            setRinging()
        }
        _activeConnection.value = conn
        _lastStatus.value = "ইনকামিং ভার্চুয়াল কল"
        return conn
    }

    override fun onCreateOutgoingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        _lastStatus.value = "ভার্চুয়াল কল শুরু করা যায়নি"
    }

    override fun onCreateIncomingConnectionFailed(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ) {
        _lastStatus.value = "ইনকামিং ভার্চুয়াল কল ব্যর্থ"
    }
}

class TarongoVirtualConnection(
    val id: Long = System.nanoTime(),
    private val onStateUpdate: (String) -> Unit,
    private val onClosed: (TarongoVirtualConnection) -> Unit
) : Connection() {

    override fun onShowIncomingCallUi() {
        onStateUpdate("ভার্চুয়াল কল রিং হচ্ছে…")
    }

    override fun onAnswer() {
        setActive()
        onStateUpdate("ভার্চুয়াল কল সক্রিয়")
    }

    override fun onReject() {
        setDisconnected(DisconnectCause(DisconnectCause.REJECTED))
        destroy()
        onStateUpdate("কল কাটা হয়েছে")
        onClosed(this)
    }

    override fun onDisconnect() {
        setDisconnected(DisconnectCause(DisconnectCause.LOCAL))
        destroy()
        onStateUpdate("কল শেষ")
        onClosed(this)
    }

    override fun onAbort() {
        setDisconnected(DisconnectCause(DisconnectCause.CANCELED))
        destroy()
        onClosed(this)
    }
}
