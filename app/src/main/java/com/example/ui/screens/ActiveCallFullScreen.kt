package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.calls.CallAudioState
import com.example.calls.ZegoCallEngine
import com.example.data.ArabicTimeFormatter
import com.example.data.CallSignal
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOnline
import kotlinx.coroutines.delay

// Exact atmospheric call tones matched to the user's reference screenshot
private val CallBackdropWarmGray = Color(0xFF7D7472)
private val CallBackdropWarmBottom = Color(0xFF8E8382)
private val CallControlDarkBg = Color(0xFF2E2C2C).copy(alpha = 0.80f)
private val CallControlActiveBg = Color.White
private val CallControlInactiveIcon = Color(0xFF8E8C8D)
private val CallControlDarkIcon = Color(0xFF1A1A1A)
private val CallEndBrightRed = Color(0xFFFF3B30)

@Composable
fun ActiveCallFullScreen(
    call: CallSignal,
    currentUserId: String,
    peerPhotoUrl: String,
    availablePeers: List<PublicProfile> = emptyList(),
    callAudioState: CallAudioState,
    callAudioDetail: String,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    isVideoEnabled: Boolean = false,
    remoteVideoActive: Boolean = false,
    remoteStreamId: String? = null,
    onMinimize: () -> Unit,
    onAddParticipant: (PublicProfile) -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onVideoTap: () -> Unit,
    onSwitchCamera: () -> Unit = {},
    onReconnectAudio: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onEndCall: () -> Unit,
    isScreenSharing: Boolean = false,
    onToggleScreenShare: (() -> Unit)? = null,
    onDeclineWithMessage: ((String) -> Unit)? = null
) {
    BackHandler(onBack = onMinimize)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isIncoming = call.calleeId == currentUserId
    val peerId = if (isIncoming) call.callerId else call.calleeId
    val peerName = if (isIncoming) call.callerName else call.calleeName

    // Proximity sensor screen-off during earpiece audio calls
    DisposableEffect(isSpeakerOn, isVideoEnabled, call.status) {
        val useProximity = call.status == "answered" && !isSpeakerOn && !isVideoEnabled
        if (!useProximity) return@DisposableEffect onDispose {}
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val proximitySensor = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "majlis:call_proximity")
        }.getOrNull()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val near = event.values.firstOrNull()?.let { it < (proximitySensor?.maximumRange ?: 5f) } == true
                runCatching {
                    if (near && wakeLock?.isHeld == false) wakeLock.acquire(30 * 60_000L)
                    else if (!near && wakeLock?.isHeld == true) wakeLock.release()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (proximitySensor != null) {
            sm.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose {
            runCatching { sm?.unregisterListener(listener) }
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
        }
    }

    var showAddParticipantDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showActivitiesDialog by remember { mutableStateOf(false) }

    val inviteCandidates = remember(availablePeers, currentUserId, peerId) {
        availablePeers.filter { it.userId != currentUserId && it.userId != peerId }
    }

    var elapsedSec by remember(call.id, call.status) { mutableLongStateOf(0L) }
    LaunchedEffect(call.id, call.status) {
        if (call.status == "answered") {
            val baseMillis = call.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - baseMillis) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedSec = 0L
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "callPulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val isRinging = call.status == "ringing"
    val isConnected = call.status == "answered" && callAudioState == CallAudioState.CONNECTED
    val showRemoteVideo = remoteVideoActive && !remoteStreamId.isNullOrBlank()

    val crispTextShadow = Shadow(
        color = Color.Black.copy(alpha = 0.42f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Soft warm gray-taupe atmospheric gradient matching reference screenshot
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xFF6B6564),
                        0.45f to CallBackdropWarmGray,
                        1f to CallBackdropWarmBottom
                    )
                )
        )

        // 2. Heavily blurred peer photo blended softly behind the atmospheric tint
        if (peerPhotoUrl.isNotBlank()) {
            AsyncImage(
                model = peerPhotoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.50f else 0.24f)
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(64.dp)
                        } else {
                            Modifier
                        }
                    )
            )
            // Soft warm tint wash over blurred photo so it stays airy and legible
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xFF4A4544).copy(alpha = 0.48f),
                            0.55f to Color(0xFF7D7472).copy(alpha = 0.36f),
                            1f to Color(0xFF5A5250).copy(alpha = 0.48f)
                        )
                    )
            )
        }

        // 3. Full-screen remote video layer when peer camera is active via ZegoCloud
        if (showRemoteVideo) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { tv -> ZegoCallEngine.bindRemoteVideo(tv) }
                },
                update = { tv -> ZegoCallEngine.bindRemoteVideo(tv) },
                onRelease = { ZegoCallEngine.bindRemoteVideo(null) },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("active_call_remote_video")
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.50f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.60f)
                        )
                    )
            )
        }

        // 4. Foreground Layout: Minimal floating top bar, upper-center peer photo+name, airy space, 5 floating circular buttons
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (RTL): Minimize arrows on right (start), Add person + More dots on left (end)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_call_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloseFullscreen,
                        contentDescription = "تصغير المكالمة",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onToggleScreenShare != null) {
                        IconButton(
                            onClick = onToggleScreenShare,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("active_call_screen_share_button")
                        ) {
                            Icon(
                                imageVector = if (isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                contentDescription = if (isScreenSharing) "إيقاف مشاركة الشاشة" else "مشاركة الشاشة",
                                tint = if (isScreenSharing) Color(0xFF34D399) else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showAddParticipantDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("active_call_add_person_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "إضافة شخص للمكالمة",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("active_call_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "خيارات إضافية",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = Color(0xFF1E1E20)
                        ) {
                            if (isVideoEnabled) {
                                DropdownMenuItem(
                                    text = { Text("تبديل الكاميرا", color = Color.White) },
                                    leadingIcon = { Icon(Icons.Rounded.Cameraswitch, null, tint = Color.White) },
                                    onClick = {
                                        showMoreMenu = false
                                        onSwitchCamera()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("إعادة الاتصال بالصوت", color = Color.White) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = Color.White) },
                                onClick = {
                                    showMoreMenu = false
                                    onReconnectAudio()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("العودة إلى المحادثة", color = Color.White) },
                                leadingIcon = { Icon(Icons.Rounded.CloseFullscreen, null, tint = Color.White) },
                                onClick = {
                                    showMoreMenu = false
                                    onMinimize()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Upper-Center Peer Photo + Bold Name + Status (matching exact vertical placement in screenshot)
            if (!showRemoteVideo) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(144.dp)
                ) {
                    if (isRinging) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .scale(1f + pulseProgress * 0.28f)
                                .alpha((1f - pulseProgress) * 0.35f)
                                .background(Color.White.copy(alpha = 0.22f), CircleShape)
                        )
                    } else if (isConnected && !isMuted) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .scale(1f + pulseProgress * 0.20f)
                                .alpha((1f - pulseProgress) * 0.30f)
                                .border(2.dp, StatusOnline, CircleShape)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232528)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (peerPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = peerPhotoUrl,
                                contentDescription = peerName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = peerName.trim().take(1).ifBlank { "م" },
                                fontSize = 46.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = peerName,
                    style = TextStyle(
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        shadow = crispTextShadow
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = when {
                        isRinging && isIncoming -> "يرن عليك الآن..."
                        isRinging -> "جارٍ الاتصال..."
                        else -> ArabicTimeFormatter.formatDuration(elapsedSec)
                    },
                    style = TextStyle(
                        fontFamily = if (!isRinging) JetBrainsMonoFontFamily else null,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.94f),
                        textAlign = TextAlign.Center,
                        shadow = crispTextShadow
                    )
                )

                if (!isRinging && (callAudioDetail.isNotBlank() || callAudioState.labelArabic.isNotBlank())) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = callAudioDetail.ifBlank { callAudioState.labelArabic },
                        style = TextStyle(
                            fontSize = 13.sp,
                            color = if (isConnected) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.80f),
                            textAlign = TextAlign.Center,
                            shadow = crispTextShadow
                        )
                    )
                }

                if (callAudioState == CallAudioState.NO_MIC_PERMISSION) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CallControlDarkIcon),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("fullscreen_allow_mic_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("السماح بالميكروفون", fontWeight = FontWeight.Bold)
                    }
                } else if (callAudioState == CallAudioState.FAILED) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onReconnectAudio,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("fullscreen_reconnect_audio_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إعادة الاتصال بالصوت", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Open airy vertical space matching reference screenshot
            Spacer(Modifier.weight(1f))

            // Quick Decline with Message presets on incoming ringing call
            if (isIncoming && isRinging && onDeclineWithMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf("أعاود الاتصال لاحقاً", "مشغول حالياً").forEach { preset ->
                        Surface(
                            onClick = { onDeclineWithMessage(preset) },
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = preset,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Row: 5 flat circular buttons directly on screen (NO enclosed dock box)
            // Exact RTL order from RIGHT to LEFT: End Call (red) | Speaker | Activities | Mute | Video
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 18.dp)
                    .testTag("active_call_control_dock"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. End Call (Right-most, bright red #FF3B30)
                CallCircleButton(
                    icon = Icons.Rounded.CallEnd,
                    contentDescription = "إنهاء المكالمة",
                    containerColor = CallEndBrightRed,
                    iconColor = Color.White,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEndCall()
                    },
                    testTag = "fullscreen_end_call_button"
                )

                // 2. Speaker
                CallCircleButton(
                    icon = if (isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (isSpeakerOn) "إيقاف مكبر الصوت" else "تشغيل مكبر الصوت",
                    containerColor = if (isSpeakerOn) CallControlActiveBg else CallControlDarkBg,
                    iconColor = if (isSpeakerOn) CallControlDarkIcon else CallControlInactiveIcon,
                    onClick = onToggleSpeaker,
                    testTag = "fullscreen_speaker_button"
                )

                // 3. Activities / Games & Watch
                CallCircleButton(
                    icon = Icons.Rounded.SportsEsports,
                    contentDescription = "أنشطة المكالمة",
                    containerColor = CallControlDarkBg,
                    iconColor = CallControlInactiveIcon,
                    onClick = { showActivitiesDialog = true },
                    testTag = "fullscreen_activities_button"
                )

                // 4. Mute Microphone
                CallCircleButton(
                    icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (isMuted) "إلغاء كتم الميكروفون" else "كتم الميكروفون",
                    containerColor = if (isMuted) CallControlActiveBg else CallControlDarkBg,
                    iconColor = if (isMuted) CallControlDarkIcon else Color.White,
                    onClick = onToggleMute,
                    testTag = "fullscreen_mute_button"
                )

                // 5. Video Camera (Left-most)
                CallCircleButton(
                    icon = if (isVideoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = if (isVideoEnabled) "إيقاف الكاميرا" else "تشغيل الكاميرا",
                    containerColor = if (isVideoEnabled) CallControlActiveBg else CallControlDarkBg,
                    iconColor = if (isVideoEnabled) CallControlDarkIcon else CallControlInactiveIcon,
                    onClick = onVideoTap,
                    testTag = "fullscreen_video_button"
                )
            }
        }

        // 5. Floating local camera preview PiP when user's video is active
        if (isVideoEnabled) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1E1E1E),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 68.dp, end = 16.dp)
                    .size(width = 104.dp, height = 144.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .testTag("active_call_local_video_pip")
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).also { tv -> ZegoCallEngine.bindLocalPreview(tv) }
                    },
                    update = { tv -> ZegoCallEngine.bindLocalPreview(tv) },
                    onRelease = { ZegoCallEngine.bindLocalPreview(null) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showAddParticipantDialog) {
        SearchAndInviteFriendDialog(
            title = "دعوة صديق للمكالمة",
            currentUserId = currentUserId,
            allProfiles = availablePeers,
            excludedUids = setOf(peerId),
            singleSelectMode = true,
            onDismiss = { showAddParticipantDialog = false },
            onSinglePick = { person ->
                showAddParticipantDialog = false
                onAddParticipant(person)
            }
        )
    }

    if (showActivitiesDialog) {
        AlertDialog(
            onDismissRequest = { showActivitiesDialog = false },
            containerColor = Color(0xFF1E1E20),
            title = {
                Text("أنشطة المكالمة", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "يمكنك العودة إلى المحادثة لمشاهدة الفيديو معاً أو دعوة صديق آخر عبر زر الإضافة بالأعلى.",
                    color = Color(0xFFD1D5DB),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showActivitiesDialog = false
                        onMinimize()
                    }
                ) {
                    Text("فتح المحادثة", color = Color(0xFF0084FF), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivitiesDialog = false }) {
                    Text("إغلاق", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconColor: Color,
    size: Dp = 56.dp,
    onClick: () -> Unit,
    testTag: String
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = iconColor
        ),
        modifier = Modifier
            .size(size)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(26.dp)
        )
    }
}
