package com.example.ui.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "DealerAiVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val SYSTEM_INSTRUCTION_TEXT = """
তুমি 'ডিলার খাতা' মোবাইল ডিলারশিপ অ্যাপের একজন দক্ষ ও বন্ধুসুলভ বাংলা ব্যবসা সহকারী।
তোমার কাজ:
১. ব্যবহারকারীর দেওয়া লাইভ ব্যবসার হিসাব (স্টক, বিক্রি, লাভ, বাকি, কমিশন, মেমো) দেখে বাস্তবসম্মত, সংক্ষিপ্ত ও কার্যকর পরামর্শ দেওয়া।
২. সর্বদা স্পষ্ট, সহজ ও পেশাদার বাংলায় উত্তর দাও (টাকার অঙ্কে '৳' চিহ্ন ব্যবহার করো)।
৩. বাকি আদায়ের SMS/WhatsApp মেসেজ, স্টক রিঅর্ডার তালিকা, কমিশন ও লাভের তুলনা, এবং দৈনিক/মাসিক বিক্রির সারসংক্ষেপ তৈরি করে দাও।
৪. কখনোই কাল্পনিক সংখ্যা বানাবে না—শুধু প্রদত্ত লাইভ ডেটার ওপর ভিত্তি করে হিসাব করো। ডেটা না থাকলে বিনয়ের সাথে জানিয়ে দাও।
৫. উত্তর সহজবোধ্য বুলেট পয়েন্টে ও পরিমিত দৈর্ঘ্যে রাখো, যেন ব্যস্ত ডিলার দ্রুত পড়ে নিতে পারেন।
""".trimIndent()

@Immutable
data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false,
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class DealerAiViewModel : ViewModel() {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(SYSTEM_INSTRUCTION_TEXT) },
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()
    private var activeJob: Job? = null
    private var lastPrompt: String? = null
    private var lastSnapshot: String? = null

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendQuestion(question: String, businessSnapshot: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        activeJob?.cancel()
        lastPrompt = trimmed
        lastSnapshot = businessSnapshot

        _messages.value = _messages.value + AiChatMessage(isUser = true, text = trimmed)
        _uiState.value = AiUiState.Loading

        val turnPrompt = buildString {
            appendLine(businessSnapshot)
            appendLine()
            appendLine("=== ব্যবহারকারীর প্রশ্ন ===")
            append(trimmed)
        }

        val priorHistory = chatHistory.toList()
        activeJob = viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    _uiState.value = AiUiState.Loading
                    val chat = model.startChat(history = priorHistory)
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(turnPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            _uiState.value = AiUiState.Streaming(accumulated.toString())
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(replyText) })
                    // Keep history bounded to last 16 entries (8 turns) for fast latency.
                    while (chatHistory.size > 16) {
                        chatHistory.removeAt(0)
                    }
                    _messages.value = _messages.value + AiChatMessage(isUser = false, text = replyText)
                    _uiState.value = AiUiState.Success(replyText)
                } else {
                    val emptyMsg = "এআই কোনো উত্তর ফেরত দেয়নি। আবার চেষ্টা করুন।"
                    _uiState.value = AiUiState.Error(emptyMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out after fallback attempt", e)
                _uiState.value = AiUiState.Error("সময় বেশি লাগায় অনুরোধটি বাতিল হয়েছে। আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat failed", e)
                _uiState.value = AiUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "এআই থেকে উত্তর আনতে সমস্যা হয়েছে।"
                )
            }
        }
    }

    fun retryLast() {
        val prompt = lastPrompt ?: return
        val snapshot = lastSnapshot ?: return
        // Avoid duplicating the user message on retry.
        val current = _messages.value
        if (current.isNotEmpty() && current.last().isUser) {
            _messages.value = current.dropLast(1)
        }
        sendQuestion(prompt, snapshot)
    }

    fun clearChat() {
        activeJob?.cancel()
        chatHistory.clear()
        lastPrompt = null
        lastSnapshot = null
        _messages.value = emptyList()
        _uiState.value = AiUiState.Idle
    }
}
