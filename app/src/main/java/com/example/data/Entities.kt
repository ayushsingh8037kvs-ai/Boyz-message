package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val personalId: String,
    val displayName: String,
    val identityType: String, // "GUEST" or "GOOGLE"
    val email: String = "",
    val bio: String = "Hey there! Using Vaibhav Calling Simulator privately.",
    val statusMood: String = "Available",
    val avatarUri: String? = null,
    val publicKeyFingerprint: String,
    val onboardingComplete: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    val personalId: String,
    val displayName: String,
    val username: String,
    val bio: String = "Vaibhav Calling Simulator friend",
    val avatarColorHex: String = "#006B5E",
    val isOnline: Boolean = false,
    val isFriend: Boolean = false,
    val isFavorite: Boolean = false,
    val hasInstalledApp: Boolean = true,
    val lastSeenText: String = "Added on Vaibhav Calling Simulator",
    val publicKeyHash: String,
    val safetyNumber: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String, // "DIRECT", "GROUP", "COMMUNITY_CHANNEL"
    val contactId: String? = null,
    val communityId: String? = null,
    val avatarColorHex: String = "#006B5E",
    val memberIdsCsv: String = "",
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isFavorite: Boolean = false,
    val isE2eeEnabled: Boolean = true,
    val lastMessagePreview: String = "",
    val lastMessageTimestamp: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val description: String = ""
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val isFromMe: Boolean,
    val cipherTextBase64: String,
    val ivBase64: String,
    val isEncrypted: Boolean = true,
    val mediaUri: String? = null,
    val mediaType: String? = null, // "IMAGE", "VOICE", null
    val reactionEmoji: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val deliveryStatus: String = "READ" // "SENT", "DELIVERED", "READ"
)

@Entity(tableName = "status_updates")
data class StatusUpdateEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorName: String,
    val authorPersonalId: String,
    val avatarColorHex: String = "#006B5E",
    val isMine: Boolean = false,
    val caption: String,
    val backgroundColorHex: String = "#0B3D36",
    val drawableResName: String? = null,
    val mediaUri: String? = null,
    val isViewed: Boolean = false,
    val viewCount: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "communities")
data class CommunityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val bannerResName: String? = "img_community_banner",
    val memberCount: Int = 1,
    val isJoined: Boolean = true,
    val ownerPersonalId: String,
    val announcementText: String = "",
    val avatarColorHex: String = "#006B5E",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val id: String,
    val contactId: String,
    val contactName: String,
    val contactPersonalId: String,
    val avatarColorHex: String = "#006B5E",
    val callType: String, // "VIDEO" or "VOICE"
    val direction: String, // "OUTGOING", "INCOMING", "MISSED"
    val durationSeconds: Int = 0,
    val isEncrypted: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)
