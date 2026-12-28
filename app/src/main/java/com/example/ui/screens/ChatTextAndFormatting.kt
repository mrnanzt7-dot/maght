package com.example.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale

private val EMOJI_CHECK_REGEX = Regex(
    "^(?:[\\p{So}\\p{Sk}\\u200D\\uFE0F\\u2600-\\u27BF\\u2B50\\u2764\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+\\s*){1,3}$"
)

/**
 * Returns true if the message contains strictly 1 to 3 emojis with no words/digits
 * (rendered at 42.sp jumbo size with no bubble background, just like Messenger).
 */
fun isJumboEmojiMessage(raw: String): Boolean {
    val t = raw.trim()
    if (t.isEmpty() || t.length > 24) return false
    if (t.any { it.isLetterOrDigit() }) return false
    val codePointCount = t.codePoints().filter { !Character.isWhitespace(it) && it != 0xFE0F && it != 0x200D }.count()
    return codePointCount in 1..3 && EMOJI_CHECK_REGEX.matches(t)
}

private val MARKDOWN_REGEX = Regex("""(\*[^*\n]+\*|_[^_\n]+_|~[^~\n]+~)""")

/** Parses *bold*, _italic_, and ~strikethrough~ inline inside chat messages. */
fun parseRichChatText(raw: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    MARKDOWN_REGEX.findAll(raw).forEach { match ->
        if (match.range.first > cursor) {
            append(raw.substring(cursor, match.range.first))
        }
        val token = match.value
        val inner = token.substring(1, token.length - 1)
        val style = when (token.first()) {
            '*' -> SpanStyle(fontWeight = FontWeight.ExtraBold)
            '_' -> SpanStyle(fontStyle = FontStyle.Italic)
            '~' -> SpanStyle(textDecoration = TextDecoration.LineThrough, color = Color.White.copy(alpha = 0.72f))
            else -> SpanStyle()
        }
        pushStyle(style)
        append(inner)
        pop()
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) append(raw.substring(cursor))
}

private val OTP_OR_CODE_REGEX = Regex("""\b(\d{4,8})\b""")
private val PHONE_REGEX = Regex("""(\+?\d[\d\s\-]{7,14}\d)""")
private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

data class DetectedQuickToken(
    val kind: String, // "code" | "phone" | "email"
    val value: String,
    val label: String
)

fun detectQuickCopyToken(text: String): DetectedQuickToken? {
    EMAIL_REGEX.find(text)?.let {
        return DetectedQuickToken("email", it.value, "نسخ البريد")
    }
    PHONE_REGEX.find(text)?.let { m ->
        val clean = m.value.replace(Regex("[\\s\\-]"), "")
        if (clean.length in 9..15) {
            return DetectedQuickToken("phone", clean, "اتصال / نسخ الرقم")
        }
    }
    if (text.contains("كود") || text.contains("رمز") || text.contains("code", true) || text.contains("otp", true)) {
        OTP_OR_CODE_REGEX.find(text)?.let {
            return DetectedQuickToken("code", it.value, "نسخ الكود: ${it.value}")
        }
    }
    return null
}

private val TIMESTAMP_REGEX = Regex("""\b(\d{1,2}):(\d{2})\b""")

fun extractAudioTimestampSec(text: String): Long? {
    val m = TIMESTAMP_REGEX.find(text) ?: return null
    val min = m.groupValues[1].toLongOrNull() ?: return null
    val sec = m.groupValues[2].toLongOrNull() ?: return null
    if (sec >= 60L) return null
    return min * 60L + sec
}

/** 3 contextual smart replies when the latest message came from the peer. */
fun detectSmartReplies(lastIncomingBody: String): List<String> {
    val t = lastIncomingBody.trim().lowercase()
    if (t.isBlank()) return emptyList()
    return when {
        t.contains("وين") || t.contains("فين") || t.contains("وصلت") ->
            listOf("في الطريق 🚗", "واصل قريب إن شاء الله", "في البيت حالياً")
        t.contains("فاضي") || t.contains("مشغول") || t.contains("نلعب") || t.contains("نطلع") ->
            listOf("نعم فاضي ✅", "مشغول شوي وبرجعلك", "يلا جاهز!")
        t.contains("كيفك") || t.contains("شلونك") || t.contains("أخبارك") || t.contains("اخبارك") ->
            listOf("الحمد لله تمام 👍", "بخير وأنت؟", "كله ممتاز")
        t.contains("متى") || t.contains("الساعة") || t.contains("موعد") ->
            listOf("بعد ساعة إن شاء الله", "المساء مناسب لي", "خلينا نتفق هسا")
        t.contains("شكراً") || t.contains("شكرا") || t.contains("يسلمو") ->
            listOf("العفو 🌹", "ولو حاضرين", "بالخدمة دائماً")
        t.endsWith("؟") || t.endsWith("?") ->
            listOf("نعم بالتأكيد", "خليني أتأكد وأردلك", "مو حالياً للأسف")
        else -> emptyList()
    }
}

/** Instant inline calculator when draft ends with '=' (e.g., "12*5=" -> "60"). */
fun evaluateInlineCalculator(draft: String): String? {
    val t = draft.trim()
    if (!t.endsWith("=") || t.length < 4) return null
    val expr = t.dropLast(1).replace(" ", "").replace("×", "*").replace("÷", "/")
    val match = Regex("""^(-?\d+(?:\.\d+)?)([+\-*/])(-?\d+(?:\.\d+)?)$""").matchEntire(expr) ?: return null
    val a = match.groupValues[1].toDoubleOrNull() ?: return null
    val op = match.groupValues[2]
    val b = match.groupValues[3].toDoubleOrNull() ?: return null
    val res = when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b == 0.0) return null else a / b
        else -> return null
    }
    return if (res % 1.0 == 0.0) res.toLong().toString()
    else String.format(Locale.US, "%.2f", res)
}

private val EMOJI_SHORTCODES = listOf(
    "ضحك" to "😂",
    "قلب" to "❤️",
    "حب" to "😍",
    "نار" to "🔥",
    "مبروك" to "🎉",
    "لايك" to "👍",
    "بكي" to "😭",
    "قمر" to "🌙",
    "قهوة" to "☕",
    "لعب" to "🎮",
    "ملك" to "👑",
    "نجمة" to "✨",
    "كول" to "😎",
    "فكر" to "🤔",
    "سلام" to "👋",
    "دعاء" to "🙏",
    "وردة" to "🌹",
    "rocket" to "🚀",
    "fire" to "🔥",
    "heart" to "❤️",
    "lol" to "😂",
    "ok" to "👌"
)

fun suggestEmojisForShortcode(draft: String): List<Pair<String, String>> {
    val idx = draft.lastIndexOf(':')
    if (idx < 0) return emptyList()
    val query = draft.substring(idx + 1)
    if (query.isEmpty() || query.contains(' ')) return emptyList()
    return EMOJI_SHORTCODES.filter { (key, _) ->
        key.startsWith(query, ignoreCase = true) || key.contains(query, ignoreCase = true)
    }.take(6)
}
