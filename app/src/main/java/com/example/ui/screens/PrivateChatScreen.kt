package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.connectivity.PermissionHelper
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.domain.model.MessageType
import com.example.domain.model.NearbyPeer
import com.example.domain.model.TransportType
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.IncomingBubbleDark
import com.example.ui.theme.IncomingBubbleLight
import com.example.ui.theme.OutgoingBubbleDark
import com.example.ui.theme.OutgoingBubbleLight
import kotlinx.serialization.json.Json

private val QUICK_EMOJIS = listOf(
    "👍", "❤️", "😂", "🔥", "👏", "🔒", "🎉", "🙏",
    "😎", "🤔", "✅", "📡", "🔋", "⚡", "🛡️", "👋"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PrivateChatScreen(
    conversation: ConversationEntity?,
    messages: List<MessageEntity>,
    contacts: List<ContactEntity>,
    allConversations: List<ConversationEntity>,
    connectedPeers: List<NearbyPeer>,
    isRecordingVoice: Boolean,
    playingVoiceMessageId: String?,
    onBack: () -> Unit,
    onMarkRead: () -> Unit,
    onSendText: (String, MessageEntity?) -> Unit,
    onSendMedia: (MessageType, Uri) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoice: (Boolean) -> Unit,
    onToggleVoicePlay: (String, String) -> Unit,
    onEditMessage: (MessageEntity, String) -> Unit,
    onDeleteMessage: (MessageEntity, Boolean) -> Unit,
    onToggleReaction: (MessageEntity, String) -> Unit,
    onForwardMessage: (MessageEntity, String) -> Unit,
    onUpdateDraft: (String) -> Unit,
    onStartCall: (String, String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var draftText by rememberSaveable(conversation?.id) { mutableStateOf(conversation?.draftText ?: "") }
    var replyTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var editingTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var forwardTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMicRationale by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val peerConnected = remember(connectedPeers, conversation) {
        connectedPeers.firstOrNull { it.offChatId == conversation?.peerId }
    }
    val contactsById = remember(contacts) { contacts.associateBy { it.offChatId } }

    LaunchedEffect(conversation?.id) {
        onMarkRead()
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    DisposableEffect(conversation?.id) {
        onDispose {
            onUpdateDraft(draftText)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSendMedia(MessageType.IMAGE, uri)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSendMedia(MessageType.VIDEO, uri)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSendMedia(MessageType.DOCUMENT, uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceRecord() else onShowMessage("Microphone permission denied")
    }

    val displayedMessages = remember(messages, searchQuery) {
        if (searchQuery.isBlank()) messages
        else messages.filter { it.textContent.contains(searchQuery, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.clickable {
                            if (conversation?.isGroup == true && conversation.groupId != null) {
                                onOpenGroupInfo(conversation.groupId)
                            }
                        }
                    ) {
                        UserAvatar(
                            name = conversation?.title ?: "Chat",
                            avatarUri = conversation?.avatarUri,
                            isOnline = peerConnected != null,
                            isGroup = conversation?.isGroup == true,
                            size = 40.dp
                        )
                        Column {
                            Text(
                                text = conversation?.title ?: "Encrypted Chat",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subText = when {
                                conversation?.isGroup == true -> "Offline Group • Tap for info"
                                peerConnected != null -> when (peerConnected.transport) {
                                    TransportType.WIFI_DIRECT -> "Connected via Wi-Fi Direct"
                                    TransportType.BLUETOOTH_RFCOMM, TransportType.BLUETOOTH_LE -> "Connected via Bluetooth"
                                    TransportType.NONE -> "Connected"
                                }
                                else -> "Offline • Store-and-forward relay"
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (peerConnected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search in conversation")
                    }
                    if (conversation?.isGroup == false && conversation.peerId != null) {
                        IconButton(
                            onClick = { onStartCall(conversation.peerId, conversation.title) },
                            modifier = Modifier.testTag("chat_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Voice call")
                        }
                    } else if (conversation?.isGroup == true && conversation.groupId != null) {
                        IconButton(onClick = { onOpenGroupInfo(conversation.groupId) }) {
                            Icon(Icons.Filled.Info, contentDescription = "Group info")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (editingTarget != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingTarget != null) "Editing message" else "Replying",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = (editingTarget ?: replyTarget)?.textContent.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            replyTarget = null
                            editingTarget = null
                            draftText = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiPicker) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QUICK_EMOJIS.forEach { emoji ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable { draftText += emoji }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(emoji, style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                            }
                        }
                    }
                }

                if (isRecordingVoice) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Recording voice message...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onStopAndSendVoice(true) }) {
                                Text("Discard")
                            }
                            IconButton(
                                onClick = { onStopAndSendVoice(false) },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    Icons.Filled.Stop,
                                    contentDescription = "Send voice message",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { showEmojiPicker = !showEmojiPicker },
                            modifier = Modifier.testTag("chat_emoji_button")
                        ) {
                            Icon(Icons.Filled.EmojiEmotions, contentDescription = "Emoji picker")
                        }
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            placeholder = { Text("Encrypted offline message...") },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )
                        IconButton(
                            onClick = { showAttachmentSheet = true },
                            modifier = Modifier.testTag("chat_attach_button")
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Attach media or file")
                        }
                        if (draftText.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val editing = editingTarget
                                    if (editing != null) {
                                        onEditMessage(editing, draftText)
                                        editingTarget = null
                                    } else {
                                        onSendText(draftText, replyTarget)
                                        replyTarget = null
                                    }
                                    draftText = ""
                                    showEmojiPicker = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("chat_send_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (PermissionHelper.hasAudioPermission(context)) {
                                        onStartVoiceRecord()
                                    } else {
                                        showMicRationale = true
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .testTag("chat_mic_button")
                            ) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = "Record voice message",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search messages in chat...") },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (displayedMessages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Messages are end-to-end encrypted locally and queued for direct Bluetooth, Wi-Fi Direct, or store-and-forward relay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(displayedMessages, key = { it.id }) { msg ->
                        val senderName = contactsById[msg.senderId]?.effectiveName ?: msg.senderId
                        MessageBubbleRow(
                            message = msg,
                            showSenderName = conversation?.isGroup == true && !msg.isOutgoing,
                            senderName = senderName,
                            isPlayingVoice = playingVoiceMessageId == msg.id,
                            onToggleVoice = {
                                msg.mediaUri?.let { uri -> onToggleVoicePlay(msg.id, uri) }
                            },
                            onLongPress = { selectedMessage = msg }
                        )
                    }
                }
            }
        }
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Send Offline Attachment",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Photo") },
                    supportingContent = { Text("Select via Android Photo Picker") },
                    leadingContent = { Icon(Icons.Filled.Image, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                ListItem(
                    headlineContent = { Text("Video") },
                    supportingContent = { Text("Select via Android Photo Picker") },
                    leadingContent = { Icon(Icons.Filled.VideoFile, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
                ListItem(
                    headlineContent = { Text("Document or File") },
                    supportingContent = { Text("Select any file safely via system picker") },
                    leadingContent = { Icon(Icons.Filled.Description, contentDescription = null) },
                    modifier = Modifier.clickable {
                        showAttachmentSheet = false
                        docPicker.launch(arrayOf("*/*"))
                    }
                )
            }
        }
    }

    selectedMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("👍", "❤️", "😂", "🔥", "👏", "🔒").forEach { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(44.dp)
                                .clickable {
                                    onToggleReaction(msg, emoji)
                                    selectedMessage = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
                ListItem(
                    headlineContent = { Text("Reply") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    modifier = Modifier.clickable {
                        replyTarget = msg
                        selectedMessage = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Copy") },
                    leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("OffChat Message", msg.textContent))
                        onShowMessage("Copied to clipboard")
                        selectedMessage = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Forward") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null) },
                    modifier = Modifier.clickable {
                        forwardTarget = msg
                        selectedMessage = null
                    }
                )
                if (msg.isOutgoing && !msg.isDeleted && msg.type == MessageType.TEXT) {
                    ListItem(
                        headlineContent = { Text("Edit") },
                        leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        modifier = Modifier.clickable {
                            editingTarget = msg
                            draftText = msg.textContent
                            selectedMessage = null
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text("Delete for me", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        onDeleteMessage(msg, false)
                        selectedMessage = null
                    }
                )
                if (msg.isOutgoing && !msg.isDeleted) {
                    ListItem(
                        headlineContent = { Text("Request delete for everyone", color = MaterialTheme.colorScheme.error) },
                        leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable {
                            onDeleteMessage(msg, true)
                            selectedMessage = null
                        }
                    )
                }
            }
        }
    }

    forwardTarget?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            title = { Text("Forward to chat") },
            text = {
                Column {
                    val others = allConversations.filter { it.id != conversation?.id }
                    if (others.isEmpty()) {
                        Text("No other conversations available.")
                    } else {
                        others.forEach { target ->
                            ListItem(
                                headlineContent = { Text(target.title) },
                                modifier = Modifier.clickable {
                                    onForwardMessage(msg, target.id)
                                    forwardTarget = null
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = "Microphone Permission",
            explanation = "OffChat needs microphone access only to record encrypted voice messages and stream real-time P2P voice calls.",
            onConfirm = {
                showMicRationale = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubbleRow(
    message: MessageEntity,
    showSenderName: Boolean,
    senderName: String,
    isPlayingVoice: Boolean,
    onToggleVoice: () -> Unit,
    onLongPress: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val bubbleColor = when {
        message.isOutgoing && dark -> OutgoingBubbleDark
        message.isOutgoing && !dark -> OutgoingBubbleLight
        !message.isOutgoing && dark -> IncomingBubbleDark
        else -> IncomingBubbleLight
    }

    val reactions = remember(message.reactionsJson) {
        runCatching {
            Json.decodeFromString<Map<String, List<String>>>(message.reactionsJson)
        }.getOrDefault(emptyMap())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isOutgoing) 18.dp else 4.dp,
                bottomEnd = if (message.isOutgoing) 4.dp else 18.dp
            ),
            tonalElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showSenderName) {
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!message.replyPreview.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = message.replyPreview,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                when {
                    message.isDeleted -> {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    message.type == MessageType.IMAGE && !message.mediaUri.isNullOrBlank() -> {
                        AsyncImage(
                            model = message.mediaUri,
                            contentDescription = "Photo attachment",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (message.textContent.isNotBlank()) {
                            Text(message.textContent, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    message.type == MessageType.VOICE -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = onToggleVoice, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play voice message"
                                )
                            }
                            Text(
                                text = "Voice • ${(message.voiceDurationMs / 1000).coerceAtLeast(1)}s",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    message.type == MessageType.DOCUMENT || message.type == MessageType.VIDEO -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (message.type == MessageType.VIDEO) Icons.Filled.VideoFile else Icons.Filled.Description,
                                contentDescription = null
                            )
                            Text(
                                text = message.mediaName ?: message.textContent,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        Text(text = message.textContent, style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isEdited) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatTimestamp(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.isOutgoing) {
                        MessageStatusIcon(
                            status = message.status,
                            hopCount = message.hopCount,
                            showLabel = false
                        )
                    }
                }
            }
        }

        if (reactions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                reactions.forEach { (emoji, users) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "$emoji ${users.size}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
