package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.CallDirection
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.GroupRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.MessageType
import com.example.domain.model.PacketType
import com.example.domain.model.TransportType

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val offChatId: String,
    val displayName: String,
    val statusMessage: String,
    val avatarUri: String? = null,
    val publicKeyBase64: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val offChatId: String,
    val displayName: String,
    val nickname: String? = null,
    val publicKeyBase64: String,
    val avatarUri: String? = null,
    val statusMessage: String = "Available offline",
    val isApproved: Boolean = true,
    val isBlocked: Boolean = false,
    val verifiedFingerprint: Boolean = false,
    val lastSeenTransport: TransportType = TransportType.NONE,
    val lastConnectedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val effectiveName: String
        get() = nickname?.takeIf { it.isNotBlank() } ?: displayName
}

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val peerId: String? = null,
    val groupId: String? = null,
    val isGroup: Boolean = false,
    val title: String,
    val avatarUri: String? = null,
    val lastMessagePreview: String = "",
    val lastMessageTimestamp: Long = System.currentTimeMillis(),
    val lastMessageStatus: MessageStatus? = null,
    val lastMessageOutgoing: Boolean = false,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val draftText: String = ""
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["conversationId", "timestamp"]),
        Index(value = ["status"])
    ]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val groupId: String? = null,
    val type: MessageType = MessageType.TEXT,
    val textContent: String,
    val mediaUri: String? = null,
    val mediaMimeType: String? = null,
    val mediaName: String? = null,
    val mediaSizeBytes: Long = 0L,
    val voiceDurationMs: Long = 0L,
    val replyToMessageId: String? = null,
    val replyPreview: String? = null,
    val reactionsJson: String = "{}", // JSON map of emoji -> list of senderIds
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val status: MessageStatus = MessageStatus.QUEUED,
    val hopCount: Int = 0,
    val relayPathJson: String = "[]",
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val isOutgoing: Boolean = true
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarUri: String? = null,
    val description: String = "",
    val creatorId: String,
    val onlyAdminsCanEdit: Boolean = true,
    val onlyAdminsCanMessage: Boolean = false,
    val isMuted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "group_members",
    primaryKeys = ["groupId", "contactId"]
)
data class GroupMemberEntity(
    val groupId: String,
    val contactId: String,
    val role: GroupRole = GroupRole.MEMBER,
    val joinedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "relay_packets",
    indices = [
        Index(value = ["targetId"]),
        Index(value = ["expiresAt"]),
        Index(value = ["messageId"])
    ]
)
data class RelayPacketEntity(
    @PrimaryKey val packetId: String,
    val messageId: String,
    val originId: String,
    val targetId: String,
    val packetType: PacketType,
    val hopCount: Int,
    val maxHops: Int,
    val hopPathJson: String,
    val encryptedPayloadBase64: String,
    val ivBase64: String,
    val senderPublicKeyBase64: String,
    val senderSignatureBase64: String,
    val payloadSizeBytes: Int,
    val createdAt: Long,
    val expiresAt: Long,
    val retryCount: Int = 0,
    val lastAttemptAt: Long = 0L,
    val nextRetryAt: Long = 0L,
    val isLocalOutbound: Boolean = false
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val id: String,
    val peerId: String,
    val peerName: String,
    val callType: CallType = CallType.VOICE,
    val direction: CallDirection,
    val callStatus: CallStatus,
    val transportUsed: TransportType,
    val durationSeconds: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)
