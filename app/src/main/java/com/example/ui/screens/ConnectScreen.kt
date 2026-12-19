package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SavedPeerEntity
import com.example.data.model.CallChannel
import com.example.data.model.DiscoveredPeer
import com.example.data.model.SimCallState
import com.example.ui.PermissionSnapshot
import com.example.ui.components.PeerCard
import com.example.ui.components.PermissionPromptCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.BluetoothCobalt
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber
import com.example.ui.theme.WifiCyan

@Composable
fun ConnectScreen(
    deviceName: String,
    isListeningMode: Boolean,
    btEnabled: Boolean,
    btScanning: Boolean,
    btPeers: List<DiscoveredPeer>,
    wifiEnabled: Boolean,
    wifiScanning: Boolean,
    wifiLocalIp: String?,
    wifiPeers: List<DiscoveredPeer>,
    wifiStatusHint: String,
    savedPeers: List<SavedPeerEntity>,
    simState: SimCallState,
    permissions: PermissionSnapshot,
    onToggleListening: (Boolean) -> Unit,
    onScanNearby: () -> Unit,
    onRequestEnableBluetooth: () -> Unit,
    onRequestDiscoverable: () -> Unit,
    onOpenManualWifi: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestWifiPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onCallPeer: (DiscoveredPeer) -> Unit,
    onCallSavedPeer: (SavedPeerEntity) -> Unit,
    onRemoveSavedPeer: (String) -> Unit,
    onOpenNearbyList: () -> Unit,
    onOpenSimBridge: () -> Unit,
    onIpCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScanning = btScanning || wifiScanning

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 800.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 1100.dp else 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Atmospheric Radar Hero Card
            item {
                RadarHeroCard(
                    deviceName = deviceName,
                    isListeningMode = isListeningMode,
                    isScanning = isScanning,
                    btEnabled = btEnabled,
                    wifiEnabled = wifiEnabled,
                    simState = simState,
                    onToggleListening = onToggleListening
                )
            }

            // Audio permission prompt if missing
            if (!permissions.audio) {
                item {
                    PermissionPromptCard(
                        title = stringResource(R.string.permission_needed_title),
                        description = stringResource(R.string.permission_audio_desc),
                        buttonText = stringResource(R.string.btn_grant_permission),
                        accentColor = SignalMint,
                        onGrant = onRequestAudioPermission,
                        modifier = Modifier.testTag("grant_audio_perm_card")
                    )
                }
            }

            // Primary Discovery Action Row
            item {
                ActionButtonsRow(
                    isScanning = isScanning,
                    onScanNearby = onScanNearby,
                    onRequestDiscoverable = onRequestDiscoverable,
                    onOpenManualWifi = onOpenManualWifi
                )
            }

            // Quick link to dedicated Nearby Mesh Discovery List Screen
            item {
                val totalDiscovered = btPeers.size + wifiPeers.size
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .testTag("open_nearby_mesh_card"),
                    onClick = onOpenNearbyList,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, WifiCyan.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(WifiCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = WifiCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.nearby_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.nearby_peer_count_format, totalDiscovered),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = onOpenNearbyList,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_nearby_mesh_button")
                        ) {
                            Text(
                                text = stringResource(R.string.nearby_view_all_cta),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Two-Phone SIM Bridge Card (1 SIM shared across 2 phones)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .testTag("open_sim_bridge_card"),
                    onClick = onOpenSimBridge,
                    shape = MaterialTheme.shapes.medium,
                    color = SimAmber.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, SimAmber.copy(alpha = 0.38f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(SimAmber.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CellTower,
                                    contentDescription = null,
                                    tint = SimAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.bridge_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.bridge_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onOpenSimBridge,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SimAmber,
                                contentColor = Color(0xFF2B1900)
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_sim_bridge_button")
                        ) {
                            Text(
                                text = stringResource(R.string.bridge_open_cta),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Saved Peers Section
            if (savedPeers.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.saved_peers_section),
                        icon = Icons.Rounded.Devices,
                        accent = MaterialTheme.colorScheme.primary,
                        count = savedPeers.size
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        savedPeers.take(4).forEach { saved ->
                            val channel = runCatching { CallChannel.valueOf(saved.channel) }
                                .getOrDefault(CallChannel.WIFI)
                            PeerCard(
                                peer = DiscoveredPeer(
                                    id = "saved_${saved.address}",
                                    name = saved.name,
                                    address = saved.address,
                                    channel = channel,
                                    port = saved.port
                                ),
                                badgeLabel = "সংরক্ষিত",
                                onCall = { onCallSavedPeer(saved) },
                                onRemove = { onRemoveSavedPeer(saved.address) }
                            )
                        }
                    }
                }
            }

            // Bluetooth + Wi-Fi Panels (Side-by-side on Tablets, stacked on Phones)
            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            BluetoothSectionPanel(
                                btEnabled = btEnabled,
                                btScanning = btScanning,
                                hasPermission = permissions.bluetooth,
                                peers = btPeers,
                                onRequestPermission = onRequestBluetoothPermission,
                                onEnableBluetooth = onRequestEnableBluetooth,
                                onCallPeer = onCallPeer
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            WifiSectionPanel(
                                wifiLocalIp = wifiLocalIp,
                                wifiScanning = wifiScanning,
                                hasPermission = permissions.wifiDirect,
                                statusHint = wifiStatusHint,
                                peers = wifiPeers,
                                onRequestPermission = onRequestWifiPermission,
                                onOpenManualWifi = onOpenManualWifi,
                                onCallPeer = onCallPeer,
                                onIpCopied = onIpCopied
                            )
                        }
                    }
                }
            } else {
                item {
                    BluetoothSectionPanel(
                        btEnabled = btEnabled,
                        btScanning = btScanning,
                        hasPermission = permissions.bluetooth,
                        peers = btPeers,
                        onRequestPermission = onRequestBluetoothPermission,
                        onEnableBluetooth = onRequestEnableBluetooth,
                        onCallPeer = onCallPeer
                    )
                }
                item {
                    WifiSectionPanel(
                        wifiLocalIp = wifiLocalIp,
                        wifiScanning = wifiScanning,
                        hasPermission = permissions.wifiDirect,
                        statusHint = wifiStatusHint,
                        peers = wifiPeers,
                        onRequestPermission = onRequestWifiPermission,
                        onOpenManualWifi = onOpenManualWifi,
                        onCallPeer = onCallPeer,
                        onIpCopied = onIpCopied
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RadarHeroCard(
    deviceName: String,
    isListeningMode: Boolean,
    isScanning: Boolean,
    btEnabled: Boolean,
    wifiEnabled: Boolean,
    simState: SimCallState,
    onToggleListening: (Boolean) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radarPulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseProgress"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF0A1420),
        border = BorderStroke(1.dp, SignalMint.copy(alpha = if (isListeningMode) 0.45f else 0.18f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Generated Hero Backdrop Artwork
            Image(
                painter = painterResource(id = R.drawable.img_radar_hero),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.48f,
                modifier = Modifier.matchParentSize()
            )
            // Scrim for sharp Bengali typography contrast
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xBB070E18),
                                Color(0xE00A1420)
                            )
                        )
                    )
            )
            // Live animated radar rings overlay when scanning/listening
            if (isListeningMode || isScanning) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width * 0.85f, size.height * 0.45f)
                    val maxRadius = size.height * 0.9f
                    for (i in 0..1) {
                        val t = (pulseProgress + i * 0.5f) % 1f
                        drawCircle(
                            color = (if (isScanning) WifiCyan else SignalMint).copy(alpha = (1f - t) * 0.35f),
                            radius = maxRadius * t,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live offline status pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (simState.isAirplaneMode) {
                        StatusPill(
                            text = stringResource(R.string.status_airplane_mode),
                            color = SimAmber,
                            icon = Icons.Rounded.Flight
                        )
                    } else if (!simState.isMobileDataEnabled) {
                        StatusPill(
                            text = stringResource(R.string.status_sim_data_off),
                            color = SignalMint,
                            icon = Icons.Rounded.SignalCellularOff
                        )
                    } else {
                        StatusPill(
                            text = stringResource(R.string.status_sim_data_on),
                            color = SimAmber,
                            icon = Icons.Rounded.CellTower
                        )
                    }

                    StatusPill(
                        text = if (btEnabled) "BT চালু" else "BT বন্ধ",
                        color = if (btEnabled) BluetoothCobalt else Color(0xFF94A3B8),
                        icon = Icons.Rounded.Bluetooth
                    )

                    StatusPill(
                        text = if (wifiEnabled) "Wi-Fi" else "Wi-Fi বন্ধ",
                        color = if (wifiEnabled) WifiCyan else Color(0xFF94A3B8),
                        icon = Icons.Rounded.Wifi
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.device_name_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    Text(
                        text = deviceName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Incoming call receive server toggle
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.listen_mode_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.listen_mode_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isListeningMode,
                            onCheckedChange = onToggleListening,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF002117),
                                checkedTrackColor = SignalMint
                            ),
                            modifier = Modifier.testTag("listening_mode_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButtonsRow(
    isScanning: Boolean,
    onScanNearby: () -> Unit,
    onRequestDiscoverable: () -> Unit,
    onOpenManualWifi: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onScanNearby,
            modifier = Modifier
                .weight(1.25f)
                .height(50.dp)
                .testTag("scan_nearby_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(if (isScanning) R.string.scanning else R.string.nearby_scan),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge
            )
        }

        FilledTonalButton(
            onClick = onRequestDiscoverable,
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("discoverable_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "দৃশ্যমান",
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium
            )
        }

        OutlinedButton(
            onClick = onOpenManualWifi,
            modifier = Modifier
                .height(50.dp)
                .testTag("manual_wifi_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Dialpad,
                contentDescription = stringResource(R.string.wifi_manual_connect),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BluetoothSectionPanel(
    btEnabled: Boolean,
    btScanning: Boolean,
    hasPermission: Boolean,
    peers: List<DiscoveredPeer>,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onCallPeer: (DiscoveredPeer) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionHeader(
                title = stringResource(R.string.bluetooth_section),
                icon = Icons.Rounded.Bluetooth,
                accent = BluetoothCobalt,
                count = peers.size
            )
            if (btScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = BluetoothCobalt
                )
            } else if (!btEnabled && hasPermission) {
                Text(
                    text = stringResource(R.string.bt_enable),
                    color = BluetoothCobalt,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        if (!hasPermission) {
            PermissionPromptCard(
                title = "ব্লুটুথ অনুমতি প্রয়োজন",
                description = stringResource(R.string.permission_bt_desc),
                buttonText = stringResource(R.string.btn_grant_permission),
                accentColor = BluetoothCobalt,
                onGrant = onRequestPermission,
                modifier = Modifier.testTag("grant_bt_perm_card")
            )
        } else if (!btEnabled) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, BluetoothCobalt.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BluetoothDisabled,
                            contentDescription = null,
                            tint = BluetoothCobalt
                        )
                        Text(
                            text = "ব্লুটুথ বন্ধ রয়েছে",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = onEnableBluetooth,
                        colors = ButtonDefaults.buttonColors(containerColor = BluetoothCobalt),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("enable_bt_button")
                    ) {
                        Text(stringResource(R.string.bt_enable), color = Color.White)
                    }
                }
            }
        } else if (peers.isEmpty()) {
            EmptyPeersCard(
                icon = Icons.Rounded.Bluetooth,
                accent = BluetoothCobalt,
                message = stringResource(R.string.bt_no_peers)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                peers.forEach { peer ->
                    PeerCard(
                        peer = peer,
                        badgeLabel = if (peer.isPaired) {
                            stringResource(R.string.bt_paired_label)
                        } else {
                            stringResource(R.string.bt_nearby_label)
                        },
                        onCall = { onCallPeer(peer) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiSectionPanel(
    wifiLocalIp: String?,
    wifiScanning: Boolean,
    hasPermission: Boolean,
    statusHint: String,
    peers: List<DiscoveredPeer>,
    onRequestPermission: () -> Unit,
    onOpenManualWifi: () -> Unit,
    onCallPeer: (DiscoveredPeer) -> Unit,
    onIpCopied: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionHeader(
                title = stringResource(R.string.wifi_section),
                icon = Icons.Rounded.WifiTethering,
                accent = WifiCyan,
                count = peers.size
            )
            if (wifiScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = WifiCyan
                )
            }
        }

        // Local IP Card for Hotspot / LAN Calling
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, WifiCyan.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wifi_ip_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = wifiLocalIp ?: stringResource(R.string.wifi_ip_unavailable),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (wifiLocalIp != null) JetBrainsMonoFamily else MaterialTheme.typography.titleMedium.fontFamily
                        ),
                        color = if (wifiLocalIp != null) WifiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (wifiLocalIp != null) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(wifiLocalIp))
                            onIpCopied()
                        },
                        modifier = Modifier.testTag("copy_ip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.btn_copy_ip),
                            tint = WifiCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (!hasPermission) {
            PermissionPromptCard(
                title = "ওয়াই-ফাই ডিরেক্ট অনুমতি",
                description = stringResource(R.string.permission_wifi_desc),
                buttonText = stringResource(R.string.btn_grant_permission),
                accentColor = WifiCyan,
                onGrant = onRequestPermission,
                modifier = Modifier.testTag("grant_wifi_perm_card")
            )
        }

        if (statusHint.isNotBlank()) {
            Text(
                text = statusHint,
                style = MaterialTheme.typography.bodySmall,
                color = WifiCyan
            )
        }

        if (peers.isEmpty()) {
            EmptyPeersCard(
                icon = Icons.Rounded.Wifi,
                accent = WifiCyan,
                message = stringResource(R.string.wifi_no_peers),
                actionLabel = stringResource(R.string.wifi_manual_connect),
                onAction = onOpenManualWifi
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                peers.forEach { peer ->
                    PeerCard(
                        peer = peer,
                        badgeLabel = if (peer.isWifiDirect) {
                            stringResource(R.string.wifi_direct_label)
                        } else {
                            stringResource(R.string.wifi_lan_label)
                        },
                        onCall = { onCallPeer(peer) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    count: Int
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
        if (count > 0) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyPeersCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent.copy(alpha = 0.55f),
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (actionLabel != null && onAction != null) {
                    OutlinedButton(
                        onClick = onAction,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
