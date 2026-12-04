package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.LegalConfig
import com.example.domain.model.LegalDocumentType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalDocumentScreen(
    docType: LegalDocumentType,
    myOffChatId: String,
    isAuthenticated: Boolean,
    onBack: () -> Unit,
    onSwitchDoc: (LegalDocumentType) -> Unit,
    onDeleteAllAppData: () -> Unit,
    onDeleteAccountAndIdentity: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showConfirmDeleteData by remember { mutableStateOf(false) }
    var showConfirmDeleteAccount by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("legal_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(docType.title) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // GitHub Pages Official URL Banner
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when (docType) {
                                    LegalDocumentType.PRIVACY_POLICY -> Icons.Filled.PrivacyTip
                                    LegalDocumentType.TERMS_OF_SERVICE -> Icons.Filled.Gavel
                                    LegalDocumentType.DELETE_DATA -> Icons.Filled.DeleteSweep
                                    LegalDocumentType.DELETE_ACCOUNT -> Icons.Filled.DeleteForever
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Official GitHub Pages URL",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = docType.githubUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(context, docType.title, docType.githubUrl)
                                    onShowMessage("Copied URL: ${docType.githubUrl}")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("legal_copy_url_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Copy URL")
                            }

                            Button(
                                onClick = {
                                    openExternalUrl(context, docType.githubUrl, onShowMessage)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("legal_open_url_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Open GitHub URL")
                            }
                        }
                    }
                }
            }

            // Quick switcher chips for all 4 legal/deletion pages
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LegalTabButton(
                        label = "Privacy",
                        selected = docType == LegalDocumentType.PRIVACY_POLICY,
                        onClick = { onSwitchDoc(LegalDocumentType.PRIVACY_POLICY) },
                        modifier = Modifier.weight(1f).testTag("legal_tab_privacy")
                    )
                    LegalTabButton(
                        label = "Terms",
                        selected = docType == LegalDocumentType.TERMS_OF_SERVICE,
                        onClick = { onSwitchDoc(LegalDocumentType.TERMS_OF_SERVICE) },
                        modifier = Modifier.weight(1f).testTag("legal_tab_terms")
                    )
                    LegalTabButton(
                        label = "Delete Data",
                        selected = docType == LegalDocumentType.DELETE_DATA,
                        onClick = { onSwitchDoc(LegalDocumentType.DELETE_DATA) },
                        modifier = Modifier.weight(1f).testTag("legal_tab_delete_data")
                    )
                    LegalTabButton(
                        label = "Delete Account",
                        selected = docType == LegalDocumentType.DELETE_ACCOUNT,
                        onClick = { onSwitchDoc(LegalDocumentType.DELETE_ACCOUNT) },
                        modifier = Modifier.weight(1f).testTag("legal_tab_delete_account")
                    )
                }
            }

            when (docType) {
                LegalDocumentType.PRIVACY_POLICY -> {
                    item {
                        LegalSectionCard(
                            title = "1. Offline-First & Zero-Server Architecture",
                            body = "OffChat (package: com.morphlabsai.offchat) is a peer-to-peer offline messaging and voice communication application. OffChat does not use cloud messaging servers, central user databases, or third-party analytics trackers. All messages, contacts, voice notes, attachments, call history, and cryptographic keys remain strictly on your Android device."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "2. Local Cryptographic Identity & Data Stored on Device",
                            body = "• Local Cryptographic Identity: An elliptic-curve (EC P-256 / secp256r1) keypair and derived OffChat ID (OC-XXXX-XXXX-XXXX) wrapped by Android Keystore AES-256-GCM hardware encryption.\n" +
                                "• Profile Data: Your chosen display name, status message, and optional profile photo URI stored locally in Room SQLite.\n" +
                                "• Messages & Store-and-Forward Relay: Direct and group messages are end-to-end encrypted using ECDH + HKDF-SHA256 + AES-256-GCM. Intermediate relay devices only carry opaque encrypted packets until TTL expiration or delivery confirmation."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "3. Device Permissions & Google Play Billing",
                            body = "• Bluetooth & Wi-Fi Direct: Used strictly to discover nearby OffChat peers and exchange encrypted packets or direct P2P voice audio.\n" +
                                "• Camera: Used solely on-device to scan QR contact pairing codes.\n" +
                                "• Microphone: Used only when recording a voice message or during an active direct P2P voice call.\n" +
                                "• Google Play Billing: Used to verify optional OffChat Plus subscriptions (offchat_monthly and offchat_yearly) via Google Play."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "4. Data Deletion, Account Deletion & Contact",
                            body = "• Delete Data URL: ${LegalConfig.DELETE_DATA_URL}\n" +
                                "• Delete Account URL: ${LegalConfig.DELETE_ACCOUNT_URL}\n" +
                                "• Support Email: ${LegalConfig.SUPPORT_EMAIL}"
                        )
                    }
                }

                LegalDocumentType.TERMS_OF_SERVICE -> {
                    item {
                        LegalSectionCard(
                            title = "1. Acceptance of Terms",
                            body = "By creating a local identity or using OffChat (com.morphlabsai.offchat), you agree to these Terms of Service and the OffChat Privacy Policy (${LegalConfig.PRIVACY_POLICY_URL})."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "2. Physical Radio Range & Store-and-Forward Relay Disclaimer",
                            body = "OffChat communicates directly between Android devices using Bluetooth and Wi-Fi Direct without internet servers. Physical radio range depends on device hardware and obstacles. Long-distance delivery requires intermediate OffChat devices to physically carry and forward encrypted packets. OffChat never guarantees message delivery if no physical relay path exists and must not be relied upon for emergency 911/112 calls."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "3. User Responsibility & Verification",
                            body = "Because your cryptographic identity lives exclusively on your device, you are responsible for protecting device access and verifying contact safety fingerprints via QR code. You agree not to transmit unlawful content, malware, or unsolicited broadcasts over local peer-to-peer links."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "4. OffChat Plus Subscriptions",
                            body = "Optional OffChat Plus subscriptions (offchat_monthly and offchat_yearly) are billed and managed through Google Play Store. You can manage or cancel your subscription at any time in Google Play Subscriptions."
                        )
                    }
                }

                LegalDocumentType.DELETE_DATA -> {
                    item {
                        LegalSectionCard(
                            title = "Delete App Data Portal & System URL",
                            body = "Official Delete Data URL: ${LegalConfig.DELETE_DATA_URL}\n\n" +
                                "OffChat stores all messages, media files, call logs, and store-and-forward relay cache locally on your device. You can wipe all stored messaging data while keeping your OffChat ID ($myOffChatId) and contacts."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "What Gets Deleted vs. Retained",
                            body = "• Permanently Deleted Immediately: All private and group messages, conversations, voice notes, media attachments, call history logs, and cached transit relay packets.\n" +
                                "• Retained: Your local OffChat ID ($myOffChatId), Android Keystore cryptographic keypair, and paired contacts."
                        )
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Immediate In-App & System Data Deletion", style = MaterialTheme.typography.titleSmall)
                                Button(
                                    onClick = { showConfirmDeleteData = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("execute_delete_data_button")
                                ) {
                                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Delete All App Data Now (Keep Identity)")
                                }

                                OutlinedButton(
                                    onClick = { openAndroidAppStorageSettings(context, onShowMessage) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_system_app_settings_button")
                                ) {
                                    Icon(Icons.Filled.SettingsApplications, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Open Android System App Storage Settings")
                                }
                            }
                        }
                    }
                }

                LegalDocumentType.DELETE_ACCOUNT -> {
                    item {
                        LegalSectionCard(
                            title = "Delete Account & Cryptographic Identity Portal",
                            body = "Official Delete Account URL: ${LegalConfig.DELETE_ACCOUNT_URL}\n\n" +
                                "OffChat uses an on-device cryptographic identity ($myOffChatId) rather than a cloud account. Deleting your account permanently erases your local profile, rotates and destroys your Android Keystore EC P-256 private key, deletes all contacts, conversations, messages, media files, and relay packets, and resets OffChat back to the initial setup screen."
                        )
                    }
                    item {
                        LegalSectionCard(
                            title = "Subscription Note",
                            body = "Deleting your local OffChat identity removes all data on this device with zero retention period. If you have an active Google Play subscription, manage or cancel it via Google Play Store Subscriptions (https://play.google.com/store/account/subscriptions?package=${context.packageName})."
                        )
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Permanent Account & Identity Erasure",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                if (isAuthenticated) {
                                    Button(
                                        onClick = { showConfirmDeleteAccount = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("execute_delete_account_button")
                                    ) {
                                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                                        Spacer(Modifier.size(8.dp))
                                        Text("Delete Account & Cryptographic Identity")
                                    }
                                }

                                OutlinedButton(
                                    onClick = { openAndroidAppStorageSettings(context, onShowMessage) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("open_system_account_settings_button")
                                ) {
                                    Icon(Icons.Filled.SettingsApplications, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Open Android System Settings (Clear Storage)")
                                }
                            }
                        }
                    }
                }
            }

            // Reference table of all 4 Play Console / GitHub URLs
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("All Official Policy & Deletion URLs", style = MaterialTheme.typography.titleSmall)
                        UrlReferenceRow("Privacy Policy URL", LegalConfig.PRIVACY_POLICY_URL, context, onShowMessage)
                        UrlReferenceRow("Terms of Service URL", LegalConfig.TERMS_OF_SERVICE_URL, context, onShowMessage)
                        UrlReferenceRow("Delete Data URL", LegalConfig.DELETE_DATA_URL, context, onShowMessage)
                        UrlReferenceRow("Delete Account URL", LegalConfig.DELETE_ACCOUNT_URL, context, onShowMessage)
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_data_dialog_button")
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
                Text("This permanently destroys your OffChat ID ($myOffChatId), rotates and erases your private cryptographic keys, deletes your profile, contacts, messages, media, and settings, and returns you to the initial login screen. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDeleteAccount = false
                        onDeleteAccountAndIdentity()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_dialog_button")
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
private fun LegalTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun LegalSectionCard(
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UrlReferenceRow(
    label: String,
    url: String,
    context: Context,
    onShowMessage: (String) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        IconButton(
            onClick = {
                copyToClipboard(context, label, url)
                onShowMessage("Copied $label")
            }
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = { openExternalUrl(context, url, onShowMessage) }
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open $label", modifier = Modifier.size(18.dp))
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun openExternalUrl(context: Context, url: String, onShowMessage: (String) -> Unit = {}) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onShowMessage("Unable to open browser on this device. URL: $url")
    }
}

fun openAndroidAppStorageSettings(context: Context, onShowMessage: (String) -> Unit = {}) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onShowMessage("Unable to open Android System App Settings")
    }
}
