package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AajRepository
import com.example.data.CallLogEntity
import com.example.data.CommunityEntity
import com.example.data.ContactEntity
import com.example.data.ConversationEntity
import com.example.data.DecryptedMessage
import com.example.data.PrivacyPreferences
import com.example.data.StatusUpdateEntity
import com.example.data.ThemeMode
import com.example.data.UserProfileEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    CHATS("Chats"),
    STATUS("Status"),
    COMMUNITIES("Communities"),
    CALLS("Calls")
}

sealed class AppDestination {
    data object Home : AppDestination()
    data class ChatThread(val conversationId: String) : AppDestination()
    data class VideoCall(
        val contactId: String,
        val contactName: String,
        val contactPersonalId: String,
        val avatarColorHex: String,
        val callType: String, // "VIDEO" or "VOICE"
        val conversationId: String? = null
    ) : AppDestination()
    data class StatusViewer(val statusId: String) : AppDestination()
    data class CommunityDetail(val communityId: String) : AppDestination()
    data object FindFriends : AppDestination()
    data object Profile : AppDestination()
}

enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    GROUPS("Groups"),
    FAVORITES("Favorites")
}

sealed class AppNotificationEvent {
    data class CallAlert(
        val contactId: String,
        val contactName: String,
        val personalId: String,
        val avatarColorHex: String,
        val callType: String,
        val conversationId: String? = null
    ) : AppNotificationEvent()

    data class VoiceMessageAlert(
        val senderName: String,
        val summaryText: String,
        val conversationId: String? = null
    ) : AppNotificationEvent()

    data class TextMessageAlert(
        val senderName: String,
        val messageText: String,
        val conversationId: String? = null
    ) : AppNotificationEvent()
}

class AajViewModel(private val repository: AajRepository) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.CHATS)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppDestination>>(listOf(AppDestination.Home))
    val backStack: StateFlow<List<AppDestination>> = _backStack.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _chatSearchQuery = MutableStateFlow("")
    val chatSearchQuery: StateFlow<String> = _chatSearchQuery.asStateFlow()

    private val _friendSearchQuery = MutableStateFlow("")
    val friendSearchQuery: StateFlow<String> = _friendSearchQuery.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _notificationEvents = MutableSharedFlow<AppNotificationEvent>(extraBufferCapacity = 8)
    val notificationEvents: SharedFlow<AppNotificationEvent> = _notificationEvents.asSharedFlow()

    val profile: StateFlow<UserProfileEntity?> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val contacts: StateFlow<List<ContactEntity>> = repository.contactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val friends: StateFlow<List<ContactEntity>> = repository.friendsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = repository.conversationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statuses: StateFlow<List<StatusUpdateEntity>> = repository.statusesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val communities: StateFlow<List<CommunityEntity>> = repository.communitiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = repository.callLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val privacyPrefs: StateFlow<PrivacyPreferences> = repository.privacyPrefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrivacyPreferences())

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isInitialized.value = true
        }
    }

    fun observeMessages(conversationId: String) =
        repository.observeDecryptedMessages(conversationId)

    fun observeConversation(conversationId: String) =
        repository.observeConversation(conversationId)

    fun observeCommunity(communityId: String) =
        repository.observeCommunity(communityId)

    fun observeCommunityChannels(communityId: String) =
        repository.observeCommunityChannels(communityId)

    fun getLastKeyRotation(): Long = repository.encryption.getLastKeyRotationTimestamp()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun navigateTo(destination: AppDestination) {
        _backStack.value = _backStack.value + destination
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        return if (current.size > 1) {
            _backStack.value = current.dropLast(1)
            true
        } else {
            false
        }
    }

    fun setChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun setChatSearchQuery(query: String) {
        _chatSearchQuery.value = query
    }

    fun setFriendSearchQuery(query: String) {
        _friendSearchQuery.value = query
    }

    fun showMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun completeOnboarding(identityType: String, displayName: String, email: String = "") {
        viewModelScope.launch {
            repository.completeOnboarding(identityType, displayName, email)
            val label = if (identityType == "GOOGLE") "Local Google ID ready" else "Guest ID created"
            _snackbarEvents.tryEmit("$label · AES-256-GCM vault active")
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        statusMood: String,
        avatarUri: String?,
        identityType: String? = null,
        email: String? = null
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, bio, statusMood, avatarUri, identityType, email)
            _snackbarEvents.tryEmit("Profile saved")
        }
    }

    fun regeneratePersonalId() {
        viewModelScope.launch {
            val newId = repository.regeneratePersonalId()
            _snackbarEvents.tryEmit("New Personal ID: $newId")
        }
    }

    fun rotateKeys() {
        viewModelScope.launch {
            repository.rotateEncryptionKeys()
            _snackbarEvents.tryEmit("EC P-256 identity key rotated")
        }
    }

    fun openChat(conversationId: String) {
        viewModelScope.launch {
            repository.clearConversationUnread(conversationId)
            navigateTo(AppDestination.ChatThread(conversationId))
        }
    }

    fun openDirectChatForContact(contactId: String) {
        viewModelScope.launch {
            val convId = repository.openOrCreateDirectChat(contactId)
            if (convId.isNotEmpty()) {
                repository.clearConversationUnread(convId)
                navigateTo(AppDestination.ChatThread(convId))
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        mediaUri: String? = null,
        mediaType: String? = null
    ) {
        viewModelScope.launch {
            val msgId = repository.sendEncryptedMessage(conversationId, text, mediaUri, mediaType)
            val conv = conversations.value.firstOrNull { it.id == conversationId }
            if (conv?.isMuted != true) {
                val senderTitle = conv?.title ?: "Encrypted Chat"
                when (mediaType) {
                    "VOICE" -> if (privacyPrefs.value.notifyVoiceMessages) {
                        _notificationEvents.tryEmit(
                            AppNotificationEvent.VoiceMessageAlert(
                                senderName = senderTitle,
                                summaryText = text.ifBlank { "New voice message" },
                                conversationId = conversationId
                            )
                        )
                    }
                    null -> if (privacyPrefs.value.notifyTextMessages && text.isNotBlank()) {
                        _notificationEvents.tryEmit(
                            AppNotificationEvent.TextMessageAlert(
                                senderName = senderTitle,
                                messageText = text,
                                conversationId = conversationId
                            )
                        )
                    }
                }
            }
            if (msgId != null && privacyPrefs.value.readReceiptsEnabled && mediaType != "CALL_VIDEO" && mediaType != "CALL_VOICE") {
                delay(1400)
                repository.markMessageRead(msgId)
            }
        }
    }

    fun markOutgoingMessagesSeen(conversationId: String) {
        if (!privacyPrefs.value.readReceiptsEnabled) return
        viewModelScope.launch {
            repository.markOutgoingMessagesRead(conversationId)
        }
    }

    fun toggleReaction(message: DecryptedMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(message.id, emoji, message.reactionEmoji)
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(messageId)
        }
    }

    fun togglePinned(conversationId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.toggleConversationPinned(conversationId, pinned)
            _snackbarEvents.tryEmit(if (pinned) "Chat pinned" else "Chat unpinned")
        }
    }

    fun toggleMuted(conversationId: String, muted: Boolean) {
        viewModelScope.launch {
            repository.toggleConversationMuted(conversationId, muted)
            _snackbarEvents.tryEmit(if (muted) "Notifications muted" else "Notifications unmuted")
        }
    }

    fun toggleConversationFavorite(conversationId: String, favorite: Boolean) {
        viewModelScope.launch {
            repository.toggleConversationFavorite(conversationId, favorite)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            navigateBack()
            _snackbarEvents.tryEmit("Chat removed")
        }
    }

    fun addFriendByPersonalId(personalId: String, name: String) {
        viewModelScope.launch {
            val convId = repository.addFriendByCodeOrName(personalId, name)
            if (convId.isNotEmpty()) {
                _snackbarEvents.tryEmit("Friend added with encrypted session")
                navigateTo(AppDestination.ChatThread(convId))
            }
        }
    }

    fun addExistingContact(contactId: String, openChatAfter: Boolean = false) {
        viewModelScope.launch {
            val convId = repository.addExistingContactAsFriend(contactId)
            _snackbarEvents.tryEmit("Added to your friends")
            if (openChatAfter && convId.isNotEmpty()) {
                navigateTo(AppDestination.ChatThread(convId))
            }
        }
    }

    fun toggleContactFavorite(contactId: String, favorite: Boolean) {
        viewModelScope.launch {
            repository.toggleContactFavorite(contactId, favorite)
        }
    }

    fun createGroup(name: String, description: String, memberIds: List<String>, communityId: String? = null) {
        viewModelScope.launch {
            val convId = repository.createGroup(name, description, memberIds, communityId)
            _snackbarEvents.tryEmit(if (communityId != null) "Channel created" else "Group created")
            navigateTo(AppDestination.ChatThread(convId))
        }
    }

    fun createCommunity(name: String, description: String) {
        viewModelScope.launch {
            val communityId = repository.createCommunity(name, description)
            _snackbarEvents.tryEmit("Community created")
            navigateTo(AppDestination.CommunityDetail(communityId))
        }
    }

    fun toggleCommunityJoined(communityId: String, join: Boolean) {
        viewModelScope.launch {
            repository.toggleCommunityJoined(communityId, join)
            _snackbarEvents.tryEmit(if (join) "Joined community" else "Left community")
        }
    }

    fun postAnnouncement(communityId: String, text: String) {
        viewModelScope.launch {
            repository.postCommunityAnnouncement(communityId, text)
            _snackbarEvents.tryEmit("Announcement updated")
        }
    }

    fun publishStatus(caption: String, bgHex: String, mediaUri: String? = null) {
        viewModelScope.launch {
            repository.publishStatus(caption, bgHex, mediaUri)
            _snackbarEvents.tryEmit("Status posted")
        }
    }

    fun markStatusViewed(statusId: String) {
        viewModelScope.launch {
            repository.markStatusViewed(statusId)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
            _snackbarEvents.tryEmit("Status deleted")
            navigateBack()
        }
    }

    fun replyToStatus(status: StatusUpdateEntity, replyText: String) {
        viewModelScope.launch {
            if (status.isMine) return@launch
            val convId = repository.openOrCreateDirectChat(status.authorId)
            if (convId.isNotEmpty()) {
                repository.sendEncryptedMessage(
                    convId,
                    "Replied to status \"${status.caption.take(28)}\": $replyText"
                )
                _snackbarEvents.tryEmit("Encrypted reply sent to ${status.authorName}")
            }
        }
    }

    fun startCall(contact: ContactEntity, callType: String) {
        val convId = conversations.value.firstOrNull { it.contactId == contact.id && it.type == "DIRECT" }?.id
        if (privacyPrefs.value.notifyVideoCalls) {
            _notificationEvents.tryEmit(
                AppNotificationEvent.CallAlert(
                    contactId = contact.id,
                    contactName = contact.displayName,
                    personalId = contact.personalId,
                    avatarColorHex = contact.avatarColorHex,
                    callType = callType,
                    conversationId = convId
                )
            )
        }
        navigateTo(
            AppDestination.VideoCall(
                contactId = contact.id,
                contactName = contact.displayName,
                contactPersonalId = contact.personalId,
                avatarColorHex = contact.avatarColorHex,
                callType = callType,
                conversationId = convId
            )
        )
    }

    fun startQuickSimulatedCall(name: String, callType: String) {
        val cleanName = name.trim().ifBlank { "Vaibhav Call Test" }
        val contactId = "sim_${cleanName.lowercase().replace(" ", "_")}"
        if (privacyPrefs.value.notifyVideoCalls) {
            _notificationEvents.tryEmit(
                AppNotificationEvent.CallAlert(
                    contactId = contactId,
                    contactName = cleanName,
                    personalId = "HD-SIMULATOR",
                    avatarColorHex = "#006B5E",
                    callType = callType,
                    conversationId = null
                )
            )
        }
        navigateTo(
            AppDestination.VideoCall(
                contactId = contactId,
                contactName = cleanName,
                contactPersonalId = "HD-SIMULATOR",
                avatarColorHex = "#006B5E",
                callType = callType,
                conversationId = null
            )
        )
    }

    fun startCallFromConversation(conversation: ConversationEntity, callType: String) {
        val matchedContact = contacts.value.firstOrNull { it.id == conversation.contactId }
        val contactId = matchedContact?.id ?: conversation.id
        val personalId = matchedContact?.personalId ?: conversation.description.removePrefix("ID: ").ifBlank { "GROUP-CALL" }
        if (privacyPrefs.value.notifyVideoCalls) {
            _notificationEvents.tryEmit(
                AppNotificationEvent.CallAlert(
                    contactId = contactId,
                    contactName = conversation.title,
                    personalId = personalId,
                    avatarColorHex = conversation.avatarColorHex,
                    callType = callType,
                    conversationId = conversation.id
                )
            )
        }
        navigateTo(
            AppDestination.VideoCall(
                contactId = contactId,
                contactName = conversation.title,
                contactPersonalId = personalId,
                avatarColorHex = conversation.avatarColorHex,
                callType = callType,
                conversationId = conversation.id
            )
        )
    }

    fun startCallFromLog(log: CallLogEntity, callType: String = log.callType) {
        val convId = conversations.value.firstOrNull { it.contactId == log.contactId && it.type == "DIRECT" }?.id
        if (privacyPrefs.value.notifyVideoCalls) {
            _notificationEvents.tryEmit(
                AppNotificationEvent.CallAlert(
                    contactId = log.contactId,
                    contactName = log.contactName,
                    personalId = log.contactPersonalId,
                    avatarColorHex = log.avatarColorHex,
                    callType = callType,
                    conversationId = convId
                )
            )
        }
        navigateTo(
            AppDestination.VideoCall(
                contactId = log.contactId,
                contactName = log.contactName,
                contactPersonalId = log.contactPersonalId,
                avatarColorHex = log.avatarColorHex,
                callType = callType,
                conversationId = convId
            )
        )
    }

    fun openCallFromNotification(
        contactId: String,
        contactName: String,
        personalId: String,
        avatarColorHex: String,
        callType: String,
        conversationId: String?
    ) {
        navigateTo(
            AppDestination.VideoCall(
                contactId = contactId,
                contactName = contactName,
                contactPersonalId = personalId,
                avatarColorHex = avatarColorHex,
                callType = callType,
                conversationId = conversationId
            )
        )
    }

    fun sendInCallMessage(call: AppDestination.VideoCall, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val convId = call.conversationId
                ?: if (call.contactId.startsWith("c_")) repository.openOrCreateDirectChat(call.contactId) else ""
            if (convId.isNotEmpty()) {
                repository.sendEncryptedMessage(convId, clean)
                _snackbarEvents.tryEmit("Encrypted message sent to ${call.contactName}")
            } else {
                _snackbarEvents.tryEmit("Quick note saved (add friend in Chats to message)")
            }
        }
    }

    fun endAndLogCall(
        call: AppDestination.VideoCall,
        durationSeconds: Int,
        qualityLabel: String = if (call.callType == "VIDEO") "1080p HD" else "48kHz HD"
    ) {
        viewModelScope.launch {
            repository.logCall(
                contactId = call.contactId,
                contactName = call.contactName,
                contactPersonalId = call.contactPersonalId,
                avatarColorHex = call.avatarColorHex,
                callType = call.callType,
                direction = "OUTGOING",
                durationSeconds = durationSeconds
            )
            val convId = call.conversationId
                ?: conversations.value.firstOrNull { it.contactId == call.contactId && it.type == "DIRECT" }?.id
            if (!convId.isNullOrBlank()) {
                val label = if (call.callType == "VIDEO") "Video call" else "Voice call"
                val mediaType = if (call.callType == "VIDEO") "CALL_VIDEO" else "CALL_VOICE"
                repository.sendEncryptedMessage(
                    conversationId = convId,
                    text = "$label · ${formatDuration(durationSeconds)} · $qualityLabel",
                    mediaUri = durationSeconds.toString(),
                    mediaType = mediaType
                )
            }
            navigateBack()
            _snackbarEvents.tryEmit("${if (call.callType == "VIDEO") "Video" else "Voice"} call ended · ${formatDuration(durationSeconds)}")
        }
    }

    fun clearCallHistory() {
        viewModelScope.launch {
            repository.clearCallHistory()
            _snackbarEvents.tryEmit("Call log cleared")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.preferencesManager.setThemeMode(mode) }
    }

    fun setReadReceipts(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setReadReceipts(enabled) }
    }

    fun setShowOnlineStatus(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setShowOnlineStatus(enabled) }
    }

    fun setKeyWarnings(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setKeyWarnings(enabled) }
    }

    fun setDisappearingHours(hours: Int) {
        viewModelScope.launch { repository.preferencesManager.setDisappearingHours(hours) }
    }

    fun setNotifyVideoCalls(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setNotifyVideoCalls(enabled) }
    }

    fun setNotifyVoiceMessages(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setNotifyVoiceMessages(enabled) }
    }

    fun setNotifyTextMessages(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesManager.setNotifyTextMessages(enabled) }
    }

    companion object {
        fun formatDuration(seconds: Int): String {
            val mins = seconds / 60
            val secs = seconds % 60
            return "%d:%02d".format(mins, secs)
        }

        fun factory(repository: AajRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AajViewModel(repository) as T
                }
            }
    }
}
