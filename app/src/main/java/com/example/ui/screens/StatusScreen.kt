package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.StatusUpdateEntity
import com.example.data.UserProfileEntity
import com.example.media.StatusMediaHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.SafeDrawableImage
import com.example.ui.components.StatusRingAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.parseHexColor
import com.example.ui.components.resolveDrawableRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    profile: UserProfileEntity?,
    statuses: List<StatusUpdateEntity>,
    onOpenStatus: (String) -> Unit,
    onPublishStatus: (caption: String, bgHex: String, mediaUri: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showTextComposer by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var galleryCaption by remember { mutableStateOf("") }
    var galleryError by remember { mutableStateOf<String?>(null) }
    var isSavingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            galleryError = null
        }
    }

    val launchGalleryPicker: () -> Unit = {
        photoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val myStatuses = remember(statuses) { statuses.filter { it.isMine } }
    val recentUpdates = remember(statuses) { statuses.filter { !it.isMine && !it.isViewed } }
    val viewedUpdates = remember(statuses) { statuses.filter { !it.isMine && it.isViewed } }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text("Status", style = MaterialTheme.typography.headlineMedium)
                },
                actions = {
                    IconButton(
                        onClick = launchGalleryPicker,
                        modifier = Modifier.testTag("status_add_gallery_top_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Add status from gallery")
                    }
                    IconButton(
                        onClick = { showTextComposer = true },
                        modifier = Modifier.testTag("status_compose_text_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Post text status")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = launchGalleryPicker,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("status_add_photo_fab")
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Add status from gallery")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (myStatuses.isNotEmpty()) {
                                        onOpenStatus(myStatuses.first().id)
                                    } else {
                                        launchGalleryPicker()
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                if (myStatuses.isNotEmpty()) {
                                    StatusRingAvatar(
                                        name = profile?.displayName ?: "You",
                                        colorHex = "#006B5E",
                                        isViewed = false,
                                        size = 52.dp,
                                        mediaUri = myStatuses.first().mediaUri
                                    )
                                } else {
                                    MonogramAvatar(
                                        name = profile?.displayName ?: "You",
                                        colorHex = "#006B5E",
                                        size = 56.dp,
                                        imageUri = profile?.avatarUri
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .align(Alignment.BottomEnd)
                                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add status",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "My Status",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (myStatuses.isNotEmpty()) {
                                        "${myStatuses.size} active · ${formatRelativeTime(myStatuses.first().timestamp)}"
                                    } else {
                                        "Share a photo from gallery or a text update"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = launchGalleryPicker,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_add_gallery_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }
                            OutlinedButton(
                                onClick = { showTextComposer = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_add_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Text")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Your status updates stay encrypted and visible only to your contacts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (myStatuses.isNotEmpty()) {
                item {
                    Text(
                        text = "MY UPDATES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
                    )
                }
                items(myStatuses, key = { it.id }) { status ->
                    StatusListRow(
                        status = status,
                        onClick = { onOpenStatus(status.id) },
                        displayAuthor = if (!status.mediaUri.isNullOrBlank()) "Photo status" else "Text status"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 86.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }

            if (recentUpdates.isNotEmpty()) {
                item {
                    Text(
                        text = "RECENT UPDATES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
                    )
                }
                items(recentUpdates, key = { it.id }) { status ->
                    StatusListRow(status = status, onClick = { onOpenStatus(status.id) })
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 86.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }

            if (viewedUpdates.isNotEmpty()) {
                item {
                    Text(
                        text = "VIEWED UPDATES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
                    )
                }
                items(viewedUpdates, key = { it.id }) { status ->
                    StatusListRow(status = status, onClick = { onOpenStatus(status.id) })
                }
            }

            if (recentUpdates.isEmpty() && viewedUpdates.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.Image,
                            title = if (myStatuses.isEmpty()) "No status updates yet" else "No friend updates yet",
                            subtitle = if (myStatuses.isEmpty()) {
                                "Pick a photo from your gallery or share a text status."
                            } else {
                                "Add friends by Personal ID to see their updates here."
                            }
                        )
                        if (myStatuses.isEmpty()) {
                            Button(
                                onClick = launchGalleryPicker,
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .testTag("status_empty_gallery_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Add Status from Gallery")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTextComposer) {
        val swatches = listOf("#0B3D36", "#103B4A", "#5A3D1F", "#4A2959", "#692828")
        var caption by remember { mutableStateOf("") }
        var selectedHex by remember { mutableStateOf(swatches.first()) }

        AlertDialog(
            onDismissRequest = { showTextComposer = false },
            title = { Text("New Text Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(parseHexColor(selectedHex))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = caption.ifBlank { "What's happening today?" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = if (caption.isBlank()) 0.65f else 1f),
                            textAlign = TextAlign.Center,
                            maxLines = 3
                        )
                    }
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = { Text("Type your status…") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        swatches.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (selectedHex == hex) 3.dp else 1.dp,
                                        color = if (selectedHex == hex) MaterialTheme.colorScheme.primary else Color.White.copy(0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { selectedHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTextComposer = false
                        onPublishStatus(caption, selectedHex, null)
                    },
                    enabled = caption.isNotBlank()
                ) {
                    Text("Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextComposer = false }) { Text("Cancel") }
            }
        )
    }
    pendingPhotoUri?.let { chosenUri ->
        AlertDialog(
            onDismissRequest = {
                if (!isSavingPhoto) {
                    pendingPhotoUri = null
                    galleryCaption = ""
                    galleryError = null
                }
            },
            title = { Text("Preview Photo Status") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("status_gallery_preview_dialog")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0B3D36))
                    ) {
                        AsyncImage(
                            model = chosenUri,
                            contentDescription = "Selected gallery status preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        FilledTonalButton(
                            onClick = launchGalleryPicker,
                            enabled = !isSavingPhoto,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .testTag("status_gallery_change_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Change")
                        }
                    }

                    OutlinedTextField(
                        value = galleryCaption,
                        onValueChange = { galleryCaption = it },
                        placeholder = { Text("Add a caption (optional)…") },
                        maxLines = 3,
                        enabled = !isSavingPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("status_gallery_caption_input")
                    )

                    if (galleryError != null) {
                        Text(
                            text = galleryError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSavingPhoto = true
                        galleryError = null
                        val captionToSave = galleryCaption.trim().ifBlank { "Shared a photo" }
                        scope.launch {
                            val result = StatusMediaHelper.persistGalleryImage(context, chosenUri)
                            isSavingPhoto = false
                            result.onSuccess { persistedUri ->
                                pendingPhotoUri = null
                                galleryCaption = ""
                                onPublishStatus(captionToSave, "#0B3D36", persistedUri)
                            }.onFailure { err ->
                                galleryError = err.message ?: "Could not save photo from gallery"
                            }
                        }
                    },
                    enabled = !isSavingPhoto,
                    modifier = Modifier.testTag("status_gallery_post_button")
                ) {
                    if (isSavingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isSavingPhoto) "Saving…" else "Post")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPhotoUri = null
                        galleryCaption = ""
                        galleryError = null
                    },
                    enabled = !isSavingPhoto
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatusListRow(
    status: StatusUpdateEntity,
    onClick: () -> Unit,
    displayAuthor: String = status.authorName
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusRingAvatar(
            name = status.authorName,
            colorHex = status.avatarColorHex,
            isViewed = status.isViewed,
            size = 52.dp,
            drawableResName = status.drawableResName,
            mediaUri = status.mediaUri
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayAuthor,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatRelativeTime(status.timestamp)} · ${status.caption}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusViewerScreen(
    status: StatusUpdateEntity?,
    onBack: () -> Unit,
    onMarkViewed: (String) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onReply: (StatusUpdateEntity, String) -> Unit
) {
    BackHandler(onBack = onBack)

    if (status == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var replyText by remember { mutableStateOf("") }
    var targetProgress by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 6500),
        label = "status_progress"
    )

    LaunchedEffect(status.id) {
        onMarkViewed(status.id)
        targetProgress = 1f
        delay(6800)
        if (replyText.isBlank()) onBack()
    }

    val localRes = resolveDrawableRes(status.drawableResName)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(parseHexColor(status.backgroundColorHex))
    ) {
        if (!status.mediaUri.isNullOrBlank()) {
            AsyncImage(
                model = status.mediaUri,
                contentDescription = status.caption,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (localRes != null) {
            SafeDrawableImage(
                resId = localRes,
                contentDescription = status.caption,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x99000000), Color.Transparent, Color(0xCC000000))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonogramAvatar(
                        name = status.authorName,
                        colorHex = status.avatarColorHex,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (status.isMine) "My Status" else status.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${formatRelativeTime(status.timestamp)} · ${status.authorPersonalId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    if (status.isMine) {
                        IconButton(onClick = { onDeleteStatus(status.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }

            if (localRes == null && status.mediaUri.isNullOrBlank()) {
                Text(
                    text = status.caption,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if ((localRes != null || !status.mediaUri.isNullOrBlank()) && status.caption.isNotBlank()) {
                    Text(
                        text = status.caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (status.isMine) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${status.viewCount} views",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("Reply privately…", color = Color.White.copy(0.7f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(0.55f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color(0x44000000),
                                unfocusedContainerColor = Color(0x44000000)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = replyText.isNotBlank()) {
                                    onReply(status, replyText)
                                    replyText = ""
                                    onBack()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send encrypted reply",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
