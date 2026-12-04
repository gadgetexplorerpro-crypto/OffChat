package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ContactEntity
import com.example.data.local.GroupEntity
import com.example.data.local.GroupMemberEntity
import com.example.domain.model.GroupRole
import com.example.ui.components.UserAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    contacts: List<ContactEntity>,
    onBack: () -> Unit,
    onCreateGroup: (
        name: String,
        description: String,
        memberIds: List<String>,
        onlyAdminsCanEdit: Boolean,
        onlyAdminsCanMessage: Boolean
    ) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var onlyAdminsEdit by remember { mutableStateOf(true) }
    var onlyAdminsMessage by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Create Offline Group") }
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
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_group_name_input")
                )
            }
            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Only admins can edit info", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = onlyAdminsEdit, onCheckedChange = { onlyAdminsEdit = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Only admins can send messages", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = onlyAdminsMessage, onCheckedChange = { onlyAdminsMessage = it })
                        }
                    }
                }
            }
            item {
                Text("SELECT MEMBERS (${selectedIds.size})", style = MaterialTheme.typography.labelSmall)
            }
            items(contacts.filter { it.isApproved && !it.isBlocked }, key = { it.offChatId }) { contact ->
                val checked = contact.offChatId in selectedIds
                ListItem(
                    headlineContent = { Text(contact.effectiveName) },
                    supportingContent = { Text(contact.offChatId) },
                    leadingContent = { UserAvatar(name = contact.effectiveName, size = 40.dp) },
                    trailingContent = {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (it) selectedIds.add(contact.offChatId) else selectedIds.remove(contact.offChatId)
                            }
                        )
                    },
                    modifier = Modifier.clickable {
                        if (checked) selectedIds.remove(contact.offChatId) else selectedIds.add(contact.offChatId)
                    }
                )
            }
            item {
                Button(
                    onClick = {
                        onCreateGroup(groupName, description, selectedIds.toList(), onlyAdminsEdit, onlyAdminsMessage)
                    },
                    enabled = groupName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_group_submit_button")
                ) {
                    Text("Create Encrypted Group")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    myOffChatId: String,
    group: GroupEntity?,
    members: List<GroupMemberEntity>,
    contacts: List<ContactEntity>,
    onBack: () -> Unit,
    onUpdateGroup: (name: String, desc: String, onlyAdminsEdit: Boolean, onlyAdminsMsg: Boolean, muted: Boolean) -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleAdmin: (String, Boolean) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit
) {
    val g = group ?: return
    val contactsById = remember(contacts) { contacts.associateBy { it.offChatId } }
    val amAdmin = members.any { it.contactId == myOffChatId && it.role == GroupRole.ADMIN }
    var name by remember(g.name) { mutableStateOf(g.name) }
    var desc by remember(g.description) { mutableStateOf(g.description) }
    var onlyAdminsEdit by remember(g.onlyAdminsCanEdit) { mutableStateOf(g.onlyAdminsCanEdit) }
    var onlyAdminsMsg by remember(g.onlyAdminsCanMessage) { mutableStateOf(g.onlyAdminsCanMessage) }
    var muted by remember(g.isMuted) { mutableStateOf(g.isMuted) }
    var showAddMemberDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Group Info") },
                actions = {
                    if (amAdmin) {
                        IconButton(onClick = { showAddMemberDialog = true }) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = "Add member")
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserAvatar(name = g.name, isGroup = true, size = 72.dp)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = !g.onlyAdminsCanEdit || amAdmin,
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        enabled = !g.onlyAdminsCanEdit || amAdmin,
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Mute group notifications")
                            Switch(checked = muted, onCheckedChange = { muted = it })
                        }
                        if (amAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Only admins can edit info")
                                Switch(checked = onlyAdminsEdit, onCheckedChange = { onlyAdminsEdit = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Only admins can message")
                                Switch(checked = onlyAdminsMsg, onCheckedChange = { onlyAdminsMsg = it })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { onUpdateGroup(name, desc, onlyAdminsEdit, onlyAdminsMsg, muted) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Group Settings")
                        }
                    }
                }
            }

            item {
                Text("MEMBERS (${members.size})", style = MaterialTheme.typography.labelSmall)
            }
            items(members, key = { it.contactId }) { member ->
                val isMe = member.contactId == myOffChatId
                val label = if (isMe) "You" else contactsById[member.contactId]?.effectiveName ?: member.contactId
                ListItem(
                    headlineContent = { Text(label) },
                    supportingContent = { Text("${member.role.name} • ${member.contactId}") },
                    leadingContent = { UserAvatar(name = label, size = 40.dp) },
                    trailingContent = {
                        if (amAdmin && !isMe) {
                            Row {
                                IconButton(onClick = {
                                    onToggleAdmin(member.contactId, member.role != GroupRole.ADMIN)
                                }) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Toggle admin")
                                }
                                IconButton(onClick = { onRemoveMember(member.contactId) }) {
                                    Icon(Icons.Filled.PersonRemove, contentDescription = "Remove member")
                                }
                            }
                        }
                    }
                )
                HorizontalDivider()
            }

            item {
                OutlinedButton(
                    onClick = onLeaveGroup,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Leave Group")
                }
            }
            if (amAdmin) {
                item {
                    OutlinedButton(
                        onClick = onDeleteGroup,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.padding(4.dp))
                        Text("Delete Group", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        val existingIds = members.map { it.contactId }.toSet()
        val addable = contacts.filter { it.isApproved && !it.isBlocked && it.offChatId !in existingIds }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Member") },
            text = {
                Column {
                    if (addable.isEmpty()) {
                        Text("All paired contacts are already in this group.")
                    } else {
                        addable.forEach { contact ->
                            ListItem(
                                headlineContent = { Text(contact.effectiveName) },
                                modifier = Modifier.clickable {
                                    onAddMember(contact.offChatId)
                                    showAddMemberDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") }
            }
        )
    }
}
