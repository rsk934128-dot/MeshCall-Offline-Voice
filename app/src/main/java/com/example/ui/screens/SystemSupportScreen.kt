package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppPreferences
import com.example.core.AudioQualityPreset
import com.example.core.AudioSettings
import com.example.telecom.SystemSupportState
import com.example.ui.components.StatusPill
import com.example.ui.theme.BluetoothCobalt
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber
import com.example.ui.theme.WifiCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemSupportScreen(
    state: SystemSupportState,
    language: String = AppPreferences.LANG_BN,
    audioSettings: AudioSettings = AudioSettings(),
    onSelectLanguage: (String) -> Unit = {},
    onSelectAudioQuality: (AudioQualityPreset) -> Unit = {},
    onToggleEchoCanceler: (Boolean) -> Unit = {},
    onToggleNoiseSuppressor: (Boolean) -> Unit = {},
    onToggleAutoReconnect: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRegisterVirtualAccount: () -> Unit,
    onUnregisterVirtualAccount: () -> Unit,
    onOpenCallingAccountsSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestSimAndAudioPermissions: () -> Unit,
    onOpenHotspotSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val progress = state.activeScore.toFloat() / state.totalScore.coerceAtLeast(1).toFloat()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("sys_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ফিরে যান"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sys_support_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.sys_support_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("sys_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "রিফ্রেশ"
                        )
                    }
                }
            }

            // Readiness Score Banner
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Color(0xFF0A1420),
                    border = BorderStroke(1.dp, SignalMint.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0B1F2E), Color(0xFF09131F))
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(SignalMint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = SignalMint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.sys_score_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = "${state.activeScore}/${state.totalScore} ${stringResource(R.string.sys_status_active)}",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                            StatusPill(
                                text = if (state.activeScore == state.totalScore) "সম্পূর্ণ" else "আংশিক",
                                color = if (state.activeScore == state.totalScore) SignalMint else SimAmber
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = SignalMint,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )

                        if (state.statusMessage.isNotBlank()) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalMint
                            )
                        }
                    }
                }
            }

            // App Language Card (Bengali / English)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = WifiCyan)
                            Text(
                                text = stringResource(R.string.lang_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = language != AppPreferences.LANG_EN,
                                onClick = { onSelectLanguage(AppPreferences.LANG_BN) },
                                label = { Text(stringResource(R.string.lang_bn)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("lang_chip_bn")
                            )
                            FilterChip(
                                selected = language == AppPreferences.LANG_EN,
                                onClick = { onSelectLanguage(AppPreferences.LANG_EN) },
                                label = { Text(stringResource(R.string.lang_en)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("lang_chip_en")
                            )
                        }
                    }
                }
            }

            // Mesh Audio Quality & Echo Cancellation Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, SignalMint.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SignalMint)
                            Text(
                                text = stringResource(R.string.audio_settings_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = stringResource(R.string.audio_quality_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioQualityPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = audioSettings.quality == preset,
                                    onClick = { onSelectAudioQuality(preset) },
                                    label = {
                                        Text(
                                            text = if (language == AppPreferences.LANG_EN) preset.labelEn else preset.labelBn,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("audio_quality_chip_${preset.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        AudioToggleRow(
                            title = stringResource(R.string.audio_echo_title),
                            description = stringResource(R.string.audio_echo_desc),
                            checked = audioSettings.echoCancelerEnabled,
                            onCheckedChange = onToggleEchoCanceler,
                            testTag = "switch_echo_cancel"
                        )
                        AudioToggleRow(
                            title = stringResource(R.string.audio_noise_title),
                            description = stringResource(R.string.audio_noise_desc),
                            checked = audioSettings.noiseSuppressorEnabled,
                            onCheckedChange = onToggleNoiseSuppressor,
                            testTag = "switch_noise_suppress"
                        )
                        AudioToggleRow(
                            title = stringResource(R.string.audio_reconnect_title),
                            description = stringResource(R.string.audio_reconnect_desc),
                            checked = audioSettings.autoReconnectEnabled,
                            onCheckedChange = onToggleAutoReconnect,
                            testTag = "switch_auto_reconnect"
                        )
                    }
                }
            }

            // 1. Default Dialer (InCallService / ROLE_DIALER)
            item {
                SystemCapabilityCard(
                    icon = Icons.Rounded.Dialpad,
                    accent = SignalMint,
                    title = stringResource(R.string.sys_dialer_title),
                    description = stringResource(R.string.sys_dialer_desc),
                    isActive = state.isDefaultDialer,
                    primaryButtonText = if (state.isDefaultDialer) "ডিফল্ট চালু আছে" else stringResource(R.string.sys_dialer_btn),
                    primaryEnabled = !state.isDefaultDialer,
                    onPrimaryClick = onRequestDefaultDialer,
                    primaryTestTag = "sys_request_dialer_button"
                )
            }

            // 2. Virtual Calling Account (ConnectionService / PhoneAccount)
            item {
                SystemCapabilityCard(
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = WifiCyan,
                    title = stringResource(R.string.sys_account_title),
                    description = stringResource(R.string.sys_account_desc),
                    isActive = state.isVirtualAccountRegistered,
                    primaryButtonText = if (state.isVirtualAccountRegistered) {
                        stringResource(R.string.sys_account_settings_btn)
                    } else {
                        stringResource(R.string.sys_account_register_btn)
                    },
                    onPrimaryClick = {
                        if (state.isVirtualAccountRegistered) onOpenCallingAccountsSettings()
                        else onRegisterVirtualAccount()
                    },
                    secondaryButtonText = if (state.isVirtualAccountRegistered) {
                        stringResource(R.string.sys_account_remove_btn)
                    } else null,
                    onSecondaryClick = if (state.isVirtualAccountRegistered) onUnregisterVirtualAccount else null,
                    primaryTestTag = "sys_virtual_account_button"
                )
            }

            // 3. SIM & Audio System Permissions
            item {
                val allCorePerms = state.hasSimPermissions && state.hasAudioPermission
                SystemCapabilityCard(
                    icon = Icons.Rounded.Security,
                    accent = SimAmber,
                    title = stringResource(R.string.sys_perms_title),
                    description = stringResource(R.string.sys_perms_desc),
                    isActive = allCorePerms,
                    primaryButtonText = if (allCorePerms) "অনুমতি সম্পন্ন" else stringResource(R.string.btn_grant_permission),
                    primaryEnabled = !allCorePerms,
                    onPrimaryClick = onRequestSimAndAudioPermissions,
                    primaryTestTag = "sys_grant_perms_button"
                )
            }

            // 4. Background Battery Optimization
            item {
                SystemCapabilityCard(
                    icon = Icons.Rounded.BatterySaver,
                    accent = BluetoothCobalt,
                    title = stringResource(R.string.sys_battery_title),
                    description = stringResource(R.string.sys_battery_desc),
                    isActive = state.isIgnoringBatteryOptimization,
                    primaryButtonText = stringResource(R.string.sys_battery_btn),
                    onPrimaryClick = onOpenBatterySettings,
                    primaryTestTag = "sys_battery_button"
                )
            }

            // Quick Hotspot & Tethering Shortcut
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = WifiCyan)
                        Text(
                            text = stringResource(R.string.bridge_open_hotspot),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onOpenHotspotSettings,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("খুলুন", maxLines = 1)
                        }
                    }
                }
            }

            // Transparent OS architecture note
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, SimAmber.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = SimAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.sys_os_limit_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.sys_os_limit_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SystemCapabilityCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String,
    isActive: Boolean,
    primaryButtonText: String,
    primaryEnabled: Boolean = true,
    onPrimaryClick: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    primaryTestTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isActive) SignalMint.copy(alpha = 0.40f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(if (isActive) R.string.sys_status_active else R.string.sys_status_inactive),
                    tint = if (isActive) SignalMint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrimaryClick,
                    enabled = primaryEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) accent.copy(alpha = 0.22f) else accent,
                        contentColor = if (isActive) accent else Color(0xFF001C16)
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(primaryTestTag)
                ) {
                    Text(
                        text = primaryButtonText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (secondaryButtonText != null && onSecondaryClick != null) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(secondaryButtonText, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
