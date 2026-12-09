package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.model.LegalConfig
import com.example.domain.model.LegalDocumentType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalDocumentScreen(
    docType: LegalDocumentType,
    myOffChatId: String,
    isAuthenticated: Boolean,
    githubPagesBaseUrl: String,
    onSaveGithubPagesBaseUrl: (String) -> Unit,
    onBack: () -> Unit,
    onSwitchDoc: (LegalDocumentType) -> Unit,
    onDeleteAllAppData: () -> Unit,
    onDeleteAccountAndIdentity: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showConfirmDeleteData by remember { mutableStateOf(false) }
    var showConfirmDeleteAccount by remember { mutableStateOf(false) }
    var baseUrlInput by remember(githubPagesBaseUrl) { mutableStateOf(githubPagesBaseUrl) }

    val liveGithubUrl = docType.resolveGithubUrl(githubPagesBaseUrl)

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
            // Single clean tab bar for the 4 legal & deletion pages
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

            // Single canonical GitHub Pages URL header for THIS document only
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
                                    text = docType.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = liveGithubUrl ?: "Viewing built-in offline page (configure GitHub repo below for live web URL)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (liveGithubUrl != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (liveGithubUrl != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { openExternalUrl(context, liveGithubUrl, onShowMessage) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("legal_open_url_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Open GitHub Page")
                                }
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "${docType.title} URL", liveGithubUrl)
                                        onShowMessage("Copied ${docType.title} URL")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("legal_copy_url_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Copy URL")
                                }
                            }
                        }
                    }
                }
            }

            // Built-in offline HTML view (always renders with zero 404)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.allowFileAccess = true
                                settings.allowContentAccess = false
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return true
                                        val urlStr = uri.toString()
                                        val matchedDoc = LegalDocumentType.entries.firstOrNull {
                                            urlStr == it.bundledAssetUrl || urlStr.endsWith("/${it.fileName}")
                                        }
                                        if (matchedDoc != null) {
                                            onSwitchDoc(matchedDoc)
                                            return true
                                        }
                                        if (uri.scheme == "https" || uri.scheme == "mailto") {
                                            openExternalUrl(ctx, urlStr, onShowMessage)
                                        }
                                        return true
                                    }
                                }
                                loadUrl(docType.bundledAssetUrl)
                            }
                        },
                        update = { webView ->
                            if (webView.url != docType.bundledAssetUrl) {
                                webView.loadUrl(docType.bundledAssetUrl)
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }

            // Actionable controls for Delete Data and Delete Account pages
            when (docType) {
                LegalDocumentType.DELETE_DATA -> {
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
                                Text(
                                    "Deletes all messages, conversations, groups, media files, voice notes, call history, and transit relay cache while keeping your OffChat ID ($myOffChatId).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                                Text(
                                    "Permanently destroys your OffChat ID ($myOffChatId), EC P-256 private keys, profile, contacts, messages, media, and settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

                LegalDocumentType.PRIVACY_POLICY, LegalDocumentType.TERMS_OF_SERVICE -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Support Contact", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "For privacy or terms inquiries, contact ${LegalConfig.SUPPORT_EMAIL}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Single GitHub repository / Pages URL setting card (no duplicate URL list)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Link Your GitHub Pages URL", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Push this project to a Public GitHub repo, enable GitHub Pages from /docs (or GitHub Actions), then enter your repo URL below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = { baseUrlInput = it },
                            label = { Text("GitHub Repo or Pages URL") },
                            placeholder = { Text("https://github.com/your-username/offchat") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_github_url_input")
                        )
                        Button(
                            onClick = { onSaveGithubPagesBaseUrl(baseUrlInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_save_github_url_button")
                        ) {
                            Text("Save GitHub URL")
                        }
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
