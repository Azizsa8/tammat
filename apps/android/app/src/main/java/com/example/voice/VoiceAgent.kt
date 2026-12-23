package com.example.voice

import android.Manifest
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.domain.AccidentDetails
import com.example.domain.CapturePlan
import com.example.domain.CaptureSession
import com.example.domain.DetailsValidator
import com.example.domain.RoadType
import com.example.domain.SafetyTriage
import com.example.domain.SaudiInsurers
import com.example.domain.ShotStatus
import com.example.domain.SkipReason
import com.example.domain.TriageAnswer
import com.example.domain.TriageAnswers
import com.example.domain.TriageQuestion
import com.example.ui.TammatViewModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Transcription
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.coroutines.resume

private const val FRAME_INTERVAL_MS = 1000L

private const val TAG = "VoiceAgent"
private const val LIVE_MODEL = "gemini-4-live"
private const val VOICE_NAME = "CHARON"

enum class VoiceStatus { IDLE, CONNECTING, LISTENING, SPEAKING, ERROR }

/** The four parts of a report the assistant walks the driver through. */
enum class VoiceStage { SAFETY, PHOTOS, DETAILS, REVIEW }

/** One answer the assistant has written into the report, shown as a card on screen. */
data class CollectedFact(val key: String, val labelAr: String, val labelEn: String, val value: String)

data class VoiceUi(
  val status: VoiceStatus = VoiceStatus.IDLE,
  val expanded: Boolean = true,
  val stage: VoiceStage = VoiceStage.SAFETY,
  val assistantCaption: String = "",
  val userCaption: String = "",
  val facts: List<CollectedFact> = emptyList(),
  val photosDone: Int = 0,
  val photosTotal: Int = CapturePlan.shots.count { !it.optional },
  val currentShotId: String? = null,
  val emergency: Boolean = false,
  val errorMessage: String? = null,
) {
  val active: Boolean get() = status != VoiceStatus.IDLE && status != VoiceStatus.ERROR
}

/** Screens the assistant can move the driver to. The app's NavHost carries these out. */
sealed interface VoiceNav {
  data class OpenCapture(val caseId: String) : VoiceNav
  data class OpenReview(val caseId: String) : VoiceNav
}

/**
 * Runs a Gemini Live session through Firebase AI Logic (no API key in the app: the
 * request goes through Firebase with App Check). The model speaks Najdi Saudi Arabic,
 * asks the safety questions, sends the driver to the camera shot by shot, collects
 * the accident details, and opens the review screen. It never submits the report
 * and never decides fault.
 */
@OptIn(PublicPreviewAPI::class)
class VoiceAgent(private val vm: TammatViewModel) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val _ui = MutableStateFlow(VoiceUi())
  val ui: StateFlow<VoiceUi> = _ui
  private val _nav = MutableSharedFlow<VoiceNav>(extraBufferCapacity = 4)
  val nav: SharedFlow<VoiceNav> = _nav

  private var session: LiveSession? = null
  private var warmJob: Job? = null
  private var captureWatch: Job? = null
  private var statusTicker: Job? = null
  @Volatile private var lastOutputAt = 0L
  @Volatile private var lastFrameAt = 0L
  @Volatile private var cameraAnnounced = false

  private val detailsLock = Mutex()
  private var triage = TriageAnswers()
  private var caseId: String? = null
  private var details: AccidentDetails? = null

  private val isArabic: Boolean
    get() = vm.uiState.value.preferences.language.name == "AR"

  // ---------- model ----------

  private val liveModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
      modelName = LIVE_MODEL,
      generationConfig = liveGenerationConfig {
        responseModality = ResponseModality.AUDIO
        speechConfig = SpeechConfig(voice = Voice(VOICE_NAME))
        inputAudioTranscription = AudioTranscriptionConfig()
        outputAudioTranscription = AudioTranscriptionConfig()
      },
      systemInstruction = content { text(VoicePrompt.system(driverName())) },
      tools = listOf(Tool.functionDeclarations(declarations)),
    )
  }

  private fun driverName(): String = vm.uiState.value.driver?.let { if (isArabic) it.nameAr else it.nameEn }.orEmpty()

  /**
   * Opens the WebSocket ahead of time so the first word plays as soon as the driver
   * taps the mic. Called when the report flow opens; costs nothing if never used.
   */
  fun prewarm() {
    if (session != null || warmJob?.isActive == true) return
    warmJob = scope.launch {
      runCatching { session = liveModel.connect() }
        .onFailure { Log.w(TAG, "prewarm failed", it) }
    }
  }

  @RequiresPermission(Manifest.permission.RECORD_AUDIO)
  fun start() {
    if (_ui.value.active) { _ui.update { it.copy(expanded = true) }; return }
    _ui.value = VoiceUi(status = VoiceStatus.CONNECTING)
    triage = TriageAnswers(); caseId = null; details = null
    scope.launch {
      try {
        warmJob?.join()
        val s = session ?: liveModel.connect().also { session = it }
        s.startAudioConversation(
          functionCallHandler = ::handleCall,
          transcriptHandler = ::onTranscript,
          enableInterruptions = true,
        )
        _ui.update { it.copy(status = VoiceStatus.LISTENING) }
        startStatusTicker()
        // Kick off the conversation without waiting for the driver to speak first.
        s.sendTextRealtime("[app] The driver opened the voice assistant at the start of a new accident report. Greet briefly and ask the first safety question.")
      } catch (e: Exception) {
        Log.e(TAG, "start failed", e)
        session = null
        _ui.update { it.copy(status = VoiceStatus.ERROR, errorMessage = startErrorMessage(e)) }
      }
    }
  }

  /** Says what actually failed, so a setup problem is never shown as "no internet". */
  private fun startErrorMessage(e: Throwable): String {
    val chain = generateSequence(e) { it.cause }.joinToString(" | ") { "${it::class.simpleName}: ${it.message}" }
    val text = chain.lowercase()
    return when {
      "app check" in text || "appcheck" in text || "unauthenticated" in text || "401" in text || "403" in text ->
        if (isArabic) "المساعد غير مفعّل في هذه النسخة (تحقق التطبيق مرفوض). الإنترنت عندك سليم." else "The assistant is not enabled for this build (app verification was refused). Your internet is fine."
      "unknownhost" in text || "unable to resolve" in text || "timeout" in text || "connect" in text && "refused" in text ->
        if (isArabic) "ما قدرنا نوصل للخادم. تأكد من الإنترنت وجرّب مرة ثانية." else "Could not reach the server. Check your connection and try again."
      "not found" in text || "404" in text || "model" in text ->
        if (isArabic) "نموذج الصوت غير متاح حالياً. جرّب بعد شوي." else "The voice model is not available right now. Try again shortly."
      else -> if (isArabic) "ما قدرنا نشغّل المساعد. جرّب مرة ثانية." else "The assistant could not start. Try again."
    }
  }

  fun stop() {
    statusTicker?.cancel(); captureWatch?.cancel()
    val s = session; session = null
    scope.launch { runCatching { s?.stopAudioConversation(); s?.close() } }
    _ui.value = VoiceUi()
  }

  fun setExpanded(expanded: Boolean) = _ui.update { it.copy(expanded = expanded) }

  /** True when a conversation runs and the next frame is due: checked before encoding a JPEG. */
  val wantsFrames: Boolean
    get() = session != null && _ui.value.active && System.currentTimeMillis() - lastFrameAt >= FRAME_INTERVAL_MS

  /**
   * One frame from the capture screen (small upright JPEG). Gemini Live takes video as a
   * stream of stills; one a second is enough to judge framing and keeps the upload light.
   */
  fun sendCameraFrame(jpeg: ByteArray) {
    val s = session ?: return
    if (!_ui.value.active) return
    val now = System.currentTimeMillis()
    if (now - lastFrameAt < FRAME_INTERVAL_MS) return
    lastFrameAt = now
    scope.launch {
      runCatching {
        if (!cameraAnnounced) {
          cameraAnnounced = true
          s.sendTextRealtime("[app] The camera is open and you now receive its live picture. Use what you see to guide the current shot.")
        }
        s.sendVideoRealtime(InlineData(jpeg, "image/jpeg"))
      }.onFailure { Log.w(TAG, "camera frame not sent", it) }
    }
  }

  /** Tells the model what the driver can see, so it talks about the right screen. */
  fun onRouteChanged(route: String) {
    if (!_ui.value.active) return
    val onCamera = route.startsWith("report/capture")
    if (!onCamera) cameraAnnounced = false
    _ui.update { it.copy(expanded = !onCamera) }
  }

  // ---------- transcripts and status ----------

  private fun onTranscript(input: Transcription?, output: Transcription?) {
    input?.text?.takeIf { it.isNotBlank() }?.let { t ->
      _ui.update { it.copy(userCaption = (it.userCaption + t).takeLast(160)) }
    }
    output?.text?.takeIf { it.isNotBlank() }?.let { t ->
      lastOutputAt = System.currentTimeMillis()
      _ui.update {
        // A new model turn starts a fresh caption; the driver's last line is cleared.
        val fresh = it.status != VoiceStatus.SPEAKING
        it.copy(
          status = VoiceStatus.SPEAKING,
          assistantCaption = if (fresh) t.trimStart() else (it.assistantCaption + t).takeLast(220),
          userCaption = if (fresh) "" else it.userCaption,
        )
      }
    }
  }

  private fun startStatusTicker() {
    statusTicker?.cancel()
    statusTicker = scope.launch {
      while (true) {
        delay(250)
        val speaking = System.currentTimeMillis() - lastOutputAt < 900
        _ui.update {
          if (!it.active) it
          else it.copy(status = if (speaking) VoiceStatus.SPEAKING else VoiceStatus.LISTENING)
        }
      }
    }
  }

  private fun addFact(key: String, ar: String, en: String, value: String) {
    if (value.isBlank()) return
    _ui.update { st -> st.copy(facts = st.facts.filterNot { it.key == key } + CollectedFact(key, ar, en, value)) }
  }

  // ---------- tools ----------

  private val declarations = listOf(
    FunctionDeclaration(
      "answer_safety_question",
      "Record the driver's answer to one safety question. Returns the next question to ask, or the safety outcome when done.",
      mapOf(
        "question" to Schema.enumeration(listOf("injury", "fire", "inTraffic", "carsMovable"), "Which safety question was answered."),
        "answer" to Schema.enumeration(listOf("yes", "no", "unsure"), "The driver's answer."),
      ),
    ),
    FunctionDeclaration(
      "open_camera",
      "Open the guided camera so the driver can photograph the scene. Call after safety is clear. Returns the first shot to take.",
      emptyMap(),
    ),
    FunctionDeclaration(
      "next_photo",
      "Get the next photo the driver still needs to take and how many are left.",
      emptyMap(),
    ),
    FunctionDeclaration(
      "skip_photo",
      "Skip a photo the driver cannot take safely.",
      mapOf(
        "shot_id" to Schema.string("The shot id from next_photo."),
        "reason" to Schema.enumeration(listOf("unsafe", "blocked", "notApplicable"), "Why it is skipped."),
      ),
    ),
    FunctionDeclaration(
      "set_detail",
      "Write one accident detail into the report. Call once per fact as soon as the driver says it. Returns which details are still missing.",
      mapOf(
        "field" to Schema.enumeration(VoicePrompt.detailFields, "The report field."),
        "value" to Schema.string("The value. Use Western digits. Booleans as yes/no. Plate letters in Arabic."),
      ),
    ),
    FunctionDeclaration(
      "open_review",
      "Open the review screen when the details are collected. The driver reviews and presses submit themselves.",
      emptyMap(),
    ),
  )

  private fun ok(vararg pairs: Pair<String, Any?>) =
    JsonObject(pairs.associate { (k, v) -> k to JsonPrimitive(v?.toString() ?: "") })

  private fun handleCall(call: FunctionCallPart): FunctionResponsePart {
    val args = call.args.mapValues { (it.value as? JsonPrimitive)?.contentOrNull.orEmpty() }
    val result = runCatching { runBlocking { dispatch(call.name, args) } }
      .getOrElse { e -> Log.e(TAG, "tool ${call.name} failed", e); ok("ok" to false, "error" to (e.message ?: "failed")) }
    return FunctionResponsePart(call.name, result, call.id)
  }

  private suspend fun dispatch(name: String, a: Map<String, String>): JsonObject = when (name) {
    "answer_safety_question" -> answerSafety(a["question"].orEmpty(), a["answer"].orEmpty())
    "open_camera" -> openCamera()
    "next_photo" -> nextPhoto()
    "skip_photo" -> skipPhoto(a["shot_id"].orEmpty(), a["reason"].orEmpty())
    "set_detail" -> setDetail(a["field"].orEmpty(), a["value"].orEmpty())
    "open_review" -> openReview()
    else -> ok("ok" to false, "error" to "unknown tool")
  }

  private suspend fun answerSafety(q: String, ans: String): JsonObject {
    val question = TriageQuestion.entries.firstOrNull { it.wireName == q } ?: return ok("ok" to false, "error" to "bad question")
    val answer = TriageAnswer.entries.firstOrNull { it.wireName == ans } ?: TriageAnswer.UNSURE
    triage = triage.withAnswer(question, answer)
    val yesNo = mapOf(TriageAnswer.YES to ("نعم" to "Yes"), TriageAnswer.NO to ("لا" to "No"), TriageAnswer.UNSURE to ("مو متأكد" to "Unsure"))[answer]!!
    val labels = mapOf(
      TriageQuestion.INJURY to ("إصابات" to "Injuries"),
      TriageQuestion.FIRE to ("دخان أو حريق" to "Smoke or fire"),
      TriageQuestion.IN_TRAFFIC to ("في مسار السير" to "In traffic"),
      TriageQuestion.CARS_MOVABLE to ("السيارة تتحرك" to "Car can move"),
    )[question]!!
    addFact("triage.$q", labels.first, labels.second, if (isArabic) yesNo.first else yesNo.second)

    val next = SafetyTriage.nextQuestion(triage)
    if (next != null) return ok("ok" to true, "next_question" to next.wireName)

    val outcome = SafetyTriage.outcome(triage)
    caseId = saveTriage()
    _ui.update { it.copy(emergency = outcome.isEmergency, stage = if (outcome.isEmergency) VoiceStage.SAFETY else VoiceStage.PHOTOS) }
    return ok(
      "ok" to true,
      "done" to true,
      "emergency" to outcome.isEmergency,
      "actions" to outcome.actions.joinToString(",") { it.wireName },
      "call_numbers" to outcome.services.joinToString(","),
    )
  }

  private suspend fun saveTriage(): String = suspendCancellableCoroutine { cont ->
    vm.saveTriageDraft(triage) { id -> if (cont.isActive) cont.resume(id) }
  }

  private suspend fun ensureCase(): String = caseId ?: saveTriage().also { caseId = it }

  private suspend fun openCamera(): JsonObject {
    val id = ensureCase()
    _ui.update { it.copy(stage = VoiceStage.PHOTOS, expanded = false) }
    _nav.tryEmit(VoiceNav.OpenCapture(id))
    watchCapture(id)
    return nextPhoto()
  }

  /** Each time a photo is saved, the model is told at once so it can call for the next shot. */
  private fun watchCapture(id: String) {
    if (captureWatch?.isActive == true) return
    captureWatch = scope.launch {
      var lastDone = -1
      vm.observeCaptureSession(id).collect { s ->
        val done = s.slots.count { it.status !is ShotStatus.Pending }
        val next = nextPending(s)
        _ui.update { it.copy(photosDone = s.slots.count { sl -> !sl.spec.optional && sl.status !is ShotStatus.Pending }, currentShotId = next?.spec?.id) }
        if (lastDone >= 0 && done > lastDone) {
          val msg = if (next == null) "[app] All required photos are done."
          else "[app] Photo saved. Next shot: ${next.spec.id} (${VoicePrompt.shotHint(next.spec.id)}). ${s.slots.count { it.status is ShotStatus.Pending }} left."
          runCatching { session?.sendTextRealtime(msg) }
          if (next == null) _ui.update { it.copy(stage = VoiceStage.DETAILS, expanded = true) }
        }
        lastDone = done
      }
    }
  }

  private fun nextPending(s: CaptureSession) =
    s.slots.drop(s.currentIndex).firstOrNull { it.status is ShotStatus.Pending }
      ?: s.slots.firstOrNull { it.status is ShotStatus.Pending }

  private suspend fun nextPhoto(): JsonObject {
    val id = ensureCase()
    val s = vm.observeCaptureSession(id).first()
    val next = nextPending(s)
    val left = s.slots.count { it.status is ShotStatus.Pending && !it.spec.optional }
    return if (next == null || CapturePlan.isComplete(s) && next.spec.optional) {
      _ui.update { it.copy(stage = VoiceStage.DETAILS, expanded = true) }
      ok("ok" to true, "all_done" to true)
    } else {
      ok("ok" to true, "shot_id" to next.spec.id, "how_to" to VoicePrompt.shotHint(next.spec.id), "optional" to next.spec.optional, "required_left" to left)
    }
  }

  private suspend fun skipPhoto(shot: String, reason: String): JsonObject {
    val id = ensureCase()
    val r = SkipReason.entries.firstOrNull { it.wireName == reason } ?: SkipReason.NOT_APPLICABLE
    vm.skipCaptureSlot(id, shot, r)
    delay(150)
    return nextPhoto()
  }

  private suspend fun setDetail(field: String, raw: String): JsonObject = detailsLock.withLock {
    val id = ensureCase()
    val d = details ?: vm.loadOrInitReportDetails(id)
    val v = raw.trim()
    val yes = v.lowercase() in setOf("yes", "true", "نعم", "ايه", "إيه", "اي")
    val digits = DetailsValidator.normalizeWesternDigits(v)
    var shown = v
    val updated = when (field) {
      "address" -> d.copy(whenWhere = d.whenWhere.copy(address = v))
      "date_time" -> d.copy(whenWhere = d.whenWhere.copy(dateTime = v))
      "road_type" -> d.copy(whenWhere = d.whenWhere.copy(roadType = RoadType.entries.firstOrNull { it.wireName == v } ?: d.whenWhere.roadType))
      "other_vehicle_involved" -> { shown = if (yes) "✓" else "✗"; d.copy(otherVehicle = d.otherVehicle.copy(involved = yes)) }
      "hit_and_run" -> { shown = if (yes) "✓" else "✗"; d.copy(otherVehicle = d.otherVehicle.copy(hitAndRun = yes)) }
      "other_plate_letters" -> d.copy(otherVehicle = d.otherVehicle.copy(plateLettersAr = v))
      "other_plate_digits" -> { shown = digits.take(4); d.copy(otherVehicle = d.otherVehicle.copy(plateDigits = digits.take(4))) }
      "other_make" -> d.copy(otherVehicle = d.otherVehicle.copy(make = v))
      "other_model" -> d.copy(otherVehicle = d.otherVehicle.copy(model = v))
      "other_color" -> d.copy(otherVehicle = d.otherVehicle.copy(colorKey = v.lowercase()))
      "other_driver_name" -> d.copy(otherDriver = d.otherDriver.copy(name = v))
      "other_driver_mobile" -> {
        val m = DetailsValidator.normalizeSaudiMobile(v) ?: return ok("ok" to false, "error" to "not a Saudi mobile number, ask again")
        shown = m; d.copy(otherDriver = d.otherDriver.copy(mobile = m))
      }
      "other_insurer" -> {
        val ins = SaudiInsurers.search(v).firstOrNull() ?: return ok("ok" to false, "error" to "insurer not found, ask again")
        shown = if (isArabic) ins.nameAr else ins.nameEn
        d.copy(otherDriver = d.otherDriver.copy(insurerId = ins.id))
      }
      "statement" -> d.copy(happened = d.happened.copy(statementText = v))
      "own_passengers" -> d.copy(people = d.people.copy(ownPassengers = digits.toIntOrNull() ?: d.people.ownPassengers))
      "other_passengers" -> d.copy(people = d.people.copy(otherPassengers = digits.toIntOrNull() ?: d.people.otherPassengers))
      "authorities_attended" -> { shown = if (yes) "✓" else "✗"; d.copy(people = d.people.copy(authoritiesAttended = yes)) }
      "najm_report_number" -> d.copy(people = d.people.copy(najmReportNumber = digits))
      else -> return ok("ok" to false, "error" to "unknown field")
    }
    details = updated
    vm.saveReportDetails(updated)
    val label = VoicePrompt.fieldLabel(field)
    addFact("d.$field", label.first, label.second, shown)
    _ui.update { it.copy(stage = VoiceStage.DETAILS) }
    ok("ok" to true, "still_missing" to missing(updated).joinToString(","))
  }

  private fun missing(d: AccidentDetails): List<String> = buildList {
    if (d.whenWhere.address.isBlank()) add("address")
    if (d.otherVehicle.involved == null) add("other_vehicle_involved")
    if (d.otherVehicle.involved == true && !d.otherVehicle.hitAndRun) {
      if (d.otherVehicle.plateDigits.isBlank()) add("other_plate_digits")
      if (d.otherDriver.mobile.isBlank()) add("other_driver_mobile")
      if (d.otherDriver.insurerId.isBlank()) add("other_insurer")
    }
    if (d.happened.statementText.isBlank()) add("statement")
    if (d.people.authoritiesAttended == null) add("authorities_attended")
  }

  private suspend fun openReview(): JsonObject {
    val id = ensureCase()
    _ui.update { it.copy(stage = VoiceStage.REVIEW, expanded = false) }
    _nav.tryEmit(VoiceNav.OpenReview(id))
    return ok("ok" to true, "note" to "Review screen is open. Tell the driver to check it and press submit themselves.")
  }
}
