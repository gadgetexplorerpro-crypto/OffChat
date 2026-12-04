package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.connectivity.PeerConnectionManager
import com.example.connectivity.RelayEngine
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.OffChatDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.domain.model.DecryptedMessageContent
import com.example.domain.model.MessageStatus
import com.example.domain.model.MessageType
import com.example.domain.model.PacketType
import com.example.domain.model.RelayPacketPayload
import com.example.security.CryptoManager
import com.example.security.QrPairingCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OffChatSecurityAndRelayTest {

    private lateinit var context: Context
    private lateinit var dbB: OffChatDatabase
    private lateinit var dbC: OffChatDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("offchat_secure_identity_v1", Context.MODE_PRIVATE).edit().clear().commit()
        dbB = Room.inMemoryDatabaseBuilder(context, OffChatDatabase::class.java).allowMainThreadQueries().build()
        dbC = Room.inMemoryDatabaseBuilder(context, OffChatDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        dbB.close()
        dbC.close()
    }

    @Test
    fun `ecdh e2ee encryption and tamper detection`() {
        val alice = CryptoManager(createScopedContext("alice"))
        val bob = CryptoManager(createScopedContext("bob"))

        val aliceId = alice.getOffChatId()
        val bobId = bob.getOffChatId()
        assertTrue(aliceId.startsWith("OC-"))
        assertTrue(bobId.startsWith("OC-"))
        assertFalse(aliceId == bobId)

        val plaintext = "Meet at Trailhead B at 14:00".toByteArray(StandardCharsets.UTF_8)
        val aad = "msg-1|$aliceId|$bobId|1000"
        val enc = alice.encryptForPeer(bob.getPublicKeyBase64(), plaintext, aad)
        val dec = bob.decryptFromPeer(alice.getPublicKeyBase64(), enc.ciphertextBase64, enc.ivBase64, aad)
        assertEquals("Meet at Trailhead B at 14:00", String(dec, StandardCharsets.UTF_8))

        // Tampered AAD must fail GCM tag verification
        val tampered = runCatching {
            bob.decryptFromPeer(alice.getPublicKeyBase64(), enc.ciphertextBase64, enc.ivBase64, "tampered-aad")
        }
        assertTrue(tampered.isFailure)
    }

    @Test
    fun `signed QR pairing verification rejects tampering`() {
        val alice = CryptoManager(createScopedContext("qr_alice"))
        val uri = QrPairingCodec.buildSignedPairingUri(alice, "Alice")
        val verified = QrPairingCodec.parseAndVerifyPairingUri(uri, alice)
        assertTrue(verified.isSuccess)
        assertEquals("Alice", verified.getOrThrow().displayName)

        val tamperedUri = uri.replace("name=Alice", "name=Mallory")
        val failed = QrPairingCodec.parseAndVerifyPairingUri(tamperedUri, alice)
        assertTrue(failed.isFailure)

        val bmp = QrPairingCodec.generateQrBitmap(uri, 128)
        assertEquals(128, bmp.width)
    }

    @Test
    fun `store and forward relay preserves E2EE privacy on intermediate node B and delivers to C`() = runTest {
        val json = Json { ignoreUnknownKeys = true }
        val phoneA = CryptoManager(createScopedContext("node_a"))
        val phoneB = CryptoManager(createScopedContext("node_b"))
        val phoneC = CryptoManager(createScopedContext("node_c"))
        val prefs = UserPreferencesRepository(context)

        val connB = PeerConnectionManager(context, phoneB) {
            Triple(phoneB.getOffChatId(), "Node B", "Relay")
        }
        val connC = PeerConnectionManager(context, phoneC) {
            Triple(phoneC.getOffChatId(), "Node C", "Receiver")
        }

        val relayB = RelayEngine(
            mediaStorageDir = File(context.cacheDir, "test_b"),
            cryptoManager = phoneB,
            connectionManager = connB,
            userProfileDao = dbB.userProfileDao(),
            contactDao = dbB.contactDao(),
            conversationDao = dbB.conversationDao(),
            messageDao = dbB.messageDao(),
            groupDao = dbB.groupDao(),
            relayPacketDao = dbB.relayPacketDao(),
            preferencesRepository = prefs,
            onCallControlEnvelope = { _, _ -> },
            onIncomingNotification = { _, _, _ -> }
        )

        val relayC = RelayEngine(
            mediaStorageDir = File(context.cacheDir, "test_c"),
            cryptoManager = phoneC,
            connectionManager = connC,
            userProfileDao = dbC.userProfileDao(),
            contactDao = dbC.contactDao(),
            conversationDao = dbC.conversationDao(),
            messageDao = dbC.messageDao(),
            groupDao = dbC.groupDao(),
            relayPacketDao = dbC.relayPacketDao(),
            preferencesRepository = prefs,
            onCallControlEnvelope = { _, _ -> },
            onIncomingNotification = { _, _, _ -> }
        )

        // Phone A creates E2EE packet addressed to Phone C
        val now = System.currentTimeMillis()
        val expiresAt = now + 3600_000L
        val packetId = "pkt-1"
        val messageId = "msg-101"
        val originId = phoneA.getOffChatId()
        val targetId = phoneC.getOffChatId()
        val aad = "$packetId|$messageId|$originId|$targetId|$now"

        val content = DecryptedMessageContent(
            messageId = messageId,
            conversationId = originId,
            senderId = originId,
            senderName = "Phone A",
            type = MessageType.TEXT,
            text = "Secret trail coordinates",
            timestamp = now
        )
        val enc = phoneA.encryptForPeer(
            phoneC.getPublicKeyBase64(),
            json.encodeToString(content).toByteArray(StandardCharsets.UTF_8),
            aad
        )
        val canonicalHeader = "relay:v1|$packetId|$messageId|$originId|$targetId|DIRECT_MESSAGE|${enc.ciphertextBase64}|${enc.ivBase64}|$now|$expiresAt"
        val sig = phoneA.signData(canonicalHeader.toByteArray(StandardCharsets.UTF_8))

        val payload = RelayPacketPayload(
            packetId = packetId,
            messageId = messageId,
            originId = originId,
            targetId = targetId,
            packetType = PacketType.DIRECT_MESSAGE,
            hopCount = 0,
            maxHops = 5,
            hopPath = listOf(originId),
            encryptedPayloadBase64 = enc.ciphertextBase64,
            ivBase64 = enc.ivBase64,
            senderPublicKeyBase64 = phoneA.getPublicKeyBase64(),
            senderSignatureBase64 = sig,
            createdAt = now,
            expiresAt = expiresAt
        )

        // Step 1: Phone B receives packet from Phone A — B must store opaque relay packet, NOT decrypt into B's messages
        relayB.handleIncomingPacket(originId, payload)
        val storedOnB = dbB.relayPacketDao().getByPacketId(packetId)
        assertNotNull(storedOnB)
        assertEquals(0, dbB.messageDao().countAllMessages())
        assertEquals(1, storedOnB!!.hopCount)

        // Duplicate packet must be ignored on B
        relayB.handleIncomingPacket(originId, payload)
        assertEquals(1, dbB.relayPacketDao().observeAllPackets().first().size)

        // Step 2: Later, Phone B forwards packet to Phone C
        val forwardedPayload = payload.copy(
            hopCount = storedOnB.hopCount,
            hopPath = listOf(originId, phoneB.getOffChatId())
        )
        relayC.handleIncomingPacket(phoneB.getOffChatId(), forwardedPayload)

        val deliveredMsg = dbC.messageDao().getMessageById(messageId)
        assertNotNull(deliveredMsg)
        assertEquals("Secret trail coordinates", deliveredMsg!!.textContent)
        assertEquals(MessageStatus.DELIVERED, deliveredMsg.status)
        assertEquals(1, deliveredMsg.hopCount)
    }

    private fun createScopedContext(tag: String): Context {
        return object : android.content.ContextWrapper(context) {
            override fun getSharedPreferences(name: String?, mode: Int) =
                context.getSharedPreferences("${name}_$tag", mode)
        }
    }
}
