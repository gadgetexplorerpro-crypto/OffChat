package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.domain.model.NearbyPeer
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.OffChatLogoMark
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimestamp

private enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
    ARCHIVED("Archived")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    conversations: List<ConversationEntity>,
    contacts: List<ContactEntity>,
    connectedPeers: List<NearbyPeer>,
    searchResults: List<MessageEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartChatWithContact: (String) -> Unit,
    onCreateGroup: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenNearby: () -> Unit,
    onPinConversation: (String, Boolean) -> Unit,
    onArchiveConversation: (String, Boolean) -> Unit,
    onMuteConversation: (String, Boolean) -> Unit,
    onDeleteConversation: (String) -> Unit
) {
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var activeFilter by rememberSaveable { mutableStateOf(ChatFilter.ALL) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<ConversationEntity?>(null) }

    val connectedIds = remember(connectedPeers) { connectedPeers.mapNotNull { it.offChatId }.toSet() }

    val filteredConversations = remember(conversations, activeFilter, searchQuery) {
        conversations.filter { conv ->
            val matchesFilter = when (activeFilter) {
                ChatFilter.ALL -> !conv.isArchived
                ChatFilter.UNREAD -> !conv.isArchived && conv.unreadCount > 0
                ChatFilter.GROUPS -> !conv.isArchived && conv.isGroup
                ChatFilter.ARCHIVED -> conv.isArchived
            }
            val matchesSearch = searchQuery.isBlank() ||
                conv.title.contains(searchQuery, ignoreCase = true) ||
                conv.lastMessagePreview.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val archivedCount = remember(conversations) { conversations.count { it.isArchived } }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OffChatLogoMark(size = 28.dp)
                        Column {
                            Text("OffChat", style = MaterialTheme.typography.titleLarge)
                            val peerText = if (connectedIds.isEmpty()) {
                                "Offline • No peers linked"
                            } else {
                                "${connectedIds.size} peer${if (connectedIds.size > 1) "s" else ""} linked"
                            }
                            Text(
                                text = peerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (connectedIds.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) onSearchQueryChange("")
                        },
                        modifier = Modifier.testTag("chats_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search chats and messages"
                        )
                    }
                    IconButton(
                        onClick = onOpenQrScanner,
                        modifier = Modifier.testTag("chats_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan QR code")
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("chats_more_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("New Group") },
                                leadingIcon = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onCreateGroup()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (activeFilter == ChatFilter.ARCHIVED) "Active Chats" else "Archived ($archivedCount)") },
                                leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    activeFilter = if (activeFilter == ChatFilter.ARCHIVED) ChatFilter.ALL else ChatFilter.ARCHIVED
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("OffChat Plus") },
                                leadingIcon = { Icon(Icons.Filled.WorkspacePremium, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenSubscription()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("chats_new_fab")
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = "Start new conversation")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search contacts or message text...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("chats_search_input")
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ChatFilter.entries) { filter ->
                    val label = if (filter == ChatFilter.ARCHIVED && archivedCount > 0) {
                        "Archived ($archivedCount)"
                    } else {
                        filter.label
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(label) },
                        modifier = Modifier.testTag("chat_filter_${filter.name.lowercase()}")
                    )
                }
            }

            if (filteredConversations.isEmpty() && searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_nearby_1796376252780),
                            contentDescription = "No conversations yet",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(180.dp)
                                .clip(RoundedCornerShape(24.dp))
                        )
                        Text(
                            text = if (activeFilter == ChatFilter.ARCHIVED) "No archived conversations" else "No offline chats yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Pair a contact via QR code or discover nearby OffChat devices to begin encrypted messaging.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(onClick = onOpenQrScanner, modifier = Modifier.testTag("empty_scan_qr_button")) {
                                Text("Scan QR")
                            }
                            TextButton(onClick = onOpenNearby, modifier = Modifier.testTag("empty_nearby_button")) {
                                Text("Find Nearby")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filteredConversations, key = { it.id }) { conv ->
                        val isOnline = conv.peerId != null && conv.peerId in connectedIds
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        onArchiveConversation(conv.id, !conv.isArchived)
                                        false
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        onMuteConversation(conv.id, !conv.isMuted)
                                        false
                                    }
                                    SwipeToDismissBoxValue.Settled -> false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                val bgColor = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(bgColor)
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                        Arrangement.Start
                                    } else {
                                        Arrangement.End
                                    }
                                ) {
                                    if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                        Icon(
                                            if (conv.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                            contentDescription = "Archive"
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (conv.isArchived) "Unarchive" else "Archive")
                                    } else {
                                        Text(if (conv.isMuted) "Unmute" else "Mute")
                                        Spacer(Modifier.width(8.dp))
                                        Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute")
                                    }
                                }
                            }
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { onOpenConversation(conv.id) },
                                        onLongClick = { actionTarget = conv }
                                    )
                                    .testTag("conversation_row_${conv.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    UserAvatar(
                                        name = conv.title,
                                        avatarUri = conv.avatarUri,
                                        isOnline = isOnline,
                                        isGroup = conv.isGroup,
                                        size = 52.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = conv.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (conv.isPinned) {
                                                Icon(
                                                    Icons.Filled.PushPin,
                                                    contentDescription = "Pinned",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            if (conv.isMuted) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeOff,
                                                    contentDescription = "Muted",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = formatTimestamp(conv.lastMessageTimestamp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (conv.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Spacer(Modifier.height(4.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (conv.draftText.isNotBlank()) {
                                                Text(
                                                    text = "Draft: ${conv.draftText}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.error,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                if (conv.lastMessageOutgoing && conv.lastMessageStatus != null) {
                                                    MessageStatusIcon(status = conv.lastMessageStatus)
                                                    Spacer(Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = conv.lastMessagePreview.ifBlank { "Tap to send an encrypted message" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (conv.unreadCount > 0) {
                                                Spacer(Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = conv.unreadCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 82.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }

                    if (searchQuery.isNotBlank() && searchResults.isNotEmpty()) {
                        item {
                            Text(
                                text = "MATCHING MESSAGES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(searchResults, key = { "msg_${it.id}" }) { msg ->
                            ListItem(
                                headlineContent = { Text(msg.textContent, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(formatTimestamp(msg.timestamp)) },
                                modifier = Modifier.combinedClickable(onClick = { onOpenConversation(msg.conversationId) })
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    "New Conversation",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Create Group Chat") },
                    supportingContent = { Text("Multi-peer encrypted offline group") },
                    leadingContent = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
                    modifier = Modifier
                        .combinedClickable {
                            showNewChatSheet = false
                            onCreateGroup()
                        }
                        .testTag("sheet_create_group")
                )
                ListItem(
                    headlineContent = { Text("Pair Contact via QR") },
                    supportingContent = { Text("Verify identity keys offline") },
                    leadingContent = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                    modifier = Modifier
                        .combinedClickable {
                            showNewChatSheet = false
                            onOpenQrScanner()
                        }
                        .testTag("sheet_scan_qr")
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                val approved = contacts.filter { it.isApproved && !it.isBlocked }
                if (approved.isEmpty()) {
                    Text(
                        "No contacts paired yet. Scan a QR code or connect on Nearby.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                } else {
                    approved.forEach { contact ->
                        ListItem(
                            headlineContent = { Text(contact.effectiveName) },
                            supportingContent = { Text(contact.offChatId) },
                            leadingContent = {
                                UserAvatar(
                                    name = contact.effectiveName,
                                    avatarUri = contact.avatarUri,
                                    isOnline = contact.offChatId in connectedIds,
                                    size = 40.dp
                                )
                            },
                            modifier = Modifier.combinedClickable {
                                showNewChatSheet = false
                                onStartChatWithContact(contact.offChatId)
                            }
                        )
                    }
                }
            }
        }
    }

    actionTarget?.let { conv ->
        ModalBottomSheet(onDismissRequest = { actionTarget = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    conv.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text(if (conv.isPinned) "Unpin chat" else "Pin chat") },
                    leadingContent = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    modifier = Modifier.combinedClickable {
                        onPinConversation(conv.id, !conv.isPinned)
                        actionTarget = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (conv.isArchived) "Unarchive chat" else "Archive chat") },
                    leadingContent = { Icon(Icons.Filled.Archive, contentDescription = null) },
                    modifier = Modifier.combinedClickable {
                        onArchiveConversation(conv.id, !conv.isArchived)
                        actionTarget = null
                    }
                )
                ListItem(
                    headlineContent = { Text(if (conv.isMuted) "Unmute notifications" else "Mute notifications") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null) },
                    modifier = Modifier.combinedClickable {
                        onMuteConversation(conv.id, !conv.isMuted)
                        actionTarget = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                    leadingContent = {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.combinedClickable {
                        deleteConfirmTarget = conv
                        actionTarget = null
                    }
                )
            }
        }
    }

    deleteConfirmTarget?.let { conv ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete conversation?") },
            text = { Text("This deletes all local messages with ${conv.title} from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteConversation(conv.id)
                    deleteConfirmTarget = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}
