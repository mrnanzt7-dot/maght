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
import com.example.ai.AiChatMessage
import com.example.ai.MajlisAiAssistant
import com.example.data.ActiveVoiceSession
import com.example.data.AppIconManager
import com.example.data.BlockedUser
import com.example.data.CallSignal
import com.example.data.Channel
import com.example.data.ChatMessage
import com.example.data.DirectMessage
import com.example.data.DirectThread
import com.example.data.EncodedMediaPayload
import com.example.data.FavoritesStore
import com.example.data.LocationAttachment
import com.example.data.Majlis
import com.example.data.MajlisIconStyle
import com.example.data.MajlisRepository
import com.example.data.MessageReplyDraft
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.data.VoiceMember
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

    val callAudioState: StateFlow<CallAudioState> = WebRtcCallEngine.audioState
    val callAudioDetail: StateFlow<String> = WebRtcCallEngine.audioDetail
    val callMuted: StateFlow<Boolean> = WebRtcCallEngine.isMuted
    val callSpeakerOn: StateFlow<Boolean> = WebRtcCallEngine.isSpeakerOn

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
                _activeCallBanner.value = live
                if (live == null || live.status != "ringing") {
                    ringTimeoutJob?.cancel()
                }
                val ctx = appContext
                if (live != null && live.status == "answered" && live.kind == "direct") {
                    if (ctx != null) {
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
                } else if (WebRtcCallEngine.activeCallId.value != null) {
                    WebRtcCallEngine.stopCall(ctx)
                    if (ctx != null && _activeVoice.value == null) {
                        ActiveVoiceService.stop(ctx)
                    }
                }
                if (live == null && _activeRoute.value is ActiveRoute.ActiveCall) {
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
            val peerLabel = if (live.callerId == currentUserId) live.calleeName else live.callerName
            ActiveVoiceService.start(context.applicationContext, peerLabel.ifBlank { "مكالمة مجلس" })
        }
    }

    fun toggleCallMute() {
        val next = !WebRtcCallEngine.isMuted.value
        WebRtcCallEngine.setMuted(next)
        VoiceAudioEngine.setMuted(next)
    }

    fun toggleCallSpeaker(context: Context) {
        val next = !WebRtcCallEngine.isSpeakerOn.value
        WebRtcCallEngine.setSpeakerphone(context.applicationContext, next)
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

    fun publishStory(text: String, imageBase64: String, bgColorKey: String) {
        val profile = fallbackProfile()
        viewModelScope.launch {
            repository.publishStory(profile, text, imageBase64, bgColorKey)
                .onSuccess { _feedback.tryEmit("تم نشر قصتك لمدة 24 ساعة") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر نشر القصة") }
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

    fun addMajlisMember(majlis: Majlis, profile: PublicProfile) {
        viewModelScope.launch {
            repository.addMajlisMember(majlis, profile.userId)
                .onSuccess { _feedback.tryEmit("تمت إضافة ${profile.displayName}") }
                .onFailure { _feedback.tryEmit(it.localizedMessage ?: "تعذر إضافة العضو") }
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
        effect: String = ""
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
                effect = resolvedEffect
            )
            if (res.isFailure) {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال الرسالة")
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
        effect: String = ""
    ) {
        if (text.isBlank()) return
        setTyping(false)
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
                effect = resolvedEffect
            )
            if (res.isFailure) {
                _feedback.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال الرسالة")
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
        kind: String = "direct"
    ) {
        val caller = fallbackProfile()
        viewModelScope.launch {
            val res = repository.startCall(caller, callee, majlisId, channelId, channelName, kind)
            res.onSuccess { callId ->
                _selectedTab.value = MajlisTab.CALLS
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
            _selectedTab.value = MajlisTab.CALLS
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
        WebRtcCallEngine.stopCall(context)
        viewModelScope.launch { repository.updatePresence(false) }
        CallMonitorService.stop(context)
        MajlisNotificationHelper.cancelIncomingCallNotification(context)
        MajlisNotificationHelper.cancelOngoingVoiceNotification(context)
    }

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
