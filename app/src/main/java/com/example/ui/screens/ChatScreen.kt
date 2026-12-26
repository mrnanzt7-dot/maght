package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calls.VoiceAudioEngine
import com.example.data.ArabicTimeFormatter
import com.example.data.ChatMessage
import com.example.data.ChatThemePreset
import com.example.data.DirectMessage
import com.example.data.DirectThread
import com.example.data.DisappearOptions
import com.example.data.EncodedMediaPayload
import com.example.data.LocationAttachment
import com.example.data.MajlisMediaHelper
import com.example.data.MessageEffects
import com.example.data.MessageReplyDraft
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.UiState
import com.example.data.VoiceNotePlayer
import com.example.data.VoiceNoteRecorder
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOnline
import androidx.compose.ui.text.font.FontStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DisplayMessageItem(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderPhoto: String,
    val body: String,
    val kind: String,
    val timeLabel: String,
    val status: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val replyToSender: String = "",
    val replyToPreview: String = "",
    val mediaBase64: String = "",
    val mediaMime: String = "",
    val mediaName: String = "",
    val mediaDurationSec: Long = 0L,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "",
    val effect: String = ""
)

private fun formatTime(ts: com.google.firebase.Timestamp?): String =
    ArabicTimeFormatter.formatRelative(ts)

private fun messagePreviewText(item: DisplayMessageItem): String = when {
    item.deleted -> "تم حذف هذه الرسالة"
    item.kind == "voice" -> "رسالة صوتية"
    item.kind == "image" -> "صورة"
    item.kind == "file" -> item.mediaName.ifBlank { "ملف مرفق" }
    item.kind == "location" -> "موقع مباشر"
    else -> item.body
}.take(100)

@Composable
fun ChannelChatScreen(
    title: String,
    subtitle: String,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    pinnedText: String = "",
    pinnedSender: String = "",
    disappearAfterSec: Long = 0L,
    chatThemeKey: String = "default",
    isDarkTheme: Boolean = true,
    initialDraft: String = "",
    dataSaverMode: Boolean = false,
    onDraftChange: (String) -> Unit = {},
    onSelectChatTheme: (String) -> Unit = {},
    onTranslateText: (suspend (String) -> Result<String>)? = null,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)? = null,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String) -> Unit,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit = { _, _, _ -> },
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit = { _, _, _ -> },
    onSetDisappearTimer: (Long) -> Unit = {},
    onEditMessage: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onUnsendMessage: (messageId: String) -> Unit = {},
    onSummarize: (List<String>) -> Unit = {},
    onNotice: (String) -> Unit = {}
) {
    val items = (messagesState as? UiState.Success)?.data.orEmpty().map {
        DisplayMessageItem(
            id = it.id,
            senderId = it.senderId,
            senderName = it.senderName,
            senderPhoto = it.senderPhoto,
            body = it.body,
            kind = it.kind,
            timeLabel = formatTime(it.createdAt),
            reactions = it.reactions,
            replyToSender = it.replyToSender,
            replyToPreview = it.replyToPreview,
            mediaBase64 = it.mediaBase64,
            mediaMime = it.mediaMime,
            mediaName = it.mediaName,
            mediaDurationSec = it.mediaDurationSec,
            edited = it.edited,
            deleted = it.deleted,
            latitude = it.latitude,
            longitude = it.longitude,
            locationLabel = it.locationLabel,
            effect = it.effect
        )
    }
    ChatScreenBody(
        title = title,
        subtitle = subtitle,
        isDirect = false,
        peerPhotoUrl = "",
        peerProfile = null,
        directThread = null,
        nickname = "",
        peerIsTyping = false,
        pinnedText = pinnedText,
        pinnedSender = pinnedSender,
        disappearAfterSec = disappearAfterSec,
        chatThemeKey = chatThemeKey,
        isDarkTheme = isDarkTheme,
        initialDraft = initialDraft,
        dataSaverMode = dataSaverMode,
        currentUserId = currentUserId,
        isLoading = messagesState is UiState.Loading,
        errorText = (messagesState as? UiState.Error)?.message,
        messages = items,
        onBack = onBack,
        onSend = onSend,
        onDraftChange = onDraftChange,
        onSelectChatTheme = onSelectChatTheme,
        onSaveNickname = {},
        onUpdateWatchState = { _, _, _, _ -> },
        onTranslateText = onTranslateText,
        onExtractTextFromImage = onExtractTextFromImage,
        onReact = onReact,
        onSetTyping = {},
        onPinMessage = onPinMessage,
        onSetDisappearTimer = onSetDisappearTimer,
        onEditMessage = onEditMessage,
        onUnsendMessage = onUnsendMessage,
        onSummarize = onSummarize,
        onBlockPeer = null,
        onReportPeer = null,
        onCallClick = null,
        onNotice = onNotice
    )
}

@Composable
fun DirectChatScreen(
    title: String,
    subtitle: String,
    peerProfile: PublicProfile? = null,
    directThread: DirectThread? = null,
    nickname: String = "",
    peerPhotoUrl: String = "",
    peerIsTyping: Boolean = false,
    pinnedText: String = "",
    pinnedSender: String = "",
    disappearAfterSec: Long = 0L,
    chatThemeKey: String = "default",
    isDarkTheme: Boolean = true,
    initialDraft: String = "",
    dataSaverMode: Boolean = false,
    onDraftChange: (String) -> Unit = {},
    onSelectChatTheme: (String) -> Unit = {},
    onSaveNickname: (String) -> Unit = {},
    onUpdateWatchState: (String, String, Boolean, Long) -> Unit = { _, _, _, _ -> },
    onTranslateText: (suspend (String) -> Result<String>)? = null,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)? = null,
    currentUserId: String,
    messagesState: UiState<List<DirectMessage>>,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String) -> Unit,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit = { _, _, _ -> },
    onSetTyping: (Boolean) -> Unit = {},
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit = { _, _, _ -> },
    onSetDisappearTimer: (Long) -> Unit = {},
    onEditMessage: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onUnsendMessage: (messageId: String) -> Unit = {},
    onSummarize: (List<String>) -> Unit = {},
    onBlockPeer: ((PublicProfile) -> Unit)? = null,
    onReportPeer: ((reason: String, details: String) -> Unit)? = null,
    onCallClick: () -> Unit,
    onNotice: (String) -> Unit = {}
) {
    val items = (messagesState as? UiState.Success)?.data.orEmpty().map {
        DisplayMessageItem(
            id = it.id,
            senderId = it.senderId,
            senderName = it.senderName,
            senderPhoto = it.senderPhoto,
            body = it.body,
            kind = it.kind,
            timeLabel = formatTime(it.createdAt),
            status = it.status,
            reactions = it.reactions,
            replyToSender = it.replyToSender,
            replyToPreview = it.replyToPreview,
            mediaBase64 = it.mediaBase64,
            mediaMime = it.mediaMime,
            mediaName = it.mediaName,
            mediaDurationSec = it.mediaDurationSec,
            edited = it.edited,
            deleted = it.deleted,
            latitude = it.latitude,
            longitude = it.longitude,
            locationLabel = it.locationLabel,
            effect = it.effect
        )
    }
    ChatScreenBody(
        title = title,
        subtitle = subtitle,
        isDirect = true,
        peerPhotoUrl = peerPhotoUrl,
        peerProfile = peerProfile,
        directThread = directThread,
        nickname = nickname,
        peerIsTyping = peerIsTyping,
        pinnedText = pinnedText,
        pinnedSender = pinnedSender,
        disappearAfterSec = disappearAfterSec,
        chatThemeKey = chatThemeKey,
        isDarkTheme = isDarkTheme,
        initialDraft = initialDraft,
        dataSaverMode = dataSaverMode,
        currentUserId = currentUserId,
        isLoading = messagesState is UiState.Loading,
        errorText = (messagesState as? UiState.Error)?.message,
        messages = items,
        onBack = onBack,
        onSend = onSend,
        onDraftChange = onDraftChange,
        onSelectChatTheme = onSelectChatTheme,
        onSaveNickname = onSaveNickname,
        onUpdateWatchState = onUpdateWatchState,
        onTranslateText = onTranslateText,
        onExtractTextFromImage = onExtractTextFromImage,
        onReact = onReact,
        onSetTyping = onSetTyping,
        onPinMessage = onPinMessage,
        onSetDisappearTimer = onSetDisappearTimer,
        onEditMessage = onEditMessage,
        onUnsendMessage = onUnsendMessage,
        onSummarize = onSummarize,
        onBlockPeer = onBlockPeer,
        onReportPeer = onReportPeer,
        onCallClick = onCallClick,
        onNotice = onNotice
    )
}

@Composable
private fun ChatScreenBody(
    title: String,
    subtitle: String,
    isDirect: Boolean,
    peerPhotoUrl: String,
    peerProfile: PublicProfile?,
    directThread: DirectThread?,
    nickname: String,
    peerIsTyping: Boolean,
    pinnedText: String,
    pinnedSender: String,
    disappearAfterSec: Long,
    chatThemeKey: String,
    isDarkTheme: Boolean,
    initialDraft: String,
    dataSaverMode: Boolean,
    currentUserId: String,
    isLoading: Boolean,
    errorText: String?,
    messages: List<DisplayMessageItem>,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String) -> Unit,
    onDraftChange: (String) -> Unit,
    onSelectChatTheme: (String) -> Unit,
    onSaveNickname: (String) -> Unit,
    onUpdateWatchState: (String, String, Boolean, Long) -> Unit,
    onTranslateText: (suspend (String) -> Result<String>)?,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)?,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit,
    onSetTyping: (Boolean) -> Unit,
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit,
    onSetDisappearTimer: (Long) -> Unit,
    onEditMessage: (messageId: String, newBody: String) -> Unit,
    onUnsendMessage: (messageId: String) -> Unit,
    onSummarize: (List<String>) -> Unit,
    onBlockPeer: ((PublicProfile) -> Unit)?,
    onReportPeer: ((reason: String, details: String) -> Unit)?,
    onCallClick: (() -> Unit)?,
    onNotice: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    val themePreset = ChatThemePreset.fromKey(chatThemeKey)
    val displayTitle = nickname.ifBlank { title }
    val outgoingBubbleColor = if (themePreset.bubbleHex != 0L) Color(themePreset.bubbleHex) else cs.primary
    val outgoingOnBubbleColor = if (themePreset.onBubbleHex != 0L) Color(themePreset.onBubbleHex) else cs.onPrimary

    var draft by remember { mutableStateOf(initialDraft) }
    var selectedEffect by remember { mutableStateOf("") }
    var activeEffect by remember { mutableStateOf("") }
    var activeEffectTrigger by remember { mutableLongStateOf(0L) }
    var effectsInitialized by remember { mutableStateOf(false) }
    var lastSeenEffectMsgId by remember { mutableStateOf("") }

    var replyDraft by remember { mutableStateOf<MessageReplyDraft?>(null) }
    var selectedMsgForActions by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var editingMsg by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showEffectPickerDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showWatchTogetherDialog by remember { mutableStateOf(false) }
    var fullscreenBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var showOcrDialog by remember { mutableStateOf(false) }
    var ocrLoading by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf("") }
    var ocrError by remember { mutableStateOf<String?>(null) }

    val translations = remember { mutableStateMapOf<String, String>() }
    val translatingIds = remember { mutableStateMapOf<String, Boolean>() }

    val triggerOcr: (Bitmap) -> Unit = { bmp ->
        val fn = onExtractTextFromImage
        if (fn != null) {
            showOcrDialog = true
            ocrLoading = true
            ocrText = ""
            ocrError = null
            scope.launch {
                val res = fn(bmp)
                ocrLoading = false
                res.onSuccess { ocrText = it }
                    .onFailure { ocrError = it.localizedMessage ?: "تعذر استخراج النص" }
            }
        }
    }

    val triggerTranslate: (DisplayMessageItem) -> Unit = { msg ->
        val fn = onTranslateText
        if (fn != null && translatingIds[msg.id] != true) {
            translatingIds[msg.id] = true
            scope.launch {
                val res = fn(msg.body)
                translatingIds[msg.id] = false
                res.onSuccess { translations[msg.id] = it }
                    .onFailure { onNotice(it.localizedMessage ?: "تعذرت الترجمة") }
            }
        }
    }

    val triggerEffectPlayback: (String) -> Unit = { fx ->
        if (fx.isNotBlank()) {
            activeEffect = fx
            activeEffectTrigger = System.currentTimeMillis()
        }
    }

    LaunchedEffect(messages.lastOrNull()?.id) {
        val last = messages.lastOrNull() ?: return@LaunchedEffect
        if (!effectsInitialized) {
            effectsInitialized = true
            lastSeenEffectMsgId = last.id
            return@LaunchedEffect
        }
        if (last.id != lastSeenEffectMsgId) {
            lastSeenEffectMsgId = last.id
            if (last.effect.isNotBlank() && !last.deleted) {
                triggerEffectPlayback(last.effect)
            }
        }
    }

    val recorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableLongStateOf(0L) }
    var isUploadingMedia by remember { mutableStateOf(false) }

    val playingId by VoiceNotePlayer.playingId.collectAsStateWithLifecycle()
    val playProgress by VoiceNotePlayer.progress.collectAsStateWithLifecycle()

    val startRecording = {
        recorder.start()
            .onSuccess {
                isRecording = true
                recordSeconds = 0L
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            .onFailure { onNotice("تعذر تشغيل الميكروفون") }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
        else onNotice("يجب منح إذن الميكروفون لتسجيل الرسائل الصوتية")
    }

    val shareCurrentLocation = {
        isUploadingMedia = true
        MajlisLocationHelper.fetchCurrentLocation(context) { res ->
            isUploadingMedia = false
            res.onSuccess { loc ->
                onSend("موقع مباشر: ${loc.label}", "location", replyDraft, null, loc, "")
                replyDraft = null
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "تعذر جلب الموقع الحالي")
            }
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) shareCurrentLocation()
        else onNotice("يجب منح إذن الموقع لمشاركة موقعك المباشر")
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingMedia = true
            val res = MajlisMediaHelper.encodePickedImage(context, uri, dataSaverMode)
            isUploadingMedia = false
            res.onSuccess { payload ->
                onSend("صورة", "image", replyDraft, payload, null, "")
                replyDraft = null
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "تعذر إرسال الصورة")
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingMedia = true
            val res = MajlisMediaHelper.encodePickedFile(context, uri)
            isUploadingMedia = false
            res.onSuccess { payload ->
                onSend(payload.name.ifBlank { "ملف مرفق" }, "file", replyDraft, payload, null, "")
                replyDraft = null
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "تعذر إرسال الملف")
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording && recordSeconds < 30L) {
                delay(1000L)
                recordSeconds += 1L
            }
            if (isRecording && recordSeconds >= 30L) {
                isRecording = false
                recorder.stopAndEncode()
                    .onSuccess { payload ->
                        onSend("رسالة صوتية", "voice", replyDraft, payload, null, "")
                        replyDraft = null
                    }
                    .onFailure { onNotice(it.localizedMessage ?: "تعذر حفظ التسجيل") }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            VoiceNotePlayer.stop()
            if (isDirect) onSetTyping(false)
        }
    }

    val listState = rememberLazyListState()
    val showScrollBottom by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messages.isNotEmpty() && lastVisible < messages.lastIndex - 1
        }
    }

    LaunchedEffect(messages.size, peerIsTyping) {
        if (messages.isNotEmpty()) {
            val target = messages.lastIndex + (if (peerIsTyping) 1 else 0)
            listState.animateScrollToItem(target.coerceAtLeast(0))
        }
    }

    val peerOnline = StatusLabels.isActivelyOnline(peerProfile)
    val peerDisplayStatus = when {
        !isDirect -> null
        peerOnline -> if (peerProfile?.status == "in_voice") "in_voice" else "online"
        else -> peerProfile?.status ?: "offline"
    }

    val chatBackgroundModifier = if (themePreset != ChatThemePreset.DEFAULT) {
        val topColor = Color(if (isDarkTheme) themePreset.bgTopDarkHex else themePreset.bgTopLightHex)
        val bottomColor = Color(if (isDarkTheme) themePreset.bgBottomDarkHex else themePreset.bgBottomLightHex)
        Modifier.background(Brush.verticalGradient(listOf(topColor, bottomColor)))
    } else {
        Modifier.background(cs.background)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(chatBackgroundModifier)
            .imePadding()
    ) {
        Surface(color = cs.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("chat_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = cs.onSurface)
                }
                if (!isDirect) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape).background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Tag, null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    }
                } else {
                    AvatarCircle(name = displayTitle, photoUrl = peerPhotoUrl, size = 42.dp, status = peerDisplayStatus)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val headerSubtitle = when {
                        isDirect && peerIsTyping -> "يكتب الآن..."
                        isDirect && nickname.isNotBlank() -> "$title • ${StatusLabels.presenceText(peerProfile)}"
                        isDirect -> StatusLabels.presenceText(peerProfile)
                        else -> subtitle.ifBlank { "محادثة الغرفة" }
                    }
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isDirect && peerIsTyping -> cs.primary
                            isDirect && peerOnline -> StatusOnline
                            else -> cs.onSurfaceVariant
                        },
                        fontWeight = if (isDirect && peerIsTyping) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onCallClick != null) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCallClick()
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = cs.primary,
                        modifier = Modifier.padding(end = 2.dp).height(48.dp).testTag("chat_call_member_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "اتصال صوتي", tint = cs.onPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("رنين", color = cs.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showHeaderMenu = true }, modifier = Modifier.size(48.dp).testTag("chat_options_menu")) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "خيارات المحادثة", tint = cs.onSurface)
                    }
                    DropdownMenu(
                        expanded = showHeaderMenu,
                        onDismissRequest = { showHeaderMenu = false },
                        containerColor = cs.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("تلخيص المحادثة بالذكاء الاصطناعي", color = cs.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = cs.primary) },
                            onClick = {
                                showHeaderMenu = false
                                val lines = messages.filter { !it.deleted && it.kind != "system" }
                                    .map { "${it.senderName}: ${messagePreviewText(it)}" }
                                onSummarize(lines)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("الرسائل المؤقتة (${DisappearOptions.label(disappearAfterSec)})", color = cs.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.Timer, null, tint = cs.primary) },
                            onClick = { showHeaderMenu = false; showTimerDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("ثيم وخلفية المحادثة (${themePreset.label})", color = cs.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = cs.primary) },
                            onClick = { showHeaderMenu = false; showThemeDialog = true }
                        )
                        if (isDirect) {
                            DropdownMenuItem(
                                text = { Text("تغيير لقب الصديق", color = cs.onSurface) },
                                leadingIcon = { Icon(Icons.Rounded.Person, null, tint = cs.primary) },
                                onClick = { showHeaderMenu = false; showNicknameDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("المشاهدة معاً (فيديو متزامن)", color = cs.onSurface) },
                                leadingIcon = { Icon(Icons.Rounded.SmartDisplay, null, tint = cs.primary) },
                                onClick = { showHeaderMenu = false; showWatchTogetherDialog = true }
                            )
                        }
                        if (isDirect && peerProfile != null && onBlockPeer != null) {
                            HorizontalDivider(color = cs.outlineVariant)
                            DropdownMenuItem(
                                text = { Text("حظر المستخدم", color = CoralDestructive) },
                                leadingIcon = { Icon(Icons.Rounded.Block, null, tint = CoralDestructive) },
                                onClick = { showHeaderMenu = false; onBlockPeer(peerProfile) }
                            )
                        }
                        if (isDirect && onReportPeer != null) {
                            DropdownMenuItem(
                                text = { Text("إبلاغ عن إساءة", color = CoralDestructive) },
                                leadingIcon = { Icon(Icons.Rounded.Flag, null, tint = CoralDestructive) },
                                onClick = { showHeaderMenu = false; showReportDialog = true }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = cs.outlineVariant)

        if (pinnedText.isNotBlank()) {
            Surface(color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().testTag("pinned_message_banner")) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رسالة مثبّتة" + if (pinnedSender.isNotBlank()) " • $pinnedSender" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = pinnedText,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onPinMessage("", "", "") }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إلغاء التثبيت", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant)
        }

        if (isDirect && directThread?.watchUrl?.isNotBlank() == true) {
            Surface(
                onClick = { showWatchTogetherDialog = true },
                color = cs.primaryContainer,
                modifier = Modifier.fillMaxWidth().testTag("watch_together_live_banner")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.SmartDisplay, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    Text(
                        text = "جلسة مشاهدة معاً نشطة • ${if (directThread.watchPlaying) "يعمل الآن" else "متوقف"} — اضغط للانضمام",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            HorizontalDivider(color = cs.outlineVariant)
        }

        // Messages List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> {
                    CircularProgressIndicator(color = cs.primary, modifier = Modifier.align(Alignment.Center))
                }
                errorText != null -> {
                    Text(
                        text = errorText,
                        color = CoralDestructive,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                }
                messages.isEmpty() && !peerIsTyping -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AvatarCircle(name = title, photoUrl = peerPhotoUrl, size = 76.dp, status = peerDisplayStatus)
                        Spacer(Modifier.height(14.dp))
                        Text(title, style = MaterialTheme.typography.titleLarge, color = cs.onBackground, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "أرسل رسالة نصية أو صوتية أو صورة، أو اضغط «رنين» للتحدث مباشرة",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (isDirect) {
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("السلام عليكم", "فاضي نحكي؟", "رن علي").forEach { quick ->
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSend(quick, "text", null, null, null, "")
                                        },
                                        shape = RoundedCornerShape(20.dp),
                                        color = cs.primaryContainer,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                            Text(quick, color = cs.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                            val prev = messages.getOrNull(index - 1)
                            val next = messages.getOrNull(index + 1)
                            val isFirstInGroup = prev == null || prev.kind == "system" || prev.senderId != msg.senderId
                            val isLastInGroup = next == null || next.kind == "system" || next.senderId != msg.senderId
                            if (msg.kind == "system") {
                                SystemMessageBanner(msg.body)
                            } else {
                                MessageBubble(
                                    item = msg,
                                    isDirect = isDirect,
                                    isMine = msg.senderId == currentUserId,
                                    currentUserId = currentUserId,
                                    showHeader = isFirstInGroup,
                                    showAvatarAndTime = isLastInGroup,
                                    outgoingBubbleColor = outgoingBubbleColor,
                                    outgoingOnBubbleColor = outgoingOnBubbleColor,
                                    playingId = playingId,
                                    playProgress = playProgress,
                                    translatedText = translations[msg.id],
                                    isTranslating = translatingIds[msg.id] == true,
                                    canTranslate = onTranslateText != null && msg.senderId != currentUserId &&
                                        msg.kind == "text" && !msg.deleted && Regex("[A-Za-z]{2,}").containsMatchIn(msg.body),
                                    onTranslateClick = {
                                        if (translations.containsKey(msg.id)) translations.remove(msg.id)
                                        else triggerTranslate(msg)
                                    },
                                    onReplayEffect = { triggerEffectPlayback(msg.effect) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedMsgForActions = msg
                                    },
                                    onToggleReaction = { emoji ->
                                        onReact(msg.id, msg.reactions, emoji)
                                    },
                                    onOpenFullscreenImage = { bmp -> fullscreenBitmap = bmp }
                                )
                            }
                            if (isLastInGroup) Spacer(Modifier.height(6.dp))
                        }

                        if (peerIsTyping) {
                            item(key = "peer_typing_row") {
                                TypingIndicatorBubble(peerName = title.substringBefore(" "))
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollBottom,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch { listState.animateScrollToItem(messages.lastIndex) }
                            },
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.primary,
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "النزول لآخر رسالة")
                        }
                    }
                }
            }
        }

        if (isUploadingMedia) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.primary)
                Text("جاري تجهيز المرفق...", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }

        replyDraft?.let { rd ->
            ReplyComposerPreview(draft = rd, onDismiss = { replyDraft = null })
        }

        if (selectedEffect.isNotBlank()) {
            Surface(
                color = cs.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Celebration, null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "تأثير مرفق: ${MessageEffects.label(selectedEffect)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { selectedEffect = "" }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إزالة التأثير", tint = cs.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Composer / Live Voice Recording Bar
        Surface(color = cs.surface, modifier = Modifier.fillMaxWidth()) {
            if (isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("voice_recording_bar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            isRecording = false
                            recorder.stopAndDiscard()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "إلغاء التسجيل", tint = CoralDestructive)
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(CoralDestructive))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "جاري التسجيل • ${ArabicTimeFormatter.formatDuration(recordSeconds)} / 00:30",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        onClick = {
                            isRecording = false
                            recorder.stopAndEncode()
                                .onSuccess { payload ->
                                    onSend("رسالة صوتية", "voice", replyDraft, payload, null, "")
                                    replyDraft = null
                                }
                                .onFailure { onNotice(it.localizedMessage ?: "تعذر إرسال التسجيل") }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary
                        ),
                        modifier = Modifier.size(48.dp).testTag("voice_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال الرسالة الصوتية", modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showAttachDialog = true },
                        modifier = Modifier.size(48.dp).testTag("chat_attach_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إرفاق صورة أو ملف", tint = cs.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = { showEffectPickerDialog = true },
                        modifier = Modifier.size(48.dp).testTag("chat_effect_button")
                    ) {
                        Icon(
                            Icons.Rounded.Celebration,
                            contentDescription = "إضافة تأثير بصري",
                            tint = if (selectedEffect.isNotBlank()) cs.primary else cs.onSurfaceVariant
                        )
                    }
                    TextField(
                        value = draft,
                        onValueChange = {
                            if (it.length <= 1500) {
                                draft = it
                                onDraftChange(it)
                                if (isDirect) onSetTyping(it.isNotBlank())
                            }
                        },
                        placeholder = { Text("اكتب رسالة...", color = cs.onSurfaceVariant) },
                        shape = RoundedCornerShape(26.dp),
                        maxLines = 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = cs.background,
                            unfocusedContainerColor = cs.background,
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            cursorColor = cs.primary,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (draft.isNotBlank()) {
                                    val fx = selectedEffect
                                    onSend(draft, "text", replyDraft, null, null, fx)
                                    draft = ""
                                    onDraftChange("")
                                    selectedEffect = ""
                                    replyDraft = null
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    if (draft.isBlank()) {
                        FilledIconButton(
                            onClick = {
                                if (VoiceAudioEngine.hasMicPermission(context)) startRecording()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = cs.primaryContainer,
                                contentColor = cs.primary
                            ),
                            modifier = Modifier.size(48.dp).testTag("chat_voice_record_button")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "تسجيل رسالة صوتية", modifier = Modifier.size(22.dp))
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val fx = selectedEffect
                                onSend(draft, "text", replyDraft, null, null, fx)
                                draft = ""
                                onDraftChange("")
                                selectedEffect = ""
                                replyDraft = null
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = outgoingBubbleColor,
                                contentColor = outgoingOnBubbleColor
                            ),
                            modifier = Modifier.size(48.dp).testTag("chat_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    MessageEffectOverlay(
        effect = activeEffect,
        triggerId = activeEffectTrigger,
        onFinished = { activeEffect = "" }
    )
    }

    selectedMsgForActions?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMsgForActions = null },
            containerColor = cs.surface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickReactionEmojis.forEach { emoji ->
                        IconButton(
                            onClick = {
                                onReact(msg.id, msg.reactions, emoji)
                                selectedMsgForActions = null
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            replyDraft = MessageReplyDraft(
                                messageId = msg.id,
                                senderName = msg.senderName,
                                preview = messagePreviewText(msg)
                            )
                            selectedMsgForActions = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Reply, contentDescription = null, tint = cs.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("رد على هذه الرسالة", color = cs.onSurface, modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("message", msg.body))
                            Toast.makeText(context, "تم نسخ الرسالة", Toast.LENGTH_SHORT).show()
                            selectedMsgForActions = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = cs.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Text("نسخ النص", color = cs.onSurface, modifier = Modifier.weight(1f))
                    }
                    if (!msg.deleted && msg.kind == "text" && onTranslateText != null) {
                        TextButton(
                            onClick = {
                                triggerTranslate(msg)
                                selectedMsgForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Translate, contentDescription = null, tint = cs.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("ترجمة إلى العربية", color = cs.onSurface, modifier = Modifier.weight(1f))
                        }
                    }
                    if (!msg.deleted && msg.kind == "image" && onExtractTextFromImage != null && msg.mediaBase64.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val bmp = MajlisMediaHelper.decodeImageBitmap(msg.mediaBase64)
                                selectedMsgForActions = null
                                if (bmp != null) triggerOcr(bmp)
                                else onNotice("تعذر قراءة الصورة")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = cs.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("استخراج النص من الصورة (OCR)", color = cs.onSurface, modifier = Modifier.weight(1f))
                        }
                    }
                    if (!msg.deleted) {
                        TextButton(
                            onClick = {
                                onPinMessage(msg.id, messagePreviewText(msg), msg.senderName)
                                selectedMsgForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = cs.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("تثبيت في أعلى المحادثة", color = cs.onSurface, modifier = Modifier.weight(1f))
                        }
                    }
                    if (msg.senderId == currentUserId && !msg.deleted) {
                        if (msg.kind == "text") {
                            TextButton(
                                onClick = {
                                    editingMsg = msg
                                    selectedMsgForActions = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = cs.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Text("تعديل الرسالة", color = cs.onSurface, modifier = Modifier.weight(1f))
                            }
                        }
                        TextButton(
                            onClick = {
                                onUnsendMessage(msg.id)
                                selectedMsgForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CoralDestructive)
                            Spacer(Modifier.width(8.dp))
                            Text("حذف لدى الجميع", color = CoralDestructive, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMsgForActions = null }) {
                    Text("إغلاق", color = cs.primary)
                }
            }
        )
    }

    editingMsg?.let { target ->
        var editText by remember(target.id) { mutableStateOf(target.body) }
        AlertDialog(
            onDismissRequest = { editingMsg = null },
            containerColor = cs.surface,
            title = { Text("تعديل الرسالة", color = cs.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { if (it.length <= 1500) editText = it },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                TextButton(onClick = { editingMsg = null }) { Text("إلغاء", color = cs.onSurfaceVariant) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editText.isNotBlank()) {
                            onEditMessage(target.id, editText)
                            editingMsg = null
                        }
                    }
                ) { Text("حفظ", color = cs.primary, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            containerColor = cs.surface,
            title = { Text("الرسائل المؤقتة", color = cs.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("اختر مدة اختفاء الرسائل الجديدة تلقائياً:", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    DisappearOptions.options.forEach { (sec, label) ->
                        TextButton(
                            onClick = {
                                onSetDisappearTimer(sec)
                                showTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (sec == disappearAfterSec) "✓ $label" else label,
                                color = if (sec == disappearAfterSec) cs.primary else cs.onSurface,
                                fontWeight = if (sec == disappearAfterSec) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimerDialog = false }) { Text("إغلاق", color = cs.primary) }
            }
        )
    }

    if (showReportDialog && onReportPeer != null) {
        var reason by remember { mutableStateOf("محتوى غير لائق أو مسيء") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = cs.surface,
            title = { Text("إبلاغ عن «$title»", color = cs.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("محتوى غير لائق أو مسيء", "إزعاج أو رسائل عشوائية", "انتحال شخصية", "سلوك مخالف آخر").forEach { option ->
                        TextButton(onClick = { reason = option }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (reason == option) "✓ $option" else option,
                                color = if (reason == option) CoralDestructive else cs.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { if (it.length <= 500) details = it },
                        placeholder = { Text("تفاصيل إضافية (اختياري)") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("إلغاء", color = cs.onSurfaceVariant) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReportPeer(reason, details)
                        showReportDialog = false
                    }
                ) { Text("إرسال البلاغ", color = CoralDestructive, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showAttachDialog) {
        AttachMediaDialog(
            onDismiss = { showAttachDialog = false },
            onPickImage = {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickFile = {
                filePicker.launch(arrayOf("*/*"))
            },
            onShareLocation = {
                if (MajlisLocationHelper.hasLocationPermission(context)) {
                    shareCurrentLocation()
                } else {
                    locationPermLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                }
            },
            onOpenWatchTogether = if (isDirect) {
                { showWatchTogetherDialog = true }
            } else null
        )
    }

    if (showEffectPickerDialog) {
        EffectPickerDialog(
            selectedEffect = selectedEffect,
            onDismiss = { showEffectPickerDialog = false },
            onSelect = { fx ->
                selectedEffect = fx
                showEffectPickerDialog = false
                if (fx.isNotBlank()) triggerEffectPlayback(fx)
            }
        )
    }

    if (showThemeDialog) {
        ChatThemeDialog(
            currentKey = chatThemeKey,
            onDismiss = { showThemeDialog = false },
            onSelect = { key -> onSelectChatTheme(key) }
        )
    }

    if (showNicknameDialog && isDirect) {
        NicknameDialog(
            peerName = title,
            currentNickname = nickname,
            onDismiss = { showNicknameDialog = false },
            onSave = { next ->
                onSaveNickname(next)
                showNicknameDialog = false
            }
        )
    }

    if (showWatchTogetherDialog && isDirect) {
        WatchTogetherDialog(
            peerName = displayTitle,
            thread = directThread,
            onDismiss = { showWatchTogetherDialog = false },
            onUpdateWatchState = onUpdateWatchState
        )
    }

    if (showOcrDialog) {
        OcrResultDialog(
            isLoading = ocrLoading,
            text = ocrText,
            error = ocrError,
            onDismiss = { showOcrDialog = false }
        )
    }

    fullscreenBitmap?.let { bmp ->
        FullscreenImageViewerDialog(
            bitmap = bmp,
            onDismiss = { fullscreenBitmap = null },
            onExtractText = if (onExtractTextFromImage != null) {
                { targetBmp ->
                    fullscreenBitmap = null
                    triggerOcr(targetBmp)
                }
            } else null
        )
    }
}

@Composable
private fun SystemMessageBanner(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    item: DisplayMessageItem,
    isDirect: Boolean,
    isMine: Boolean,
    currentUserId: String,
    showHeader: Boolean,
    showAvatarAndTime: Boolean,
    outgoingBubbleColor: Color,
    outgoingOnBubbleColor: Color,
    playingId: String?,
    playProgress: Float,
    translatedText: String? = null,
    isTranslating: Boolean = false,
    canTranslate: Boolean = false,
    onTranslateClick: () -> Unit = {},
    onReplayEffect: () -> Unit = {},
    onLongClick: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenFullscreenImage: (Bitmap) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            if (showAvatarAndTime) {
                AvatarCircle(name = item.senderName, photoUrl = item.senderPhoto, size = 30.dp)
            } else {
                Spacer(Modifier.width(30.dp))
            }
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.Start else Alignment.End,
            modifier = Modifier.widthIn(max = 282.dp)
        ) {
            if (!isMine && showHeader) {
                Text(
                    text = item.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }
            val bubbleShape = RoundedCornerShape(
                topStart = if (isMine && !showHeader) 8.dp else 20.dp,
                topEnd = if (!isMine && !showHeader) 8.dp else 20.dp,
                bottomStart = if (isMine) 6.dp else 20.dp,
                bottomEnd = if (isMine) 20.dp else 6.dp
            )
            Surface(
                shape = bubbleShape,
                color = if (isMine) outgoingBubbleColor else cs.surface,
                modifier = (if (!isMine) Modifier.border(1.dp, cs.outlineVariant, bubbleShape) else Modifier)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLongClick
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = if (item.kind == "image") 4.dp else 0.dp, vertical = if (item.kind == "image") 4.dp else 0.dp)) {
                    if (item.replyToPreview.isNotBlank()) {
                        Box(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
                            QuotedReplyBox(
                                senderName = item.replyToSender.ifBlank { "رسالة" },
                                preview = item.replyToPreview,
                                isMineBubble = isMine
                            )
                        }
                    }
                    when {
                        item.deleted -> Text(
                            text = "تم حذف هذه الرسالة",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = if (isMine) outgoingOnBubbleColor.copy(alpha = 0.72f) else cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
                        )
                        item.kind == "voice" -> VoiceNoteBubbleContent(
                            messageId = item.id,
                            base64 = item.mediaBase64,
                            durationSec = item.mediaDurationSec,
                            isMine = isMine,
                            playingId = playingId,
                            progress = playProgress
                        )
                        item.kind == "image" -> ImageBubbleContent(
                            base64 = item.mediaBase64,
                            caption = item.body,
                            isMine = isMine,
                            onOpenFullscreen = onOpenFullscreenImage
                        )
                        item.kind == "file" -> FileBubbleContent(
                            fileName = item.mediaName.ifBlank { item.body },
                            mime = item.mediaMime,
                            base64 = item.mediaBase64,
                            isMine = isMine
                        )
                        item.kind == "location" -> LocationBubbleContent(
                            latitude = item.latitude,
                            longitude = item.longitude,
                            label = item.locationLabel,
                            isMine = isMine
                        )
                        else -> Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isMine) outgoingOnBubbleColor else cs.onSurface
                            )
                            if (translatedText != null) {
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(
                                    color = if (isMine) outgoingOnBubbleColor.copy(alpha = 0.25f) else cs.outlineVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = translatedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) outgoingOnBubbleColor.copy(alpha = 0.92f) else cs.primary
                                )
                            }
                        }
                    }
                }
            }

            if (canTranslate || isTranslating) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isTranslating, onClick = onTranslateClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isTranslating) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = cs.primary)
                        Text("جاري الترجمة...", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    } else {
                        Icon(Icons.Rounded.Translate, contentDescription = "ترجمة", tint = cs.primary, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (translatedText != null) "إخفاء الترجمة" else "ترجمة للعربية",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!item.deleted && item.effect.isNotBlank()) {
                Surface(
                    onClick = onReplayEffect,
                    shape = RoundedCornerShape(12.dp),
                    color = cs.primaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Celebration, contentDescription = null, tint = cs.primary, modifier = Modifier.size(12.dp))
                        Text(
                            text = "إعادة ${MessageEffects.label(item.effect)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!item.deleted) {
                ReactionPillsRow(
                    reactions = item.reactions,
                    currentUserId = currentUserId,
                    onToggleEmoji = onToggleReaction
                )
            }

            if (showAvatarAndTime || item.edited) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    if (item.edited && !item.deleted) {
                        Text(
                            text = "معدّلة •",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    if (isDirect && isMine && !item.deleted) {
                        MessageStatusTicks(status = item.status)
                    }
                }
            }
        }
    }
}
