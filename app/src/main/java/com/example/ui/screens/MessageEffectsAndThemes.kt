package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatThemePreset
import com.example.data.MessageEffects
import com.example.ui.theme.CoralDestructive
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class EffectParticle(
    val xFraction: Float,
    val startYFraction: Float,
    val speed: Float,
    val sizeDp: Float,
    val swayAmp: Float,
    val swayPhase: Float,
    val color: Color,
    val rotationSpeed: Float
)

/**
 * Full-screen non-blocking animated particle overlay for confetti, hearts, and balloons.
 */
@Composable
fun MessageEffectOverlay(
    effect: String,
    triggerId: Long,
    onFinished: () -> Unit
) {
    if (effect.isBlank() || triggerId == 0L) return

    val progress = remember(triggerId, effect) { Animatable(0f) }
    val particles = remember(triggerId, effect) {
        val rng = Random(triggerId)
        val palette = when (effect) {
            MessageEffects.HEARTS -> listOf(
                Color(0xFFFF4D6D), Color(0xFFFF758F), Color(0xFFFF8FA3), Color(0xFFC9184A)
            )
            MessageEffects.BALLOONS -> listOf(
                Color(0xFF4CC9F0), Color(0xFFF72585), Color(0xFFFFBE0B), Color(0xFF5AD1B0), Color(0xFF9B5DE5)
            )
            else -> listOf(
                Color(0xFFFFBE0B), Color(0xFFFB5607), Color(0xFFFF006E), Color(0xFF5AD1B0), Color(0xFF3A86FF), Color(0xFFFFFFFF)
            )
        }
        val count = if (effect == MessageEffects.CONFETTI) 58 else 24
        List(count) {
            EffectParticle(
                xFraction = rng.nextFloat(),
                startYFraction = if (effect == MessageEffects.CONFETTI) -rng.nextFloat() * 0.35f else 1.05f + rng.nextFloat() * 0.35f,
                speed = 0.85f + rng.nextFloat() * 0.75f,
                sizeDp = when (effect) {
                    MessageEffects.BALLOONS -> 20f + rng.nextFloat() * 14f
                    MessageEffects.HEARTS -> 16f + rng.nextFloat() * 12f
                    else -> 7f + rng.nextFloat() * 7f
                },
                swayAmp = 0.025f + rng.nextFloat() * 0.045f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                color = palette[rng.nextInt(palette.size)],
                rotationSpeed = (rng.nextFloat() - 0.5f) * 540f
            )
        }
    }

    LaunchedEffect(triggerId, effect) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 2800, easing = LinearEasing))
        onFinished()
    }

    val p = progress.value
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val fadeOut = (1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f))
        particles.forEach { pt ->
            val travel = p * pt.speed * 1.45f
            val x = (pt.xFraction + sin((p * 6f + pt.swayPhase).toDouble()).toFloat() * pt.swayAmp) * w
            val y = if (effect == MessageEffects.CONFETTI) {
                (pt.startYFraction + travel) * h
            } else {
                (pt.startYFraction - travel) * h
            }
            val r = pt.sizeDp * density
            val alpha = fadeOut.coerceIn(0f, 1f)
            when (effect) {
                MessageEffects.HEARTS -> {
                    val heart = Path().apply {
                        moveTo(x, y + r * 0.35f)
                        cubicTo(x - r * 0.65f, y - r * 0.1f, x - r * 0.55f, y - r * 0.75f, x, y - r * 0.3f)
                        cubicTo(x + r * 0.55f, y - r * 0.75f, x + r * 0.65f, y - r * 0.1f, x, y + r * 0.35f)
                        close()
                    }
                    drawPath(heart, color = pt.color.copy(alpha = alpha * 0.92f))
                }
                MessageEffects.BALLOONS -> {
                    // String
                    drawLine(
                        color = Color.White.copy(alpha = alpha * 0.55f),
                        start = Offset(x, y + r * 0.65f),
                        end = Offset(x + sin((p * 5f + pt.swayPhase).toDouble()).toFloat() * r * 0.25f, y + r * 1.55f),
                        strokeWidth = 1.5f * density
                    )
                    // Balloon oval
                    drawOval(
                        color = pt.color.copy(alpha = alpha * 0.9f),
                        topLeft = Offset(x - r * 0.48f, y - r * 0.62f),
                        size = Size(r * 0.96f, r * 1.24f)
                    )
                    // Specular highlight
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.42f),
                        radius = r * 0.13f,
                        center = Offset(x - r * 0.18f, y - r * 0.25f)
                    )
                }
                else -> {
                    rotate(degrees = pt.rotationSpeed * p, pivot = Offset(x, y)) {
                        drawRect(
                            color = pt.color.copy(alpha = alpha),
                            topLeft = Offset(x - r * 0.5f, y - r * 0.26f),
                            size = Size(r, r * 0.52f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EffectPickerDialog(
    selectedEffect: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text("تأثير بصري للرسالة", color = cs.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MessageEffects.options.forEach { (key, label) ->
                    val selected = selectedEffect == key
                    val icon = when (key) {
                        MessageEffects.CONFETTI -> Icons.Rounded.Celebration
                        MessageEffects.HEARTS -> Icons.Rounded.Favorite
                        MessageEffects.BALLOONS -> Icons.Rounded.AutoAwesome
                        else -> Icons.Rounded.SentimentSatisfied
                    }
                    Surface(
                        onClick = { onSelect(key) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = if (selected) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(label, color = if (selected) cs.primary else cs.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = cs.primary) }
        }
    )
}

@Composable
fun ChatThemeDialog(
    currentKey: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text("ثيم وخلفية المحادثة", color = cs.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("يُحفظ هذا الثيم لهذه المحادثة فقط.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                val rows = ChatThemePreset.entries.chunked(3)
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { preset ->
                            val selected = currentKey == preset.key
                            val swatch = if (preset == ChatThemePreset.DEFAULT) cs.primary else Color(preset.bubbleHex)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelect(preset.key) }
                                    .padding(vertical = 8.dp)
                                    .testTag("chat_theme_${preset.key}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(if (selected) 3.dp else 1.dp, if (selected) cs.onSurface else cs.outlineVariant, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(preset.label, style = MaterialTheme.typography.labelSmall, color = cs.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("تم", color = cs.primary) }
        }
    )
}

@Composable
fun NicknameDialog(
    peerName: String,
    currentNickname: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var draft by remember(currentNickname) { mutableStateOf(currentNickname) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("لقب $peerName", color = cs.onSurface, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("يظهر هذا اللقب داخل المحادثة لديك فقط (مثلاً: أبو الشباب).", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 40) draft = it },
                    placeholder = { Text(peerName) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("nickname_input")
                )
            }
        },
        dismissButton = {
            if (currentNickname.isNotBlank()) {
                TextButton(onClick = { onSave("") }) { Text("استعادة الاسم", color = CoralDestructive) }
            } else {
                TextButton(onClick = onDismiss) { Text("إلغاء", color = cs.onSurfaceVariant) }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text("حفظ اللقب", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun OcrResultDialog(
    isLoading: Boolean,
    text: String,
    error: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("النص المستخرج من الصورة (OCR)", color = cs.onSurface, fontWeight = FontWeight.Bold) },
        text = {
            when {
                isLoading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = cs.primary)
                    Text("جاري قراءة النص داخل الصورة...", color = cs.onSurfaceVariant)
                }
                error != null -> Text(error, color = CoralDestructive, style = MaterialTheme.typography.bodyMedium)
                else -> Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.background,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = text.ifBlank { "لا يوجد نص واضح في الصورة." },
                            color = cs.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = cs.onSurfaceVariant) }
        },
        confirmButton = {
            if (!isLoading && error == null && text.isNotBlank()) {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("ocr_text", text))
                        Toast.makeText(context, "تم نسخ النص", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("نسخ النص", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
