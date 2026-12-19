package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CallChannel
import com.example.data.model.DiscoveredPeer
import com.example.ui.NearbyPeerFilter
import com.example.ui.PermissionSnapshot
import com.example.ui.components.PermissionPromptCard
import com.example.ui.components.StatusPill
import com.example.ui.components.channelAccentColor
import com.example.ui.components.channelIcon
import com.example.ui.components.channelLabelBn
import com.example.ui.theme.BluetoothCobalt
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber
import com.example.ui.theme.WifiCyan

@Composable
fun NearbyDiscoveryScreen(
    btEnabled: Boolean,
    btScanning: Boolean,
    btPeers: List<DiscoveredPeer>,
    wifiEnabled: Boolean,
    wifiScanning: Boolean,
    wifiLocalIp: String?,
    wifiPeers: List<DiscoveredPeer>,
    wifiStatusHint: String,
    selectedFilter: NearbyPeerFilter,
    searchQuery: String,
    permissions: PermissionSnapshot,
    onSelectFilter: (NearbyPeerFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onRefreshPaired: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenManualWifi: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestWifiPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onCallPeer: (DiscoveredPeer) -> Unit,
    onAddressCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScanning = btScanning || wifiScanning
    var expandedPeerId by remember { mutableStateOf<String?>(null) }

    val allPeers = remember(btPeers, wifiPeers) {
        (btPeers + wifiPeers)
            .distinctBy { "${it.channel.name}_${it.address}" }
            .sortedWith(
                compareByDescending<DiscoveredPeer> { isPeerCallReady(it) }
                    .thenByDescending { it.isPaired }
                    .thenByDescending { it.rssi ?: Int.MIN_VALUE }
                    .thenBy { it.name.lowercase() }
            )
    }

    val btCount = remember(allPeers) { allPeers.count { it.channel == CallChannel.BLUETOOTH } }
    val wifiCount = remember(allPeers) { allPeers.count { it.channel == CallChannel.WIFI } }
    val readyCount = remember(allPeers) { allPeers.count { isPeerCallReady(it) } }

    val filteredPeers = remember(allPeers, selectedFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allPeers.filter { peer ->
            val matchesFilter = when (selectedFilter) {
                NearbyPeerFilter.ALL -> true
                NearbyPeerFilter.BLUETOOTH -> peer.channel == CallChannel.BLUETOOTH
                NearbyPeerFilter.WIFI_DIRECT -> peer.channel == CallChannel.WIFI
                NearbyPeerFilter.READY -> isPeerCallReady(peer)
            }
            val matchesQuery = q.isEmpty() ||
                peer.name.lowercase().contains(q) ||
                peer.address.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mesh Discovery Status Hero Card
            item {
                MeshScanHeaderCard(
                    totalCount = allPeers.size,
                    btEnabled = btEnabled,
                    wifiEnabled = wifiEnabled,
                    wifiLocalIp = wifiLocalIp,
                    isScanning = isScanning,
                    onStartScan = onStartScan,
                    onStopScan = onStopScan,
                    onRefreshPaired = onRefreshPaired,
                    onOpenManualWifi = onOpenManualWifi
                )
            }

            // Inline Permission Prompts (only when needed)
            if (!permissions.bluetooth) {
                item {
                    PermissionPromptCard(
                        title = "ব্লুটুথ অনুমতি প্রয়োজন",
                        description = stringResource(R.string.permission_bt_desc),
                        buttonText = stringResource(R.string.btn_grant_permission),
                        accentColor = BluetoothCobalt,
                        onGrant = onRequestBluetoothPermission,
                        modifier = Modifier.testTag("nearby_grant_bt_perm")
                    )
                }
            }
            if (!permissions.wifiDirect) {
                item {
                    PermissionPromptCard(
                        title = "ওয়াই-ফাই ডিরেক্ট অনুমতি",
                        description = stringResource(R.string.permission_wifi_desc),
                        buttonText = stringResource(R.string.btn_grant_permission),
                        accentColor = WifiCyan,
                        onGrant = onRequestWifiPermission,
                        modifier = Modifier.testTag("nearby_grant_wifi_perm")
                    )
                }
            }
            if (!permissions.audio) {
                item {
                    PermissionPromptCard(
                        title = stringResource(R.string.permission_needed_title),
                        description = stringResource(R.string.permission_audio_desc),
                        buttonText = stringResource(R.string.btn_grant_permission),
                        accentColor = SignalMint,
                        onGrant = onRequestAudioPermission,
                        modifier = Modifier.testTag("nearby_grant_audio_perm")
                    )
                }
            }

            // Enable Bluetooth banner if permitted but switched off
            if (permissions.bluetooth && !btEnabled) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = BluetoothCobalt.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, BluetoothCobalt.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BluetoothDisabled,
                                contentDescription = null,
                                tint = BluetoothCobalt
                            )
                            Text(
                                text = "ব্লুটুথ বন্ধ — ডিভাইস খুঁজতে চালু করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = onEnableBluetooth,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("nearby_enable_bt_button")
                            ) {
                                Text(stringResource(R.string.bt_enable))
                            }
                        }
                    }
                }
            }

            // Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.nearby_search_hint),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("nearby_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "মুছুন"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nearby_search_input")
                )
            }

            // Filter Chips Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeshFilterChip(
                        label = "${stringResource(R.string.nearby_filter_all)} (${allPeers.size})",
                        selected = selectedFilter == NearbyPeerFilter.ALL,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onSelectFilter(NearbyPeerFilter.ALL) },
                        testTag = "nearby_filter_all"
                    )
                    MeshFilterChip(
                        label = "${stringResource(R.string.nearby_filter_bt)} ($btCount)",
                        selected = selectedFilter == NearbyPeerFilter.BLUETOOTH,
                        accent = BluetoothCobalt,
                        onClick = { onSelectFilter(NearbyPeerFilter.BLUETOOTH) },
                        testTag = "nearby_filter_bt"
                    )
                    MeshFilterChip(
                        label = "${stringResource(R.string.nearby_filter_wifi)} ($wifiCount)",
                        selected = selectedFilter == NearbyPeerFilter.WIFI_DIRECT,
                        accent = WifiCyan,
                        onClick = { onSelectFilter(NearbyPeerFilter.WIFI_DIRECT) },
                        testTag = "nearby_filter_wifi"
                    )
                    MeshFilterChip(
                        label = "${stringResource(R.string.nearby_filter_ready)} ($readyCount)",
                        selected = selectedFilter == NearbyPeerFilter.READY,
                        accent = SignalMint,
                        onClick = { onSelectFilter(NearbyPeerFilter.READY) },
                        testTag = "nearby_filter_ready"
                    )
                }
            }

            if (wifiStatusHint.isNotBlank()) {
                item {
                    Text(
                        text = wifiStatusHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = WifiCyan,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Discovered Mesh Peer List or Empty State
            if (filteredPeers.isEmpty()) {
                item {
                    MeshEmptyStateCard(
                        hasAnyPeers = allPeers.isNotEmpty(),
                        isScanning = isScanning,
                        onStartScan = onStartScan,
                        onClearFilters = {
                            onSelectFilter(NearbyPeerFilter.ALL)
                            onSearchQueryChange("")
                        },
                        onOpenManualWifi = onOpenManualWifi
                    )
                }
            } else {
                items(
                    items = filteredPeers,
                    key = { "${it.channel.name}_${it.address}" }
                ) { peer ->
                    val peerKey = "${peer.channel.name}_${peer.address}"
                    val isExpanded = expandedPeerId == peerKey
                    MeshPeerListCard(
                        peer = peer,
                        expanded = isExpanded,
                        onToggleExpand = {
                            expandedPeerId = if (isExpanded) null else peerKey
                        },
                        onCall = { onCallPeer(peer) },
                        onAddressCopied = onAddressCopied
                    )
                }
            }

            // Helpful Mesh Calling Footnote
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.nearby_mesh_tip),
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
private fun MeshScanHeaderCard(
    totalCount: Int,
    btEnabled: Boolean,
    wifiEnabled: Boolean,
    wifiLocalIp: String?,
    isScanning: Boolean,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onRefreshPaired: () -> Unit,
    onOpenManualWifi: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "meshPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meshPulseValue"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF0A1420),
        border = BorderStroke(
            1.dp,
            (if (isScanning) WifiCyan else SignalMint).copy(alpha = 0.35f)
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle background gradient + mesh radar rings
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0C1C2E),
                                Color(0xFF09131F)
                            )
                        )
                    )
            )
            if (isScanning) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width * 0.88f, size.height * 0.34f)
                    val maxR = size.height * 0.85f
                    for (i in 0..1) {
                        val t = (pulse + i * 0.5f) % 1f
                        drawCircle(
                            color = WifiCyan.copy(alpha = (1f - t) * 0.30f),
                            radius = maxR * t,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(SignalMint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = SignalMint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.nearby_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isScanning) {
                                    stringResource(R.string.scanning)
                                } else {
                                    stringResource(R.string.nearby_peer_count_format, totalCount)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isScanning) WifiCyan else Color(0xFF94A3B8)
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshPaired,
                        modifier = Modifier.testTag("nearby_refresh_paired_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.nearby_refresh_paired),
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Channel status indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = if (btEnabled) "BT চালু" else "BT বন্ধ",
                        color = if (btEnabled) BluetoothCobalt else Color(0xFF94A3B8),
                        icon = Icons.Rounded.Bluetooth
                    )
                    StatusPill(
                        text = if (wifiEnabled) "Wi-Fi Direct" else "Wi-Fi বন্ধ",
                        color = if (wifiEnabled) WifiCyan else Color(0xFF94A3B8),
                        icon = Icons.Rounded.Wifi
                    )
                    if (!wifiLocalIp.isNullOrBlank()) {
                        StatusPill(
                            text = wifiLocalIp,
                            color = SignalMint,
                            icon = Icons.Rounded.WifiTethering
                        )
                    }
                }

                // Scan / Stop + Manual IP actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { if (isScanning) onStopScan() else onStartScan() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isScanning) Color(0xFF1F3044) else SignalMint,
                            contentColor = if (isScanning) Color.White else Color(0xFF002117)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("nearby_scan_toggle_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = WifiCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.nearby_stop_scan),
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.nearby_rescan),
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenManualWifi,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("nearby_manual_ip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dialpad,
                            contentDescription = stringResource(R.string.wifi_manual_connect),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "IP",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeshFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    )
}

@Composable
private fun MeshPeerListCard(
    peer: DiscoveredPeer,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCall: () -> Unit,
    onAddressCopied: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val accent = channelAccentColor(peer.channel)
    val callReady = isPeerCallReady(peer)
    val signalStrength = remember(peer.rssi) { computeSignalBars(peer.rssi) }
    val statusBadge = when {
        peer.channel == CallChannel.BLUETOOTH && peer.isPaired -> stringResource(R.string.bt_paired_label)
        peer.channel == CallChannel.BLUETOOTH -> stringResource(R.string.bt_nearby_label)
        peer.isWifiDirect && !peer.address.contains(".") -> stringResource(R.string.wifi_direct_label)
        peer.isWifiDirect -> stringResource(R.string.nearby_mesh_ready)
        else -> stringResource(R.string.wifi_lan_label)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onToggleExpand() }
            .testTag("nearby_peer_card_${peer.address}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (expanded) accent.copy(alpha = 0.50f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = channelIcon(peer.channel),
                        contentDescription = channelLabelBn(peer.channel),
                        tint = accent,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = peer.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (peer.rssi != null) {
                            SignalStrengthBars(
                                bars = signalStrength,
                                color = signalColorForBars(signalStrength)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = peer.address,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "• $statusBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(20.dp)
                )

                Button(
                    onClick = onCall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (callReady) SignalMint else accent,
                        contentColor = if (callReady) Color(0xFF002117) else Color.White
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("nearby_call_peer_${peer.address}")
                ) {
                    Icon(
                        imageVector = if (callReady) Icons.Rounded.Call else Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (callReady) stringResource(R.string.btn_call)
                        else stringResource(R.string.nearby_pair_first),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            // Expandable technical peer metadata
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DetailItem(
                            label = stringResource(R.string.nearby_detail_channel),
                            value = channelLabelBn(peer.channel) + if (peer.isWifiDirect) " (Direct)" else ""
                        )
                        if (peer.channel == CallChannel.WIFI) {
                            DetailItem(
                                label = stringResource(R.string.nearby_detail_port),
                                value = peer.port.toString(),
                                mono = true
                            )
                        }
                        if (peer.rssi != null) {
                            val labelRes = when {
                                signalStrength >= 3 -> R.string.nearby_signal_strong
                                signalStrength == 2 -> R.string.nearby_signal_medium
                                else -> R.string.nearby_signal_weak
                            }
                            DetailItem(
                                label = stringResource(R.string.nearby_detail_signal),
                                value = "${peer.rssi} dBm (${stringResource(labelRes)})",
                                mono = true
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DetailItem(
                            label = stringResource(R.string.nearby_detail_address),
                            value = peer.address,
                            mono = true
                        )
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(peer.address))
                                onAddressCopied()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("nearby_copy_addr_${peer.address}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.nearby_detail_copy),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailItem(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SignalStrengthBars(
    bars: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val inactive = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier.size(width = 18.dp, height = 13.dp)) {
        val barWidth = 3.dp.toPx()
        val gap = (size.width - barWidth * 4) / 3f
        val heights = listOf(0.32f, 0.55f, 0.78f, 1.0f)
        heights.forEachIndexed { idx, frac ->
            val h = size.height * frac
            drawRoundRect(
                color = if (idx < bars) color else inactive,
                topLeft = Offset(idx * (barWidth + gap), size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun MeshEmptyStateCard(
    hasAnyPeers: Boolean,
    isScanning: Boolean,
    onStartScan: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenManualWifi: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        color = WifiCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.nearby_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (hasAnyPeers) R.string.nearby_empty_filter_desc else R.string.nearby_empty_desc
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasAnyPeers) {
                    FilledTonalButton(
                        onClick = onClearFilters,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.nearby_filter_all))
                    }
                } else if (!isScanning) {
                    Button(
                        onClick = onStartScan,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalMint,
                            contentColor = Color(0xFF002117)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("nearby_empty_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.nearby_start_scan_btn))
                    }
                }

                OutlinedButton(
                    onClick = onOpenManualWifi,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.wifi_manual_connect))
                }
            }
        }
    }
}

private fun isPeerCallReady(peer: DiscoveredPeer): Boolean {
    return when (peer.channel) {
        CallChannel.BLUETOOTH -> peer.isPaired
        CallChannel.WIFI -> peer.address.contains(".") // IPv4 address ready for direct socket call
        CallChannel.SIM -> true
    }
}

private fun computeSignalBars(rssi: Int?): Int {
    if (rssi == null) return 0
    return when {
        rssi >= -55 -> 4
        rssi >= -68 -> 3
        rssi >= -80 -> 2
        else -> 1
    }
}

private fun signalColorForBars(bars: Int): Color = when {
    bars >= 3 -> SignalMint
    bars == 2 -> SimAmber
    else -> Color(0xFFEF4444)
}
