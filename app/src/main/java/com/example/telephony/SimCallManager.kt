package com.example.telephony

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.example.core.PermissionsHelper
import com.example.data.model.SimCallState
import com.example.data.model.SimSlotInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Handles real SIM dialing, dual-SIM slot selection, carrier/offline-data status inspection,
 * and answering/ending incoming SIM calls via TelecomManager.
 */
class SimCallManager(private val context: Context) {

    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _state = MutableStateFlow(SimCallState())
    val state: StateFlow<SimCallState> = _state.asStateFlow()

    @SuppressLint("MissingPermission")
    fun refreshStatus() {
        val isAirplane = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)

        val isMobileData = checkCellularInternetActive()
        val hasSim = telephonyManager?.simState == TelephonyManager.SIM_STATE_READY

        val sims = mutableListOf<SimSlotInfo>()
        if (PermissionsHelper.hasReadPhoneState(context)) {
            runCatching {
                val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                subManager?.activeSubscriptionInfoList?.forEachIndexed { idx, info ->
                    val number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching { subManager.getPhoneNumber(info.subscriptionId) }.getOrDefault("")
                    } else {
                        @Suppress("DEPRECATION")
                        info.number.orEmpty()
                    }
                    sims.add(
                        SimSlotInfo(
                            subscriptionId = info.subscriptionId,
                            slotIndex = info.simSlotIndex,
                            displayName = info.displayName?.toString().orEmpty()
                                .ifBlank { "সিম ${info.simSlotIndex + 1}" },
                            carrierName = info.carrierName?.toString().orEmpty()
                                .ifBlank { "নেটওয়ার্ক ${idx + 1}" },
                            number = number
                        )
                    )
                }
            }
        }
        if (sims.isEmpty() && hasSim) {
            val carrier = telephonyManager?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "সিম নেটওয়ার্ক"
            sims.add(
                SimSlotInfo(
                    subscriptionId = -1,
                    slotIndex = 0,
                    displayName = "সিম ১",
                    carrierName = carrier
                )
            )
        }

        val current = _state.value
        _state.value = current.copy(
            sims = sims,
            selectedSimIndex = current.selectedSimIndex.coerceIn(0, (sims.size - 1).coerceAtLeast(0)),
            isMobileDataEnabled = isMobileData,
            isAirplaneMode = isAirplane,
            hasSimCard = hasSim || sims.isNotEmpty()
        )
    }

    fun selectSim(index: Int) {
        _state.value = _state.value.copy(selectedSimIndex = index)
    }

    fun onPhoneStateEvent(stateStr: String, number: String) {
        val current = _state.value
        when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                _state.value = current.copy(
                    isRinging = true,
                    isOffHook = false,
                    phoneNumber = number.ifBlank { current.phoneNumber },
                    statusMessage = "সিম কল আসছে…"
                )
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                _state.value = current.copy(
                    isRinging = false,
                    isOffHook = true,
                    phoneNumber = number.ifBlank { current.phoneNumber },
                    statusMessage = "সিম কল চলছে"
                )
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                _state.value = current.copy(
                    isRinging = false,
                    isOffHook = false,
                    phoneNumber = "",
                    statusMessage = ""
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun placeSimCall(rawNumber: String): Boolean {
        val cleaned = rawNumber.trim()
        if (cleaned.isEmpty()) return false
        val uri = Uri.fromParts("tel", cleaned, null)
        return try {
            val intent = if (PermissionsHelper.hasCallPhone(context)) {
                Intent(Intent.ACTION_CALL, uri)
            } else {
                Intent(Intent.ACTION_DIAL, uri)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // Attach selected SIM account handle when dual-SIM is available
            val selectedSim = _state.value.sims.getOrNull(_state.value.selectedSimIndex)
            if (selectedSim != null && selectedSim.subscriptionId > 0 && PermissionsHelper.hasReadPhoneState(context)) {
                runCatching {
                    val accounts = telecomManager?.callCapablePhoneAccounts.orEmpty()
                    accounts.getOrNull(selectedSim.slotIndex)?.let { handle ->
                        intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                    }
                }
            }

            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun acceptIncomingSimCall(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && PermissionsHelper.hasAnswerPhoneCalls(context)) {
            runCatching {
                telecomManager?.acceptRingingCall()
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun endCurrentSimCall(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && PermissionsHelper.hasAnswerPhoneCalls(context)) {
            runCatching {
                @Suppress("DEPRECATION")
                telecomManager?.endCall() ?: false
            }.getOrDefault(false)
        } else {
            false
        }
    }

    private fun checkCellularInternetActive(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }
}
