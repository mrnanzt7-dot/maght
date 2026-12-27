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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.calls.CallMonitorService
import com.example.calls.IncomingCallPayload
import com.example.calls.MajlisNotificationHelper
import com.example.calls.ScreenShareService
import com.example.calls.VoiceEvents
import com.example.data.AppLockManager
import com.example.data.FavoritesStore
import com.example.data.MajlisRepository
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.ActiveRoute
import com.example.ui.MajlisTab
import com.example.ui.MajlisViewModel
import com.example.ui.components.VoiceMiniBar
import com.example.ui.screens.ActiveCallFullScreen
import com.example.ui.screens.AiAssistantSheetDialog
import com.example.ui.screens.AppLockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChannelChatScreen
import com.example.ui.screens.DirectChatScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.screens.MajlisHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceRoomScreen
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.MajlisAccentPreset
import com.example.ui.theme.MajlisOutlineSubtle
import com.example.ui.theme.MajlisSurfaceHighest
import com.example.ui.theme.MajlisTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StageTop
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        MajlisNotificationHelper.ensureChannels(this)
        handleCallIntent(intent)

        setContent {
            val favoritesStore = remember { FavoritesStore(applicationContext) }
            val accentKey by favoritesStore.accentKey.collectAsStateWithLifecycle()
            val themeMode by favoritesStore.themeMode.collectAsStateWithLifecycle()
            val isDark = themeMode != "light"
            MajlisTheme(
                darkTheme = isDark,
                accentPreset = MajlisAccentPreset.fromKey(accentKey)
            ) {
                MajlisRoot(favoritesStore = favoritesStore, isDarkTheme = isDark)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallIntent(intent)
    }

    private fun handleCallIntent(intent: Intent?) {
        if (intent == null) return
        val openChatUid = intent.getStringExtra(MajlisNotificationHelper.EXTRA_OPEN_CHAT_UID)
        if (!openChatUid.isNullOrBlank()) {
            intent.removeExtra(MajlisNotificationHelper.EXTRA_OPEN_CHAT_UID)
            VoiceEvents.emitOpenChat(openChatUid)
            return
        }
        val action = intent.getStringExtra(MajlisNotificationHelper.EXTRA_ACTION) ?: return
        if (action == MajlisNotificationHelper.ACTION_ANSWER_CALL) {
            val payload = IncomingCallPayload(
                callId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_ID).orEmpty(),
                callerId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALLER_ID).orEmpty(),
                callerName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALLER_NAME).orEmpty(),
                kind = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_KIND).orEmpty(),
                majlisId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_MAJLIS_ID).orEmpty(),
                channelId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CHANNEL_ID).orEmpty(),
                channelName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CHANNEL_NAME).orEmpty(),
                isTestCall = intent.getBooleanExtra(MajlisNotificationHelper.EXTRA_IS_TEST_CALL, false)
            )
            intent.removeExtra(MajlisNotificationHelper.EXTRA_ACTION)
            VoiceEvents.emitAnswerCall(payload)
        }
    }
}

@Composable
private fun MajlisRoot(favoritesStore: FavoritesStore, isDarkTheme: Boolean) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDarkTheme
                isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            AuthenticatedMajlisApp(
                firebaseUser = user,
                favoritesStore = favoritesStore,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

private data class NavDestination(
    val tab: MajlisTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val MajlisDestinations = listOf(
    NavDestination(MajlisTab.MESSAGES, "الدردشات", Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_messages"),
    NavDestination(MajlisTab.CALLS, "المكالمات", Icons.Rounded.Call, Icons.Outlined.Call, "nav_calls"),
    NavDestination(MajlisTab.SERVERS, "الغرف", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_servers"),
    NavDestination(MajlisTab.SETTINGS, "حسابي", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
private fun AuthenticatedMajlisApp(
    firebaseUser: FirebaseUser,
    favoritesStore: FavoritesStore,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val appLockManager = remember(context) { AppLockManager(context.applicationContext) }
    val appLockEnabled by appLockManager.enabled.collectAsStateWithLifecycle()
    val biometricEnabled by appLockManager.biometricEnabled.collectAsStateWithLifecycle()
    val isAppLocked by appLockManager.isLocked.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MajlisViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MajlisRepository.enableOfflinePersistence(db)
                MajlisViewModel(
                    repository = MajlisRepository(db),
                    currentUserId = firebaseUser.uid,
                    currentFirebaseUser = firebaseUser,
                    favoritesStore = favoritesStore,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, appLockManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    VoiceEvents.isAppInForeground = true
                    viewModel.setPresenceOnline(true)
                }
                Lifecycle.Event.ON_STOP -> {
                    VoiceEvents.isAppInForeground = false
                    viewModel.setPresenceOnline(false)
                    appLockManager.lockNow()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            VoiceEvents.isAppInForeground = true
            viewModel.setPresenceOnline(true)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            VoiceEvents.isAppInForeground = false
            viewModel.setPresenceOnline(false)
        }
    }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeRoute by viewModel.activeRoute.collectAsStateWithLifecycle()
    val majlisesState by viewModel.majlisesState.collectAsStateWithLifecycle()
    val selectedMajlis by viewModel.selectedMajlis.collectAsStateWithLifecycle()
    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeChannelMessagesState.collectAsStateWithLifecycle()
    val voiceMembersState by viewModel.activeVoiceMembersState.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val threadsState by viewModel.directThreadsState.collectAsStateWithLifecycle()
    val directMessagesState by viewModel.activeDirectMessagesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val activeVoice by viewModel.activeVoice.collectAsStateWithLifecycle()
    val activeCallBanner by viewModel.activeCallBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val favoriteUids by viewModel.favoriteUids.collectAsStateWithLifecycle()
    val accentKey by viewModel.accentKey.collectAsStateWithLifecycle()
    val iconKey by viewModel.iconKey.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val peerIsTyping by viewModel.peerIsTyping.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val blockedUsersState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val blockedUidSet by viewModel.blockedUidSet.collectAsStateWithLifecycle()
    val activeDirectThread by viewModel.activeDirectThread.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiIsGenerating by viewModel.aiIsGenerating.collectAsStateWithLifecycle()
    val dataSaverMode by viewModel.dataSaverMode.collectAsStateWithLifecycle()
    val workUids by viewModel.workUids.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val chatThemes by viewModel.chatThemes.collectAsStateWithLifecycle()
    val nicknames by viewModel.nicknames.collectAsStateWithLifecycle()
    val callAudioState by viewModel.callAudioState.collectAsStateWithLifecycle()
    val callAudioDetail by viewModel.callAudioDetail.collectAsStateWithLifecycle()
    val callMuted by viewModel.callMuted.collectAsStateWithLifecycle()
    val callSpeakerOn by viewModel.callSpeakerOn.collectAsStateWithLifecycle()

    var hasMicPermission by remember { mutableStateOf(com.example.calls.WebRtcCallEngine.hasMicPermission(context)) }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val notifGranted = results[Manifest.permission.POST_NOTIFICATIONS]
            ?: MajlisNotificationHelper.hasNotificationPermission(context)
        if (notifGranted) {
            CallMonitorService.start(context)
        }
        val micGranted = results[Manifest.permission.RECORD_AUDIO]
            ?: com.example.calls.WebRtcCallEngine.hasMicPermission(context)
        hasMicPermission = micGranted
        if (micGranted) {
            viewModel.retryCallAudioIfPermitted(context)
        } else {
            viewModel.emitFeedback("يرجى السماح بصلاحية الميكروفون للتحدث أثناء المكالمات")
        }
    }

    val micOnlyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.retryCallAudioIfPermitted(context)
            viewModel.emitFeedback("تم تفعيل الميكروفون بنجاح!")
        } else {
            viewModel.emitFeedback("لا يمكن سماع صوتك بدون السماح بصلاحية الميكروفون")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val permObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = com.example.calls.WebRtcCallEngine.hasMicPermission(context)
                if (granted && !hasMicPermission) {
                    viewModel.retryCallAudioIfPermitted(context)
                }
                hasMicPermission = granted
            }
        }
        lifecycleOwner.lifecycle.addObserver(permObserver)
        onDispose { lifecycleOwner.lifecycle.removeObserver(permObserver) }
    }

    LaunchedEffect(Unit) {
        val toRequest = mutableListOf<String>()
        if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
            toRequest.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !MajlisNotificationHelper.hasNotificationPermission(context)
        ) {
            toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        } else if (MajlisNotificationHelper.hasNotificationPermission(context)) {
            CallMonitorService.start(context)
        }
        if (toRequest.isNotEmpty()) {
            startupPermissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        VoiceEvents.answerCall.collect { payload ->
            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            viewModel.handleIncomingAnswerPayload(context, payload)
        }
    }

    LaunchedEffect(viewModel) {
        VoiceEvents.openChat.collect { otherUid ->
            viewModel.openDirectChat(otherUid)
        }
    }

    val hasRingingIncoming = activeCallBanner?.let {
        it.calleeId == firebaseUser.uid && it.status == "ringing"
    } == true

    val showBottomBar = activeRoute is ActiveRoute.Hub
    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val allBlockedUsers = (blockedUsersState as? UiState.Success)?.data.orEmpty()
    val allMajlises = (majlisesState as? UiState.Success)?.data.orEmpty()
    val allChannels = (channelsState as? UiState.Success)?.data.orEmpty()
    val voiceChannels = allChannels.filter { it.kind == "voice" }
    val allThreads = (threadsState as? UiState.Success)?.data.orEmpty()
    val unreadThreadsCount = allThreads.count {
        it.lastSenderId.isNotBlank() && it.lastSenderId != firebaseUser.uid && it.lastMessageStatus != "read"
    }
    val contactsCount = allProfiles.count { it.userId != firebaseUser.uid }
    val privateUser = (privateUserState as? UiState.Success)?.data

    val isVoiceRoomOpen = activeRoute is ActiveRoute.VoiceRoom || activeRoute is ActiveRoute.ActiveCall
    val cs = MaterialTheme.colorScheme
    val primary = cs.primary
    val primaryContainer = cs.primaryContainer
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = if (isVoiceRoomOpen) false else !isDarkTheme
                isAppearanceLightNavigationBars = if (isVoiceRoomOpen) false else !isDarkTheme
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isVoiceRoomOpen) StageTop else cs.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = if (isVoiceRoomOpen) StageTop else cs.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = cs.surfaceContainerHighest,
                        contentColor = cs.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail && showBottomBar) {
                    Column(
                        modifier = Modifier
                            .background(cs.surfaceContainerLowest)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AnimatedVisibility(visible = activeVoice != null) {
                            activeVoice?.let { session ->
                                VoiceMiniBar(
                                    session = session,
                                    onOpenRoom = { viewModel.openVoiceRoomScreen(session.majlisId, session.channelId) },
                                    onToggleMute = { viewModel.toggleMute() },
                                    onLeave = { viewModel.leaveVoiceRoom(context) }
                                )
                            }
                        }
                        HorizontalDivider(color = cs.outlineVariant, thickness = 1.dp)
                        NavigationBar(
                            containerColor = cs.surfaceContainerLowest,
                            tonalElevation = 0.dp
                        ) {
                            MajlisDestinations.forEach { dest ->
                                val selected = selectedTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    modifier = Modifier.testTag(dest.tag),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = primary,
                                        selectedTextColor = primary,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = cs.onSurfaceVariant,
                                        unselectedTextColor = cs.onSurfaceVariant
                                    ),
                                    icon = {
                                        when {
                                            dest.tab == MajlisTab.CALLS && hasRingingIncoming -> {
                                                BadgedBox(badge = { Badge(containerColor = CoralDestructive) }) {
                                                    Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                                }
                                            }
                                            dest.tab == MajlisTab.MESSAGES && unreadThreadsCount > 0 -> {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                                            Text(unreadThreadsCount.coerceAtMost(9).toString())
                                                        }
                                                    }
                                                ) {
                                                    Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                                }
                                            }
                                            else -> {
                                                Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && showBottomBar) {
                    NavigationRail(
                        containerColor = cs.surfaceContainerLowest,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding()
                    ) {
                        MajlisDestinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.tag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = primary,
                                    selectedTextColor = primary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant
                                ),
                                icon = {
                                    when {
                                        dest.tab == MajlisTab.CALLS && hasRingingIncoming -> {
                                            BadgedBox(badge = { Badge(containerColor = CoralDestructive) }) {
                                                Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                            }
                                        }
                                        dest.tab == MajlisTab.MESSAGES && unreadThreadsCount > 0 -> {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                                        Text(unreadThreadsCount.coerceAtMost(9).toString())
                                                    }
                                                }
                                            ) {
                                                Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                            }
                                        }
                                        else -> {
                                            Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, dest.label)
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val route = activeRoute) {
                        is ActiveRoute.TextChannel -> {
                            val majlis = (majlisesState as? UiState.Success)?.data?.firstOrNull { it.id == route.majlisId }
                            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == route.channelId }
                            val chatKey = "ch_${route.majlisId}_${route.channelId}"
                            ChannelChatScreen(
                                title = channel?.name ?: "قناة نصية",
                                subtitle = channel?.topic?.ifBlank { majlis?.name.orEmpty() } ?: majlis?.name.orEmpty(),
                                currentUserId = firebaseUser.uid,
                                messagesState = messagesState,
                                pinnedText = channel?.pinnedMessageText.orEmpty(),
                                pinnedSender = channel?.pinnedMessageSender.orEmpty(),
                                disappearAfterSec = channel?.disappearAfterSec ?: 0L,
                                chatThemeKey = chatThemes[chatKey] ?: "default",
                                isDarkTheme = isDarkTheme,
                                initialDraft = drafts[chatKey].orEmpty(),
                                dataSaverMode = dataSaverMode,
                                onDraftChange = { viewModel.setDraft(chatKey, it) },
                                onSelectChatTheme = { viewModel.setChatTheme(chatKey, it) },
                                onTranslateText = { viewModel.translateMessageText(it) },
                                onExtractTextFromImage = { viewModel.extractTextFromImage(it) },
                                onBack = { viewModel.navigateBack() },
                                onSend = { text, kind, replyTo, media, location, effect ->
                                    if (channel != null) viewModel.sendChannelMessage(channel, text, kind, replyTo, media, location, effect)
                                },
                                onReact = { msgId, current, emoji ->
                                    if (majlis != null && channel != null) {
                                        viewModel.toggleChannelReaction(majlis.id, channel.id, msgId, current, emoji)
                                    }
                                },
                                onPinMessage = { msgId, text, sender ->
                                    if (majlis != null && channel != null) {
                                        viewModel.pinChannelMessage(majlis.id, channel.id, msgId, text, sender)
                                    }
                                },
                                onSetDisappearTimer = { sec ->
                                    if (majlis != null && channel != null) {
                                        viewModel.setChannelDisappearTimer(majlis.id, channel.id, sec)
                                    }
                                },
                                onEditMessage = { msgId, newBody ->
                                    if (majlis != null && channel != null) {
                                        viewModel.editChannelMessage(majlis.id, channel.id, msgId, newBody)
                                    }
                                },
                                onUnsendMessage = { msgId ->
                                    if (majlis != null && channel != null) {
                                        viewModel.unsendChannelMessage(majlis.id, channel.id, msgId)
                                    }
                                },
                                onSummarize = { lines ->
                                    viewModel.summarizeChatWithAi(channel?.name ?: "قناة نصية", lines)
                                },
                                onNotice = { viewModel.emitFeedback(it) }
                            )
                        }

                        is ActiveRoute.VoiceRoom -> {
                            val majlis = (majlisesState as? UiState.Success)?.data?.firstOrNull { it.id == route.majlisId }
                            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == route.channelId }
                            VoiceRoomScreen(
                                majlisName = majlis?.name ?: activeVoice?.majlisName.orEmpty(),
                                channelName = channel?.name ?: activeVoice?.channelName ?: "غرفة صوتية",
                                currentUserId = firebaseUser.uid,
                                session = activeVoice,
                                membersState = voiceMembersState,
                                allProfiles = allProfiles,
                                onBack = { viewModel.navigateBack() },
                                onToggleMute = { viewModel.toggleMute() },
                                onToggleDeafen = { viewModel.toggleDeafen() },
                                onToggleSpeaker = { viewModel.toggleSpeaker(context) },
                                onScreenSharingChange = { viewModel.setScreenSharingState(it) },
                                onLeave = {
                                    ScreenShareService.stop(context)
                                    viewModel.leaveVoiceRoom(context)
                                },
                                onRingInvite = { target ->
                                    viewModel.startCall(
                                        callee = target,
                                        majlisId = route.majlisId,
                                        channelId = route.channelId,
                                        channelName = channel?.name ?: activeVoice?.channelName.orEmpty(),
                                        kind = "voice_invite"
                                    )
                                }
                            )
                        }

                        is ActiveRoute.DirectChat -> {
                            val peer = allProfiles.firstOrNull { it.userId == route.otherUid }
                            val chatKey = "dm_${route.otherUid}"
                            DirectChatScreen(
                                title = peer?.displayName ?: "عضو مجلس",
                                subtitle = peer?.usernameTag?.let { "@$it" }.orEmpty(),
                                peerProfile = peer,
                                directThread = activeDirectThread,
                                nickname = nicknames[route.otherUid].orEmpty(),
                                peerPhotoUrl = peer?.photoUrl.orEmpty(),
                                peerIsTyping = peerIsTyping,
                                pinnedText = activeDirectThread?.pinnedMessageText.orEmpty(),
                                pinnedSender = activeDirectThread?.pinnedMessageSender.orEmpty(),
                                disappearAfterSec = activeDirectThread?.disappearAfterSec ?: 0L,
                                chatThemeKey = chatThemes[chatKey] ?: "default",
                                isDarkTheme = isDarkTheme,
                                initialDraft = drafts[chatKey].orEmpty(),
                                dataSaverMode = dataSaverMode,
                                onDraftChange = { viewModel.setDraft(chatKey, it) },
                                onSelectChatTheme = { viewModel.setChatTheme(chatKey, it) },
                                onSaveNickname = { viewModel.setNickname(route.otherUid, it) },
                                onUpdateWatchState = { url, title, playing, posSec ->
                                    viewModel.updateWatchTogether(route.otherUid, url, title, playing, posSec)
                                },
                                onTranslateText = { viewModel.translateMessageText(it) },
                                onExtractTextFromImage = { viewModel.extractTextFromImage(it) },
                                currentUserId = firebaseUser.uid,
                                messagesState = directMessagesState,
                                onBack = { viewModel.navigateBack() },
                                onSend = { text, kind, replyTo, media, location, effect ->
                                    viewModel.sendDirectMessage(route.otherUid, text, kind, replyTo, media, location, effect)
                                },
                                onReact = { msgId, current, emoji ->
                                    viewModel.toggleDirectReaction(route.otherUid, msgId, current, emoji)
                                },
                                onSetTyping = { typing -> viewModel.setTyping(typing) },
                                onPinMessage = { msgId, text, sender ->
                                    viewModel.pinDirectMessage(route.otherUid, msgId, text, sender)
                                },
                                onSetDisappearTimer = { sec ->
                                    viewModel.setDirectDisappearTimer(route.otherUid, sec)
                                },
                                onEditMessage = { msgId, newBody ->
                                    viewModel.editDirectMessage(route.otherUid, msgId, newBody)
                                },
                                onUnsendMessage = { msgId ->
                                    viewModel.unsendDirectMessage(route.otherUid, msgId)
                                },
                                onSummarize = { lines ->
                                    viewModel.summarizeChatWithAi(peer?.displayName ?: "عضو مجلس", lines)
                                },
                                onBlockPeer = { target -> viewModel.blockUser(target) },
                                onReportPeer = { reason, details ->
                                    viewModel.submitReport(route.otherUid, reason, details)
                                },
                                onCallClick = {
                                    if (peer != null) viewModel.startCall(peer)
                                },
                                onNotice = { viewModel.emitFeedback(it) }
                            )
                        }

                        is ActiveRoute.AiAssistant -> {
                            AiAssistantSheetDialog(
                                messages = aiMessages,
                                isGenerating = aiIsGenerating,
                                title = route.title,
                                onBack = { viewModel.navigateBack() },
                                onSendPrompt = { viewModel.sendAiPrompt(it) },
                                onClear = { viewModel.clearAiChat() }
                            )
                        }

                        is ActiveRoute.ActiveCall -> {
                            val liveCall = activeCallBanner
                            if (liveCall == null) {
                                LaunchedEffect(Unit) { viewModel.navigateBack() }
                            } else {
                                val isIncoming = liveCall.calleeId == firebaseUser.uid
                                val peerId = if (isIncoming) liveCall.callerId else liveCall.calleeId
                                val peerPhotoUrl = allProfiles.firstOrNull { it.userId == peerId }?.photoUrl.orEmpty()
                                ActiveCallFullScreen(
                                    call = liveCall,
                                    currentUserId = firebaseUser.uid,
                                    peerPhotoUrl = peerPhotoUrl,
                                    callAudioState = callAudioState,
                                    callAudioDetail = callAudioDetail,
                                    isMuted = callMuted,
                                    isSpeakerOn = callSpeakerOn,
                                    onMinimize = { viewModel.navigateBack() },
                                    onToggleMute = { viewModel.toggleCallMute() },
                                    onToggleSpeaker = { viewModel.toggleCallSpeaker(context) },
                                    onVideoTap = {
                                        viewModel.emitFeedback("مكالمات الفيديو قيد التطوير — الصوت يعمل الآن")
                                    },
                                    onReconnectAudio = { viewModel.reconnectCallAudio(context, force = true) },
                                    onRequestMicPermission = {
                                        micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onEndCall = { viewModel.endCall(context, liveCall) }
                                )
                            }
                        }

                        ActiveRoute.Hub -> {
                            Crossfade(
                                targetState = selectedTab,
                                animationSpec = tween(durationMillis = 180),
                                label = "hubTabCrossfade"
                            ) { tab ->
                                when (tab) {
                                    MajlisTab.SERVERS -> MajlisHubScreen(
                                        currentUserId = firebaseUser.uid,
                                        allProfiles = allProfiles,
                                        majlisesState = majlisesState,
                                        selectedMajlis = selectedMajlis,
                                        channelsState = channelsState,
                                        activeVoice = activeVoice,
                                        isBusy = isBusy,
                                        onSelectMajlis = { viewModel.selectMajlis(it) },
                                        onOpenTextChannel = { m, c -> viewModel.openTextChannel(m.id, c.id) },
                                        onJoinVoiceRoom = { m, c -> viewModel.joinVoiceRoom(context, m, c) },
                                        onCreateMajlis = { n, d, i, ok -> viewModel.createMajlis(n, d, i, ok) },
                                        onJoinMajlisByCode = { code, ok -> viewModel.joinMajlisByCode(code, ok) },
                                        onCreateChannel = { n, k, t, ok -> viewModel.createChannel(n, k, t, ok) },
                                        onAddMember = { m, p -> viewModel.addMajlisMember(m, p) },
                                        onRemoveMember = { m, uid -> viewModel.removeMajlisMember(m, uid) },
                                        onToggleAdmin = { m, uid, makeAdmin -> viewModel.setMajlisAdmin(m, uid, makeAdmin) },
                                        myProfile = myProfile,
                                        onOpenSettings = { viewModel.selectTab(MajlisTab.SETTINGS) }
                                    )

                                    MajlisTab.MESSAGES -> DirectMessagesScreen(
                                        currentUserId = firebaseUser.uid,
                                        profilesState = profilesState,
                                        threadsState = threadsState,
                                        callsState = callsState,
                                        favoriteUids = favoriteUids,
                                        workUids = workUids,
                                        drafts = drafts,
                                        nicknames = nicknames,
                                        majlises = allMajlises,
                                        blockedUids = blockedUidSet,
                                        stories = allStories,
                                        voiceChannels = voiceChannels,
                                        activeVoiceChannelId = activeVoice?.channelId,
                                        inviteCode = selectedMajlis?.inviteCode,
                                        majlisName = selectedMajlis?.name,
                                        onOpenChat = { uid -> viewModel.openDirectChat(uid) },
                                        onCallMember = { peer -> viewModel.startCall(peer) },
                                        onToggleFavorite = { uid -> viewModel.toggleFavorite(uid) },
                                        onToggleWorkFolder = { uid -> viewModel.toggleWorkFolder(uid) },
                                        onOpenMajlis = { m ->
                                            viewModel.selectMajlis(m.id)
                                            viewModel.selectTab(MajlisTab.SERVERS)
                                        },
                                        onJoinVoiceChannel = { ch ->
                                            selectedMajlis?.let { m -> viewModel.joinVoiceRoom(context, m, ch) }
                                        },
                                        onAnswerCall = { call -> viewModel.answerCall(context, call) },
                                        onDeclineCall = { call -> viewModel.declineCall(context, call) },
                                        onEndCall = { call -> viewModel.endCall(context, call) },
                                        onOpenActiveCallScreen = { viewModel.openActiveCallScreen() },
                                        onUpdateNote = { note ->
                                            val p = myProfile
                                            viewModel.updateProfile(
                                                displayName = p?.displayName?.ifBlank { firebaseUser.displayName ?: "عضو مجلس" }
                                                    ?: firebaseUser.displayName ?: "عضو مجلس",
                                                bio = note,
                                                status = p?.status ?: "online"
                                            )
                                        },
                                        onQuickStatusChange = { status -> viewModel.updateStatusQuick(status) },
                                        onPublishStory = { text, img, bg -> viewModel.publishStory(text, img, bg) },
                                        onDeleteStory = { id -> viewModel.deleteStory(id) },
                                        onOpenAiAssistant = { viewModel.openAiAssistant() },
                                        onOpenRoomsTab = { viewModel.selectTab(MajlisTab.SERVERS) },
                                        onOpenSettingsTab = { viewModel.selectTab(MajlisTab.SETTINGS) }
                                    )

                                    MajlisTab.CALLS -> CallsScreen(
                                        currentUserId = firebaseUser.uid,
                                        profilesState = profilesState,
                                        callsState = callsState,
                                        favoriteUids = favoriteUids,
                                        voiceChannels = voiceChannels,
                                        activeVoiceChannelId = activeVoice?.channelId,
                                        callAudioState = callAudioState,
                                        callAudioDetail = callAudioDetail,
                                        callMuted = callMuted,
                                        callSpeakerOn = callSpeakerOn,
                                        hasMicPermission = hasMicPermission,
                                        sortMode = sortMode,
                                        inviteCode = selectedMajlis?.inviteCode,
                                        majlisName = selectedMajlis?.name,
                                        onSortModeChange = { viewModel.setSortMode(it) },
                                        onCallMember = { peer ->
                                            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            viewModel.startCall(peer)
                                        },
                                        onVideoCallMember = { peer ->
                                            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            viewModel.startCall(peer)
                                            viewModel.emitFeedback("تم بدء مكالمة صوتية (مكالمات الفيديو قيد التطوير)")
                                        },
                                        onOpenActiveCallScreen = { viewModel.openActiveCallScreen() },
                                        onJoinVoiceChannel = { ch ->
                                            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            selectedMajlis?.let { m -> viewModel.joinVoiceRoom(context, m, ch) }
                                        },
                                        onAnswerCall = { call ->
                                            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            viewModel.answerCall(context, call)
                                        },
                                        onDeclineCall = { call -> viewModel.declineCall(context, call) },
                                        onEndCall = { call -> viewModel.endCall(context, call) },
                                        onToggleCallMute = { viewModel.toggleCallMute() },
                                        onToggleCallSpeaker = { viewModel.toggleCallSpeaker(context) },
                                        onReconnectCallAudio = { viewModel.reconnectCallAudio(context, force = true) },
                                        onRequestMicPermission = {
                                            micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        onOpenChat = { uid -> viewModel.openDirectChat(uid) },
                                        onOpenRoomsTab = { viewModel.selectTab(MajlisTab.SERVERS) },
                                        onOpenSettings = { viewModel.selectTab(MajlisTab.SETTINGS) },
                                        onToggleFavorite = { uid -> viewModel.toggleFavorite(uid) },
                                        onQuickStatusChange = { status -> viewModel.updateStatusQuick(status) }
                                    )

                                    MajlisTab.SETTINGS -> SettingsScreen(
                                        profile = myProfile,
                                        privateUser = privateUser,
                                        currentAccentKey = accentKey,
                                        currentIconKey = iconKey,
                                        currentThemeMode = themeMode,
                                        joinedRoomsCount = allMajlises.size,
                                        favoritesCount = favoriteUids.size,
                                        contactsCount = contactsCount,
                                        inviteCode = selectedMajlis?.inviteCode,
                                        majlisName = selectedMajlis?.name,
                                        blockedUsers = allBlockedUsers,
                                        appLockEnabled = appLockEnabled,
                                        biometricEnabled = biometricEnabled,
                                        dataSaverMode = dataSaverMode,
                                        onSelectAccent = { key -> viewModel.setAccent(key) },
                                        onSelectIconStyle = { style -> viewModel.setIconStyle(context, style) },
                                        onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
                                        onToggleDataSaver = { enabled -> viewModel.setDataSaverMode(enabled) },
                                        onSaveProfile = { n, b, s -> viewModel.updateProfile(n, b, s) },
                                        onUpdatePreferences = { r, bg -> viewModel.updatePreferences(context, r, bg) },
                                        onEnableAppLock = { pin ->
                                            if (appLockManager.enableWithPin(pin, biometricEnabled)) {
                                                viewModel.emitFeedback("تم تفعيل قفل التطبيق بنجاح")
                                            }
                                        },
                                        onDisableAppLock = {
                                            appLockManager.disable()
                                            viewModel.emitFeedback("تم إلغاء قفل التطبيق")
                                        },
                                        onToggleBiometric = { enabled ->
                                            appLockManager.setBiometricEnabled(enabled)
                                        },
                                        onUnblockUser = { targetUid -> viewModel.unblockUser(targetUid) },
                                        onSignOut = {
                                            ScreenShareService.stop(context)
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onBeforeSignOut = { viewModel.cleanupBeforeSignOut(context) }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (appLockEnabled && isAppLocked) {
            AppLockOverlay(
                biometricEnabled = biometricEnabled,
                onVerifyPin = { pin -> appLockManager.verifyPin(pin) },
                onBiometricUnlocked = { appLockManager.unlockAfterBiometric() }
            )
        }
    }
}
