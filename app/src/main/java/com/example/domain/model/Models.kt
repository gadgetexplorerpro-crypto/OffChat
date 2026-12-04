package com.example.domain.model

import kotlinx.serialization.Serializable

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class MessageType {
    TEXT, IMAGE, VIDEO, DOCUMENT, VOICE, SYSTEM
}

enum class MessageStatus {
    QUEUED,
    WAITING_FOR_RELAY,
    FORWARDED,
    DELIVERED,
    READ
}

enum class TransportType {
    NONE,
    BLUETOOTH_RFCOMM,
    BLUETOOTH_LE,
    WIFI_DIRECT
}

enum class DiscoveryConnectionState {
    AVAILABLE,
    CONNECTING,
    INCOMING_REQUEST,
    CONNECTED,
    DISCONNECTED,
    FAILED
}

enum class GroupRole {
    ADMIN,
    MEMBER
}

enum class CallType {
    VOICE
}

enum class CallDirection {
    INCOMING,
    OUTGOING
}

enum class CallStatus {
    COMPLETED,
    MISSED,
    DECLINED,
    FAILED
}

enum class LiveCallState {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    ACTIVE,
    ENDED
}

enum class PacketType {
    DIRECT_MESSAGE,
    GROUP_MESSAGE,
    DELIVERY_RECEIPT,
    READ_RECEIPT,
    EDIT_MESSAGE,
    DELETE_MESSAGE,
    REACTION_UPDATE,
    GROUP_CONTROL,
    CALL_SIGNAL
}

enum class SubscriptionPlan(val productId: String, val fallbackPrice: String, val periodLabel: String) {
    MONTHLY("offchat_monthly", "$3.99", "month"),
    YEARLY("offchat_yearly", "$29.99", "year")
}

sealed class SubscriptionStatusState {
    data object Checking : SubscriptionStatusState()
    data object FreePreview : SubscriptionStatusState()
    data class Pending(val productId: String) : SubscriptionStatusState()
    data class Active(
        val productId: String,
        val isAutoRenewing: Boolean,
        val purchaseTimeMillis: Long,
        val orderId: String?
    ) : SubscriptionStatusState()
    data class GracePeriodOrHold(val productId: String, val reason: String) : SubscriptionStatusState()
    data class BillingUnavailable(val message: String, val responseCode: Int) : SubscriptionStatusState()
}

data class NearbyPeer(
    val deviceAddress: String,
    val offChatId: String?,
    val displayName: String,
    val transport: TransportType,
    val signalStrengthDbm: Int?,
    val connectionState: DiscoveryConnectionState,
    val publicKeyBase64: String? = null,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val isGroupOwner: Boolean = false
) {
    val qualityLabel: String
        get() = when {
            signalStrengthDbm == null -> if (transport == TransportType.WIFI_DIRECT) "Direct Wi-Fi" else "Standard"
            signalStrengthDbm >= -55 -> "Excellent"
            signalStrengthDbm >= -70 -> "Good"
            signalStrengthDbm >= -85 -> "Fair"
            else -> "Weak"
        }
}

@Serializable
data class PairingQrPayload(
    val version: Int = 1,
    val offChatId: String,
    val displayName: String,
    val publicKeyBase64: String,
    val timestamp: Long,
    val signatureBase64: String
)

@Serializable
data class WireEnvelope(
    val kind: String, // "HANDSHAKE", "RELAY_PACKET", "VOICE_FRAME", "CALL_CONTROL"
    val payloadJson: String
)

@Serializable
data class HandshakePayload(
    val offChatId: String,
    val displayName: String,
    val statusMessage: String,
    val publicKeyBase64: String,
    val protocolVersion: Int = 1,
    val timestamp: Long,
    val signatureBase64: String
)

@Serializable
data class RelayPacketPayload(
    val packetId: String,
    val messageId: String,
    val originId: String,
    val targetId: String,
    val packetType: PacketType,
    val hopCount: Int,
    val maxHops: Int,
    val hopPath: List<String>,
    val encryptedPayloadBase64: String,
    val ivBase64: String,
    val senderPublicKeyBase64: String,
    val senderSignatureBase64: String,
    val createdAt: Long,
    val expiresAt: Long
)

@Serializable
data class DecryptedMessageContent(
    val messageId: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val groupId: String? = null,
    val groupName: String? = null,
    val type: MessageType,
    val text: String,
    val mediaName: String? = null,
    val mediaMimeType: String? = null,
    val mediaBase64: String? = null,
    val mediaSizeBytes: Long = 0L,
    val voiceDurationMs: Long = 0L,
    val replyToMessageId: String? = null,
    val replyPreview: String? = null,
    val timestamp: Long,
    val expiresAt: Long? = null
)

@Serializable
data class ReceiptContent(
    val originalMessageId: String,
    val recipientId: String,
    val confirmedAt: Long
)

@Serializable
data class EditOrDeleteContent(
    val targetMessageId: String,
    val newText: String? = null,
    val reactionEmoji: String? = null,
    val senderId: String,
    val updatedAt: Long
)

@Serializable
data class GroupControlContent(
    val groupId: String,
    val groupName: String,
    val action: String, // "CREATE", "ADD_MEMBER", "REMOVE_MEMBER", "RENAME", "PROMOTE", "LEAVE", "DELETE"
    val actorId: String,
    val memberIds: List<String> = emptyList(),
    val adminIds: List<String> = emptyList(),
    val onlyAdminsCanEdit: Boolean = true,
    val onlyAdminsCanMessage: Boolean = false,
    val timestamp: Long
)

@Serializable
data class CallControlContent(
    val callId: String,
    val callerId: String,
    val callerName: String,
    val calleeId: String,
    val signal: String, // "OFFER", "ACCEPT", "REJECT", "END"
    val timestamp: Long
)
