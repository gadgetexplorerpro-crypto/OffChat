package com.example.connectivity

import android.util.Base64
import com.example.data.local.ContactDao
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.GroupDao
import com.example.data.local.GroupEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.MessageDao
import com.example.data.local.MessageEntity
import com.example.data.local.RelayPacketDao
import com.example.data.local.RelayPacketEntity
import com.example.data.local.UserProfileDao
import com.example.data.local.UserPreferencesRepository
import com.example.domain.model.DecryptedMessageContent
import com.example.domain.model.EditOrDeleteContent
import com.example.domain.model.GroupControlContent
import com.example.domain.model.GroupRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.MessageType
import com.example.domain.model.PacketType
import com.example.domain.model.ReceiptContent
import com.example.domain.model.RelayPacketPayload
import com.example.domain.model.TransportType
import com.example.domain.model.WireEnvelope
import com.example.security.CryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID

class RelayEngine(
    private val mediaStorageDir: File,
    private val cryptoManager: CryptoManager,
    private val connectionManager: PeerConnectionManager,
    private val userProfileDao: UserProfileDao,
    private val contactDao: ContactDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val groupDao: GroupDao,
    private val relayPacketDao: RelayPacketDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val onCallControlEnvelope: suspend (fromPeerId: String, payloadJson: String) -> Unit,
    private val onIncomingNotification: (title: String, body: String, conversationId: String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    fun bind() {
        connectionManager.onPeerVerifiedListener = { offChatId, displayName, publicKey, transport ->
            onPeerConnected(offChatId, displayName, publicKey, transport)
        }
        connectionManager.onEnvelopeReceivedListener = { fromPeerId, envelope ->
            when (envelope.kind) {
                PeerConnectionManager.KIND_RELAY_PACKET -> {
                    val packet = json.decodeFromString(RelayPacketPayload.serializer(), envelope.payloadJson)
                    handleIncomingPacket(fromPeerId, packet)
                }
                PeerConnectionManager.KIND_CALL_CONTROL -> {
                    onCallControlEnvelope(fromPeerId, envelope.payloadJson)
                }
            }
        }
    }

    suspend fun onPeerConnected(
        peerOffChatId: String,
        displayName: String,
        publicKey: String,
        transport: TransportType
    ) {
        val existing = contactDao.getContactById(peerOffChatId)
        if (existing == null) {
            contactDao.upsertContact(
                ContactEntity(
                    offChatId = peerOffChatId,
                    displayName = displayName,
                    publicKeyBase64 = publicKey,
                    isApproved = true,
                    lastSeenTransport = transport,
                    lastConnectedAt = System.currentTimeMillis()
                )
            )
        } else {
            contactDao.updateLastConnected(peerOffChatId, transport, System.currentTimeMillis())
        }

        flushQueueForPeer(peerOffChatId)
    }

    suspend fun sendEncryptedPacket(
        targetId: String,
        targetPublicKeyBase64: String,
        messageId: String,
        packetType: PacketType,
        plaintextJson: String,
        isLocalOutbound: Boolean = true
    ) {
        val myId = cryptoManager.getOffChatId()
        val myPk = cryptoManager.getPublicKeyBase64()
        val settings = preferencesRepository.settingsFlow.first()
        val now = System.currentTimeMillis()
        val expiresAt = now + settings.relayTtlHours * 3600_000L
        val packetId = UUID.randomUUID().toString()
        val aad = "$packetId|$messageId|$myId|$targetId|$now"

        val encrypted = cryptoManager.encryptForPeer(
            peerPublicKeyBase64 = targetPublicKeyBase64,
            plaintext = plaintextJson.toByteArray(StandardCharsets.UTF_8),
            associatedData = aad
        )

        val canonicalHeader = canonicalPacketHeader(
            packetId = packetId,
            messageId = messageId,
            originId = myId,
            targetId = targetId,
            packetType = packetType,
            encryptedPayload = encrypted.ciphertextBase64,
            iv = encrypted.ivBase64,
            createdAt = now,
            expiresAt = expiresAt
        )
        val signature = cryptoManager.signData(canonicalHeader.toByteArray(StandardCharsets.UTF_8))

        val entity = RelayPacketEntity(
            packetId = packetId,
            messageId = messageId,
            originId = myId,
            targetId = targetId,
            packetType = packetType,
            hopCount = 0,
            maxHops = settings.relayMaxHops,
            hopPathJson = json.encodeToString(listOf(myId)),
            encryptedPayloadBase64 = encrypted.ciphertextBase64,
            ivBase64 = encrypted.ivBase64,
            senderPublicKeyBase64 = myPk,
            senderSignatureBase64 = signature,
            payloadSizeBytes = encrypted.ciphertextBase64.length,
            createdAt = now,
            expiresAt = expiresAt,
            isLocalOutbound = isLocalOutbound
        )

        relayPacketDao.insertIgnore(entity)
        tryImmediateDispatch(entity)
    }

    suspend fun tryImmediateDispatch(packet: RelayPacketEntity) {
        val connectedIds = connectionManager.getConnectedPeerIds()
        if (connectedIds.isEmpty()) return

        if (packet.targetId in connectedIds) {
            if (dispatchToPeer(packet, packet.targetId)) {
                if (packet.isLocalOutbound) {
                    messageDao.updateStatusOnly(packet.messageId, MessageStatus.WAITING_FOR_RELAY)
                    conversationDao.getConversationById(packet.targetId)?.let { conv ->
                        conversationDao.upsertConversation(conv.copy(lastMessageStatus = MessageStatus.WAITING_FOR_RELAY))
                    }
                } else {
                    relayPacketDao.deletePacket(packet.packetId)
                }
            }
            return
        }

        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.relayForwardingEnabled) return
        val hopPath = decodeHopPath(packet.hopPathJson)
        if (packet.hopCount >= packet.maxHops) return

        for (peerId in connectedIds) {
            if (peerId !in hopPath) {
                if (dispatchToPeer(packet, peerId)) {
                    if (packet.isLocalOutbound) {
                        val nextPath = hopPath + peerId
                        messageDao.updateMessageStatus(
                            messageId = packet.messageId,
                            status = MessageStatus.FORWARDED,
                            hopCount = packet.hopCount + 1,
                            relayPathJson = json.encodeToString(nextPath)
                        )
                        conversationDao.getConversationById(packet.targetId)?.let { conv ->
                            conversationDao.upsertConversation(conv.copy(lastMessageStatus = MessageStatus.FORWARDED))
                        }
                    }
                }
            }
        }
    }

    suspend fun flushQueueForPeer(peerId: String) {
        val now = System.currentTimeMillis()
        relayPacketDao.deleteExpired(now)
        val settings = preferencesRepository.settingsFlow.first()
        val activePackets = relayPacketDao.getActivePackets(now)

        for (packet in activePackets) {
            val hopPath = decodeHopPath(packet.hopPathJson)
            if (packet.targetId == peerId) {
                val sent = dispatchToPeer(packet, peerId)
                if (sent) {
                    if (!packet.isLocalOutbound ||
                        packet.packetType == PacketType.DELIVERY_RECEIPT ||
                        packet.packetType == PacketType.READ_RECEIPT
                    ) {
                        relayPacketDao.deletePacket(packet.packetId)
                    } else {
                        messageDao.updateStatusOnly(packet.messageId, MessageStatus.WAITING_FOR_RELAY)
                    }
                }
            } else if (settings.relayForwardingEnabled && peerId !in hopPath && packet.hopCount < packet.maxHops) {
                val sent = dispatchToPeer(packet, peerId)
                if (sent && packet.isLocalOutbound) {
                    val nextPath = hopPath + peerId
                    messageDao.updateMessageStatus(
                        messageId = packet.messageId,
                        status = MessageStatus.FORWARDED,
                        hopCount = packet.hopCount + 1,
                        relayPathJson = json.encodeToString(nextPath)
                    )
                }
            }
        }
    }

    suspend fun handleIncomingPacket(fromPeerId: String, packet: RelayPacketPayload) {
        val now = System.currentTimeMillis()
        if (packet.expiresAt <= now) return

        val derivedOrigin = cryptoManager.deriveOffChatId(packet.senderPublicKeyBase64)
        if (derivedOrigin != packet.originId) return

        val canonicalHeader = canonicalPacketHeader(
            packetId = packet.packetId,
            messageId = packet.messageId,
            originId = packet.originId,
            targetId = packet.targetId,
            packetType = packet.packetType,
            encryptedPayload = packet.encryptedPayloadBase64,
            iv = packet.ivBase64,
            createdAt = packet.createdAt,
            expiresAt = packet.expiresAt
        )
        val signatureValid = cryptoManager.verifySignature(
            packet.senderPublicKeyBase64,
            canonicalHeader.toByteArray(StandardCharsets.UTF_8),
            packet.senderSignatureBase64
        )
        if (!signatureValid) return

        val senderContact = contactDao.getContactById(packet.originId)
        if (senderContact?.isBlocked == true) return
        if (relayPacketDao.getByPacketId(packet.packetId) != null) return

        val myId = cryptoManager.getOffChatId()
        if (packet.targetId == myId) {
            processPacketAddressedToMe(packet)
            return
        }

        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.relayForwardingEnabled) return
        if (packet.hopCount >= packet.maxHops || myId in packet.hopPath) return

        val maxBytes = settings.relayMaxStorageMb.toLong() * 1024L * 1024L
        enforceRelayStorageQuota(maxBytes, packet.encryptedPayloadBase64.length)

        val updatedHopPath = packet.hopPath + myId
        val entity = RelayPacketEntity(
            packetId = packet.packetId,
            messageId = packet.messageId,
            originId = packet.originId,
            targetId = packet.targetId,
            packetType = packet.packetType,
            hopCount = packet.hopCount + 1,
            maxHops = packet.maxHops,
            hopPathJson = json.encodeToString(updatedHopPath),
            encryptedPayloadBase64 = packet.encryptedPayloadBase64,
            ivBase64 = packet.ivBase64,
            senderPublicKeyBase64 = packet.senderPublicKeyBase64,
            senderSignatureBase64 = packet.senderSignatureBase64,
            payloadSizeBytes = packet.encryptedPayloadBase64.length,
            createdAt = packet.createdAt,
            expiresAt = packet.expiresAt,
            isLocalOutbound = false
        )
        relayPacketDao.insertIgnore(entity)

        for (peerId in connectionManager.getConnectedPeerIds()) {
            if (peerId != fromPeerId && peerId !in updatedHopPath) {
                if (peerId == packet.targetId) {
                    if (dispatchToPeer(entity, peerId)) {
                        relayPacketDao.deletePacket(entity.packetId)
                    }
                    break
                } else {
                    dispatchToPeer(entity, peerId)
                }
            }
        }
    }

    private suspend fun processPacketAddressedToMe(packet: RelayPacketPayload) {
        val aad = "${packet.packetId}|${packet.messageId}|${packet.originId}|${packet.targetId}|${packet.createdAt}"
        val decryptedBytes = runCatching {
            cryptoManager.decryptFromPeer(
                peerPublicKeyBase64 = packet.senderPublicKeyBase64,
                ciphertextBase64 = packet.encryptedPayloadBase64,
                ivBase64 = packet.ivBase64,
                associatedData = aad
            )
        }.getOrNull() ?: return

        val plaintext = String(decryptedBytes, StandardCharsets.UTF_8)
        when (packet.packetType) {
            PacketType.DIRECT_MESSAGE, PacketType.GROUP_MESSAGE -> {
                val msg = json.decodeFromString(DecryptedMessageContent.serializer(), plaintext)
                if (messageDao.getMessageById(msg.messageId) != null) return

                if (contactDao.getContactById(msg.senderId) == null) {
                    contactDao.upsertContact(
                        ContactEntity(
                            offChatId = msg.senderId,
                            displayName = msg.senderName,
                            publicKeyBase64 = packet.senderPublicKeyBase64,
                            isApproved = true
                        )
                    )
                }

                val savedMediaUri = persistReceivedMediaIfPresent(msg)
                val convId = msg.groupId ?: msg.senderId
                val entity = MessageEntity(
                    id = msg.messageId,
                    conversationId = convId,
                    senderId = msg.senderId,
                    recipientId = cryptoManager.getOffChatId(),
                    groupId = msg.groupId,
                    type = msg.type,
                    textContent = msg.text,
                    mediaUri = savedMediaUri,
                    mediaName = msg.mediaName,
                    mediaMimeType = msg.mediaMimeType,
                    mediaSizeBytes = msg.mediaSizeBytes,
                    voiceDurationMs = msg.voiceDurationMs,
                    replyToMessageId = msg.replyToMessageId,
                    replyPreview = msg.replyPreview,
                    status = MessageStatus.DELIVERED,
                    hopCount = packet.hopCount,
                    relayPathJson = json.encodeToString(packet.hopPath),
                    timestamp = msg.timestamp,
                    expiresAt = msg.expiresAt,
                    isOutgoing = false
                )
                messageDao.insertMessageIgnore(entity)

                val existingConv = conversationDao.getConversationById(convId)
                val preview = when (msg.type) {
                    MessageType.IMAGE -> "Photo"
                    MessageType.VIDEO -> "Video"
                    MessageType.VOICE -> "Voice message"
                    MessageType.DOCUMENT -> msg.mediaName ?: "Document"
                    else -> msg.text
                }
                val title = msg.groupName ?: contactDao.getContactById(msg.senderId)?.effectiveName ?: msg.senderName
                conversationDao.upsertConversation(
                    (existingConv ?: ConversationEntity(
                        id = convId,
                        peerId = if (msg.groupId == null) msg.senderId else null,
                        groupId = msg.groupId,
                        isGroup = msg.groupId != null,
                        title = title
                    )).copy(
                        title = title,
                        lastMessagePreview = preview,
                        lastMessageTimestamp = msg.timestamp,
                        lastMessageStatus = MessageStatus.DELIVERED,
                        lastMessageOutgoing = false,
                        unreadCount = (existingConv?.unreadCount ?: 0) + 1
                    )
                )

                if (existingConv?.isMuted != true) {
                    onIncomingNotification(title, preview, convId)
                }

                val receipt = ReceiptContent(
                    originalMessageId = msg.messageId,
                    recipientId = cryptoManager.getOffChatId(),
                    confirmedAt = System.currentTimeMillis()
                )
                sendEncryptedPacket(
                    targetId = packet.originId,
                    targetPublicKeyBase64 = packet.senderPublicKeyBase64,
                    messageId = UUID.randomUUID().toString(),
                    packetType = PacketType.DELIVERY_RECEIPT,
                    plaintextJson = json.encodeToString(receipt),
                    isLocalOutbound = true
                )
            }

            PacketType.DELIVERY_RECEIPT -> {
                val receipt = json.decodeFromString(ReceiptContent.serializer(), plaintext)
                val existingMsg = messageDao.getMessageById(receipt.originalMessageId) ?: return
                if (existingMsg.status != MessageStatus.READ) {
                    messageDao.updateStatusOnly(receipt.originalMessageId, MessageStatus.DELIVERED)
                    conversationDao.getConversationById(existingMsg.conversationId)?.let { conv ->
                        conversationDao.upsertConversation(conv.copy(lastMessageStatus = MessageStatus.DELIVERED))
                    }
                }
                relayPacketDao.deleteLocalOutboundByMessageId(receipt.originalMessageId)
            }

            PacketType.READ_RECEIPT -> {
                val receipt = json.decodeFromString(ReceiptContent.serializer(), plaintext)
                val existingMsg = messageDao.getMessageById(receipt.originalMessageId) ?: return
                messageDao.updateStatusOnly(receipt.originalMessageId, MessageStatus.READ)
                conversationDao.getConversationById(existingMsg.conversationId)?.let { conv ->
                    conversationDao.upsertConversation(conv.copy(lastMessageStatus = MessageStatus.READ))
                }
            }

            PacketType.EDIT_MESSAGE -> {
                val edit = json.decodeFromString(EditOrDeleteContent.serializer(), plaintext)
                val target = messageDao.getMessageById(edit.targetMessageId) ?: return
                if (target.senderId == edit.senderId && edit.newText != null) {
                    messageDao.editMessageText(edit.targetMessageId, edit.newText)
                }
            }

            PacketType.DELETE_MESSAGE -> {
                val del = json.decodeFromString(EditOrDeleteContent.serializer(), plaintext)
                val target = messageDao.getMessageById(del.targetMessageId) ?: return
                if (target.senderId == del.senderId) {
                    messageDao.markDeleted(del.targetMessageId)
                }
            }

            PacketType.REACTION_UPDATE -> {
                val react = json.decodeFromString(EditOrDeleteContent.serializer(), plaintext)
                val target = messageDao.getMessageById(react.targetMessageId) ?: return
                val emoji = react.reactionEmoji ?: return
                val map = runCatching {
                    json.decodeFromString<Map<String, List<String>>>(target.reactionsJson).toMutableMap()
                }.getOrDefault(mutableMapOf())
                val list = map[emoji]?.toMutableList() ?: mutableListOf()
                if (react.senderId in list) list.remove(react.senderId) else list.add(react.senderId)
                if (list.isEmpty()) map.remove(emoji) else map[emoji] = list
                messageDao.updateReactions(target.id, json.encodeToString(map))
            }

            PacketType.GROUP_CONTROL -> {
                val ctrl = json.decodeFromString(GroupControlContent.serializer(), plaintext)
                when (ctrl.action) {
                    "CREATE", "ADD_MEMBER", "RENAME", "PROMOTE" -> {
                        groupDao.upsertGroup(
                            GroupEntity(
                                id = ctrl.groupId,
                                name = ctrl.groupName,
                                creatorId = ctrl.actorId,
                                onlyAdminsCanEdit = ctrl.onlyAdminsCanEdit,
                                onlyAdminsCanMessage = ctrl.onlyAdminsCanMessage
                            )
                        )
                        ctrl.memberIds.forEach { memberId ->
                            val role = if (memberId in ctrl.adminIds) GroupRole.ADMIN else GroupRole.MEMBER
                            groupDao.upsertMember(GroupMemberEntity(ctrl.groupId, memberId, role))
                        }
                        if (conversationDao.getConversationById(ctrl.groupId) == null) {
                            conversationDao.upsertConversation(
                                ConversationEntity(
                                    id = ctrl.groupId,
                                    groupId = ctrl.groupId,
                                    isGroup = true,
                                    title = ctrl.groupName,
                                    lastMessagePreview = "Group created",
                                    lastMessageTimestamp = ctrl.timestamp
                                )
                            )
                        } else {
                            conversationDao.updateTitleAndAvatar(ctrl.groupId, ctrl.groupName, null)
                        }
                    }
                    "REMOVE_MEMBER", "LEAVE" -> {
                        val myId = cryptoManager.getOffChatId()
                        ctrl.memberIds.forEach { groupDao.removeMember(ctrl.groupId, it) }
                        if (myId in ctrl.memberIds) {
                            conversationDao.deleteConversation(ctrl.groupId)
                        }
                    }
                    "DELETE" -> {
                        groupDao.removeAllMembers(ctrl.groupId)
                        groupDao.deleteGroup(ctrl.groupId)
                        conversationDao.deleteConversation(ctrl.groupId)
                    }
                }
            }

            PacketType.CALL_SIGNAL -> Unit
        }
    }

    private fun persistReceivedMediaIfPresent(msg: DecryptedMessageContent): String? {
        val b64 = msg.mediaBase64 ?: return null
        return runCatching {
            mediaStorageDir.mkdirs()
            val safeExt = msg.mediaName?.substringAfterLast('.', "")
                ?.replace(Regex("[^a-zA-Z0-9]"), "")
                ?.take(8)
                ?.takeIf { it.isNotBlank() }
                ?: when (msg.type) {
                    MessageType.IMAGE -> "jpg"
                    MessageType.VIDEO -> "mp4"
                    MessageType.VOICE -> "m4a"
                    else -> "bin"
                }
            val file = File(mediaStorageDir, "rx_${msg.messageId}.$safeExt")
            file.writeBytes(Base64.decode(b64, Base64.NO_WRAP))
            file.toURI().toString()
        }.getOrNull()
    }

    private suspend fun dispatchToPeer(packet: RelayPacketEntity, peerId: String): Boolean {
        val payload = RelayPacketPayload(
            packetId = packet.packetId,
            messageId = packet.messageId,
            originId = packet.originId,
            targetId = packet.targetId,
            packetType = packet.packetType,
            hopCount = packet.hopCount,
            maxHops = packet.maxHops,
            hopPath = decodeHopPath(packet.hopPathJson),
            encryptedPayloadBase64 = packet.encryptedPayloadBase64,
            ivBase64 = packet.ivBase64,
            senderPublicKeyBase64 = packet.senderPublicKeyBase64,
            senderSignatureBase64 = packet.senderSignatureBase64,
            createdAt = packet.createdAt,
            expiresAt = packet.expiresAt
        )
        val env = WireEnvelope(
            kind = PeerConnectionManager.KIND_RELAY_PACKET,
            payloadJson = json.encodeToString(RelayPacketPayload.serializer(), payload)
        )
        val sent = connectionManager.sendEnvelope(peerId, env)
        val now = System.currentTimeMillis()
        relayPacketDao.markAttempt(packet.packetId, now, now + 15_000L)
        return sent
    }

    private suspend fun enforceRelayStorageQuota(maxBytes: Long, incomingSize: Int) {
        relayPacketDao.deleteExpired(System.currentTimeMillis())
        var used = relayPacketDao.totalBytesStored()
        var guard = 0
        while (used + incomingSize > maxBytes && guard < 10) {
            relayPacketDao.evictOldestRelayPackets(5)
            used = relayPacketDao.totalBytesStored()
            guard++
        }
    }

    private fun decodeHopPath(jsonStr: String): List<String> {
        return runCatching { json.decodeFromString<List<String>>(jsonStr) }.getOrDefault(emptyList())
    }

    private fun canonicalPacketHeader(
        packetId: String,
        messageId: String,
        originId: String,
        targetId: String,
        packetType: PacketType,
        encryptedPayload: String,
        iv: String,
        createdAt: Long,
        expiresAt: Long
    ): String {
        return "relay:v1|$packetId|$messageId|$originId|$targetId|${packetType.name}|$encryptedPayload|$iv|$createdAt|$expiresAt"
    }

    fun pruneExpiredNow() {
        scope.launch {
            relayPacketDao.deleteExpired(System.currentTimeMillis())
        }
    }
}
