package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val usernameTag: String = "",
    val photoUrl: String = "",
    val status: String = "online",
    val bio: String = "",
    val activeMajlisId: String = "",
    val activeChannelId: String = "",
    val activityStatus: String = "",
    val quietMode: Boolean = false,
    val voiceBioBase64: String = "",
    val openToChatUntilMillis: Long = 0L,
    val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val ringtoneEnabled: Boolean = true,
    val backgroundCallListener: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhoto: String = "",
    val text: String = "",
    val imageBase64: String = "",
    val videoBase64: String = "",
    val videoDurationSec: Long = 0L,
    val mediaType: String = "image",
    val bgColorKey: String = "ocean",
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryViewer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyOwnerId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val reaction: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Majlis(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val inviteCode: String = "",
    val iconKey: String = "dome",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val isBroadcast: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MajlisInvite(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val majlisId: String = "",
    val majlisName: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val majlisId: String = "",
    val name: String = "",
    val kind: String = "text", // "text" | "voice"
    val topic: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val pinnedMessageSender: String = "",
    val disappearAfterSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val majlisId: String = "",
    val channelId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhoto: String = "",
    val body: String = "",
    val kind: String = "text", // "text" | "call_log" | "system" | "voice" | "image" | "file" | "location"
    val memberUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val replyToId: String = "",
    val replyToSender: String = "",
    val replyToPreview: String = "",
    val mediaBase64: String = "",
    val mediaMime: String = "",
    val mediaName: String = "",
    val mediaDurationSec: Long = 0L,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val editedAt: Timestamp? = null,
    val expiresAtMillis: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "",
    val effect: String = "", // "" | "confetti" | "hearts" | "balloons"
    val spoiler: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val speaking: Boolean = false,
    val screenSharing: Boolean = false,
    val audioLevel: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScreenShareFrame(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val memberUids: List<String> = emptyList(),
    val frameBase64: String = "",
    val width: Long = 0L,
    val height: Long = 0L,
    val seq: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectThread(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val lastMessageStatus: String = "",
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val pinnedMessageSender: String = "",
    val disappearAfterSec: Long = 0L,
    val watchUrl: String = "",
    val watchTitle: String = "",
    val watchPlaying: Boolean = false,
    val watchPositionSec: Long = 0L,
    val watchUpdatedAtMillis: Long = 0L,
    val watchHostUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val isTyping: Boolean = false,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhoto: String = "",
    val body: String = "",
    val kind: String = "text", // "text" | "call_log" | "voice" | "image" | "file" | "location"
    val status: String = "sent", // "sent" | "delivered" | "read"
    val reactions: Map<String, String> = emptyMap(),
    val replyToId: String = "",
    val replyToSender: String = "",
    val replyToPreview: String = "",
    val mediaBase64: String = "",
    val mediaMime: String = "",
    val mediaName: String = "",
    val mediaDurationSec: Long = 0L,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val editedAt: Timestamp? = null,
    val expiresAtMillis: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "",
    val effect: String = "", // "" | "confetti" | "hearts" | "balloons"
    val spoiler: Boolean = false,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhiteboardState(
    @DocumentId val id: String = "",
    val strokesJson: String = "[]",
    val updatedBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSignal(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhoto: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleePhoto: String = "",
    val majlisId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val kind: String = "direct", // "direct" | "voice_invite"
    val status: String = "ringing", // "ringing" | "answered" | "declined" | "ended" | "missed"
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ActiveVoiceSession(
    val majlisId: String,
    val majlisName: String,
    val channelId: String,
    val channelName: String,
    val memberUids: List<String>,
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val speakerOn: Boolean = true,
    val audioLevel: Int = 0,
    val speaking: Boolean = false,
    val screenSharing: Boolean = false,
    val joinedAtMillis: Long = System.currentTimeMillis()
)

data class MessageReplyDraft(
    val messageId: String,
    val senderName: String,
    val preview: String
)

data class LocationAttachment(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

fun directThreadId(uidA: String, uidB: String): String =
    listOf(uidA, uidB).sorted().joinToString("_")

object DisappearOptions {
    val options: List<Pair<Long, String>> = listOf(
        0L to "متوقف",
        10L to "10 ثوانٍ",
        60L to "دقيقة واحدة",
        3600L to "ساعة واحدة",
        86_400L to "24 ساعة"
    )

    fun label(seconds: Long): String =
        options.firstOrNull { it.first == seconds }?.second ?: if (seconds > 0L) "${seconds}ث" else "متوقف"
}

object MessageEffects {
    const val NONE = ""
    const val CONFETTI = "confetti"
    const val HEARTS = "hearts"
    const val BALLOONS = "balloons"

    val options: List<Pair<String, String>> = listOf(
        NONE to "بدون تأثير",
        CONFETTI to "قصاصات احتفال",
        HEARTS to "قلوب",
        BALLOONS to "بالونات"
    )

    fun detectFromText(text: String): String {
        val t = text.lowercase()
        return when {
            t.contains("مبروك") || t.contains("تهانينا") || t.contains("ألف مبروك") ||
                t.contains("الف مبروك") || t.contains("عيد ميلاد") || t.contains("congrats") ||
                t.contains("🎊") || t.contains("🥳") -> CONFETTI
            t.contains("أحبك") || t.contains("احبك") || t.contains("حبيبي") ||
                t.contains("❤️") || t.contains("♥") || t.contains("💖") || t.contains("love you") -> HEARTS
            t.contains("بالون") || t.contains("حفلة") || t.contains("🎉") || t.contains("🎈") -> BALLOONS
            else -> NONE
        }
    }

    fun label(effect: String): String = when (effect) {
        CONFETTI -> "احتفال"
        HEARTS -> "قلوب"
        BALLOONS -> "بالونات"
        else -> ""
    }
}

enum class ChatThemePreset(
    val key: String,
    val label: String,
    val bubbleHex: Long,
    val onBubbleHex: Long,
    val bgTopDarkHex: Long,
    val bgBottomDarkHex: Long,
    val bgTopLightHex: Long,
    val bgBottomLightHex: Long
) {
    DEFAULT("default", "افتراضي", 0L, 0L, 0L, 0L, 0L, 0L),
    EMERALD("emerald", "زمردي", 0xFF0E7A5F, 0xFFFFFFFF, 0xFF071A15, 0xFF050A08, 0xFFE9F8F3, 0xFFF7FCFA),
    OCEAN("ocean", "محيطي", 0xFF0C5EA8, 0xFFFFFFFF, 0xFF071526, 0xFF050910, 0xFFE8F3FC, 0xFFF6FAFE),
    SUNSET("sunset", "غروب", 0xFFB85224, 0xFFFFFFFF, 0xFF1F110A, 0xFF0C0705, 0xFFFDF0E8, 0xFFFFF8F3),
    ROSE("rose", "وردي", 0xFF9E2B61, 0xFFFFFFFF, 0xFF1D0A14, 0xFF0B0508, 0xFFFBEAF2, 0xFFFEF6FA),
    MIDNIGHT("midnight", "ليلي", 0xFF473E9B, 0xFFFFFFFF, 0xFF100E24, 0xFF06060D, 0xFFEFEDFC, 0xFFF7F6FE);

    companion object {
        fun fromKey(key: String?): ChatThemePreset =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

object StatusLabels {
    private const val ONLINE_FRESHNESS_MS = 300_000L

    fun isActivelyOnline(profile: PublicProfile?): Boolean {
        if (profile == null) return false
        if (profile.status !in listOf("online", "in_voice")) return false
        val last = profile.lastSeenAt?.toDate()?.time ?: profile.updatedAt?.toDate()?.time
        return last == null || (System.currentTimeMillis() - last) <= ONLINE_FRESHNESS_MS
    }

    fun arabic(status: String): String = when (status) {
        "online" -> "متصل"
        "in_voice" -> "في غرفة صوتية"
        "dnd" -> "مشغول"
        else -> "غير متصل"
    }

    fun presenceText(profile: PublicProfile?): String {
        if (profile == null) return "غير متصل"
        if (profile.status == "in_voice") return "في غرفة صوتية"
        if (profile.status == "dnd") return "مشغول"
        if (isActivelyOnline(profile)) return "متصل الآن"
        val ts = profile.lastSeenAt ?: profile.updatedAt
        return if (ts != null) "آخر ظهور ${ArabicTimeFormatter.formatRelative(ts)}" else "غير متصل"
    }

    fun callStatusArabic(status: String): String = when (status) {
        "ringing" -> "يرن الآن..."
        "answered" -> "مكالمة مجابة"
        "declined" -> "مرفوضة"
        "missed" -> "فائتة"
        "ended" -> "منتهية"
        else -> status
    }
}

@Keep
@IgnoreExtraProperties
data class AppVersionConfig(
    val latest_version: String = "",
    val download_url: String = "",
    val update_notes: String = ""
)

@Keep
@IgnoreExtraProperties
data class LiveRemoteConfig(
    val build_number: Long = 0L,
    val welcome_message: String = "",
    val voice_rooms_enabled: Boolean = true,
    val default_theme: String = ""
)

@Keep
@IgnoreExtraProperties
data class GlobalAnnouncement(
    val message: String = "",
    val active: Boolean = false,
    val level: String = "info" // "info" | "warning" | "promo"
)

