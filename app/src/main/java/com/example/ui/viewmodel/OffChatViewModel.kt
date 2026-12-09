package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.OffChatApplication
import com.example.connectivity.ActiveCallSessionUi
import com.example.data.local.AppSettings
import com.example.data.local.CallLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GroupEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.MessageEntity
import com.example.data.local.RelayPacketEntity
import com.example.data.local.UserProfileEntity
import com.example.domain.model.MessageType
import com.example.domain.model.NearbyPeer
import com.example.domain.model.PairingQrPayload
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionStatusState
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OffChatViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as OffChatApplication).repository

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<AppSettings> = repo.preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val userProfile: StateFlow<UserProfileEntity?> = repo.userProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val contacts: StateFlow<List<ContactEntity>> = repo.contactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val approvedContacts: StateFlow<List<ContactEntity>> = repo.approvedContactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedContacts: StateFlow<List<ContactEntity>> = repo.blockedContactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = repo.conversationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groups: StateFlow<List<GroupEntity>> = repo.groupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val relayPackets: StateFlow<List<RelayPacketEntity>> = repo.relayPacketsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = repo.callLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val discoveredPeers: StateFlow<List<NearbyPeer>> = repo.connectionManager.discoveredPeers
    val connectedPeers: StateFlow<List<NearbyPeer>> = repo.connectionManager.connectedPeers
    val incomingRequests: StateFlow<List<NearbyPeer>> = repo.connectionManager.incomingRequests
    val isScanning: StateFlow<Boolean> = repo.connectionManager.isScanning
    val bluetoothAvailable: StateFlow<Boolean> = repo.connectionManager.bluetoothAvailable
    val bluetoothEnabled: StateFlow<Boolean> = repo.connectionManager.bluetoothEnabled
    val wifiDirectEnabled: StateFlow<Boolean> = repo.connectionManager.wifiDirectEnabled
    val connectionLogs: StateFlow<List<String>> = repo.connectionManager.connectionLogs

    val activeCall: StateFlow<ActiveCallSessionUi?> = repo.voiceCallManager.activeCall
    val isRecordingVoice: StateFlow<Boolean> = repo.voiceRecorderPlayer.isRecording
    val playingVoiceMessageId: StateFlow<String?> = repo.voiceRecorderPlayer.playingMessageId

    val subscriptionState: StateFlow<SubscriptionStatusState> = repo.billingManager.subscriptionState
    val productDetails = repo.billingManager.productDetails
    val billingMessage: StateFlow<String?> = repo.billingManager.billingMessage

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val myOffChatId: String get() = repo.cryptoManager.getOffChatId()
    val myPublicKeyBase64: String get() = repo.cryptoManager.getPublicKeyBase64()
    val mySafetyFingerprint: String get() = repo.cryptoManager.computeFingerprint(myPublicKeyBase64)
    val isHardwareKeystoreBacked: Boolean get() = repo.cryptoManager.isHardwareKeystoreBacked

    init {
        repo.billingManager.connectAndSync()
        viewModelScope.launch {
            repo.preferencesRepository.settingsFlow.collect {
                _settingsLoaded.value = true
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun observeConversation(id: String): Flow<ConversationEntity?> = repo.observeConversation(id)
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> = repo.observeMessages(conversationId)
    fun observeGroup(groupId: String): Flow<GroupEntity?> = repo.observeGroup(groupId)
    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>> = repo.observeGroupMembers(groupId)
    fun searchMessages(query: String): Flow<List<MessageEntity>> = repo.searchMessages(query)

    fun computeFingerprint(publicKeyBase64: String): String =
        if (publicKeyBase64.isBlank()) "No public key exchanged yet" else repo.cryptoManager.computeFingerprint(publicKeyBase64)

    fun completeOnboarding(displayName: String, statusMessage: String, avatarUri: String?) {
        viewModelScope.launch {
            repo.ensureLocalIdentity(displayName, statusMessage, avatarUri)
        }
    }

    fun updateProfile(displayName: String, statusMessage: String, avatarUri: String?) {
        viewModelScope.launch {
            repo.updateProfile(displayName, statusMessage, avatarUri)
            _snackbarMessage.value = "Profile updated"
        }
    }

    suspend fun buildMyQrUri(): String = repo.buildMyPairingQrUri()

    fun parsePairingCode(raw: String): Result<PairingQrPayload> = repo.parsePairingCode(raw)

    fun approveQrContact(payload: PairingQrPayload, nickname: String? = null) {
        viewModelScope.launch {
            repo.addContactFromPairing(payload, nickname, approved = true)
            _snackbarMessage.value = "Added ${payload.displayName}"
        }
    }

    fun addManualContact(offChatId: String, displayName: String, publicKeyBase64: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val res = repo.addManualContact(offChatId, displayName, publicKeyBase64)
            res.onSuccess {
                _snackbarMessage.value = "Contact saved"
                onSuccess()
            }.onFailure {
                _snackbarMessage.value = it.message ?: "Invalid contact details"
            }
        }
    }

    fun approveContact(id: String) = viewModelScope.launch { repo.approveContact(id) }
    fun setContactBlocked(id: String, blocked: Boolean) = viewModelScope.launch {
        repo.setContactBlocked(id, blocked)
        _snackbarMessage.value = if (blocked) "Contact blocked" else "Contact unblocked"
    }
    fun updateContactNickname(id: String, nickname: String?) = viewModelScope.launch {
        repo.updateContactNickname(id, nickname)
    }
    fun verifyContactFingerprint(id: String, verified: Boolean) = viewModelScope.launch {
        repo.verifyContactFingerprint(id, verified)
    }
    fun deleteContact(id: String) = viewModelScope.launch { repo.deleteContact(id) }

    fun openPrivateChat(contactId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val convId = repo.openOrCreatePrivateChat(contactId)
            onReady(convId)
        }
    }

    fun markConversationRead(conversationId: String) {
        viewModelScope.launch { repo.markConversationRead(conversationId) }
    }

    fun sendTextMessage(conversationId: String, text: String, replyTo: MessageEntity?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repo.sendMessage(
                conversationId = conversationId,
                type = MessageType.TEXT,
                text = trimmed,
                replyToMessage = replyTo
            )
        }
    }

    fun sendMediaMessage(conversationId: String, type: MessageType, uri: Uri, caption: String = "") {
        viewModelScope.launch {
            repo.sendMessage(
                conversationId = conversationId,
                type = type,
                text = caption,
                mediaUri = uri
            )
        }
    }

    fun startVoiceRecording() {
        val started = repo.voiceRecorderPlayer.startRecording()
        if (!started) {
            _snackbarMessage.value = "Unable to access microphone"
        }
    }

    fun stopAndSendVoiceRecording(conversationId: String, discard: Boolean = false) {
        val recorded = repo.voiceRecorderPlayer.stopRecording(discard) ?: return
        viewModelScope.launch {
            repo.sendMessage(
                conversationId = conversationId,
                type = MessageType.VOICE,
                text = "Voice message",
                mediaFile = recorded.first,
                voiceDurationMs = recorded.second
            )
        }
    }

    fun toggleVoicePlayback(messageId: String, uri: String) {
        repo.voiceRecorderPlayer.togglePlayback(messageId, uri)
    }

    fun editMessage(message: MessageEntity, newText: String) {
        viewModelScope.launch { repo.editOwnMessage(message, newText) }
    }

    fun deleteMessage(message: MessageEntity, forEveryone: Boolean) {
        viewModelScope.launch { repo.deleteMessage(message, forEveryone) }
    }

    fun toggleReaction(message: MessageEntity, emoji: String) {
        viewModelScope.launch { repo.toggleReaction(message, emoji) }
    }

    fun forwardMessage(message: MessageEntity, targetConversationId: String) {
        viewModelScope.launch {
            repo.forwardMessage(message, targetConversationId)
            _snackbarMessage.value = "Message forwarded"
        }
    }

    fun createGroup(
        name: String,
        description: String,
        memberIds: List<String>,
        onlyAdminsCanEdit: Boolean,
        onlyAdminsCanMessage: Boolean,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val id = repo.createGroup(name, description, memberIds, onlyAdminsCanEdit, onlyAdminsCanMessage)
            onCreated(id)
        }
    }

    fun addGroupMember(groupId: String, contactId: String) = viewModelScope.launch {
        repo.addGroupMember(groupId, contactId)
    }

    fun removeGroupMember(groupId: String, contactId: String) = viewModelScope.launch {
        repo.removeGroupMember(groupId, contactId)
    }

    fun toggleGroupAdmin(groupId: String, contactId: String, makeAdmin: Boolean) = viewModelScope.launch {
        repo.toggleGroupAdmin(groupId, contactId, makeAdmin)
    }

    fun updateGroupDetails(
        groupId: String,
        name: String,
        desc: String,
        onlyAdminsCanEdit: Boolean,
        onlyAdminsCanMessage: Boolean,
        isMuted: Boolean
    ) = viewModelScope.launch {
        repo.updateGroupDetails(groupId, name, desc, onlyAdminsCanEdit, onlyAdminsCanMessage, isMuted)
    }

    fun leaveGroup(groupId: String, onDone: () -> Unit) = viewModelScope.launch {
        repo.leaveGroup(groupId)
        onDone()
    }

    fun deleteGroup(groupId: String, onDone: () -> Unit) = viewModelScope.launch {
        repo.deleteGroup(groupId)
        onDone()
    }

    fun setConversationPinned(id: String, pinned: Boolean) = viewModelScope.launch {
        repo.setConversationPinned(id, pinned)
    }

    fun setConversationArchived(id: String, archived: Boolean) = viewModelScope.launch {
        repo.setConversationArchived(id, archived)
    }

    fun setConversationMuted(id: String, muted: Boolean) = viewModelScope.launch {
        repo.setConversationMuted(id, muted)
    }

    fun updateDraft(id: String, draft: String) = viewModelScope.launch {
        repo.updateDraft(id, draft)
    }

    fun deleteConversation(id: String) = viewModelScope.launch {
        repo.deleteConversation(id)
    }

    // Discovery & Connections
    fun startNearbyScan() {
        repo.connectionManager.startDiscovery(settings.value.batterySaverScanning)
    }

    fun stopNearbyScan() {
        repo.connectionManager.stopDiscovery()
    }

    fun connectToPeer(peer: NearbyPeer) {
        repo.connectionManager.connectToPeer(peer)
    }

    fun acceptIncomingPeer(peer: NearbyPeer) {
        repo.connectionManager.acceptIncomingRequest(peer)
    }

    fun rejectIncomingPeer(peer: NearbyPeer) {
        repo.connectionManager.rejectIncomingRequest(peer)
    }

    fun disconnectPeer(offChatIdOrAddress: String) {
        repo.connectionManager.disconnectPeer(offChatIdOrAddress)
    }

    // Calls
    fun startVoiceCall(peerId: String, peerName: String) {
        val res = repo.voiceCallManager.startOutgoingCall(peerId, peerName)
        res.onFailure {
            _snackbarMessage.value = it.message ?: "Unable to start call"
        }
    }

    fun acceptIncomingCall() = repo.voiceCallManager.acceptIncomingCall()
    fun rejectIncomingCall() = repo.voiceCallManager.rejectIncomingCall()
    fun endActiveCall() = repo.voiceCallManager.endActiveCall()
    fun toggleCallMute() = repo.voiceCallManager.toggleMute()
    fun toggleCallSpeaker() = repo.voiceCallManager.toggleSpeaker()
    fun clearCallHistory() = viewModelScope.launch { repo.clearCallHistory() }

    // Billing
    fun launchSubscription(activity: Activity, plan: SubscriptionPlan) {
        repo.billingManager.launchSubscriptionFlow(activity, plan)
    }

    fun restorePurchases() {
        repo.billingManager.queryActivePurchases()
    }

    fun openManageSubscriptions(context: Context, productId: String? = null) {
        repo.billingManager.openManageSubscriptions(context, productId)
    }

    fun clearBillingMessage() {
        repo.billingManager.clearMessage()
    }

    // Preferences & Security
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repo.preferencesRepository.setThemeMode(mode) }
    fun setLanguageCode(code: String) = viewModelScope.launch { repo.preferencesRepository.setLanguageCode(code) }
    fun setRelayForwardingEnabled(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setRelayForwardingEnabled(enabled) }
    fun setRelayMaxStorageMb(mb: Int) = viewModelScope.launch { repo.preferencesRepository.setRelayMaxStorageMb(mb) }
    fun setRelayMaxHops(hops: Int) = viewModelScope.launch { repo.preferencesRepository.setRelayMaxHops(hops) }
    fun setRelayTtlHours(hours: Int) = viewModelScope.launch { repo.preferencesRepository.setRelayTtlHours(hours) }
    fun setReadReceiptsEnabled(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setReadReceiptsEnabled(enabled) }
    fun setOnlinePresenceEnabled(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setOnlinePresenceEnabled(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setNotificationsEnabled(enabled) }
    fun setEnterToSend(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setEnterToSend(enabled) }
    fun setAutoDownloadWifiDirect(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setAutoDownloadWifiDirect(enabled) }
    fun setCompactDensity(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setCompactDensity(enabled) }
    fun setBatterySaverScanning(enabled: Boolean) = viewModelScope.launch { repo.preferencesRepository.setBatterySaverScanning(enabled) }
    fun setGithubPagesBaseUrl(url: String) = viewModelScope.launch {
        val raw = url.trim()
        if (raw.isEmpty()) {
            repo.preferencesRepository.setGithubPagesBaseUrl("")
            _snackbarMessage.value = "GitHub URL cleared"
            return@launch
        }
        val normalized = com.example.domain.model.LegalConfig.normalizeToGithubPagesBaseUrl(raw)
        if (normalized.isEmpty()) {
            _snackbarMessage.value = "Enter a valid GitHub repo or Pages URL (e.g. https://github.com/username/offchat)"
            return@launch
        }
        repo.preferencesRepository.setGithubPagesBaseUrl(normalized)
        _snackbarMessage.value = "Saved GitHub Pages URL: $normalized"
    }

    fun clearTransitRelayCache() = viewModelScope.launch {
        repo.clearTransitRelayCache()
        _snackbarMessage.value = "Relay cache cleared"
    }

    fun rotateIdentityKeys() = viewModelScope.launch {
        repo.cryptoManager.rotateIdentityKeys()
        val current = userProfile.value
        repo.ensureLocalIdentity(
            displayName = current?.displayName ?: "OffChat User",
            statusMessage = current?.statusMessage ?: "Available offline",
            avatarUri = current?.avatarUri
        )
        _snackbarMessage.value = "New cryptographic identity keys generated"
    }

    fun deleteAllAppDataKeepIdentity(onComplete: () -> Unit = {}) = viewModelScope.launch {
        repo.deleteAllAppDataKeepIdentity()
        _snackbarMessage.value = "All messages, media, call logs, and relay data deleted"
        onComplete()
    }

    fun deleteAccountAndAllData(onComplete: () -> Unit = {}) = viewModelScope.launch {
        repo.deleteAccountAndAllData()
        _snackbarMessage.value = "Local account, cryptographic identity, and all app data deleted"
        onComplete()
    }
}
