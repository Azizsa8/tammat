package com.example.data

import com.example.domain.AccidentDetails
import com.example.domain.OtherDriverDetails
import com.example.domain.OtherVehicleDetails
import com.example.domain.PeopleDetails
import com.example.domain.RoadType
import com.example.domain.SketchArrow
import com.example.domain.SketchCar
import com.example.domain.SketchState
import com.example.domain.WhatHappenedDetails
import com.example.domain.WhenWhereDetails
import com.example.domain.WitnessRecord
import org.json.JSONArray
import org.json.JSONObject

object AccidentDetailsCodec {
  fun encode(details: AccidentDetails): String {
    val root = JSONObject()
    root.put("caseId", details.caseId)
    root.put("currentStep", details.currentStep)
    root.put("updatedAt", details.updatedAt)

    root.put(
      "whenWhere",
      JSONObject().apply {
        put("dateTime", details.whenWhere.dateTime)
        put("latitude", details.whenWhere.latitude)
        put("longitude", details.whenWhere.longitude)
        put("address", details.whenWhere.address)
        put("roadType", details.whenWhere.roadType.wireName)
      },
    )

    root.put(
      "otherVehicle",
      JSONObject().apply {
        put("involved", details.otherVehicle.involved ?: JSONObject.NULL)
        put("plateLettersAr", details.otherVehicle.plateLettersAr)
        put("plateDigits", details.otherVehicle.plateDigits)
        put("make", details.otherVehicle.make)
        put("model", details.otherVehicle.model)
        put("colorKey", details.otherVehicle.colorKey)
        put("vehicleCount", details.otherVehicle.vehicleCount)
        put("hitAndRun", details.otherVehicle.hitAndRun)
      },
    )

    root.put(
      "otherDriver",
      JSONObject().apply {
        put("name", details.otherDriver.name)
        put("mobile", details.otherDriver.mobile)
        put("nationalId", details.otherDriver.nationalId)
        put("insurerId", details.otherDriver.insurerId)
        put("policyNumber", details.otherDriver.policyNumber)
        put("inviteLink", details.otherDriver.inviteLink ?: JSONObject.NULL)
        put("verifiedFields", JSONArray(details.otherDriver.verifiedFields.toList()))
      },
    )

    val sketchObj =
      JSONObject().apply {
        put("ownCar", details.happened.sketch.ownCar.toJson())
        put("otherCar", details.happened.sketch.otherCar.toJson())
        val arrowsArr = JSONArray()
        details.happened.sketch.arrows.forEach { a ->
          arrowsArr.put(
            JSONObject().apply {
              put("id", a.id)
              put("startX", a.startX.toDouble())
              put("startY", a.startY.toDouble())
              put("endX", a.endX.toDouble())
              put("endY", a.endY.toDouble())
              put("isOwnCar", a.isOwnCar)
            }
          )
        }
        put("arrows", arrowsArr)
        put("impactX", details.happened.sketch.impactX?.toDouble() ?: JSONObject.NULL)
        put("impactY", details.happened.sketch.impactY?.toDouble() ?: JSONObject.NULL)
      }

    root.put(
      "happened",
      JSONObject().apply {
        put("sketch", sketchObj)
        put("statementText", details.happened.statementText)
        put("voiceNotePath", details.happened.voiceNotePath ?: JSONObject.NULL)
        put("voiceNoteSha256", details.happened.voiceNoteSha256 ?: JSONObject.NULL)
        put("voiceNoteDurationSec", details.happened.voiceNoteDurationSec)
        put("aiDraftText", details.happened.aiDraftText ?: JSONObject.NULL)
        put("aiDraftAccepted", details.happened.aiDraftAccepted)
      },
    )

    val witnessesArr = JSONArray()
    details.people.witnesses.forEach { w ->
      witnessesArr.put(
        JSONObject().apply {
          put("id", w.id)
          put("name", w.name)
          put("mobile", w.mobile)
        }
      )
    }
    root.put(
      "people",
      JSONObject().apply {
        put("ownPassengers", details.people.ownPassengers)
        put("otherPassengers", details.people.otherPassengers)
        put("witnesses", witnessesArr)
        put("authoritiesAttended", details.people.authoritiesAttended ?: JSONObject.NULL)
        put("najmReportNumber", details.people.najmReportNumber)
      },
    )
    return root.toString()
  }

  fun decode(jsonStr: String): AccidentDetails? =
    runCatching {
      val root = JSONObject(jsonStr)
      val ww = root.optJSONObject("whenWhere") ?: JSONObject()
      val ov = root.optJSONObject("otherVehicle") ?: JSONObject()
      val od = root.optJSONObject("otherDriver") ?: JSONObject()
      val hp = root.optJSONObject("happened") ?: JSONObject()
      val sk = hp.optJSONObject("sketch") ?: JSONObject()
      val pp = root.optJSONObject("people") ?: JSONObject()

      val verifiedSet = mutableSetOf<String>()
      od.optJSONArray("verifiedFields")?.let { arr ->
        for (i in 0 until arr.length()) verifiedSet.add(arr.optString(i))
      }

      val arrows = mutableListOf<SketchArrow>()
      sk.optJSONArray("arrows")?.let { arr ->
        for (i in 0 until arr.length()) {
          val a = arr.optJSONObject(i) ?: continue
          arrows.add(
            SketchArrow(
              id = a.optString("id"),
              startX = a.optDouble("startX", 0.3).toFloat(),
              startY = a.optDouble("startY", 0.5).toFloat(),
              endX = a.optDouble("endX", 0.5).toFloat(),
              endY = a.optDouble("endY", 0.5).toFloat(),
              isOwnCar = a.optBoolean("isOwnCar", true),
            )
          )
        }
      }

      val witnesses = mutableListOf<WitnessRecord>()
      pp.optJSONArray("witnesses")?.let { arr ->
        for (i in 0 until arr.length()) {
          val w = arr.optJSONObject(i) ?: continue
          witnesses.add(
            WitnessRecord(
              id = w.optString("id"),
              name = w.optString("name"),
              mobile = w.optString("mobile"),
            )
          )
        }
      }

      val roadWire = ww.optString("roadType", RoadType.CITY_STREET.wireName)
      val roadType = RoadType.entries.firstOrNull { it.wireName == roadWire } ?: RoadType.CITY_STREET

      AccidentDetails(
        caseId = root.optString("caseId"),
        currentStep = root.optInt("currentStep", 1).coerceIn(1, 5),
        updatedAt = root.optString("updatedAt"),
        whenWhere =
          WhenWhereDetails(
            dateTime = ww.optString("dateTime"),
            latitude = ww.optDouble("latitude", 24.7136),
            longitude = ww.optDouble("longitude", 46.6753),
            address = ww.optString("address"),
            roadType = roadType,
          ),
        otherVehicle =
          OtherVehicleDetails(
            involved = if (ov.has("involved") && !ov.isNull("involved")) ov.optBoolean("involved") else null,
            plateLettersAr = ov.optString("plateLettersAr"),
            plateDigits = ov.optString("plateDigits"),
            make = ov.optString("make"),
            model = ov.optString("model"),
            colorKey = ov.optString("colorKey", "white"),
            vehicleCount = ov.optInt("vehicleCount", 2).coerceIn(1, 5),
            hitAndRun = ov.optBoolean("hitAndRun", false),
          ),
        otherDriver =
          OtherDriverDetails(
            name = od.optString("name"),
            mobile = od.optString("mobile"),
            nationalId = od.optString("nationalId"),
            insurerId = od.optString("insurerId"),
            policyNumber = od.optString("policyNumber"),
            inviteLink = if (od.has("inviteLink") && !od.isNull("inviteLink")) od.optString("inviteLink") else null,
            verifiedFields = verifiedSet,
          ),
        happened =
          WhatHappenedDetails(
            sketch =
              SketchState(
                ownCar = sk.optJSONObject("ownCar")?.toSketchCar("own", 0.36f, 0.62f, 0f) ?: SketchCar("own", 0.36f, 0.62f, 0f),
                otherCar = sk.optJSONObject("otherCar")?.toSketchCar("other", 0.64f, 0.38f, 180f) ?: SketchCar("other", 0.64f, 0.38f, 180f),
                arrows = arrows,
                impactX = if (sk.has("impactX") && !sk.isNull("impactX")) sk.optDouble("impactX").toFloat() else null,
                impactY = if (sk.has("impactY") && !sk.isNull("impactY")) sk.optDouble("impactY").toFloat() else null,
              ),
            statementText = hp.optString("statementText"),
            voiceNotePath = if (hp.has("voiceNotePath") && !hp.isNull("voiceNotePath")) hp.optString("voiceNotePath") else null,
            voiceNoteSha256 = if (hp.has("voiceNoteSha256") && !hp.isNull("voiceNoteSha256")) hp.optString("voiceNoteSha256") else null,
            voiceNoteDurationSec = hp.optInt("voiceNoteDurationSec", 0),
            aiDraftText = if (hp.has("aiDraftText") && !hp.isNull("aiDraftText")) hp.optString("aiDraftText") else null,
            aiDraftAccepted = hp.optBoolean("aiDraftAccepted", false),
          ),
        people =
          PeopleDetails(
            ownPassengers = pp.optInt("ownPassengers", 1).coerceIn(0, 8),
            otherPassengers = pp.optInt("otherPassengers", 1).coerceIn(0, 8),
            witnesses = witnesses,
            authoritiesAttended = if (pp.has("authoritiesAttended") && !pp.isNull("authoritiesAttended")) pp.optBoolean("authoritiesAttended") else null,
            najmReportNumber = pp.optString("najmReportNumber"),
          ),
      )
    }.getOrNull()

  private fun SketchCar.toJson(): JSONObject =
    JSONObject().apply {
      put("id", id)
      put("xNorm", xNorm.toDouble())
      put("yNorm", yNorm.toDouble())
      put("rotationDeg", rotationDeg.toDouble())
    }

  private fun JSONObject.toSketchCar(
    defaultId: String,
    defaultX: Float,
    defaultY: Float,
    defaultRot: Float,
  ): SketchCar =
    SketchCar(
      id = optString("id", defaultId),
      xNorm = optDouble("xNorm", defaultX.toDouble()).toFloat(),
      yNorm = optDouble("yNorm", defaultY.toDouble()).toFloat(),
      rotationDeg = optDouble("rotationDeg", defaultRot.toDouble()).toFloat(),
    )
}
