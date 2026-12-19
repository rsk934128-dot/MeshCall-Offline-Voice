package com.example.telecom

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import com.example.R
import com.example.core.PermissionsHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SystemSupportState(
    val isDefaultDialer: Boolean = false,
    val isVirtualAccountRegistered: Boolean = false,
    val isVirtualAccountEnabled: Boolean = false,
    val hasSimPermissions: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasBluetoothPermission: Boolean = false,
    val hasWifiPermission: Boolean = false,
    val isIgnoringBatteryOptimization: Boolean = false,
    val statusMessage: String = ""
) {
    val activeScore: Int
        get() = listOf(
            isDefaultDialer,
            isVirtualAccountRegistered,
            hasSimPermissions,
            hasAudioPermission,
            isIgnoringBatteryOptimization
        ).count { it }

    val totalScore: Int = 5
}

/**
 * Manages real Android Telecom & System-level support registration:
 * - Self-managed PhoneAccount ("তরঙ্গ ভার্চুয়াল কল")
 * - System Default Dialer role (ROLE_DIALER / InCallService)
 * - Background battery optimization exemption settings
 * - Native permission & network settings diagnostics
 */
class SystemSupportManager(private val context: Context) {

    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val _state = MutableStateFlow(SystemSupportState())
    val state: StateFlow<SystemSupportState> = _state.asStateFlow()

    val phoneAccountHandle: PhoneAccountHandle by lazy {
        PhoneAccountHandle(
            ComponentName(context, TarongoConnectionService::class.java),
            TarongoConnectionService.ACCOUNT_ID
        )
    }

    fun refresh() {
        val defaultDialer = isAppDefaultDialer()
        val account = runCatching { telecomManager?.getPhoneAccount(phoneAccountHandle) }.getOrNull()
        val ignoringBattery = runCatching {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        }.getOrDefault(false)

        _state.value = _state.value.copy(
            isDefaultDialer = defaultDialer,
            isVirtualAccountRegistered = account != null,
            isVirtualAccountEnabled = account?.isEnabled == true || account != null,
            hasSimPermissions = PermissionsHelper.hasSimAll(context),
            hasAudioPermission = PermissionsHelper.hasAudio(context),
            hasBluetoothPermission = PermissionsHelper.hasBluetooth(context),
            hasWifiPermission = PermissionsHelper.hasWifiDirect(context),
            isIgnoringBatteryOptimization = ignoringBattery
        )
    }

    fun registerVirtualPhoneAccount(): Boolean {
        val tm = telecomManager ?: return false
        return try {
            val builder = PhoneAccount.builder(phoneAccountHandle, TarongoConnectionService.ACCOUNT_LABEL)
                .setAddress(Uri.fromParts("tel", "তরঙ্গ", null))
                .setShortDescription("অফলাইন ব্লুটুথ ও ওয়াই-ফাই ভার্চুয়াল কলিং অ্যাকাউন্ট")
                .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
                .addSupportedUriScheme(PhoneAccount.SCHEME_TEL)

            val finalCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PhoneAccount.CAPABILITY_SELF_MANAGED
            } else {
                PhoneAccount.CAPABILITY_CALL_PROVIDER
            }
            builder.setCapabilities(finalCaps)
            tm.registerPhoneAccount(builder.build())

            _state.value = _state.value.copy(
                statusMessage = "সিস্টেম টেলিকম অ্যাকাউন্ট নিবন্ধিত হয়েছে ✓"
            )
            refresh()
            true
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                statusMessage = "নিবন্ধন করা যায়নি: ${e.localizedMessage ?: "সিস্টেম সীমাবদ্ধতা"}"
            )
            refresh()
            false
        }
    }

    fun unregisterVirtualPhoneAccount() {
        runCatching { telecomManager?.unregisterPhoneAccount(phoneAccountHandle) }
        _state.value = _state.value.copy(statusMessage = "ভার্চুয়াল অ্যাকাউন্ট সরানো হয়েছে")
        refresh()
    }

    fun placeVirtualTestCall(label: String): Boolean {
        val tm = telecomManager ?: return false
        if (!PermissionsHelper.hasCallPhone(context)) return false
        return try {
            if (_state.value.isVirtualAccountRegistered.not()) {
                registerVirtualPhoneAccount()
            }
            val uri = Uri.fromParts("tel", label.ifBlank { "1000" }, null)
            val extras = Bundle().apply {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                putString(TelecomManager.EXTRA_CALL_SUBJECT, label)
            }
            tm.placeCall(uri, extras)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun createDefaultDialerRequestIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_DIALER) == true &&
                !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
            ) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else {
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            }
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }

    fun openCallingAccountsSettings() {
        val intent = Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    )
                }
            }
    }

    fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
    }

    private fun isAppDefaultDialer(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            telecomManager?.defaultDialerPackage == context.packageName
        }
    }
}
