package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectivity.PermissionHelper
import com.example.data.local.RelayPacketEntity
import com.example.domain.model.DiscoveryConnectionState
import com.example.domain.model.NearbyPeer
import com.example.domain.model.TransportType
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.UserAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    bluetoothEnabled: Boolean,
    wifiDirectEnabled: Boolean,
    isScanning: Boolean,
    discoveredPeers: List<NearbyPeer>,
    connectedPeers: List<NearbyPeer>,
    incomingRequests: List<NearbyPeer>,
    relayPackets: List<RelayPacketEntity>,
    connectionLogs: List<String>,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectPeer: (NearbyPeer) -> Unit,
    onAcceptRequest: (NearbyPeer) -> Unit,
    onRejectRequest: (NearbyPeer) -> Unit,
    onDisconnectPeer: (String) -> Unit,
    onOpenChatWithPeer: (String) -> Unit
) {
    val context = LocalContext.current
    var hasPermissions by remember { mutableStateOf(PermissionHelper.hasAllNearbyPermissions(context)) }
    var showRationale by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        hasPermissions = PermissionHelper.hasAllNearbyPermissions(context)
        if (hasPermissions) {
            onStartScan()
        }
    }

    val outboundCount = remember(relayPackets) { relayPackets.count { it.isLocalOutbound } }
    val transitCount = remember(relayPackets) { relayPackets.count { !it.isLocalOutbound } }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Nearby Devices", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(
                        onClick = {
                            if (isScanning) {
                                onStopScan()
                            } else if (hasPermissions) {
                                onStartScan()
                            } else {
                                showRationale = true
                            }
                        },
                        modifier = Modifier.testTag("nearby_refresh_button")
                    ) {
                        Icon(
                            imageVector = if (isScanning) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = if (isScanning) "Stop scan" else "Refresh nearby devices"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = {},
                                label = { Text(if (bluetoothEnabled) "Bluetooth ON" else "Bluetooth OFF") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Bluetooth,
                                        contentDescription = null,
                                        tint = if (bluetoothEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text(if (wifiDirectEnabled) "Wi-Fi Direct ON" else "Wi-Fi Direct OFF") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = if (wifiDirectEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }

                        if (isScanning) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                "Scanning real Bluetooth & Wi-Fi Direct radios (auto-stops to save battery)...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                "Range note: Bluetooth and Wi-Fi Direct operate within physical local proximity. Long-distance delivery requires physical OffChat relay hops.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = {
                                if (isScanning) {
                                    onStopScan()
                                } else if (hasPermissions) {
                                    onStartScan()
                                } else {
                                    showRationale = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("nearby_scan_button")
                        ) {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isScanning) "Stop Discovery" else "Discover Nearby OffChat Devices")
                        }
                    }
                }
            }

            if (incomingRequests.isNotEmpty()) {
                item {
                    Text("INCOMING CONNECTION REQUESTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                items(incomingRequests, key = { "req_${it.deviceAddress}" }) { peer ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatar(name = peer.displayName, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(peer.offChatId ?: peer.deviceAddress, style = MaterialTheme.typography.labelSmall)
                            }
                            Button(onClick = { onAcceptRequest(peer) }) { Text("Accept") }
                            TextButton(onClick = { onRejectRequest(peer) }) { Text("Reject") }
                        }
                    }
                }
            }

            if (connectedPeers.isNotEmpty()) {
                item {
                    Text("CONNECTED PEERS (${connectedPeers.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(connectedPeers, key = { "conn_${it.offChatId ?: it.deviceAddress}" }) { peer ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatar(name = peer.displayName, isOnline = true, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${peer.transport.name.replace('_', ' ')} • ${peer.offChatId ?: peer.deviceAddress}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (peer.offChatId != null) {
                                IconButton(onClick = { onOpenChatWithPeer(peer.offChatId) }) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open chat")
                                }
                            }
                            OutlinedButton(onClick = { onDisconnectPeer(peer.offChatId ?: peer.deviceAddress) }) {
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }

            item {
                Text("AVAILABLE DEVICES (${discoveredPeers.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (discoveredPeers.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_nearby_1796376252780),
                                contentDescription = "No nearby devices discovered",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )
                            Text("No nearby devices detected", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Only real Bluetooth and Wi-Fi Direct devices in range appear here. Tap Discover to scan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(discoveredPeers, key = { "${it.transport.name}_${it.deviceAddress}" }) { peer ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (peer.transport == TransportType.WIFI_DIRECT) Icons.Filled.Wifi else Icons.Filled.Bluetooth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.SignalCellularAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text(
                                        "${peer.qualityLabel} • ${peer.transport.name.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { onConnectPeer(peer) },
                                enabled = peer.connectionState != DiscoveryConnectionState.CONNECTING
                            ) {
                                Text(
                                    when (peer.connectionState) {
                                        DiscoveryConnectionState.CONNECTING -> "Linking..."
                                        DiscoveryConnectionState.CONNECTED -> "Linked"
                                        else -> "Connect"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Store-and-Forward Relay Queue", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "Queued outbound: $outboundCount • Encrypted transit packets carried: $transitCount",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (connectionLogs.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            connectionLogs.take(5).forEach { log ->
                                Text(
                                    "• $log",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Bluetooth & Nearby Wi-Fi Access",
            explanation = "OffChat requires Bluetooth and Nearby Wi-Fi permissions solely to discover nearby OffChat phones and establish direct encrypted peer-to-peer links. No location tracking or internet upload occurs.",
            onConfirm = {
                showRationale = false
                val reqs = (PermissionHelper.requiredNearbyPermissions() + PermissionHelper.requiredNotificationPermission()).distinct()
                permissionLauncher.launch(reqs.toTypedArray())
            },
            onDismiss = { showRationale = false }
        )
    }
}
