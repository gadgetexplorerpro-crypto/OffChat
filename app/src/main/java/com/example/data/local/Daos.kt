package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.domain.model.GroupRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.TransportType
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile LIMIT 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun deleteAllProfiles()
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY isApproved ASC, COALESCE(NULLIF(nickname, ''), displayName) ASC")
    fun observeAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isApproved = 1 AND isBlocked = 0 ORDER BY COALESCE(NULLIF(nickname, ''), displayName) ASC")
    fun observeApprovedContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isBlocked = 1 ORDER BY displayName ASC")
    fun observeBlockedContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE offChatId = :id LIMIT 1")
    suspend fun getContactById(id: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE offChatId = :id LIMIT 1")
    fun observeContact(id: String): Flow<ContactEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity)

    @Query("UPDATE contacts SET isApproved = :approved WHERE offChatId = :id")
    suspend fun setApproved(id: String, approved: Boolean)

    @Query("UPDATE contacts SET isBlocked = :blocked WHERE offChatId = :id")
    suspend fun setBlocked(id: String, blocked: Boolean)

    @Query("UPDATE contacts SET nickname = :nickname WHERE offChatId = :id")
    suspend fun updateNickname(id: String, nickname: String?)

    @Query("UPDATE contacts SET verifiedFingerprint = :verified WHERE offChatId = :id")
    suspend fun setVerifiedFingerprint(id: String, verified: Boolean)

    @Query("UPDATE contacts SET lastSeenTransport = :transport, lastConnectedAt = :timestamp WHERE offChatId = :id")
    suspend fun updateLastConnected(id: String, transport: TransportType, timestamp: Long)

    @Query("DELETE FROM contacts WHERE offChatId = :id")
    suspend fun deleteContact(id: String)

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, lastMessageTimestamp DESC")
    fun observeAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    fun observeConversation(id: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE id = :id")
    suspend fun clearUnread(id: String)

    @Query("UPDATE conversations SET unreadCount = unreadCount + 1 WHERE id = :id")
    suspend fun incrementUnread(id: String)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE conversations SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    @Query("UPDATE conversations SET isMuted = :muted WHERE id = :id")
    suspend fun setMuted(id: String, muted: Boolean)

    @Query("UPDATE conversations SET draftText = :draft WHERE id = :id")
    suspend fun updateDraft(id: String, draft: String)

    @Query("UPDATE conversations SET title = :title, avatarUri = :avatarUri WHERE id = :id")
    suspend fun updateTitleAndAvatar(id: String, title: String, avatarUri: String?)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE textContent LIKE '%' || :query || '%' AND isDeleted = 0 ORDER BY timestamp DESC LIMIT 50")
    fun searchAllMessages(query: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessageIgnore(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Query("UPDATE messages SET status = :status, hopCount = :hopCount, relayPathJson = :relayPathJson WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: MessageStatus, hopCount: Int, relayPathJson: String)

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateStatusOnly(messageId: String, status: MessageStatus)

    @Query("UPDATE messages SET textContent = :newText, isEdited = 1 WHERE id = :messageId")
    suspend fun editMessageText(messageId: String, newText: String)

    @Query("UPDATE messages SET textContent = 'Message deleted', isDeleted = 1, mediaUri = NULL WHERE id = :messageId")
    suspend fun markDeleted(messageId: String)

    @Query("UPDATE messages SET reactionsJson = :reactionsJson WHERE id = :messageId")
    suspend fun updateReactions(messageId: String, reactionsJson: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteConversationMessages(conversationId: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("SELECT COUNT(*) FROM messages")
    suspend fun countAllMessages(): Int

    @Query("DELETE FROM messages")
    suspend fun deleteAllMessages()
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups ORDER BY createdAt DESC")
    fun observeAllGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE id = :groupId LIMIT 1")
    fun observeGroup(groupId: String): Flow<GroupEntity?>

    @Query("SELECT * FROM groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: GroupEntity)

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Query("DELETE FROM groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: String)

    @Query("SELECT * FROM group_members WHERE groupId = :groupId ORDER BY role ASC, joinedAt ASC")
    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>>

    @Query("SELECT * FROM group_members WHERE groupId = :groupId")
    suspend fun getGroupMembersOnce(groupId: String): List<GroupMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: GroupMemberEntity)

    @Query("UPDATE group_members SET role = :role WHERE groupId = :groupId AND contactId = :contactId")
    suspend fun updateMemberRole(groupId: String, contactId: String, role: GroupRole)

    @Query("DELETE FROM group_members WHERE groupId = :groupId AND contactId = :contactId")
    suspend fun removeMember(groupId: String, contactId: String)

    @Query("DELETE FROM group_members WHERE groupId = :groupId")
    suspend fun removeAllMembers(groupId: String)

    @Query("DELETE FROM group_members")
    suspend fun deleteAllGroupMembers()

    @Query("DELETE FROM groups")
    suspend fun deleteAllGroups()
}

@Dao
interface RelayPacketDao {
    @Query("SELECT * FROM relay_packets ORDER BY createdAt ASC")
    fun observeAllPackets(): Flow<List<RelayPacketEntity>>

    @Query("SELECT * FROM relay_packets WHERE packetId = :packetId LIMIT 1")
    suspend fun getByPacketId(packetId: String): RelayPacketEntity?

    @Query("SELECT * FROM relay_packets WHERE expiresAt > :now ORDER BY isLocalOutbound DESC, retryCount ASC, createdAt ASC")
    suspend fun getActivePackets(now: Long): List<RelayPacketEntity>

    @Query("SELECT COALESCE(SUM(payloadSizeBytes), 0) FROM relay_packets")
    suspend fun totalBytesStored(): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(packet: RelayPacketEntity): Long

    @Query("UPDATE relay_packets SET retryCount = retryCount + 1, lastAttemptAt = :attemptAt, nextRetryAt = :nextAt WHERE packetId = :packetId")
    suspend fun markAttempt(packetId: String, attemptAt: Long, nextAt: Long)

    @Query("DELETE FROM relay_packets WHERE packetId = :packetId")
    suspend fun deletePacket(packetId: String)

    @Query("DELETE FROM relay_packets WHERE messageId = :messageId AND isLocalOutbound = 1")
    suspend fun deleteLocalOutboundByMessageId(messageId: String)

    @Query("DELETE FROM relay_packets WHERE expiresAt <= :now")
    suspend fun deleteExpired(now: Long): Int

    @Query("DELETE FROM relay_packets WHERE packetId IN (SELECT packetId FROM relay_packets WHERE isLocalOutbound = 0 ORDER BY createdAt ASC LIMIT :count)")
    suspend fun evictOldestRelayPackets(count: Int)

    @Query("DELETE FROM relay_packets WHERE isLocalOutbound = 0")
    suspend fun clearTransitRelayCache()

    @Query("DELETE FROM relay_packets")
    suspend fun deleteAllPackets()
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeAllCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(callLog: CallLogEntity)

    @Query("DELETE FROM call_logs")
    suspend fun clearCallHistory()
}
