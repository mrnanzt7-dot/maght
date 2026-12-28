package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calls.ReminderReceiver
import com.example.data.MajlisMediaHelper
import com.example.data.PublicProfile
import com.example.data.WhiteboardState
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val ToolSheetBg = Color(0xFF161618)
private val ToolCardBg = Color(0xFF242428)
private val ToolBlue = Color(0xFF0084FF)

@Composable
fun PollComposerDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (PollPayload) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = { Text("إنشاء استطلاع رأي", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 160) question = it },
                    placeholder = { Text("اكتب سؤالك هنا...", color = ChatMutedText) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ToolBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
                )
                options.forEachIndexed { idx, opt ->
                    OutlinedTextField(
                        value = opt,
                        onValueChange = { if (it.length <= 60) options[idx] = it },
                        placeholder = { Text("خيار ${idx + 1}", color = ChatMutedText) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ToolBlue,
                            unfocusedBorderColor = Color(0xFF3A3A3C)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 5) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Rounded.Add, null, tint = ToolBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة خيار", color = ToolBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) }
        },
        confirmButton = {
            val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }
            Button(
                onClick = { onCreatePoll(PollPayload(question.trim(), cleanOpts)) },
                enabled = question.isNotBlank() && cleanOpts.size >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = ToolBlue, contentColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("poll_create_button")
            ) {
                Text("نشر الاستطلاع", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun EventComposerDialog(
    onDismiss: () -> Unit,
    onCreateEvent: (EventPayload) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedOffsetHours by remember { mutableStateOf(2L) }
    val presets = listOf(1L to "بعد ساعة", 2L to "بعد ساعتين", 24L to "غداً", 72L to "بعد 3 أيام")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = { Text("إنشاء حدث أو موعد", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    placeholder = { Text("عنوان الحدث (مثلاً: سهرة لعب)", color = ChatMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ToolBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("event_title_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 80) location = it },
                    placeholder = { Text("المكان أو الرابط (اختياري)", color = ChatMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ToolBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الوقت المقترح", color = ChatMutedText, fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (hrs, label) ->
                        val active = selectedOffsetHours == hrs
                        Surface(
                            onClick = { selectedOffsetHours = hrs },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ToolBlue else ToolCardBg,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val label = presets.firstOrNull { it.first == selectedOffsetHours }?.second ?: "قريباً"
                    val trigger = System.currentTimeMillis() + selectedOffsetHours * 3_600_000L
                    onCreateEvent(EventPayload(title.trim(), label, trigger, location.trim()))
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ToolBlue, contentColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("event_create_button")
            ) {
                Text("إنشاء الحدث", fontWeight = FontWeight.Bold)
            }
        }
    )
}

private data class WhiteboardStroke(
    val colorHex: String,
    val points: List<Pair<Float, Float>>
)

private fun encodeStrokes(strokes: List<WhiteboardStroke>): String {
    val arr = JSONArray()
    strokes.takeLast(60).forEach { st ->
        val pts = JSONArray()
        st.points.take(120).forEach { (x, y) ->
            pts.put(JSONArray().put((x * 1000).toInt()).put((y * 1000).toInt()))
        }
        arr.put(JSONObject().put("c", st.colorHex).put("p", pts))
    }
    return arr.toString()
}

private fun decodeStrokes(raw: String): List<WhiteboardStroke> = runCatching {
    if (raw.isBlank()) return emptyList()
    val arr = JSONArray(raw)
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val color = obj.optString("c", "#0084FF")
            val ptsArr = obj.optJSONArray("p") ?: continue
            val pts = buildList {
                for (j in 0 until ptsArr.length()) {
                    val pair = ptsArr.optJSONArray(j) ?: continue
                    add((pair.optInt(0) / 1000f) to (pair.optInt(1) / 1000f))
                }
            }
            if (pts.isNotEmpty()) add(WhiteboardStroke(color, pts))
        }
    }
}.getOrDefault(emptyList())

@Composable
fun SharedWhiteboardDialog(
    observeBoard: Flow<WhiteboardState?>,
    onSaveBoard: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<WhiteboardStroke>() }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var selectedColor by remember { mutableStateOf("#0084FF") }
    val palette = listOf("#0084FF", "#A033FF", "#22C55E", "#F59E0B", "#EF4444", "#FFFFFF")

    LaunchedEffect(observeBoard) {
        observeBoard.collect { state ->
            val remote = decodeStrokes(state?.strokesJson.orEmpty())
            strokes.clear()
            strokes.addAll(remote)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B0F))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                }
                Text(
                    text = "لوحة الرسم المشترك",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        strokes.clear()
                        onSaveBoard("[]")
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "مسح اللوحة", tint = CoralDestructive)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF15151B))
                    .border(1.dp, Color(0xFF2B2B34), RoundedCornerShape(20.dp))
                    .pointerInput(selectedColor) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                activeStroke = listOf(nx to ny)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                if (activeStroke.size < 120) {
                                    activeStroke = activeStroke + (nx to ny)
                                }
                            },
                            onDragEnd = {
                                if (activeStroke.isNotEmpty()) {
                                    strokes.add(WhiteboardStroke(selectedColor, activeStroke))
                                    activeStroke = emptyList()
                                    onSaveBoard(encodeStrokes(strokes))
                                }
                            },
                            onDragCancel = { activeStroke = emptyList() }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    fun drawStroke(colorHex: String, pts: List<Pair<Float, Float>>) {
                        if (pts.isEmpty()) return
                        val path = Path().apply {
                            moveTo(pts.first().first * size.width, pts.first().second * size.height)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].first * size.width, pts[i].second * size.height)
                            }
                        }
                        val col = runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
                            .getOrDefault(Color(0xFF0084FF))
                        drawPath(
                            path = path,
                            color = col,
                            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    strokes.forEach { drawStroke(it.colorHex, it.points) }
                    if (activeStroke.isNotEmpty()) drawStroke(selectedColor, activeStroke)
                }
                if (strokes.isEmpty() && activeStroke.isEmpty()) {
                    Text(
                        text = "ارسم هنا وسيشاهد الطرف الآخر رسمك مباشرة!",
                        color = ChatMutedText,
                        fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                palette.forEach { hex ->
                    val col = Color(android.graphics.Color.parseColor(hex))
                    val active = selectedColor == hex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { selectedColor = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (active) 34.dp else 26.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color.Gray, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpinWheelDialog(
    defaultOptions: List<String>,
    onDismiss: () -> Unit,
    onSendWinner: (String) -> Unit
) {
    var optionsText by remember {
        mutableStateOf(defaultOptions.filter { it.isNotBlank() }.distinct().take(8).joinToString("\n").ifBlank { "أحمد\nسارة\nمحمد\nعمر" })
    }
    val options = remember(optionsText) {
        optionsText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(10)
    }
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val colors = remember {
        listOf(
            Color(0xFF0084FF), Color(0xFFA033FF), Color(0xFF22C55E),
            Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF14B8A6),
            Color(0xFFEC4899), Color(0xFF6366F1)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Casino, null, tint = Color(0xFFFF6B35))
                Text("عجلة الحظ / القرعة", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier.size(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(190.dp)) {
                        if (options.isEmpty()) return@Canvas
                        val sweep = 360f / options.size.toFloat()
                        rotate(degrees = rotation.value) {
                            options.forEachIndexed { idx, label ->
                                val start = idx * sweep
                                drawArc(
                                    color = colors[idx % colors.size],
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    size = Size(size.width, size.height)
                                )
                                val midRad = ((start + sweep / 2f) * PI / 180.0)
                                val tx = center.x + (size.minDimension * 0.3f * cos(midRad)).toFloat()
                                val ty = center.y + (size.minDimension * 0.3f * sin(midRad)).toFloat()
                                drawContext.canvas.nativeCanvas.drawText(
                                    label.take(8),
                                    tx,
                                    ty + 10f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.WHITE
                                        textSize = 28f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isFakeBoldText = true
                                    }
                                )
                            }
                        }
                        // Top pointer triangle
                        val ptr = Path().apply {
                            moveTo(center.x - 14f, 0f)
                            lineTo(center.x + 14f, 0f)
                            lineTo(center.x, 26f)
                            close()
                        }
                        drawPath(ptr, Color.White)
                    }
                }
                if (winner != null) {
                    Text(
                        text = "🎉 الفائز: $winner",
                        color = Color(0xFF4ADE80),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = optionsText,
                    onValueChange = { optionsText = it },
                    label = { Text("اكتب كل خيار في سطر", color = ChatMutedText) },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ToolBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            if (winner != null) {
                TextButton(onClick = { onSendWinner("🎡 نتيجة عجلة الحظ: $winner 🎉") }) {
                    Text("إرسال للمحادثة", color = ToolBlue, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onDismiss) { Text("إغلاق", color = ChatMutedText) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (options.size < 2 || spinning) return@Button
                    spinning = true
                    winner = null
                    scope.launch {
                        val pickIndex = Random.nextInt(options.size)
                        val sweep = 360f / options.size.toFloat()
                        val targetAngle = 360f * 5f + (270f - (pickIndex * sweep + sweep / 2f))
                        rotation.snapTo(rotation.value % 360f)
                        rotation.animateTo(
                            targetValue = targetAngle,
                            animationSpec = tween(durationMillis = 2600, easing = FastOutSlowInEasing)
                        )
                        winner = options[pickIndex]
                        spinning = false
                    }
                },
                enabled = options.size >= 2 && !spinning,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B35), contentColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("spin_wheel_button")
            ) {
                Text(if (spinning) "تدور..." else "تدوير العجلة", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun SharedAlbumDialog(
    messages: List<DisplayMessageItem>,
    onOpenImage: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val images = remember(messages) {
        messages.filter { it.kind == "image" && !it.deleted && it.mediaBase64.isNotBlank() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = { Text("الألبوم المشترك (${images.size})", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            if (images.isEmpty()) {
                Text("لا توجد صور مشتركة في هذه المحادثة بعد.", color = ChatMutedText)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                ) {
                    items(images, key = { it.id }) { img ->
                        val bmp = remember(img.mediaBase64) { MajlisMediaHelper.decodeImageBitmap(img.mediaBase64) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "صورة مشتركة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenImage(bmp) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = ToolBlue, fontWeight = FontWeight.Bold) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInfoAndStatsSheet(
    title: String,
    isDirect: Boolean,
    isGroupOwner: Boolean,
    isBroadcast: Boolean,
    disappearAfterSec: Long,
    stats: ChatStatsSummary,
    onDismiss: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenNickname: (() -> Unit)?,
    onOpenTimer: () -> Unit,
    onToggleVanishMode: (Boolean) -> Unit,
    onToggleBroadcast: ((Boolean) -> Unit)?,
    onOpenAlbum: () -> Unit,
    onOpenSummarize: () -> Unit,
    onBlock: (() -> Unit)?,
    onReport: (() -> Unit)?,
    messages: List<DisplayMessageItem> = emptyList(),
    onOpenImage: ((Bitmap) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mediaTab by remember { mutableStateOf(0) }
    val sharedImages = remember(messages) {
        messages.filter { it.kind == "image" && !it.deleted && it.mediaName != "VIEW_ONCE" && it.mediaBase64.isNotBlank() }
    }
    val sharedFiles = remember(messages) {
        messages.filter { it.kind == "file" && !it.deleted }
    }
    val sharedLinks = remember(messages) {
        messages.filter { it.kind == "text" && !it.deleted }.mapNotNull { m ->
            extractFirstUrl(m.body)?.let { m.id to it }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ToolSheetBg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF5A5A5E))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)

            // Real Chat Stats Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ToolCardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("إحصائيات المحادثة", color = Color.White, fontWeight = FontWeight.Bold)
                        if (stats.streakDays > 0) {
                            Text("🔥 ${stats.streakDays} يوم", color = Color(0xFFFFB020), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StatMiniPill("الرسائل", stats.totalMessages.toString())
                        StatMiniPill("صوتيات", stats.voiceCount.toString())
                        StatMiniPill("صور", stats.imageCount.toString())
                    }
                    if (stats.topEmojis.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الأكثر استخداماً:", color = ChatMutedText, fontSize = 12.sp)
                            stats.topEmojis.forEach { (e, c) ->
                                Text("$e $c", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Vanish Mode Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ToolCardBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFFA033FF))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("وضع الاختفاء (10 ثوانٍ)", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("تختفي الرسائل الجديدة تلقائياً بعد 10 ثوانٍ", color = ChatMutedText, fontSize = 11.5.sp)
                }
                Switch(
                    checked = disappearAfterSec in 1L..30L,
                    onCheckedChange = onToggleVanishMode,
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFA033FF))
                )
            }

            if (!isDirect && isGroupOwner && onToggleBroadcast != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ToolCardBg)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Campaign, null, tint = ToolBlue)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("قناة بث (للمشرف فقط)", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("الأعضاء يقرؤون فقط، المشرف يرسل", color = ChatMutedText, fontSize = 11.5.sp)
                    }
                    Switch(
                        checked = isBroadcast,
                        onCheckedChange = onToggleBroadcast,
                        colors = SwitchDefaults.colors(checkedTrackColor = ToolBlue)
                    )
                }
            }

            InfoActionRow(Icons.Rounded.Palette, "لون وثيم المحادثة") { onDismiss(); onOpenTheme() }
            InfoActionRow(Icons.Rounded.Timer, "مؤقت الرسائل المختفية") { onDismiss(); onOpenTimer() }
            if (onOpenNickname != null) {
                InfoActionRow(Icons.Rounded.Edit, "لقب الصديق في المحادثة") { onDismiss(); onOpenNickname() }
            }
            InfoActionRow(Icons.Rounded.AutoAwesome, "تلخيص المحادثة بالذكاء الاصطناعي") { onDismiss(); onOpenSummarize() }
            InfoActionRow(Icons.Rounded.Palette, "الألبوم المشترك للصور") { onDismiss(); onOpenAlbum() }

            if (messages.isNotEmpty()) {
                val context = androidx.compose.ui.platform.LocalContext.current
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ToolCardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("الوسائط والملفات المشتركة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("الصور (${sharedImages.size})", "الملفات (${sharedFiles.size})", "الروابط (${sharedLinks.size})").forEachIndexed { idx, label ->
                                Surface(
                                    onClick = { mediaTab = idx },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (mediaTab == idx) ToolBlue else Color(0xFF2B2B34),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (mediaTab == idx) FontWeight.Bold else FontWeight.Medium)
                                    }
                                }
                            }
                        }
                        when (mediaTab) {
                            0 -> {
                                if (sharedImages.isEmpty()) {
                                    Text("لا توجد صور مشتركة.", color = ChatMutedText, fontSize = 12.sp)
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        sharedImages.takeLast(4).reversed().forEach { img ->
                                            val bmp = remember(img.mediaBase64) { MajlisMediaHelper.decodeImageBitmap(img.mediaBase64) }
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "صورة",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            onDismiss()
                                                            onOpenImage?.invoke(bmp)
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> {
                                if (sharedFiles.isEmpty()) {
                                    Text("لا توجد ملفات مشتركة.", color = ChatMutedText, fontSize = 12.sp)
                                } else {
                                    sharedFiles.takeLast(5).reversed().forEach { f ->
                                        Text("📄 ${f.mediaName.ifBlank { "ملف مرفق" }}", color = Color(0xFFE5E7EB), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            else -> {
                                if (sharedLinks.isEmpty()) {
                                    Text("لا توجد روابط مشتركة.", color = ChatMutedText, fontSize = 12.sp)
                                } else {
                                    sharedLinks.takeLast(5).reversed().forEach { (_, url) ->
                                        Text(
                                            text = "🔗 $url",
                                            color = Color(0xFF93C5FD),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable {
                                                runCatching {
                                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onBlock != null || onReport != null) {
                HorizontalDivider(color = Color(0xFF2B2B30))
                if (onReport != null) {
                    InfoActionRow(Icons.Rounded.Flag, "إبلاغ عن المحادثة", Color(0xFFF59E0B)) { onDismiss(); onReport() }
                }
                if (onBlock != null) {
                    InfoActionRow(Icons.Rounded.Block, "حظر المستخدم", CoralDestructive) { onDismiss(); onBlock() }
                }
            }
        }
    }
}

@Composable
private fun StatMiniPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = ChatMutedText, fontSize = 11.5.sp)
    }
}

@Composable
private fun InfoActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ToolCardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, color = tint, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ForwardMessageDialog(
    profiles: List<PublicProfile>,
    currentUserId: String,
    onForwardToUser: (PublicProfile) -> Unit,
    onForwardToSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = { Text("توجيه الرسالة", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "forward_saved") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ToolCardBg)
                            .clickable { onForwardToSaved(); onDismiss() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(ToolBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🔖", fontSize = 18.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("الرسائل المحفوظة", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                items(profiles.filter { it.userId != currentUserId }, key = { it.userId }) { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ToolCardBg)
                            .clickable { onForwardToUser(person); onDismiss() }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarCircle(person.displayName, person.photoUrl, size = 38.dp, status = person.status)
                        Spacer(Modifier.width(12.dp))
                        Text(person.displayName, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) }
        }
    )
}

@Composable
fun RemindMeDialog(
    context: Context,
    title: String,
    body: String,
    openChatUid: String = "",
    onScheduled: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        10L * 60_000L to "بعد 10 دقائق",
        60L * 60_000L to "بعد ساعة",
        3L * 3_600_000L to "بعد 3 ساعات",
        24L * 3_600_000L to "غداً في نفس الوقت"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = ToolBlue)
                Text("ذكّرني لاحقاً", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (delayMs, label) ->
                    Surface(
                        onClick = {
                            ReminderReceiver.schedule(
                                context = context,
                                title = "تذكير: $title",
                                body = body.take(120),
                                triggerAtMillis = System.currentTimeMillis() + delayMs,
                                openChatUid = openChatUid
                            )
                            onScheduled("تم ضبط التذكير $label")
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = ToolCardBg,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(label, color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) }
        }
    )
}

@Composable
fun ScheduleMessageDialog(
    onSchedule: (delayMillis: Long, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        10_000L to "بعد 10 ثوانٍ (تجربة سريعة)",
        60_000L to "بعد دقيقة واحدة",
        5L * 60_000L to "بعد 5 دقائق",
        60L * 60_000L to "بعد ساعة"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolSheetBg,
        title = { Text("جدولة إرسال الرسالة", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (ms, label) ->
                    Surface(
                        onClick = {
                            onSchedule(ms, label)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = ToolCardBg,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(label, color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ChatMutedText) }
        }
    )
}
