package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.sp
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
import com.example.calls.InAppMessagePayload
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
import com.example.ui.components.InAppMessageBanner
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
import com.example.ui.screens.MiniAudioPlayerBar
import com.example.ui.screens.SavedMessagesScreen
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

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isCallActiveForPip) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(9, 16))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    private fun handleCallIntent(intent: Intent?) {
        if (intent == null) return
        // Direct Share (ACTION_SEND)
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            if (shared.isNotBlank()) {
                pendingSharedText = shared
                intent.removeExtra(Intent.EXTRA_TEXT)
            }
            return
        }
        // Native App Shortcuts
        val shortcut = intent.getStringExtra("shortcut_action")
        if (!shortcut.isNullOrBlank()) {
            pendingShortcutAction = shortcut
            intent.removeExtra("shortcut_action")
            return
        }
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

    companion object {
        @Volatile
        var isCallActiveForPip: Boolean = false

        @Volatile
        var pendingSharedText: String? = null

        @Volatile
        var pendingShortcutAction: String? = null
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
    NavDestination(MajlisTab.MESSAGES, "الدردشات", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    NavDestination(MajlisTab.SERVERS, "الغرف", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_servers"),
    NavDestination(MajlisTab.CALLS, "المكالمات", Icons.Rounded.Notifications, Icons.Outlined.NotificationsNone, "nav_calls"),
    NavDestination(MajlisTab.SETTINGS, "القائمة", Icons.Rounded.Menu, Icons.Rounded.Menu, "nav_settings")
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
    val screenFramesState by viewModel.activeScreenFramesState.collectAsStateWithLifecycle()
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
    val pinnedChatUids by viewModel.pinnedChatUids.collectAsStateWithLifecycle()
    val archivedUids by viewModel.archivedUids.collectAsStateWithLifecycle()
    val acceptedRequestUids by viewModel.acceptedRequestUids.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val quietModeEnabled by viewModel.quietModeEnabled.collectAsStateWithLifecycle()
    val hideNotifPreview by viewModel.hideNotifPreview.collectAsStateWithLifecycle()
    val activityStatus by viewModel.activityStatus.collectAsStateWithLifecycle()
    val savedMessages by viewModel.savedMessages.collectAsStateWithLifecycle()
    var showSavedMessages by remember { mutableStateOf(false) }
    val callAudioState by viewModel.callAudioState.collectAsStateWithLifecycle()
    val callAudioDetail by viewModel.callAudioDetail.collectAsStateWithLifecycle()
    val callMuted by viewModel.callMuted.collectAsStateWithLifecycle()
    val callSpeakerOn by viewModel.callSpeakerOn.collectAsStateWithLifecycle()
    val callVideoEnabled by viewModel.callVideoEnabled.collectAsStateWithLifecycle()
    val callRemoteVideoActive by viewModel.callRemoteVideoActive.collectAsStateWithLifecycle()
    val callRemoteStreamId by viewModel.callRemoteStreamId.collectAsStateWithLifecycle()
    val chatFontScale by viewModel.chatFontScale.collectAsStateWithLifecycle()
    val lockedChatUids by viewModel.lockedChatUids.collectAsStateWithLifecycle()
    val selectiveGhostAllowedUids by viewModel.selectiveGhostAllowedUids.collectAsStateWithLifecycle()
    val sharedNotes by viewModel.sharedNotes.collectAsStateWithLifecycle()
    val dataUsageSentBytes by viewModel.dataUsageSentBytes.collectAsStateWithLifecycle()
    val dataUsageRecvBytes by viewModel.dataUsageRecvBytes.collectAsStateWithLifecycle()
    val acceptedGroupRules by viewModel.acceptedGroupRules.collectAsStateWithLifecycle()
    val inviteReferrals by viewModel.inviteReferrals.collectAsStateWithLifecycle()
    val lastSeenRemoteBuild by viewModel.lastSeenRemoteBuild.collectAsStateWithLifecycle()
    val versionConfig by viewModel.versionConfigState.collectAsStateWithLifecycle()
    val liveConfig by viewModel.liveConfigState.collectAsStateWithLifecycle()
    val globalAnnouncement by viewModel.globalAnnouncementState.collectAsStateWithLifecycle()
    val isDecoyMode by appLockManager.isDecoyMode.collectAsStateWithLifecycle()
    val playingMeta by com.example.data.VoiceNotePlayer.playingMeta.collectAsStateWithLifecycle()
    val playingPaused by com.example.data.VoiceNotePlayer.isPaused.collectAsStateWithLifecycle()
    val playingProgress by com.example.data.VoiceNotePlayer.progress.collectAsStateWithLifecycle()
    val playingSpeed by com.example.data.VoiceNotePlayer.speed.collectAsStateWithLifecycle()
    var dismissedUpdateVersion by remember { mutableStateOf("") }
    var activeInAppMessage by remember { mutableStateOf<InAppMessagePayload?>(null) }
    var miniCallOffsetX by remember { mutableFloatStateOf(24f) }
    var miniCallOffsetY by remember { mutableFloatStateOf(160f) }

    LaunchedEffect(activeCallBanner?.id, activeCallBanner?.status) {
        MainActivity.isCallActiveForPip = activeCallBanner?.status == "answered" || activeCallBanner?.status == "ringing"
    }

    LaunchedEffect(Unit) {
        MainActivity.pendingShortcutAction?.let { act ->
            MainActivity.pendingShortcutAction = null
            when (act) {
                "saved_notes" -> showSavedMessages = true
                "qr_card" -> viewModel.selectTab(MajlisTab.SETTINGS)
                "new_message" -> viewModel.selectTab(MajlisTab.MESSAGES)
            }
        }
        MainActivity.pendingSharedText?.let { shared ->
            MainActivity.pendingSharedText = null
            viewModel.addSavedNote(shared, "مشاركة سريعة")
            viewModel.emitFeedback("تم حفظ النص المشارَك في الرسائل المحفوظة")
            showSavedMessages = true
        }
    }

    var hasMicPermission by remember { mutableStateOf(com.example.calls.WebRtcCallEngine.hasMicPermission(context)) }
    var pendingVideoToggleAfterPermission by remember { mutableStateOf(false) }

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

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingVideoToggleAfterPermission) {
                pendingVideoToggleAfterPermission = false
                viewModel.toggleCallVideo(context)
            }
        } else {
            pendingVideoToggleAfterPermission = false
            viewModel.emitFeedback("يرجى السماح بصلاحية الكاميرا لتشغيل الفيديو")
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
            activeInAppMessage = null
            viewModel.openDirectChat(otherUid)
        }
    }

    LaunchedEffect(viewModel, isAppLocked) {
        VoiceEvents.inAppMessage.collect { incoming ->
            if (isAppLocked) {
                MajlisNotificationHelper.showMessageNotification(
                    context = context,
                    otherUid = incoming.otherUid,
                    senderName = incoming.senderName,
                    messageText = incoming.messageText,
                    senderPhotoUrl = incoming.senderPhotoUrl
                )
            } else if (VoiceEvents.currentlyOpenChatUid != incoming.otherUid) {
                val cachedProfile = (profilesState as? UiState.Success)?.data?.firstOrNull { it.userId == incoming.otherUid }
                activeInAppMessage = incoming.copy(
                    senderName = incoming.senderName.ifBlank { cachedProfile?.displayName.orEmpty() },
                    senderPhotoUrl = incoming.senderPhotoUrl.ifBlank { cachedProfile?.photoUrl.orEmpty() }
                )
            }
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
    val allCallsList = (callsState as? UiState.Success)?.data.orEmpty()
    val hasMissedOrRingingCalls = allCallsList.any {
        it.calleeId == firebaseUser.uid && (it.status == "ringing" || it.status == "missed")
    }
    val hasActiveVoiceRoom = voiceChannels.isNotEmpty()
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
                            .fillMaxWidth()
                            .background(Color.Black)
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MajlisDestinations.forEach { dest ->
                                val selected = selectedTab == dest.tab
                                val showRedDot = when (dest.tab) {
                                    MajlisTab.CALLS -> hasRingingIncoming || hasMissedOrRingingCalls
                                    MajlisTab.SERVERS -> hasActiveVoiceRoom && !selected
                                    MajlisTab.MESSAGES -> unreadThreadsCount > 0 && !selected
                                    else -> false
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { viewModel.selectTab(dest.tab) }
                                        )
                                        .testTag(dest.tag),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Rounded dark gray pill (#262626) only behind the active tab icon
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 74.dp, height = 42.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(Color(0xFF262626))
                                        )
                                    }
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            tint = if (selected) Color(0xFF0084FF) else Color(0xFF9BA0A6),
                                            modifier = Modifier.size(27.dp)
                                        )
                                        if (showRedDot) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 4.dp, y = (-3).dp)
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF3B30))
                                            )
                                        }
                                    }
                                }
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

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Persistent Top Mini Audio Player Bar
                    playingMeta?.let { meta ->
                        MiniAudioPlayerBar(
                            meta = meta,
                            isPaused = playingPaused,
                            progress = playingProgress,
                            speed = playingSpeed,
                            onTogglePause = { com.example.data.VoiceNotePlayer.togglePauseResume() },
                            onCycleSpeed = {
                                val next = com.example.data.VoiceNotePlayer.cycleSpeed()
                                viewModel.setPlaybackSpeed(next)
                            },
                            onClose = { com.example.data.VoiceNotePlayer.stop() }
                        )
                    }
                    // Live Remote Config Update Banner
                    val rc = liveConfig
                    if (rc != null && rc.build_number > lastSeenRemoteBuild && rc.build_number > 0L) {
                        Surface(
                            color = Color(0xFF0E3A2F),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = rc.welcome_message.ifBlank { "يتوفر تحديث مباشر لإعدادات مجلس" },
                                    color = Color(0xFFA7F3D0),
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.markRemoteBuildApplied(rc.build_number) }) {
                                    Text("تحديث الآن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (val route = activeRoute) {
                        is ActiveRoute.TextChannel -> {
                            val majlis = (majlisesState as? UiState.Success)?.data?.firstOrNull { it.id == route.majlisId }
                            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == route.channelId }
                            val chatKey = "ch_${route.majlisId}_${route.channelId}"
                            ChannelChatScreen(
                                title = majlis?.name ?: channel?.name ?: "مجموعة",
                                subtitle = if (majlis != null) "${majlis.memberUids.size} أعضاء في المجموعة" else channel?.topic.orEmpty(),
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
                                onSend = { text, kind, replyTo, media, location, effect, spoiler ->
                                    if (channel != null) viewModel.sendChannelMessage(channel, text, kind, replyTo, media, location, effect, spoiler)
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
                                onRestoreMessage = { msgId, origBody ->
                                    if (majlis != null && channel != null) {
                                        viewModel.restoreChannelMessage(majlis.id, channel.id, msgId, origBody)
                                    }
                                },
                                onToggleBroadcast = { enabled ->
                                    if (majlis != null) viewModel.setMajlisBroadcast(majlis.id, enabled)
                                },
                                onForwardToUser = { user, msg ->
                                    viewModel.forwardDirectMessage(user.userId, msg.body, msg.kind, msg.spoiler)
                                },
                                onSaveToNotes = { msg ->
                                    viewModel.addSavedNote(com.example.ui.screens.messagePreviewText(msg), msg.senderName)
                                },
                                onTranscribeVoice = { b64, mime -> viewModel.transcribeVoiceNote(b64, mime) },
                                onAskInlineHelper = { q, lines ->
                                    viewModel.askInlineHelper(majlis?.name ?: channel?.name ?: "مجموعة", q, lines)
                                },
                                observeWhiteboard = viewModel.observeChannelWhiteboard(route.majlisId, route.channelId),
                                onSaveWhiteboard = { json ->
                                    viewModel.saveChannelWhiteboard(route.majlisId, route.channelId, majlis?.memberUids.orEmpty(), json)
                                },
                                onSummarize = { lines ->
                                    viewModel.summarizeChatWithAi(channel?.name ?: "قناة نصية", lines)
                                },
                                onNotice = { viewModel.emitFeedback(it) },
                                groupPeerPhotoUrls = majlis?.memberUids.orEmpty()
                                    .filter { it != firebaseUser.uid }
                                    .mapNotNull { uid -> allProfiles.firstOrNull { it.userId == uid }?.photoUrl },
                                groupPeerNames = majlis?.memberUids.orEmpty()
                                    .filter { it != firebaseUser.uid }
                                    .mapNotNull { uid -> allProfiles.firstOrNull { it.userId == uid }?.displayName },
                                groupMemberUids = majlis?.memberUids.orEmpty(),
                                allProfiles = allProfiles,
                                groupMajlis = majlis,
                                onGroupAudioCall = {
                                    if (majlis != null) {
                                        if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                            micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                        val voiceCh = voiceChannels.firstOrNull()
                                        viewModel.startGroupCallAndPostCard(context, majlis, channel, voiceCh, isVideo = false)
                                    }
                                },
                                onGroupVideoCall = {
                                    if (majlis != null) {
                                        if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                            micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                        if (viewModel.isZegoConfigured &&
                                            !com.example.calls.ZegoCallEngine.hasCameraPermission(context)
                                        ) {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                        val voiceCh = voiceChannels.firstOrNull()
                                        viewModel.startGroupCallAndPostCard(context, majlis, channel, voiceCh, isVideo = true)
                                    }
                                },
                                onGroupJoinCall = {
                                    val voiceCh = voiceChannels.firstOrNull()
                                    if (majlis != null && voiceCh != null) {
                                        if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                            micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                        viewModel.joinVoiceRoom(context, majlis, voiceCh)
                                    } else {
                                        viewModel.emitFeedback("لا توجد مكالمة نشطة حالياً")
                                    }
                                },
                                onGroupAddMember = { person ->
                                    if (majlis != null) viewModel.addMajlisMember(majlis, person, postSystemMessage = channel)
                                },
                                onGroupRename = { newName ->
                                    if (majlis != null) viewModel.renameMajlis(majlis.id, newName)
                                },
                                onGroupRemoveMember = { uid ->
                                    if (majlis != null) viewModel.removeMajlisMember(majlis, uid)
                                },
                                onGroupToggleAdmin = { uid, makeAdmin ->
                                    if (majlis != null) viewModel.setMajlisAdmin(majlis, uid, makeAdmin)
                                },
                                fontScale = chatFontScale,
                                sharedNote = sharedNotes[chatKey].orEmpty(),
                                onUpdateSharedNote = { note -> viewModel.setSharedNote(chatKey, note) },
                                groupRulesAccepted = majlis == null || majlis.id in acceptedGroupRules,
                                onAcceptGroupRules = { if (majlis != null) viewModel.acceptGroupRules(majlis.id) },
                                onUpdateGameBody = { msgId, json ->
                                    if (majlis != null && channel != null) {
                                        viewModel.updateChannelGameState(majlis.id, channel.id, msgId, json)
                                    }
                                },
                                onPlaybackSpeedChanged = { spd -> viewModel.setPlaybackSpeed(spd) }
                            )
                        }

                        is ActiveRoute.VoiceRoom -> {
                            val majlis = (majlisesState as? UiState.Success)?.data?.firstOrNull { it.id == route.majlisId }
                            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == route.channelId }
                            val resolvedMemberUids = (majlis?.memberUids.orEmpty() +
                                activeVoice?.memberUids.orEmpty() +
                                firebaseUser.uid).filter { it.isNotBlank() }.distinct().take(50)
                            VoiceRoomScreen(
                                majlisId = route.majlisId,
                                channelId = route.channelId,
                                majlisName = majlis?.name ?: activeVoice?.majlisName.orEmpty(),
                                channelName = channel?.name ?: activeVoice?.channelName ?: "غرفة صوتية",
                                currentUserId = firebaseUser.uid,
                                currentUserDisplayName = myProfile?.displayName?.ifBlank { firebaseUser.displayName.orEmpty() }.orEmpty().ifBlank { "عضو مجلس" },
                                memberUids = resolvedMemberUids,
                                session = activeVoice,
                                membersState = voiceMembersState,
                                screenFramesState = screenFramesState,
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
                                onSend = { text, kind, replyTo, media, location, effect, spoiler ->
                                    viewModel.sendDirectMessage(route.otherUid, text, kind, replyTo, media, location, effect, spoiler)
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
                                onRestoreMessage = { msgId, origBody ->
                                    viewModel.restoreDirectMessage(route.otherUid, msgId, origBody)
                                },
                                onForwardToUser = { user, msg ->
                                    viewModel.forwardDirectMessage(user.userId, msg.body, msg.kind, msg.spoiler)
                                },
                                onSaveToNotes = { msg ->
                                    viewModel.addSavedNote(com.example.ui.screens.messagePreviewText(msg), msg.senderName)
                                },
                                onTranscribeVoice = { b64, mime -> viewModel.transcribeVoiceNote(b64, mime) },
                                onAskInlineHelper = { q, lines ->
                                    viewModel.askInlineHelper(peer?.displayName ?: "محادثة", q, lines)
                                },
                                observeWhiteboard = viewModel.observeDirectWhiteboard(route.otherUid),
                                onSaveWhiteboard = { json -> viewModel.saveDirectWhiteboard(route.otherUid, json) },
                                onSummarize = { lines ->
                                    viewModel.summarizeChatWithAi(peer?.displayName ?: "عضو مجلس", lines)
                                },
                                onBlockPeer = { target -> viewModel.blockUser(target) },
                                onReportPeer = { reason, details ->
                                    viewModel.submitReport(route.otherUid, reason, details)
                                },
                                onCallClick = {
                                    if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                        micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    if (peer != null) viewModel.startCall(peer)
                                },
                                onVideoCallClick = {
                                    if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                        micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    if (viewModel.isZegoConfigured &&
                                        !com.example.calls.ZegoCallEngine.hasCameraPermission(context)
                                    ) {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                    if (peer != null) {
                                        viewModel.startCall(peer, startWithVideo = viewModel.isZegoConfigured)
                                        if (!viewModel.isZegoConfigured) {
                                            viewModel.emitFeedback("أضف مفاتيح ZegoCloud في لوحة Secrets لتفعيل الفيديو")
                                        }
                                    }
                                },
                                onInviteToGroup = { invited ->
                                    val members = listOfNotNull(peer, invited)
                                    viewModel.createGroupFromFriends(
                                        groupName = "",
                                        memberProfiles = members,
                                        startCallType = null,
                                        openGroupChat = true,
                                        ringInvited = false
                                    )
                                },
                                allProfiles = allProfiles,
                                onNotice = { viewModel.emitFeedback(it) },
                                fontScale = chatFontScale,
                                sharedNote = sharedNotes[chatKey].orEmpty(),
                                onUpdateSharedNote = { note -> viewModel.setSharedNote(chatKey, note) },
                                onUpdateGameBody = { msgId, json ->
                                    val tid = activeDirectThread?.id
                                    if (!tid.isNullOrBlank()) {
                                        viewModel.updateDirectGameState(tid, msgId, json)
                                    }
                                },
                                onPlaybackSpeedChanged = { spd -> viewModel.setPlaybackSpeed(spd) }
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
                                    availablePeers = allProfiles,
                                    callAudioState = callAudioState,
                                    callAudioDetail = callAudioDetail,
                                    isMuted = callMuted,
                                    isSpeakerOn = callSpeakerOn,
                                    isVideoEnabled = callVideoEnabled,
                                    remoteVideoActive = callRemoteVideoActive,
                                    remoteStreamId = callRemoteStreamId,
                                    onMinimize = { viewModel.navigateBack() },
                                    onAddParticipant = { target ->
                                        val currentPeerProfile = allProfiles.firstOrNull { it.userId == peerId }
                                        val members = listOfNotNull(currentPeerProfile, target)
                                        viewModel.createGroupFromFriends(
                                            groupName = "",
                                            memberProfiles = members,
                                            startCallType = if (callVideoEnabled) "video" else "audio",
                                            openGroupChat = false,
                                            ringInvited = true
                                        )
                                    },
                                    onToggleMute = { viewModel.toggleCallMute() },
                                    onToggleSpeaker = { viewModel.toggleCallSpeaker(context) },
                                    onVideoTap = {
                                        if (!viewModel.isZegoConfigured) {
                                            viewModel.toggleCallVideo(context)
                                        } else if (!com.example.calls.ZegoCallEngine.hasCameraPermission(context)) {
                                            pendingVideoToggleAfterPermission = true
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        } else {
                                            viewModel.toggleCallVideo(context)
                                        }
                                    },
                                    onSwitchCamera = { viewModel.switchCallCamera() },
                                    onReconnectAudio = { viewModel.reconnectCallAudio(context, force = true) },
                                    onRequestMicPermission = {
                                        micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onEndCall = { viewModel.endCall(context, liveCall) },
                                    onDeclineWithMessage = { msgText ->
                                        viewModel.sendDirectMessage(peerId, msgText)
                                        viewModel.declineCall(context, liveCall)
                                        viewModel.navigateBack()
                                    }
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
                                        onOpenTextChannel = { m, c ->
                                            if (c.id == "general") viewModel.openGroupChat(m.id)
                                            else viewModel.openTextChannel(m.id, c.id)
                                        },
                                        onJoinVoiceRoom = { m, c -> viewModel.joinVoiceRoom(context, m, c) },
                                        onCreateMajlis = { n, d, i, ok -> viewModel.createMajlis(n, d, i, ok) },
                                        onCreateGroupFromFriends = { name, members, callType ->
                                            viewModel.createGroupFromFriends(name, members, startCallType = callType, openGroupChat = true, ringInvited = callType != null)
                                        },
                                        onJoinMajlisByCode = { code, ok -> viewModel.joinMajlisByCode(code, ok) },
                                        onCreateChannel = { n, k, t, ok -> viewModel.createChannel(n, k, t, ok) },
                                        onAddMember = { m, p -> viewModel.addMajlisMember(m, p) },
                                        onRemoveMember = { m, uid -> viewModel.removeMajlisMember(m, uid) },
                                        onToggleAdmin = { m, uid, makeAdmin -> viewModel.setMajlisAdmin(m, uid, makeAdmin) },
                                        onStartGroupCall = { majlis, textCh, voiceCh, isVideo ->
                                            if (!com.example.calls.WebRtcCallEngine.hasMicPermission(context)) {
                                                micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            if (isVideo && viewModel.isZegoConfigured &&
                                                !com.example.calls.ZegoCallEngine.hasCameraPermission(context)
                                            ) {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                            viewModel.startGroupCallAndPostCard(context, majlis, textCh, voiceCh, isVideo = isVideo)
                                        },
                                        myProfile = myProfile,
                                        stories = allStories,
                                        onOpenChat = { uid -> viewModel.openDirectChat(uid) },
                                        onPublishStory = { text, img, bg, video, dur -> viewModel.publishStory(text, img, bg, video, dur) },
                                        onDeleteStory = { id -> viewModel.deleteStory(id) },
                                        observeStoryViewers = { id -> viewModel.observeStoryViewers(id) },
                                        onStoryViewed = { s -> viewModel.recordStoryView(s) },
                                        onStoryReact = { s, emoji -> viewModel.reactToStory(s, emoji) },
                                        onStoryReply = { s, text -> viewModel.replyToStory(s, text) },
                                        onOpenAiAssistant = { viewModel.openAiAssistant() },
                                        onOpenSettings = { viewModel.selectTab(MajlisTab.SETTINGS) }
                                    )

                                    MajlisTab.MESSAGES -> DirectMessagesScreen(
                                        currentUserId = firebaseUser.uid,
                                        profilesState = profilesState,
                                        threadsState = threadsState,
                                        callsState = callsState,
                                        favoriteUids = favoriteUids,
                                        pinnedChatUids = pinnedChatUids,
                                        archivedUids = archivedUids,
                                        acceptedRequestUids = acceptedRequestUids,
                                        savedMessagesCount = savedMessages.size,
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
                                        onTogglePinChat = { uid -> viewModel.togglePinChat(uid) },
                                        onSetArchived = { uid, arch -> viewModel.setArchived(uid, arch) },
                                        onAcceptRequest = { uid -> viewModel.acceptMessageRequest(uid) },
                                        onDeclineRequest = { uid -> viewModel.declineMessageRequest(uid) },
                                        onOpenSavedMessages = { showSavedMessages = true },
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
                                        onPublishStory = { text, img, bg, video, dur -> viewModel.publishStory(text, img, bg, video, dur) },
                                        onDeleteStory = { id -> viewModel.deleteStory(id) },
                                        observeStoryViewers = { id -> viewModel.observeStoryViewers(id) },
                                        onStoryViewed = { s -> viewModel.recordStoryView(s) },
                                        onStoryReact = { s, emoji -> viewModel.reactToStory(s, emoji) },
                                        onStoryReply = { s, text -> viewModel.replyToStory(s, text) },
                                        onOpenAiAssistant = { viewModel.openAiAssistant() },
                                        onOpenRoomsTab = { viewModel.selectTab(MajlisTab.SERVERS) },
                                        onOpenSettingsTab = { viewModel.selectTab(MajlisTab.SETTINGS) },
                                        globalAnnouncement = globalAnnouncement,
                                        lockedChatUids = lockedChatUids,
                                        isDecoyMode = isDecoyMode,
                                        onToggleLockChat = { uid -> viewModel.toggleLockedChat(uid) },
                                        onFetchPeekMessages = { tid -> viewModel.fetchPeekMessages(tid) },
                                        onQuickStatusText = { st -> viewModel.setActivityStatus(st) }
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
                                            if (viewModel.isZegoConfigured &&
                                                !com.example.calls.ZegoCallEngine.hasCameraPermission(context)
                                            ) {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                            viewModel.startCall(peer, startWithVideo = viewModel.isZegoConfigured)
                                            if (!viewModel.isZegoConfigured) {
                                                viewModel.emitFeedback("تم بدء مكالمة صوتية — أضف مفاتيح ZegoCloud في لوحة Secrets للفيديو")
                                            }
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
                                        stories = allStories,
                                        onOpenAiAssistant = { viewModel.openAiAssistant() },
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
                                        soundEffectsEnabled = soundEffectsEnabled,
                                        quietModeEnabled = quietModeEnabled,
                                        hideNotifPreview = hideNotifPreview,
                                        activityStatus = activityStatus,
                                        onSelectAccent = { key -> viewModel.setAccent(key) },
                                        onSelectIconStyle = { style -> viewModel.setIconStyle(context, style) },
                                        onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
                                        onToggleDataSaver = { enabled -> viewModel.setDataSaverMode(enabled) },
                                        onToggleSoundEffects = { enabled -> viewModel.setSoundEffectsEnabled(enabled) },
                                        onToggleQuietMode = { enabled -> viewModel.setQuietModeEnabled(enabled) },
                                        onToggleHideNotifPreview = { enabled -> viewModel.setHideNotifPreview(enabled) },
                                        onSetActivityStatus = { status -> viewModel.setActivityStatus(status) },
                                        observeMyArchivedStories = { viewModel.observeMyArchivedStories() },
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
                                        onOpenRoomsTab = { viewModel.selectTab(MajlisTab.SERVERS) },
                                        onOpenChatsTab = { viewModel.selectTab(MajlisTab.MESSAGES) },
                                        onOpenSavedMessages = { showSavedMessages = true },
                                        onOpenAiAssistant = { viewModel.openAiAssistant() },
                                        onOpenChat = { uid -> viewModel.openDirectChat(uid) },
                                        currentUserId = firebaseUser.uid,
                                        allProfiles = allProfiles,
                                        onSignOut = {
                                            ScreenShareService.stop(context)
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onBeforeSignOut = { viewModel.cleanupBeforeSignOut(context) }
                                            )
                                        },
                                        chatFontScale = chatFontScale,
                                        onSetChatFontScale = { scale -> viewModel.setChatFontScale(scale) },
                                        hasDecoyPin = appLockManager.hasDecoyPin(),
                                        onSetDecoyPin = { pin ->
                                            appLockManager.setDecoyPin(pin)
                                            viewModel.emitFeedback("تم حفظ رمز PIN الوهمي")
                                        },
                                        onClearDecoyPin = {
                                            appLockManager.clearDecoyPin()
                                            viewModel.emitFeedback("تمت إزالة رمز PIN الوهمي")
                                        },
                                        dataUsageSentBytes = dataUsageSentBytes,
                                        dataUsageRecvBytes = dataUsageRecvBytes,
                                        onResetDataUsage = { viewModel.resetDataUsage() },
                                        onExportBackup = { viewModel.exportBackupCode() },
                                        onImportBackup = { code -> viewModel.importBackupCode(code) },
                                        voiceBioBase64 = myProfile?.voiceBioBase64.orEmpty(),
                                        onSaveVoiceBio = { b64 -> viewModel.saveVoiceBio(b64) },
                                        openToChatActive = (myProfile?.openToChatUntilMillis ?: 0L) > System.currentTimeMillis(),
                                        onToggleOpenToChat = { en -> viewModel.toggleOpenToChat(en) },
                                        selectiveGhostAllowedUids = selectiveGhostAllowedUids,
                                        onToggleGhostAllowed = { uid -> viewModel.toggleGhostAllowed(uid) },
                                        inviteReferrals = inviteReferrals
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        // Draggable Floating Mini Call Window when minimized during an active call
        val minimizedCall = activeCallBanner
        if (minimizedCall != null && (minimizedCall.status == "answered" || minimizedCall.status == "ringing") && activeRoute !is ActiveRoute.ActiveCall) {
            val isIncoming = minimizedCall.calleeId == firebaseUser.uid
            val callerName = if (isIncoming) minimizedCall.callerName else minimizedCall.calleeName
            Surface(
                color = Color(0xFF102A1E),
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .offset { IntOffset(miniCallOffsetX.roundToInt(), miniCallOffsetY.roundToInt()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            miniCallOffsetX += drag.x
                            miniCallOffsetY += drag.y
                        }
                    }
                    .clickable { viewModel.openActiveCallScreen() }
                    .testTag("floating_mini_call_window")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("📞", fontSize = 16.sp)
                    Text(callerName.ifBlank { "مكالمة جارية" }, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("• فتح", color = Color(0xFF34D399), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Real-time App Update Dialog from Firestore app_settings/version
        val vc = versionConfig
        val currentVersion = BuildConfig.VERSION_NAME
        if (vc != null && vc.latest_version.isNotBlank() && vc.latest_version != currentVersion && dismissedUpdateVersion != vc.latest_version) {
            AlertDialog(
                onDismissRequest = { dismissedUpdateVersion = vc.latest_version },
                containerColor = Color(0xFF1C1C22),
                title = { Text("تحديث جديد متوفر (${vc.latest_version})", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        vc.update_notes.ifBlank { "يتوفر إصدار أحدث من تطبيق مجلس بتحسينات جديدة." },
                        color = Color(0xFFD1D5DB)
                    )
                },
                dismissButton = {
                    TextButton(onClick = { dismissedUpdateVersion = vc.latest_version }) { Text("لاحقاً", color = Color(0xFF9CA3AF)) }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (vc.download_url.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vc.download_url)))
                                }
                            }
                            dismissedUpdateVersion = vc.latest_version
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0084FF))
                    ) { Text("تحديث الآن", fontWeight = FontWeight.Bold) }
                }
            )
        }

        if (showSavedMessages) {
            SavedMessagesScreen(
                notes = savedMessages,
                onAddNote = { viewModel.addSavedNote(it) },
                onDeleteNote = { viewModel.removeSavedNote(it) },
                onBack = { showSavedMessages = false }
            )
        }

        if (appLockEnabled && isAppLocked) {
            AppLockOverlay(
                biometricEnabled = biometricEnabled,
                onVerifyPin = { pin -> appLockManager.verifyPin(pin) },
                onBiometricUnlocked = { appLockManager.unlockAfterBiometric() }
            )
        }

        // Messenger-style floating in-app message banner (single card, swipe up to dismiss, inline quick reply)
        if (!isAppLocked) {
            InAppMessageBanner(
                payload = activeInAppMessage,
                onOpenChat = { msg ->
                    activeInAppMessage = null
                    viewModel.openDirectChat(msg.otherUid)
                },
                onSendQuickReply = { msg, replyText ->
                    viewModel.sendDirectMessage(otherUid = msg.otherUid, text = replyText)
                    viewModel.emitFeedback("تم إرسال ردك إلى ${msg.senderName}")
                    activeInAppMessage = null
                },
                onDismiss = { activeInAppMessage = null },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
