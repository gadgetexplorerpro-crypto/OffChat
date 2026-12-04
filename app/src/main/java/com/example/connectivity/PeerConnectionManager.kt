package com.example.connectivity

import android.content.Context
import com.example.domain.model.DiscoveryConnectionState
import com.example.domain.model.HandshakePayload
import com.example.domain.model.NearbyPeer
import com.example.domain.model.TransportType
import com.example.domain.model.WireEnvelope
import com.example.security.CryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

class PeerConnectionManager(
    private val context: Context,
    private val cryptoManager: CryptoManager,
    private val getLocalIdentity: suspend () -> Triple<String, String, String> // id, name, status
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    data class ActiveSession(
        val sessionKey: String,
        val deviceAddress: String,
        var offChatId: String?,
        var displayName: String,
        var publicKeyBase64: String?,
        val transport: TransportType,
        val output: DataOutputStream,
        val writeMutex: Mutex = Mutex(),
        val closeAction: () -> Unit,
        var approved: Boolean = false
    )

    private val sessions = ConcurrentHashMap<String, ActiveSession>()
    private val pendingApprovalMap = ConcurrentHashMap<String, ActiveSession>()

    private val _bluetoothAvailable = MutableStateFlow(false)
    val bluetoothAvailable: StateFlow<Boolean> = _bluetoothAvailable.asStateFlow()

    private val _bluetoothEnabled = MutableStateFlow(false)
    val bluetoothEnabled: StateFlow<Boolean> = _bluetoothEnabled.asStateFlow()

    private val _wifiDirectEnabled = MutableStateFlow(false)
    val wifiDirectEnabled: StateFlow<Boolean> = _wifiDirectEnabled.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveredPeers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val discoveredPeers: StateFlow<List<NearbyPeer>> = _discoveredPeers.asStateFlow()

    private val _connectedPeers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val connectedPeers: StateFlow<List<NearbyPeer>> = _connectedPeers.asStateFlow()

    private val _incomingRequests = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val incomingRequests: StateFlow<List<NearbyPeer>> = _incomingRequests.asStateFlow()

    private val _connectionLogs = MutableStateFlow<List<String>>(emptyList())
    val connectionLogs: StateFlow<List<String>> = _connectionLogs.asStateFlow()

    var onPeerVerifiedListener: (suspend (offChatId: String, displayName: String, publicKey: String, transport: TransportType) -> Unit)? = null
    var onEnvelopeReceivedListener: (suspend (fromOffChatId: String, envelope: WireEnvelope) -> Unit)? = null
    var onVoiceFrameReceivedListener: (suspend (fromOffChatId: String, pcmBytes: ByteArray) -> Unit)? = null
    var isContactBlockedCheck: (suspend (offChatId: String) -> Boolean)? = null
    var isKnownContactCheck: (suspend (offChatId: String) -> Boolean)? = null

    private var scanTimeoutJob: Job? = null

    private val bluetoothTransport = BluetoothMeshTransport(
        context = context,
        scope = scope,
        onLog = ::appendLog,
        onStateChanged = { available, enabled ->
            _bluetoothAvailable.value = available
            _bluetoothEnabled.value = enabled
        },
        onPeerDiscovered = ::upsertDiscoveredPeer,
        onSocketConnected = ::attachRawSocket
    )

    private val wifiDirectTransport = WifiDirectTransport(
        context = context,
        scope = scope,
        onLog = ::appendLog,
        onStateChanged = { enabled ->
            _wifiDirectEnabled.value = enabled
        },
        onPeersUpdated = { peers ->
            peers.forEach(::upsertDiscoveredPeer)
        },
        onSocketConnected = ::attachRawSocket
    )

    fun initialize() {
        bluetoothTransport.register()
        wifiDirectTransport.register()
    }

    fun shutdown() {
        scanTimeoutJob?.cancel()
        sessions.values.forEach { runCatching { it.closeAction() } }
        sessions.clear()
        pendingApprovalMap.values.forEach { runCatching { it.closeAction() } }
        pendingApprovalMap.clear()
        bluetoothTransport.unregister()
        wifiDirectTransport.unregister()
    }

    fun startDiscovery(batterySaverMode: Boolean) {
        if (!PermissionHelper.hasAllNearbyPermissions(context)) {
            appendLog("Missing Bluetooth/Wi-Fi Direct permissions")
            return
        }
        _isScanning.value = true
        bluetoothTransport.startDiscovery()
        wifiDirectTransport.startDiscovery()

        scanTimeoutJob?.cancel()
        val windowMs = if (batterySaverMode) 18_000L else 35_000L
        scanTimeoutJob = scope.launch {
            delay(windowMs)
            stopDiscovery()
            appendLog("Discovery scan window completed (battery optimization)")
        }
    }

    fun stopDiscovery() {
        scanTimeoutJob?.cancel()
        bluetoothTransport.stopDiscovery()
        wifiDirectTransport.stopDiscovery()
        _isScanning.value = false
    }

    fun connectToPeer(peer: NearbyPeer) {
        updateDiscoveredState(peer.deviceAddress, peer.transport, DiscoveryConnectionState.CONNECTING)
        when (peer.transport) {
            TransportType.BLUETOOTH_RFCOMM, TransportType.BLUETOOTH_LE -> {
                bluetoothTransport.connectToDevice(peer.deviceAddress, peer.displayName)
            }
            TransportType.WIFI_DIRECT -> {
                wifiDirectTransport.connectToPeer(peer.deviceAddress, peer.displayName)
            }
            TransportType.NONE -> Unit
        }
    }

    fun acceptIncomingRequest(peer: NearbyPeer) {
        val pending = pendingApprovalMap.remove(peer.deviceAddress) ?: return
        pending.approved = true
        val verifiedId = pending.offChatId ?: return
        sessions[verifiedId] = pending
        publishSessionLists()
        appendLog("Accepted connection from ${pending.displayName} ($verifiedId)")
        scope.launch {
            pending.publicKeyBase64?.let { pk ->
                onPeerVerifiedListener?.invoke(verifiedId, pending.displayName, pk, pending.transport)
            }
        }
    }

    fun rejectIncomingRequest(peer: NearbyPeer) {
        val pending = pendingApprovalMap.remove(peer.deviceAddress)
        if (pending != null) {
            runCatching { pending.closeAction() }
        }
        publishSessionLists()
        appendLog("Rejected connection request from ${peer.displayName}")
    }

    fun disconnectPeer(offChatIdOrAddress: String) {
        val byId = sessions.remove(offChatIdOrAddress)
        if (byId != null) {
            runCatching { byId.closeAction() }
            if (byId.transport == TransportType.WIFI_DIRECT) {
                wifiDirectTransport.disconnectAll()
            }
            publishSessionLists()
            appendLog("Disconnected from ${byId.displayName}")
            return
        }
        val byAddr = sessions.values.firstOrNull { it.deviceAddress == offChatIdOrAddress }
        if (byAddr != null) {
            byAddr.offChatId?.let { sessions.remove(it) }
            runCatching { byAddr.closeAction() }
            publishSessionLists()
            appendLog("Disconnected from ${byAddr.displayName}")
        }
    }

    fun isPeerDirectlyConnected(offChatId: String): Boolean {
        return sessions.containsKey(offChatId)
    }

    fun getPeerTransport(offChatId: String): TransportType {
        return sessions[offChatId]?.transport ?: TransportType.NONE
    }

    fun getConnectedPeerIds(): List<String> = sessions.keys.toList()

    suspend fun sendEnvelope(targetOffChatId: String, envelope: WireEnvelope): Boolean {
        val session = sessions[targetOffChatId] ?: return false
        val jsonBytes = json.encodeToString(WireEnvelope.serializer(), envelope)
            .toByteArray(StandardCharsets.UTF_8)
        return writeFrame(session, FRAME_ENVELOPE, jsonBytes)
    }

    suspend fun sendVoiceFrame(targetOffChatId: String, pcmBytes: ByteArray): Boolean {
        val session = sessions[targetOffChatId] ?: return false
        return writeFrame(session, FRAME_VOICE_PCM, pcmBytes)
    }

    private suspend fun writeFrame(session: ActiveSession, frameType: Byte, payload: ByteArray): Boolean {
        if (payload.size > MAX_FRAME_BYTES) return false
        return try {
            session.writeMutex.withLock {
                session.output.writeByte(frameType.toInt())
                session.output.writeInt(payload.size)
                session.output.write(payload)
                session.output.flush()
            }
            true
        } catch (e: Exception) {
            appendLog("Write error to ${session.displayName}: ${e.message}")
            session.offChatId?.let { sessions.remove(it) }
            runCatching { session.closeAction() }
            publishSessionLists()
            false
        }
    }

    private fun attachRawSocket(
        deviceAddress: String,
        deviceName: String,
        transport: TransportType,
        input: InputStream,
        output: OutputStream,
        closeAction: () -> Unit
    ) {
        val dataIn = DataInputStream(BufferedInputStream(input))
        val dataOut = DataOutputStream(BufferedOutputStream(output))
        val session = ActiveSession(
            sessionKey = deviceAddress,
            deviceAddress = deviceAddress,
            offChatId = null,
            displayName = deviceName,
            publicKeyBase64 = null,
            transport = transport,
            output = dataOut,
            closeAction = closeAction
        )

        scope.launch(Dispatchers.IO) {
            try {
                // Immediately send signed OffChat Handshake
                val (myId, myName, myStatus) = getLocalIdentity()
                val myPk = cryptoManager.getPublicKeyBase64()
                val ts = System.currentTimeMillis()
                val canonical = "handshake:v1|$myId|$myName|$myPk|$ts"
                val sig = cryptoManager.signData(canonical.toByteArray(StandardCharsets.UTF_8))
                val hs = HandshakePayload(
                    offChatId = myId,
                    displayName = myName,
                    statusMessage = myStatus,
                    publicKeyBase64 = myPk,
                    timestamp = ts,
                    signatureBase64 = sig
                )
                val hsEnv = WireEnvelope(
                    kind = KIND_HANDSHAKE,
                    payloadJson = json.encodeToString(HandshakePayload.serializer(), hs)
                )
                writeFrame(
                    session,
                    FRAME_ENVELOPE,
                    json.encodeToString(WireEnvelope.serializer(), hsEnv).toByteArray(StandardCharsets.UTF_8)
                )

                while (isActive) {
                    val frameType = dataIn.readByte()
                    val length = dataIn.readInt()
                    if (length <= 0 || length > MAX_FRAME_BYTES) {
                        throw IllegalStateException("Invalid frame size $length")
                    }
                    val buffer = ByteArray(length)
                    dataIn.readFully(buffer)

                    when (frameType) {
                        FRAME_ENVELOPE -> {
                            val envStr = String(buffer, StandardCharsets.UTF_8)
                            val envelope = json.decodeFromString(WireEnvelope.serializer(), envStr)
                            handleInboundEnvelope(session, envelope)
                        }
                        FRAME_VOICE_PCM -> {
                            val peerId = session.offChatId
                            if (session.approved && peerId != null) {
                                onVoiceFrameReceivedListener?.invoke(peerId, buffer)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                appendLog("Link closed with ${session.displayName}: ${e.message ?: "disconnected"}")
            } finally {
                session.offChatId?.let { sessions.remove(it) }
                pendingApprovalMap.remove(session.deviceAddress)
                runCatching { closeAction() }
                publishSessionLists()
            }
        }
    }

    private suspend fun handleInboundEnvelope(session: ActiveSession, envelope: WireEnvelope) {
        if (envelope.kind == KIND_HANDSHAKE) {
            val hs = json.decodeFromString(HandshakePayload.serializer(), envelope.payloadJson)
            val expectedId = cryptoManager.deriveOffChatId(hs.publicKeyBase64)
            val canonical = "handshake:v1|${hs.offChatId}|${hs.displayName}|${hs.publicKeyBase64}|${hs.timestamp}"
            val verified = expectedId == hs.offChatId && cryptoManager.verifySignature(
                hs.publicKeyBase64,
                canonical.toByteArray(StandardCharsets.UTF_8),
                hs.signatureBase64
            )
            if (!verified) {
                appendLog("Handshake rejected from ${session.deviceAddress}: invalid signature")
                runCatching { session.closeAction() }
                return
            }
            if (isContactBlockedCheck?.invoke(hs.offChatId) == true) {
                appendLog("Blocked peer ${hs.offChatId} rejected")
                runCatching { session.closeAction() }
                return
            }

            session.offChatId = hs.offChatId
            session.displayName = hs.displayName
            session.publicKeyBase64 = hs.publicKeyBase64

            val known = isKnownContactCheck?.invoke(hs.offChatId) == true
            if (known) {
                session.approved = true
                sessions[hs.offChatId] = session
                publishSessionLists()
                appendLog("Authenticated peer ${hs.displayName} (${hs.offChatId})")
                onPeerVerifiedListener?.invoke(hs.offChatId, hs.displayName, hs.publicKeyBase64, session.transport)
            } else {
                // Require user approval for unverified unknown nearby peer
                pendingApprovalMap[session.deviceAddress] = session
                publishSessionLists()
                appendLog("Incoming connection request from ${hs.displayName} (${hs.offChatId})")
            }
            return
        }

        val verifiedPeerId = session.offChatId ?: return
        if (!session.approved) return
        onEnvelopeReceivedListener?.invoke(verifiedPeerId, envelope)
    }

    private fun upsertDiscoveredPeer(peer: NearbyPeer) {
        _discoveredPeers.update { current ->
            val filtered = current.filterNot {
                it.deviceAddress == peer.deviceAddress && it.transport == peer.transport
            }
            (listOf(peer) + filtered).take(40)
        }
    }

    private fun updateDiscoveredState(
        address: String,
        transport: TransportType,
        state: DiscoveryConnectionState
    ) {
        _discoveredPeers.update { list ->
            list.map {
                if (it.deviceAddress == address && it.transport == transport) {
                    it.copy(connectionState = state)
                } else {
                    it
                }
            }
        }
    }

    private fun publishSessionLists() {
        _connectedPeers.value = sessions.values.map {
            NearbyPeer(
                deviceAddress = it.deviceAddress,
                offChatId = it.offChatId,
                displayName = it.displayName,
                transport = it.transport,
                signalStrengthDbm = null,
                connectionState = DiscoveryConnectionState.CONNECTED,
                publicKeyBase64 = it.publicKeyBase64
            )
        }
        _incomingRequests.value = pendingApprovalMap.values.map {
            NearbyPeer(
                deviceAddress = it.deviceAddress,
                offChatId = it.offChatId,
                displayName = it.displayName,
                transport = it.transport,
                signalStrengthDbm = null,
                connectionState = DiscoveryConnectionState.INCOMING_REQUEST,
                publicKeyBase64 = it.publicKeyBase64
            )
        }
    }

    private fun appendLog(entry: String) {
        _connectionLogs.update { current ->
            (listOf(entry) + current).take(25)
        }
    }

    companion object {
        const val KIND_HANDSHAKE = "HANDSHAKE"
        const val KIND_RELAY_PACKET = "RELAY_PACKET"
        const val KIND_CALL_CONTROL = "CALL_CONTROL"
        private const val FRAME_ENVELOPE: Byte = 0x01
        private const val FRAME_VOICE_PCM: Byte = 0x02
        private const val MAX_FRAME_BYTES = 8 * 1024 * 1024
    }
}
