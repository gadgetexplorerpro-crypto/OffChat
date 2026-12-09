package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ContactEntity
import com.example.domain.model.NearbyPeer
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    myOffChatId: String,
    contacts: List<ContactEntity>,
    connectedPeers: List<NearbyPeer>,
    computeFingerprint: (String) -> String,
    onOpenMyQr: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onAddManualContact: (String, String, String?, () -> Unit) -> Unit,
    onApproveContact: (String) -> Unit,
    onSetBlocked: (String, Boolean) -> Unit,
    onUpdateNickname: (String, String?) -> Unit,
    onVerifyFingerprint: (String, Boolean) -> Unit,
    onDeleteContact: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onStartCall: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddManualDialog by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<ContactEntity?>(null) }
    var nicknameTarget by remember { mutableStateOf<ContactEntity?>(null) }
    var fingerprintTarget by remember { mutableStateOf<ContactEntity?>(null) }

    val connectedIds = remember(connectedPeers) { connectedPeers.mapNotNull { it.offChatId }.toSet() }

    val filtered = remember(contacts, searchQuery) {
        contacts.filter {
            searchQuery.isBlank() ||
                it.effectiveName.contains(searchQuery, ignoreCase = true) ||
                it.offChatId.contains(searchQuery, ignoreCase = true)
        }
    }
    val pendingApproval = remember(filtered) { filtered.filter { !it.isApproved && !it.isBlocked } }
    val approved = remember(filtered) { filtered.filter { it.isApproved && !it.isBlocked } }
    val recentlyConnected = remember(approved) {
        approved.filter { it.lastConnectedAt != null }.sortedByDescending { it.lastConnectedAt }.take(5)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Contacts", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenMyQr, modifier = Modifier.testTag("contacts_my_qr_button")) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "My QR Code")
                    }
                    IconButton(onClick = onOpenQrScanner, modifier = Modifier.testTag("contacts_scan_qr_button")) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan Contact QR")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddManualDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("contacts_add_fab")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add Contact Manually")
            }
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Your OffChat Identity", style = MaterialTheme.typography.labelMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = myOffChatId,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("OffChat ID", myOffChatId))
                                onShowMessage("OffChat ID copied")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy OffChat ID")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenMyQr, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share QR")
                            }
                            Button(onClick = onOpenQrScanner, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan QR")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search contacts or OffChat ID...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_search_input")
                )
            }

            if (pendingApproval.isNotEmpty()) {
                item {
                    Text(
                        "PENDING APPROVAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                items(pendingApproval, key = { "pending_${it.offChatId}" }) { contact ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatar(name = contact.displayName, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(contact.offChatId, style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { onApproveContact(contact.offChatId) }) {
                                Text("Approve")
                            }
                            TextButton(onClick = { onSetBlocked(contact.offChatId, true) }) {
                                Text("Block", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (recentlyConnected.isNotEmpty()) {
                item {
                    Text(
                        "RECENTLY CONNECTED DEVICES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(recentlyConnected, key = { "recent_${it.offChatId}" }) { contact ->
                    ListItem(
                        headlineContent = { Text(contact.effectiveName) },
                        supportingContent = {
                            Text("${contact.lastSeenTransport.name.replace('_', ' ')} • ${formatTimestamp(contact.lastConnectedAt ?: 0L)}")
                        },
                        leadingContent = {
                            UserAvatar(
                                name = contact.effectiveName,
                                avatarUri = contact.avatarUri,
                                isOnline = contact.offChatId in connectedIds,
                                size = 40.dp
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { onOpenChat(contact.offChatId) }) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open chat")
                            }
                        },
                        modifier = Modifier.clickable { onOpenChat(contact.offChatId) }
                    )
                }
            }

            item {
                Text(
                    "PAIRED CONTACTS (${approved.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (approved.isEmpty()) {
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
                            Text("No paired contacts yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Scan a friend's OffChat QR code or enter their OffChat ID manually. No phone number or account required.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(approved, key = { it.offChatId }) { contact ->
                    val isOnline = contact.offChatId in connectedIds
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedContact = contact }
                            .testTag("contact_card_${contact.offChatId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatar(
                                name = contact.effectiveName,
                                avatarUri = contact.avatarUri,
                                isOnline = isOnline,
                                size = 48.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = contact.effectiveName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (contact.verifiedFingerprint) {
                                        Icon(
                                            Icons.Filled.VerifiedUser,
                                            contentDescription = "Verified keys",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = contact.offChatId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onOpenChat(contact.offChatId) }) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Message ${contact.effectiveName}")
                            }
                            IconButton(onClick = { onStartCall(contact.offChatId, contact.effectiveName) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call ${contact.effectiveName}")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddManualDialog) {
        var idInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        var pkInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddManualDialog = false },
            title = { Text("Add Contact Manually") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = idInput,
                        onValueChange = { idInput = it },
                        label = { Text("OffChat ID") },
                        placeholder = { Text("OC-XXXX-XXXX-XXXX") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_id_input")
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name / Nickname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_name_input")
                    )
                    OutlinedTextField(
                        value = pkInput,
                        onValueChange = { pkInput = it },
                        label = { Text("Public Key (optional until handshake)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualContact(idInput, nameInput, pkInput.takeIf { it.isNotBlank() }) {
                            showAddManualDialog = false
                        }
                    },
                    modifier = Modifier.testTag("manual_save_button")
                ) {
                    Text("Save Contact")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddManualDialog = false }) { Text("Cancel") }
            }
        )
    }

    selectedContact?.let { contact ->
        ModalBottomSheet(onDismissRequest = { selectedContact = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    contact.effectiveName,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Text(
                    contact.offChatId,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text("Send Encrypted Message") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                    modifier = Modifier.clickable {
                        selectedContact = null
                        onOpenChat(contact.offChatId)
                    }
                )
                ListItem(
                    headlineContent = { Text("Edit Nickname") },
                    leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    modifier = Modifier.clickable {
                        nicknameTarget = contact
                        selectedContact = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Verify Safety Fingerprint") },
                    leadingContent = { Icon(Icons.Filled.Fingerprint, contentDescription = null) },
                    modifier = Modifier.clickable {
                        fingerprintTarget = contact
                        selectedContact = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (contact.isBlocked) "Unblock Contact" else "Block Contact", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        onSetBlocked(contact.offChatId, !contact.isBlocked)
                        selectedContact = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Remove Contact", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        onDeleteContact(contact.offChatId)
                        selectedContact = null
                    }
                )
            }
        }
    }

    nicknameTarget?.let { contact ->
        var nick by remember { mutableStateOf(contact.nickname ?: contact.displayName) }
        AlertDialog(
            onDismissRequest = { nicknameTarget = null },
            title = { Text("Set Nickname") },
            text = {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    label = { Text("Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNickname(contact.offChatId, nick)
                    nicknameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { nicknameTarget = null }) { Text("Cancel") }
            }
        )
    }

    fingerprintTarget?.let { contact ->
        val fp = computeFingerprint(contact.publicKeyBase64)
        AlertDialog(
            onDismissRequest = { fingerprintTarget = null },
            title = { Text("Key Fingerprint Verification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Compare this EC P-256 key fingerprint in person with ${contact.effectiveName}:")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = fp,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onVerifyFingerprint(contact.offChatId, true)
                    fingerprintTarget = null
                }) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Verified")
                }
            },
            dismissButton = {
                TextButton(onClick = { fingerprintTarget = null }) { Text("Close") }
            }
        )
    }
}
