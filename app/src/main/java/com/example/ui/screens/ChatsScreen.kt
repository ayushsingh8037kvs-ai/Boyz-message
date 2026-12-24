package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ContactEntity
import com.example.data.ConversationEntity
import com.example.data.StatusUpdateEntity
import com.example.data.UserProfileEntity
import com.example.ui.ChatFilter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LocalModeBanner
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.StatusRingAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    profile: UserProfileEntity?,
    conversations: List<ConversationEntity>,
    contacts: List<ContactEntity>,
    statuses: List<StatusUpdateEntity>,
    selectedFilter: ChatFilter,
    searchQuery: String,
    onSelectFilter: (ChatFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenFindFriends: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenStatusViewer: (String) -> Unit,
    onAddFriendQuick: (personalId: String, name: String) -> Unit,
    onTogglePinned: (String, Boolean) -> Unit,
    onToggleMuted: (String, Boolean) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onCreateGroup: (name: String, desc: String, memberIds: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewActionSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }

    val contactMap = remember(contacts) { contacts.associateBy { it.id } }

    val filteredConversations = remember(conversations, selectedFilter, searchQuery) {
        conversations.filter { conv ->
            val matchesFilter = when (selectedFilter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> conv.unreadCount > 0
                ChatFilter.GROUPS -> conv.type == "GROUP" || conv.type == "COMMUNITY_CHANNEL"
                ChatFilter.FAVORITES -> conv.isFavorite
            }
            val matchesQuery = searchQuery.isBlank() ||
                conv.title.contains(searchQuery, ignoreCase = true) ||
                conv.lastMessagePreview.contains(searchQuery, ignoreCase = true) ||
                conv.description.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val trimmedQuery = searchQuery.trim()
    val looksLikeCode = remember(trimmedQuery) {
        val q = trimmedQuery.uppercase()
        q.startsWith("AAJ-") || (q.any { it.isDigit() } && !q.contains(" "))
    }
    val exactConversationMatch = remember(conversations, trimmedQuery) {
        trimmedQuery.isNotEmpty() && conversations.any {
            it.title.equals(trimmedQuery, true) || it.description.contains(trimmedQuery, true)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Vaibhav Calling Simulator",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "End-to-end encrypted",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .size(13.dp)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAddFriendDialog = true },
                        modifier = Modifier.testTag("chats_add_friend_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "Add friends by name or code"
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("chats_profile_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        MonogramAvatar(
                            name = profile?.displayName ?: "You",
                            colorHex = "#006B5E",
                            size = 34.dp,
                            imageUri = profile?.avatarUri
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewActionSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("chats_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New chat or group"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Always-visible Friend Name / Code Search Bar + Add Friend Button at the top
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                "Search friend's name or code…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chats_search_input")
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showAddFriendDialog = true }
                            .testTag("top_add_friend_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "Add friend",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Inline one-tap Add Friend action whenever user types a name or code
            if (trimmedQuery.isNotEmpty() && !exactConversationMatch) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (looksLikeCode) {
                                        "Add friend code \"${trimmedQuery.uppercase()}\""
                                    } else {
                                        "Add \"$trimmedQuery\" as friend"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = if (looksLikeCode) JetBrainsMonoFontFamily else MaterialTheme.typography.titleSmall.fontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Start an encrypted chat — no phone contacts used.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (looksLikeCode) onAddFriendQuick(trimmedQuery, "")
                                    else onAddFriendQuick("", trimmedQuery)
                                    onSearchQueryChange("")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("inline_add_friend_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }
            }

            if (statuses.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(statuses.take(8), key = { it.id }) { status ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenStatusViewer(status.id) }
                                    .padding(vertical = 2.dp)
                            ) {
                                StatusRingAvatar(
                                    name = status.authorName,
                                    colorHex = status.avatarColorHex,
                                    isViewed = status.isViewed,
                                    size = 50.dp,
                                    drawableResName = status.drawableResName,
                                    mediaUri = status.mediaUri
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (status.isMine) "You" else status.authorName.substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(filter) },
                            label = {
                                val unreadCount = if (filter == ChatFilter.UNREAD) {
                                    conversations.count { it.unreadCount > 0 }
                                } else 0
                                Text(
                                    if (unreadCount > 0) "${filter.label} ($unreadCount)"
                                    else filter.label
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                LocalModeBanner(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (filteredConversations.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            title = if (trimmedQuery.isNotEmpty()) "No matching friend found" else "No friends or chats yet",
                            subtitle = "No phone contacts are displayed in Vaibhav Calling Simulator. Search a friend's name or Personal ID code at the top to add them."
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Button(
                                onClick = { showAddFriendDialog = true },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Friend")
                            }
                            TextButton(
                                onClick = onOpenFindFriends,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("My ID & Friends")
                            }
                        }
                    }
                }
            } else {
                items(filteredConversations, key = { it.id }) { conversation ->
                    val contact = conversation.contactId?.let { contactMap[it] }
                    var showMenu by remember { mutableStateOf(false) }

                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onOpenChat(conversation.id) },
                                    onLongClick = { showMenu = true }
                                )
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                .testTag("conversation_item_${conversation.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonogramAvatar(
                                name = conversation.title,
                                colorHex = conversation.avatarColorHex,
                                size = 54.dp,
                                isOnline = contact?.isOnline == true,
                                iconOverride = when (conversation.type) {
                                    "GROUP" -> Icons.Rounded.Groups
                                    "COMMUNITY_CHANNEL" -> Icons.Rounded.Forum
                                    else -> null
                                }
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = conversation.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (conversation.isFavorite) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Favorite",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (conversation.isPinned) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = "Pinned",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (conversation.isMuted) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsOff,
                                            contentDescription = "Muted",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = formatRelativeTime(conversation.lastMessageTimestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (conversation.unreadCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (conversation.isE2eeEnabled) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = conversation.lastMessagePreview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (conversation.unreadCount > 0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (conversation.unreadCount > 0) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = conversation.unreadCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (conversation.isPinned) "Unpin chat" else "Pin chat") },
                                onClick = {
                                    showMenu = false
                                    onTogglePinned(conversation.id, !conversation.isPinned)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (conversation.isFavorite) "Remove favorite" else "Add to favorites") },
                                onClick = {
                                    showMenu = false
                                    onToggleFavorite(conversation.id, !conversation.isFavorite)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (conversation.isMuted) "Unmute" else "Mute notifications") },
                                onClick = {
                                    showMenu = false
                                    onToggleMuted(conversation.id, !conversation.isMuted)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete chat") },
                                onClick = {
                                    showMenu = false
                                    onDeleteConversation(conversation.id)
                                }
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(start = 84.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }

    if (showNewActionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewActionSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Start a private conversation",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                ActionSheetRow(
                    icon = Icons.Rounded.PersonAdd,
                    title = "Add Friend by Name or Code",
                    subtitle = "No phone contacts displayed or imported",
                    onClick = {
                        showNewActionSheet = false
                        showAddFriendDialog = true
                    }
                )
                ActionSheetRow(
                    icon = Icons.Rounded.GroupAdd,
                    title = "New Encrypted Group",
                    subtitle = "Create a private multi-member chat room",
                    onClick = {
                        showNewActionSheet = false
                        showCreateGroupDialog = true
                    }
                )
            }
        }
    }

    if (showAddFriendDialog) {
        AddFriendByNameOrCodeDialog(
            onDismiss = { showAddFriendDialog = false },
            onAdd = { code, name ->
                showAddFriendDialog = false
                onAddFriendQuick(code, name)
            }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            friends = contacts.filter { it.isFriend },
            title = "New Encrypted Group",
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, desc, ids ->
                showCreateGroupDialog = false
                onCreateGroup(name, desc, ids)
            }
        )
    }
}

@Composable
fun AddFriendByNameOrCodeDialog(
    onDismiss: () -> Unit,
    onAdd: (personalId: String, name: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var personalId by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Friend") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your friend's name or Vaibhav Calling Simulator Personal ID code. Phone contacts are never used or shown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Friend's Name") },
                    placeholder = { Text("e.g. Rohan") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_friend_name_input")
                )
                OutlinedTextField(
                    value = personalId,
                    onValueChange = { personalId = it.uppercase() },
                    label = { Text("Personal ID Code (optional)") },
                    placeholder = { Text("AAJ-4821-ABCD") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_friend_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(personalId.trim(), name.trim()) },
                enabled = name.trim().isNotEmpty() || personalId.trim().isNotEmpty(),
                modifier = Modifier.testTag("dialog_confirm_add_friend_button")
            ) {
                Text("Add & Chat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CreateGroupDialog(
    friends: List<ContactEntity>,
    title: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, selectedIds: List<String>) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (friends.isNotEmpty()) {
                    Text(
                        text = "Add friends",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    friends.take(5).forEach { friend ->
                        val checked = friend.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) selectedIds.remove(friend.id)
                                    else selectedIds.add(friend.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedIds.add(friend.id)
                                    else selectedIds.remove(friend.id)
                                }
                            )
                            Text(
                                text = "${friend.displayName} (${friend.personalId.takeLast(4)})",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(groupName.trim(), description.trim(), selectedIds.toList()) },
                enabled = groupName.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
