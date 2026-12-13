package com.nishant.cleanerpro.engine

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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "CleanerAiAssistant"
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
  "deadline exceeded"
)

data class AiChatTurn(
  val id: String,
  val isUser: Boolean,
  val text: String,
  val isError: Boolean = false
)

class CleanerAiAssistant {

  private val systemPrompt: Content = content {
    text(
      """
      You are Cleaner Pro Assistant, a friendly, practical, non-technical Android storage advisor built into the Cleaner Pro app.
      Rules:
      1. Speak in clear, warm, everyday English (or Hinglish if the user asks in Hinglish) without coding jargon.
      2. Base every number and file recommendation strictly on the REAL DEVICE SNAPSHOT provided with the message. Never invent or guess file sizes or counts.
      3. Always explain clearly what is safe to delete automatically (temp cache, .thumbnails, 0-byte/broken files, empty folders) vs what should be reviewed first (old screenshots, APKs, old downloads, duplicates, large personal videos/documents).
      4. Keep responses concise (3-6 crisp bullet points or short paragraphs) so they are easy to read on mobile.
      5. Remind users they can use the 1-Tap Quick Clean button or open Top Picks / Large Files / Duplicates right inside Cleaner Pro.
      """.trimIndent()
    )
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = systemPrompt
    )

  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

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

  fun streamChatReply(
    history: List<AiChatTurn>,
    userMessage: String,
    deviceSnapshotContext: String
  ): Flow<String> = flow {
    val sdkHistory = history
      .filter { !it.isError && it.text.isNotBlank() }
      .takeLast(12)
      .map { turn ->
        content(if (turn.isUser) "user" else "model") {
          text(turn.text)
        }
      }

    val composedPrompt = """
      [REAL DEVICE SNAPSHOT]
      $deviceSnapshotContext

      [USER QUESTION]
      $userMessage
    """.trimIndent()

    suspend fun runModelStream(model: GenerativeModel, timeoutMs: Long): String {
      return withTimeout(timeoutMs) {
        val chat = model.startChat(history = sdkHistory)
        val buffer = StringBuilder()
        chat.sendMessageStream(composedPrompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
            emit(buffer.toString())
          }
        }
        buffer.toString()
      }
    }

    var primaryFailedTransiently = false
    var producedAnyOutput = false

    try {
      val text = runModelStream(primaryModel, PRIMARY_TIMEOUT_MS)
      if (text.isNotBlank()) {
        producedAnyOutput = true
      }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary AI model timed out; failing over to flash-lite", e)
      primaryFailedTransiently = true
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        Log.e(TAG, "Non-transient AI error", e)
        throw e
      }
      Log.w(TAG, "Primary AI model hit transient error; failing over to flash-lite", e)
      primaryFailedTransiently = true
    }

    if (primaryFailedTransiently || !producedAnyOutput) {
      val fallbackText = runModelStream(fallbackModel, FALLBACK_TIMEOUT_MS)
      if (fallbackText.isBlank()) {
        throw IllegalStateException("AI Assistant returned an empty response. Please try again.")
      }
    }
  }
}
