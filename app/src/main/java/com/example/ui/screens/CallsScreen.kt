package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.connectivity.PermissionHelper
import com.example.data.local.CallLogEntity
import com.example.domain.model.CallDirection
import com.example.domain.model.CallStatus
import com.example.domain.model.NearbyPeer
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    callLogs: List<CallLogEntity>,
    connectedPeers: List<NearbyPeer>,
    onStartCall: (peerId: String, peerName: String) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    var missedOnly by rememberSaveable { mutableStateOf(false) }
    var pendingCallTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingCallTarget
        pendingCallTarget = null
        if (granted && target != null) {
            onStartCall(target.first, target.second)
        }
    }

    val displayedLogs = remember(callLogs, missedOnly) {
        if (missedOnly) callLogs.filter { it.callStatus == CallStatus.MISSED } else callLogs
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Voice Calls", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    if (callLogs.isNotEmpty()) {
                        IconButton(onClick = onClearHistory, modifier = Modifier.testTag("calls_clear_button")) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear call history")
                        }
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
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            "Real-time voice calls stream PCM audio over an active direct Wi-Fi Direct or Bluetooth link. Calls are not supported across disconnected relay devices.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (connectedPeers.isNotEmpty()) {
                item {
                    Text(
                        "READY FOR DIRECT VOICE CALL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(connectedPeers.filter { it.offChatId != null }, key = { it.offChatId!! }) { peer ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatar(name = peer.displayName, isOnline = true, size = 38.dp)
                                    Column {
                                        Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(peer.transport.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = {
                                        val id = peer.offChatId ?: return@IconButton
                                        if (PermissionHelper.hasAudioPermission(context)) {
                                            onStartCall(id, peer.displayName)
                                        } else {
                                            pendingCallTarget = id to peer.displayName
                                        }
                                    }) {
                                        Icon(Icons.Filled.Call, contentDescription = "Call ${peer.displayName}", tint = StatusOnline)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !missedOnly,
                        onClick = { missedOnly = false },
                        label = { Text("All Calls") }
                    )
                    FilterChip(
                        selected = missedOnly,
                        onClick = { missedOnly = true },
                        label = { Text("Missed") }
                    )
                }
            }

            if (displayedLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No call history yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Connect directly to a peer on the Nearby tab to place an encrypted P2P voice call.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayedLogs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatar(name = log.peerName, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.peerName, style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val dirIcon = when {
                                        log.callStatus == CallStatus.MISSED -> Icons.AutoMirrored.Filled.CallMissed
                                        log.direction == CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                    }
                                    val dirColor = if (log.callStatus == CallStatus.MISSED) StatusError else StatusOnline
                                    Icon(dirIcon, contentDescription = null, tint = dirColor, modifier = Modifier.size(14.dp))
                                    Text(
                                        "${log.callStatus.name.lowercase()} • ${log.durationSeconds}s • ${formatTimestamp(log.timestamp)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = {
                                if (PermissionHelper.hasAudioPermission(context)) {
                                    onStartCall(log.peerId, log.peerName)
                                } else {
                                    pendingCallTarget = log.peerId to log.peerName
                                }
                            }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call back ${log.peerName}")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (pendingCallTarget != null) {
        PermissionRationaleDialog(
            title = "Microphone Access for Voice Calls",
            explanation = "OffChat needs microphone permission to capture and stream live audio over your direct P2P connection.",
            onConfirm = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onDismiss = { pendingCallTarget = null }
        )
    }
}
