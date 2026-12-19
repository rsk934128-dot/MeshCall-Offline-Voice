package com.example

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppPreferences
import com.example.core.LocaleHelper
import com.example.core.PermissionsHelper
import com.example.data.model.CallChannel
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.ManualWifiDialog
import com.example.ui.components.QuickGuideDialog
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.CallForwardingScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.NearbyDiscoveryScreen
import com.example.ui.screens.OngoingCallMiniBar
import com.example.ui.screens.SimBridgeScreen
import com.example.ui.screens.SimDialerScreen
import com.example.ui.screens.SystemSupportScreen
import com.example.ui.theme.TarongoCallTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val lang = AppPreferences.getSavedLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrapContext(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val isDark by vm.isDarkTheme.collectAsStateWithLifecycle()
            TarongoCallTheme(darkTheme = isDark) {
                TarongoAppRoot(viewModel = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TarongoAppRoot(viewModel: MainViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showSimBridge by viewModel.showSimBridge.collectAsStateWithLifecycle()
    val showSystemSupport by viewModel.showSystemSupport.collectAsStateWithLifecycle()
    val showCallForwarding by viewModel.showCallForwarding.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val lastMeshPeer by viewModel.lastMeshPeer.collectAsStateWithLifecycle()
    val systemSupportState by viewModel.systemSupportState.collectAsStateWithLifecycle()
    val bridgeState by viewModel.bridgeState.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val isCallScreenMinimized by viewModel.isCallScreenMinimized.collectAsStateWithLifecycle()
    val dialedNumber by viewModel.dialedNumber.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val savedPeers by viewModel.savedPeers.collectAsStateWithLifecycle()
    val simState by viewModel.simState.collectAsStateWithLifecycle()
    val isListeningMode by viewModel.isListeningMode.collectAsStateWithLifecycle()
    val deviceName by viewModel.deviceDisplayName.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val btEnabled by viewModel.btEnabled.collectAsStateWithLifecycle()
    val btScanning by viewModel.btScanning.collectAsStateWithLifecycle()
    val btPeers by viewModel.btPeers.collectAsStateWithLifecycle()

    val wifiEnabled by viewModel.wifiEnabled.collectAsStateWithLifecycle()
    val wifiLocalIp by viewModel.wifiLocalIp.collectAsStateWithLifecycle()
    val wifiScanning by viewModel.wifiScanning.collectAsStateWithLifecycle()
    val wifiPeers by viewModel.wifiPeers.collectAsStateWithLifecycle()
    val wifiStatusHint by viewModel.wifiStatusHint.collectAsStateWithLifecycle()
    val nearbyFilter by viewModel.nearbyFilter.collectAsStateWithLifecycle()
    val nearbySearchQuery by viewModel.nearbySearchQuery.collectAsStateWithLifecycle()
    val totalDiscoveredPeers = btPeers.size + wifiPeers.size

    var showGuide by remember { mutableStateOf(false) }
    var showManualWifi by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val ipCopiedText = stringResource(R.string.ip_copied)
    val addressCopiedText = stringResource(R.string.nearby_address_copied)

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // System permission launchers
    val multiPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshConnectivity()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshConnectivity()
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemSupport()
    }

    // Return to Connect tab on back press from secondary tabs
    BackHandler(enabled = selectedTab != AppTab.CONNECT) {
        viewModel.selectTab(AppTab.CONNECT)
    }

    if (showGuide) {
        QuickGuideDialog(onDismiss = { showGuide = false })
    }

    if (showManualWifi) {
        val prefix = wifiLocalIp?.substringBeforeLast('.')?.plus('.')
        ManualWifiDialog(
            suggestedIpPrefix = prefix,
            onDismiss = { showManualWifi = false },
            onCall = { ip, name -> viewModel.callManualWifiIp(ip, name) }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        actions = {
                            TextButton(
                                onClick = {
                                    val next = if (language == AppPreferences.LANG_EN) {
                                        AppPreferences.LANG_BN
                                    } else {
                                        AppPreferences.LANG_EN
                                    }
                                    viewModel.setLanguage(next)
                                    (context as? Activity)?.recreate()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_language_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.lang_switch_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { viewModel.openSystemSupport() },
                                modifier = Modifier.testTag("open_system_support_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = stringResource(R.string.sys_support_title),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleTheme() },
                                modifier = Modifier.testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "থিম বদলান",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = { showGuide = true },
                                modifier = Modifier.testTag("open_guide_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HelpOutline,
                                    contentDescription = stringResource(R.string.guide_title),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            val navTabs = listOf(
                                Triple(AppTab.CONNECT, stringResource(R.string.nav_connect), Icons.Rounded.WifiTethering to Icons.Outlined.WifiTethering),
                                Triple(AppTab.NEARBY, stringResource(R.string.nav_nearby), Icons.Rounded.Radar to Icons.Outlined.Radar),
                                Triple(AppTab.SIM_CALL, stringResource(R.string.nav_sim_call), Icons.Rounded.SimCard to Icons.Outlined.SimCard),
                                Triple(AppTab.HISTORY, stringResource(R.string.nav_history), Icons.Rounded.History to Icons.Outlined.History)
                            )
                            navTabs.forEach { (tab, label, icons) ->
                                val selected = tab == selectedTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        if (tab == AppTab.NEARBY && totalDiscoveredPeers > 0) {
                                            BadgedBox(
                                                badge = { Badge { Text(totalDiscoveredPeers.toString()) } }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) icons.first else icons.second,
                                                    contentDescription = label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        }
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            RailNavItems(
                                selectedTab = selectedTab,
                                discoveredCount = totalDiscoveredPeers,
                                onSelect = { viewModel.selectTab(it) }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        OngoingCallMiniBar(
                            callState = activeCall,
                            visible = isCallScreenMinimized,
                            onExpand = { viewModel.expandCallScreen() },
                            onToggleMute = { viewModel.toggleMute() },
                            onEndCall = { viewModel.endActiveCall() }
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (showSystemSupport) {
                                SystemSupportScreen(
                                    state = systemSupportState,
                                    language = language,
                                    audioSettings = audioSettings,
                                    onSelectLanguage = { targetLang ->
                                        if (targetLang != language) {
                                            viewModel.setLanguage(targetLang)
                                            (context as? Activity)?.recreate()
                                        }
                                    },
                                    onSelectAudioQuality = { viewModel.setAudioQuality(it) },
                                    onToggleEchoCanceler = { viewModel.setEchoCanceler(it) },
                                    onToggleNoiseSuppressor = { viewModel.setNoiseSuppressor(it) },
                                    onToggleAutoReconnect = { viewModel.setAutoReconnect(it) },
                                    onBack = { viewModel.closeSystemSupport() },
                                    onRefresh = { viewModel.refreshSystemSupport() },
                                    onRequestDefaultDialer = {
                                        viewModel.systemSupportManager.createDefaultDialerRequestIntent()?.let { intent ->
                                            runCatching { defaultDialerLauncher.launch(intent) }
                                        }
                                    },
                                    onRegisterVirtualAccount = { viewModel.registerVirtualPhoneAccount() },
                                    onUnregisterVirtualAccount = { viewModel.unregisterVirtualPhoneAccount() },
                                    onOpenCallingAccountsSettings = { viewModel.openCallingAccountsSettings() },
                                    onOpenBatterySettings = { viewModel.openBatterySettings() },
                                    onRequestSimAndAudioPermissions = {
                                        val combined = PermissionsHelper.simPermissions() + PermissionsHelper.audioPermissions()
                                        multiPermLauncher.launch(combined)
                                    },
                                    onOpenHotspotSettings = { viewModel.openHotspotSettingsFromBridge() }
                                )
                            } else if (showCallForwarding) {
                                CallForwardingScreen(
                                    simState = simState,
                                    onBack = { viewModel.closeCallForwarding() },
                                    onSelectSim = { viewModel.selectSimSlot(it) },
                                    onDialMmiCode = { viewModel.dialMmiCode(it) }
                                )
                            } else if (showSimBridge) {
                                SimBridgeScreen(
                                    bridgeState = bridgeState,
                                    simState = simState,
                                    wifiPeers = wifiPeers,
                                    suggestedGatewayIp = viewModel.guessBridgeGatewayIp(),
                                    deviceName = deviceName,
                                    onBack = { viewModel.closeSimBridge() },
                                    onSelectRole = { viewModel.setBridgeRole(it) },
                                    onStartHost = { viewModel.startBridgeHost() },
                                    onConnectClient = { viewModel.connectBridgeClient(it) },
                                    onStopBridge = { viewModel.stopBridge() },
                                    onRemoteDial = { num, slot -> viewModel.sendBridgeRemoteDial(num, slot) },
                                    onRemoteAccept = { viewModel.sendBridgeRemoteAccept() },
                                    onRemoteEnd = { viewModel.sendBridgeRemoteEnd() },
                                    onRequestInternet = { viewModel.requestHostInternet() },
                                    onOpenHotspotSettings = { viewModel.openHotspotSettingsFromBridge() },
                                    onOpenMobileDataSettings = { viewModel.openMobileDataSettingsFromBridge() },
                                    onOpenWifiSettings = { viewModel.openWifiSettingsFromBridge() },
                                    onDismissNetRequest = { viewModel.dismissBridgeInternetRequest() },
                                    onIpCopied = {
                                        scope.launch { snackbarHostState.showSnackbar(ipCopiedText) }
                                    }
                                )
                            } else {
                                when (selectedTab) {
                            AppTab.CONNECT -> ConnectScreen(
                                deviceName = deviceName,
                                isListeningMode = isListeningMode,
                                btEnabled = btEnabled,
                                btScanning = btScanning,
                                btPeers = btPeers,
                                wifiEnabled = wifiEnabled,
                                wifiScanning = wifiScanning,
                                wifiLocalIp = wifiLocalIp,
                                wifiPeers = wifiPeers,
                                wifiStatusHint = wifiStatusHint,
                                savedPeers = savedPeers,
                                simState = simState,
                                permissions = permissions,
                                onToggleListening = { viewModel.setListeningMode(it) },
                                onScanNearby = { viewModel.scanAllNearby() },
                                onRequestEnableBluetooth = {
                                    runCatching {
                                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    }
                                },
                                onRequestDiscoverable = {
                                    val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                                    }
                                    runCatching { discoverableLauncher.launch(intent) }
                                },
                                onOpenManualWifi = { showManualWifi = true },
                                onRequestBluetoothPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.bluetoothPermissions())
                                },
                                onRequestWifiPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.wifiDirectPermissions())
                                },
                                onRequestAudioPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.audioPermissions())
                                },
                                onCallPeer = { viewModel.callPeer(it) },
                                onCallSavedPeer = { viewModel.callSavedPeer(it) },
                                onRemoveSavedPeer = { viewModel.removeSavedPeer(it) },
                                onOpenNearbyList = { viewModel.selectTab(AppTab.NEARBY) },
                                onOpenSimBridge = { viewModel.openSimBridge() },
                                onIpCopied = {
                                    scope.launch { snackbarHostState.showSnackbar(ipCopiedText) }
                                }
                            )

                            AppTab.NEARBY -> NearbyDiscoveryScreen(
                                btEnabled = btEnabled,
                                btScanning = btScanning,
                                btPeers = btPeers,
                                wifiEnabled = wifiEnabled,
                                wifiScanning = wifiScanning,
                                wifiLocalIp = wifiLocalIp,
                                wifiPeers = wifiPeers,
                                wifiStatusHint = wifiStatusHint,
                                selectedFilter = nearbyFilter,
                                searchQuery = nearbySearchQuery,
                                permissions = permissions,
                                onSelectFilter = { viewModel.setNearbyFilter(it) },
                                onSearchQueryChange = { viewModel.setNearbySearchQuery(it) },
                                onStartScan = { viewModel.scanAllNearby() },
                                onStopScan = { viewModel.stopScanNearby() },
                                onRefreshPaired = { viewModel.refreshPairedPeers() },
                                onEnableBluetooth = {
                                    runCatching {
                                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    }
                                },
                                onOpenManualWifi = { showManualWifi = true },
                                onRequestBluetoothPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.bluetoothPermissions())
                                },
                                onRequestWifiPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.wifiDirectPermissions())
                                },
                                onRequestAudioPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.audioPermissions())
                                },
                                onCallPeer = { viewModel.callPeer(it) },
                                onAddressCopied = {
                                    scope.launch { snackbarHostState.showSnackbar(addressCopiedText) }
                                }
                            )

                            AppTab.SIM_CALL -> SimDialerScreen(
                                simState = simState,
                                dialedNumber = dialedNumber,
                                hasSimPermission = permissions.sim,
                                onRequestSimPermission = {
                                    multiPermLauncher.launch(PermissionsHelper.simPermissions())
                                },
                                onSelectSim = { viewModel.selectSimSlot(it) },
                                onAppendDigit = { viewModel.appendDialDigit(it) },
                                onBackspace = { viewModel.backspaceDialDigit() },
                                onClearNumber = { viewModel.clearDialNumber() },
                                onCall = { viewModel.placeSimCall() },
                                onAcceptIncoming = { viewModel.acceptIncomingSimCall() },
                                onEndSimCall = { viewModel.endSimCall() },
                                onOpenSimBridge = { viewModel.openSimBridge() },
                                onOpenCallForwarding = { viewModel.openCallForwarding() }
                            )

                            AppTab.HISTORY -> HistoryScreen(
                                callLogs = callLogs,
                                selectedFilter = historyFilter,
                                onSelectFilter = { viewModel.setHistoryFilter(it) },
                                onCallAgain = { viewModel.callFromHistory(it) },
                                onDeleteLog = { viewModel.deleteCallLog(it) },
                                onClearAll = { viewModel.clearAllCallLogs() }
                            )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Active / Incoming Call Overlay (Mesh + SIM)
        ActiveCallOverlay(
            callState = activeCall,
            isMinimized = isCallScreenMinimized,
            onAccept = { viewModel.acceptActiveCall() },
            onReject = { viewModel.rejectActiveCall() },
            onEndCall = { viewModel.endActiveCall() },
            onToggleMute = { viewModel.toggleMute() },
            onToggleSpeaker = { viewModel.toggleSpeaker() },
            onMinimize = { viewModel.minimizeCallScreen() },
            onDismissEnded = { viewModel.dismissEndedCall() },
            showRetry = audioSettings.autoReconnectEnabled &&
                activeCall.channel != CallChannel.SIM &&
                lastMeshPeer != null,
            onRetryCall = { viewModel.retryLastMeshCall() }
        )
    }
}

@Composable
private fun RailNavItems(
    selectedTab: AppTab,
    discoveredCount: Int,
    onSelect: (AppTab) -> Unit
) {
    val items = listOf(
        Triple(AppTab.CONNECT, stringResource(R.string.nav_connect), Icons.Rounded.WifiTethering to Icons.Outlined.WifiTethering),
        Triple(AppTab.NEARBY, stringResource(R.string.nav_nearby), Icons.Rounded.Radar to Icons.Outlined.Radar),
        Triple(AppTab.SIM_CALL, stringResource(R.string.nav_sim_call), Icons.Rounded.SimCard to Icons.Outlined.SimCard),
        Triple(AppTab.HISTORY, stringResource(R.string.nav_history), Icons.Rounded.History to Icons.Outlined.History)
    )

    items.forEach { (tab, label, icons) ->
        val selected = tab == selectedTab
        NavigationRailItem(
            selected = selected,
            onClick = { onSelect(tab) },
            icon = {
                if (tab == AppTab.NEARBY && discoveredCount > 0) {
                    BadgedBox(badge = { Badge { Text(discoveredCount.toString()) } }) {
                        Icon(
                            imageVector = if (selected) icons.first else icons.second,
                            contentDescription = label
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = label
                    )
                }
            },
            label = { Text(label, maxLines = 1) },
            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
        )
    }
}
