package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.LegalDocumentType
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.navigation.CreateGroupRoute
import com.example.ui.navigation.GroupInfoRoute
import com.example.ui.navigation.LegalDocumentRoute
import com.example.ui.navigation.MainRoute
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.MyQrRoute
import com.example.ui.navigation.OnboardingRoute
import com.example.ui.navigation.PrivateChatRoute
import com.example.ui.navigation.QrScannerRoute
import com.example.ui.navigation.SettingsDetailRoute
import com.example.ui.navigation.SettingsSection
import com.example.ui.navigation.SubscriptionRoute
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.MyQrScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SettingsDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.OffChatTheme
import com.example.ui.viewmodel.OffChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialLegalDoc = parseLegalDeepLink(intent?.data?.host)
        setContent {
            val vm: OffChatViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            OffChatTheme(themeMode = settings.themeMode) {
                OffChatRootApp(vm = vm, initialLegalDoc = initialLegalDoc)
            }
        }
    }

    private fun parseLegalDeepLink(host: String?): LegalDocumentType? = when (host) {
        "privacy-policy" -> LegalDocumentType.PRIVACY_POLICY
        "terms-of-service" -> LegalDocumentType.TERMS_OF_SERVICE
        "delete-data" -> LegalDocumentType.DELETE_DATA
        "delete-account" -> LegalDocumentType.DELETE_ACCOUNT
        else -> null
    }
}

@Composable
fun OffChatRootApp(
    vm: OffChatViewModel,
    initialLegalDoc: LegalDocumentType? = null
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settingsLoaded by vm.settingsLoaded.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val approvedContacts by vm.approvedContacts.collectAsStateWithLifecycle()
    val blockedContacts by vm.blockedContacts.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val relayPackets by vm.relayPackets.collectAsStateWithLifecycle()
    val callLogs by vm.callLogs.collectAsStateWithLifecycle()
    val discoveredPeers by vm.discoveredPeers.collectAsStateWithLifecycle()
    val connectedPeers by vm.connectedPeers.collectAsStateWithLifecycle()
    val incomingRequests by vm.incomingRequests.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val bluetoothEnabled by vm.bluetoothEnabled.collectAsStateWithLifecycle()
    val wifiDirectEnabled by vm.wifiDirectEnabled.collectAsStateWithLifecycle()
    val connectionLogs by vm.connectionLogs.collectAsStateWithLifecycle()
    val activeCall by vm.activeCall.collectAsStateWithLifecycle()
    val isRecordingVoice by vm.isRecordingVoice.collectAsStateWithLifecycle()
    val playingVoiceMessageId by vm.playingVoiceMessageId.collectAsStateWithLifecycle()
    val subscriptionState by vm.subscriptionState.collectAsStateWithLifecycle()
    val productDetails by vm.productDetails.collectAsStateWithLifecycle()
    val billingMessage by vm.billingMessage.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearSnackbar()
    }

    if (!settingsLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    val startDestination: Any = remember {
        if (settings.onboardingComplete) MainRoute else OnboardingRoute
    }

    LaunchedEffect(initialLegalDoc) {
        if (initialLegalDoc != null) {
            navController.navigate(LegalDocumentRoute(initialLegalDoc.name))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable<OnboardingRoute> {
                OnboardingScreen(
                    generatedOffChatId = vm.myOffChatId,
                    onComplete = { name, status, avatarUri ->
                        vm.completeOnboarding(name, status, avatarUri)
                        navController.navigate(MainRoute) {
                            popUpTo<OnboardingRoute> { inclusive = true }
                        }
                    },
                    onPreviewSubscription = {
                        navController.navigate(SubscriptionRoute)
                    },
                    onOpenLegalDoc = { docType ->
                        navController.navigate(LegalDocumentRoute(docType.name))
                    }
                )
            }

            composable<MainRoute> {
                var selectedTab by rememberSaveable { mutableStateOf(MainTab.CHATS) }
                var chatSearchQuery by rememberSaveable { mutableStateOf("") }
                val searchResults by remember(chatSearchQuery) {
                    vm.searchMessages(chatSearchQuery)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                val totalUnread = remember(conversations) { conversations.filter { !it.isArchived }.sumOf { it.unreadCount } }
                val nearbyBadge = incomingRequests.size + connectedPeers.size

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        val badgeCount = when (tab) {
                                            MainTab.CHATS -> totalUnread
                                            MainTab.NEARBY -> nearbyBadge
                                            else -> 0
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            icon = {
                                                TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        val badgeCount = when (tab) {
                                            MainTab.CHATS -> totalUnread
                                            MainTab.NEARBY -> nearbyBadge
                                            else -> 0
                                        }
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            icon = {
                                                TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (selectedTab) {
                                    MainTab.CHATS -> ChatsScreen(
                                        conversations = conversations,
                                        contacts = contacts,
                                        connectedPeers = connectedPeers,
                                        searchResults = searchResults,
                                        searchQuery = chatSearchQuery,
                                        onSearchQueryChange = { chatSearchQuery = it },
                                        onOpenConversation = { convId ->
                                            navController.navigate(PrivateChatRoute(convId))
                                        },
                                        onStartChatWithContact = { contactId ->
                                            vm.openPrivateChat(contactId) { convId ->
                                                navController.navigate(PrivateChatRoute(convId))
                                            }
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) },
                                        onOpenQrScanner = { navController.navigate(QrScannerRoute) },
                                        onOpenSubscription = { navController.navigate(SubscriptionRoute) },
                                        onOpenNearby = { selectedTab = MainTab.NEARBY },
                                        onPinConversation = vm::setConversationPinned,
                                        onArchiveConversation = vm::setConversationArchived,
                                        onMuteConversation = vm::setConversationMuted,
                                        onDeleteConversation = vm::deleteConversation
                                    )

                                    MainTab.CONTACTS -> ContactsScreen(
                                        myOffChatId = vm.myOffChatId,
                                        contacts = contacts,
                                        connectedPeers = connectedPeers,
                                        computeFingerprint = vm::computeFingerprint,
                                        onOpenMyQr = { navController.navigate(MyQrRoute) },
                                        onOpenQrScanner = { navController.navigate(QrScannerRoute) },
                                        onAddManualContact = vm::addManualContact,
                                        onApproveContact = vm::approveContact,
                                        onSetBlocked = vm::setContactBlocked,
                                        onUpdateNickname = vm::updateContactNickname,
                                        onVerifyFingerprint = vm::verifyContactFingerprint,
                                        onDeleteContact = vm::deleteContact,
                                        onOpenChat = { contactId ->
                                            vm.openPrivateChat(contactId) { convId ->
                                                navController.navigate(PrivateChatRoute(convId))
                                            }
                                        },
                                        onStartCall = vm::startVoiceCall,
                                        onShowMessage = vm::showMessage
                                    )

                                    MainTab.NEARBY -> NearbyScreen(
                                        bluetoothEnabled = bluetoothEnabled,
                                        wifiDirectEnabled = wifiDirectEnabled,
                                        isScanning = isScanning,
                                        discoveredPeers = discoveredPeers,
                                        connectedPeers = connectedPeers,
                                        incomingRequests = incomingRequests,
                                        relayPackets = relayPackets,
                                        connectionLogs = connectionLogs,
                                        onStartScan = vm::startNearbyScan,
                                        onStopScan = vm::stopNearbyScan,
                                        onConnectPeer = vm::connectToPeer,
                                        onAcceptRequest = vm::acceptIncomingPeer,
                                        onRejectRequest = vm::rejectIncomingPeer,
                                        onDisconnectPeer = vm::disconnectPeer,
                                        onOpenChatWithPeer = { peerId ->
                                            vm.openPrivateChat(peerId) { convId ->
                                                navController.navigate(PrivateChatRoute(convId))
                                            }
                                        }
                                    )

                                    MainTab.CALLS -> CallsScreen(
                                        callLogs = callLogs,
                                        connectedPeers = connectedPeers,
                                        onStartCall = vm::startVoiceCall,
                                        onClearHistory = vm::clearCallHistory
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        userProfile = userProfile,
                                        myOffChatId = vm.myOffChatId,
                                        subscriptionState = subscriptionState,
                                        blockedCount = blockedContacts.size,
                                        connectedCount = connectedPeers.size,
                                        onOpenDetail = { section ->
                                            navController.navigate(SettingsDetailRoute(section.name))
                                        },
                                        onOpenMyQr = { navController.navigate(MyQrRoute) },
                                        onOpenSubscription = { navController.navigate(SubscriptionRoute) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            composable<PrivateChatRoute> { entry ->
                val route = entry.toRoute<PrivateChatRoute>()
                val conversation by remember(route.conversationId) {
                    vm.observeConversation(route.conversationId)
                }.collectAsStateWithLifecycle(initialValue = null)
                val messages by remember(route.conversationId) {
                    vm.observeMessages(route.conversationId)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                PrivateChatScreen(
                    conversation = conversation,
                    messages = messages,
                    contacts = contacts,
                    allConversations = conversations,
                    connectedPeers = connectedPeers,
                    isRecordingVoice = isRecordingVoice,
                    playingVoiceMessageId = playingVoiceMessageId,
                    onBack = { navController.popBackStack() },
                    onMarkRead = { vm.markConversationRead(route.conversationId) },
                    onSendText = { text, replyTo -> vm.sendTextMessage(route.conversationId, text, replyTo) },
                    onSendMedia = { type, uri -> vm.sendMediaMessage(route.conversationId, type, uri) },
                    onStartVoiceRecord = vm::startVoiceRecording,
                    onStopAndSendVoice = { discard -> vm.stopAndSendVoiceRecording(route.conversationId, discard) },
                    onToggleVoicePlay = vm::toggleVoicePlayback,
                    onEditMessage = vm::editMessage,
                    onDeleteMessage = vm::deleteMessage,
                    onToggleReaction = vm::toggleReaction,
                    onForwardMessage = vm::forwardMessage,
                    onUpdateDraft = { draft -> vm.updateDraft(route.conversationId, draft) },
                    onStartCall = vm::startVoiceCall,
                    onOpenGroupInfo = { groupId -> navController.navigate(GroupInfoRoute(groupId)) },
                    onShowMessage = vm::showMessage
                )
            }

            composable<CreateGroupRoute> {
                CreateGroupScreen(
                    contacts = approvedContacts,
                    onBack = { navController.popBackStack() },
                    onCreateGroup = { name, desc, memberIds, editAdmin, msgAdmin ->
                        vm.createGroup(name, desc, memberIds, editAdmin, msgAdmin) { groupId ->
                            navController.navigate(PrivateChatRoute(groupId)) {
                                popUpTo<CreateGroupRoute> { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable<GroupInfoRoute> { entry ->
                val route = entry.toRoute<GroupInfoRoute>()
                val group by remember(route.groupId) {
                    vm.observeGroup(route.groupId)
                }.collectAsStateWithLifecycle(initialValue = null)
                val members by remember(route.groupId) {
                    vm.observeGroupMembers(route.groupId)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                GroupInfoScreen(
                    myOffChatId = vm.myOffChatId,
                    group = group,
                    members = members,
                    contacts = contacts,
                    onBack = { navController.popBackStack() },
                    onUpdateGroup = { name, desc, editAdmin, msgAdmin, muted ->
                        vm.updateGroupDetails(route.groupId, name, desc, editAdmin, msgAdmin, muted)
                    },
                    onAddMember = { contactId -> vm.addGroupMember(route.groupId, contactId) },
                    onRemoveMember = { contactId -> vm.removeGroupMember(route.groupId, contactId) },
                    onToggleAdmin = { contactId, makeAdmin -> vm.toggleGroupAdmin(route.groupId, contactId, makeAdmin) },
                    onLeaveGroup = {
                        vm.leaveGroup(route.groupId) {
                            navController.popBackStack(MainRoute, inclusive = false)
                        }
                    },
                    onDeleteGroup = {
                        vm.deleteGroup(route.groupId) {
                            navController.popBackStack(MainRoute, inclusive = false)
                        }
                    }
                )
            }

            composable<MyQrRoute> {
                MyQrScreen(
                    displayName = userProfile?.displayName ?: "OffChat User",
                    offChatId = vm.myOffChatId,
                    safetyFingerprint = vm.mySafetyFingerprint,
                    buildQrUri = vm::buildMyQrUri,
                    onBack = { navController.popBackStack() },
                    onShowMessage = vm::showMessage
                )
            }

            composable<QrScannerRoute> {
                QrScannerScreen(
                    parsePairingCode = vm::parsePairingCode,
                    onApproveContact = { payload -> vm.approveQrContact(payload) },
                    onBack = { navController.popBackStack() },
                    onShowMessage = vm::showMessage
                )
            }

            composable<SubscriptionRoute> {
                SubscriptionScreen(
                    subscriptionState = subscriptionState,
                    productDetails = productDetails,
                    billingMessage = billingMessage,
                    onSelectSubscribe = vm::launchSubscription,
                    onRestorePurchases = vm::restorePurchases,
                    onManageSubscriptions = { productId -> vm.openManageSubscriptions(context, productId) },
                    onDismissBillingMessage = vm::clearBillingMessage,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<SettingsDetailRoute> { entry ->
                val route = entry.toRoute<SettingsDetailRoute>()
                val section = runCatching { SettingsSection.valueOf(route.sectionName) }
                    .getOrDefault(SettingsSection.ABOUT)
                SettingsDetailScreen(
                    section = section,
                    userProfile = userProfile,
                    myOffChatId = vm.myOffChatId,
                    myFingerprint = vm.mySafetyFingerprint,
                    isHardwareKeystoreBacked = vm.isHardwareKeystoreBacked,
                    settings = settings,
                    connectedPeers = connectedPeers,
                    blockedContacts = blockedContacts,
                    relayPackets = relayPackets,
                    onBack = { navController.popBackStack() },
                    onUpdateProfile = vm::updateProfile,
                    onSetReadReceipts = vm::setReadReceiptsEnabled,
                    onSetOnlinePresence = vm::setOnlinePresenceEnabled,
                    onSetNotifications = vm::setNotificationsEnabled,
                    onSetEnterToSend = vm::setEnterToSend,
                    onSetAutoDownloadWifiDirect = vm::setAutoDownloadWifiDirect,
                    onSetCompactDensity = vm::setCompactDensity,
                    onSetRelayForwarding = vm::setRelayForwardingEnabled,
                    onSetRelayStorageMb = vm::setRelayMaxStorageMb,
                    onSetRelayMaxHops = vm::setRelayMaxHops,
                    onSetRelayTtlHours = vm::setRelayTtlHours,
                    onSetBatterySaverScan = vm::setBatterySaverScanning,
                    onClearRelayCache = vm::clearTransitRelayCache,
                    onSetThemeMode = vm::setThemeMode,
                    onSetLanguage = vm::setLanguageCode,
                    onDisconnectPeer = vm::disconnectPeer,
                    onUnblockContact = { id -> vm.setContactBlocked(id, false) },
                    onRotateKeys = vm::rotateIdentityKeys,
                    onOpenLegalDoc = { docType ->
                        navController.navigate(LegalDocumentRoute(docType.name))
                    },
                    onSaveGithubPagesBaseUrl = vm::setGithubPagesBaseUrl,
                    onDeleteAllAppData = {
                        vm.deleteAllAppDataKeepIdentity()
                    },
                    onDeleteAccountAndIdentity = {
                        vm.deleteAccountAndAllData {
                            navController.navigate(OnboardingRoute) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onShowMessage = vm::showMessage
                )
            }

            composable<LegalDocumentRoute> { entry ->
                val route = entry.toRoute<LegalDocumentRoute>()
                var currentDocType by remember(route.docTypeName) {
                    mutableStateOf(
                        runCatching { LegalDocumentType.valueOf(route.docTypeName) }
                            .getOrDefault(LegalDocumentType.PRIVACY_POLICY)
                    )
                }
                LegalDocumentScreen(
                    docType = currentDocType,
                    myOffChatId = vm.myOffChatId,
                    isAuthenticated = settings.onboardingComplete,
                    githubPagesBaseUrl = settings.githubPagesBaseUrl,
                    onSaveGithubPagesBaseUrl = vm::setGithubPagesBaseUrl,
                    onBack = { navController.popBackStack() },
                    onSwitchDoc = { currentDocType = it },
                    onDeleteAllAppData = {
                        vm.deleteAllAppDataKeepIdentity()
                    },
                    onDeleteAccountAndIdentity = {
                        vm.deleteAccountAndAllData {
                            navController.navigate(OnboardingRoute) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onShowMessage = vm::showMessage
                )
            }
        }

        // Global incoming or active P2P voice call overlay
        activeCall?.let { call ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp)
            ) {
                ActiveCallOverlay(
                    call = call,
                    onAccept = vm::acceptIncomingCall,
                    onReject = vm::rejectIncomingCall,
                    onEnd = vm::endActiveCall,
                    onToggleMute = vm::toggleCallMute,
                    onToggleSpeaker = vm::toggleCallSpeaker
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    selected: Boolean,
    badgeCount: Int
) {
    val icon = when (tab) {
        MainTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        MainTab.CONTACTS -> if (selected) Icons.Filled.Contacts else Icons.Outlined.Contacts
        MainTab.NEARBY -> if (selected) Icons.Filled.Radar else Icons.Outlined.Radar
        MainTab.CALLS -> if (selected) Icons.Filled.Call else Icons.Outlined.Call
        MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    if (badgeCount > 0) {
        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
