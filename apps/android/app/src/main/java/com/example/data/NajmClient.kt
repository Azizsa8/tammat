package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/** One party as the driver sees it: the other parties' ID and phone arrive masked from the server. */
data class NajmParty(
  val idx: Int,
  val you: Boolean,
  val driverName: String,
  val mobile: String,
  val nationalId: String,
  val plateLetters: String,
  val plateDigits: String,
  val make: String,
  val model: String,
  val year: Int?,
  val color: String,
  val insurer: String,
  val policyNo: String,
  /** 0, 25, 50, 75 or 100, as Najm issued it. Null when Najm left it open. */
  val liabilityPct: Int?,
  /** none, minor or serious. */
  val injuries: String,
  val damage: String,
)

data class NajmPhoto(
  val id: String,
  val cat: String,
  val party: Int?,
  val label: String,
  val sha256: String,
  val at: String,
)

/** A Najm-issued accident report, linked to this phone. Najm filled it in; the driver only reads it. */
data class NajmReport(
  val accidentId: String,
  val caseId: String,
  val reference: String,
  val najmRef: String,
  val issuedAt: String,
  val whenAt: String,
  val address: String,
  val city: String,
  val roadType: String,
  val narrative: String,
  val officerName: String,
  val officerBadge: String,
  val parties: List<NajmParty>,
  val photos: List<NajmPhoto>,
  val receivedAt: String,
  val seen: Boolean,
) {
  val me: NajmParty? get() = parties.firstOrNull { it.you }
}

/**
 * The driver side of the Najm workflow. The driver does not report the accident: a Najm officer at the
 * scene fills it in and issues it. This phone asks, for each car it holds, whether Najm issued anything
 * for that plate and full VIN, links itself to the party's case with a random device key, and keeps a
 * copy of the report in app-private storage. The server never matches on the plate alone.
 */
class NajmClient(baseDir: File) {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()
  private val json = "application/json; charset=utf-8".toMediaType()
  // Pass Context.noBackupFilesDir: the device key and the reports must never travel in a backup or a device transfer.
  private val dir = File(baseDir, "najm").apply { mkdirs() }

  /** A car this phone can ask about. Only cars with a full 17-character VIN are sent. */
  data class Car(val plateLetters: String, val plateDigits: String, val vin: String)

  sealed interface PollResult {
    data class Ok(val fresh: List<NajmReport>) : PollResult
    data object NoCars : PollResult
    data class Failed(val code: Int) : PollResult
  }

  /** 64 hex characters, made once per install (or after a reset) and never sent anywhere except the Tammat server. */
  @Volatile private var cachedKey: String? = null
  val deviceKey: String
    get() = cachedKey ?: synchronized(this) {
      cachedKey ?: run {
        dir.mkdirs()
        val f = File(dir, "device.key")
        val existing = runCatching { f.readText().trim() }.getOrNull()
        (if (existing != null && KEY_RE.matches(existing)) existing else hex(32).also { f.writeText(it) }).also { cachedKey = it }
      }
    }

  /** Deletes every stored report, cached photo and the device key. The next request makes a new key. */
  fun clear() {
    synchronized(this) {
      dir.listFiles().orEmpty().forEach { it.delete() }
      cachedKey = null
    }
  }

  fun stored(): List<NajmReport> =
    dir.listFiles { f -> f.name.startsWith("acc-") && f.name.endsWith(".json") }.orEmpty()
      .mapNotNull { f -> runCatching { decode(JSONObject(f.readText())) }.onFailure { Log.w(TAG, "bad file ${f.name}", it) }.getOrNull() }
      .sortedByDescending { it.issuedAt }

  fun markSeen(accidentId: String) {
    val f = fileFor(accidentId) ?: return
    if (!f.exists()) return
    runCatching {
      val o = JSONObject(f.readText())
      o.put("seen", true)
      f.writeText(o.toString())
    }
  }

  /** Asks the inbox for every car, opens each report this phone does not hold yet, and returns the new ones. */
  suspend fun poll(cars: List<Car>): PollResult =
    withContext(Dispatchers.IO) {
      val ask = cars.filter { it.vin.length == 17 && it.plateLetters.isNotEmpty() && it.plateDigits.isNotEmpty() }.take(5)
      if (ask.isEmpty()) return@withContext PollResult.NoCars
      val body =
        JSONObject()
          .put("deviceKey", deviceKey)
          .put("vehicles", JSONArray(ask.map { carJson(it) }))
      val (code, inbox) = post("inbox", body)
      if (inbox == null) return@withContext PollResult.Failed(code)
      val held = stored().map { it.accidentId }.toSet()
      val fresh = mutableListOf<NajmReport>()
      val hits = inbox.optJSONArray("accidents") ?: JSONArray()
      for (i in 0 until hits.length()) {
        val hit = hits.optJSONObject(i) ?: continue
        val accidentId = hit.optString("accidentId")
        if (!ACC_RE.matches(accidentId) || accidentId in held) continue
        val plate = hit.optJSONObject("plate")
        val hitKey = plateKey(plate?.optString("letters").orEmpty(), plate?.optString("digits").orEmpty())
        val car = ask.firstOrNull { plateKey(it.plateLetters, it.plateDigits) == hitKey } ?: continue
        val req = carJson(car).put("deviceKey", deviceKey).put("accidentId", accidentId)
        val (_, opened) = post("open", req)
        if (opened == null) continue
        val report = fromServer(accidentId, opened) ?: continue
        save(report)
        fresh += report
      }
      PollResult.Ok(fresh)
    }

  /** Downloads one Najm photo with this phone's key. The server never serves it without one. */
  suspend fun photo(report: NajmReport, photoId: String, maxSide: Int = 1080): Bitmap? =
    withContext(Dispatchers.IO) {
      if (!PHOTO_RE.matches(photoId)) return@withContext null
      val cache = File(dir, "${report.accidentId}-$photoId.jpg")
      val bytes =
        if (cache.exists()) cache.readBytes()
        else {
          val url = "${EvaluatorSync.BASE}/api/cases/${report.caseId}/najm/photos/$photoId"
          runCatching {
            client.newCall(Request.Builder().url(url).header("X-Upload-Token", deviceKey).get().build()).execute().use { r ->
              if (!r.isSuccessful) null else r.body?.bytes()
            }
          }.onFailure { Log.w(TAG, "photo $photoId", it) }.getOrNull() ?: return@withContext null
        }
      // Keep the copy only if it is the photo Najm fingerprinted.
      val expected = report.photos.firstOrNull { it.id == photoId }?.sha256.orEmpty()
      if (expected.isNotEmpty() && sha256(bytes) != expected.lowercase()) {
        cache.delete()
        return@withContext null
      }
      if (!cache.exists()) runCatching { cache.writeBytes(bytes) }
      decodeScaled(bytes, maxSide)
    }

  private fun carJson(c: Car): JSONObject =
    JSONObject()
      .put("plate", JSONObject().put("letters", c.plateLetters).put("digits", c.plateDigits))
      .put("vin", c.vin)

  private fun post(path: String, body: JSONObject): Pair<Int, JSONObject?> =
    runCatching {
      client.newCall(
        Request.Builder().url("${EvaluatorSync.BASE}/api/najm/$path").post(body.toString().toRequestBody(json)).build()
      ).execute().use { r ->
        val text = r.body?.string().orEmpty()
        r.code to if (r.isSuccessful) JSONObject(text) else null
      }
    }.onFailure { Log.w(TAG, "najm $path failed", it) }.getOrDefault(0 to null)

  private fun fileFor(accidentId: String): File? =
    if (ACC_RE.matches(accidentId)) File(dir, "$accidentId.json") else null

  private fun save(r: NajmReport) {
    val f = fileFor(r.accidentId) ?: return
    val tmp = File(dir, "${r.accidentId}.json.tmp")
    tmp.writeText(encode(r).toString())
    if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
  }

  private fun fromServer(accidentId: String, o: JSONObject): NajmReport? {
    val rep = o.optJSONObject("report") ?: return null
    val caseId = o.optString("caseId")
    if (caseId.isBlank()) return null
    val where = rep.optJSONObject("where")
    val officer = rep.optJSONObject("officer")
    return NajmReport(
      accidentId = accidentId,
      caseId = caseId,
      reference = o.optString("reference"),
      najmRef = rep.optString("najmRef"),
      issuedAt = rep.optString("issuedAt"),
      whenAt = rep.optString("when"),
      address = where?.optString("address").orEmpty(),
      city = where?.optString("city").orEmpty(),
      roadType = rep.optString("roadType", "city"),
      narrative = rep.optString("narrative"),
      officerName = officer?.optString("name").orEmpty(),
      officerBadge = officer?.optString("badge").orEmpty(),
      parties = parties(rep.optJSONArray("parties")),
      photos = photos(rep.optJSONArray("photos")),
      receivedAt = nowIso(),
      seen = false,
    )
  }

  private fun parties(a: JSONArray?): List<NajmParty> =
    (0 until (a?.length() ?: 0)).mapNotNull { i ->
      val p = a?.optJSONObject(i) ?: return@mapNotNull null
      val plate = p.optJSONObject("plate")
      val v = p.optJSONObject("vehicle")
      NajmParty(
        idx = p.optInt("idx", i),
        you = p.optBoolean("you"),
        driverName = p.optString("driverName"),
        mobile = p.optString("mobile"),
        nationalId = p.optString("nationalId"),
        plateLetters = plate?.optString("letters").orEmpty(),
        plateDigits = plate?.optString("digits").orEmpty(),
        make = v?.optString("make").orEmpty(),
        model = v?.optString("model").orEmpty(),
        year = v?.optInt("year")?.takeIf { it > 0 },
        color = v?.optString("color").orEmpty(),
        insurer = p.optString("insurer"),
        policyNo = p.optString("policyNo"),
        liabilityPct = if (p.isNull("liabilityPct") || !p.has("liabilityPct")) null else p.optInt("liabilityPct"),
        injuries = p.optString("injuries", "none"),
        damage = p.optString("damage"),
      )
    }

  private fun photos(a: JSONArray?): List<NajmPhoto> =
    (0 until (a?.length() ?: 0)).mapNotNull { i ->
      val p = a?.optJSONObject(i) ?: return@mapNotNull null
      val id = p.optString("id")
      if (!PHOTO_RE.matches(id)) return@mapNotNull null
      NajmPhoto(
        id = id,
        cat = p.optString("cat", "other"),
        party = if (p.isNull("party") || !p.has("party")) null else p.optInt("party"),
        label = p.optString("label"),
        sha256 = p.optString("sha256"),
        at = p.optString("at"),
      )
    }

  private fun encode(r: NajmReport): JSONObject =
    JSONObject()
      .put("accidentId", r.accidentId).put("caseId", r.caseId).put("reference", r.reference)
      .put("receivedAt", r.receivedAt).put("seen", r.seen)
      .put(
        "report",
        JSONObject()
          .put("najmRef", r.najmRef).put("issuedAt", r.issuedAt).put("when", r.whenAt)
          .put("where", JSONObject().put("address", r.address).put("city", r.city))
          .put("roadType", r.roadType).put("narrative", r.narrative)
          .put("officer", JSONObject().put("name", r.officerName).put("badge", r.officerBadge))
          .put(
            "parties",
            JSONArray(
              r.parties.map { p ->
                JSONObject()
                  .put("idx", p.idx).put("you", p.you).put("driverName", p.driverName)
                  .put("mobile", p.mobile).put("nationalId", p.nationalId)
                  .put("plate", JSONObject().put("letters", p.plateLetters).put("digits", p.plateDigits))
                  .put(
                    "vehicle",
                    JSONObject().put("make", p.make).put("model", p.model).put("year", p.year ?: JSONObject.NULL).put("color", p.color),
                  )
                  .put("insurer", p.insurer).put("policyNo", p.policyNo)
                  .put("liabilityPct", p.liabilityPct ?: JSONObject.NULL)
                  .put("injuries", p.injuries).put("damage", p.damage)
              }
            ),
          )
          .put(
            "photos",
            JSONArray(
              r.photos.map { ph ->
                JSONObject().put("id", ph.id).put("cat", ph.cat).put("party", ph.party ?: JSONObject.NULL)
                  .put("label", ph.label).put("sha256", ph.sha256).put("at", ph.at)
              }
            ),
          ),
      )

  private fun decode(o: JSONObject): NajmReport? {
    val accidentId = o.optString("accidentId")
    val base = fromServer(accidentId, o) ?: return null
    return base.copy(receivedAt = o.optString("receivedAt", base.receivedAt), seen = o.optBoolean("seen"))
  }

  private fun decodeScaled(bytes: ByteArray, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
  }

  companion object {
    private const val TAG = "NajmClient"
    private val KEY_RE = Regex("^[a-f0-9]{64}$")
    private val ACC_RE = Regex("^acc-[a-f0-9]{24}$")
    private val PHOTO_RE = Regex("^najm[0-9]{1,3}$")

    // Saudi plate letters and the Latin letter printed beside each, as the server compares them.
    private val PLATE =
      mapOf(
        'أ' to 'A', 'ا' to 'A', 'إ' to 'A', 'آ' to 'A', 'ب' to 'B', 'ح' to 'J', 'ج' to 'J', 'د' to 'D',
        'ر' to 'R', 'س' to 'S', 'ص' to 'X', 'ط' to 'T', 'ع' to 'E', 'ق' to 'G', 'ك' to 'K', 'ل' to 'L',
        'م' to 'Z', 'ن' to 'N', 'ه' to 'H', 'ة' to 'H', 'و' to 'U', 'ى' to 'V', 'ي' to 'V',
      )
    private val LATIN = PLATE.values.toSet()

    /** One plate, however it was typed: "أ ب ح 1234", "ABJ 1234", "١٢٣٤ أبح". Returns "ABJ1234" or "". */
    fun plateKey(letters: String, digits: String): String {
      val l = letters.uppercase().mapNotNull { ch -> PLATE[ch] ?: ch.takeIf { it in LATIN } }.joinToString("")
      val d = westernDigits(digits).filter { it.isDigit() }.take(4)
      return if (l.length in 1..3 && d.isNotEmpty()) l + d else ""
    }

    /** Splits a stored plate such as "ABJ 1234" or "أ ب ج 1234" into its letters and digits. */
    fun splitPlate(plate: String): Pair<String, String> {
      val w = westernDigits(plate)
      return w.filter { !it.isDigit() && !it.isWhitespace() } to w.filter { it.isDigit() }
    }

    fun vinOf(v: String?): String = v.orEmpty().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(17)

    private fun westernDigits(s: String): String =
      s.map { ch -> if (ch in '٠'..'٩') ('0' + (ch - '٠')) else ch }.joinToString("")

    // java.time needs API 26; the app still runs on 24.
    private fun nowIso(): String =
      java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        .format(java.util.Date())

    private fun hex(n: Int): String =
      ByteArray(n).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    private fun sha256(b: ByteArray): String =
      MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
  }
}
