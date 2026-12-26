package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.PrivacyPreferences
import com.example.data.ThemeMode
import com.example.data.UserProfileEntity
import com.example.notifications.AppNotificationHelper
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.PersonalIdBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.shareText
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfileEntity?,
    privacyPrefs: PrivacyPreferences,
    lastKeyRotationMs: Long,
    onBack: () -> Unit,
    onUpdateProfile: (name: String, bio: String, mood: String, avatarUri: String?, identityType: String?, email: String?) -> Unit,
    onRegeneratePersonalId: () -> Unit,
    onRotateKeys: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetReadReceipts: (Boolean) -> Unit,
    onSetShowOnlineStatus: (Boolean) -> Unit,
    onSetKeyWarnings: (Boolean) -> Unit,
    onSetDisappearingHours: (Int) -> Unit,
    onSetNotifyVideoCalls: (Boolean) -> Unit,
    onSetNotifyVoiceMessages: (Boolean) -> Unit,
    onSetNotifyTextMessages: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    cloudUserEmail: String? = null,
    isGuestMode: Boolean = false,
    onSignOut: (() -> Unit)? = null,
    onRequestGoogleSignIn: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val currentProfile = profile ?: return
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showSwitchIdentityDialog by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(AppNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || AppNotificationHelper.hasNotificationPermission(context)
        if (hasNotifPermission) {
            onShowMessage("Push notifications enabled")
        } else {
            onShowMessage("Notification permission denied")
        }
    }

    val ensureNotifPermissionThen: (() -> Unit) -> Unit = { action ->
        if (AppNotificationHelper.hasNotificationPermission(context)) {
            hasNotifPermission = true
            action()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onShowMessage("Enable app notifications in system settings")
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateProfile(currentProfile.displayName, currentProfile.bio, currentProfile.statusMood, uri.toString(), null, null)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Profile & Privacy") },
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                    }
                }
            )
        }
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            MonogramAvatar(
                                name = profile.displayName,
                                colorHex = "#006B5E",
                                size = 86.dp,
                                imageUri = profile.avatarUri
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(30.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Change avatar",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentProfile.displayName,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Owner verified badge",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("profile_owner_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Owner",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.clickable { showSwitchIdentityDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentProfile.identityType == "GOOGLE") Icons.Rounded.AccountCircle else Icons.Rounded.Badge,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (currentProfile.identityType == "GOOGLE") {
                                        "Google ID · ${currentProfile.email.ifBlank { "Local" }}"
                                    } else {
                                        "Guest ID · Tap to switch"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${profile.statusMood} · ${profile.bio}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        PersonalIdBadge(
                            personalId = profile.personalId,
                            onCopy = {
                                copyToClipboard(context, "Aaj Personal ID", profile.personalId)
                                onShowMessage("Personal ID copied")
                            },
                            onShare = {
                                shareText(
                                    context,
                                    "My Vaibhav Calling Simulator ID",
                                    "Message me privately on Vaibhav Calling Simulator with Personal ID: ${profile.personalId}"
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRegeneratePersonalId,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New ID")
                            }
                            Button(
                                onClick = { showSwitchIdentityDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (profile.identityType == "GOOGLE") "Use Guest ID" else "Link Google ID")
                            }
                        }
                    }
                }
            }

            // End-to-End Encryption Vault
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "End-to-End Encryption Vault",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "EC P-256 PUBLIC KEY FINGERPRINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = profile.publicKeyFingerprint,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Cipher: AES-256-GCM · Updated ${formatRelativeTime(lastKeyRotationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRotateKeys,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rotate_keys_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Rotate Identity Keypair")
                        }
                    }
                }
            }

            // Push Notifications
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Push Notifications",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (!hasNotifPermission) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Allow notifications to get heads-up alerts for calls, voice notes, and texts.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = { ensureNotifPermissionThen {} },
                                        modifier = Modifier.testTag("grant_notifications_button")
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }

                        NotificationOptionRow(
                            icon = Icons.Rounded.Videocam,
                            title = "Video & Voice Calls",
                            subtitle = "Heads-up call alert with Answer & Decline",
                            checked = privacyPrefs.notifyVideoCalls,
                            switchTag = "notify_video_calls_switch",
                            testTag = "test_video_call_notif_button",
                            onCheckedChange = { enabled ->
                                onSetNotifyVideoCalls(enabled)
                                if (enabled && !hasNotifPermission) ensureNotifPermissionThen {}
                            },
                            onTestClick = {
                                ensureNotifPermissionThen {
                                    val sent = AppNotificationHelper.showCallNotification(
                                        context = context,
                                        contactName = "Vaibhav Call Test",
                                        personalId = currentProfile.personalId,
                                        callType = "VIDEO"
                                    )
                                    onShowMessage(if (sent) "Video call alert sent" else "Enable notifications in settings")
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        NotificationOptionRow(
                            icon = Icons.Rounded.Mic,
                            title = "Voice Messages",
                            subtitle = "Notify when a voice message is received",
                            checked = privacyPrefs.notifyVoiceMessages,
                            switchTag = "notify_voice_messages_switch",
                            testTag = "test_voice_message_notif_button",
                            onCheckedChange = { enabled ->
                                onSetNotifyVoiceMessages(enabled)
                                if (enabled && !hasNotifPermission) ensureNotifPermissionThen {}
                            },
                            onTestClick = {
                                ensureNotifPermissionThen {
                                    val sent = AppNotificationHelper.showVoiceMessageNotification(
                                        context = context,
                                        senderName = currentProfile.displayName,
                                        summaryText = "48 kHz HD voice message (0:12)"
                                    )
                                    onShowMessage(if (sent) "Voice message alert sent" else "Enable notifications in settings")
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        NotificationOptionRow(
                            icon = Icons.Rounded.Sms,
                            title = "Text Messages",
                            subtitle = "Notify for new encrypted text messages",
                            checked = privacyPrefs.notifyTextMessages,
                            switchTag = "notify_text_messages_switch",
                            testTag = "test_text_message_notif_button",
                            onCheckedChange = { enabled ->
                                onSetNotifyTextMessages(enabled)
                                if (enabled && !hasNotifPermission) ensureNotifPermissionThen {}
                            },
                            onTestClick = {
                                ensureNotifPermissionThen {
                                    val sent = AppNotificationHelper.showTextMessageNotification(
                                        context = context,
                                        senderName = currentProfile.displayName,
                                        messageText = "Encrypted text notification test from Vaibhav Calling Simulator"
                                    )
                                    onShowMessage(if (sent) "Text message alert sent" else "Enable notifications in settings")
                                }
                            }
                        )

                        Text(
                            text = "Uses native on-device Android push notifications. Cloud remote push is off in local-only mode.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Appearance & Privacy Controls
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = privacyPrefs.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = {
                                        Text(
                                            when (mode) {
                                                ThemeMode.SYSTEM -> "System"
                                                ThemeMode.LIGHT -> "Light"
                                                ThemeMode.DARK -> "Dark"
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        Text("Disappearing messages default", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Off", 24 to "24h", 168 to "7 days").forEach { (hours, label) ->
                                FilterChip(
                                    selected = privacyPrefs.disappearingMessagesHours == hours,
                                    onClick = { onSetDisappearingHours(hours) },
                                    leadingIcon = if (hours > 0) {
                                        { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(label) }
                                )
                            }
                        }

                        PrivacyToggleRow(
                            title = "Read receipts",
                            subtitle = "Show double-tick delivery confirmation",
                            checked = privacyPrefs.readReceiptsEnabled,
                            onCheckedChange = onSetReadReceipts
                        )
                        PrivacyToggleRow(
                            title = "Show online presence",
                            subtitle = "Let friends see when you are active",
                            checked = privacyPrefs.showOnlineStatus,
                            onCheckedChange = onSetShowOnlineStatus
                        )
                        PrivacyToggleRow(
                            title = "Security code change alerts",
                            subtitle = "Notify when a contact rotates their key",
                            checked = privacyPrefs.verifyKeysWarningEnabled,
                            onCheckedChange = onSetKeyWarnings
                        )
                    }
                }
            }

            // Active Firebase Cloud Sync or Guest ID Mode Card
            item {
                Surface(
                    color = if (isGuestMode) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isGuestMode) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Guest ID Mode (On-Device)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Your Guest ID is ${currentProfile.personalId}. Chats stay local on this phone. Sign in with Google to enable live cross-device Cloud Chats & call ringing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (onRequestGoogleSignIn != null) {
                                Button(
                                    onClick = onRequestGoogleSignIn,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_upgrade_google_button")
                                ) {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sign in with Google for Cloud Sync")
                                }
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Firebase Cloud Sync Active",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = buildString {
                                            append("Signed in with Google")
                                            if (!cloudUserEmail.isNullOrBlank()) append(" · $cloudUserEmail")
                                            append(". Cloud Chats sync across devices with participant-only Firestore rules.")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            if (onSignOut != null) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_sign_out_button")
                                ) {
                                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sign Out of Google")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(currentProfile.displayName) }
        var bio by remember { mutableStateOf(currentProfile.bio) }
        var mood by remember { mutableStateOf(currentProfile.statusMood) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mood,
                        onValueChange = { mood = it },
                        label = { Text("Status mood") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("About / Bio") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditDialog = false
                        onUpdateProfile(name, bio, mood, currentProfile.avatarUri, null, null)
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSwitchIdentityDialog) {
        val switchingToGoogle = currentProfile.identityType != "GOOGLE"
        var email by remember { mutableStateOf(currentProfile.email) }
        AlertDialog(
            onDismissRequest = { showSwitchIdentityDialog = false },
            title = {
                Text(if (switchingToGoogle) "Link Local Google ID" else "Switch to Guest ID")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (switchingToGoogle) {
                            "Save a Google email on your local profile. Enable Firebase later if you want live Google Sign-In & cloud sync."
                        } else {
                            "Switch back to an anonymous local Guest ID. Your Personal ID and encrypted chats stay intact."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (switchingToGoogle) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Google email") },
                            placeholder = { Text("you@gmail.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchIdentityDialog = false
                        onUpdateProfile(
                            currentProfile.displayName,
                            currentProfile.bio,
                            currentProfile.statusMood,
                            currentProfile.avatarUri,
                            if (switchingToGoogle) "GOOGLE" else "GUEST",
                            if (switchingToGoogle) email else ""
                        )
                    },
                    enabled = !switchingToGoogle || email.contains("@")
                ) {
                    Text(if (switchingToGoogle) "Save Google ID" else "Use Guest ID")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchIdentityDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NotificationOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTag: String,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    onTestClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(switchTag)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onTestClick,
                enabled = checked,
                modifier = Modifier.testTag(testTag)
            ) {
                Text("Send test alert")
            }
        }
    }
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
