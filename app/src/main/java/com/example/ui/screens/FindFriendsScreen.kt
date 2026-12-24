package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ContactEntity
import com.example.data.UserProfileEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.PersonalIdBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareText
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindFriendsScreen(
    profile: UserProfileEntity?,
    contacts: List<ContactEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onAddCustomPersonalId: (personalId: String, name: String) -> Unit,
    onAddExistingContact: (contactId: String, openChat: Boolean) -> Unit,
    onOpenChatForContact: (String) -> Unit,
    onStartVideoCall: (ContactEntity) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showAddByIdOrNameDialog by remember { mutableStateOf(false) }

    // Strictly only friends explicitly added by the user (zero phone contacts)
    val addedFriends = remember(contacts) {
        contacts.filter { it.hasInstalledApp && it.isFriend }
    }

    val matchingFriends = remember(addedFriends, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) addedFriends
        else addedFriends.filter {
            it.personalId.contains(q, ignoreCase = true) ||
                it.displayName.contains(q, ignoreCase = true)
        }
    }

    val trimmedQuery = searchQuery.trim()
    val looksLikeCode = remember(trimmedQuery) {
        val q = trimmedQuery.uppercase()
        q.startsWith("AAJ-") || (q.any { it.isDigit() } && !q.contains(" "))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("find_friends_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Add Friends") },
                actions = {
                    IconButton(
                        onClick = { showAddByIdOrNameDialog = true },
                        modifier = Modifier.testTag("add_custom_id_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Add friend")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top search bar of friend's name / code + Add Friend button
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
                    placeholder = { Text("Search friend's name or code") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_search_input")
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showAddByIdOrNameDialog = true }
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

            profile?.let {
                PersonalIdBadge(
                    personalId = it.personalId,
                    onCopy = {
                        copyToClipboard(context, "Aaj Personal ID", it.personalId)
                        onShowMessage("Personal ID copied")
                    },
                    onShare = {
                        shareText(
                            context,
                            "Add me on Vaibhav Calling Simulator",
                            "Add me privately on Vaibhav Calling Simulator using my Personal ID code: ${it.personalId}"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "No phone contacts are displayed on this app. Only add friends by their name or Personal ID code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val exactExists = matchingFriends.any {
                    it.personalId.equals(trimmedQuery, true) || it.displayName.equals(trimmedQuery, true)
                }
                if (trimmedQuery.isNotEmpty() && !exactExists) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (looksLikeCode) {
                                            "Add by code \"${trimmedQuery.uppercase()}\""
                                        } else {
                                            "Add \"$trimmedQuery\""
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = if (looksLikeCode) JetBrainsMonoFontFamily else MaterialTheme.typography.titleSmall.fontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Add this friend and open an encrypted chat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (looksLikeCode) {
                                            onAddCustomPersonalId(trimmedQuery, "")
                                        } else {
                                            onAddCustomPersonalId("", trimmedQuery)
                                        }
                                        onSearchQueryChange("")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("quick_add_friend_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                if (addedFriends.isNotEmpty()) {
                    item {
                        Text(
                            text = "FRIENDS (${addedFriends.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (matchingFriends.isEmpty() && trimmedQuery.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.PersonAdd,
                            title = "No friends added yet",
                            subtitle = "Use the search bar above or tap + to add a friend by name or Personal ID code."
                        )
                    }
                } else {
                    items(matchingFriends, key = { it.id }) { friend ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenChatForContact(friend.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonogramAvatar(
                                    name = friend.displayName,
                                    colorHex = friend.avatarColorHex,
                                    size = 48.dp,
                                    isOnline = friend.isOnline
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = friend.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = friend.personalId,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onToggleFavorite(friend.id, !friend.isFavorite) }) {
                                    Icon(
                                        imageVector = if (friend.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Favorite friend",
                                        tint = if (friend.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onStartVideoCall(friend) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Video call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onOpenChatForContact(friend.id) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = "Chat"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddByIdOrNameDialog) {
        AddFriendByNameOrCodeDialog(
            onDismiss = { showAddByIdOrNameDialog = false },
            onAdd = { code, name ->
                showAddByIdOrNameDialog = false
                onAddCustomPersonalId(code, name)
            }
        )
    }
}
