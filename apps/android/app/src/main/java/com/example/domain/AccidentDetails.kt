package com.example.domain

enum class RoadType(val wireName: String) {
  CITY_STREET("city_street"),
  HIGHWAY("highway"),
  PARKING("parking"),
  ROUNDABOUT("roundabout"),
  INTERSECTION("intersection"),
}

data class SaudiInsurer(
  val id: String,
  val nameAr: String,
  val nameEn: String,
)

object SaudiInsurers {
  val all: List<SaudiInsurer> =
    listOf(
      SaudiInsurer("tawuniya", "التعاونية", "Tawuniya"),
      SaudiInsurer("bupa", "بوبا العربية", "Bupa Arabia"),
      SaudiInsurer("medgulf", "ميدغلف", "Medgulf"),
      SaudiInsurer("rajhi", "الراجحي تكافل", "Al Rajhi Takaful"),
      SaudiInsurer("walaa", "ولاء", "Walaa"),
      SaudiInsurer("malath", "ملاذ", "Malath"),
      SaudiInsurer("saico", "سايكو", "SAICO"),
      SaudiInsurer("allianz", "أليانز السعودي الفرنسي", "Allianz Saudi Fransi"),
      SaudiInsurer("axa", "أكسا التعاونية", "AXA Cooperative"),
      SaudiInsurer("gig", "مجموعة الخليج للتأمين", "Gulf Insurance Group"),
      SaudiInsurer("arabian_shield", "الدرع العربي", "Arabian Shield"),
      SaudiInsurer("salama", "سلامة", "Salama"),
      SaudiInsurer("buruj", "بروج", "Buruj"),
      SaudiInsurer("amana", "أمانة", "Amana"),
      SaudiInsurer("enaya", "عناية السعودية", "Saudi Enaya"),
      SaudiInsurer("uca", "المتحدة للتأمين التعاوني", "United Cooperative Assurance"),
      SaudiInsurer("aletihad", "الاتحاد للتأمين التعاوني", "Al Etihad Cooperative"),
    )

  fun findById(id: String): SaudiInsurer? = all.firstOrNull { it.id == id }

  fun search(query: String): List<SaudiInsurer> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return all
    return all.filter {
      it.nameEn.lowercase().contains(q) || it.nameAr.lowercase().contains(q)
    }
  }
}

data class WitnessRecord(
  val id: String,
  val name: String = "",
  val mobile: String = "",
)

data class SketchCar(
  val id: String,
  val xNorm: Float,
  val yNorm: Float,
  val rotationDeg: Float,
)

data class SketchArrow(
  val id: String,
  val startX: Float,
  val startY: Float,
  val endX: Float,
  val endY: Float,
  val isOwnCar: Boolean,
)

data class SketchState(
  val ownCar: SketchCar = SketchCar("own", xNorm = 0.36f, yNorm = 0.62f, rotationDeg = 0f),
  val otherCar: SketchCar = SketchCar("other", xNorm = 0.64f, yNorm = 0.38f, rotationDeg = 180f),
  val arrows: List<SketchArrow> = emptyList(),
  val impactX: Float? = null,
  val impactY: Float? = null,
)

data class WhenWhereDetails(
  val dateTime: String = "",
  val latitude: Double = 24.7136,
  val longitude: Double = 46.6753,
  val address: String = "",
  val roadType: RoadType = RoadType.CITY_STREET,
)

data class OtherVehicleDetails(
  val involved: Boolean? = null,
  val plateLettersAr: String = "",
  val plateDigits: String = "",
  val make: String = "",
  val model: String = "",
  val colorKey: String = "white",
  val vehicleCount: Int = 2,
  val hitAndRun: Boolean = false,
) {
  val plateLatin: String
    get() = SaudiPlate.formatLatinPlate(plateLettersAr, plateDigits)
}

data class OtherDriverDetails(
  val name: String = "",
  val mobile: String = "",
  val nationalId: String = "",
  val insurerId: String = "",
  val policyNumber: String = "",
  val inviteLink: String? = null,
  val verifiedFields: Set<String> = emptySet(),
)

data class WhatHappenedDetails(
  val sketch: SketchState = SketchState(),
  val statementText: String = "",
  val voiceNotePath: String? = null,
  val voiceNoteSha256: String? = null,
  val voiceNoteDurationSec: Int = 0,
  val aiDraftText: String? = null,
  val aiDraftAccepted: Boolean = false,
)

data class PeopleDetails(
  val ownPassengers: Int = 1,
  val otherPassengers: Int = 1,
  val witnesses: List<WitnessRecord> = emptyList(),
  val authoritiesAttended: Boolean? = null,
  val najmReportNumber: String = "",
)

data class AccidentDetails(
  val caseId: String,
  val currentStep: Int = 1,
  val whenWhere: WhenWhereDetails = WhenWhereDetails(),
  val otherVehicle: OtherVehicleDetails = OtherVehicleDetails(),
  val otherDriver: OtherDriverDetails = OtherDriverDetails(),
  val happened: WhatHappenedDetails = WhatHappenedDetails(),
  val people: PeopleDetails = PeopleDetails(),
  val updatedAt: String = "",
) {
  fun toStructuredSummaryPrompt(isArabic: Boolean): String {
    val languageInstruction = if (isArabic) "Write in Arabic (Modern Standard Arabic) using Western digits 0-9." else "Write in English using Western digits 0-9."
    val insurerName = SaudiInsurers.findById(otherDriver.insurerId)?.nameEn ?: "unspecified"
    return buildString {
      appendLine(languageInstruction)
      appendLine("Structured incident facts:")
      appendLine("- Date/time: ${whenWhere.dateTime.ifBlank { "not specified" }}")
      appendLine("- Address: ${whenWhere.address.ifBlank { "not specified" }}")
      appendLine("- Road type: ${whenWhere.roadType.wireName}")
      appendLine("- Another vehicle involved: ${otherVehicle.involved?.toString() ?: "not specified"}")
      if (otherVehicle.involved == true) {
        appendLine("- Total vehicles: ${otherVehicle.vehicleCount}")
        appendLine("- Other vehicle: ${listOf(otherVehicle.colorKey, otherVehicle.make, otherVehicle.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "unspecified" }}")
        appendLine("- Hit and run: ${otherVehicle.hitAndRun}")
        if (!otherVehicle.hitAndRun && otherDriver.insurerId.isNotBlank()) {
          appendLine("- Other party insurer: $insurerName")
        }
      }
      appendLine("- Own vehicle occupants: ${people.ownPassengers}")
      if (otherVehicle.involved == true && !otherVehicle.hitAndRun) {
        appendLine("- Other vehicle occupants: ${people.otherPassengers}")
      }
      appendLine("- Witnesses recorded: ${people.witnesses.count { it.name.isNotBlank() }}")
      appendLine("- Police or Najm attended: ${people.authoritiesAttended?.toString() ?: "not specified"}")
      if (people.authoritiesAttended == true && people.najmReportNumber.isNotBlank()) {
        appendLine("- Najm report number: ${people.najmReportNumber}")
      }
      if (happened.sketch.impactX != null && happened.sketch.impactY != null) {
        appendLine("- Point of impact marked on diagram: yes")
      }
      appendLine("Write EXACTLY 3 neutral sentences describing only these facts. Never assign fault or liability.")
    }
  }
}

object DetailsValidator {
  fun normalizeWesternDigits(input: String): String =
    buildString {
      for (ch in input) {
        when (ch) {
          in '0'..'9' -> append(ch)
          in '٠'..'٩' -> append(('0' + (ch - '٠')))
          in '۰'..'۹' -> append(('0' + (ch - '۰')))
        }
      }
    }

  /**
   * Validates Saudi mobile format (+966 5X XXX XXXX, 9665XXXXXXXX, 05XXXXXXXX, or 5XXXXXXXX).
   * Returns normalized "+966 5X XXX XXXX" or null if invalid.
   */
  fun normalizeSaudiMobile(raw: String): String? {
    val digits = normalizeWesternDigits(raw)
    val local9 =
      when {
        digits.startsWith("966") && digits.length == 12 && digits[3] == '5' -> digits.drop(3)
        digits.startsWith("05") && digits.length == 10 -> digits.drop(1)
        digits.startsWith("5") && digits.length == 9 -> digits
        else -> return null
      }
    return "+966 ${local9.substring(0, 2)} ${local9.substring(2, 5)} ${local9.substring(5, 9)}"
  }

  fun isValidSaudiMobile(raw: String): Boolean =
    raw.isBlank() || normalizeSaudiMobile(raw) != null

  /**
   * Saudi National ID / Iqama: exactly 10 Western digits (typically starting with 1 or 2).
   */
  fun isValidNationalId(raw: String): Boolean {
    if (raw.isBlank()) return true
    val digits = normalizeWesternDigits(raw)
    return digits.length == 10 && (digits[0] == '1' || digits[0] == '2')
  }

  /**
   * Masks ID leaving only the last 4 digits visible once the user leaves the field.
   */
  fun maskNationalId(raw: String): String {
    val digits = normalizeWesternDigits(raw)
    if (digits.length <= 4) return digits
    return "•".repeat(digits.length - 4) + digits.takeLast(4)
  }

  fun mockReverseGeocode(lat: Double, lon: Double, isArabic: Boolean): String {
    val roundedLat = "%.4f".format(java.util.Locale.US, lat)
    val roundedLon = "%.4f".format(java.util.Locale.US, lon)
    return if (isArabic) {
      "طريق الملك فهد، الرياض ($roundedLat, $roundedLon)"
    } else {
      "King Fahd Road, Riyadh ($roundedLat, $roundedLon)"
    }
  }
}
