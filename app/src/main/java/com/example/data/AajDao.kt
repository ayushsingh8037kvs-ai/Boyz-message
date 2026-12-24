package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AajDao {

    // User Profile
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    // Contacts & Friends (strictly Aaj Chat app users only)
    @Query("SELECT * FROM contacts WHERE hasInstalledApp = 1 ORDER BY isFriend DESC, isFavorite DESC, displayName ASC")
    fun observeAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isFriend = 1 AND hasInstalledApp = 1 ORDER BY isFavorite DESC, displayName ASC")
    fun observeFriends(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE id = :id")
    suspend fun getContactById(id: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE LOWER(personalId) = LOWER(:personalId) AND hasInstalledApp = 1 LIMIT 1")
    suspend fun getContactByPersonalId(personalId: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE LOWER(displayName) = LOWER(:displayName) AND hasInstalledApp = 1 LIMIT 1")
    suspend fun getContactByDisplayName(displayName: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(contacts: List<ContactEntity>)

    @Query("UPDATE contacts SET isFriend = :isFriend WHERE id = :contactId AND hasInstalledApp = 1")
    suspend fun updateFriendStatus(contactId: String, isFriend: Boolean)

    @Query("UPDATE contacts SET isFavorite = :isFavorite WHERE id = :contactId")
    suspend fun updateContactFavorite(contactId: String, isFavorite: Boolean)

    // Conversations (Direct, Group, Community Channel)
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, lastMessageTimestamp DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE communityId = :communityId ORDER BY type DESC, lastMessageTimestamp DESC")
    fun observeCommunityChannels(communityId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    fun observeConversation(id: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE contactId = :contactId AND type = 'DIRECT' LIMIT 1")
    suspend fun getDirectConversationForContact(contactId: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationOnce(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversations(conversations: List<ConversationEntity>)

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE id = :conversationId")
    suspend fun clearUnreadCount(conversationId: String)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :conversationId")
    suspend fun updatePinned(conversationId: String, pinned: Boolean)

    @Query("UPDATE conversations SET isMuted = :muted WHERE id = :conversationId")
    suspend fun updateMuted(conversationId: String, muted: Boolean)

    @Query("UPDATE conversations SET isFavorite = :favorite WHERE id = :conversationId")
    suspend fun updateConversationFavorite(conversationId: String, favorite: Boolean)

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: String)

    // Encrypted Messages
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("UPDATE messages SET reactionEmoji = :emoji WHERE id = :messageId")
    suspend fun updateMessageReaction(messageId: String, emoji: String?)

    @Query("UPDATE messages SET deliveryStatus = :status WHERE id = :messageId")
    suspend fun updateMessageDeliveryStatus(messageId: String, status: String)

    @Query("UPDATE messages SET deliveryStatus = 'READ' WHERE conversationId = :conversationId AND isFromMe = 1 AND deliveryStatus != 'READ'")
    suspend fun markOutgoingMessagesRead(conversationId: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    // Status Updates
    @Query("SELECT * FROM status_updates ORDER BY isMine DESC, timestamp DESC")
    fun observeStatuses(): Flow<List<StatusUpdateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatus(status: StatusUpdateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatuses(statuses: List<StatusUpdateEntity>)

    @Query("UPDATE status_updates SET isViewed = 1, viewCount = viewCount + 1 WHERE id = :statusId")
    suspend fun markStatusViewed(statusId: String)

    @Query("SELECT * FROM status_updates WHERE id = :statusId LIMIT 1")
    suspend fun getStatusById(statusId: String): StatusUpdateEntity?

    @Query("DELETE FROM status_updates WHERE id = :statusId")
    suspend fun deleteStatus(statusId: String)

    // Communities
    @Query("SELECT * FROM communities ORDER BY isJoined DESC, memberCount DESC")
    fun observeCommunities(): Flow<List<CommunityEntity>>

    @Query("SELECT * FROM communities WHERE id = :id")
    fun observeCommunity(id: String): Flow<CommunityEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunity(community: CommunityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunities(communities: List<CommunityEntity>)

    @Query("UPDATE communities SET isJoined = :joined, memberCount = CASE WHEN :joined THEN memberCount + 1 ELSE MAX(1, memberCount - 1) END WHERE id = :communityId")
    suspend fun setCommunityJoined(communityId: String, joined: Boolean)

    @Query("UPDATE communities SET announcementText = :text WHERE id = :communityId")
    suspend fun updateCommunityAnnouncement(communityId: String, text: String)

    // Call Logs
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLogs(logs: List<CallLogEntity>)

    @Query("DELETE FROM call_logs")
    suspend fun clearCallLogs()
}
