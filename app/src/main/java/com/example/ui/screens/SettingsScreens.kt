package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ContactEntity
import com.example.data.local.RelayPacketEntity
import com.example.data.local.UserProfileEntity
import com.example.domain.model.LegalConfig
import com.example.domain.model.LegalDocumentType
import com.example.domain.model.NearbyPeer
import com.example.domain.model.SubscriptionStatusState
import com.example.domain.model.ThemeMode
import com.example.ui.components.UserAvatar
import com.example.ui.navigation.SettingsSection
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userProfile: UserProfileEntity?,
    myOffChatId: String,
    subscriptionState: SubscriptionStatusState,
    blockedCount: Int,
    connectedCount: Int,
    onOpenDetail: (SettingsSection) -> Unit,
    onOpenMyQr: () -> Unit,
    onOpenSubscription: () -> Unit
) {
    val entries: List<Triple<SettingsSection, ImageVector, String>> = listOf(
        Triple(SettingsSection.ACCOUNT, Icons.Filled.AccountCircle, "Display name, status & photo"),
        Triple(SettingsSection.PRIVACY, Icons.Filled.Lock, "Read receipts & online presence"),
        Triple(SettingsSection.SECURITY, Icons.Filled.Security, "Keystore protection & fingerprints"),
        Triple(SettingsSection.NOTIFICATIONS, Icons.Filled.Notifications, "Offline message alerts"),
        Triple(SettingsSection.CHAT_SETTINGS, Icons.Filled.Chat, "Enter to send, density & Wi-Fi Direct media"),
        Triple(SettingsSection.DATA_STORAGE, Icons.Filled.Storage, "Relay cache limits, TTL & hop count"),
        Triple(SettingsSection.THEME, Icons.Filled.DarkMode, "Light, dark or system theme"),
        Triple(SettingsSection.LANGUAGE, Icons.Filled.Language, "App language preferences"),
        Triple(SettingsSection.CONNECTED_DEVICES, Icons.Filled.Devices, "$connectedCount peer(s) currently linked"),
        Triple(SettingsSection.BLOCKED_CONTACTS, Icons.Filled.Block, "$blockedCount blocked user(s)"),
        Triple(SettingsSection.LEGAL_PRIVACY, Icons.Filled.Gavel, "GitHub Privacy, Terms, Delete Data & Account URLs"),
        Triple(SettingsSection.HELP_SUPPORT, Icons.AutoMirrored.Filled.Help, "How Bluetooth & relay mesh works"),
        Triple(SettingsSection.ABOUT, Icons.Filled.Info, "OffChat v1.0 • Architecture & Privacy")
    )

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenMyQr) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "My QR Code")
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDetail(SettingsSection.ACCOUNT) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        UserAvatar(
                            name = userProfile?.displayName ?: "OffChat User",
                            avatarUri = userProfile?.avatarUri,
                            isOnline = true,
                            size = 58.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(userProfile?.displayName ?: "OffChat User", style = MaterialTheme.typography.titleMedium)
                            Text(
                                userProfile?.statusMessage ?: "No Internet. Just Connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                myOffChatId,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onOpenMyQr) {
                            Icon(Icons.Filled.QrCode2, contentDescription = "Show QR")
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSubscription() }
                        .testTag("settings_subscription_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Subscription Management", style = MaterialTheme.typography.titleSmall)
                            val subLabel = when (subscriptionState) {
                                is SubscriptionStatusState.Active -> "OffChat Plus Active (${subscriptionState.productId})"
                                is SubscriptionStatusState.Pending -> "Payment Pending Confirmation"
                                is SubscriptionStatusState.GracePeriodOrHold -> "Action Required in Play Store"
                                else -> "Free Preview • Upgrade to OffChat Plus"
                            }
                            Text(subLabel, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null)
                    }
                }
            }

            items(entries, key = { it.first.name }) { (section, icon, subtitle) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDetail(section) }
                        .testTag("settings_item_${section.name.lowercase()}")
                ) {
                    ListItem(
                        headlineContent = { Text(section.title) },
                        supportingContent = { Text(subtitle) },
                        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = { Icon(Icons.Filled.ChevronRight, contentDescription = null) }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailScreen(
    section: SettingsSection,
    userProfile: UserProfileEntity?,
    myOffChatId: String,
    myFingerprint: String,
    isHardwareKeystoreBacked: Boolean,
    settings: AppSettings,
    connectedPeers: List<NearbyPeer>,
    blockedContacts: List<ContactEntity>,
    relayPackets: List<RelayPacketEntity>,
    onBack: () -> Unit,
    onUpdateProfile: (String, String, String?) -> Unit,
    onSetReadReceipts: (Boolean) -> Unit,
    onSetOnlinePresence: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetEnterToSend: (Boolean) -> Unit,
    onSetAutoDownloadWifiDirect: (Boolean) -> Unit,
    onSetCompactDensity: (Boolean) -> Unit,
    onSetRelayForwarding: (Boolean) -> Unit,
    onSetRelayStorageMb: (Int) -> Unit,
    onSetRelayMaxHops: (Int) -> Unit,
    onSetRelayTtlHours: (Int) -> Unit,
    onSetBatterySaverScan: (Boolean) -> Unit,
    onClearRelayCache: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (String) -> Unit,
    onDisconnectPeer: (String) -> Unit,
    onUnblockContact: (String) -> Unit,
    onRotateKeys: () -> Unit,
    onOpenLegalDoc: (LegalDocumentType) -> Unit = {},
    onSaveGithubPagesBaseUrl: (String) -> Unit = {},
    onDeleteAllAppData: () -> Unit = {},
    onDeleteAccountAndIdentity: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showConfirmDeleteData by remember { mutableStateOf(false) }
    var showConfirmDeleteAccount by remember { mutableStateOf(false) }
    val hasLiveGithubUrl = LegalConfig.isConfigured(settings.githubPagesBaseUrl)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(section.title) }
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
            when (section) {
                SettingsSection.ACCOUNT -> {
                    item {
                        var name by remember(userProfile) { mutableStateOf(userProfile?.displayName ?: "") }
                        var status by remember(userProfile) { mutableStateOf(userProfile?.statusMessage ?: "") }
                        var avatarUri by remember(userProfile) { mutableStateOf(userProfile?.avatarUri) }
                        val picker = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.PickVisualMedia()
                        ) { uri: Uri? ->
                            if (uri != null) avatarUri = uri.toString()
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                UserAvatar(name = name.ifBlank { "OC" }, avatarUri = avatarUri, size = 64.dp)
                                OutlinedButton(onClick = {
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) {
                                    Text("Change Photo")
                                }
                            }
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = status,
                                onValueChange = { status = it },
                                label = { Text("Personal Status") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("OffChat ID: $myOffChatId", style = MaterialTheme.typography.labelSmall)
                            Button(
                                onClick = { onUpdateProfile(name, status, avatarUri) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Profile")
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            Text("Data & Account Deletion", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "In-App System URIs:\n${LegalConfig.DEEP_LINK_DELETE_DATA}\n${LegalConfig.DEEP_LINK_DELETE_ACCOUNT}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            OutlinedButton(
                                onClick = { showConfirmDeleteData = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_delete_data_button")
                            ) {
                                Text("Delete All App Data (Keep Identity)", color = MaterialTheme.colorScheme.error)
                            }

                            Button(
                                onClick = { showConfirmDeleteAccount = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_delete_identity_button")
                            ) {
                                Text("Delete Account & Cryptographic Identity")
                            }

                            OutlinedButton(
                                onClick = { openAndroidAppStorageSettings(context, onShowMessage) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_open_system_settings_button")
                            ) {
                                Text("Open Android System App Storage Settings")
                            }
                        }
                    }
                }

                SettingsSection.PRIVACY -> {
                    item {
                        ToggleRow("Send Read Receipts", "Confirm when you read incoming messages", settings.readReceiptsEnabled, onSetReadReceipts)
                        HorizontalDivider()
                        ToggleRow("Broadcast Presence", "Share online status with directly connected peers", settings.onlinePresenceEnabled, onSetOnlinePresence)
                    }
                }

                SettingsSection.SECURITY -> {
                    item {
                        var confirmRotate by remember { mutableStateOf(false) }
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Hardware Keystore Protection", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isHardwareKeystoreBacked) {
                                        "Private EC secp256r1 identity key is wrapped using AndroidKeyStore AES-256-GCM."
                                    } else {
                                        "Protected by local key wrapping."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text("Your Key Fingerprint:", style = MaterialTheme.typography.labelMedium)
                                Text(myFingerprint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(onClick = { confirmRotate = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Rotate Identity Keys", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (confirmRotate) {
                            AlertDialog(
                                onDismissRequest = { confirmRotate = false },
                                title = { Text("Rotate Cryptographic Keys?") },
                                text = { Text("Rotating generates a brand-new OffChat ID and keypair. Existing contacts will need to re-verify your new QR code.") },
                                confirmButton = {
                                    Button(onClick = {
                                        onRotateKeys()
                                        confirmRotate = false
                                    }) { Text("Rotate") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { confirmRotate = false }) { Text("Cancel") }
                                }
                            )
                        }
                    }
                }

                SettingsSection.NOTIFICATIONS -> {
                    item {
                        ToggleRow("Message Notifications", "Show local notifications when encrypted offline packets arrive", settings.notificationsEnabled, onSetNotifications)
                    }
                }

                SettingsSection.CHAT_SETTINGS -> {
                    item {
                        ToggleRow("Enter Key Sends Message", "Submit text when pressing keyboard enter", settings.enterToSend, onSetEnterToSend)
                        HorizontalDivider()
                        ToggleRow("Auto-Download Media over Wi-Fi Direct", "Receive attachments automatically on high-speed P2P links", settings.autoDownloadWifiDirectMedia, onSetAutoDownloadWifiDirect)
                        HorizontalDivider()
                        ToggleRow("Compact Chat Density", "Fit more message bubbles on screen", settings.compactMessageDensity, onSetCompactDensity)
                    }
                }

                SettingsSection.DATA_STORAGE -> {
                    item {
                        val totalKb = relayPackets.sumOf { it.payloadSizeBytes } / 1024
                        ToggleRow(
                            "Participate in Store-and-Forward Relay",
                            "Securely store and forward opaque encrypted packets for nearby peers",
                            settings.relayForwardingEnabled,
                            onSetRelayForwarding
                        )
                        HorizontalDivider()
                        ToggleRow(
                            "Battery-Optimized Scanning",
                            "Auto-stop Bluetooth & Wi-Fi Direct scans after 18 seconds",
                            settings.batterySaverScanning,
                            onSetBatterySaverScan
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Relay Cache Limit: ${settings.relayMaxStorageMb} MB (Currently using $totalKb KB)", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.relayMaxStorageMb.toFloat(),
                            onValueChange = { onSetRelayStorageMb(it.roundToInt()) },
                            valueRange = 16f..512f
                        )
                        Text("Max Relay Hops: ${settings.relayMaxHops}", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.relayMaxHops.toFloat(),
                            onValueChange = { onSetRelayMaxHops(it.roundToInt()) },
                            valueRange = 1f..10f,
                            steps = 8
                        )
                        Text("Packet Expiration TTL: ${settings.relayTtlHours} hours", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.relayTtlHours.toFloat(),
                            onValueChange = { onSetRelayTtlHours(it.roundToInt()) },
                            valueRange = 6f..168f
                        )
                        OutlinedButton(onClick = onClearRelayCache, modifier = Modifier.fillMaxWidth()) {
                            Text("Clear Transit Relay Cache")
                        }
                    }
                }

                SettingsSection.THEME -> {
                    items(ThemeMode.entries) { mode ->
                        ListItem(
                            headlineContent = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            leadingContent = {
                                RadioButton(selected = settings.themeMode == mode, onClick = { onSetThemeMode(mode) })
                            },
                            modifier = Modifier.clickable { onSetThemeMode(mode) }
                        )
                    }
                }

                SettingsSection.LANGUAGE -> {
                    val langs = listOf(
                        "en" to "English",
                        "es" to "Español",
                        "fr" to "Français",
                        "de" to "Deutsch",
                        "ar" to "العربية"
                    )
                    items(langs) { (code, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            leadingContent = {
                                RadioButton(selected = settings.languageCode == code, onClick = { onSetLanguage(code) })
                            },
                            modifier = Modifier.clickable { onSetLanguage(code) }
                        )
                    }
                }

                SettingsSection.CONNECTED_DEVICES -> {
                    if (connectedPeers.isEmpty()) {
                        item { Text("No active Bluetooth or Wi-Fi Direct sessions right now.") }
                    } else {
                        items(connectedPeers, key = { it.deviceAddress }) { peer ->
                            ListItem(
                                headlineContent = { Text(peer.displayName) },
                                supportingContent = { Text("${peer.transport.name} • ${peer.offChatId ?: peer.deviceAddress}") },
                                trailingContent = {
                                    TextButton(onClick = { onDisconnectPeer(peer.offChatId ?: peer.deviceAddress) }) {
                                        Text("Disconnect")
                                    }
                                }
                            )
                        }
                    }
                }

                SettingsSection.BLOCKED_CONTACTS -> {
                    if (blockedContacts.isEmpty()) {
                        item { Text("No blocked contacts.") }
                    } else {
                        items(blockedContacts, key = { it.offChatId }) { contact ->
                            ListItem(
                                headlineContent = { Text(contact.effectiveName) },
                                supportingContent = { Text(contact.offChatId) },
                                trailingContent = {
                                    TextButton(onClick = { onUnblockContact(contact.offChatId) }) {
                                        Text("Unblock")
                                    }
                                }
                            )
                        }
                    }
                }

                SettingsSection.LEGAL_PRIVACY -> {
                    item {
                        var baseUrlInput by remember(settings.githubPagesBaseUrl) {
                            mutableStateOf(settings.githubPagesBaseUrl)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Built-In Legal & Data Deletion Pages", style = MaterialTheme.typography.titleMedium)

                            LegalDocumentType.entries.forEach { docType ->
                                val resolvedUrl = docType.resolveGithubUrl(settings.githubPagesBaseUrl)
                                LegalLinkCard(
                                    title = docType.title,
                                    systemUri = docType.deepLinkUri,
                                    githubUrl = resolvedUrl,
                                    canOpenGithubUrl = hasLiveGithubUrl,
                                    onOpenInApp = { onOpenLegalDoc(docType) },
                                    onOpenBrowser = { openExternalUrl(context, resolvedUrl, onShowMessage) },
                                    onCopyUrl = {
                                        copyToClipboard(context, "${docType.title} URL", resolvedUrl)
                                        onShowMessage("Copied ${docType.title} URL")
                                    }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            Text("Configure GitHub Repository or Pages URL", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Paste either your GitHub repository URL (https://github.com/username/repo) or your GitHub Pages URL (https://username.github.io/repo) after pushing this project to GitHub. GitHub Actions (.github/workflows/pages.yml) is included to deploy Pages automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = baseUrlInput,
                                onValueChange = { baseUrlInput = it },
                                label = { Text("GitHub Repo or Pages URL") },
                                placeholder = { Text("https://github.com/username/offchat") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSaveGithubPagesBaseUrl(baseUrlInput) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save GitHub URL")
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            OutlinedButton(
                                onClick = { showConfirmDeleteData = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete All App Data Now (Keep Identity)", color = MaterialTheme.colorScheme.error)
                            }

                            Button(
                                onClick = { showConfirmDeleteAccount = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete Account & Cryptographic Identity")
                            }

                            OutlinedButton(
                                onClick = { openAndroidAppStorageSettings(context, onShowMessage) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Android System App Storage Settings")
                            }
                        }
                    }
                }

                SettingsSection.HELP_SUPPORT -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("How OffChat Works Offline", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "• Direct Connections: Bluetooth Classic RFCOMM and Wi-Fi Direct connect nearby phones without mobile data, routers, or cloud servers.\n" +
                                "• Physical Range: Bluetooth and Wi-Fi Direct work within physical local radio range. Long-distance delivery requires intermediate OffChat phones to carry encrypted packets.\n" +
                                "• Honest Delivery Indicators: Messages show Queued -> Waiting for relay -> Forwarded -> Delivered (only after the recipient device sends a signed receipt).\n" +
                                "• Voice Calls: Real-time audio requires an active direct peer-to-peer connection.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                SettingsSection.ABOUT -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("OffChat – Offline Messaging", style = MaterialTheme.typography.titleLarge)
                            Text("Tagline: No Internet. Just Connect.", color = MaterialTheme.colorScheme.primary)
                            Text("Package: com.morphlabsai.offchat • Version: 1.0")
                            Text(
                                "Zero cloud dependencies, zero Firebase, zero tracking servers. All conversations, keys, and relay packets stay on-device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            Text("Privacy Policy URI: ${LegalConfig.DEEP_LINK_PRIVACY}", style = MaterialTheme.typography.labelSmall)
                            Text("Terms of Service URI: ${LegalConfig.DEEP_LINK_TERMS}", style = MaterialTheme.typography.labelSmall)
                            Text("Delete Data URI: ${LegalConfig.DEEP_LINK_DELETE_DATA}", style = MaterialTheme.typography.labelSmall)
                            Text("Delete Account URI: ${LegalConfig.DEEP_LINK_DELETE_ACCOUNT}", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpenLegalDoc(LegalDocumentType.PRIVACY_POLICY) }) {
                                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Privacy Policy")
                                }
                                OutlinedButton(onClick = { onOpenLegalDoc(LegalDocumentType.TERMS_OF_SERVICE) }) {
                                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Terms")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDeleteData) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteData = false },
            title = { Text("Delete All App Data?") },
            text = {
                Text("This permanently deletes all messages, conversations, groups, media attachments, voice notes, call history, and cached relay packets while keeping your OffChat ID ($myOffChatId).")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDeleteData = false
                        onDeleteAllAppData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteData = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showConfirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteAccount = false },
            title = { Text("Delete Account & Cryptographic Identity?") },
            text = {
                Text("This permanently destroys your OffChat ID ($myOffChatId), rotates and erases your private cryptographic keys, deletes your profile, contacts, messages, media, and settings, and returns you to the initial login screen.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDeleteAccount = false
                        onDeleteAccountAndIdentity()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteAccount = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LegalLinkCard(
    title: String,
    systemUri: String,
    githubUrl: String,
    canOpenGithubUrl: Boolean,
    onOpenInApp: () -> Unit,
    onOpenBrowser: () -> Unit,
    onCopyUrl: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text("In-App URI: $systemUri", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text("GitHub URL: $githubUrl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenInApp, modifier = Modifier.weight(1f)) {
                    Text("Open Page")
                }
                if (canOpenGithubUrl) {
                    OutlinedButton(onClick = onOpenBrowser, modifier = Modifier.weight(1f)) {
                        Text("Live URL")
                    }
                }
                TextButton(onClick = onCopyUrl) {
                    Text("Copy")
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
