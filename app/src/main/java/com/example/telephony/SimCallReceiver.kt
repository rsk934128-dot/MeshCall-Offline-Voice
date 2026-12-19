package com.example.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Receives real carrier PHONE_STATE broadcasts so incoming SIM calls
 * are immediately visible inside the app even when mobile data is off.
 */
class SimCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        SimCallEventBus.publish(stateStr, number)
    }
}

object SimCallEventBus {
    data class Event(val state: String, val number: String, val timestamp: Long = System.currentTimeMillis())

    private val _events = MutableStateFlow<Event?>(null)
    val events: StateFlow<Event?> = _events.asStateFlow()

    fun publish(state: String, number: String) {
        _events.value = Event(state = state, number = number)
    }
}
