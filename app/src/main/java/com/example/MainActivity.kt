package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto.EncryptionManager
import com.example.data.AajDatabase
import com.example.data.AajRepository
import com.example.data.PreferencesManager
import com.example.data.ThemeMode
import com.example.notifications.AppNotificationHelper
import com.example.ui.AajViewModel
import com.example.ui.AppDestination
import com.example.ui.AppNotificationEvent
import com.example.ui.MainTab
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CommunitiesScreen
import com.example.ui.screens.CommunityDetailScreen
import com.example.ui.screens.FindFriendsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StatusScreen
import com.example.ui.screens.StatusViewerScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.theme.AajChatTheme

class MainActivity : ComponentActivity() {
    private val pendingNavIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppNotificationHelper.ensureChannels(applicationContext)
        pendingNavIntent.value = intent

        val db = AajDatabase.getInstance(applicationContext)
        val encryption = EncryptionManager(applicationContext)
        val prefs = PreferencesManager(applicationContext)
        val repository = AajRepository(db.aajDao(), encryption, prefs)

        setContent {
            val viewModel: AajViewModel = viewModel(factory = AajViewModel.factory(repository))
            val privacyPrefs by viewModel.privacyPrefs.collectAsStateWithLifecycle()
            val navIntent by pendingNavIntent.collectAsStateWithLifecycle()
            val darkTheme = when (privacyPrefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AajChatTheme(darkTheme = darkTheme) {
                AajChatApp(
                    viewModel = viewModel,
                    pendingIntent = navIntent,
                    onIntentConsumed = { pendingNavIntent.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNavIntent.value = intent
    }
}

@Composable
fun AajChatApp(
    viewModel: AajViewModel,
    pendingIntent: Intent? = null,
    onIntentConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val communities by viewModel.communities.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val privacyPrefs by viewModel.privacyPrefs.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val chatSearchQuery by viewModel.chatSearchQuery.collectAsStateWithLifecycle()
    val friendSearchQuery by viewModel.friendSearchQuery.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var askedNotifAtLaunch by rememberSaveable { mutableStateOf(false) }

    val launchNotifPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.showMessage("Push notifications enabled")
        } else {
            viewModel.showMessage("Enable notifications anytime in Profile & Privacy")
        }
    }

    LaunchedEffect(isInitialized) {
        if (isInitialized && !askedNotifAtLaunch) {
            askedNotifAtLaunch = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !AppNotificationHelper.hasNotificationPermission(context)
            ) {
                launchNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.notificationEvents.collect { event ->
            when (event) {
                is AppNotificationEvent.CallAlert -> {
                    AppNotificationHelper.showCallNotification(
                        context = context,
                        contactName = event.contactName,
                        personalId = event.personalId,
                        callType = event.callType,
                        contactId = event.contactId,
                        avatarColorHex = event.avatarColorHex,
                        conversationId = event.conversationId
                    )
                }
                is AppNotificationEvent.VoiceMessageAlert -> {
                    AppNotificationHelper.showVoiceMessageNotification(
                        context = context,
                        senderName = event.senderName,
                        summaryText = event.summaryText,
                        conversationId = event.conversationId
                    )
                }
                is AppNotificationEvent.TextMessageAlert -> {
                    AppNotificationHelper.showTextMessageNotification(
                        context = context,
                        senderName = event.senderName,
                        messageText = event.messageText,
                        conversationId = event.conversationId
                    )
                }
            }
        }
    }

    LaunchedEffect(pendingIntent, isInitialized, profile?.onboardingComplete) {
        val intent = pendingIntent ?: return@LaunchedEffect
        if (!isInitialized || profile?.onboardingComplete != true) return@LaunchedEffect
        when (intent.getStringExtra(AppNotificationHelper.EXTRA_NAV_TYPE)) {
            AppNotificationHelper.NAV_VIDEO_CALL -> {
                viewModel.openCallFromNotification(
                    contactId = intent.getStringExtra(AppNotificationHelper.EXTRA_CONTACT_ID) ?: "sim_notif",
                    contactName = intent.getStringExtra(AppNotificationHelper.EXTRA_CONTACT_NAME) ?: "Vaibhav Call",
                    personalId = intent.getStringExtra(AppNotificationHelper.EXTRA_PERSONAL_ID) ?: "HD-SIMULATOR",
                    avatarColorHex = intent.getStringExtra(AppNotificationHelper.EXTRA_AVATAR_HEX) ?: "#006B5E",
                    callType = intent.getStringExtra(AppNotificationHelper.EXTRA_CALL_TYPE) ?: "VIDEO",
                    conversationId = intent.getStringExtra(AppNotificationHelper.EXTRA_CONVERSATION_ID)
                )
            }
            AppNotificationHelper.NAV_CHAT_THREAD -> {
                val convId = intent.getStringExtra(AppNotificationHelper.EXTRA_CONVERSATION_ID)
                if (!convId.isNullOrBlank()) {
                    viewModel.openChat(convId)
                } else {
                    viewModel.selectTab(MainTab.CHATS)
                }
            }
            AppNotificationHelper.NAV_HOME_CALLS -> viewModel.selectTab(MainTab.CALLS)
            AppNotificationHelper.NAV_HOME_CHATS -> viewModel.selectTab(MainTab.CHATS)
        }
        onIntentConsumed()
    }

    if (!isInitialized || profile == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val activeProfile = profile!!
    if (!activeProfile.onboardingComplete) {
        OnboardingScreen(
            generatedPersonalId = activeProfile.personalId,
            fingerprintPreview = activeProfile.publicKeyFingerprint,
            onContinueGuest = { name ->
                viewModel.completeOnboarding("GUEST", name)
            },
            onContinueGoogleLocal = { name, email ->
                viewModel.completeOnboarding("GOOGLE", name, email)
            }
        )
        return
    }

    val currentDestination = backStack.lastOrNull() ?: AppDestination.Home
    val totalUnread = remember(conversations) { conversations.sumOf { it.unreadCount } }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = currentDestination,
            animationSpec = tween(durationMillis = 100),
            label = "destination_crossfade"
        ) { destination ->
            when (destination) {
                AppDestination.Home -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 700.dp

                        val tabContent: @Composable (Modifier) -> Unit = { contentMod ->
                            when (selectedTab) {
                                MainTab.CHATS -> ChatsScreen(
                                    profile = activeProfile,
                                    conversations = conversations,
                                    contacts = contacts,
                                    statuses = statuses,
                                    selectedFilter = chatFilter,
                                    searchQuery = chatSearchQuery,
                                    onSelectFilter = viewModel::setChatFilter,
                                    onSearchQueryChange = viewModel::setChatSearchQuery,
                                    onOpenChat = viewModel::openChat,
                                    onOpenFindFriends = { viewModel.navigateTo(AppDestination.FindFriends) },
                                    onOpenProfile = { viewModel.navigateTo(AppDestination.Profile) },
                                    onOpenStatusViewer = { viewModel.navigateTo(AppDestination.StatusViewer(it)) },
                                    onAddFriendQuick = viewModel::addFriendByPersonalId,
                                    onTogglePinned = viewModel::togglePinned,
                                    onToggleMuted = viewModel::toggleMuted,
                                    onToggleFavorite = viewModel::toggleConversationFavorite,
                                    onDeleteConversation = viewModel::deleteConversation,
                                    onCreateGroup = { name, desc, ids -> viewModel.createGroup(name, desc, ids) },
                                    modifier = contentMod
                                )

                                MainTab.STATUS -> StatusScreen(
                                    profile = activeProfile,
                                    statuses = statuses,
                                    onOpenStatus = { viewModel.navigateTo(AppDestination.StatusViewer(it)) },
                                    onPublishStatus = viewModel::publishStatus,
                                    modifier = contentMod
                                )

                                MainTab.COMMUNITIES -> CommunitiesScreen(
                                    communities = communities,
                                    conversations = conversations,
                                    onOpenCommunity = { viewModel.navigateTo(AppDestination.CommunityDetail(it)) },
                                    onOpenChannel = viewModel::openChat,
                                    onToggleJoin = viewModel::toggleCommunityJoined,
                                    onCreateCommunity = viewModel::createCommunity,
                                    modifier = contentMod
                                )

                                MainTab.CALLS -> CallsScreen(
                                    callLogs = callLogs,
                                    friends = friends,
                                    onStartCallFromLog = { log, type -> viewModel.startCallFromLog(log, type) },
                                    onStartCallContact = viewModel::startCall,
                                    onStartQuickSimulatedCall = viewModel::startQuickSimulatedCall,
                                    onClearHistory = viewModel::clearCallHistory,
                                    modifier = contentMod
                                )
                            }
                        }

                        if (useRail) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                TabIcon(tab = tab, selected = selected, unreadCount = totalUnread)
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                                tabContent(Modifier.weight(1f))
                            }
                        } else {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = selectedTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { viewModel.selectTab(tab) },
                                                icon = {
                                                    TabIcon(tab = tab, selected = selected, unreadCount = totalUnread)
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            ) { outerPadding ->
                                tabContent(Modifier.padding(bottom = outerPadding.calculateBottomPadding()))
                            }
                        }
                    }
                }

                is AppDestination.ChatThread -> {
                    val conv by viewModel.observeConversation(destination.conversationId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    val msgs by viewModel.observeMessages(destination.conversationId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val matchedContact = remember(conv, contacts) {
                        conv?.contactId?.let { id -> contacts.firstOrNull { it.id == id } }
                    }
                    LaunchedEffect(destination.conversationId, privacyPrefs.readReceiptsEnabled) {
                        if (privacyPrefs.readReceiptsEnabled) {
                            viewModel.markOutgoingMessagesSeen(destination.conversationId)
                        }
                    }
                    ChatThreadScreen(
                        conversation = conv,
                        contact = matchedContact,
                        messages = msgs,
                        onBack = { viewModel.navigateBack() },
                        onSendMessage = { text, uri, type ->
                            viewModel.sendMessage(destination.conversationId, text, uri, type)
                        },
                        onToggleReaction = viewModel::toggleReaction,
                        onDeleteMessage = viewModel::deleteMessage,
                        onStartVideoCall = {
                            conv?.let { viewModel.startCallFromConversation(it, "VIDEO") }
                        },
                        onStartVoiceCall = {
                            conv?.let { viewModel.startCallFromConversation(it, "VOICE") }
                        },
                        onTogglePinned = { pinned -> viewModel.togglePinned(destination.conversationId, pinned) },
                        onToggleMuted = { muted -> viewModel.toggleMuted(destination.conversationId, muted) },
                        onDeleteChat = { viewModel.deleteConversation(destination.conversationId) },
                        onShowMessage = viewModel::showMessage,
                        readReceiptsEnabled = privacyPrefs.readReceiptsEnabled
                    )
                }

                is AppDestination.VideoCall -> {
                    VideoCallScreen(
                        call = destination,
                        onSendInCallMessage = { msg -> viewModel.sendInCallMessage(destination, msg) },
                        onEndCall = { seconds, qualityLabel ->
                            viewModel.endAndLogCall(destination, seconds, qualityLabel)
                        }
                    )
                }

                is AppDestination.StatusViewer -> {
                    val status = remember(statuses, destination.statusId) {
                        statuses.firstOrNull { it.id == destination.statusId }
                    }
                    StatusViewerScreen(
                        status = status,
                        onBack = { viewModel.navigateBack() },
                        onMarkViewed = viewModel::markStatusViewed,
                        onDeleteStatus = viewModel::deleteStatus,
                        onReply = viewModel::replyToStatus
                    )
                }

                is AppDestination.CommunityDetail -> {
                    val community by viewModel.observeCommunity(destination.communityId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    val channels by viewModel.observeCommunityChannels(destination.communityId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    CommunityDetailScreen(
                        community = community,
                        channels = channels,
                        friends = friends,
                        onBack = { viewModel.navigateBack() },
                        onOpenChannel = viewModel::openChat,
                        onToggleJoin = { join -> viewModel.toggleCommunityJoined(destination.communityId, join) },
                        onPostAnnouncement = { text -> viewModel.postAnnouncement(destination.communityId, text) },
                        onCreateChannel = { name, desc, ids ->
                            viewModel.createGroup(name, desc, ids, destination.communityId)
                        }
                    )
                }

                AppDestination.FindFriends -> {
                    FindFriendsScreen(
                        profile = activeProfile,
                        contacts = contacts,
                        searchQuery = friendSearchQuery,
                        onSearchQueryChange = viewModel::setFriendSearchQuery,
                        onBack = { viewModel.navigateBack() },
                        onAddCustomPersonalId = viewModel::addFriendByPersonalId,
                        onAddExistingContact = viewModel::addExistingContact,
                        onOpenChatForContact = viewModel::openDirectChatForContact,
                        onStartVideoCall = { contact -> viewModel.startCall(contact, "VIDEO") },
                        onToggleFavorite = viewModel::toggleContactFavorite,
                        onShowMessage = viewModel::showMessage
                    )
                }

                AppDestination.Profile -> {
                    ProfileScreen(
                        profile = activeProfile,
                        privacyPrefs = privacyPrefs,
                        lastKeyRotationMs = viewModel.getLastKeyRotation(),
                        onBack = { viewModel.navigateBack() },
                        onUpdateProfile = viewModel::updateProfile,
                        onRegeneratePersonalId = viewModel::regeneratePersonalId,
                        onRotateKeys = viewModel::rotateKeys,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetReadReceipts = viewModel::setReadReceipts,
                        onSetShowOnlineStatus = viewModel::setShowOnlineStatus,
                        onSetKeyWarnings = viewModel::setKeyWarnings,
                        onSetDisappearingHours = viewModel::setDisappearingHours,
                        onSetNotifyVideoCalls = viewModel::setNotifyVideoCalls,
                        onSetNotifyVoiceMessages = viewModel::setNotifyVoiceMessages,
                        onSetNotifyTextMessages = viewModel::setNotifyTextMessages,
                        onShowMessage = viewModel::showMessage
                    )
                }
            }
        }

        // Overlay snackbar for sub-screens outside Home Scaffold
        if (currentDestination != AppDestination.Home && currentDestination !is AppDestination.VideoCall) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun TabIcon(
    tab: MainTab,
    selected: Boolean,
    unreadCount: Int
) {
    val icon = when (tab) {
        MainTab.CHATS -> if (selected) Icons.AutoMirrored.Rounded.Chat else Icons.AutoMirrored.Outlined.Chat
        MainTab.STATUS -> if (selected) Icons.Rounded.DataUsage else Icons.Outlined.DataUsage
        MainTab.COMMUNITIES -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
        MainTab.CALLS -> if (selected) Icons.Rounded.Call else Icons.Outlined.Call
    }

    if (tab == MainTab.CHATS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(unreadCount.coerceAtMost(99).toString()) }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
