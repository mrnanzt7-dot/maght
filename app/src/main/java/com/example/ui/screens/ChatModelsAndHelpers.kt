package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArabicTimeFormatter
import com.example.data.FavoritesStore
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

val ChatOledBlack = Color(0xFF000000)
val ChatIncomingGray = Color(0xFF262626)
val ChatOutgoingBlue = Color(0xFF0084FF)
val ChatOutgoingPurple = Color(0xFFA033FF)
val ChatTopIconBlue = Color(0xFF0084FF)
val ChatTopIconViolet = Color(0xFF9B8CFF)
val ChatMutedText = Color(0xFF9BA0A6)

@Immutable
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
    val effect: String = "",
    val spoiler: Boolean = false,
    val createdAtMillis: Long = 0L
)

@Immutable
sealed interface ChatDisplayEntry {
    val stableKey: String

    data class Single(val item: DisplayMessageItem) : ChatDisplayEntry {
        override val stableKey: String get() = item.id
    }

    data class Album(
        val id: String,
        val items: List<DisplayMessageItem>
    ) : ChatDisplayEntry {
        override val stableKey: String get() = "album_$id"
    }
}

fun buildGroupedDisplayEntries(messages: List<DisplayMessageItem>): List<ChatDisplayEntry> {
    if (messages.isEmpty()) return emptyList()
    val result = mutableListOf<ChatDisplayEntry>()
    var i = 0
    while (i < messages.size) {
        val current = messages[i]
        val isPlainImage = current.kind == "image" && !current.deleted && !current.spoiler &&
            current.mediaBase64.isNotBlank() && (current.body.isBlank() || current.body == "صورة")
        if (isPlainImage) {
            val batch = mutableListOf(current)
            var j = i + 1
            while (j < messages.size && batch.size < 4) {
                val nxt = messages[j]
                val sameSenderPlainImage = nxt.senderId == current.senderId &&
                    nxt.kind == "image" && !nxt.deleted && !nxt.spoiler &&
                    nxt.mediaBase64.isNotBlank() && (nxt.body.isBlank() || nxt.body == "صورة") &&
                    (current.createdAtMillis == 0L || nxt.createdAtMillis == 0L ||
                        kotlin.math.abs(nxt.createdAtMillis - current.createdAtMillis) <= 120_000L)
                if (!sameSenderPlainImage) break
                batch.add(nxt)
                j++
            }
            if (batch.size >= 2) {
                result.add(ChatDisplayEntry.Album(id = current.id, items = batch))
                i = j
                continue
            }
        }
        result.add(ChatDisplayEntry.Single(current))
        i++
    }
    return result
}

fun formatChatTime(ts: Timestamp?): String = ArabicTimeFormatter.formatRelative(ts)

fun messagePreviewText(item: DisplayMessageItem): String = when {
    item.deleted -> "تم حذف هذه الرسالة"
    item.spoiler -> "رسالة مخفية (اضغط للكشف)"
    item.kind == "voice" -> "رسالة صوتية"
    item.kind == "image" -> "صورة"
    item.kind == "file" -> item.mediaName.ifBlank { "ملف مرفق" }
    item.kind == "location" -> "موقع مباشر"
    item.kind == "poll" -> "استطلاع: ${PollPayload.decode(item.body)?.question.orEmpty()}"
    item.kind == "event" -> "حدث: ${EventPayload.decode(item.body)?.title.orEmpty()}"
    item.kind == "sticker" -> "ملصق متحرك ${item.body}"
    else -> item.body
}.take(100)

@Immutable
data class PollPayload(
    val question: String,
    val options: List<String>
) {
    fun encode(): String {
        val arr = JSONArray()
        options.forEach { arr.put(it) }
        return JSONObject()
            .put("q", question.trim().take(180))
            .put("o", arr)
            .toString()
    }

    companion object {
        fun decode(raw: String): PollPayload? = runCatching {
            val obj = JSONObject(raw)
            val q = obj.optString("q", "").trim()
            val arr = obj.optJSONArray("o") ?: return null
            val opts = buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotBlank()) add(s)
                }
            }
            if (q.isBlank() || opts.size < 2) null else PollPayload(q, opts)
        }.getOrNull()
    }
}

@Immutable
data class EventPayload(
    val title: String,
    val dateLabel: String,
    val timeMillis: Long = 0L,
    val location: String = ""
) {
    fun encode(): String = JSONObject()
        .put("t", title.trim().take(120))
        .put("d", dateLabel.trim().take(80))
        .put("ts", timeMillis)
        .put("l", location.trim().take(100))
        .toString()

    companion object {
        fun decode(raw: String): EventPayload? = runCatching {
            val obj = JSONObject(raw)
            val title = obj.optString("t", "").trim()
            if (title.isBlank()) null else EventPayload(
                title = title,
                dateLabel = obj.optString("d", ""),
                timeMillis = obj.optLong("ts", 0L),
                location = obj.optString("l", "")
            )
        }.getOrNull()
    }
}

private val URL_REGEX = Regex("""(https?://[^\s<>"{}|\\^`\[\]]+)""", RegexOption.IGNORE_CASE)

fun extractFirstUrl(text: String): String? =
    URL_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ')', ']')

fun extractDomain(url: String): String =
    runCatching { android.net.Uri.parse(url).host?.removePrefix("www.").orEmpty() }
        .getOrDefault("")
        .ifBlank { url.take(30) }

@Immutable
data class ChatStatsSummary(
    val totalMessages: Int,
    val myMessages: Int,
    val peerMessages: Int,
    val voiceCount: Int,
    val imageCount: Int,
    val topEmojis: List<Pair<String, Int>>,
    val streakDays: Int
)

fun computeChatStreakDays(timestampsMillis: List<Long>): Int {
    if (timestampsMillis.isEmpty()) return 0
    val dayKeys = timestampsMillis.filter { it > 0L }.map { millis ->
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }.toSortedSet()
    if (dayKeys.isEmpty()) return 0

    fun keyForOffset(offsetDays: Int): Int {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offsetDays) }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    var offset = if (keyForOffset(0) in dayKeys) 0 else if (keyForOffset(1) in dayKeys) 1 else return 0
    var streak = 0
    while (keyForOffset(offset) in dayKeys) {
        streak++
        offset++
    }
    return streak
}

fun computeChatStats(messages: List<DisplayMessageItem>, currentUserId: String): ChatStatsSummary {
    val active = messages.filterNot { it.deleted || it.kind == "system" }
    val emojiCounts = mutableMapOf<String, Int>()
    val emojiRegex = Regex("[\\p{So}\\p{Cn}]+")
    active.forEach { msg ->
        msg.reactions.values.filter { !it.startsWith("opt_") && it != "going" && it != "maybe" }
            .forEach { e -> emojiCounts[e] = (emojiCounts[e] ?: 0) + 1 }
        if (msg.kind == "text" || msg.kind == "sticker") {
            emojiRegex.findAll(msg.body).forEach { m ->
                val ch = m.value.take(2)
                if (ch.isNotBlank()) emojiCounts[ch] = (emojiCounts[ch] ?: 0) + 1
            }
        }
    }
    return ChatStatsSummary(
        totalMessages = active.size,
        myMessages = active.count { it.senderId == currentUserId },
        peerMessages = active.count { it.senderId != currentUserId },
        voiceCount = active.count { it.kind == "voice" },
        imageCount = active.count { it.kind == "image" },
        topEmojis = emojiCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
        streakDays = computeChatStreakDays(active.map { it.createdAtMillis })
    )
}

fun playChatSound(context: Context, isSend: Boolean) {
    if (!FavoritesStore.isSoundEffectsEnabled(context)) return
    runCatching {
        val tone = if (isSend) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK
        val gen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
        gen.startTone(tone, if (isSend) 45 else 65)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            runCatching { gen.release() }
        }, 180L)
    }
}

@Immutable
data class AnimatedStickerItem(
    val id: String,
    val emoji: String,
    val label: String,
    val style: String // "bounce", "pulse", "spin", "shake"
)

val LocalAnimatedStickers = listOf(
    AnimatedStickerItem("hi", "👋", "أهلاً", "shake"),
    AnimatedStickerItem("love", "❤️", "أحبك", "pulse"),
    AnimatedStickerItem("fire", "🔥", "نار", "bounce"),
    AnimatedStickerItem("laugh", "😂", "ضحك", "shake"),
    AnimatedStickerItem("party", "🎉", "مبروك", "bounce"),
    AnimatedStickerItem("star", "✨", "رائع", "spin"),
    AnimatedStickerItem("clap", "👏", "تصفيق", "pulse"),
    AnimatedStickerItem("cool", "😎", "فخم", "bounce"),
    AnimatedStickerItem("hug", "🤗", "حضن", "pulse"),
    AnimatedStickerItem("crown", "👑", "ملك", "bounce"),
    AnimatedStickerItem("rocket", "🚀", "انطلق", "bounce"),
    AnimatedStickerItem("tea", "☕", "قهوة", "shake")
)

@Composable
fun SystemMessageBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = ChatMutedText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
        )
    }
}

@Composable
fun GroupChatHeroHeader(
    groupName: String,
    photoUrls: List<String>,
    names: List<String>,
    onAdd: () -> Unit,
    onRename: () -> Unit,
    onMembers: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OverlappingGroupAvatar(
            groupName = groupName,
            photoUrls = photoUrls,
            names = names,
            size = 96.dp
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = groupName,
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GroupHeroActionButton(
                icon = Icons.Rounded.PersonAdd,
                label = "إضافة",
                onClick = onAdd,
                testTag = "group_hero_add_button"
            )
            GroupHeroActionButton(
                icon = Icons.Rounded.Edit,
                label = "الاسم",
                onClick = onRename,
                testTag = "group_hero_rename_button"
            )
            GroupHeroActionButton(
                icon = Icons.Rounded.Groups,
                label = "الأعضاء",
                onClick = onMembers,
                testTag = "group_hero_members_button"
            )
        }
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = ChatMutedText,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "الرسائل والمكالمات مؤمّنة داخل هذه المجموعة الخاصة بين الأعضاء فقط.",
                color = ChatMutedText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun GroupHeroActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0xFF262628)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = Color(0xFFD1D5DB),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun GroupCallInviteBubbleCard(
    title: String,
    timeLabel: String,
    isGroup: Boolean,
    isVideo: Boolean,
    isMissed: Boolean,
    onClick: () -> Unit
) {
    val buttonLabel = if (isGroup && !isMissed) "انضمام" else "الاتصال مجددًا"
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF262628),
        modifier = Modifier.widthIn(min = 236.dp, max = 286.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isMissed) Color(0xFF3A3A3C) else Color(0xFF8E8E93)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (timeLabel.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = timeLabel,
                            color = ChatMutedText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF4A4A4D),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("call_log_join_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = buttonLabel,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
