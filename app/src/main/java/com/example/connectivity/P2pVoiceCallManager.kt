package com.example.connectivity

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.example.data.local.CallLogDao
import com.example.data.local.CallLogEntity
import com.example.domain.model.CallControlContent
import com.example.domain.model.CallDirection
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.LiveCallState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

data class ActiveCallSessionUi(
    val callId: String,
    val peerId: String,
    val peerName: String,
    val transport: TransportType,
    val state: LiveCallState,
    val direction: CallDirection,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val durationSeconds: Long = 0L,
    val statusMessage: String = ""
)

class P2pVoiceCallManager(
    private val context: Context,
    private val cryptoManager: CryptoManager,
    private val connectionManager: PeerConnectionManager,
    private val callLogDao: CallLogDao,
    private val getDisplayName: suspend () -> String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _activeCall = MutableStateFlow<ActiveCallSessionUi?>(null)
    val activeCall: StateFlow<ActiveCallSessionUi?> = _activeCall.asStateFlow()

    private var captureJob: Job? = null
    private var timerJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var audioRecord: AudioRecord? = null

    fun bind() {
        connectionManager.onVoiceFrameReceivedListener = { fromPeerId, pcmBytes ->
            val current = _activeCall.value
            if (current != null && current.state == LiveCallState.ACTIVE && current.peerId == fromPeerId) {
                audioTrack?.write(pcmBytes, 0, pcmBytes.size)
            }
        }
    }

    suspend fun handleCallControlEnvelope(fromPeerId: String, payloadJson: String) {
        val signal = runCatching {
            json.decodeFromString(CallControlContent.serializer(), payloadJson)
        }.getOrNull() ?: return

        when (signal.signal) {
            "OFFER" -> {
                if (_activeCall.value != null) {
                    sendSignal(fromPeerId, signal.callId, "REJECT")
                    return
                }
                val transport = connectionManager.getPeerTransport(fromPeerId)
                _activeCall.value = ActiveCallSessionUi(
                    callId = signal.callId,
                    peerId = fromPeerId,
                    peerName = signal.callerName,
                    transport = transport,
                    state = LiveCallState.INCOMING_RINGING,
                    direction = CallDirection.INCOMING,
                    statusMessage = "Incoming P2P voice call"
                )
            }
            "ACCEPT" -> {
                val current = _activeCall.value
                if (current != null && current.callId == signal.callId) {
                    beginActiveAudioStream(current)
                }
            }
            "REJECT" -> {
                val current = _activeCall.value
                if (current != null && current.callId == signal.callId) {
                    finishCall(CallStatus.DECLINED, "Call declined")
                }
            }
            "END" -> {
                val current = _activeCall.value
                if (current != null && current.callId == signal.callId) {
                    val status = if (current.state == LiveCallState.ACTIVE) CallStatus.COMPLETED else CallStatus.MISSED
                    finishCall(status, "Call ended by peer")
                }
            }
        }
    }

    fun startOutgoingCall(peerId: String, peerName: String): Result<Unit> {
        if (!PermissionHelper.hasAudioPermission(context)) {
            return Result.failure(IllegalStateException("Microphone permission is required for voice calls."))
        }
        if (!connectionManager.isPeerDirectlyConnected(peerId)) {
            return Result.failure(
                IllegalStateException("Real-time voice calls require an active direct Bluetooth or Wi-Fi Direct connection.")
            )
        }
        if (_activeCall.value != null) {
            return Result.failure(IllegalStateException("Another call is already active."))
        }

        val callId = UUID.randomUUID().toString()
        val transport = connectionManager.getPeerTransport(peerId)
        _activeCall.value = ActiveCallSessionUi(
            callId = callId,
            peerId = peerId,
            peerName = peerName,
            transport = transport,
            state = LiveCallState.OUTGOING_RINGING,
            direction = CallDirection.OUTGOING,
            statusMessage = "Calling over ${transport.name.replace('_', ' ')}..."
        )

        scope.launch {
            val sent = sendSignal(peerId, callId, "OFFER")
            if (!sent) {
                finishCall(CallStatus.FAILED, "Peer connection lost")
            }
        }
        return Result.success(Unit)
    }

    fun acceptIncomingCall() {
        val current = _activeCall.value ?: return
        if (current.state != LiveCallState.INCOMING_RINGING) return
        if (!PermissionHelper.hasAudioPermission(context)) {
            rejectIncomingCall()
            return
        }
        scope.launch {
            sendSignal(current.peerId, current.callId, "ACCEPT")
            beginActiveAudioStream(current)
        }
    }

    fun rejectIncomingCall() {
        val current = _activeCall.value ?: return
        scope.launch {
            sendSignal(current.peerId, current.callId, "REJECT")
            finishCall(CallStatus.DECLINED, "Declined")
        }
    }

    fun endActiveCall() {
        val current = _activeCall.value ?: return
        scope.launch {
            sendSignal(current.peerId, current.callId, "END")
            val finalStatus = if (current.state == LiveCallState.ACTIVE) CallStatus.COMPLETED else CallStatus.MISSED
            finishCall(finalStatus, "Call ended")
        }
    }

    fun toggleMute() {
        val current = _activeCall.value ?: return
        _activeCall.value = current.copy(isMuted = !current.isMuted)
    }

    fun toggleSpeaker() {
        val current = _activeCall.value ?: return
        val next = !current.isSpeakerOn
        @Suppress("DEPRECATION")
        audioManager?.isSpeakerphoneOn = next
        _activeCall.value = current.copy(isSpeakerOn = next)
    }

    @SuppressLint("MissingPermission")
    private fun beginActiveAudioStream(session: ActiveCallSessionUi) {
        _activeCall.value = session.copy(
            state = LiveCallState.ACTIVE,
            statusMessage = "Encrypted P2P Voice Active"
        )

        val minPlayBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_BYTES)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(minPlayBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build().apply { play() }

        val minRecBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_BYTES)

        if (PermissionHelper.hasAudioPermission(context)) {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf
            )
        }

        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _activeCall.value?.state == LiveCallState.ACTIVE) {
                delay(1000L)
                _activeCall.value = _activeCall.value?.let {
                    it.copy(durationSeconds = it.durationSeconds + 1)
                }
            }
        }

        captureJob?.cancel()
        captureJob = scope.launch(Dispatchers.IO) {
            val rec = audioRecord ?: return@launch
            runCatching { rec.startRecording() }.onFailure { return@launch }
            val buf = ByteArray(FRAME_BYTES)
            while (isActive && _activeCall.value?.state == LiveCallState.ACTIVE) {
                val read = rec.read(buf, 0, buf.size)
                if (read > 0 && _activeCall.value?.isMuted == false) {
                    val sent = connectionManager.sendVoiceFrame(session.peerId, buf.copyOf(read))
                    if (!sent) {
                        finishCall(CallStatus.FAILED, "Connection dropped")
                        break
                    }
                }
            }
        }
    }

    private suspend fun finishCall(status: CallStatus, reason: String) {
        val current = _activeCall.value
        captureJob?.cancel()
        timerJob?.cancel()
        runCatching { audioRecord?.stop(); audioRecord?.release() }
        runCatching { audioTrack?.stop(); audioTrack?.release() }
        audioRecord = null
        audioTrack = null

        if (current != null) {
            callLogDao.insertCallLog(
                CallLogEntity(
                    id = current.callId,
                    peerId = current.peerId,
                    peerName = current.peerName,
                    callType = CallType.VOICE,
                    direction = current.direction,
                    callStatus = status,
                    transportUsed = current.transport,
                    durationSeconds = current.durationSeconds,
                    timestamp = System.currentTimeMillis()
                )
            )
            _activeCall.value = current.copy(state = LiveCallState.ENDED, statusMessage = reason)
            delay(1200L)
        }
        _activeCall.value = null
    }

    private suspend fun sendSignal(peerId: String, callId: String, signalType: String): Boolean {
        val payload = CallControlContent(
            callId = callId,
            callerId = cryptoManager.getOffChatId(),
            callerName = getDisplayName(),
            calleeId = peerId,
            signal = signalType,
            timestamp = System.currentTimeMillis()
        )
        return connectionManager.sendEnvelope(
            peerId,
            WireEnvelope(
                kind = PeerConnectionManager.KIND_CALL_CONTROL,
                payloadJson = json.encodeToString(CallControlContent.serializer(), payload)
            )
        )
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val FRAME_BYTES = 1280 // 40ms @ 16kHz 16-bit mono
    }
}
