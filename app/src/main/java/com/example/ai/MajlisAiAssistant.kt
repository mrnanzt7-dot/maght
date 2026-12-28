package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeout

data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

/**
 * Built-in fast Gemini AI assistant for Majlis powered by Firebase AI Logic (`Firebase.ai`).
 * Uses ultra-fast `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL) as the primary model for
 * instant chat, summaries, and translation, with automatic transient failover to
 * `gemini-4-hydrogen` (ThinkingLevel.LOW).
 */
class MajlisAiAssistant {

    companion object {
        private const val TAG = "MajlisAiAssistant"
        private const val PRIMARY_TIMEOUT_MS = 12_000L
        private const val FALLBACK_TIMEOUT_MS = 25_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val systemPrompt = content {
        text(
            "أنت «مساعد مجلس»، مساعد ذكاء اصطناعي سريع وودود داخل تطبيق «مجلس». " +
                "أجب فوراً باللغة العربية الواضحة وبأسلوب مختصر ومباشر دون مقدمات طويلة أو markdown معقد."
        )
    }

    // Ultra-fast primary model for latency-sensitive chat, summaries, and translation
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    // Automatic failover model (gemini-4-hydrogen requires LOW or higher; never MINIMAL)
    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    fun askStream(history: List<AiChatMessage>, userPrompt: String): Flow<String> = channelFlow {
        val contents = mutableListOf<Content>()
        // Keep history concise (last 6 messages) for minimal prefill latency
        history.filter { !it.isError && it.text.isNotBlank() }.takeLast(6).forEach { msg ->
            contents += content(role = if (msg.fromUser) "user" else "model") {
                text(msg.text)
            }
        }
        contents += content(role = "user") { text(userPrompt) }

        val accumulated = StringBuilder()
        var succeeded = false
        var primaryError: Exception? = null
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContentStream(contents).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        accumulated.append(piece)
                        send(accumulated.toString())
                    }
                }
            }
            succeeded = accumulated.isNotEmpty()
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast AI primary timed out; switching to fallback", e)
            primaryError = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                Log.e(TAG, "Fast AI primary failed", e)
                throw e
            }
            Log.w(TAG, "Fast AI primary hit transient error; switching to fallback", e)
            primaryError = e
        }

        if (!succeeded) {
            if (primaryError == null && accumulated.isEmpty()) {
                Log.w(TAG, "Fast AI primary returned empty output; switching to fallback")
            }
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackModel.generateContentStream(contents).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        accumulated.append(piece)
                        send(accumulated.toString())
                    }
                }
            }
            if (accumulated.isEmpty()) {
                throw IllegalStateException("لم يرجع المساعد أي رد، حاول مرة أخرى.")
            }
        }
    }

    fun summarizeChatStream(chatTitle: String, transcriptLines: List<String>): Flow<String> {
        val joined = transcriptLines.takeLast(25).joinToString("\n")
        val prompt = """
            لخّص المحادثة التالية من «$chatTitle» في نقاط عربية قصيرة جداً ومباشرة:

            $joined
        """.trimIndent()
        return askStream(emptyList(), prompt)
    }

    suspend fun translateText(sourceText: String, targetLanguage: String = "العربية"): Result<String> =
        runWithFailover(
            content(role = "user") {
                text(
                    "ترجم النص التالي بدقة إلى $targetLanguage وأعد الترجمة فقط:\n\n$sourceText"
                )
            }
        )

    suspend fun extractTextFromImage(bitmap: android.graphics.Bitmap): Result<String> =
        runWithFailover(
            content(role = "user") {
                image(bitmap)
                text(
                    "استخرج جميع النصوص المكتوبة داخل هذه الصورة كما هي. " +
                        "إذا لم يوجد أي نص واضح، اكتب فقط: لا يوجد نص واضح في الصورة."
                )
            }
        )

    suspend fun transcribeAudio(audioBytes: ByteArray, mimeType: String = "audio/mp4"): Result<String> =
        runWithFailover(
            content(role = "user") {
                inlineData(audioBytes, mimeType)
                text(
                    "فرّغ الكلام المنطوق في هذا التسجيل الصوتي إلى نص واضح باللغة الأصلية (غالباً العربية) بدون أي مقدمات أو تعليقات."
                )
            }
        )

    suspend fun askInlineGroupHelper(chatTitle: String, question: String, contextLines: List<String>): Result<String> =
        runWithFailover(
            content(role = "user") {
                val recent = contextLines.takeLast(10).joinToString("\n")
                text(
                    "أنت @مساعد داخل محادثة «$chatTitle». أجب باختصار شديد ومفيد باللغة العربية.\n" +
                        (if (recent.isNotBlank()) "سياق آخر الرسائل:\n$recent\n\n" else "") +
                        "السؤال: $question"
                )
            }
        )

    private suspend fun runWithFailover(prompt: Content): Result<String> = try {
        val primaryText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) buf.append(piece)
                }
                buf.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast AI unary/stream primary timed out; switching to fallback", e)
            ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                Log.e(TAG, "Fast AI request failed", e)
                return Result.failure(e)
            }
            Log.w(TAG, "Fast AI hit transient error; switching to fallback", e)
            ""
        }

        val finalText = if (primaryText.isNotBlank()) {
            primaryText
        } else {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buf = StringBuilder()
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) buf.append(piece)
                }
                buf.toString().trim()
            }
        }
        if (finalText.isBlank()) Result.failure(IllegalStateException("لم يرجع المساعد أي نتيجة"))
        else Result.success(finalText)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI fallback failed", e)
        Result.failure(e)
    }
}
