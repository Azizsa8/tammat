package com.example.data

import android.util.Log
import com.example.domain.AccidentDetails
import com.example.domain.CaptureSession
import com.example.domain.EvidenceItem
import com.example.domain.ShotStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Sends a submitted report to the evaluation centre (apps/evaluator). The report goes
 * first so the case shows up at once; each photo follows on its own request, so the
 * evaluator watches them arrive. Every call is idempotent, so a retry never duplicates.
 */
class EvaluatorSync(private val filesDir: File) {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()
  private val json = "application/json; charset=utf-8".toMediaType()
  private val jpeg = "image/jpeg".toMediaType()

  data class Party(
    val driverName: String,
    val driverPhone: String,
    val make: String,
    val model: String,
    val year: Int?,
    val color: String,
    val plate: String,
    val vin: String?,
  )

  /** Returns true when the report and every photo reached the centre. */
  suspend fun send(
    caseId: String,
    reference: String,
    manifestRoot: String,
    language: String,
    party: Party,
    details: AccidentDetails,
    session: CaptureSession,
    evidence: List<EvidenceItem>,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val shaById = evidence.associate { it.id to it.sha256 }
      val shots = JSONArray()
      val uploads = mutableListOf<Pair<String, File>>()
      session.slots.forEach { slot ->
        val st = slot.status
        shots.put(
          JSONObject().apply {
            put("id", slot.spec.id)
            put("index", slot.spec.index)
            when (st) {
              is ShotStatus.Captured -> {
                put("status", "captured")
                put("damage", st.damage)
                put("sha256", shaById[st.evidenceId] ?: "")
                val f = File(File(filesDir, "evidence"), "${st.evidenceId}.jpg")
                if (f.exists()) uploads += slot.spec.id to f
              }
              is ShotStatus.Skipped -> { put("status", "skipped"); put("skipReason", st.reason.wireName) }
              ShotStatus.Pending -> put("status", "pending")
            }
          }
        )
      }
      val body =
        JSONObject().apply {
          put("id", caseId)
          put("reference", reference)
          put("manifestRoot", manifestRoot)
          put("submittedAt", java.time.Instant.now().toString())
          put("language", language)
          put("driver", JSONObject().put("name", party.driverName).put("phone", party.driverPhone))
          put(
            "vehicle",
            JSONObject()
              .put("make", party.make).put("model", party.model).put("year", party.year ?: JSONObject.NULL)
              .put("color", party.color).put("plate", party.plate).put("vin", party.vin ?: ""),
          )
          put("details", JSONObject(AccidentDetailsCodec.encode(details)))
          put("shots", shots)
        }

      val (remoteId, token) = remoteIdentity(caseId)
      body.put("id", remoteId)
      body.put("localCaseId", caseId)
      if (!retry { post("$BASE/api/cases", body.toString(), token) }) return@withContext false
      var allOk = true
      for ((shot, file) in uploads) {
        if (!retry { put("$BASE/api/cases/$remoteId/photos/$shot", file, token) }) allOk = false
      }
      allOk
    }

  /**
   * Per case, kept in app-private storage: an unguessable id for the centre (so nobody can
   * claim the case first) and a secret that only this phone holds (so nobody else can add to it).
   */
  private fun remoteIdentity(caseId: String): Pair<String, String> {
    val f = File(File(filesDir, "evidence").apply { mkdirs() }, "upload-$caseId.id")
    if (f.exists()) {
      val lines = f.readLines().map { it.trim() }
      if (lines.size >= 2 && lines[1].length >= 32) return lines[0] to lines[1]
    }
    val rnd = java.security.SecureRandom()
    fun hex(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }.joinToString("") { "%02x".format(it) }
    val remoteId = "${caseId.take(40)}-${hex(16)}"
    val token = hex(32)
    f.writeText("$remoteId\n$token")
    return remoteId to token
  }

  private fun post(url: String, payload: String, token: String): Boolean =
    client.newCall(Request.Builder().url(url).header("X-Upload-Token", token).post(payload.toRequestBody(json)).build())
      .execute().use { it.isSuccessful }

  // 409 means this photo already arrived and matched its fingerprint: nothing left to send.
  private fun put(url: String, file: File, token: String): Boolean =
    client.newCall(Request.Builder().url(url).header("X-Upload-Token", token).put(file.asRequestBody(jpeg)).build())
      .execute().use { it.isSuccessful || it.code == 409 }

  private suspend fun retry(block: () -> Boolean): Boolean {
    var wait = 1_500L
    repeat(4) { attempt ->
      val ok = runCatching(block).onFailure { Log.w(TAG, "send attempt ${attempt + 1} failed", it) }.getOrDefault(false)
      if (ok) return true
      delay(wait); wait *= 2
    }
    return false
  }

  companion object {
    const val BASE = "https://tammat-evaluator.wasm.ink"
    private const val TAG = "EvaluatorSync"
  }
}
