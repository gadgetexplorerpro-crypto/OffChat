package com.example.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.billing.BillingManager
import com.example.connectivity.P2pVoiceCallManager
import com.example.connectivity.PeerConnectionManager
import com.example.connectivity.PermissionHelper
import com.example.connectivity.RelayEngine
import com.example.data.local.CallLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GroupEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.MessageEntity
import com.example.data.local.OffChatDatabase
import com.example.data.local.RelayPacketEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserProfileEntity
import com.example.domain.model.DecryptedMessageContent
import com.example.domain.model.EditOrDeleteContent
import com.example.domain.model.GroupControlContent
import com.example.domain.model.GroupRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.MessageType
import com.example.domain.model.PacketType
import com.example.domain.model.PairingQrPayload
import com.example.domain.model.ReceiptContent
import com.example.domain.model.TransportType
import com.example.security.CryptoManager
import com.example.security.QrPairingCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class OffChatRepository(
    private val context: Context,
    val database: OffChatDatabase,
    val cryptoManager: CryptoManager,
    val preferencesRepository: UserPreferencesRepository,
    val billingManager: BillingManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val profileDao = database.userProfileDao()
    private val contactDao = database.contactDao()
    private val conversationDao = database.conversationDao()
    private val messageDao = database.messageDao()
    private val groupDao = database.groupDao()
    private val relayPacketDao = database.relayPacketDao()
    private val callLogDao = database.callLogDao()

    val voiceRecorderPlayer = VoiceRecorderPlayer(context)

    val connectionManager: PeerConnectionManager = PeerConnectionManager(
        context = context,
        cryptoManager = cryptoManager,
        getLocalIdentity = {
            val profile = profileDao.getProfileOnce()
            Triple(
                cryptoManager.getOffChatId(),
                profile?.displayName ?: "OffChat User",
                profile?.statusMessage ?: "Available offline"
            )
        }
    )

    val voiceCallManager: P2pVoiceCallManager = P2pVoiceCallManager(
        context = context,
        cryptoManager = cryptoManager,
        connectionManager = connectionManager,
        callLogDao = callLogDao,
        getDisplayName = {
            profileDao.getProfileOnce()?.displayName ?: "OffChat User"
        }
    )

    val relayEngine: RelayEngine = RelayEngine(
        mediaStorageDir = File(context.filesDir, "offchat_media"),
        cryptoManager = cryptoManager,
        connectionManager = connectionManager,
        userProfileDao = profileDao,
        contactDao = contactDao,
        conversationDao = conversationDao,
        messageDao = messageDao,
        groupDao = groupDao,
        relayPacketDao = relayPacketDao,
        preferencesRepository = preferencesRepository,
        onCallControlEnvelope = { fromPeerId, payload ->
            voiceCallManager.handleCallControlEnvelope(fromPeerId, payload)
        },
        onIncomingNotification = ::showIncomingMessageNotification
    )

    init {
        connectionManager.isContactBlockedCheck = { offChatId ->
            contactDao.getContactById(offChatId)?.isBlocked == true
        }
        connectionManager.isKnownContactCheck = { offChatId ->
            val contact = contactDao.getContactById(offChatId)
            contact != null && contact.isApproved && !contact.isBlocked
        }
        relayEngine.bind()
        voiceCallManager.bind()
        connectionManager.initialize()
        relayEngine.pruneExpiredNow()
    }

    val userProfileFlow: Flow<UserProfileEntity?> = profileDao.observeProfile()
    val contactsFlow: Flow<List<ContactEntity>> = contactDao.observeAllContacts()
    val approvedContactsFlow: Flow<List<ContactEntity>> = contactDao.observeApprovedContacts()
    val blockedContactsFlow: Flow<List<ContactEntity>> = contactDao.observeBlockedContacts()
    val conversationsFlow: Flow<List<ConversationEntity>> = conversationDao.observeAllConversations()
    val groupsFlow: Flow<List<GroupEntity>> = groupDao.observeAllGroups()
    val relayPacketsFlow: Flow<List<RelayPacketEntity>> = relayPacketDao.observeAllPackets()
    val callLogsFlow: Flow<List<CallLogEntity>> = callLogDao.observeAllCallLogs()

    fun observeConversation(id: String): Flow<ConversationEntity?> = conversationDao.observeConversation(id)
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> = messageDao.observeMessages(conversationId)
    fun observeGroup(groupId: String): Flow<GroupEntity?> = groupDao.observeGroup(groupId)
    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>> = groupDao.observeGroupMembers(groupId)
    fun searchMessages(query: String): Flow<List<MessageEntity>> = messageDao.searchAllMessages(query)

    suspend fun ensureLocalIdentity(
        displayName: String,
        statusMessage: String = "No Internet. Just Connect.",
        avatarUri: String? = null
    ) {
        val offChatId = cryptoManager.getOffChatId()
        val pk = cryptoManager.getPublicKeyBase64()
        val existing = profileDao.getProfileOnce()
        profileDao.upsertProfile(
            UserProfileEntity(
                offChatId = offChatId,
                displayName = displayName.trim().ifBlank { "OffChat User" },
                statusMessage = statusMessage.trim().ifBlank { "Available offline" },
                avatarUri = avatarUri ?: existing?.avatarUri,
                publicKeyBase64 = pk,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
        preferencesRepository.setOnboardingComplete(true)
    }

    suspend fun updateProfile(displayName: String, statusMessage: String, avatarUri: String?) {
        val existing = profileDao.getProfileOnce()
        val offChatId = cryptoManager.getOffChatId()
        val pk = cryptoManager.getPublicKeyBase64()
        profileDao.upsertProfile(
            UserProfileEntity(
                offChatId = offChatId,
                displayName = displayName.trim().ifBlank { existing?.displayName ?: "OffChat User" },
                statusMessage = statusMessage.trim(),
                avatarUri = avatarUri,
                publicKeyBase64 = pk,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun buildMyPairingQrUri(): String {
        val name = profileDao.getProfileOnce()?.displayName ?: "OffChat User"
        return QrPairingCodec.buildSignedPairingUri(cryptoManager, name)
    }

    fun parsePairingCode(rawCode: String): Result<PairingQrPayload> {
        return QrPairingCodec.parseAndVerifyPairingUri(rawCode, cryptoManager)
    }

    suspend fun addContactFromPairing(payload: PairingQrPayload, nickname: String? = null, approved: Boolean = true) {
        val myId = cryptoManager.getOffChatId()
        if (payload.offChatId == myId) return
        val existing = contactDao.getContactById(payload.offChatId)
        contactDao.upsertContact(
            ContactEntity(
                offChatId = payload.offChatId,
                displayName = payload.displayName,
                nickname = nickname ?: existing?.nickname,
                publicKeyBase64 = payload.publicKeyBase64,
                avatarUri = existing?.avatarUri,
                statusMessage = existing?.statusMessage ?: "Verified via QR",
                isApproved = approved,
                isBlocked = existing?.isBlocked ?: false,
                verifiedFingerprint = true,
                lastSeenTransport = existing?.lastSeenTransport ?: TransportType.NONE,
                lastConnectedAt = existing?.lastConnectedAt
            )
        )
    }

    suspend fun addManualContact(offChatId: String, displayName: String, publicKeyBase64: String?): Result<Unit> {
        val cleanId = offChatId.trim().uppercase()
        if (!cleanId.startsWith("OC-") || cleanId.length < 10) {
            return Result.failure(IllegalArgumentException("OffChat ID must look like OC-XXXX-XXXX-XXXX"))
        }
        if (cleanId == cryptoManager.getOffChatId()) {
            return Result.failure(IllegalArgumentException("You cannot add your own OffChat ID."))
        }
        val pk = publicKeyBase64?.trim().orEmpty()
        if (pk.isNotBlank() && cryptoManager.deriveOffChatId(pk) != cleanId) {
            return Result.failure(IllegalArgumentException("Public key does not match the entered OffChat ID."))
        }
        contactDao.upsertContact(
            ContactEntity(
                offChatId = cleanId,
                displayName = displayName.trim().ifBlank { cleanId },
                publicKeyBase64 = pk,
                isApproved = true,
                verifiedFingerprint = pk.isNotBlank()
            )
        )
        return Result.success(Unit)
    }

    suspend fun approveContact(id: String) = contactDao.setApproved(id, true)
    suspend fun setContactBlocked(id: String, blocked: Boolean) = contactDao.setBlocked(id, blocked)
    suspend fun updateContactNickname(id: String, nickname: String?) =
        contactDao.updateNickname(id, nickname?.trim()?.takeIf { it.isNotBlank() })
    suspend fun verifyContactFingerprint(id: String, verified: Boolean) =
        contactDao.setVerifiedFingerprint(id, verified)
    suspend fun deleteContact(id: String) = contactDao.deleteContact(id)

    suspend fun openOrCreatePrivateChat(contactId: String): String {
        val existing = conversationDao.getConversationById(contactId)
        if (existing != null) return existing.id
        val contact = contactDao.getContactById(contactId)
        val title = contact?.effectiveName ?: contactId
        conversationDao.upsertConversation(
            ConversationEntity(
                id = contactId,
                peerId = contactId,
                isGroup = false,
                title = title,
                avatarUri = contact?.avatarUri
            )
        )
        return contactId
    }

    suspend fun markConversationRead(conversationId: String) {
        conversationDao.clearUnread(conversationId)
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.readReceiptsEnabled) return
        val conv = conversationDao.getConversationById(conversationId) ?: return
        if (conv.isGroup || conv.peerId == null) return
        val contact = contactDao.getContactById(conv.peerId) ?: return
        if (contact.publicKeyBase64.isBlank()) return
        val myId = cryptoManager.getOffChatId()
        val messages = messageDao.observeMessages(conversationId).first()
        val latestIncoming = messages.lastOrNull { !it.isOutgoing && it.status != MessageStatus.READ }
        if (latestIncoming != null) {
            messageDao.updateStatusOnly(latestIncoming.id, MessageStatus.READ)
            val receipt = ReceiptContent(latestIncoming.id, myId, System.currentTimeMillis())
            relayEngine.sendEncryptedPacket(
                targetId = contact.offChatId,
                targetPublicKeyBase64 = contact.publicKeyBase64,
                messageId = UUID.randomUUID().toString(),
                packetType = PacketType.READ_RECEIPT,
                plaintextJson = json.encodeToString(receipt),
                isLocalOutbound = true
            )
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        type: MessageType,
        text: String,
        mediaUri: Uri? = null,
        mediaFile: File? = null,
        voiceDurationMs: Long = 0L,
        replyToMessage: MessageEntity? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conv = conversationDao.getConversationById(conversationId)
            ?: return@withContext Result.failure(IllegalStateException("Conversation not found"))
        val myId = cryptoManager.getOffChatId()
        val myName = profileDao.getProfileOnce()?.displayName ?: "OffChat User"
        val now = System.currentTimeMillis()
        val messageId = UUID.randomUUID().toString()

        var savedUri: String? = null
        var mediaName: String? = null
        var mediaMime: String? = null
        var mediaSize = 0L
        var mediaBase64: String? = null

        if (mediaFile != null && mediaFile.exists()) {
            val bytes = mediaFile.readBytes()
            savedUri = mediaFile.toURI().toString()
            mediaName = mediaFile.name
            mediaMime = "audio/mp4"
            mediaSize = bytes.size.toLong()
            if (bytes.size <= MAX_INLINE_MEDIA_BYTES) {
                mediaBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
        } else if (mediaUri != null) {
            val copied = copyUriToLocalMedia(mediaUri, messageId)
            if (copied != null) {
                savedUri = copied.first.toURI().toString()
                mediaName = copied.second
                mediaMime = copied.third
                val bytes = copied.first.readBytes()
                mediaSize = bytes.size.toLong()
                if (bytes.size <= MAX_INLINE_MEDIA_BYTES) {
                    mediaBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            }
        }

        val recipientLabel = conv.peerId ?: conv.groupId ?: conversationId
        val entity = MessageEntity(
            id = messageId,
            conversationId = conversationId,
            senderId = myId,
            recipientId = recipientLabel,
            groupId = conv.groupId,
            type = type,
            textContent = text,
            mediaUri = savedUri,
            mediaMimeType = mediaMime,
            mediaName = mediaName,
            mediaSizeBytes = mediaSize,
            voiceDurationMs = voiceDurationMs,
            replyToMessageId = replyToMessage?.id,
            replyPreview = replyToMessage?.textContent?.take(80),
            status = MessageStatus.QUEUED,
            timestamp = now,
            isOutgoing = true
        )
        messageDao.upsertMessage(entity)

        val preview = when (type) {
            MessageType.IMAGE -> "Photo"
            MessageType.VIDEO -> "Video"
            MessageType.VOICE -> "Voice message (${(voiceDurationMs / 1000).coerceAtLeast(1)}s)"
            MessageType.DOCUMENT -> mediaName ?: "Document"
            else -> text
        }
        conversationDao.upsertConversation(
            conv.copy(
                lastMessagePreview = preview,
                lastMessageTimestamp = now,
                lastMessageStatus = MessageStatus.QUEUED,
                lastMessageOutgoing = true,
                draftText = ""
            )
        )

        val content = DecryptedMessageContent(
            messageId = messageId,
            conversationId = conversationId,
            senderId = myId,
            senderName = myName,
            groupId = conv.groupId,
            groupName = if (conv.isGroup) conv.title else null,
            type = type,
            text = text,
            mediaName = mediaName,
            mediaMimeType = mediaMime,
            mediaBase64 = mediaBase64,
            mediaSizeBytes = mediaSize,
            voiceDurationMs = voiceDurationMs,
            replyToMessageId = replyToMessage?.id,
            replyPreview = replyToMessage?.textContent?.take(80),
            timestamp = now
        )
        val contentJson = json.encodeToString(content)

        if (!conv.isGroup && conv.peerId != null) {
            val contact = contactDao.getContactById(conv.peerId)
            if (contact != null && contact.publicKeyBase64.isNotBlank() && !contact.isBlocked) {
                relayEngine.sendEncryptedPacket(
                    targetId = contact.offChatId,
                    targetPublicKeyBase64 = contact.publicKeyBase64,
                    messageId = messageId,
                    packetType = PacketType.DIRECT_MESSAGE,
                    plaintextJson = contentJson
                )
            }
        } else if (conv.isGroup && conv.groupId != null) {
            val members = groupDao.getGroupMembersOnce(conv.groupId)
            members.filter { it.contactId != myId }.forEach { member ->
                val contact = contactDao.getContactById(member.contactId)
                if (contact != null && contact.publicKeyBase64.isNotBlank() && !contact.isBlocked) {
                    relayEngine.sendEncryptedPacket(
                        targetId = contact.offChatId,
                        targetPublicKeyBase64 = contact.publicKeyBase64,
                        messageId = messageId,
                        packetType = PacketType.GROUP_MESSAGE,
                        plaintextJson = contentJson
                    )
                }
            }
        }

        Result.success(Unit)
    }

    suspend fun editOwnMessage(message: MessageEntity, newText: String) {
        if (!message.isOutgoing || message.isDeleted) return
        val trimmed = newText.trim()
        if (trimmed.isBlank()) return
        messageDao.editMessageText(message.id, trimmed)
        val myId = cryptoManager.getOffChatId()
        val payload = json.encodeToString(
            EditOrDeleteContent(
                targetMessageId = message.id,
                newText = trimmed,
                senderId = myId,
                updatedAt = System.currentTimeMillis()
            )
        )
        dispatchControlToConversation(message.conversationId, PacketType.EDIT_MESSAGE, payload)
    }

    suspend fun deleteMessage(message: MessageEntity, forEveryone: Boolean) {
        if (forEveryone && message.isOutgoing) {
            messageDao.markDeleted(message.id)
            val myId = cryptoManager.getOffChatId()
            val payload = json.encodeToString(
                EditOrDeleteContent(
                    targetMessageId = message.id,
                    senderId = myId,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dispatchControlToConversation(message.conversationId, PacketType.DELETE_MESSAGE, payload)
        } else {
            messageDao.deleteMessageById(message.id)
        }
    }

    suspend fun toggleReaction(message: MessageEntity, emoji: String) {
        val myId = cryptoManager.getOffChatId()
        val map = runCatching {
            json.decodeFromString<Map<String, List<String>>>(message.reactionsJson).toMutableMap()
        }.getOrDefault(mutableMapOf())
        val list = map[emoji]?.toMutableList() ?: mutableListOf()
        if (myId in list) list.remove(myId) else list.add(myId)
        if (list.isEmpty()) map.remove(emoji) else map[emoji] = list
        messageDao.updateReactions(message.id, json.encodeToString(map))

        val payload = json.encodeToString(
            EditOrDeleteContent(
                targetMessageId = message.id,
                reactionEmoji = emoji,
                senderId = myId,
                updatedAt = System.currentTimeMillis()
            )
        )
        dispatchControlToConversation(message.conversationId, PacketType.REACTION_UPDATE, payload)
    }

    suspend fun forwardMessage(message: MessageEntity, targetConversationId: String) {
        sendMessage(
            conversationId = targetConversationId,
            type = message.type,
            text = message.textContent,
            mediaUri = message.mediaUri?.let { Uri.parse(it) },
            voiceDurationMs = message.voiceDurationMs
        )
    }

    suspend fun createGroup(
        name: String,
        description: String,
        memberIds: List<String>,
        onlyAdminsCanEdit: Boolean = true,
        onlyAdminsCanMessage: Boolean = false
    ): String {
        val myId = cryptoManager.getOffChatId()
        val groupId = "GRP-${UUID.randomUUID().toString().take(8).uppercase()}"
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "OffChat Group" }

        groupDao.upsertGroup(
            GroupEntity(
                id = groupId,
                name = cleanName,
                description = description.trim(),
                creatorId = myId,
                onlyAdminsCanEdit = onlyAdminsCanEdit,
                onlyAdminsCanMessage = onlyAdminsCanMessage,
                createdAt = now
            )
        )
        val allMembers = (listOf(myId) + memberIds).distinct()
        allMembers.forEach { id ->
            groupDao.upsertMember(
                GroupMemberEntity(
                    groupId = groupId,
                    contactId = id,
                    role = if (id == myId) GroupRole.ADMIN else GroupRole.MEMBER,
                    joinedAt = now
                )
            )
        }
        conversationDao.upsertConversation(
            ConversationEntity(
                id = groupId,
                groupId = groupId,
                isGroup = true,
                title = cleanName,
                lastMessagePreview = "Group created (${allMembers.size} members)",
                lastMessageTimestamp = now
            )
        )

        val ctrl = GroupControlContent(
            groupId = groupId,
            groupName = cleanName,
            action = "CREATE",
            actorId = myId,
            memberIds = allMembers,
            adminIds = listOf(myId),
            onlyAdminsCanEdit = onlyAdminsCanEdit,
            onlyAdminsCanMessage = onlyAdminsCanMessage,
            timestamp = now
        )
        broadcastGroupControl(groupId, ctrl)
        return groupId
    }

    suspend fun addGroupMember(groupId: String, contactId: String) {
        val group = groupDao.getGroupById(groupId) ?: return
        groupDao.upsertMember(GroupMemberEntity(groupId, contactId, GroupRole.MEMBER))
        val members = groupDao.getGroupMembersOnce(groupId)
        val ctrl = GroupControlContent(
            groupId = groupId,
            groupName = group.name,
            action = "ADD_MEMBER",
            actorId = cryptoManager.getOffChatId(),
            memberIds = members.map { it.contactId },
            adminIds = members.filter { it.role == GroupRole.ADMIN }.map { it.contactId },
            onlyAdminsCanEdit = group.onlyAdminsCanEdit,
            onlyAdminsCanMessage = group.onlyAdminsCanMessage,
            timestamp = System.currentTimeMillis()
        )
        broadcastGroupControl(groupId, ctrl)
    }

    suspend fun removeGroupMember(groupId: String, contactId: String) {
        val group = groupDao.getGroupById(groupId) ?: return
        val ctrl = GroupControlContent(
            groupId = groupId,
            groupName = group.name,
            action = "REMOVE_MEMBER",
            actorId = cryptoManager.getOffChatId(),
            memberIds = listOf(contactId),
            timestamp = System.currentTimeMillis()
        )
        broadcastGroupControl(groupId, ctrl)
        groupDao.removeMember(groupId, contactId)
    }

    suspend fun toggleGroupAdmin(groupId: String, contactId: String, makeAdmin: Boolean) {
        val group = groupDao.getGroupById(groupId) ?: return
        groupDao.updateMemberRole(groupId, contactId, if (makeAdmin) GroupRole.ADMIN else GroupRole.MEMBER)
        val members = groupDao.getGroupMembersOnce(groupId)
        val ctrl = GroupControlContent(
            groupId = groupId,
            groupName = group.name,
            action = "PROMOTE",
            actorId = cryptoManager.getOffChatId(),
            memberIds = members.map { it.contactId },
            adminIds = members.filter { it.role == GroupRole.ADMIN }.map { it.contactId },
            timestamp = System.currentTimeMillis()
        )
        broadcastGroupControl(groupId, ctrl)
    }

    suspend fun updateGroupDetails(
        groupId: String,
        newName: String,
        newDesc: String,
        onlyAdminsCanEdit: Boolean,
        onlyAdminsCanMessage: Boolean,
        isMuted: Boolean
    ) {
        val group = groupDao.getGroupById(groupId) ?: return
        val cleanName = newName.trim().ifBlank { group.name }
        groupDao.updateGroup(
            group.copy(
                name = cleanName,
                description = newDesc.trim(),
                onlyAdminsCanEdit = onlyAdminsCanEdit,
                onlyAdminsCanMessage = onlyAdminsCanMessage,
                isMuted = isMuted
            )
        )
        conversationDao.updateTitleAndAvatar(groupId, cleanName, group.avatarUri)
        conversationDao.setMuted(groupId, isMuted)
    }

    suspend fun leaveGroup(groupId: String) {
        val myId = cryptoManager.getOffChatId()
        val group = groupDao.getGroupById(groupId) ?: return
        broadcastGroupControl(
            groupId,
            GroupControlContent(
                groupId = groupId,
                groupName = group.name,
                action = "LEAVE",
                actorId = myId,
                memberIds = listOf(myId),
                timestamp = System.currentTimeMillis()
            )
        )
        groupDao.removeMember(groupId, myId)
        conversationDao.deleteConversation(groupId)
    }

    suspend fun deleteGroup(groupId: String) {
        val group = groupDao.getGroupById(groupId) ?: return
        broadcastGroupControl(
            groupId,
            GroupControlContent(
                groupId = groupId,
                groupName = group.name,
                action = "DELETE",
                actorId = cryptoManager.getOffChatId(),
                timestamp = System.currentTimeMillis()
            )
        )
        groupDao.removeAllMembers(groupId)
        groupDao.deleteGroup(groupId)
        messageDao.deleteConversationMessages(groupId)
        conversationDao.deleteConversation(groupId)
    }

    suspend fun setConversationPinned(id: String, pinned: Boolean) = conversationDao.setPinned(id, pinned)
    suspend fun setConversationArchived(id: String, archived: Boolean) = conversationDao.setArchived(id, archived)
    suspend fun setConversationMuted(id: String, muted: Boolean) = conversationDao.setMuted(id, muted)
    suspend fun updateDraft(id: String, draft: String) = conversationDao.updateDraft(id, draft)
    suspend fun deleteConversation(id: String) {
        messageDao.deleteConversationMessages(id)
        conversationDao.deleteConversation(id)
    }

    suspend fun clearTransitRelayCache() = relayPacketDao.clearTransitRelayCache()
    suspend fun clearCallHistory() = callLogDao.clearCallHistory()

    suspend fun deleteAllAppDataKeepIdentity() = withContext(Dispatchers.IO) {
        messageDao.deleteAllMessages()
        conversationDao.deleteAllConversations()
        groupDao.deleteAllGroupMembers()
        groupDao.deleteAllGroups()
        relayPacketDao.deleteAllPackets()
        callLogDao.clearCallHistory()
        runCatching {
            File(context.filesDir, "offchat_media").deleteRecursively()
        }
    }

    suspend fun deleteAccountAndAllData() = withContext(Dispatchers.IO) {
        runCatching { connectionManager.stopDiscovery() }
        messageDao.deleteAllMessages()
        conversationDao.deleteAllConversations()
        groupDao.deleteAllGroupMembers()
        groupDao.deleteAllGroups()
        contactDao.deleteAllContacts()
        relayPacketDao.deleteAllPackets()
        callLogDao.clearCallHistory()
        profileDao.deleteAllProfiles()
        runCatching {
            File(context.filesDir, "offchat_media").deleteRecursively()
        }
        cryptoManager.rotateIdentityKeys()
        preferencesRepository.resetAllPreferences()
    }

    private suspend fun broadcastGroupControl(groupId: String, ctrl: GroupControlContent) {
        val myId = cryptoManager.getOffChatId()
        val payload = json.encodeToString(ctrl)
        val members = groupDao.getGroupMembersOnce(groupId)
        members.filter { it.contactId != myId }.forEach { member ->
            val contact = contactDao.getContactById(member.contactId)
            if (contact != null && contact.publicKeyBase64.isNotBlank()) {
                relayEngine.sendEncryptedPacket(
                    targetId = contact.offChatId,
                    targetPublicKeyBase64 = contact.publicKeyBase64,
                    messageId = UUID.randomUUID().toString(),
                    packetType = PacketType.GROUP_CONTROL,
                    plaintextJson = payload
                )
            }
        }
    }

    private suspend fun dispatchControlToConversation(
        conversationId: String,
        packetType: PacketType,
        payloadJson: String
    ) {
        val conv = conversationDao.getConversationById(conversationId) ?: return
        val myId = cryptoManager.getOffChatId()
        if (!conv.isGroup && conv.peerId != null) {
            val contact = contactDao.getContactById(conv.peerId) ?: return
            if (contact.publicKeyBase64.isNotBlank()) {
                relayEngine.sendEncryptedPacket(
                    targetId = contact.offChatId,
                    targetPublicKeyBase64 = contact.publicKeyBase64,
                    messageId = UUID.randomUUID().toString(),
                    packetType = packetType,
                    plaintextJson = payloadJson
                )
            }
        } else if (conv.isGroup && conv.groupId != null) {
            groupDao.getGroupMembersOnce(conv.groupId)
                .filter { it.contactId != myId }
                .forEach { member ->
                    val contact = contactDao.getContactById(member.contactId)
                    if (contact != null && contact.publicKeyBase64.isNotBlank()) {
                        relayEngine.sendEncryptedPacket(
                            targetId = contact.offChatId,
                            targetPublicKeyBase64 = contact.publicKeyBase64,
                            messageId = UUID.randomUUID().toString(),
                            packetType = packetType,
                            plaintextJson = payloadJson
                        )
                    }
                }
        }
    }

    private fun copyUriToLocalMedia(uri: Uri, messageId: String): Triple<File, String, String>? {
        return runCatching {
            val dir = File(context.filesDir, "offchat_media").apply { mkdirs() }
            val cr = context.contentResolver
            val mime = cr.getType(uri) ?: "application/octet-stream"
            var name = "attachment_$messageId"
            cr.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: name
                }
            }
            val safeName = "${messageId.take(8)}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val outFile = File(dir, safeName)
            cr.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            Triple(outFile, name, mime)
        }.getOrNull()
    }

    private fun showIncomingMessageNotification(title: String, body: String, conversationId: String) {
        scope.launch {
            val settings = preferencesRepository.settingsFlow.first()
            if (!settings.notificationsEnabled) return@launch
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !PermissionHelper.hasPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            ) {
                return@launch
            }
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    MSG_CHANNEL_ID,
                    "OffChat Messages",
                    NotificationManager.IMPORTANCE_HIGH
                )
                mgr.createNotificationChannel(channel)
            }
            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra("conversationId", conversationId)
            }
            val pending = PendingIntent.getActivity(
                context,
                conversationId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, MSG_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            mgr.notify(conversationId.hashCode(), notification)
        }
    }

    companion object {
        private const val MSG_CHANNEL_ID = "offchat_messages_channel"
        private const val MAX_INLINE_MEDIA_BYTES = 1_500_000 // 1.5 MB inline encrypted packet cap
    }
}
