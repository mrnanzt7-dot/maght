package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calls.ScreenShareService
import com.example.calls.VoiceAudioEngine
import com.example.data.ActiveVoiceSession
import com.example.data.ArabicTimeFormatter
import com.example.data.PublicProfile
import com.example.data.ScreenShareFrame
import com.example.data.UiState
import com.example.data.VoiceMember
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.MajlisSurfaceHigh
import com.example.ui.theme.SandGoldSecondary
import com.example.ui.theme.StageBottom
import com.example.ui.theme.StageMid
import com.example.ui.theme.StageTop
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun VoiceRoomScreen(
    majlisName: String,
    channelName: String,
    currentUserId: String,
    session: ActiveVoiceSession?,
    membersState: UiState<List<VoiceMember>>,
    allProfiles: List<PublicProfile>,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onScreenSharingChange: (Boolean) -> Unit = {},
    onLeave: () -> Unit,
    onRingInvite: (PublicProfile) -> Unit,
    majlisId: String = "",
    channelId: String = "",
    currentUserDisplayName: String = "",
    memberUids: List<String> = emptyList(),
    screenFramesState: UiState<List<ScreenShareFrame>> = UiState.Success(emptyList())
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var hasMic by remember { mutableStateOf(VoiceAudioEngine.hasMicPermission(context)) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var fullscreenRemoteBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fullscreenBroadcasterName by remember { mutableStateOf("") }
    var selectedBroadcasterId by remember { mutableStateOf<String?>(null) }

    val isScreenSharing by ScreenShareService.isSharing.collectAsStateWithLifecycle()
    val previewFrame by ScreenShareService.previewFrame.collectAsStateWithLifecycle()
    val framesUploaded by ScreenShareService.framesUploaded.collectAsStateWithLifecycle()
    val uploadError by ScreenShareService.uploadError.collectAsStateWithLifecycle()

    LaunchedEffect(isScreenSharing) {
        onScreenSharingChange(isScreenSharing)
    }

    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val resolvedMajlisId = majlisId.ifBlank { session?.majlisId.orEmpty() }
    val resolvedChannelId = channelId.ifBlank { session?.channelId.orEmpty() }
    val resolvedMemberUids = remember(memberUids, session?.memberUids, members, currentUserId) {
        (memberUids + session?.memberUids.orEmpty() + members.map { it.userId } + currentUserId)
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)
    }
    val resolvedDisplayName = currentUserDisplayName
        .ifBlank { members.firstOrNull { it.userId == currentUserId }?.displayName.orEmpty() }
        .ifBlank { "عضو مجلس" }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            ScreenShareService.start(
                context = context,
                resultCode = res.resultCode,
                data = data,
                majlisId = resolvedMajlisId,
                channelId = resolvedChannelId,
                userId = currentUserId,
                displayName = resolvedDisplayName,
                memberUids = resolvedMemberUids
            )
            onScreenSharingChange(true)
        }
    }

    var elapsedSec by remember(session?.joinedAtMillis) { mutableLongStateOf(0L) }
    LaunchedEffect(session?.joinedAtMillis) {
        val joined = session?.joinedAtMillis ?: return@LaunchedEffect
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - joined) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMic = granted }

    // Remote live screen-share frames (exclude our own local stream)
    val allFrames = (screenFramesState as? UiState.Success)?.data.orEmpty()
    val remoteFrames = remember(allFrames, currentUserId) {
        allFrames
            .filter { it.userId.isNotBlank() && it.userId != currentUserId && it.frameBase64.isNotBlank() }
            .sortedByDescending { it.seq }
    }
    val remoteSharingMembers = remember(members, currentUserId) {
        members.filter { it.userId != currentUserId && it.screenSharing }
    }
    val broadcasterList = remember(remoteFrames, remoteSharingMembers) {
        val map = linkedMapOf<String, String>()
        remoteFrames.forEach { map[it.userId] = it.displayName.ifBlank { "مشارك" } }
        remoteSharingMembers.forEach { map.putIfAbsent(it.userId, it.displayName.ifBlank { "مشارك" }) }
        map.entries.map { it.key to it.value }
    }
    val activeBroadcasterId = when {
        selectedBroadcasterId != null && broadcasterList.any { it.first == selectedBroadcasterId } -> selectedBroadcasterId
        else -> broadcasterList.firstOrNull()?.first
    }
    val activeRemoteFrame = remember(remoteFrames, activeBroadcasterId) {
        remoteFrames.firstOrNull { it.userId == activeBroadcasterId }
    }
    val activeBroadcasterName = broadcasterList.firstOrNull { it.first == activeBroadcasterId }?.second.orEmpty()

    var decodedRemoteBitmap by remember(activeBroadcasterId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(activeRemoteFrame?.userId, activeRemoteFrame?.seq) {
        val b64 = activeRemoteFrame?.frameBase64.orEmpty()
        if (b64.isBlank()) {
            decodedRemoteBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
        if (bmp != null) {
            decodedRemoteBitmap = bmp
            if (fullscreenBroadcasterName.isNotBlank() && activeBroadcasterName == fullscreenBroadcasterName) {
                fullscreenRemoteBitmap = bmp
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StageTop, StageMid, StageBottom)))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Simple calm top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("voice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "تصغير الغرفة",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channelName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (session != null) {
                            "$majlisName • ${members.size} بالداخل • ${ArabicTimeFormatter.formatDuration(elapsedSec)}"
                        } else {
                            "$majlisName • ${members.size} بالداخل"
                        },
                        fontFamily = if (session != null) JetBrainsMonoFontFamily else null,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                FilledIconButton(
                    onClick = { showInviteDialog = true },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = SandGoldSecondary,
                        contentColor = Color(0xFF1A1107)
                    ),
                    modifier = Modifier.size(48.dp).testTag("voice_invite_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "رنين ودعوة شخص")
                }
            }

            if (!hasMic) {
                Surface(
                    onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    shape = RoundedCornerShape(18.dp),
                    color = SandGoldSecondary.copy(alpha = 0.24f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                        .border(1.dp, SandGoldSecondary.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .testTag("request_mic_permission_banner")
                ) {
                    Text(
                        text = "اضغط هنا للسماح بالميكروفون وإظهار صوتك بالداخل",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }

            // Prominent live viewer card when another member is sharing their screen
            if (activeBroadcasterId != null) {
                RemoteScreenShareViewerCard(
                    broadcasterName = activeBroadcasterName,
                    bitmap = decodedRemoteBitmap,
                    broadcasters = broadcasterList,
                    selectedId = activeBroadcasterId,
                    onSelectBroadcaster = { selectedBroadcasterId = it },
                    onOpenFullscreen = {
                        decodedRemoteBitmap?.let { bmp ->
                            fullscreenRemoteBitmap = bmp
                            fullscreenBroadcasterName = activeBroadcasterName
                        }
                    }
                )
            }

            // Broadcaster's own compact local preview card
            if (isScreenSharing) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .border(1.dp, StatusOnline.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .testTag("screen_share_preview_card")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (uploadError != null) CoralDestructive else StatusOnline)
                            )
                            Text(
                                text = when {
                                    uploadError != null -> uploadError ?: "تعذر البث"
                                    framesUploaded > 0L -> "أنت تشارك شاشتك مباشرة للجميع"
                                    else -> "جارٍ بدء بث شاشتك للآخرين..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(onClick = {
                                ScreenShareService.stop(context)
                                onScreenSharingChange(false)
                            }) {
                                Text("إيقاف", color = CoralDestructive, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (activeBroadcasterId == null) {
                            previewFrame?.let { frame ->
                                Image(
                                    bitmap = frame.asImageBitmap(),
                                    contentDescription = "معاينة مشاركة الشاشة",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black)
                                )
                            }
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 145.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(members, key = { it.userId }) { member ->
                    val isMe = member.userId == currentUserId
                    val speaking = if (isMe && session != null) session.speaking else member.speaking
                    val level = if (isMe && session != null) session.audioLevel else member.audioLevel.toInt()
                    val muted = if (isMe && session != null) session.muted else member.muted
                    val deafened = if (isMe && session != null) session.deafened else member.deafened
                    val hasRemoteFrame = remoteFrames.any { it.userId == member.userId }
                    val sharing = if (isMe) isScreenSharing || member.screenSharing else (member.screenSharing || hasRemoteFrame)

                    CalmVoiceTile(
                        name = member.displayName + if (isMe) " (أنت)" else "",
                        photoUrl = member.photoUrl,
                        muted = muted,
                        deafened = deafened,
                        speaking = speaking,
                        screenSharing = sharing,
                        audioLevel = level,
                        onClick = if (!isMe && sharing) {
                            { selectedBroadcasterId = member.userId }
                        } else null
                    )
                }
            }

            // Simple rounded floating control dock
            Surface(
                color = Color.Black.copy(alpha = 0.26f),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isMuted = session?.muted == true
                    val isDeafened = session?.deafened == true
                    val speakerOn = session?.speakerOn != false

                    CalmDockButton(
                        icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = if (isMuted) "مكتوم" else "صوتك",
                        isToggled = isMuted,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMute()
                        },
                        tag = "voice_mute_button"
                    )
                    CalmDockButton(
                        icon = if (isDeafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                        label = if (isDeafened) "صامت" else "استماع",
                        isToggled = isDeafened,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDeafen()
                        },
                        tag = "voice_deafen_button"
                    )
                    CalmDockButton(
                        icon = if (speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        label = if (speakerOn) "مكبر" else "سماعة",
                        isToggled = !speakerOn,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSpeaker()
                        },
                        tag = "voice_speaker_button"
                    )
                    CalmDockButton(
                        icon = if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                        label = if (isScreenSharing) "إيقاف" else "الشاشة",
                        isToggled = isScreenSharing,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isScreenSharing) {
                                ScreenShareService.stop(context)
                                onScreenSharingChange(false)
                            } else {
                                val mpm = context.getSystemService(MediaProjectionManager::class.java)
                                if (mpm != null) {
                                    screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                                }
                            }
                        },
                        tag = "voice_screen_share_button"
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                ScreenShareService.stop(context)
                                onLeave()
                            },
                            modifier = Modifier.size(58.dp).testTag("voice_leave_button"),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = CoralDestructive,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = "خروج", modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("خروج", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f))
                    }
                }
            }
        }
    }

    // Full-screen live remote screen share viewer dialog
    fullscreenRemoteBitmap?.let { bmp ->
        Dialog(
            onDismissRequest = {
                fullscreenRemoteBitmap = null
                fullscreenBroadcasterName = ""
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("remote_screen_share_fullscreen")
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "عرض شاشة $fullscreenBroadcasterName بملء الشاشة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(CoralDestructive))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "مباشر • شاشة $fullscreenBroadcasterName",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = {
                            fullscreenRemoteBitmap = null
                            fullscreenBroadcasterName = ""
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق العرض الكامل", tint = Color.White)
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        val candidates = allProfiles.filter { it.userId != currentUserId }
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            containerColor = MajlisSurface,
            title = {
                Text(
                    text = "رنين ودعوة إلى «$channelName»",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (candidates.isEmpty()) {
                    Text(
                        "لا يوجد أعضاء آخرون بعد. شارك رمز الغرفة ليظهر أصدقاؤك وتستطيع الرنين عليهم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidates.take(8).forEach { person ->
                            Surface(
                                onClick = {
                                    onRingInvite(person)
                                    showInviteDialog = false
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MajlisSurfaceHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarCircle(person.displayName, person.photoUrl, size = 38.dp, status = person.status)
                                    Spacer(Modifier.width(10.dp))
                                    Text(person.displayName, color = TextPrimary, modifier = Modifier.weight(1f))
                                    Text("رنين", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("إغلاق", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun RemoteScreenShareViewerCard(
    broadcasterName: String,
    bitmap: Bitmap?,
    broadcasters: List<Pair<String, String>>,
    selectedId: String?,
    onSelectBroadcaster: (String) -> Unit,
    onOpenFullscreen: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Black.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.5.dp, SandGoldSecondary.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
            .testTag("remote_screen_share_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(CoralDestructive))
                Text(
                    text = "بث مباشر • شاشة $broadcasterName",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (bitmap != null) {
                    IconButton(
                        onClick = onOpenFullscreen,
                        modifier = Modifier.size(48.dp).testTag("remote_screen_share_expand_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "تكبير الشاشة المشاركة",
                            tint = Color.White
                        )
                    }
                }
            }

            if (broadcasters.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(broadcasters, key = { it.first }) { (uid, name) ->
                        val active = uid == selectedId
                        Surface(
                            onClick = { onSelectBroadcaster(uid) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (active) SandGoldSecondary else Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color(0xFF1A1107) else Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0A0A))
                    .clickable(enabled = bitmap != null, onClick = onOpenFullscreen),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "بث شاشة $broadcasterName",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SandGoldSecondary,
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "جارٍ استقبال شاشة $broadcasterName...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalmVoiceTile(
    name: String,
    photoUrl: String,
    muted: Boolean,
    deafened: Boolean,
    speaking: Boolean,
    screenSharing: Boolean,
    audioLevel: Int,
    onClick: (() -> Unit)? = null
) {
    val ringScale by animateFloatAsState(
        targetValue = if (speaking) 1f + (audioLevel.coerceIn(0, 100) / 360f) else 1f,
        label = "speakerScale"
    )
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = if (speaking) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.07f),
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(
                width = if (speaking || screenSharing) 2.dp else 1.dp,
                color = when {
                    screenSharing -> SandGoldSecondary
                    speaking -> Color(0xFF9BE4B8)
                    else -> Color.White.copy(alpha = 0.12f)
                },
                shape = RoundedCornerShape(26.dp)
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (speaking) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(StatusOnline.copy(alpha = 0.35f))
                    )
                }
                AvatarCircle(name = name, photoUrl = photoUrl, size = 72.dp, speaking = speaking)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    screenSharing -> {
                        Icon(Icons.Rounded.ScreenShare, contentDescription = "يشارك شاشته", tint = SandGoldSecondary, modifier = Modifier.size(15.dp))
                        Text("يشارك شاشته", style = MaterialTheme.typography.labelSmall, color = SandGoldSecondary, fontWeight = FontWeight.Bold)
                    }
                    deafened -> {
                        Icon(Icons.Rounded.HeadsetOff, contentDescription = "صامت", tint = Color(0xFFFFB2B2), modifier = Modifier.size(16.dp))
                        Text("صامت", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB2B2))
                    }
                    muted -> {
                        Icon(Icons.Rounded.MicOff, contentDescription = "مكتوم", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
                        Text("مكتوم", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                    }
                    speaking -> {
                        Text("يتحدث الآن", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9BE4B8), fontWeight = FontWeight.Bold)
                    }
                    else -> {
                        Text("جاهز", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalmDockButton(
    icon: ImageVector,
    label: String,
    isToggled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(58.dp).testTag(tag),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (isToggled) Color(0xFFFAF8F4) else Color.White.copy(alpha = 0.14f),
                contentColor = if (isToggled) StageTop else Color.White
            )
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}
