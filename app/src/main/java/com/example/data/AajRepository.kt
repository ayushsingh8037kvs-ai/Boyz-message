package com.example.data

import com.example.crypto.EncryptionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

data class DecryptedMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val isFromMe: Boolean,
    val text: String,
    val cipherTextBase64: String,
    val ivBase64: String,
    val isEncrypted: Boolean,
    val mediaUri: String?,
    val mediaType: String?,
    val reactionEmoji: String?,
    val timestamp: Long,
    val deliveryStatus: String
)

class AajRepository(
    private val dao: AajDao,
    val encryption: EncryptionManager,
    val preferencesManager: PreferencesManager
) {
    val profileFlow: Flow<UserProfileEntity?> = dao.observeProfile()
    val contactsFlow: Flow<List<ContactEntity>> = dao.observeAllContacts()
    val friendsFlow: Flow<List<ContactEntity>> = dao.observeFriends()
    val conversationsFlow: Flow<List<ConversationEntity>> = dao.observeConversations()
    val statusesFlow: Flow<List<StatusUpdateEntity>> = dao.observeStatuses()
    val communitiesFlow: Flow<List<CommunityEntity>> = dao.observeCommunities()
    val callLogsFlow: Flow<List<CallLogEntity>> = dao.observeCallLogs()
    val privacyPrefsFlow: Flow<PrivacyPreferences> = preferencesManager.preferences

    fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
        dao.observeConversation(conversationId)

    fun observeCommunity(communityId: String): Flow<CommunityEntity?> =
        dao.observeCommunity(communityId)

    fun observeCommunityChannels(communityId: String): Flow<List<ConversationEntity>> =
        dao.observeCommunityChannels(communityId)

    fun observeDecryptedMessages(conversationId: String): Flow<List<DecryptedMessage>> =
        dao.observeMessages(conversationId).map { list ->
            list.map { entity ->
                val decrypted = if (entity.isEncrypted) {
                    encryption.decrypt(entity.cipherTextBase64, entity.ivBase64, entity.conversationId)
                } else {
                    entity.cipherTextBase64
                }
                DecryptedMessage(
                    id = entity.id,
                    conversationId = entity.conversationId,
                    senderId = entity.senderId,
                    senderName = entity.senderName,
                    isFromMe = entity.isFromMe,
                    text = decrypted,
                    cipherTextBase64 = entity.cipherTextBase64,
                    ivBase64 = entity.ivBase64,
                    isEncrypted = entity.isEncrypted,
                    mediaUri = entity.mediaUri,
                    mediaType = entity.mediaType,
                    reactionEmoji = entity.reactionEmoji,
                    timestamp = entity.timestamp,
                    deliveryStatus = entity.deliveryStatus
                )
            }
        }.flowOn(Dispatchers.Default)

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        val fingerprint = encryption.getOrCreateIdentityFingerprint()
        val existingProfile = dao.getProfileOnce()
        val profile = if (existingProfile == null) {
            val newProfile = UserProfileEntity(
                id = 1,
                personalId = encryption.generatePersonalId(),
                displayName = "You",
                identityType = "GUEST",
                bio = "Private & encrypted on Vaibhav Calling Simulator",
                statusMood = "Available",
                publicKeyFingerprint = fingerprint,
                onboardingComplete = false
            )
            dao.upsertProfile(newProfile)
            newProfile
        } else {
            existingProfile
        }

        val existingCommunities = dao.observeCommunities().first()
        if (existingCommunities.isEmpty()) {
            seedStarterCommunities(profile)
        }
    }

    private suspend fun seedStarterCommunities(profile: UserProfileEntity) {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val communities = listOf(
            CommunityEntity(
                id = "comm_builders",
                name = "Aaj Privacy Circle",
                description = "A calm space for private announcements and encrypted group rooms.",
                bannerResName = "img_community_banner",
                memberCount = 1,
                isJoined = true,
                ownerPersonalId = profile.personalId,
                announcementText = "Welcome! Add friends by name or Personal ID code to start encrypted chats and groups.",
                avatarColorHex = "#006B5E",
                createdAt = now - 2 * hour
            )
        )
        dao.upsertCommunities(communities)
    }

    suspend fun completeOnboarding(
        identityType: String,
        displayName: String,
        email: String = ""
    ) = withContext(Dispatchers.IO) {
        val current = dao.getProfileOnce() ?: return@withContext
        val cleanName = displayName.trim().ifBlank {
            if (identityType == "GOOGLE" && email.contains("@")) {
                email.substringBefore("@").replaceFirstChar { it.uppercase() }
            } else {
                "Guest"
            }
        }
        dao.upsertProfile(
            current.copy(
                displayName = cleanName,
                identityType = identityType,
                email = email.trim(),
                onboardingComplete = true
            )
        )
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        statusMood: String,
        avatarUri: String?,
        identityType: String? = null,
        email: String? = null
    ) = withContext(Dispatchers.IO) {
        val current = dao.getProfileOnce() ?: return@withContext
        dao.upsertProfile(
            current.copy(
                displayName = displayName.trim().ifBlank { current.displayName },
                bio = bio.trim(),
                statusMood = statusMood.trim().ifBlank { "Available" },
                avatarUri = avatarUri,
                identityType = identityType ?: current.identityType,
                email = email ?: current.email
            )
        )
    }

    suspend fun regeneratePersonalId(): String = withContext(Dispatchers.IO) {
        val current = dao.getProfileOnce() ?: return@withContext ""
        val newId = encryption.generatePersonalId()
        dao.upsertProfile(current.copy(personalId = newId))
        newId
    }

    suspend fun rotateEncryptionKeys(): String = withContext(Dispatchers.IO) {
        val newFp = encryption.rotateIdentityKeys()
        val current = dao.getProfileOnce()
        if (current != null) {
            dao.upsertProfile(current.copy(publicKeyFingerprint = newFp))
        }
        newFp
    }

    suspend fun sendEncryptedMessage(
        conversationId: String,
        text: String,
        mediaUri: String? = null,
        mediaType: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && mediaUri == null) return@withContext null
        val profile = dao.getProfileOnce()
        val displayBody = trimmed.ifEmpty { if (mediaType == "IMAGE") "Photo" else "Voice note" }
        val payload = encryption.encrypt(displayBody, conversationId)
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()
        val message = MessageEntity(
            id = msgId,
            conversationId = conversationId,
            senderId = "me",
            senderName = profile?.displayName ?: "You",
            isFromMe = true,
            cipherTextBase64 = payload.cipherTextBase64,
            ivBase64 = payload.ivBase64,
            isEncrypted = true,
            mediaUri = mediaUri,
            mediaType = mediaType,
            timestamp = now,
            deliveryStatus = "DELIVERED"
        )
        dao.insertMessage(message)

        val conv = dao.getConversationOnce(conversationId)
        if (conv != null) {
            val preview = if (mediaType == "IMAGE" && trimmed.isEmpty()) "📷 Encrypted photo" else displayBody
            dao.updateConversation(
                conv.copy(
                    lastMessagePreview = preview,
                    lastMessageTimestamp = now,
                    unreadCount = 0
                )
            )
        }
        msgId
    }

    suspend fun markMessageRead(messageId: String) = withContext(Dispatchers.IO) {
        dao.updateMessageDeliveryStatus(messageId, "READ")
    }

    suspend fun markOutgoingMessagesRead(conversationId: String) = withContext(Dispatchers.IO) {
        dao.markOutgoingMessagesRead(conversationId)
    }

    suspend fun toggleReaction(messageId: String, emoji: String, currentEmoji: String?) =
        withContext(Dispatchers.IO) {
            val next = if (currentEmoji == emoji) null else emoji
            dao.updateMessageReaction(messageId, next)
        }

    suspend fun deleteMessage(messageId: String) = withContext(Dispatchers.IO) {
        dao.deleteMessage(messageId)
    }

    suspend fun clearConversationUnread(conversationId: String) = withContext(Dispatchers.IO) {
        dao.clearUnreadCount(conversationId)
    }

    suspend fun toggleConversationPinned(conversationId: String, pinned: Boolean) =
        withContext(Dispatchers.IO) {
            dao.updatePinned(conversationId, pinned)
        }

    suspend fun toggleConversationMuted(conversationId: String, muted: Boolean) =
        withContext(Dispatchers.IO) {
            dao.updateMuted(conversationId, muted)
        }

    suspend fun toggleConversationFavorite(conversationId: String, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            dao.updateConversationFavorite(conversationId, favorite)
        }

    suspend fun deleteConversation(conversationId: String) = withContext(Dispatchers.IO) {
        dao.deleteMessagesForConversation(conversationId)
        dao.deleteConversation(conversationId)
    }

    suspend fun addFriendByCodeOrName(
        personalIdInput: String,
        displayNameInput: String
    ): String = withContext(Dispatchers.IO) {
        val rawCode = personalIdInput.trim().uppercase()
        val rawName = displayNameInput.trim()
        if (rawCode.isBlank() && rawName.isBlank()) return@withContext ""

        val profile = dao.getProfileOnce()
        val myId = profile?.personalId ?: "AAJ-0000-ME"
        val palette = listOf("#006B5E", "#1D6F8A", "#B86E1E", "#6C4C8A", "#2D6A4F", "#A44A3F")

        // Try matching an existing Aaj Chat app user by Personal ID code or Display Name first
        val existingByCode = if (rawCode.isNotBlank()) {
            val normalized = if (rawCode.startsWith("AAJ-")) rawCode else "AAJ-$rawCode"
            dao.getContactByPersonalId(rawCode) ?: dao.getContactByPersonalId(normalized)
        } else null

        val existingByName = if (existingByCode == null && rawName.isNotBlank()) {
            dao.getContactByDisplayName(rawName)
        } else null

        val existing = existingByCode ?: existingByName

        val contact = if (existing != null && existing.hasInstalledApp) {
            dao.updateFriendStatus(existing.id, true)
            existing.copy(isFriend = true)
        } else {
            val cleanId = if (rawCode.isNotBlank()) {
                if (rawCode.startsWith("AAJ-")) rawCode else "AAJ-${rawCode.take(8).padEnd(4, '0')}"
            } else {
                encryption.generatePersonalId()
            }
            val newName = rawName.ifBlank { "Friend ${cleanId.takeLast(4)}" }
            val pubHash = encryption.getOrCreatePublicKeyBytesHash("$cleanId|$newName")
            val newContact = ContactEntity(
                id = "c_${UUID.randomUUID().toString().take(8)}",
                personalId = cleanId,
                displayName = newName,
                username = "@${newName.lowercase().replace(" ", ".").take(14)}",
                bio = "Vaibhav Calling Simulator friend · Added via ${if (rawCode.isNotBlank()) "Personal ID" else "name"}",
                avatarColorHex = palette[Math.abs(cleanId.hashCode()) % palette.size],
                isOnline = true,
                isFriend = true,
                isFavorite = false,
                hasInstalledApp = true,
                lastSeenText = "Added on Vaibhav Calling Simulator",
                publicKeyHash = pubHash,
                safetyNumber = encryption.computeSafetyNumber(myId, pubHash)
            )
            dao.upsertContact(newContact)
            newContact
        }

        openOrCreateDirectChat(contact.id)
    }

    suspend fun addExistingContactAsFriend(contactId: String): String = withContext(Dispatchers.IO) {
        dao.updateFriendStatus(contactId, true)
        openOrCreateDirectChat(contactId)
    }

    suspend fun toggleContactFavorite(contactId: String, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            dao.updateContactFavorite(contactId, favorite)
        }

    suspend fun openOrCreateDirectChat(contactId: String): String = withContext(Dispatchers.IO) {
        val existingConv = dao.getDirectConversationForContact(contactId)
        if (existingConv != null) return@withContext existingConv.id

        val contact = dao.getContactById(contactId) ?: return@withContext ""
        val convId = "conv_${contact.id}"
        val now = System.currentTimeMillis()
        dao.upsertConversation(
            ConversationEntity(
                id = convId,
                title = contact.displayName,
                type = "DIRECT",
                contactId = contact.id,
                avatarColorHex = contact.avatarColorHex,
                memberIdsCsv = "me,${contact.id}",
                isE2eeEnabled = true,
                lastMessagePreview = "End-to-end encrypted chat created",
                lastMessageTimestamp = now,
                unreadCount = 0,
                description = "ID: ${contact.personalId}"
            )
        )
        // Seed a local E2EE verification system note
        val payload = encryption.encrypt(
            "Session initialized with AES-256-GCM key vault. Tap any message to verify ciphertext.",
            convId
        )
        dao.insertMessage(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                senderId = contact.id,
                senderName = contact.displayName,
                isFromMe = false,
                cipherTextBase64 = payload.cipherTextBase64,
                ivBase64 = payload.ivBase64,
                isEncrypted = true,
                timestamp = now,
                deliveryStatus = "DELIVERED"
            )
        )
        convId
    }

    suspend fun createGroup(
        name: String,
        description: String,
        memberIds: List<String>,
        communityId: String? = null
    ): String = withContext(Dispatchers.IO) {
        val convId = "conv_grp_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val colors = listOf("#006B5E", "#2D6A4F", "#1D6F8A", "#6C4C8A", "#B86E1E")
        val type = if (communityId != null) "COMMUNITY_CHANNEL" else "GROUP"
        dao.upsertConversation(
            ConversationEntity(
                id = convId,
                title = name.trim().ifBlank { "New Group" },
                type = type,
                communityId = communityId,
                avatarColorHex = colors[Math.abs(name.hashCode()) % colors.size],
                memberIdsCsv = (listOf("me") + memberIds).distinct().joinToString(","),
                isE2eeEnabled = true,
                lastMessagePreview = if (type == "COMMUNITY_CHANNEL") "Channel created" else "Group created · ${memberIds.size + 1} members",
                lastMessageTimestamp = now,
                unreadCount = 0,
                description = description.trim().ifBlank { "Private encrypted group" }
            )
        )
        val payload = encryption.encrypt("Welcome to ${name.trim()}! Messages are encrypted on-device.", convId)
        dao.insertMessage(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                senderId = "me",
                senderName = dao.getProfileOnce()?.displayName ?: "You",
                isFromMe = true,
                cipherTextBase64 = payload.cipherTextBase64,
                ivBase64 = payload.ivBase64,
                isEncrypted = true,
                timestamp = now,
                deliveryStatus = "READ"
            )
        )
        convId
    }

    suspend fun createCommunity(name: String, description: String): String =
        withContext(Dispatchers.IO) {
            val profile = dao.getProfileOnce()
            val communityId = "comm_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val colors = listOf("#006B5E", "#1D6F8A", "#B86E1E", "#2D6A4F")
            dao.upsertCommunity(
                CommunityEntity(
                    id = communityId,
                    name = name.trim().ifBlank { "New Community" },
                    description = description.trim().ifBlank { "A private Vaibhav Calling Simulator community." },
                    bannerResName = "img_community_banner",
                    memberCount = 1,
                    isJoined = true,
                    ownerPersonalId = profile?.personalId ?: "AAJ-0000-ME",
                    announcementText = "Community launched! Share encrypted updates and create group channels.",
                    avatarColorHex = colors[Math.abs(name.hashCode()) % colors.size],
                    createdAt = now
                )
            )
            createGroup(
                name = "Announcements",
                description = "Broadcasts for ${name.trim()}",
                memberIds = emptyList(),
                communityId = communityId
            )
            communityId
        }

    suspend fun toggleCommunityJoined(communityId: String, join: Boolean) =
        withContext(Dispatchers.IO) {
            dao.setCommunityJoined(communityId, join)
        }

    suspend fun postCommunityAnnouncement(communityId: String, text: String) =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext
            dao.updateCommunityAnnouncement(communityId, text.trim())
        }

    suspend fun publishStatus(
        caption: String,
        backgroundColorHex: String,
        mediaUri: String? = null
    ) = withContext(Dispatchers.IO) {
        val profile = dao.getProfileOnce() ?: return@withContext
        val status = StatusUpdateEntity(
            id = "st_${UUID.randomUUID().toString().take(8)}",
            authorId = "me",
            authorName = profile.displayName,
            authorPersonalId = profile.personalId,
            avatarColorHex = "#006B5E",
            isMine = true,
            caption = caption.trim().ifBlank { "Updated my status" },
            backgroundColorHex = backgroundColorHex,
            mediaUri = mediaUri,
            isViewed = false,
            viewCount = 0,
            timestamp = System.currentTimeMillis()
        )
        dao.insertStatus(status)
    }

    suspend fun markStatusViewed(statusId: String) = withContext(Dispatchers.IO) {
        dao.markStatusViewed(statusId)
    }

    suspend fun deleteStatus(statusId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getStatusById(statusId)
        com.example.media.StatusMediaHelper.deleteLocalStatusFile(existing?.mediaUri)
        dao.deleteStatus(statusId)
    }

    suspend fun logCall(
        contactId: String,
        contactName: String,
        contactPersonalId: String,
        avatarColorHex: String,
        callType: String,
        direction: String,
        durationSeconds: Int
    ) = withContext(Dispatchers.IO) {
        dao.insertCallLog(
            CallLogEntity(
                id = UUID.randomUUID().toString(),
                contactId = contactId,
                contactName = contactName,
                contactPersonalId = contactPersonalId,
                avatarColorHex = avatarColorHex,
                callType = callType,
                direction = direction,
                durationSeconds = durationSeconds,
                isEncrypted = true,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearCallHistory() = withContext(Dispatchers.IO) {
        dao.clearCallLogs()
    }
}
