package com.example.ui.navigation

import kotlinx.serialization.Serializable

enum class MainTab(val label: String) {
    CHATS("Chats"),
    CONTACTS("Contacts"),
    NEARBY("Nearby"),
    CALLS("Calls"),
    SETTINGS("Settings")
}

enum class SettingsSection(val title: String) {
    ACCOUNT("Account & Profile"),
    PRIVACY("Privacy"),
    SECURITY("Security & Encryption"),
    NOTIFICATIONS("Notifications"),
    CHAT_SETTINGS("Chat Settings"),
    DATA_STORAGE("Data & Relay Storage"),
    THEME("Theme & Appearance"),
    LANGUAGE("Language"),
    CONNECTED_DEVICES("Connected Devices"),
    BLOCKED_CONTACTS("Blocked Contacts"),
    LEGAL_PRIVACY("Legal, Privacy & Data Deletion"),
    HELP_SUPPORT("Help & Support"),
    ABOUT("About OffChat")
}

@Serializable
object OnboardingRoute

@Serializable
object MainRoute

@Serializable
data class PrivateChatRoute(val conversationId: String)

@Serializable
data class GroupInfoRoute(val groupId: String)

@Serializable
object CreateGroupRoute

@Serializable
object QrScannerRoute

@Serializable
object MyQrRoute

@Serializable
object SubscriptionRoute

@Serializable
data class SettingsDetailRoute(val sectionName: String)

@Serializable
data class LegalDocumentRoute(val docTypeName: String)
