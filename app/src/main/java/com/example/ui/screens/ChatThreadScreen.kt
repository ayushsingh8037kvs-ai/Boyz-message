package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.ContactEntity
import com.example.data.ConversationEntity
import com.example.data.DecryptedMessage
import com.example.media.StatusMediaHelper
import com.example.media.VoiceMessagePlayer
import com.example.media.VoiceMessageRecorder
import com.example.ui.AajViewModel
import com.example.ui.components.EncryptedPill
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatClockTime
import com.example.ui.components.shareMessage
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ReadReceiptBadgeBg
import com.example.ui.theme.ReadReceiptDarkBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    conversation: ConversationEntity?,
    contact: ContactEntity?,
    messages: List<DecryptedMessage>,
    otherConversations: List<ConversationEntity> = emptyList(),
    onBack: () -> Unit,
    onSendMessage: (text: String, mediaUri: String?, mediaType: String?) -> Unit,
    onForwardMessage: (targetConversationId: String, message: DecryptedMessage) -> Unit = { _, _ -> },
    onToggleReaction: (DecryptedMessage, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onStartVideoCall: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onTogglePinned: (Boolean) -> Unit,
    onToggleMuted: (Boolean) -> Unit,
    onDeleteChat: () -> Unit,
    onShowMessage: (String) -> Unit,
    readReceiptsEnabled: Boolean = true
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VoiceMessageRecorder(context) }
    val player = remember { VoiceMessagePlayer() }

    var inputText by remember { mutableStateOf("") }
    var inspectedMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var messageToForward by remember { mutableStateOf<DecryptedMessage?>(null) }
    var showOverflow by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }

    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = StatusMediaHelper.persistGalleryImage(context, uri)
                val finalUri = persisted.getOrDefault(uri.toString())
                onSendMessage("Shared an encrypted photo", finalUri, "IMAGE")
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val result = recorder.start()
            if (result.isSuccess) {
                isRecording = true
                recordingSeconds = 0
            } else {
                onShowMessage("Could not start microphone recording")
            }
        } else {
            onShowMessage("Allow microphone permission to send voice messages")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) recorder.cancel()
            player.stop()
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000)
            recordingSeconds += 1
        }
    }

    LaunchedEffect(playingMessageId) {
        while (playingMessageId != null) {
            playbackProgress = player.progress()
            delay(120)
        }
        playbackProgress = 0f
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    fun startVoiceRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val result = recorder.start()
            if (result.isSuccess) {
                isRecording = true
                recordingSeconds = 0
            } else {
                onShowMessage("Microphone unavailable on this device")
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopAndSendVoiceNote() {
        isRecording = false
        val saved = recorder.stop()
        if (saved != null) {
            val (file, dur) = saved
            onSendMessage(
                "Voice message · ${AajViewModel.formatDuration(dur)} · 48kHz HD",
                file.absolutePath,
                "VOICE"
            )
        } else {
            onShowMessage("Voice message was too short or failed to save")
        }
        recordingSeconds = 0
    }

    fun togglePlayVoice(msg: DecryptedMessage) {
        val path = msg.mediaUri ?: return
        if (playingMessageId == msg.id) {
            player.stop()
            playingMessageId = null
            playbackProgress = 0f
        } else {
            val started = player.play(
                path = path,
                onComplete = {
                    playingMessageId = null
                    playbackProgress = 0f
                },
                onError = {
                    playingMessageId = null
                    playbackProgress = 0f
                    onShowMessage("Unable to play voice message")
                }
            )
            if (started) {
                playingMessageId = msg.id
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.clickable { showSecurityDialog = true }
                    ) {
                        MonogramAvatar(
                            name = conversation?.title ?: "Chat",
                            colorHex = conversation?.avatarColorHex ?: "#006B5E",
                            size = 38.dp,
                            isOnline = contact?.isOnline == true,
                            iconOverride = when (conversation?.type) {
                                "GROUP" -> Icons.Rounded.Groups
                                "COMMUNITY_CHANNEL" -> Icons.Rounded.Forum
                                else -> null
                            }
                        )
                        Column {
                            Text(
                                text = conversation?.title ?: "Loading…",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    contact != null -> if (contact.isOnline) "Online · E2EE" else "${contact.lastSeenText} · E2EE"
                                    conversation?.type == "GROUP" -> "Encrypted group · Tap for info"
                                    else -> "Encrypted channel · Tap for info"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Start HD video call",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onStartVoiceCall,
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Start HD voice call"
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Verify encryption") },
                                onClick = {
                                    showOverflow = false
                                    showSecurityDialog = true
                                }
                            )
                            val latestShareable = messages.lastOrNull {
                                it.text.isNotBlank() || !it.mediaUri.isNullOrBlank()
                            }
                            if (latestShareable != null) {
                                DropdownMenuItem(
                                    text = { Text("Share latest message") },
                                    onClick = {
                                        showOverflow = false
                                        val ok = shareMessage(
                                            context = context,
                                            text = latestShareable.text,
                                            mediaUri = latestShareable.mediaUri,
                                            mediaType = latestShareable.mediaType,
                                            chooserTitle = "Share with friends & family"
                                        )
                                        if (!ok) onShowMessage("No app available to share this message")
                                    }
                                )
                            }
                            conversation?.let { conv ->
                                DropdownMenuItem(
                                    text = { Text(if (conv.isPinned) "Unpin chat" else "Pin chat") },
                                    onClick = {
                                        showOverflow = false
                                        onTogglePinned(!conv.isPinned)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (conv.isMuted) "Unmute" else "Mute") },
                                    onClick = {
                                        showOverflow = false
                                        onToggleMuted(!conv.isMuted)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete chat") },
                                onClick = {
                                    showOverflow = false
                                    onDeleteChat()
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding()
            ) {
                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                isRecording = false
                                recorder.cancel()
                                recordingSeconds = 0
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Cancel voice message",
                                tint = CallEndRed
                            )
                        }
                        Surface(
                            color = CallEndRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(CallEndRed)
                                )
                                Text(
                                    text = "Recording HD voice · ${AajViewModel.formatDuration(recordingSeconds)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = CallEndRed,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { stopAndSendVoiceNote() }
                                .testTag("voice_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send voice message",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("chat_attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = "Attach photo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Message (encrypted)…") },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )
                        if (inputText.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onSendMessage(inputText, null, null)
                                        inputText = ""
                                    }
                                    .testTag("chat_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send encrypted message",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { startVoiceRecording() }
                                    .testTag("chat_record_voice_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Record HD voice message",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EncryptedPill(
                        label = "AES-256-GCM · HD Voice & Video ready",
                        modifier = Modifier.clickable { showSecurityDialog = true }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    showSenderName = conversation?.type != "DIRECT" && !msg.isFromMe,
                    readReceiptsEnabled = readReceiptsEnabled,
                    isPlayingVoice = playingMessageId == msg.id,
                    voiceProgress = if (playingMessageId == msg.id) playbackProgress else 0f,
                    onTogglePlayVoice = { togglePlayVoice(msg) },
                    onCallBack = { isVideo ->
                        if (isVideo) onStartVideoCall() else onStartVoiceCall()
                    },
                    onClick = { inspectedMessage = msg }
                )
            }
        }
    }

    inspectedMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { inspectedMessage = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Quick Reactions", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("❤️", "👍", "🔒", "😂", "🔥").forEach { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = if (msg.reactionEmoji == emoji) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleReaction(msg, emoji)
                                        inspectedMessage = null
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Stored AES-256-GCM Ciphertext",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Ciphertext (Base64)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = msg.cipherTextBase64,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "IV (96-bit nonce): ${msg.ivBase64}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val ok = shareMessage(
                                context = context,
                                text = msg.text,
                                mediaUri = msg.mediaUri,
                                mediaType = msg.mediaType,
                                chooserTitle = "Share with friends & family"
                            )
                            if (!ok) onShowMessage("No app available to share this message")
                            inspectedMessage = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                    if (otherConversations.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                messageToForward = msg
                                inspectedMessage = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_forward_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Forward")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = {
                            copyToClipboard(context, "Message", msg.text)
                            onShowMessage("Message copied")
                            inspectedMessage = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Text")
                    }
                    TextButton(
                        onClick = {
                            onDeleteMessage(msg.id)
                            inspectedMessage = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    messageToForward?.let { msg ->
        ModalBottomSheet(onDismissRequest = { messageToForward = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Forward to chat",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Choose a friend or group inside this app, or use Share to send via WhatsApp, SMS, or Email.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                otherConversations.forEach { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onForwardMessage(target.id, msg)
                                messageToForward = null
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MonogramAvatar(
                            name = target.title,
                            colorHex = target.avatarColorHex,
                            size = 42.dp,
                            iconOverride = when (target.type) {
                                "GROUP" -> Icons.Rounded.Groups
                                "COMMUNITY_CHANNEL" -> Icons.Rounded.Forum
                                else -> null
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = target.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = target.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Forward,
                            contentDescription = "Forward to ${target.title}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showSecurityDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("End-to-End Encryption") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Every message and call event in this conversation is encrypted on-device with AES-256-GCM using a unique random 96-bit IV and conversation-scoped AAD tag.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (contact != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "60-DIGIT SAFETY NUMBER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = contact.safetyNumber,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = "Personal ID: ${contact.personalId}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun MessageBubble(
    message: DecryptedMessage,
    showSenderName: Boolean,
    readReceiptsEnabled: Boolean,
    isPlayingVoice: Boolean,
    voiceProgress: Float,
    onTogglePlayVoice: () -> Unit,
    onCallBack: (isVideo: Boolean) -> Unit,
    onClick: () -> Unit
) {
    val isMe = message.isFromMe
    val bubbleColor = if (isMe) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val textColor = if (isMe) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val metaColor = if (isMe) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val isCallBubble = message.mediaType == "CALL_VIDEO" || message.mediaType == "CALL_VOICE"
    val isVideoCallBubble = message.mediaType == "CALL_VIDEO"
    val isVoiceNote = message.mediaType == "VOICE" && !message.mediaUri.isNullOrBlank()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMe) 18.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 18.dp
            ),
            tonalElevation = if (isMe) 0.dp else 1.dp,
            border = if (isMe) null else BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .widthIn(max = 296.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isMe) 18.dp else 4.dp,
                        bottomEnd = if (isMe) 4.dp else 18.dp
                    )
                )
                .clickable {
                    if (isCallBubble) onCallBack(isVideoCallBubble)
                    else onClick()
                }
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (showSenderName) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                }

                when {
                    isCallBubble -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = if (isMe) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isVideoCallBubble) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                        contentDescription = null,
                                        tint = if (isMe) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = textColor
                                )
                                Text(
                                    text = "Tap to call back",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaColor
                                )
                            }
                        }
                    }

                    isVoiceNote -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.widthIn(min = 210.dp)
                        ) {
                            Surface(
                                color = if (isMe) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePlayVoice)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlayingVoice) "Pause voice message" else "Play voice message",
                                        tint = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = textColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { voiceProgress },
                                    color = if (isMe) Color.White else MaterialTheme.colorScheme.primary,
                                    trackColor = metaColor.copy(alpha = 0.3f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }

                    else -> {
                        if (!message.mediaUri.isNullOrBlank() && message.mediaType == "IMAGE") {
                            AsyncImage(
                                model = message.mediaUri,
                                contentDescription = "Shared photo",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEncrypted) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Text(
                        text = formatClockTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor
                    )
                    if (isMe) {
                        val isSeen = readReceiptsEnabled && message.deliveryStatus == "READ"
                        if (isSeen) {
                            Surface(
                                color = ReadReceiptBadgeBg,
                                shape = CircleShape,
                                modifier = Modifier.testTag("read_receipt_seen_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DoneAll,
                                    contentDescription = "Seen",
                                    tint = ReadReceiptDarkBlue,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                        .size(13.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Delivered",
                                tint = metaColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!message.reactionEmoji.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                tonalElevation = 2.dp,
                modifier = Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp)
            ) {
                Text(
                    text = message.reactionEmoji,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}
