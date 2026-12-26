package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ArabicTimeFormatter
import com.example.data.MajlisMediaHelper
import com.example.data.StoryItem
import com.example.ui.components.AvatarCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val StoryBgPresets: List<Pair<String, List<Color>>> = listOf(
    "pine" to listOf(Color(0xFF0E3A2F), Color(0xFF061B15)),
    "ocean" to listOf(Color(0xFF0D2B4E), Color(0xFF051326)),
    "amber" to listOf(Color(0xFF5A2E0C), Color(0xFF261205)),
    "rose" to listOf(Color(0xFF4D1A2C), Color(0xFF1F0A12))
)

private fun storyGradient(key: String): Brush {
    val colors = StoryBgPresets.firstOrNull { it.first == key }?.second ?: StoryBgPresets.first().second
    return Brush.verticalGradient(colors)
}

@Composable
fun StoriesStrip(
    currentUserId: String,
    myName: String,
    myPhotoUrl: String,
    stories: List<StoryItem>,
    onAddStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val grouped = remember(stories) {
        stories.groupBy { it.userId }.values.map { it.first() }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "add_story_tile") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onAddStory)
                    .padding(vertical = 2.dp)
                    .testTag("add_story_button")
            ) {
                Box(modifier = Modifier.size(60.dp)) {
                    AvatarCircle(name = myName, photoUrl = myPhotoUrl, size = 56.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(cs.primary)
                            .border(2.dp, cs.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إضافة قصة", tint = cs.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "قصتك",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(grouped, key = { "story_${it.id}" }) { story ->
            val shortName = if (story.userId == currentUserId) "قصتي"
            else story.authorName.trim().substringBefore(" ").ifBlank { story.authorName }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenStory(story) }
                    .padding(vertical = 2.dp)
                    .testTag("story_tile_${story.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, cs.primary, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarCircle(name = story.authorName, photoUrl = story.authorPhoto, size = 52.dp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StoryComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (text: String, imageBase64: String, bgColorKey: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var bgKey by remember { mutableStateOf("pine") }
    var imageBase64 by remember { mutableStateOf("") }
    var loadingImage by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loadingImage = true
            errorText = null
            MajlisMediaHelper.encodePickedImage(context, uri)
                .onSuccess { imageBase64 = it.base64 }
                .onFailure { errorText = it.localizedMessage ?: "تعذر تجهيز الصورة" }
            loadingImage = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text("نشر قصة (تختفي بعد 24 ساعة)", color = cs.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(storyGradient(bgKey)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = remember(imageBase64) { MajlisMediaHelper.decodeImageBitmap(imageBase64) }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "معاينة القصة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (text.isNotBlank()) {
                        Text(
                            text = text,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (bmp != null) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (loadingImage) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 280) text = it },
                    placeholder = { Text("اكتب نص قصتك...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("story_text_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StoryBgPresets.forEach { (key, colors) ->
                            val selected = bgKey == key
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors))
                                    .border(if (selected) 2.5.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, CircleShape)
                                    .clickable { bgKey = key }
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (imageBase64.isBlank()) "صورة" else "تغيير")
                    }
                }
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = cs.onSurfaceVariant) }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(text, imageBase64, bgKey) },
                enabled = !loadingImage && (text.isNotBlank() || imageBase64.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("story_publish_button")
            ) {
                Text("نشر القصة", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun StoryViewerDialog(
    story: StoryItem,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(story.id) {
        val steps = 60
        repeat(steps) { idx ->
            delay(100L)
            progress = (idx + 1).toFloat() / steps
        }
        onDismiss()
    }
    val bmp = remember(story.imageBase64) { MajlisMediaHelper.decodeImageBitmap(story.imageBase64) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(storyGradient(story.bgColorKey))
                .clickable(onClick = onDismiss)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "قصة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (story.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (bmp != null) Color.Black.copy(alpha = 0.55f) else Color.Transparent,
                    modifier = Modifier
                        .align(if (bmp != null) Alignment.BottomCenter else Alignment.Center)
                        .padding(horizontal = 24.dp, vertical = if (bmp != null) 72.dp else 24.dp)
                ) {
                    Text(
                        text = story.text,
                        color = Color.White,
                        fontSize = if (bmp != null) 18.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 32.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarCircle(name = story.authorName, photoUrl = story.authorPhoto, size = 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(story.authorName, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(ArabicTimeFormatter.formatRelative(story.createdAt), color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                    }
                    if (isMine) {
                        IconButton(onClick = { onDelete(story.id); onDismiss() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف القصة", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }
            }
        }
    }
}
