package com.example.domain

import android.content.Context
import org.json.JSONObject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The certified workshop directory the app ships with (assets/workshops.json).
 *
 * Built by apps/android/tools/workshops/build.py from the MCC certified list (vsafety.sa) and the repair
 * networks each insurer publishes on its own site. Coordinates are area centres (district or city), not
 * shop addresses, so every distance shown from them is approximate.
 */
data class CertifiedWorkshop(
  val id: String,
  val name: String,
  val regionAr: String,
  val regionEn: String,
  val cityAr: String,
  val cityEn: String,
  val districtAr: String,
  val districtEn: String,
  /** Service keys: body, paint, mech, elec, ac, cool, oil, ecu, light, mod, hybrid, glass, moto. */
  val services: List<String>,
  /** insurer id -> the entry on that insurer's published list that matched this workshop. */
  val acceptedBy: Map<String, String>,
  val lat: Double?,
  val lng: Double?,
  /** "district", "city" or null when there is no location at all. */
  val geoPrecision: String?,
) {
  fun isAcceptedBy(insurerId: String?): Boolean = insurerId == null || acceptedBy.containsKey(insurerId)

  /** Body and paint are what an accident repair needs; the rest is mechanical upkeep. */
  val doesCollisionRepair: Boolean
    get() = "body" in services && "paint" in services
}

data class DirectoryInsurer(val id: String, val nameAr: String, val nameEn: String, val source: String)

data class LatLng(val lat: Double, val lng: Double)

enum class WorkshopSort { BEST_MATCH, NEAREST, MOST_SERVICES, NAME }

data class WorkshopQuery(
  /** Only workshops in this insurer's network; null shows every certified workshop. */
  val insurerId: String? = null,
  val text: String = "",
  val cityEn: String? = null,
  val service: String? = null,
  val sort: WorkshopSort = WorkshopSort.BEST_MATCH,
)

data class RankedWorkshop(val workshop: CertifiedWorkshop, val distanceKm: Double?)

object WorkshopDirectory {
  /** Riyadh city centre: where distances are measured from until the phone shares a location. */
  val DEFAULT_ORIGIN = LatLng(24.7136, 46.6753)

  @Volatile var workshops: List<CertifiedWorkshop> = emptyList()
    private set

  @Volatile var insurers: Map<String, DirectoryInsurer> = emptyMap()
    private set

  @Volatile var builtAt: String = ""
    private set

  /** Service key -> (Arabic, English) label, in the order the build script lists them. */
  @Volatile var serviceLabels: Map<String, Pair<String, String>> = emptyMap()
    private set

  private val byId = HashMap<String, CertifiedWorkshop>()

  val isLoaded: Boolean
    get() = workshops.isNotEmpty()

  /** Reads the bundled asset once. Call off the main thread: the file is ~300 KB. */
  @Synchronized
  fun ensureLoaded(context: Context) {
    if (isLoaded) return
    val text = context.applicationContext.assets.open("workshops.json").bufferedReader().use { it.readText() }
    load(JSONObject(text))
  }

  private fun load(root: JSONObject) {
    val ins = root.optJSONObject("insurers") ?: JSONObject()
    insurers =
      ins.keys().asSequence().associateWith { key ->
        val o = ins.getJSONObject(key)
        DirectoryInsurer(key, o.optString("ar"), o.optString("en"), o.optString("source"))
      }
    val svc = root.optJSONObject("services") ?: JSONObject()
    serviceLabels =
      LinkedHashMap<String, Pair<String, String>>().apply {
        svc.keys().forEach { k -> svc.getJSONObject(k).let { put(k, it.optString("ar") to it.optString("en")) } }
      }
    val arr = root.getJSONArray("workshops")
    val list = ArrayList<CertifiedWorkshop>(arr.length())
    for (i in 0 until arr.length()) {
      val o = arr.getJSONObject(i)
      val region = o.optJSONObject("region")
      val city = o.optJSONObject("city")
      val district = o.optJSONObject("district")
      val services = o.optJSONArray("services")
      val accepted = o.optJSONArray("acceptedBy")
      list +=
        CertifiedWorkshop(
          id = o.getString("id"),
          name = o.getString("name"),
          regionAr = region?.optString("ar").orEmpty(),
          regionEn = region?.optString("en").orEmpty(),
          cityAr = city?.optString("ar").orEmpty(),
          cityEn = city?.optString("en").orEmpty(),
          districtAr = district?.optString("ar").orEmpty(),
          districtEn = district?.optString("en").orEmpty(),
          services = List(services?.length() ?: 0) { services!!.getString(it) },
          acceptedBy =
            (0 until (accepted?.length() ?: 0)).associate {
              val a = accepted!!.getJSONObject(it)
              a.getString("insurer") to a.optString("source")
            },
          lat = if (o.isNull("lat")) null else o.optDouble("lat"),
          lng = if (o.isNull("lng")) null else o.optDouble("lng"),
          geoPrecision = if (o.isNull("geoPrecision")) null else o.optString("geoPrecision"),
        )
    }
    builtAt = root.optString("builtAt")
    byId.clear()
    list.forEach { byId[it.id] = it }
    workshops = list
  }

  fun byId(id: String?): CertifiedWorkshop? = id?.let { byId[it] }

  /** Maps the policy's insurer (as the profile names it) to a directory network, if we have one. */
  fun insurerIdFor(nameAr: String?, nameEn: String?): String? {
    val known = SaudiInsurers.all.firstOrNull {
      (nameEn != null && it.nameEn.equals(nameEn.trim(), ignoreCase = true)) ||
        (nameAr != null && it.nameAr == nameAr.trim())
    }
    return known?.id?.takeIf { insurers.containsKey(it) }
  }

  fun countFor(insurerId: String?): Int = workshops.count { it.isAcceptedBy(insurerId) }

  fun distanceKm(from: LatLng, w: CertifiedWorkshop): Double? {
    val lat = w.lat ?: return null
    val lng = w.lng ?: return null
    val r = 6371.0
    val dLat = Math.toRadians(lat - from.lat)
    val dLng = Math.toRadians(lng - from.lng)
    val a =
      sin(dLat / 2).pow(2) + cos(Math.toRadians(from.lat)) * cos(Math.toRadians(lat)) * sin(dLng / 2).pow(2)
    return 2 * r * asin(sqrt(a))
  }

  /**
   * One number per workshop for the "best match" order: higher ranks first.
   *
   * This is the product decision behind the default list a driver sees after an accident, so it is kept in
   * one place. It weighs how far the workshop is against whether it can do collision work (body and paint)
   * and how much else it covers. Distance has no value when the workshop has no location.
   */
  fun matchScore(w: CertifiedWorkshop, distanceKm: Double?): Double {
    val near = if (distanceKm == null) 0.0 else 40.0 / (1.0 + distanceKm / 10.0) // 40 at the door, 20 at 10 km
    val collision = if (w.doesCollisionRepair) 30.0 else 0.0
    val breadth = w.services.size.coerceAtMost(13) * 1.5
    val pinned = if (w.geoPrecision == "district") 3.0 else 0.0 // a district pin is a closer guess than a city one
    return near + collision + breadth + pinned
  }

  fun search(query: WorkshopQuery, origin: LatLng): List<RankedWorkshop> {
    val needle = query.text.trim()
    val ranked =
      workshops
        .asSequence()
        .filter { it.isAcceptedBy(query.insurerId) }
        .filter { query.cityEn == null || it.cityEn == query.cityEn }
        .filter { query.service == null || query.service in it.services }
        .filter {
          needle.isEmpty() ||
            it.name.contains(needle, ignoreCase = true) ||
            it.cityAr.contains(needle) ||
            it.cityEn.contains(needle, ignoreCase = true) ||
            it.districtAr.contains(needle) ||
            it.districtEn.contains(needle, ignoreCase = true)
        }
        .map { RankedWorkshop(it, distanceKm(origin, it)) }
        .toList()
    return when (query.sort) {
      WorkshopSort.BEST_MATCH -> ranked.sortedByDescending { matchScore(it.workshop, it.distanceKm) }
      WorkshopSort.NEAREST -> ranked.sortedWith(compareBy(nullsLast()) { it.distanceKm })
      WorkshopSort.MOST_SERVICES ->
        ranked.sortedWith(
          compareByDescending<RankedWorkshop> { it.workshop.services.size }
            .thenBy(nullsLast()) { it.distanceKm }
        )
      WorkshopSort.NAME -> ranked.sortedBy { it.workshop.name }
    }
  }

  /** Cities in the current network, busiest first, for the city filter. */
  fun citiesFor(insurerId: String?): List<Pair<String, String>> =
    workshops
      .filter { it.isAcceptedBy(insurerId) }
      .groupBy { it.cityEn }
      .entries
      .sortedByDescending { it.value.size }
      .map { it.key to it.value.first().cityAr }

  /** The centre of a city, from its workshops' pins: the fallback origin when location is off. */
  fun cityCentre(cityText: String): LatLng? {
    val t = cityText.lowercase()
    val match =
      workshops.firstOrNull {
        it.lat != null && it.geoPrecision == "city" &&
          ((it.cityEn.isNotEmpty() && t.contains(it.cityEn.lowercase())) || (it.cityAr.isNotEmpty() && t.contains(it.cityAr)))
      } ?: return null
    return LatLng(match.lat!!, match.lng!!)
  }

  /** Bridges a directory entry to the case flow's existing workshop model. */
  fun toApproved(w: CertifiedWorkshop, distanceKm: Double? = null): ApprovedWorkshop =
    ApprovedWorkshop(
      id = w.id,
      nameAr = w.name,
      nameEn = w.name,
      rating = 0.0,
      distanceKm = distanceKm ?: 0.0,
      estimatedDays = 0,
      isAgency = false,
      lat = w.lat ?: DEFAULT_ORIGIN.lat,
      lng = w.lng ?: DEFAULT_ORIGIN.lng,
      addressAr = listOf(w.districtAr, w.cityAr).filter { it.isNotBlank() }.joinToString("، "),
      addressEn = listOf(w.districtEn, w.cityEn).filter { it.isNotBlank() }.joinToString(", "),
    )

  /** The words that name the business, without "company", "workshop", "centre" and the like. */
  fun distinctiveName(name: String): String {
    val generic =
      setOf(
        "شركة", "شركه", "مؤسسة", "مؤسسه", "موسسه", "ورشة", "ورشه", "مركز", "فرع", "مجمع", "مجموعة",
        "الشركة", "شركةورشة", "مصنع",
      )
    return name.split(' ', '-', '(', ')').map { it.trim() }.firstOrNull { it.length > 1 && it !in generic } ?: name
  }
}
