package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectivity.BridgeConnectionState
import com.example.connectivity.BridgeRole
import com.example.connectivity.BridgeUiState
import com.example.connectivity.SimBridgeManager
import com.example.core.QrCodeHelper
import com.example.data.model.DiscoveredPeer
import com.example.data.model.SimCallState
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CallCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber
import com.example.ui.theme.WifiCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SimBridgeScreen(
    bridgeState: BridgeUiState,
    simState: SimCallState,
    wifiPeers: List<DiscoveredPeer>,
    suggestedGatewayIp: String,
    deviceName: String = "",
    onBack: () -> Unit,
    onSelectRole: (BridgeRole) -> Unit,
    onStartHost: () -> Unit,
    onConnectClient: (String) -> Unit,
    onStopBridge: () -> Unit,
    onRemoteDial: (String, Int) -> Unit,
    onRemoteAccept: () -> Unit,
    onRemoteEnd: () -> Unit,
    onRequestInternet: () -> Unit,
    onOpenHotspotSettings: () -> Unit,
    onOpenMobileDataSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onDismissNetRequest: () -> Unit,
    onIpCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var hostIpInput by remember(suggestedGatewayIp) { mutableStateOf(suggestedGatewayIp) }
    var dialInput by remember { mutableStateOf("") }
    var selectedRemoteSlot by remember { mutableIntStateOf(0) }
    var showQrScanner by remember { mutableStateOf(false) }

    val isConnected = bridgeState.connectionState == BridgeConnectionState.CONNECTED
    val isListening = bridgeState.connectionState == BridgeConnectionState.LISTENING
    val isConnecting = bridgeState.connectionState == BridgeConnectionState.CONNECTING

    if (showQrScanner) {
        QrScannerDialog(
            onDismiss = { showQrScanner = false },
            onQrScanned = { payload ->
                showQrScanner = false
                hostIpInput = payload.hostIp
                onConnectClient(payload.hostIp)
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with back navigation
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bridge_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ফিরে যান"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.bridge_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.bridge_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = when (bridgeState.connectionState) {
                            BridgeConnectionState.CONNECTED -> "সংযুক্ত"
                            BridgeConnectionState.LISTENING -> "প্রস্তুত"
                            BridgeConnectionState.CONNECTING -> "যুক্ত হচ্ছে…"
                            BridgeConnectionState.DISCONNECTED -> "বন্ধ"
                        },
                        color = when (bridgeState.connectionState) {
                            BridgeConnectionState.CONNECTED -> SignalMint
                            BridgeConnectionState.LISTENING, BridgeConnectionState.CONNECTING -> WifiCyan
                            BridgeConnectionState.DISCONNECTED -> Color(0xFF94A3B8)
                        }
                    )
                }
            }

            // Host Incoming Internet Request Alert Banner
            item {
                AnimatedVisibility(visible = bridgeState.role == BridgeRole.HOST && bridgeState.internetRequestPending) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = SimAmber.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, SimAmber)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = SimAmber)
                                Text(
                                    text = stringResource(R.string.bridge_incoming_net_req),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onOpenHotspotSettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = SimAmber, contentColor = Color(0xFF2B1900)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(stringResource(R.string.bridge_open_hotspot), maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = onOpenMobileDataSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("ডেটা চালু", maxLines = 1)
                                }
                                IconButton(onClick = onDismissNetRequest) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = "বন্ধ")
                                }
                            }
                        }
                    }
                }
            }

            // Role Selector (SIM Host vs Companion Client)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoleCard(
                        title = stringResource(R.string.bridge_role_host),
                        subtitle = stringResource(R.string.bridge_role_host_desc),
                        icon = Icons.Rounded.SimCard,
                        accent = SimAmber,
                        selected = bridgeState.role == BridgeRole.HOST,
                        onClick = { onSelectRole(BridgeRole.HOST) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bridge_role_host_card")
                    )
                    RoleCard(
                        title = stringResource(R.string.bridge_role_client),
                        subtitle = stringResource(R.string.bridge_role_client_desc),
                        icon = Icons.Rounded.Devices,
                        accent = WifiCyan,
                        selected = bridgeState.role == BridgeRole.CLIENT,
                        onClick = { onSelectRole(BridgeRole.CLIENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bridge_role_client_card")
                    )
                }
            }

            // Connection Setup Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Color(0xFF0A1420),
                    border = BorderStroke(
                        1.dp,
                        (if (isConnected) SignalMint else WifiCyan).copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0C1D30), Color(0xFF09131F))
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (bridgeState.role == BridgeRole.HOST) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.bridge_host_ip_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = bridgeState.hostIp.ifBlank { "হটস্পট বা ওয়াই-ফাই চালু করুন" },
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = if (bridgeState.hostIp.isNotBlank()) JetBrainsMonoFamily
                                            else MaterialTheme.typography.titleMedium.fontFamily
                                        ),
                                        color = if (bridgeState.hostIp.isNotBlank()) WifiCyan else Color(0xFFCBD5E1)
                                    )
                                }
                                if (bridgeState.hostIp.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(bridgeState.hostIp))
                                            onIpCopied()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "কপি",
                                            tint = WifiCyan
                                        )
                                    }
                                }
                            }

                            if (bridgeState.hostIp.isNotBlank()) {
                                val qrBitmap = remember(bridgeState.hostIp, deviceName) {
                                    QrCodeHelper.generateQrBitmap(
                                        content = QrCodeHelper.encodeBridgePayload(
                                            hostIp = bridgeState.hostIp,
                                            port = SimBridgeManager.BRIDGE_PORT,
                                            hostName = deviceName
                                        ),
                                        sizePx = 420
                                    )
                                }
                                if (qrBitmap != null) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.White
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.qr_host_card_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0A1420)
                                            )
                                            Image(
                                                bitmap = qrBitmap.asImageBitmap(),
                                                contentDescription = stringResource(R.string.qr_host_card_title),
                                                modifier = Modifier
                                                    .size(180.dp)
                                                    .testTag("bridge_host_qr_image")
                                            )
                                            Text(
                                                text = stringResource(R.string.qr_host_card_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF475569),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            if (isConnected) {
                                StatusPill(
                                    text = "যুক্ত ফোন: ${bridgeState.peerName.ifBlank { bridgeState.peerAddress }}",
                                    color = SignalMint,
                                    icon = Icons.Rounded.Link
                                )
                            }

                            Button(
                                onClick = { if (isListening || isConnected) onStopBridge() else onStartHost() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isListening || isConnected) CallCrimson else SignalMint,
                                    contentColor = if (isListening || isConnected) Color.White else Color(0xFF002117)
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("bridge_host_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isListening || isConnected) Icons.Rounded.LinkOff else Icons.Rounded.WifiTethering,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(
                                        if (isListening || isConnected) R.string.bridge_stop_host
                                        else R.string.bridge_start_host
                                    )
                                )
                            }
                        } else {
                            // Client connects to Host IP or via offline QR scan
                            FilledTonalButton(
                                onClick = { showQrScanner = true },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = WifiCyan.copy(alpha = 0.2f),
                                    contentColor = WifiCyan
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("bridge_scan_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.qr_scan_button))
                            }

                            OutlinedTextField(
                                value = hostIpInput,
                                onValueChange = { hostIpInput = it },
                                label = { Text(stringResource(R.string.bridge_host_ip_label)) },
                                placeholder = { Text("192.168.43.1") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = Color.White
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bridge_client_ip_input")
                            )

                            val ipv4Peers = wifiPeers.filter { it.address.contains(".") }
                            if (ipv4Peers.isNotEmpty() && !isConnected) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ipv4Peers.take(2).forEach { peer ->
                                        FilterChip(
                                            selected = hostIpInput == peer.address,
                                            onClick = { hostIpInput = peer.address },
                                            label = { Text(peer.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (isConnected || isConnecting) onStopBridge()
                                    else onConnectClient(hostIpInput)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isConnected || isConnecting) CallCrimson else SignalMint,
                                    contentColor = if (isConnected || isConnecting) Color.White else Color(0xFF002117)
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("bridge_client_connect_button")
                            ) {
                                Icon(
                                    imageVector = if (isConnected || isConnecting) Icons.Rounded.LinkOff else Icons.Rounded.Link,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(
                                        if (isConnected || isConnecting) R.string.bridge_disconnect
                                        else R.string.bridge_connect_host
                                    )
                                )
                            }
                        }

                        if (bridgeState.statusMessage.isNotBlank()) {
                            Text(
                                text = bridgeState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            // Remote Incoming / Active SIM Call Card (on Client when Host SIM rings or talks!)
            if (bridgeState.role == BridgeRole.CLIENT &&
                (bridgeState.hostStatus.callState == "RINGING" || bridgeState.hostStatus.callState == "OFFHOOK")
            ) {
                val ringing = bridgeState.hostStatus.callState == "RINGING"
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = if (ringing) SignalMint.copy(alpha = 0.14f) else SimAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, if (ringing) SignalMint else SimAmber)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, tint = if (ringing) SignalMint else SimAmber)
                                Text(
                                    text = stringResource(if (ringing) R.string.bridge_remote_ring_title else R.string.bridge_remote_active_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = bridgeState.hostStatus.callNumber.ifBlank { stringResource(R.string.sim_unknown_caller) },
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (ringing) {
                                    Button(
                                        onClick = onRemoteAccept,
                                        colors = ButtonDefaults.buttonColors(containerColor = SignalMint, contentColor = Color(0xFF002117)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("bridge_remote_accept_button")
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.btn_accept))
                                    }
                                }
                                Button(
                                    onClick = onRemoteEnd,
                                    colors = ButtonDefaults.buttonColors(containerColor = CallCrimson, contentColor = Color.White),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bridge_remote_end_button")
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_reject))
                                }
                            }
                        }
                    }
                }
            }

            // Client Remote SIM Dialer Card
            if (bridgeState.role == BridgeRole.CLIENT) {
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.SimCard, contentDescription = null, tint = SimAmber)
                                Text(
                                    text = stringResource(R.string.bridge_remote_dial_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            if (bridgeState.hostStatus.simSlotCount > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(bridgeState.hostStatus.simSlotCount.coerceAtMost(2)) { idx ->
                                        FilterChip(
                                            selected = selectedRemoteSlot == idx,
                                            onClick = { selectedRemoteSlot = idx },
                                            label = { Text("সিম ${idx + 1}") },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = dialInput,
                                    onValueChange = { dialInput = it },
                                    placeholder = { Text("01XXXXXXXXX") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("bridge_remote_dial_input")
                                )
                                Button(
                                    onClick = {
                                        onRemoteDial(dialInput, selectedRemoteSlot)
                                    },
                                    enabled = isConnected && dialInput.trim().isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalMint, contentColor = Color(0xFF002117)),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("bridge_remote_dial_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("কল", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Shared Internet / Hotspot Panel (for BOTH phones!)
            item {
                val dataOn = if (bridgeState.role == BridgeRole.HOST) {
                    simState.isMobileDataEnabled
                } else {
                    bridgeState.hostStatus.mobileDataOn
                }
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
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Router, contentDescription = null, tint = WifiCyan)
                                Text(
                                    text = stringResource(R.string.bridge_internet_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            StatusPill(
                                text = stringResource(if (dataOn) R.string.bridge_host_data_on else R.string.bridge_host_data_off),
                                color = if (dataOn) SignalMint else SimAmber,
                                icon = if (dataOn) Icons.Rounded.SignalCellularAlt else Icons.Rounded.SignalCellularOff
                            )
                        }

                        if (bridgeState.role == BridgeRole.HOST) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenHotspotSettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = WifiCyan, contentColor = Color(0xFF00262E)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bridge_open_hotspot_button")
                                ) {
                                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.bridge_open_hotspot), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = onOpenMobileDataSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bridge_open_data_button")
                                ) {
                                    Icon(Icons.Rounded.CellTower, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.bridge_open_mobile_data), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onRequestInternet,
                                    enabled = isConnected,
                                    colors = ButtonDefaults.buttonColors(containerColor = WifiCyan, contentColor = Color(0xFF00262E)),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(48.dp)
                                        .testTag("bridge_request_internet_button")
                                ) {
                                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("নেট চালুর অনুরোধ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onOpenWifiSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bridge_open_wifi_button")
                                ) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.bridge_open_wifi), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Live Event Log
            if (bridgeState.events.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.bridge_log_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            bridgeState.events.forEach { entry ->
                                val time = remember(entry.timestamp) {
                                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = time,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = WifiCyan
                                    )
                                    Text(
                                        text = entry.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Honest Android OS Note
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = SimAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.bridge_os_note),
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
private fun RoleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}
