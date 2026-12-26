package com.example.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeout

data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

/**
 * Built-in Gemini AI assistant for Majlis powered by Firebase AI Logic (`Firebase.ai`).
 * Uses primary model gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL).
 */
class MajlisAiAssistant {

    private val systemPrompt = content {
        text(
            "أنت «مساعد مجلس»، مساعد ذكاء اصطناعي ودود وذكي مدمج داخل تطبيق المراسلة والمكالمات العربي «مجلس». " +
                "أجب دائماً باللغة العربية الواضحة والطبيعية وبأسلوب مختصر ومفيد دون تنسيق markdown معقد."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    fun askStream(history: List<AiChatMessage>, userPrompt: String): Flow<String> = channelFlow {
        val contents = mutableListOf<Content>()
        history.filter { !it.isError && it.text.isNotBlank() }.takeLast(12).forEach { msg ->
            contents += content(role = if (msg.fromUser) "user" else "model") {
                text(msg.text)
            }
        }
        contents += content(role = "user") { text(userPrompt) }

        val accumulated = StringBuilder()
        var succeeded = false
        try {
            withTimeout(25_000L) {
                primaryModel.generateContentStream(contents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        send(accumulated.toString())
                    }
                }
            }
            succeeded = accumulated.isNotEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fall through to fast backup model
        }

        if (!succeeded) {
            accumulated.clear()
            withTimeout(35_000L) {
                fallbackModel.generateContentStream(contents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        send(accumulated.toString())
                    }
                }
            }
            if (accumulated.isEmpty()) {
                throw IllegalStateException("لم يرجع المساعد أي رد، حاول مرة أخرى.")
            }
        }
    }.catch { error ->
        if (error is CancellationException) throw error
        throw error
    }

    fun summarizeChatStream(chatTitle: String, transcriptLines: List<String>): Flow<String> {
        val joined = transcriptLines.takeLast(40).joinToString("\n")
        val prompt = """
            لخّص المحادثة التالية من «$chatTitle» في نقاط عربية قصيرة وواضحة تبرز أهم المواضيع والقرارات وأي طلبات أو مواعيد:

            $joined
        """.trimIndent()
        return askStream(emptyList(), prompt)
    }

    suspend fun translateText(sourceText: String, targetLanguage: String = "العربية"): Result<String> =
        runWithFailover(
            content(role = "user") {
                text(
                    "ترجم النص التالي بدقة وبأسلوب طبيعي إلى اللغة $targetLanguage. " +
                        "أعد النص المترجم فقط دون أي مقدمات أو شروحات:\n\n$sourceText"
                )
            }
        )

    suspend fun extractTextFromImage(bitmap: android.graphics.Bitmap): Result<String> =
        runWithFailover(
            content(role = "user") {
                image(bitmap)
                text(
                    "استخرج جميع النصوص المكتوبة داخل هذه الصورة كما هي تماماً (سواء كانت عربية أو إنجليزية أو غيرها). " +
                        "إذا لم يوجد أي نص واضح، اكتب فقط: لا يوجد نص واضح في الصورة."
                )
            }
        )

    private suspend fun runWithFailover(prompt: Content): Result<String> = try {
        val res = try {
            withTimeout(25_000L) {
                primaryModel.generateContent(prompt).text?.trim().orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
        val finalText = if (res.isNotBlank()) res else withTimeout(35_000L) {
            fallbackModel.generateContent(prompt).text?.trim().orEmpty()
        }
        if (finalText.isBlank()) Result.failure(IllegalStateException("لم يرجع المساعد أي نتيجة"))
        else Result.success(finalText)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
