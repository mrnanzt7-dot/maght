package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ActiveVoiceSession
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnEmeraldPrimary
import com.example.ui.theme.StageMid
import com.example.ui.theme.StatusDnd
import com.example.ui.theme.StatusInVoice
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun majlisIconVector(key: String): ImageVector = when (key) {
    "lantern" -> Icons.Rounded.Lightbulb
    "mic" -> Icons.Rounded.GraphicEq
    "coffee" -> Icons.Rounded.Coffee
    "game" -> Icons.Rounded.SportsEsports
    "star" -> Icons.Rounded.Star
    "dome" -> Icons.Rounded.Mosque
    else -> Icons.Rounded.AutoAwesome
}

fun statusColor(status: String): Color = when (status) {
    "online" -> StatusOnline
    "in_voice" -> StatusInVoice
    "dnd" -> StatusDnd
    else -> StatusOffline
}

// Rich muted dark earth tones for initials avatars on sleek black canvas
private val avatarTones = listOf(
    Color(0xFF5AD1B0) to Color(0xFF142E28),
    Color(0xFFF0A965) to Color(0xFF2D2014),
    Color(0xFF7BC4D4) to Color(0xFF162A2F),
    Color(0xFFD7B596) to Color(0xFF2B221B),
    Color(0xFF8FD18E) to Color(0xFF192B1B)
)

@Composable
fun AvatarCircle(
    name: String,
    photoUrl: String,
    size: Dp = 48.dp,
    status: String? = null,
    speaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringColor by animateColorAsState(
        targetValue = if (speaking) StatusOnline else Color.Transparent,
        label = "speakingRing"
    )
    val (fg, bg) = remember(name) {
        avatarTones[kotlin.math.abs(name.hashCode()) % avatarTones.size]
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg)
                .border(
                    width = if (speaking) 2.5.dp else 0.dp,
                    color = ringColor,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape)
                )
            } else {
                Text(
                    text = name.trim().take(1).ifBlank { "م" },
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (status != null && status != "offline") {
            val dotSize = if (size >= 52.dp) 16.dp else 12.dp
            val ringPad = if (size >= 52.dp) 2.5.dp else 2.dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(ringPad)
                    .clip(CircleShape)
                    .background(statusColor(status))
            )
        }
    }
}

@Composable
fun VoiceMiniBar(
    session: ActiveVoiceSession,
    onOpenRoom: () -> Unit,
    onToggleMute: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "voiceBarPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseScale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenRoom)
            .testTag("voice_mini_bar"),
        color = StageMid,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .scale(if (session.speaking) pulseScale else 1f)
                    .clip(CircleShape)
                    .background(StatusOnline.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "متصل بالصوت",
                    tint = Color(0xFF9BE4B8),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.channelName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (session.muted) "مكتوم • اضغط للعودة" else "متصل بالصوت • ${session.majlisName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("mini_bar_mute_button")
            ) {
                Icon(
                    imageVector = if (session.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (session.muted) "إلغاء الكتم" else "كتم الميكروفون",
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onLeave,
                modifier = Modifier.testTag("mini_bar_leave_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = "مغادرة الغرفة الصوتية",
                    tint = Color(0xFFFFB2B2)
                )
            }
        }
    }
}

@Composable
fun CreateMajlisDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, iconKey: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("dome") }
    val icons = listOf(
        "dome" to "مجلس",
        "mic" to "صوت",
        "coffee" to "ديوان",
        "game" to "ألعاب",
        "lantern" to "فانوس",
        "star" to "خاص"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("إنشاء غرفة جديدة", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("اسم المجموعة أو المجلس") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("create_majlis_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 240) description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الرمز", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    icons.take(3).forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Text(label, maxLines = 1) },
                            leadingIcon = { Icon(majlisIconVector(key), null, Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    icons.drop(3).forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Text(label, maxLines = 1) },
                            leadingIcon = { Icon(majlisIconVector(key), null, Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description, iconKey) },
                enabled = name.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("confirm_create_majlis_button")
            ) {
                Text("إنشاء")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

@Composable
fun JoinMajlisDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (code: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("الانضمام برمز الدعوة", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "أدخل رمز الدعوة المكوّن من 8 أحرف للانضمام فوراً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 16) code = it.uppercase() },
                    label = { Text("رمز الدعوة") },
                    placeholder = { Text("مثال: ABCD2345") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4 && !isBusy,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("confirm_join_majlis_button")
            ) {
                Text("انضمام")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

@Composable
fun CreateChannelDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, kind: String, topic: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("voice") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("غرفة صوتية أو نصية جديدة", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = kind == "text",
                        onClick = { kind = "text" },
                        label = { Text("نصية") },
                        modifier = Modifier.weight(1f).testTag("channel_kind_text_chip")
                    )
                    FilterChip(
                        selected = kind == "voice",
                        onClick = { kind = "voice" },
                        label = { Text("صوتية") },
                        modifier = Modifier.weight(1f).testTag("channel_kind_voice_chip")
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it },
                    label = { Text(if (kind == "voice") "اسم الغرفة الصوتية" else "اسم المحادثة") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("create_channel_name_input")
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { if (it.length <= 160) topic = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, kind, topic) },
                enabled = name.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("confirm_create_channel_button")
            ) {
                Text("إنشاء")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}
