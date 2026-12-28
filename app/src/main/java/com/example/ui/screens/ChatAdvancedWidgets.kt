package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PlayingVoiceMeta
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

// --- 1) Persistent Top Mini Audio Player Bar ---

@Composable
fun MiniAudioPlayerBar(
    meta: PlayingVoiceMeta,
    isPaused: Boolean,
    progress: Float,
    speed: Float,
    onTogglePause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = Color(0xFF141824),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mini_audio_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onTogglePause, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "استئناف" else "إيقاف مؤقت",
                        tint = ChatTopIconBlue
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.senderName.ifBlank { "رسالة صوتية" },
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPaused) "متوقف مؤقتاً" else "جارٍ التشغيل...",
                        color = ChatMutedText,
                        fontSize = 10.5.sp
                    )
                }
                Surface(
                    onClick = onCycleSpeed,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF25324D)
                ) {
                    Text(
                        text = formatSpeedLabel(speed),
                        color = Color(0xFF7CC0FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق المشغل", tint = ChatMutedText, modifier = Modifier.size(18.dp))
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = ChatTopIconBlue,
                trackColor = Color(0xFF242A3A),
                modifier = Modifier.fillMaxWidth().height(2.5.dp)
            )
        }
    }
}

fun formatSpeedLabel(speed: Float): String = when {
    speed >= 1.9f -> "2x"
    speed >= 1.4f -> "1.5x"
    else -> "1x"
}

// --- 2) Pre-Send Image Editor (HD toggle, View Once ①, Blur Brush) ---

@Composable
fun ImageSendEditorDialog(
    initialBitmap: Bitmap,
    onSend: (edited: Bitmap, caption: String, hd: Boolean, viewOnce: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var workingBitmap by remember { mutableStateOf(initialBitmap.copy(Bitmap.Config.ARGB_8888, true)) }
    var caption by remember { mutableStateOf("") }
    var hdEnabled by remember { mutableStateOf(false) }
    var viewOnce by remember { mutableStateOf(false) }
    var blurMode by remember { mutableStateOf(false) }
    var strokeVersion by remember { mutableIntStateOf(0) }
    var imageSize by remember { mutableStateOf(IntSize(1, 1)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إلغاء", tint = Color.White)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Blur Brush toggle
                    Surface(
                        onClick = { blurMode = !blurMode },
                        shape = RoundedCornerShape(14.dp),
                        color = if (blurMode) Color(0xFFA033FF) else Color(0xFF23232A)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.BlurOn, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("تمويه", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    // Reset edits
                    IconButton(
                        onClick = {
                            workingBitmap = initialBitmap.copy(Bitmap.Config.ARGB_8888, true)
                            strokeVersion++
                        },
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF23232A))
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = "إعادة", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    // HD toggle
                    Surface(
                        onClick = { hdEnabled = !hdEnabled },
                        shape = RoundedCornerShape(14.dp),
                        color = if (hdEnabled) ChatTopIconBlue else Color(0xFF23232A),
                        modifier = Modifier.testTag("editor_hd_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Hd, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("HD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    // View Once ① toggle
                    Surface(
                        onClick = { viewOnce = !viewOnce },
                        shape = RoundedCornerShape(14.dp),
                        color = if (viewOnce) Color(0xFF10B981) else Color(0xFF23232A),
                        modifier = Modifier.testTag("editor_view_once_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.LooksOne, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("مرة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (blurMode) {
                Text(
                    "اسحب بإصبعك فوق الوجوه أو الأرقام لتمويهها قبل الإرسال",
                    color = Color(0xFFD8B4FE),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                // Depend on strokeVersion so bitmap redraws cleanly after mosaic paint
                val displayBmp = remember(workingBitmap, strokeVersion) { workingBitmap }
                Image(
                    bitmap = displayBmp.asImageBitmap(),
                    contentDescription = "معاينة الصورة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { imageSize = it }
                        .pointerInput(blurMode, workingBitmap) {
                            if (!blurMode) return@pointerInput
                            detectDragGestures { change, _ ->
                                change.consume()
                                applyPixelateSpot(
                                    bmp = workingBitmap,
                                    pos = change.position,
                                    viewSize = imageSize
                                )
                                strokeVersion++
                            }
                        }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 200) caption = it },
                    placeholder = { Text("أضف تعليقاً...", color = ChatMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF1F1F26),
                        unfocusedContainerColor = Color(0xFF1F1F26),
                        focusedBorderColor = ChatTopIconBlue,
                        unfocusedBorderColor = Color(0xFF33333E)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { onSend(workingBitmap, caption.trim(), hdEnabled, viewOnce) },
                    shape = CircleShape,
                    color = ChatTopIconBlue,
                    modifier = Modifier.size(50.dp).testTag("editor_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال الصورة", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun applyPixelateSpot(bmp: Bitmap, pos: Offset, viewSize: IntSize) {
    if (viewSize.width <= 0 || viewSize.height <= 0) return
    val scale = minOf(
        viewSize.width.toFloat() / bmp.width.toFloat(),
        viewSize.height.toFloat() / bmp.height.toFloat()
    )
    val drawnW = bmp.width * scale
    val drawnH = bmp.height * scale
    val offX = (viewSize.width - drawnW) / 2f
    val offY = (viewSize.height - drawnH) / 2f
    val bx = ((pos.x - offX) / scale).toInt()
    val by = ((pos.y - offY) / scale).toInt()
    val radius = (minOf(bmp.width, bmp.height) * 0.06f).toInt().coerceIn(14, 48)
    val cell = (radius / 3).coerceAtLeast(8)
    val canvas = AndroidCanvas(bmp)
    val paint = Paint()

    for (y in (by - radius) until (by + radius) step cell) {
        for (x in (bx - radius) until (bx + radius) step cell) {
            if (x in 0 until bmp.width && y in 0 until bmp.height) {
                paint.color = bmp.getPixel(x, y)
                canvas.drawRect(Rect(x, y, (x + cell).coerceAtMost(bmp.width), (y + cell).coerceAtMost(bmp.height)), paint)
            }
        }
    }
}

// --- 3) Countdown Card ---

@Immutable
data class CountdownPayload(val title: String, val targetMillis: Long) {
    fun encode(): String = JSONObject().put("t", title.take(80)).put("ts", targetMillis).toString()

    companion object {
        fun decode(raw: String): CountdownPayload? = runCatching {
            val o = JSONObject(raw)
            val t = o.optString("t", "").trim()
            val ts = o.optLong("ts", 0L)
            if (t.isBlank() || ts <= 0L) null else CountdownPayload(t, ts)
        }.getOrNull()
    }
}

@Composable
fun CountdownBubbleCard(payload: CountdownPayload) {
    var remainingSec by remember(payload.targetMillis) {
        mutableLongStateOf(((payload.targetMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(payload.targetMillis) {
        while (remainingSec > 0L) {
            delay(1000L)
            remainingSec = ((payload.targetMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        }
    }
    val d = remainingSec / 86_400L
    val h = (remainingSec % 86_400L) / 3600L
    val m = (remainingSec % 3600L) / 60L
    val s = remainingSec % 60L

    Column(
        modifier = Modifier
            .widthIn(min = 215.dp, max = 265.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A2238))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Timer, null, tint = ChatTopIconBlue, modifier = Modifier.size(18.dp))
            Text(payload.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (remainingSec <= 0L) {
            Text("🎉 حان الموعد الآن!", color = Color(0xFF34D399), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (d > 0L) TimeBox("$d", "ي")
                TimeBox("%02d".format(h), "س")
                TimeBox("%02d".format(m), "د")
                TimeBox("%02d".format(s), "ث")
            }
        }
    }
}

@Composable
private fun TimeBox(value: String, unit: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0F1526))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(value, color = Color.White, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(unit, color = ChatMutedText, fontSize = 10.sp)
    }
}

@Composable
fun CountdownComposerDialog(onDismiss: () -> Unit, onCreate: (CountdownPayload) -> Unit) {
    var title by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("60") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C22),
        title = { Text("بطاقة عد تنازلي", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("عنوان الموعد") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("15" to "15 د", "60" to "ساعة", "180" to "3 س", "1440" to "يوم").forEach { (m, label) ->
                        Surface(
                            onClick = { minutes = m },
                            shape = RoundedCornerShape(12.dp),
                            color = if (minutes == m) ChatTopIconBlue else Color(0xFF2B2B34)
                        ) {
                            Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) } },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutes.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                    onCreate(CountdownPayload(title.ifBlank { "موعد قريب" }, System.currentTimeMillis() + mins * 60_000L))
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
            ) { Text("إرسال", fontWeight = FontWeight.Bold) }
        }
    )
}

// --- 4) Time Slot Picker ---

@Composable
fun TimeSlotComposerDialog(onDismiss: () -> Unit, onCreatePoll: (PollPayload) -> Unit) {
    var topic by remember { mutableStateOf("أفضل وقت للقاء؟") }
    var s1 by remember { mutableStateOf("اليوم 8:00 م") }
    var s2 by remember { mutableStateOf("اليوم 10:00 م") }
    var s3 by remember { mutableStateOf("غداً 6:00 م") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C22),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Schedule, null, tint = ChatTopIconBlue)
                Text("اقتراح موعد", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("الموضوع") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                OutlinedTextField(value = s1, onValueChange = { s1 = it }, label = { Text("الخيار 1") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                OutlinedTextField(value = s2, onValueChange = { s2 = it }, label = { Text("الخيار 2") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                OutlinedTextField(value = s3, onValueChange = { s3 = it }, label = { Text("الخيار 3") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) } },
        confirmButton = {
            Button(
                onClick = {
                    val opts = listOf(s1, s2, s3).map { it.trim() }.filter { it.isNotBlank() }
                    if (opts.size >= 2) onCreatePoll(PollPayload("🕒 ${topic.trim().ifBlank { "اختر الموعد" }}", opts))
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
            ) { Text("إرسال", fontWeight = FontWeight.Bold) }
        }
    )
}

// --- 5) Live Firestore-Synced Mini-Games (Tic-Tac-Toe & RPS) ---

@Immutable
data class MiniGamePayload(
    val type: String, // "ttt" | "rps"
    val cells: List<String> = List(9) { "" },
    val turn: String = "X",
    val p1: String = "",
    val p2: String = "",
    val rpsP1: String = "",
    val rpsP2: String = ""
) {
    fun encode(): String {
        val arr = JSONArray()
        cells.forEach { arr.put(it) }
        return JSONObject()
            .put("g", type)
            .put("c", arr)
            .put("t", turn)
            .put("p1", p1)
            .put("p2", p2)
            .put("r1", rpsP1)
            .put("r2", rpsP2)
            .toString()
    }

    fun tttWinner(): String {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for (l in lines) {
            val a = cells.getOrNull(l[0]).orEmpty()
            if (a.isNotBlank() && a == cells.getOrNull(l[1]) && a == cells.getOrNull(l[2])) return a
        }
        return if (cells.all { it.isNotBlank() }) "DRAW" else ""
    }

    companion object {
        fun decode(raw: String): MiniGamePayload? = runCatching {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("c")
            val cells = if (arr != null && arr.length() == 9) List(9) { arr.optString(it, "") } else List(9) { "" }
            MiniGamePayload(
                type = o.optString("g", "ttt"),
                cells = cells,
                turn = o.optString("t", "X"),
                p1 = o.optString("p1", ""),
                p2 = o.optString("p2", ""),
                rpsP1 = o.optString("r1", ""),
                rpsP2 = o.optString("r2", "")
            )
        }.getOrNull()
    }
}

@Composable
fun LiveMiniGameBubbleCard(
    game: MiniGamePayload,
    currentUserId: String,
    onUpdateGame: (MiniGamePayload) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1A1D29),
        modifier = Modifier
            .widthIn(min = 220.dp, max = 260.dp)
            .border(1.dp, Color(0xFF344161), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.SportsEsports, null, tint = Color(0xFF7CC0FF), modifier = Modifier.size(18.dp))
                Text(
                    text = if (game.type == "rps") "حجر ورقة مقص" else "إكس - أو (مباشر)",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                )
            }
            if (game.type == "ttt") {
                val winner = game.tttWinner()
                val myMark = when (currentUserId) {
                    game.p1 -> "X"
                    game.p2 -> "O"
                    else -> if (game.p2.isBlank()) "O" else ""
                }
                Text(
                    text = when {
                        winner == "DRAW" -> "🤝 تعادل!"
                        winner.isNotBlank() -> "🏆 الفائز: $winner"
                        else -> "الدور على: ${game.turn}"
                    },
                    color = if (winner.isNotBlank()) Color(0xFF34D399) else ChatMutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (r in 0..2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (c in 0..2) {
                                val idx = r * 3 + c
                                val cell = game.cells[idx]
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF282E42))
                                        .clickable(enabled = winner.isBlank() && cell.isBlank() && myMark == game.turn) {
                                            val nextCells = game.cells.toMutableList().apply { set(idx, myMark) }
                                            onUpdateGame(
                                                game.copy(
                                                    cells = nextCells,
                                                    turn = if (game.turn == "X") "O" else "X",
                                                    p2 = if (game.p2.isBlank() && currentUserId != game.p1) currentUserId else game.p2
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cell,
                                        color = if (cell == "X") ChatTopIconBlue else Color(0xFFF472B6),
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
                if (winner.isNotBlank()) {
                    TextButton(
                        onClick = { onUpdateGame(game.copy(cells = List(9) { "" }, turn = "X")) }
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = ChatTopIconBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إعادة اللعب", color = ChatTopIconBlue, fontSize = 12.sp)
                    }
                }
            } else {
                // Rock-Paper-Scissors
                val bothPlayed = game.rpsP1.isNotBlank() && game.rpsP2.isNotBlank()
                val iAmP1 = currentUserId == game.p1
                val myChoice = if (iAmP1) game.rpsP1 else game.rpsP2
                val outcome = if (bothPlayed) resolveRps(game.rpsP1, game.rpsP2) else ""
                Text(
                    text = when {
                        bothPlayed -> "${game.rpsP1}  ضد  ${game.rpsP2} • $outcome"
                        myChoice.isNotBlank() -> "اخترت $myChoice — بانتظار الخصم"
                        else -> "اختر حركتك:"
                    },
                    color = if (bothPlayed) Color(0xFF34D399) else ChatMutedText,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("✊", "✋", "✌️").forEach { move ->
                        Surface(
                            onClick = {
                                if (!bothPlayed) {
                                    if (iAmP1) onUpdateGame(game.copy(rpsP1 = move))
                                    else onUpdateGame(game.copy(p2 = currentUserId, rpsP2 = move))
                                }
                            },
                            shape = CircleShape,
                            color = if (myChoice == move) ChatTopIconBlue else Color(0xFF282E42),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(move, fontSize = 22.sp) }
                        }
                    }
                }
                if (bothPlayed) {
                    TextButton(onClick = { onUpdateGame(game.copy(rpsP1 = "", rpsP2 = "")) }) {
                        Text("جولة جديدة", color = ChatTopIconBlue, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun resolveRps(a: String, b: String): String = when {
    a == b -> "تعادل"
    (a == "✊" && b == "✌️") || (a == "✋" && b == "✊") || (a == "✌️" && b == "✋") -> "فاز اللاعب 1!"
    else -> "فاز اللاعب 2!"
}

@Composable
fun GamePickerDialog(
    currentUserId: String,
    onDismiss: () -> Unit,
    onStartGame: (MiniGamePayload) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C22),
        title = { Text("اختر لعبة مباشرة", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onStartGame(MiniGamePayload(type = "ttt", p1 = currentUserId)) },
                    colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("❌⭕ إكس - أو (Tic-Tac-Toe)", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { onStartGame(MiniGamePayload(type = "rps", p1 = currentUserId)) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("✊✋✌️ حجر ورقة مقص", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق", color = ChatMutedText) } }
    )
}

// --- 6) Partial Quote Dialog ---

@Composable
fun PartialQuoteDialog(
    originalText: String,
    onQuote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPart by remember(originalText) { mutableStateOf(originalText) }
    val parts = remember(originalText) {
        originalText.split('\n', '،', '.', '!', '؟')
            .map { it.trim() }
            .filter { it.length >= 2 }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C22),
        title = { Text("اقتباس جزء من الرسالة", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parts.size > 1) {
                    Text("اضغط على الجملة المطلوبة أو عدّل النص:", color = ChatMutedText, fontSize = 12.sp)
                    parts.take(5).forEach { line ->
                        Surface(
                            onClick = { selectedPart = line },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedPart == line) ChatTopIconBlue.copy(alpha = 0.25f) else Color(0xFF282832),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(line, color = Color.White, fontSize = 13.sp, maxLines = 2, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = selectedPart,
                    onValueChange = { if (it.length <= 120) selectedPart = it },
                    label = { Text("النص المقتبس") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) } },
        confirmButton = {
            Button(
                onClick = { if (selectedPart.isNotBlank()) onQuote(selectedPart.trim()); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
            ) { Text("اقتباس", fontWeight = FontWeight.Bold) }
        }
    )
}

// --- 7) Group Rules Welcome Dialog ---

@Composable
fun GroupRulesWelcomeDialog(
    groupName: String,
    description: String,
    onAccept: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = Color(0xFF1C1C22),
        title = { Text("مرحباً بك في $groupName", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    description.ifBlank { "قبل المشاركة في المحادثة، يُرجى الالتزام بقواعد المجموعة:" },
                    color = ChatMutedText,
                    fontSize = 13.sp
                )
                Text("• احترام جميع الأعضاء وتجنّب الإساءة.", color = Color.White, fontSize = 13.5.sp)
                Text("• عدم نشر الروابط المزعجة أو البيانات الشخصية.", color = Color.White, fontSize = 13.5.sp)
                Text("• الحفاظ على موضوعية النقاش.", color = Color.White, fontSize = 13.5.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue),
                modifier = Modifier.testTag("accept_group_rules_button")
            ) { Text("أوافق وأبدأ الدردشة", fontWeight = FontWeight.Bold) }
        }
    )
}
