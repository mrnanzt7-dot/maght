package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.calls.CallAudioState
import com.example.data.ArabicTimeFormatter
import com.example.data.CallSignal
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StageBottom
import com.example.ui.theme.StageMid
import com.example.ui.theme.StageTop
import com.example.ui.theme.StatusOnline
import kotlinx.coroutines.delay

@Composable
fun ActiveCallFullScreen(
    call: CallSignal,
    currentUserId: String,
    peerPhotoUrl: String,
    callAudioState: CallAudioState,
    callAudioDetail: String,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    onMinimize: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onVideoTap: () -> Unit,
    onReconnectAudio: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onEndCall: () -> Unit
) {
    BackHandler(onBack = onMinimize)
    val haptics = LocalHapticFeedback.current
    val isIncoming = call.calleeId == currentUserId
    val peerName = if (isIncoming) call.callerName else call.calleeName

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

    val pulseTransition = rememberInfiniteTransition(label = "activeCallPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.42f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulseScale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulseAlpha"
    )
    val shouldPulse = call.status == "ringing" || (callAudioState == CallAudioState.CONNECTED && !isMuted)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StageTop, StageMid, StageBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: minimize back to app without ending call
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.size(48.dp).testTag("active_call_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "تصغير شاشة المكالمة",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = if (call.status == "ringing") "جاري الاتصال • مجلس" else "مكالمة صوتية • مجلس",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(48.dp))
            }

            // Center peer avatar, name, timer & audio state
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                    if (shouldPulse) {
                        Box(
                            modifier = Modifier
                                .size(132.dp)
                                .scale(pulseScale)
                                .alpha(pulseAlpha)
                                .border(2.5.dp, if (call.status == "answered") StatusOnline else Color.White, CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E2D3D))
                            .border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (peerPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = peerPhotoUrl,
                                contentDescription = peerName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = peerName.trim().take(1).ifBlank { "م" },
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        call.status == "ringing" && isIncoming -> "يرن عليك الآن..."
                        call.status == "ringing" -> "جاري الرنين..."
                        else -> ArabicTimeFormatter.formatDuration(elapsedSec)
                    },
                    fontFamily = if (call.status == "answered") JetBrainsMonoFontFamily else null,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (callAudioState == CallAudioState.CONNECTED) StatusOnline else Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold
                )
                if (call.status == "answered" && callAudioState.labelArabic.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (callAudioDetail.isNotBlank()) "${callAudioState.labelArabic}\n$callAudioDetail" else callAudioState.labelArabic,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }

                if (callAudioState == CallAudioState.NO_MIC_PERMISSION) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = StageTop),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("السماح بالميكروفون الآن", fontWeight = FontWeight.Bold)
                    }
                } else if (callAudioState == CallAudioState.FAILED || callAudioState == CallAudioState.RECONNECTING) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onReconnectAudio,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(48.dp).testTag("fullscreen_reconnect_audio_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إعادة ربط الصوت", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Bottom Messenger-style controls: Speaker, Mute, Video + End Call
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlPill(
                            icon = if (isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = if (isSpeakerOn) "السماعة" else "الأذن",
                            active = isSpeakerOn,
                            onClick = onToggleSpeaker,
                            testTag = "fullscreen_speaker_button"
                        )
                        CallControlPill(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMuted) "مكتوم" else "المايك",
                            active = isMuted,
                            activeColor = CoralDestructive,
                            onClick = onToggleMute,
                            testTag = "fullscreen_mute_button"
                        )
                        CallControlPill(
                            icon = Icons.Rounded.Videocam,
                            label = "الكاميرا",
                            active = false,
                            onClick = onVideoTap,
                            testTag = "fullscreen_video_button"
                        )
                    }
                }

                FilledIconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEndCall()
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = CoralDestructive,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(72.dp).testTag("fullscreen_end_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "إنهاء المكالمة",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = Color.White,
    onClick: () -> Unit,
    testTag: String
) {
    val containerColor = if (active) activeColor else Color.White.copy(alpha = 0.14f)
    val iconColor = if (active && activeColor == Color.White) StageTop else Color.White
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = containerColor,
                contentColor = iconColor
            ),
            modifier = Modifier.size(58.dp).testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
            fontWeight = FontWeight.Medium
        )
    }
}
