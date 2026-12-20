package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.AccidentDetails
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "SummaryDrafter"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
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

data class DamageEstimateItem(
  val part: String,
  val severity: String, // minor | moderate | severe
)

object SummaryDrafter {
  private val summarySystemInstruction =
    content {
      text(
        """
        You draft neutral factual descriptions of road incidents for a Saudi accident reporting platform.
        Write EXACTLY 3 plain sentences using ONLY the structured facts supplied by the user.
        Use Western digits (0-9) even when writing in Arabic.
        NEVER assign, imply, or mention fault, blame, guilt, admission, or liability.
        NEVER use words like: at fault, your fault, guilty, admit, blame, oops, awesome, amazing, seamless, effortless, smart, magic, just, simply, easy, AI-powered.
        If liability is relevant, write that Najm will issue the liability decision.
        Output only the 3 sentences with no bullet points, markdown, or extra commentary.
        """.trimIndent()
      )
    }

  private fun createSummaryModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = summarySystemInstruction,
      generationConfig =
        generationConfig {
          maxOutputTokens = 1024
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private val primarySummaryModel by lazy {
    createSummaryModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackSummaryModel by lazy {
    createSummaryModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val plateModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig =
        generationConfig {
          maxOutputTokens = 256
          thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
        },
    )
  }

  private val damageSchema =
    Schema.obj(
      properties =
        mapOf(
          "parts" to
            Schema.array(
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "part" to Schema.string(description = "Visible vehicle part name"),
                      "severity" to Schema.enumeration(values = listOf("minor", "moderate", "severe")),
                    ),
                ),
              description = "Likely visibly damaged vehicle parts with severity only; never include prices.",
            ),
        ),
    )

  private val damageSystemInstruction =
    content {
      text(
        """
        Inspect the vehicle damage photos and list ONLY visibly affected exterior parts with a rough visual severity (minor, moderate, or severe).
        NEVER estimate prices, costs, currency, or repair fees.
        NEVER assign fault, blame, or liability.
        Return strictly JSON matching the provided schema.
        """.trimIndent()
      )
    }

  private fun createDamageModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = damageSystemInstruction,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = damageSchema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private val primaryDamageModel by lazy {
    createDamageModel("gemini-4-hydrogen", ThinkingLevel.LOW)
  }

  private val fallbackDamageModel by lazy {
    createDamageModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
  }

  private fun isTransientFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primarySummaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientFailure(e)) throw e
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackSummaryModel) }
  }

  suspend fun draftNeutralSummary(
    details: AccidentDetails,
    isArabic: Boolean,
    onStreamingChunk: (String) -> Unit = {},
  ): Result<String> {
    val prompt = details.toStructuredSummaryPrompt(isArabic)
    return try {
      val fullText =
        runWithFallback { model ->
          val buffer = StringBuilder()
          model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              buffer.append(delta)
              onStreamingChunk(buffer.toString())
            }
          }
          buffer.toString().trim()
        }
      if (fullText.isBlank()) {
        Result.failure(IllegalStateException("Model returned an empty summary."))
      } else {
        Result.success(fullText)
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Summary generation timed out after fallback", e)
      Result.failure(IllegalStateException("Summary generation timed out. Please try again.", e))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Summary generation failed", e)
      Result.failure(e)
    }
  }

  suspend fun readSaudiPlateFromPhoto(bitmap: Bitmap): Result<Pair<String, String>> {
    return try {
      val prompt =
        content {
          image(bitmap)
          text(
            "Read the Saudi license plate visible in this photo. Return strictly ONE line formatted as: ARABIC_LETTERS|DIGITS (example: أ ب ج|1234). Use Western digits 0-9. If unreadable, return UNREADABLE."
          )
        }
      val raw =
        withTimeout(PRIMARY_TIMEOUT_MS) {
          val buffer = StringBuilder()
          plateModel.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString().trim()
        }
      if (raw.isBlank() || raw.contains("UNREADABLE", ignoreCase = true) || "|" !in raw) {
        Result.failure(IllegalStateException("Plate could not be read from photo."))
      } else {
        val parts = raw.lines().first().split("|")
        val letters = parts.getOrNull(0).orEmpty().trim()
        val digits = parts.getOrNull(1).orEmpty().filter { it.isDigit() }.take(4)
        Result.success(letters to digits)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Plate read failed", e)
      Result.failure(e)
    }
  }

  suspend fun estimateVisibleDamage(
    bitmaps: List<Bitmap>,
    isArabic: Boolean,
  ): Result<List<DamageEstimateItem>> {
    if (bitmaps.isEmpty()) {
      return Result.failure(IllegalArgumentException("No damage photos available."))
    }
    val langNote =
      if (isArabic) "Write each part name in Arabic." else "Write each part name in English."
    val prompt =
      content {
        bitmaps.take(4).forEach { image(it) }
        text("$langNote List likely visibly damaged exterior parts and severity (minor, moderate, or severe). Never include prices or costs.")
      }
    return try {
      val jsonStr =
        try {
          withTimeout(PRIMARY_TIMEOUT_MS) {
            val buf = StringBuilder()
            primaryDamageModel.generateContentStream(prompt).collect { chunk ->
              buf.append(chunk.text.orEmpty())
            }
            buf.toString()
          }
        } catch (e: TimeoutCancellationException) {
          currentCoroutineContext().ensureActive()
          withTimeout(FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            fallbackDamageModel.generateContentStream(prompt).collect { chunk ->
              buf.append(chunk.text.orEmpty())
            }
            buf.toString()
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (!isTransientFailure(e)) throw e
          withTimeout(FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            fallbackDamageModel.generateContentStream(prompt).collect { chunk ->
              buf.append(chunk.text.orEmpty())
            }
            buf.toString()
          }
        }
      if (jsonStr.isBlank()) {
        return Result.failure(IllegalStateException("Empty damage estimate response."))
      }
      val arr = JSONObject(jsonStr).optJSONArray("parts")
      val out = buildList {
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val part = obj.optString("part").trim()
            val sev = obj.optString("severity", "minor").lowercase()
            if (part.isNotBlank()) add(DamageEstimateItem(part, sev))
          }
        }
      }
      Result.success(out)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Damage estimate timed out", e)
      Result.failure(IllegalStateException("Damage estimate timed out. Please try again.", e))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Damage estimate failed", e)
      Result.failure(e)
    }
  }
}
