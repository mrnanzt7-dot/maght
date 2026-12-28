package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.ActiveVoiceService
import com.example.calls.CallAudioState
import com.example.calls.CallMonitorService
import com.example.calls.IncomingCallPayload
import com.example.calls.MajlisNotificationHelper
import com.example.calls.VoiceAudioEngine
import com.example.calls.VoiceEvents
import com.example.calls.WebRtcCallEngine
import com.example.calls.ZegoCallEngine
import com.example.ai.AiChatMessage
import com.example.ai.MajlisAiAssistant
import com.example.data.ActiveVoiceSession
import com.example.data.AppIconManager
import com.example.data.AppVersionConfig
import com.example.data.BlockedUser
import com.example.data.CallSignal
import com.example.data.Channel
import com.example.data.ChatMessage
import com.example.data.DirectMessage
import com.example.data.DirectThread
import com.example.data.EncodedMediaPayload
import com.example.data.FavoritesStore
import com.example.data.GlobalAnnouncement
import com.example.data.LiveRemoteConfig
import com.example.data.LocationAttachment
import com.example.data.Majlis
import com.example.data.MajlisIconStyle
import com.example.data.MajlisRepository
import com.example.data.MessageReplyDraft
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.ScreenShareFrame
import com.example.data.StoryItem
import com.example.data.StoryViewer
import com.example.data.UiState
import com.example.data.VoiceMember
import com.example.data.VoiceNotePlayer
import com.example.data.directThreadId
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MajlisTab { SERVERS, MESSAGES, CALLS, SETTINGS }

sealed interface ActiveRoute {
    data object Hub : ActiveRoute
    data class TextChannel(val majlisId: String, val channelId: String) : ActiveRoute
    data class VoiceRoom(val majlisId: String, val channelId: String) : ActiveRoute
    data class DirectChat(val otherUid: String) : ActiveRoute
    data class AiAssistant(val title: String = "مساعد مجلس الذكي") : ActiveRoute
    data object ActiveCall : ActiveRoute
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MajlisViewModel(
    private val repository: MajlisRepository,
    val currentUserId: String,
    private val currentFirebaseUser: FirebaseUser?,
    private val favoritesStore: FavoritesStore? = null,
    private val appContext: Context? = null
) : ViewModel() {

    val isZegoConfigured: Boolean
        get() = ZegoCallEngine.isConfigured

    private var pendingVideoForCallId: String? = null
    private var optimisticCallId: String? = null
    private var optimisticCallCreatedAt: Long = 0L

    val callAudioState: StateFlow<CallAudioState> = if (ZegoCallEngine.isConfigured) {
        ZegoCallEngine.audioState
    } else {
        WebRtcCallEngine.audioState
    }
    val callAudioDetail: StateFlow<String> = if (ZegoCallEngine.isConfigured) {
        ZegoCallEngine.audioDetail
    } else {
        WebRtcCallEngine.audioDetail
    }
    val callMuted: StateFlow<Boolean> = if (ZegoCallEngine.isConfigured) {
        ZegoCallEngine.isMuted
    } else {
        WebRtcCallEngine.isMuted
    }
    val callSpeakerOn: StateFlow<Boolean> = if (ZegoCallEngine.isConfigured) {
        ZegoCallEngine.isSpeakerOn
    } else {
        WebRtcCallEngine.isSpeakerOn
    }
    val callVideoEnabled: StateFlow<Boolean> = ZegoCallEngine.isVideoEnabled
    val callRemoteVideoActive: StateFlow<Boolean> = ZegoCallEngine.remoteVideoActive
    val callRemoteStreamId: StateFlow<String?> = ZegoCallEngine.remoteStreamId

    val favoriteUids: StateFlow<Set<String>> = favoritesStore?.favorites
        ?: MutableStateFlow(emptySet())

    val accentKey: StateFlow<String> = favoritesStore?.accentKey
        ?: MutableStateFlow("blue")

    val iconKey: StateFlow<String> = favoritesStore?.iconKey
        ?: MutableStateFlow(MajlisIconStyle.DEFAULT.key)

    val sortMode: StateFlow<String> = favoritesStore?.sortMode
        ?: MutableStateFlow("online")

    val themeMode: StateFlow<String> = favoritesStore?.themeMode
        ?: MutableStateFlow("dark")

    val dataSaverMode: StateFlow<Boolean> = favoritesStore?.dataSaverMode
        ?: MutableStateFlow(false)

    val workUids: StateFlow<Set<String>> = favoritesStore?.workUids
        ?: MutableStateFlow(emptySet())

    val drafts: StateFlow<Map<String, String>> = favoritesStore?.drafts
        ?: MutableStateFlow(emptyMap())

    val chatThemes: StateFlow<Map<String, String>> = favoritesStore?.chatThemes
        ?: MutableStateFlow(emptyMap())

    val nicknames: StateFlow<Map<String, String>> = favoritesStore?.nicknames
        ?: MutableStateFlow(emptyMap())

    val pinnedChatUids: StateFlow<Set<String>> = favoritesStore?.pinnedChatUids
        ?: MutableStateFlow(emptySet())

    val archivedUids: StateFlow<Set<String>> = favoritesStore?.archivedUids
        ?: MutableStateFlow(emptySet())

    val acceptedRequestUids: StateFlow<Set<String>> = favoritesStore?.acceptedRequestUids
        ?: MutableStateFlow(emptySet())

    val soundEffectsEnabled: StateFlow<Boolean> = favoritesStore?.soundEffectsEnabled
        ?: MutableStateFlow(true)

    val quietModeEnabled: StateFlow<Boolean> = favoritesStore?.quietModeEnabled
        ?: MutableStateFlow(false)

    val hideNotifPreview: StateFlow<Boolean> = favoritesStore?.hideNotifPreview
        ?: MutableStateFlow(false)

    val activityStatus: StateFlow<String> = favoritesStore?.activityStatus
        ?: MutableStateFlow("")

    val savedMessages: StateFlow<List<com.example.data.SavedNoteItem>> = favoritesStore?.savedMessages
        ?: MutableStateFlow(emptyList())

    fun togglePinChat(userId: String) {
        val store = favoritesStore ?: return
        val res = store.togglePinChat(userId)
        _feedback.tryEmit(
            when (res) {
                true -> "تم تثبيت المحادثة في الأعلى"
                false -> "تم إلغاء تثبيت المحادثة"
                null -> "يمكنك تثبيت 3 محادثات كحد أقصى"
            }
        )
    }

    fun setArchived(userId: String, archived: Boolean) {
        favoritesStore?.setArchived(userId, archived)
        _feedback.tryEmit(if (archived) "تمت أرشفة المحادثة" else "تم استرجاع المحادثة من الأرشيف")
    }

    fun acceptMessageRequest(userId: String) {
        favoritesStore?.acceptMessageRequest(userId)
        _feedback.tryEmit("تم قبول طلب المراسلة")
    }

    fun declineMessageRequest(userId: String) {
        favoritesStore?.setArchived(userId, true)
        _feedback.tryEmit("تم نقل الطلب إلى الأرشيف")
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        favoritesStore?.setSoundEffectsEnabled(enabled)
    }

    fun setQuietModeEnabled(enabled: Boolean) {
        favoritesStore?.setQuietModeEnabled(enabled)
        viewModelScope.launch {
            repository.updateActivityAndQuietMode(activityStatus.value, enabled)
        }
        _feedback.tryEmit(if (enabled) "تم تفعيل وضع الهدوء 🌙" else "تم إيقاف وضع الهدوء")
    }

    fun setHideNotifPreview(enabled: Boolean) {
        favoritesStore?.setHideNotifPreview(enabled)
    }

    fun setActivityStatus(status: String) {
        favoritesStore?.setActivityStatus(status)
        viewModelScope.launch {
            repository.updateActivityAndQuietMode(status, quietModeEnabled.value)
        }
        _feedback.tryEmit(if (status.isBlank()) "تم مسح حالة النشاط" else "تم تحديث حالتك: $status")
    }

    fun addSavedNote(text: String, sourceLabel: String = "") {
        favoritesStore?.addSavedNote(text, sourceLabel)
        _feedback.tryEmit("تم الحفظ في الرسائل المحفوظة")
    }

    fun removeSavedNote(noteId: String) {
        favoritesStore?.removeSavedNote(noteId)
    }

    fun setThemeMode(mode: String) {
        favoritesStore?.setThemeMode(mode)
    }

    fun setDataSaverMode(enabled: Boolean) {
        favoritesStore?.setDataSaverMode(enabled)
        _feedback.tryEmit(if (enabled) "تم تفعيل وضع توفير البيانات" else "تم إيقاف وضع توفير البيانات")
    }

    fun toggleWorkFolder(userId: String) {
        val store = favoritesStore ?: return
        val wasWork = userId in store.workUids.value
        store.toggleWorkFolder(userId)
        _feedback.tryEmit(if (wasWork) "تمت الإزالة من مجلد العمل" else "تمت الإضافة إلى مجلد العمل")
    }

    fun setDraft(chatKey: String, text: String) {
        favoritesStore?.setDraft(chatKey, text)
    }

    fun setChatTheme(chatKey: String, themeKey: String) {
        favoritesStore?.setChatTheme(chatKey, themeKey)
        _feedback.tryEmit("تم تغيير ثيم المحادثة")
    }

    fun setNickname(userId: String, nickname: String) {
        favoritesStore?.setNickname(userId, nickname)
        _feedback.tryEmit(if (nickname.isBlank()) "تمت استعادة الاسم الأصلي" else "تم حفظ اللقب «$nickname»")
    }

    fun emitFeedback(message: String) {
        _feedback.tryEmit(message)
    }

    fun toggleFavorite(userId: String) {
        val store = favoritesStore ?: return
        val wasFav = userId in store.favorites.value
        store.toggle(userId)
        _feedback.tryEmit(if (wasFav) "تمت الإزالة من المفضلة" else "تمت الإضافة إلى المفضلة")
    }

    fun setAccent(key: String) {
        favoritesStore?.setAccent(key)
    }

    fun setIconStyle(context: Context, style: MajlisIconStyle) {
        favoritesStore?.setIconStyle(style.key)
        runCatching { AppIconManager.applyIcon(context, style) }
            .onSuccess {
                _feedback.tryEmit("تم تغيير أيقونة التطبيق إلى «${style.label}»")
            }
            .onFailure {
                _feedback.tryEmit("تعذر تغيير الأيقونة على هذا الجهاز")
            }
    }

    fun setSortMode(mode: String) {
        favoritesStore?.setSortMode(mode)
    }

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedback = _feedback.asSharedFlow()

    private val _selectedTab = MutableStateFlow(MajlisTab.MESSAGES)
    val selectedTab = _selectedTab.asStateFlow()

    private val _activeRoute = MutableStateFlow<ActiveRoute>(ActiveRoute.Hub)
    val activeRoute = _activeRoute.asStateFlow()

    private val _selectedMajlisId = MutableStateFlow<String?>(null)
    val selectedMajlisId = _selectedMajlisId.asStateFlow()

    private val _activeVoice = MutableStateFlow<ActiveVoiceSession?>(null)
    val activeVoice = _activeVoice.asStateFlow()

    private val _activeCallBanner = MutableStateFlow<CallSignal?>(null)
    val activeCallBanner = _activeCallBanner.asStateFlow()

    private val _isTestCallActive = MutableStateFlow(false)
    val isTestCallActive = _isTestCallActive.asStateFlow()

    private val _testRingCountdownSec = MutableStateFlow(0)
    val testRingCountdownSec = _testRingCountdownSec.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized = _initialized.asStateFlow()

    private var voiceSyncJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var testCountdownJob: Job? = null
    private var presenceHeartbeatJob: Job? = null
    private var typingClearJob: Job? = null
    private var lastTypingSent = false
    private var lastTypingThreadId = ""

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Stream error [$tag]", root)
                emit(UiState.Error(root.message ?: "تعذر تحميل البيانات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observeProfiles().toUiState("profiles")

    val myProfile: StateFlow<PublicProfile?> = profilesState.map { state ->
        (state as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val privateUserState: StateFlow<UiState<PrivateUser?>> =
        repository.observeMyPrivateUser(currentUserId).toUiState("privateUser")

    val majlisesState: StateFlow<UiState<List<Majlis>>> =
        repository.observeMyMajlises(currentUserId).toUiState("majlises")

    val selectedMajlis: StateFlow<Majlis?> = combine(majlisesState, _selectedMajlisId) { state, id ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val channelsState: StateFlow<UiState<List<Channel>>> =
        selectedMajlis.flatMapLatest { majlis ->
            if (majlis == null) flowOf(emptyList())
            else repository.observeChannels(majlis.id, currentUserId)
        }.toUiState("channels")

    val activeChannelMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeRoute.flatMapLatest { route ->
            if (route is ActiveRoute.TextChannel) {
                repository.observeMessages(route.majlisId, route.channelId, currentUserId)
            } else flowOf(emptyList())
        }.toUiState("messages")

    val activeVoiceMembersState: StateFlow<UiState<List<VoiceMember>>> =
        combine(_activeRoute, _activeVoice) { route, session ->
            when {
                route is ActiveRoute.VoiceRoom -> route.majlisId to route.channelId
                session != null -> session.majlisId to session.channelId
                else -> null
            }
        }.flatMapLatest { pair ->
            if (pair == null) flowOf(emptyList())
            else repository.observeVoiceMembers(pair.first, pair.second, currentUserId)
        }.toUiState("voiceMembers")

    val activeScreenFramesState: StateFlow<UiState<List<ScreenShareFrame>>> =
        combine(_activeRoute, _activeVoice) { route, session ->
            when {
                route is ActiveRoute.VoiceRoom -> route.majlisId to route.channelId
                session != null -> session.majlisId to session.channelId
                else -> null
            }
        }.flatMapLatest { pair ->
            if (pair == null) flowOf(emptyList())
            else repository.observeScreenFrames(pair.first, pair.second, currentUserId)
        }.toUiState("screenFrames")

    val directThreadsState: StateFlow<UiState<List<DirectThread>>> =
        repository.observeDirectThreads(currentUserId).toUiState("directThreads")

    val activeDirectMessagesState: StateFlow<UiState<List<DirectMessage>>> =
        _activeRoute.flatMapLatest { route ->
            if (route is ActiveRoute.DirectChat) {
                val tid = directThreadId(currentUserId, route.otherUid)
                repository.observeDirectMessages(tid, currentUserId)
            } else flowOf(emptyList())
        }.toUiState("directMessages")

    val callsState: StateFlow<UiState<List<CallSignal>>> =
        repository.observeCalls(currentUserId).toUiState("calls")

    val storiesState: StateFlow<UiState<List<StoryItem>>> =
        repository.observeStories(currentUserId).toUiState("stories")

    val blockedUsersState: StateFlow<UiState<List<BlockedUser>>> =
        repository.observeBlockedUsers(currentUserId).toUiState("blockedUsers")

    val blockedUidSet: StateFlow<Set<String>> = blockedUsersState.map { state ->
        (state as? UiState.Success)?.data?.map { it.blockedUid }?.toSet().orEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val activeDirectThread: StateFlow<DirectThread?> = combine(_activeRoute, directThreadsState) { route, state ->
        if (route is ActiveRoute.DirectChat) {
            val tid = directThreadId(currentUserId, route.otherUid)
            (state as? UiState.Success)?.data?.firstOrNull { it.id == tid }
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val aiAssistant by lazy { MajlisAiAssistant() }
    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()
    private val _aiIsGenerating = MutableStateFlow(false)
    val aiIsGenerating: StateFlow<Boolean> = _aiIsGenerating.asStateFlow()
    private var aiJob: Job? = null

    val peerIsTyping: StateFlow<Boolean> =
        _activeRoute.flatMapLatest { route ->
            if (route is ActiveRoute.DirectChat) {
                val tid = directThreadId(currentUserId, route.otherUid)
                repository.observeTyping(tid, currentUserId).map { statuses ->
                    val now = System.currentTimeMillis()
                    statuses.any { ts ->
                        ts.userId != currentUserId &&
                            ts.isTyping &&
                            ((ts.updatedAt?.toDate()?.time ?: now).let { now - it < 12_000L })
                    }
                }.catch { emit(false) }
            } else {
                flowOf(false)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    init {
        initializeUser()
        observeVoiceEvents()
        observeIncomingActiveCalls()
        observeLiveMicMeters()
        observeAutoReadReceipts()
        observeDisappearingCleanup()
    }

    private fun observeDisappearingCleanup() {
        viewModelScope.launch {
            combine(_activeRoute, activeDirectMessagesState) { r, s -> r to s }
                .collect { (route, state) ->
                    if (route is ActiveRoute.DirectChat && state is UiState.Success) {
                        val now = System.currentTimeMillis()
                        val expired = state.data.filter { it.expiresAtMillis > 0L && it.expiresAtMillis <= now && it.id.isNotBlank() }.map { it.id }
                        if (expired.isNotEmpty()) {
                            repository.deleteExpiredDirectMessages(directThreadId(currentUserId, route.otherUid), expired)
                        }
                    }
                }
        }
        viewModelScope.launch {
            combine(_activeRoute, activeChannelMessagesState) { r, s -> r to s }
                .collect { (route, state) ->
                    if (route is ActiveRoute.TextChannel && state is UiState.Success) {
                        val now = System.currentTimeMillis()
                        val expired = state.data.filter { it.expiresAtMillis > 0L && it.expiresAtMillis <= now && it.id.isNotBlank() }.map { it.id }
                        if (expired.isNotEmpty()) {
                            repository.deleteExpiredChannelMessages(route.majlisId, route.channelId, expired)
                        }
                    }
                }
        }
    }

    private fun observeAutoReadReceipts() {
        viewModelScope.launch {
            combine(_activeRoute, activeDirectMessagesState) { route, msgState ->
                route to msgState
            }.collect { (route, msgState) ->
                if (route is ActiveRoute.DirectChat && msgState is UiState.Success) {
                    val isAccepted = route.otherUid in acceptedRequestUids.value ||
                        msgState.data.any { it.senderId == currentUserId } ||
                        route.otherUid in favoriteUids.value
                    if (isAccepted) {
                        val tid = directThreadId(currentUserId, route.otherUid)
                        val unreadIds = msgState.data
                            .filter { it.senderId != currentUserId && it.status != "read" && it.id.isNotBlank() }
                            .map { it.id }
                        if (unreadIds.isNotEmpty()) {
                            repository.markDirectMessagesStatus(tid, unreadIds, "read")
                        }
                    }
                }
            }
        }
    }

    fun setPresenceOnline(online: Boolean) {
        if (online) {
            if (presenceHeartbeatJob?.isActive == true) return
            presenceHeartbeatJob = viewModelScope.launch {
                while (true) {
                    val keep = when {
                        _activeVoice.value != null -> "in_voice"
                        myProfile.value?.status == "dnd" -> "dnd"
                        else -> "online"
                    }
                    repository.updatePresence(true, keep)
                    delay(25_000L)
                }
            }
        } else {
            presenceHeartbeatJob?.cancel()
            presenceHeartbeatJob = null
            setTyping(false)
            viewModelScope.launch {
                val keep = if (_activeVoice.value != null) "in_voice" else null
                if (keep == null) {
                    repository.updatePresence(false)
                }
            }
        }
    }

    fun setTyping(isTyping: Boolean) {
        val route = _activeRoute.value as? ActiveRoute.DirectChat ?: run {
            if (lastTypingSent && lastTypingThreadId.isNotBlank()) {
                val tid = lastTypingThreadId
                lastTypingSent = false
                viewModelScope.launch { repository.setTyping(tid, tid.replace(currentUserId, "").trim('_'), false) }
            }
            return
        }
        val tid = directThreadId(currentUserId, route.otherUid)
        typingClearJob?.cancel()
        if (isTyping) {
            if (!lastTypingSent || lastTypingThreadId != tid) {
                lastTypingSent = true
                lastTypingThreadId = tid
                viewModelScope.launch { repository.setTyping(tid, route.otherUid, true) }
            }
            typingClearJob = viewModelScope.launch {
                delay(2800L)
                lastTypingSent = false
                repository.setTyping(tid, route.otherUid, false)
            }
        } else if (lastTypingSent || lastTypingThreadId == tid) {
            lastTypingSent = false
            lastTypingThreadId = tid
            viewModelScope.launch { repository.setTyping(tid, route.otherUid, false) }
        }
    }

    private fun initializeUser() {
        val user = currentFirebaseUser ?: return
        viewModelScope.launch {
            val res = repository.ensureUserInitialized(user)
            if (res.isFailure) {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر تجهيز الحساب")
            }
            _initialized.value = true
        }
    }

    private fun observeVoiceEvents() {
        viewModelScope.launch {
            VoiceEvents.endRequested.collect {
                leaveVoiceRoomInternal()
                endActiveCallIfAny()
            }
        }
        viewModelScope.launch {
            VoiceEvents.muteToggled.collect { muted ->
                _activeVoice.value = _activeVoice.value?.copy(muted = muted)
                pushVoicePresence()
            }
        }
    }

    private fun observeIncomingActiveCalls() {
        viewModelScope.launch {
            callsState.collect { state ->
                val list = (state as? UiState.Success)?.data.orEmpty()
                val live = list.firstOrNull { it.status == "ringing" || it.status == "answered" }
                if (live != null) {
                    if (live.id == optimisticCallId) optimisticCallId = null
                    _activeCallBanner.value = live
                } else {
                    val waitOptimistic = optimisticCallId != null &&
                        (System.currentTimeMillis() - optimisticCallCreatedAt) < 4_500L
                    if (!waitOptimistic) {
                        optimisticCallId = null
                        _activeCallBanner.value = null
                    }
                }
                if (live == null || live.status != "ringing") {
                    if (optimisticCallId == null) ringTimeoutJob?.cancel()
                }
                val ctx = appContext
                if (live != null && live.status == "answered" && live.kind == "direct") {
                    if (ctx != null) {
                        val wantsVideo = (pendingVideoForCallId == live.id)
                        if (ZegoCallEngine.isConfigured) {
                            if (ZegoCallEngine.activeCallId.value != live.id ||
                                ZegoCallEngine.audioState.value == CallAudioState.NO_MIC_PERMISSION
                            ) {
                                val myName = fallbackProfile().displayName
                                ZegoCallEngine.startCall(
                                    context = ctx,
                                    callId = live.id,
                                    myUid = currentUserId,
                                    myName = myName,
                                    enableVideo = wantsVideo
                                )
                                if (wantsVideo) pendingVideoForCallId = null
                                if (ZegoCallEngine.hasMicPermission(ctx)) {
                                    val peerLabel = if (live.callerId == currentUserId) live.calleeName else live.callerName
                                    ActiveVoiceService.start(ctx, peerLabel.ifBlank { "مكالمة مجلس" })
                                }
                            }
                        } else {
                            val participants = live.participantUids.ifEmpty { listOf(live.callerId, live.calleeId) }
                            if (WebRtcCallEngine.activeCallId.value != live.id ||
                                WebRtcCallEngine.audioState.value == CallAudioState.NO_MIC_PERMISSION
                            ) {
                                WebRtcCallEngine.startCall(
                                    context = ctx,
                                    db = repository.firestore,
                                    callId = live.id,
                                    myUid = currentUserId,
                                    isCaller = (live.callerId == currentUserId),
                                    participantUids = participants
                                )
                                if (WebRtcCallEngine.hasMicPermission(ctx)) {
                                    val peerLabel = if (live.callerId == currentUserId) live.calleeName else live.callerName
                                    ActiveVoiceService.start(ctx, peerLabel.ifBlank { "مكالمة مجلس" })
                                }
                            }
                        }
                    }
                } else if (WebRtcCallEngine.activeCallId.value != null || ZegoCallEngine.activeCallId.value != null) {
                    pendingVideoForCallId = null
                    ZegoCallEngine.stopCall()
                    WebRtcCallEngine.stopCall(ctx)
                    if (ctx != null && _activeVoice.value == null) {
                        ActiveVoiceService.stop(ctx)
                    }
                }
                if (live == null && optimisticCallId == null && _activeRoute.value is ActiveRoute.ActiveCall) {
                    _activeRoute.value = ActiveRoute.Hub
                }
            }
        }
    }

    fun retryCallAudioIfPermitted(context: Context) {
        reconnectCallAudio(context, force = false)
    }

    fun reconnectCallAudio(context: Context, force: Boolean = true) {
        val live = _activeCallBanner.value ?: return
        if (live.status == "answered" && live.kind == "direct" && WebRtcCallEngine.hasMicPermission(context)) {
            if (ZegoCallEngine.isConfigured) {
                ZegoCallEngine.startCall(
                    context = context.applicationContext,
                    callId = live.id,
                    myUid = currentUserId,
                    myName = fallbackProfile().displayName,
                    enableVideo = ZegoCallEngine.isVideoEnabled.value,
                    forceReconnect = force
                )
            } else {
                val participants = live.participantUids.ifEmpty { listOf(live.callerId, live.calleeId) }
                WebRtcCallEngine.startCall(
                    context = context.applicationContext,
                    db = repository.firestore,
                    callId = live.id,
                    myUid = currentUserId,
                    isCaller = (live.callerId == currentUserId),
                    participantUids = participants,
                    forceReconnect = force
                )
            }
            val peerLabel = if (live.callerId == currentUserId) live.calleeName else live.callerName
            ActiveVoiceService.start(context.applicationContext, peerLabel.ifBlank { "مكالمة مجلس" })
        }
    }

    fun toggleCallMute() {
        val next = if (ZegoCallEngine.isConfigured) {
            !ZegoCallEngine.isMuted.value
        } else {
            !WebRtcCallEngine.isMuted.value
        }
        ZegoCallEngine.setMuted(next)
        WebRtcCallEngine.setMuted(next)
        VoiceAudioEngine.setMuted(next)
    }

    fun toggleCallSpeaker(context: Context) {
        val next = if (ZegoCallEngine.isConfigured) {
            !ZegoCallEngine.isSpeakerOn.value
        } else {
            !WebRtcCallEngine.isSpeakerOn.value
        }
        if (ZegoCallEngine.isConfigured) {
            ZegoCallEngine.setSpeakerphone(next)
        } else {
            WebRtcCallEngine.setSpeakerphone(context.applicationContext, next)
        }
    }

    fun toggleCallVideo(context: Context) {
        if (!ZegoCallEngine.isConfigured) {
            _feedback.tryEmit("أضف مفاتيح ZEGO_APP_ID و ZEGO_APP_SIGN في لوحة Secrets لتفعيل مكالمات الفيديو")
            return
        }
        val next = !ZegoCallEngine.isVideoEnabled.value
        val applied = ZegoCallEngine.setVideoEnabled(context.applicationContext, next)
        if (!applied && next) {
            _feedback.tryEmit("يرجى السماح بصلاحية الكاميرا لتشغيل الفيديو")
        }
    }

    fun switchCallCamera() {
        ZegoCallEngine.switchCamera()
    }

    private fun observeLiveMicMeters() {
        viewModelScope.launch {
            combine(VoiceAudioEngine.audioLevel, VoiceAudioEngine.speaking, VoiceAudioEngine.muted) { level, speaking, muted ->
                Triple(level, speaking, muted)
            }
                .sample(550L)
                .collect { (level, speaking, muted) ->
                    val current = _activeVoice.value ?: return@collect
                    val effectiveLevel = if (muted || current.deafened) 0 else level
                    val effectiveSpeaking = !muted && !current.deafened && speaking
                    if (effectiveLevel != current.audioLevel || effectiveSpeaking != current.speaking) {
                        _activeVoice.value = current.copy(
                            audioLevel = effectiveLevel,
                            speaking = effectiveSpeaking
                        )
                        pushVoicePresence()
                    }
                }
        }
    }

    fun handleIncomingAnswerPayload(context: Context, payload: IncomingCallPayload) {
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        if (payload.isTestCall) {
            testCountdownJob?.cancel()
            _testRingCountdownSec.value = 0
            CallMonitorService.cancelTestRing(context)
            _isTestCallActive.value = true
            _selectedTab.value = MajlisTab.CALLS
            _feedback.tryEmit("تم الرد على المكالمة التجريبية بنجاح!")
            return
        }
        viewModelScope.launch {
            if (payload.callId.isNotBlank()) {
                repository.updateCallStatus(payload.callId, "answered")
            }
            if (payload.kind == "voice_invite" &&
                payload.majlisId.isNotBlank() &&
                payload.channelId.isNotBlank()
            ) {
                val majlis = (majlisesState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == payload.majlisId }
                val chName = payload.channelName.ifBlank { "غرفة صوتية" }
                if (majlis != null) {
                    val tempChannel = Channel(
                        id = payload.channelId,
                        majlisId = majlis.id,
                        name = chName,
                        kind = "voice",
                        memberUids = majlis.memberUids
                    )
                    joinVoiceRoom(context, majlis, tempChannel)
                }
            } else {
                _selectedTab.value = MajlisTab.CALLS
                _feedback.tryEmit("تم الرد على مكالمة ${payload.callerName}")
            }
            ActiveVoiceService.start(context, payload.callerName.ifBlank { "مكالمة مجلس" })
        }
    }

    fun dismissTestCall() {
        _isTestCallActive.value = false
    }

    fun selectTab(tab: MajlisTab) {
        _selectedTab.value = tab
        if (_activeRoute.value !is ActiveRoute.Hub) {
            _activeRoute.value = ActiveRoute.Hub
        }
    }

    fun selectMajlis(majlisId: String) {
        _selectedMajlisId.value = majlisId
        if (_activeRoute.value !is ActiveRoute.Hub) {
            _activeRoute.value = ActiveRoute.Hub
        }
    }

    fun openTextChannel(majlisId: String, channelId: String) {
        _selectedMajlisId.value = majlisId
        _activeRoute.value = ActiveRoute.TextChannel(majlisId, channelId)
    }

    fun openGroupChat(majlisId: String) {
        _selectedMajlisId.value = majlisId
        val cached = (channelsState.value as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.majlisId == majlisId && it.kind == "text" }
        if (cached != null) {
            _activeRoute.value = ActiveRoute.TextChannel(majlisId, cached.id)
            return
        }
        viewModelScope.launch {
            val firstText = runCatching {
                repository.observeChannels(majlisId, currentUserId)
                    .firstOrNull { list -> list.any { it.kind == "text" } }
                    ?.firstOrNull { it.kind == "text" }
            }.getOrNull()
            if (firstText != null) {
                _activeRoute.value = ActiveRoute.TextChannel(majlisId, firstText.id)
            } else {
                _feedback.tryEmit("تعذر فتح محادثة المجموعة")
            }
        }
    }

    fun openVoiceRoomScreen(majlisId: String, channelId: String) {
        _selectedMajlisId.value = majlisId
        _activeRoute.value = ActiveRoute.VoiceRoom(majlisId, channelId)
    }

    fun openDirectChat(otherUid: String) {
        _selectedTab.value = MajlisTab.MESSAGES
        VoiceEvents.currentlyOpenChatUid = otherUid
        _activeRoute.value = ActiveRoute.DirectChat(otherUid)
    }

    fun openAiAssistant(title: String = "مساعد مجلس الذكي") {
        _activeRoute.value = ActiveRoute.AiAssistant(title)
    }

    fun openActiveCallScreen() {
        if (_activeCallBanner.value != null) {
            _activeRoute.value = ActiveRoute.ActiveCall
        }
    }

    fun navigateBack() {
        VoiceEvents.currentlyOpenChatUid = null
        _activeRoute.value = ActiveRoute.Hub
    }

    // --- Stories, Block & Report, Group Admins, AI Bot ---

    fun publishStory(
        text: String,
        imageBase64: String,
        bgColorKey: String,
        videoBase64: String = "",
        videoDurationSec: Long = 0L
    ) {
        val profile = fallbackProfile()
        viewModelScope.launch {
            repository.publishStory(profile, text, imageBase64, bgColorKey, videoBase64, videoDurationSec)
                .onSuccess { _feedback.tryEmit("تم نشر قصتك لمدة 24 ساعة") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر نشر القصة") }
        }
    }

    fun observeStoryViewers(storyId: String): Flow<List<StoryViewer>> =
        if (storyId.isBlank() || currentUserId.isBlank()) flowOf(emptyList())
        else repository.observeStoryViewers(storyId, currentUserId)

    fun recordStoryView(story: StoryItem) {
        if (story.userId == currentUserId || story.id.isBlank()) return
        val viewer = fallbackProfile()
        viewModelScope.launch {
            repository.recordStoryView(story, viewer)
        }
    }

    fun reactToStory(story: StoryItem, emoji: String) {
        if (story.userId == currentUserId || story.id.isBlank()) return
        val viewer = fallbackProfile()
        viewModelScope.launch {
            repository.reactToStory(story, viewer, emoji)
            val preview = if (story.mediaType == "video") "تفاعل مع فيديو قصتك" else "تفاعل مع قصتك"
            val thumb = story.imageBase64.takeIf { it.isNotBlank() }?.let {
                EncodedMediaPayload(base64 = it, mime = "image/jpeg", name = "story.jpg")
            }
            repository.sendDirectMessage(
                otherUid = story.userId,
                senderProfile = viewer,
                body = emoji,
                kind = if (thumb != null) "image" else "text",
                replyTo = MessageReplyDraft(
                    messageId = story.id,
                    senderName = story.authorName,
                    preview = preview
                ),
                media = thumb
            )
        }
    }

    fun replyToStory(story: StoryItem, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty() || story.userId == currentUserId) return
        val viewer = fallbackProfile()
        viewModelScope.launch {
            val preview = when {
                story.mediaType == "video" -> "رد على فيديو قصتك"
                story.text.isNotBlank() -> "رد على قصتك: ${story.text.take(40)}"
                else -> "رد على قصتك"
            }
            val thumb = story.imageBase64.takeIf { it.isNotBlank() }?.let {
                EncodedMediaPayload(base64 = it, mime = "image/jpeg", name = "story_reply.jpg")
            }
            repository.sendDirectMessage(
                otherUid = story.userId,
                senderProfile = viewer,
                body = clean,
                kind = if (thumb != null) "image" else "text",
                replyTo = MessageReplyDraft(
                    messageId = story.id,
                    senderName = story.authorName,
                    preview = preview
                ),
                media = thumb
            ).onSuccess {
                _feedback.tryEmit("تم إرسال ردك إلى ${story.authorName}")
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "تعذر إرسال الرد")
            }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess { _feedback.tryEmit("تم حذف القصة") }
                .onFailure { _feedback.tryEmit("تعذر حذف القصة") }
        }
    }

    fun blockUser(target: PublicProfile) {
        viewModelScope.launch {
            repository.blockUser(target)
                .onSuccess {
                    _feedback.tryEmit("تم حظر ${target.displayName}")
                    if ((_activeRoute.value as? ActiveRoute.DirectChat)?.otherUid == target.userId) {
                        navigateBack()
                    }
                }
                .onFailure { _feedback.tryEmit("تعذر حظر المستخدم") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { _feedback.tryEmit("تم إلغاء الحظر") }
                .onFailure { _feedback.tryEmit("تعذر إلغاء الحظر") }
        }
    }

    fun submitReport(targetUid: String, reason: String, details: String = "") {
        viewModelScope.launch {
            repository.submitReport(targetUid, reason, details)
                .onSuccess { _feedback.tryEmit("تم إرسال البلاغ بنجاح، شكراً لمساهمتك في أمان مجلس") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر إرسال البلاغ") }
        }
    }

    fun addMajlisMember(majlis: Majlis, profile: PublicProfile, postSystemMessage: Channel? = null) {
        viewModelScope.launch {
            repository.addMajlisMember(majlis, profile.userId)
                .onSuccess {
                    if (postSystemMessage != null) {
                        val me = fallbackProfile()
                        repository.sendChannelMessage(
                            majlis = majlis.copy(memberUids = (majlis.memberUids + profile.userId).distinct()),
                            channel = postSystemMessage,
                            senderProfile = me,
                            body = "تمت إضافة ${profile.displayName} بواسطة ${me.displayName} في المجموعة.",
                            kind = "system"
                        )
                    }
                    _feedback.tryEmit("تمت إضافة ${profile.displayName} إلى المجموعة")
                }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر إضافة العضو") }
        }
    }

    fun renameMajlis(majlisId: String, newName: String) {
        if (newName.isBlank()) {
            _feedback.tryEmit("يرجى إدخال اسم المجموعة")
            return
        }
        viewModelScope.launch {
            repository.renameMajlis(majlisId, newName)
                .onSuccess { _feedback.tryEmit("تم تحديث اسم المجموعة") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر تغيير الاسم") }
        }
    }

    fun removeMajlisMember(majlis: Majlis, targetUid: String) {
        viewModelScope.launch {
            repository.removeMajlisMember(majlis, targetUid)
                .onSuccess { _feedback.tryEmit("تمت إزالة العضو من المجموعة") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر إزالة العضو") }
        }
    }

    fun setMajlisAdmin(majlis: Majlis, targetUid: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.setMajlisAdmin(majlis, targetUid, makeAdmin)
                .onSuccess { _feedback.tryEmit(if (makeAdmin) "تمت ترقية العضو لمشرف" else "تمت إزالة صلاحية الإشراف") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر تحديث الصلاحيات") }
        }
    }

    fun pinDirectMessage(otherUid: String, messageId: String, text: String, senderName: String) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.pinDirectMessage(tid, messageId, text, senderName)
                .onSuccess { _feedback.tryEmit(if (messageId.isBlank()) "تم إلغاء تثبيت الرسالة" else "تم تثبيت الرسالة") }
                .onFailure { _feedback.tryEmit("تعذر تثبيت الرسالة") }
        }
    }

    fun pinChannelMessage(majlisId: String, channelId: String, messageId: String, text: String, senderName: String) {
        viewModelScope.launch {
            repository.pinChannelMessage(majlisId, channelId, messageId, text, senderName)
                .onSuccess { _feedback.tryEmit(if (messageId.isBlank()) "تم إلغاء تثبيت الرسالة" else "تم تثبيت الرسالة") }
                .onFailure { _feedback.tryEmit("تعذر تثبيت الرسالة") }
        }
    }

    fun setDirectDisappearTimer(otherUid: String, seconds: Long) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.setDirectDisappearTimer(tid, seconds)
                .onSuccess { _feedback.tryEmit("تم تحديث مدة الرسائل المؤقتة") }
                .onFailure { _feedback.tryEmit("تعذر تحديث المؤقت") }
        }
    }

    fun setChannelDisappearTimer(majlisId: String, channelId: String, seconds: Long) {
        viewModelScope.launch {
            repository.setChannelDisappearTimer(majlisId, channelId, seconds)
                .onSuccess { _feedback.tryEmit("تم تحديث مدة الرسائل المؤقتة") }
                .onFailure { _feedback.tryEmit("تعذر تحديث المؤقت") }
        }
    }

    fun editDirectMessage(otherUid: String, messageId: String, newBody: String) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.editDirectMessage(tid, messageId, newBody)
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر تعديل الرسالة") }
        }
    }

    fun unsendDirectMessage(otherUid: String, messageId: String) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.unsendDirectMessage(tid, messageId)
                .onFailure { _feedback.tryEmit("تعذر حذف الرسالة") }
        }
    }

    fun restoreDirectMessage(otherUid: String, messageId: String, originalBody: String) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.restoreDirectMessage(tid, messageId, originalBody)
                .onSuccess { _feedback.tryEmit("تمت استعادة الرسالة") }
                .onFailure { _feedback.tryEmit("تعذرت استعادة الرسالة") }
        }
    }

    fun editChannelMessage(majlisId: String, channelId: String, messageId: String, newBody: String) {
        viewModelScope.launch {
            repository.editChannelMessage(majlisId, channelId, messageId, newBody)
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر تعديل الرسالة") }
        }
    }

    fun unsendChannelMessage(majlisId: String, channelId: String, messageId: String) {
        viewModelScope.launch {
            repository.unsendChannelMessage(majlisId, channelId, messageId)
                .onFailure { _feedback.tryEmit("تعذر حذف الرسالة") }
        }
    }

    fun restoreChannelMessage(majlisId: String, channelId: String, messageId: String, originalBody: String) {
        viewModelScope.launch {
            repository.restoreChannelMessage(majlisId, channelId, messageId, originalBody)
                .onSuccess { _feedback.tryEmit("تمت استعادة الرسالة") }
                .onFailure { _feedback.tryEmit("تعذرت استعادة الرسالة") }
        }
    }

    fun observeMyArchivedStories(): Flow<List<StoryItem>> =
        if (currentUserId.isBlank()) flowOf(emptyList())
        else repository.observeMyArchivedStories(currentUserId)

    fun observeDirectWhiteboard(otherUid: String): Flow<com.example.data.WhiteboardState?> =
        if (otherUid.isBlank() || currentUserId.isBlank()) flowOf(null)
        else repository.observeDirectWhiteboard(directThreadId(currentUserId, otherUid), currentUserId)

    fun saveDirectWhiteboard(otherUid: String, strokesJson: String) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch { repository.saveDirectWhiteboard(tid, otherUid, strokesJson) }
    }

    fun observeChannelWhiteboard(majlisId: String, channelId: String): Flow<com.example.data.WhiteboardState?> =
        if (majlisId.isBlank() || channelId.isBlank() || currentUserId.isBlank()) flowOf(null)
        else repository.observeChannelWhiteboard(majlisId, channelId, currentUserId)

    fun saveChannelWhiteboard(majlisId: String, channelId: String, memberUids: List<String>, strokesJson: String) {
        viewModelScope.launch { repository.saveChannelWhiteboard(majlisId, channelId, memberUids, strokesJson) }
    }

    fun setMajlisBroadcast(majlisId: String, isBroadcast: Boolean) {
        viewModelScope.launch {
            repository.setMajlisBroadcast(majlisId, isBroadcast)
                .onSuccess {
                    _feedback.tryEmit(if (isBroadcast) "تحولت المجموعة إلى قناة بث (للمشرفين فقط)" else "تم السماح لجميع الأعضاء بالإرسال")
                }
                .onFailure { _feedback.tryEmit("تعذر تحديث وضع القناة") }
        }
    }

    suspend fun transcribeVoiceNote(base64: String, mime: String = "audio/mp4"): Result<String> = runCatching {
        require(base64.isNotBlank()) { "التسجيل غير متوفر" }
        val bytes = android.util.Base64.decode(base64, android.util.Base64.NO_WRAP)
        aiAssistant.transcribeAudio(bytes, mime.ifBlank { "audio/mp4" }).getOrThrow()
    }

    suspend fun askInlineHelper(chatTitle: String, question: String, contextLines: List<String>): Result<String> =
        aiAssistant.askInlineGroupHelper(chatTitle, question, contextLines)

    fun forwardDirectMessage(targetUid: String, body: String, kind: String = "text", spoiler: Boolean = false) {
        sendDirectMessage(otherUid = targetUid, text = body, kind = kind, spoiler = spoiler)
        _feedback.tryEmit("تم توجيه الرسالة")
    }

    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiIsGenerating.value) return
        val historySnapshot = _aiMessages.value
        val userMsg = AiChatMessage(id = "u_${System.currentTimeMillis()}", fromUser = true, text = clean)
        val modelId = "m_${System.currentTimeMillis() + 1}"
        _aiMessages.value = historySnapshot + userMsg + AiChatMessage(id = modelId, fromUser = false, text = "")
        _aiIsGenerating.value = true
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                aiAssistant.askStream(historySnapshot, clean).collect { partial ->
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == modelId) it.copy(text = partial, isError = false) else it
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiMessages.value = _aiMessages.value.map {
                    if (it.id == modelId) {
                        it.copy(text = e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي حالياً.", isError = true)
                    } else it
                }
            } finally {
                _aiIsGenerating.value = false
            }
        }
    }

    fun summarizeChatWithAi(chatTitle: String, lines: List<String>) {
        if (lines.isEmpty()) {
            _feedback.tryEmit("لا توجد رسائل كافية للتلخيص")
            return
        }
        _activeRoute.value = ActiveRoute.AiAssistant("تلخيص «$chatTitle»")
        val userMsg = AiChatMessage(id = "u_${System.currentTimeMillis()}", fromUser = true, text = "لخّص محادثة «$chatTitle»")
        val modelId = "m_${System.currentTimeMillis() + 1}"
        _aiMessages.value = listOf(userMsg, AiChatMessage(id = modelId, fromUser = false, text = ""))
        _aiIsGenerating.value = true
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                aiAssistant.summarizeChatStream(chatTitle, lines).collect { partial ->
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == modelId) it.copy(text = partial, isError = false) else it
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiMessages.value = _aiMessages.value.map {
                    if (it.id == modelId) {
                        it.copy(text = e.localizedMessage ?: "تعذر تلخيص المحادثة حالياً.", isError = true)
                    } else it
                }
            } finally {
                _aiIsGenerating.value = false
            }
        }
    }

    fun clearAiChat() {
        aiJob?.cancel()
        _aiIsGenerating.value = false
        _aiMessages.value = emptyList()
    }

    fun updateWatchTogether(
        otherUid: String,
        url: String,
        title: String,
        playing: Boolean,
        positionSec: Long
    ) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            repository.updateWatchTogetherState(tid, otherUid, url, title, playing, positionSec)
                .onFailure { _feedback.tryEmit("تعذر مزامنة المشاهدة معاً") }
        }
    }

    suspend fun translateMessageText(text: String): Result<String> =
        aiAssistant.translateText(text, targetLanguage = "العربية")

    suspend fun extractTextFromImage(bitmap: android.graphics.Bitmap): Result<String> =
        aiAssistant.extractTextFromImage(bitmap)

    fun setScreenSharingState(sharing: Boolean) {
        val session = _activeVoice.value ?: return
        if (!sharing) {
            viewModelScope.launch {
                repository.clearScreenFrame(session.majlisId, session.channelId)
            }
        }
        if (session.screenSharing == sharing) return
        _activeVoice.value = session.copy(screenSharing = sharing)
        pushVoicePresence()
    }

    // --- Majlis & Channel Actions ---

    fun createMajlis(name: String, description: String, iconKey: String, onSuccess: () -> Unit = {}) {
        if (name.isBlank()) {
            _feedback.tryEmit("يرجى إدخال اسم المجلس")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createMajlis(name, description, iconKey)
            _isBusy.value = false
            res.onSuccess { newId ->
                _selectedMajlisId.value = newId
                _feedback.tryEmit("تم إنشاء المجلس بنجاح")
                onSuccess()
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "تعذر إنشاء المجلس")
            }
        }
    }

    fun createGroupFromFriends(
        groupName: String,
        memberProfiles: List<PublicProfile>,
        startCallType: String? = null, // "audio" | "video" | null
        openGroupChat: Boolean = true,
        ringInvited: Boolean = false
    ) {
        val creator = fallbackProfile()
        val distinctMembers = memberProfiles.filter { it.userId.isNotBlank() && it.userId != currentUserId }
            .distinctBy { it.userId }
        val resolvedName = groupName.trim().ifBlank {
            distinctMembers.take(2).joinToString(" و") { it.displayName.substringBefore(" ") }
                .ifBlank { "مجموعة جديدة" }
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createGroupWithInvite(
                name = resolvedName,
                creator = creator,
                memberProfiles = distinctMembers,
                startCallType = startCallType
            )
            _isBusy.value = false
            res.onSuccess { created ->
                _selectedMajlisId.value = created.majlisId
                if (ringInvited && distinctMembers.isNotEmpty()) {
                    distinctMembers.forEach { target ->
                        repository.startCall(
                            caller = creator,
                            callee = target,
                            majlisId = created.majlisId,
                            channelId = created.voiceChannelId,
                            channelName = resolvedName,
                            kind = "voice_invite"
                        )
                    }
                    _feedback.tryEmit("تم إنشاء المجموعة «$resolvedName» ودعوة الأصدقاء للمكالمة")
                } else {
                    _feedback.tryEmit("تم إنشاء المجموعة «$resolvedName»")
                }
                if (openGroupChat) {
                    _activeRoute.value = ActiveRoute.TextChannel(created.majlisId, created.textChannelId)
                }
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "تعذر إنشاء المجموعة")
            }
        }
    }

    fun startGroupCallAndPostCard(
        context: Context,
        majlis: Majlis,
        textChannel: Channel?,
        voiceChannel: Channel?,
        isVideo: Boolean
    ) {
        val me = fallbackProfile()
        val label = if (isVideo) "مكالمة فيديو جماعية" else "مكالمة صوتية جماعية"
        viewModelScope.launch {
            if (textChannel != null) {
                repository.sendChannelMessage(
                    majlis = majlis,
                    channel = textChannel,
                    senderProfile = me,
                    body = label,
                    kind = "call_log"
                )
            }
            if (voiceChannel != null) {
                val otherMembers = (profilesState.value as? UiState.Success)?.data.orEmpty()
                    .filter { it.userId != currentUserId && it.userId in majlis.memberUids }
                otherMembers.forEach { peer ->
                    repository.startCall(
                        caller = me,
                        callee = peer,
                        majlisId = majlis.id,
                        channelId = voiceChannel.id,
                        channelName = majlis.name,
                        kind = "voice_invite"
                    )
                }
                joinVoiceRoom(context, majlis, voiceChannel)
            } else {
                _feedback.tryEmit("لا توجد قناة صوتية في هذه المجموعة")
            }
        }
    }

    fun joinMajlisByCode(code: String, onSuccess: () -> Unit = {}) {
        if (code.trim().length < 4) {
            _feedback.tryEmit("يرجى إدخال رمز دعوة صحيح")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinMajlisByCode(code)
            _isBusy.value = false
            res.onSuccess { majlisId ->
                _selectedMajlisId.value = majlisId
                _feedback.tryEmit("تم الانضمام إلى المجلس بنجاح")
                onSuccess()
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "رمز الدعوة غير صالح")
            }
        }
    }

    fun createChannel(name: String, kind: String, topic: String, onSuccess: () -> Unit = {}) {
        val majlis = selectedMajlis.value ?: run {
            _feedback.tryEmit("اختر مجلساً أولاً")
            return
        }
        if (name.isBlank()) {
            _feedback.tryEmit("يرجى إدخال اسم القناة")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createChannel(majlis, name, kind, topic)
            _isBusy.value = false
            res.onSuccess {
                _feedback.tryEmit(if (kind == "voice") "تم إنشاء الغرفة الصوتية" else "تم إنشاء القناة النصية")
                onSuccess()
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "تعذر إنشاء القناة")
            }
        }
    }

    // --- Messaging ---

    fun sendChannelMessage(
        channel: Channel,
        text: String,
        kind: String = "text",
        replyTo: MessageReplyDraft? = null,
        media: EncodedMediaPayload? = null,
        location: LocationAttachment? = null,
        effect: String = "",
        spoiler: Boolean = false
    ) {
        val majlis = selectedMajlis.value ?: return
        val profile = fallbackProfile()
        if (text.isBlank()) return
        val resolvedEffect = effect.ifBlank { if (kind == "text") com.example.data.MessageEffects.detectFromText(text) else "" }
        viewModelScope.launch {
            val res = repository.sendChannelMessage(
                majlis = majlis,
                channel = channel,
                senderProfile = profile,
                body = text,
                kind = kind,
                replyTo = replyTo,
                media = media,
                location = location,
                disappearAfterSec = channel.disappearAfterSec,
                effect = resolvedEffect,
                spoiler = spoiler
            )
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.localizedMessage.orEmpty()
                _feedback.tryEmit(
                    if (msg.contains("PERMISSION_DENIED", ignoreCase = true) || msg.contains("permissions", ignoreCase = true)) {
                        "تعذر إرسال الرسالة الآن — يرجى المحاولة مرة أخرى"
                    } else {
                        msg.ifBlank { "تعذر إرسال الرسالة" }
                    }
                )
            }
        }
    }

    fun sendDirectMessage(
        otherUid: String,
        text: String,
        kind: String = "text",
        replyTo: MessageReplyDraft? = null,
        media: EncodedMediaPayload? = null,
        location: LocationAttachment? = null,
        effect: String = "",
        spoiler: Boolean = false
    ) {
        if (text.isBlank()) return
        setTyping(false)
        favoritesStore?.acceptMessageRequest(otherUid)
        val profile = fallbackProfile()
        val disappearSec = activeDirectThread.value?.disappearAfterSec ?: 0L
        val resolvedEffect = effect.ifBlank { if (kind == "text") com.example.data.MessageEffects.detectFromText(text) else "" }
        viewModelScope.launch {
            val res = repository.sendDirectMessage(
                otherUid = otherUid,
                senderProfile = profile,
                body = text,
                kind = kind,
                replyTo = replyTo,
                media = media,
                location = location,
                disappearAfterSec = disappearSec,
                effect = resolvedEffect,
                spoiler = spoiler
            )
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.localizedMessage.orEmpty()
                _feedback.tryEmit(
                    if (msg.contains("PERMISSION_DENIED", ignoreCase = true) || msg.contains("permissions", ignoreCase = true)) {
                        "تعذر إرسال الرسالة الآن — يرجى المحاولة مرة أخرى"
                    } else {
                        msg.ifBlank { "تعذر إرسال الرسالة" }
                    }
                )
            }
        }
    }

    fun toggleDirectReaction(
        otherUid: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ) {
        val tid = directThreadId(currentUserId, otherUid)
        viewModelScope.launch {
            val res = repository.toggleDirectMessageReaction(tid, messageId, currentReactions, emoji)
            if (res.isFailure) {
                _feedback.tryEmit("تعذر إضافة التفاعل")
            }
        }
    }

    fun toggleChannelReaction(
        majlisId: String,
        channelId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ) {
        viewModelScope.launch {
            val res = repository.toggleChannelMessageReaction(majlisId, channelId, messageId, currentReactions, emoji)
            if (res.isFailure) {
                _feedback.tryEmit("تعذر إضافة التفاعل")
            }
        }
    }

    // --- Voice Rooms ---

    fun joinVoiceRoom(context: Context, majlis: Majlis, channel: Channel) {
        val existing = _activeVoice.value
        if (existing?.majlisId == majlis.id && existing.channelId == channel.id) {
            _activeRoute.value = ActiveRoute.VoiceRoom(majlis.id, channel.id)
            return
        }
        val profile = fallbackProfile()
        viewModelScope.launch {
            if (existing != null) {
                repository.leaveVoiceRoom(existing.majlisId, existing.channelId)
            }
            val res = repository.joinVoiceRoom(majlis, channel, profile)
            if (res.isSuccess) {
                _activeVoice.value = ActiveVoiceSession(
                    majlisId = majlis.id,
                    majlisName = majlis.name,
                    channelId = channel.id,
                    channelName = channel.name,
                    memberUids = majlis.memberUids
                )
                VoiceAudioEngine.setMuted(false)
                VoiceAudioEngine.setSpeakerphone(context, true)
                ActiveVoiceService.start(context, "${majlis.name} • ${channel.name}")
                _activeRoute.value = ActiveRoute.VoiceRoom(majlis.id, channel.id)
            } else {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر دخول الغرفة الصوتية")
            }
        }
    }

    fun toggleMute() {
        val session = _activeVoice.value ?: return
        val next = !session.muted
        VoiceAudioEngine.setMuted(next)
        _activeVoice.value = session.copy(muted = next, speaking = if (next) false else session.speaking, audioLevel = if (next) 0 else session.audioLevel)
        pushVoicePresence()
    }

    fun toggleDeafen() {
        val session = _activeVoice.value ?: return
        val next = !session.deafened
        val nextMuted = if (next) true else session.muted
        VoiceAudioEngine.setMuted(nextMuted)
        _activeVoice.value = session.copy(deafened = next, muted = nextMuted, speaking = false, audioLevel = 0)
        pushVoicePresence()
    }

    fun toggleSpeaker(context: Context) {
        val session = _activeVoice.value ?: return
        val next = !session.speakerOn
        VoiceAudioEngine.setSpeakerphone(context, next)
        _activeVoice.value = session.copy(speakerOn = next)
    }

    fun leaveVoiceRoom(context: Context) {
        ActiveVoiceService.stop(context)
        VoiceAudioEngine.stop(context)
        leaveVoiceRoomInternal()
    }

    private fun leaveVoiceRoomInternal() {
        val session = _activeVoice.value ?: return
        _activeVoice.value = null
        if (_activeRoute.value is ActiveRoute.VoiceRoom) {
            _activeRoute.value = ActiveRoute.Hub
        }
        viewModelScope.launch {
            repository.leaveVoiceRoom(session.majlisId, session.channelId)
        }
    }

    private fun pushVoicePresence() {
        val session = _activeVoice.value ?: return
        voiceSyncJob?.cancel()
        voiceSyncJob = viewModelScope.launch {
            repository.updateVoiceState(
                majlisId = session.majlisId,
                channelId = session.channelId,
                muted = session.muted,
                deafened = session.deafened,
                speaking = session.speaking,
                audioLevel = session.audioLevel,
                screenSharing = session.screenSharing
            )
        }
    }

    // --- Calls & Ringing ---

    fun startCall(
        callee: PublicProfile,
        majlisId: String = "",
        channelId: String = "",
        channelName: String = "",
        kind: String = "direct",
        startWithVideo: Boolean = false
    ) {
        val caller = fallbackProfile()
        viewModelScope.launch {
            val res = repository.startCall(caller, callee, majlisId, channelId, channelName, kind)
            res.onSuccess { callId ->
                if (startWithVideo && ZegoCallEngine.isConfigured) {
                    pendingVideoForCallId = callId
                }
                if (kind == "direct") {
                    optimisticCallId = callId
                    optimisticCallCreatedAt = System.currentTimeMillis()
                    _activeCallBanner.value = CallSignal(
                        id = callId,
                        callerId = caller.userId,
                        callerName = caller.displayName,
                        calleeId = callee.userId,
                        calleeName = callee.displayName,
                        majlisId = majlisId,
                        channelId = channelId,
                        channelName = channelName,
                        kind = kind,
                        status = "ringing",
                        participantUids = listOf(caller.userId, callee.userId).sorted()
                    )
                    _activeRoute.value = ActiveRoute.ActiveCall
                } else {
                    _selectedTab.value = MajlisTab.CALLS
                }
                scheduleOutgoingRingTimeout(callId, callee.displayName)
            }.onFailure {
                _feedback.tryEmit(it.localizedMessage ?: "تعذر إجراء المكالمة")
            }
        }
    }

    private fun scheduleOutgoingRingTimeout(callId: String, calleeName: String) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(45_000L)
            val current = _activeCallBanner.value
            if (current?.id == callId && current.status == "ringing" && current.callerId == currentUserId) {
                repository.updateCallStatus(callId, "missed")
                _feedback.tryEmit("لم يرد $calleeName — سُجلت كمكالمة فائتة")
            }
        }
    }

    fun answerCall(context: Context, call: CallSignal) {
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        if (call.kind == "direct") {
            _activeCallBanner.value = call.copy(status = "answered")
            _activeRoute.value = ActiveRoute.ActiveCall
        }
        viewModelScope.launch {
            repository.updateCallStatus(call.id, "answered")
            ActiveVoiceService.start(context, call.callerName.ifBlank { "مكالمة مجلس" })
            if (call.kind == "voice_invite" && call.majlisId.isNotBlank() && call.channelId.isNotBlank()) {
                val majlis = (majlisesState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == call.majlisId }
                if (majlis != null) {
                    val tempChannel = Channel(
                        id = call.channelId,
                        majlisId = majlis.id,
                        name = call.channelName.ifBlank { "غرفة صوتية" },
                        kind = "voice",
                        memberUids = majlis.memberUids
                    )
                    joinVoiceRoom(context, majlis, tempChannel)
                }
            }
        }
    }

    fun declineCall(context: Context, call: CallSignal) {
        ringTimeoutJob?.cancel()
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        viewModelScope.launch {
            repository.updateCallStatus(call.id, "declined")
        }
    }

    fun endCall(context: Context, call: CallSignal) {
        ringTimeoutJob?.cancel()
        optimisticCallId = null
        pendingVideoForCallId = null
        ZegoCallEngine.stopCall()
        WebRtcCallEngine.stopCall(context)
        ActiveVoiceService.stop(context)
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        if (_activeRoute.value is ActiveRoute.ActiveCall) {
            _activeRoute.value = ActiveRoute.Hub
        }
        viewModelScope.launch {
            repository.updateCallStatus(call.id, "ended")
        }
    }

    private fun endActiveCallIfAny() {
        ringTimeoutJob?.cancel()
        val call = _activeCallBanner.value ?: return
        viewModelScope.launch {
            repository.updateCallStatus(call.id, "ended")
        }
    }

    fun triggerOutsideAppTestRing(
        context: Context,
        delaySeconds: Int = 5,
        kind: String = "direct",
        autoExitToHome: Boolean = false
    ) {
        if (!MajlisNotificationHelper.hasNotificationPermission(context)) {
            _feedback.tryEmit("يرجى تفعيل إذن الإشعارات أولاً لتجربة الرنين خارج التطبيق")
            return
        }
        val safeDelay = delaySeconds.coerceIn(3, 15)
        CallMonitorService.scheduleTestRing(
            context = context,
            delaySeconds = safeDelay,
            kind = kind,
            callerName = if (kind == "voice_invite") "سالم (دعوة غرفة)" else "أحمد (تجربة رنين)",
            channelName = "ديوانية الصوت"
        )
        testCountdownJob?.cancel()
        testCountdownJob = viewModelScope.launch {
            for (remaining in safeDelay downTo 1) {
                _testRingCountdownSec.value = remaining
                delay(1000L)
            }
            _testRingCountdownSec.value = 0
        }
        _feedback.tryEmit(
            if (autoExitToHome) "سيرن هاتفك بعد $safeDelay ثوانٍ!"
            else "اخرج الآن للشاشة الرئيسية — سيرن هاتفك بعد $safeDelay ثوانٍ!"
        )
    }

    fun cancelOutsideAppTestRing(context: Context) {
        testCountdownJob?.cancel()
        _testRingCountdownSec.value = 0
        CallMonitorService.cancelTestRing(context)
        _feedback.tryEmit("تم إلغاء الرنين التجريبي")
    }

    // --- Profile & Settings ---

    fun updateProfile(displayName: String, bio: String, status: String) {
        viewModelScope.launch {
            val res = repository.updateProfile(displayName, bio, status)
            if (res.isSuccess) {
                _feedback.tryEmit("تم تحديث ملفك الشخصي")
            } else {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر التحديث")
            }
        }
    }

    fun updateStatusQuick(status: String) {
        val current = fallbackProfile()
        viewModelScope.launch {
            val res = repository.updateProfile(current.displayName, current.bio, status)
            if (res.isSuccess) {
                val label = when (status) {
                    "online" -> "أنت متصل الآن"
                    "dnd" -> "تم تغيير حالتك إلى مشغول"
                    else -> "تم تغيير حالتك إلى مخفي"
                }
                _feedback.tryEmit(label)
            } else {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر تغيير الحالة")
            }
        }
    }

    fun updatePreferences(context: Context, ringtoneEnabled: Boolean, backgroundListener: Boolean) {
        viewModelScope.launch {
            val res = repository.updatePreferences(ringtoneEnabled, backgroundListener)
            if (res.isSuccess) {
                if (backgroundListener) CallMonitorService.start(context)
                else CallMonitorService.stop(context)
                _feedback.tryEmit("تم حفظ إعدادات الإشعارات")
            } else {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر الحفظ")
            }
        }
    }

    fun cleanupBeforeSignOut(context: Context) {
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
        setTyping(false)
        val session = _activeVoice.value
        if (session != null) {
            ActiveVoiceService.stop(context)
            VoiceAudioEngine.stop(context)
            viewModelScope.launch {
                repository.leaveVoiceRoom(session.majlisId, session.channelId)
            }
            _activeVoice.value = null
        }
        pendingVideoForCallId = null
        ZegoCallEngine.stopCall()
        WebRtcCallEngine.stopCall(context)
        viewModelScope.launch { repository.updatePresence(false) }
        CallMonitorService.stop(context)
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        MajlisNotificationHelper.cancelOngoingVoiceNotification(context)
    }

    // --- Extended Polish, Games, Remote Config, Privacy & Audio ---

    val chatFontScale: StateFlow<Float> = favoritesStore?.chatFontScale ?: MutableStateFlow(1.0f)
    val lockedChatUids: StateFlow<Set<String>> = favoritesStore?.lockedChatUids ?: MutableStateFlow(emptySet())
    val selectiveGhostAllowedUids: StateFlow<Set<String>> = favoritesStore?.selectiveGhostAllowedUids ?: MutableStateFlow(emptySet())
    val sharedNotes: StateFlow<Map<String, String>> = favoritesStore?.sharedNotes ?: MutableStateFlow(emptyMap())
    val dataUsageSentBytes: StateFlow<Long> = favoritesStore?.dataUsageSentBytes ?: MutableStateFlow(0L)
    val dataUsageRecvBytes: StateFlow<Long> = favoritesStore?.dataUsageRecvBytes ?: MutableStateFlow(0L)
    val acceptedGroupRules: StateFlow<Set<String>> = favoritesStore?.acceptedGroupRules ?: MutableStateFlow(emptySet())
    val inviteReferrals: StateFlow<Int> = favoritesStore?.inviteReferrals ?: MutableStateFlow(0)
    val lastSeenRemoteBuild: StateFlow<Long> = favoritesStore?.lastSeenRemoteBuild ?: MutableStateFlow(0L)

    val versionConfigState: StateFlow<AppVersionConfig?> =
        repository.observeVersionConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val liveConfigState: StateFlow<LiveRemoteConfig?> =
        repository.observeLiveConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val globalAnnouncementState: StateFlow<GlobalAnnouncement?> =
        repository.observeGlobalAnnouncement()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setChatFontScale(scale: Float) {
        favoritesStore?.setChatFontScale(scale)
    }

    fun toggleLockedChat(userId: String) {
        favoritesStore?.toggleLockedChat(userId)
        val locked = favoritesStore?.lockedChatUids?.value?.contains(userId) == true
        _feedback.tryEmit(if (locked) "تم قفل المحادثة وإخفاؤها" else "تم فك قفل المحادثة")
    }

    fun toggleGhostAllowed(userId: String) {
        favoritesStore?.toggleGhostAllowed(userId)
    }

    fun setSharedNote(chatKey: String, note: String) {
        favoritesStore?.setSharedNote(chatKey, note)
    }

    fun setPlaybackSpeed(speed: Float) {
        favoritesStore?.setPlaybackSpeed(speed)
        VoiceNotePlayer.setSpeed(speed)
    }

    fun recordDataSent(bytes: Long) {
        favoritesStore?.recordDataUsage(sentBytes = bytes)
    }

    fun resetDataUsage() {
        favoritesStore?.resetDataUsage()
        _feedback.tryEmit("تم تصفير عداد البيانات")
    }

    fun acceptGroupRules(majlisId: String) {
        favoritesStore?.markGroupRulesAccepted(majlisId)
    }

    fun incrementReferrals() {
        favoritesStore?.incrementReferrals()
    }

    fun markRemoteBuildApplied(build: Long) {
        favoritesStore?.setLastSeenRemoteBuild(build)
        _feedback.tryEmit("تم تطبيق التحديث الجديد بنجاح")
    }

    fun exportBackupCode(): String = favoritesStore?.exportBackupJson().orEmpty()

    fun importBackupCode(code: String): Boolean {
        val ok = favoritesStore?.importBackupJson(code) == true
        _feedback.tryEmit(if (ok) "تمت استعادة النسخة الاحتياطية بنجاح" else "الرمز غير صالح")
        return ok
    }

    fun updateDirectGameState(threadId: String, messageId: String, nextBody: String) {
        viewModelScope.launch {
            repository.updateDirectGameBody(threadId, messageId, nextBody)
        }
    }

    fun updateChannelGameState(majlisId: String, channelId: String, messageId: String, nextBody: String) {
        viewModelScope.launch {
            repository.updateChannelGameBody(majlisId, channelId, messageId, nextBody)
        }
    }

    fun saveVoiceBio(base64: String) {
        viewModelScope.launch {
            repository.updateVoiceBio(base64)
                .onSuccess { _feedback.tryEmit("تم حفظ النبذة الصوتية") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر حفظ النبذة الصوتية") }
        }
    }

    fun toggleOpenToChat(enable: Boolean) {
        val until = if (enable) System.currentTimeMillis() + 3_600_000L else 0L
        viewModelScope.launch {
            repository.setOpenToChat(until)
                .onSuccess {
                    _feedback.tryEmit(if (enable) "أنت متاح للدردشة الآن لمدة ساعة" else "تم إيقاف وضع متاح للدردشة")
                }
        }
    }

    suspend fun fetchPeekMessages(threadId: String): List<DirectMessage> =
        repository.fetchDirectPreviewMessages(threadId, 4L)

    private fun fallbackProfile(): PublicProfile =
        myProfile.value ?: PublicProfile(
            userId = currentUserId,
            displayName = currentFirebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: "عضو مجلس",
            photoUrl = currentFirebaseUser?.photoUrl?.toString().orEmpty()
        )

    private companion object {
        const val TAG = "MajlisVM"
    }
}
