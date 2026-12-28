package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArabicTimeFormatter
import com.example.data.SavedNoteItem
import com.example.ui.theme.CoralDestructive

@Composable
fun SavedMessagesScreen(
    notes: List<SavedNoteItem>,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    val gradient = remember { Brush.linearGradient(listOf(ChatOutgoingBlue, ChatOutgoingPurple)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatOledBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("saved_messages_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = ChatTopIconBlue)
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(gradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("الرسائل المحفوظة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("ملاحظاتك الخاصة ورسائلك المحفوظة على جهازك", color = ChatMutedText, fontSize = 12.sp)
            }
        }

        if (notes.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🔖", fontSize = 46.sp)
                    Text("احفظ رسائلك وملاحظاتك المهمة هنا", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("اضغط مطولاً على أي رسالة في المحادثات واختر «حفظ»", color = ChatMutedText, fontSize = 12.5.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Absolute.Right
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(min = 120.dp, max = 300.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(gradient)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (note.sourceLabel.isNotBlank()) {
                                Text(
                                    text = "من: ${note.sourceLabel}",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(note.text, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    ArabicTimeFormatter.formatRelativeMillis(note.createdAtMillis),
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.5.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "نسخ",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("saved", note.text))
                                                Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
                                            }
                                    )
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "حذف",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onDeleteNote(note.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChatOledBlack)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF262628))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (draft.isEmpty()) {
                    Text("اكتب ملاحظة لحفظها...", color = ChatMutedText, fontSize = 15.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1500) draft = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp, textDirection = TextDirection.ContentOrRtl, textAlign = TextAlign.End),
                    cursorBrush = SolidColor(ChatTopIconBlue),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("saved_note_input")
                )
            }
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onAddNote(draft.trim())
                        draft = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ChatTopIconBlue)
                    .testTag("saved_note_send")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "حفظ", tint = Color.White)
            }
        }
    }
}
