package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.CloudCall
import com.example.firebase.CloudConversation
import com.example.firebase.CloudMessage
import com.example.firebase.CloudMessagingRepository
import com.example.firebase.CloudUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudViewModel(
    private val currentUserId: String,
    private val repository: CloudMessagingRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    val conversationsState: StateFlow<CloudUiState<List<CloudConversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<CloudConversation>, CloudUiState<List<CloudConversation>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Unable to sync cloud chats"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val callsState: StateFlow<List<CloudCall>> =
        repository.observeUserCalls(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val incomingRingingCall: StateFlow<CloudCall?> =
        callsState
            .map { calls ->
                calls.firstOrNull { it.calleeUid == currentUserId && it.status == "RINGING" }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    fun observeMessagesState(conversationId: String): Flow<CloudUiState<List<CloudMessage>>> =
        repository.observeMessages(conversationId, currentUserId)
            .map<List<CloudMessage>, CloudUiState<List<CloudMessage>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Unable to sync messages"))
            }

    fun syncProfile(
        displayName: String,
        personalId: String,
        bio: String,
        email: String?
    ) {
        viewModelScope.launch {
            repository.syncUserProfileAndDirectory(displayName, personalId, bio, email)
                .onFailure { e ->
                    _events.tryEmit("Cloud profile sync failed: ${e.localizedMessage ?: "error"}")
                }
        }
    }

    fun startCloudChatByPersonalId(
        personalIdCode: String,
        myDisplayName: String,
        onOpened: (String) -> Unit
    ) {
        viewModelScope.launch {
            val lookup = repository.findUserByPersonalId(personalIdCode)
            lookup.fold(
                onSuccess = { entry ->
                    if (entry == null) {
                        _events.tryEmit("No Firebase user found with ID \"$personalIdCode\". Ask them to sign in once first.")
                        return@launch
                    }
                    repository.createOrOpenDirectCloudChat(entry, myDisplayName)
                        .fold(
                            onSuccess = { convId ->
                                _events.tryEmit("Cloud chat ready with ${entry.displayName}")
                                onOpened(convId)
                            },
                            onFailure = { e ->
                                _events.tryEmit(e.localizedMessage ?: "Could not start cloud chat")
                            }
                        )
                },
                onFailure = { e ->
                    _events.tryEmit(e.localizedMessage ?: "Lookup failed")
                }
            )
        }
    }

    fun sendMessage(
        conversationId: String,
        memberUids: List<String>,
        senderName: String,
        text: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendCloudMessage(conversationId, memberUids, senderName, text)
                .onSuccess {
                    onResult(true)
                }
                .onFailure { e ->
                    _events.tryEmit(e.localizedMessage ?: "Failed to send cloud message")
                    onResult(false)
                }
        }
    }

    fun startCloudCall(
        conversationId: String,
        memberUids: List<String>,
        callerName: String,
        calleeName: String,
        callType: String,
        onCreated: (CloudCall) -> Unit,
        onFallbackLocal: () -> Unit
    ) {
        viewModelScope.launch {
            repository.createCloudCall(conversationId, memberUids, callerName, calleeName, callType)
                .fold(
                    onSuccess = { call ->
                        _events.tryEmit("Ringing ${call.calleeName}…")
                        onCreated(call)
                    },
                    onFailure = { e ->
                        _events.tryEmit(e.localizedMessage ?: "Could not reach friend — opening simulator")
                        onFallbackLocal()
                    }
                )
        }
    }

    fun acceptCloudCall(call: CloudCall, onAccepted: () -> Unit) {
        viewModelScope.launch {
            repository.updateCloudCallStatus(call.id, "ACCEPTED")
                .onSuccess { onAccepted() }
                .onFailure { e ->
                    _events.tryEmit(e.localizedMessage ?: "Could not accept call")
                }
        }
    }

    fun declineCloudCall(call: CloudCall) {
        viewModelScope.launch {
            repository.updateCloudCallStatus(call.id, "DECLINED")
                .onFailure { e ->
                    _events.tryEmit(e.localizedMessage ?: "Could not decline call")
                }
        }
    }

    fun endCloudCall(callId: String) {
        viewModelScope.launch {
            repository.updateCloudCallStatus(callId, "ENDED")
        }
    }

    fun markMessagesSeen(conversationId: String, messages: List<CloudMessage>) {
        val unseen = messages.filter {
            it.senderUid != currentUserId && currentUserId !in it.readByUids && it.id.isNotBlank()
        }
        if (unseen.isEmpty()) return
        viewModelScope.launch {
            unseen.forEach { msg ->
                repository.markMessageRead(conversationId, msg.id, msg.readByUids)
            }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteCloudMessage(conversationId, messageId)
                .onFailure { e ->
                    _events.tryEmit(e.localizedMessage ?: "Could not delete message")
                }
        }
    }

    companion object {
        fun factory(currentUserId: String, repository: CloudMessagingRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CloudViewModel(currentUserId, repository) as T
                }
            }
    }
}
