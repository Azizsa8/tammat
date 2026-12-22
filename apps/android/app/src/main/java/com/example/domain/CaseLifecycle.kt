package com.example.domain

import java.io.File

enum class RepairStage(val index: Int, val wireName: String) {
  RECEIVED(1, "received"),
  INSPECTION(2, "inspection"),
  PARTS_ORDERED(3, "parts_ordered"),
  REPAIR(4, "repair"),
  PAINT(5, "paint"),
  QUALITY_CHECK(6, "quality_check"),
  READY(7, "ready"),
}

data class ApprovedWorkshop(
  val id: String,
  val nameAr: String,
  val nameEn: String,
  val rating: Double,
  val distanceKm: Double,
  val estimatedDays: Int,
  val isAgency: Boolean,
  val lat: Double,
  val lng: Double,
  val addressAr: String,
  val addressEn: String,
)

data class RequestedPhotoSpec(
  val id: String,
  val labelAr: String,
  val labelEn: String,
)

data class CaseMessage(
  val id: String,
  val caseId: String,
  val fromAssessor: Boolean,
  val body: String,
  val attachmentLabel: String? = null,
  val timestamp: String,
  val isRead: Boolean = true,
)

data class CaseDocument(
  val id: String,
  val titleAr: String,
  val titleEn: String,
  val issuedByAr: String,
  val issuedByEn: String,
  val issuedAt: String,
  val sizeKb: Int,
  val truthLevel: TruthLevel,
  val sha256: String,
  val summaryAr: String,
  val summaryEn: String,
)

data class DamagedPartReview(
  val id: String,
  val partAr: String,
  val partEn: String,
  val actionAr: String,
  val actionEn: String,
  val severity: String, // minor | moderate | severe
)

data class CaseWorkshopSelection(
  val caseId: String,
  val workshopId: String,
  val repairStage: RepairStage,
  val rejectionNote: String = "",
  val rejectionPhotoCount: Int = 0,
  val updatedAt: String = "",
)

data class IntegrityCheckRow(
  val evidenceId: String,
  val verified: Boolean,
  val computedSha256: String,
  val fromDisk: Boolean,
)

object CaseLifecycle {
  val defaultRequestedShots: List<RequestedPhotoSpec> =
    listOf(
      RequestedPhotoSpec(
        id = "leftWheel",
        labelAr = "لقطة قريبة للعجلة اليسرى",
        labelEn = "Left wheel close-up",
      ),
      RequestedPhotoSpec(
        id = "vinPlate",
        labelAr = "لوحة رقم الهيكل (VIN)",
        labelEn = "VIN plate",
      ),
    )

  val approvedWorkshops: List<ApprovedWorkshop> =
    listOf(
      ApprovedWorkshop(
        id = "ws-al-jazirah",
        nameAr = "مركز عبد اللطيف جميل — العليا",
        nameEn = "Abdul Latif Jameel Center — Al Olaya",
        rating = 4.8,
        distanceKm = 3.2,
        estimatedDays = 5,
        isAgency = true,
        lat = 24.7136,
        lng = 46.6753,
        addressAr = "طريق الملك فهد، العليا، الرياض",
        addressEn = "King Fahd Rd, Al Olaya, Riyadh",
      ),
      ApprovedWorkshop(
        id = "ws-riyadh-craft",
        nameAr = "ورشة الإتقان المعتمدة للسمكرة والدهان",
        nameEn = "Al Itqan Certified Body & Paint",
        rating = 4.6,
        distanceKm = 5.4,
        estimatedDays = 4,
        isAgency = false,
        lat = 24.6911,
        lng = 46.7219,
        addressAr = "حي الملز، الرياض",
        addressEn = "Al Malaz District, Riyadh",
      ),
      ApprovedWorkshop(
        id = "ws-najd-precision",
        nameAr = "مركز نجد للصيانة المعتمدة",
        nameEn = "Najd Certified Service Hub",
        rating = 4.5,
        distanceKm = 7.8,
        estimatedDays = 6,
        isAgency = false,
        lat = 24.7524,
        lng = 46.6311,
        addressAr = "طريق الدائري الشمالي، الرياض",
        addressEn = "Northern Ring Rd, Riyadh",
      ),
    )

  val sampleReviewedParts: List<DamagedPartReview> =
    listOf(
      DamagedPartReview(
        id = "dp-1",
        partAr = "المصد الأمامي الأيمن",
        partEn = "Front-right bumper",
        actionAr = "استبدال ودهان",
        actionEn = "Replace & paint",
        severity = "moderate",
      ),
      DamagedPartReview(
        id = "dp-2",
        partAr = "الرفرف الأمامي الأيمن",
        partEn = "Front-right fender",
        actionAr = "إصلاح ودهان",
        actionEn = "Repair & paint",
        severity = "minor",
      ),
      DamagedPartReview(
        id = "dp-3",
        partAr = "المصباح الأمامي الأيمن",
        partEn = "Right headlamp assembly",
        actionAr = "استبدال",
        actionEn = "Replace",
        severity = "severe",
      ),
    )

  fun findWorkshop(id: String?): ApprovedWorkshop? =
    id?.let { key ->
      approvedWorkshops.firstOrNull { it.id == key }
        ?: WorkshopDirectory.byId(key)?.let { WorkshopDirectory.toApproved(it) }
    }

  fun needsDriverAction(state: CaseState): Boolean =
    state == CaseState.INFO_REQUESTED || state == CaseState.AWAITING_APPROVAL

  fun lifecycleStepIndex(state: CaseState): Int =
    when (state) {
      CaseState.DRAFT -> 1
      CaseState.SUBMITTED -> 2
      CaseState.ASSIGNED -> 3
      CaseState.INFO_REQUESTED -> 3
      CaseState.REVIEWED -> 4
      CaseState.DECIDED -> 5
      CaseState.IN_REPAIR -> 6
      CaseState.AWAITING_APPROVAL -> 7
      CaseState.HANDED_OVER -> 8
      CaseState.CLOSED -> 9
      CaseState.WITHDRAWN -> 9
    }

  /**
   * Produces a valid CaseMachine event sequence ending strictly in [targetState]
   * so replaying the event log always agrees with the displayed state tag.
   */
  fun buildEventsForState(
    caseId: String,
    targetState: CaseState,
    baseTimestamp: String = "2026-12-18T10:00:00Z",
  ): List<CaseEventRecord> {
    val seq = mutableListOf<CaseEventRecord>()
    fun add(event: CaseEvent, role: CaseRole, truth: TruthLevel, note: String) {
      seq.add(
        CaseEventRecord(
          id = "evt-jump-${caseId.takeLast(6)}-${seq.size + 1}",
          caseId = caseId,
          event = event,
          role = role,
          timestamp = baseTimestamp,
          truthLevel = truth,
          noteKey = note,
        )
      )
    }

    when (targetState) {
      CaseState.DRAFT -> Unit
      CaseState.WITHDRAWN -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Withdraw, CaseRole.DRIVER, TruthLevel.REPORTED, "withdrawn")
      }
      CaseState.SUBMITTED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
      }
      CaseState.ASSIGNED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
      }
      CaseState.INFO_REQUESTED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.RequestInfo, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "requestInfo:leftWheel,vinPlate")
      }
      CaseState.REVIEWED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
      }
      CaseState.DECIDED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
        add(CaseEvent.Decide(true), CaseRole.ADJUSTER, TruthLevel.OFFICIAL, "decided:8450")
      }
      CaseState.IN_REPAIR -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
        add(CaseEvent.Decide(true), CaseRole.ADJUSTER, TruthLevel.OFFICIAL, "decided:8450")
        add(CaseEvent.StartRepair, CaseRole.WORKSHOP, TruthLevel.VERIFIED, "inRepair")
      }
      CaseState.AWAITING_APPROVAL -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
        add(CaseEvent.Decide(true), CaseRole.ADJUSTER, TruthLevel.OFFICIAL, "decided:8450")
        add(CaseEvent.StartRepair, CaseRole.WORKSHOP, TruthLevel.VERIFIED, "inRepair")
        add(CaseEvent.FinishRepair, CaseRole.WORKSHOP, TruthLevel.REVIEWED, "awaitingApproval")
      }
      CaseState.HANDED_OVER -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
        add(CaseEvent.Decide(true), CaseRole.ADJUSTER, TruthLevel.OFFICIAL, "decided:8450")
        add(CaseEvent.StartRepair, CaseRole.WORKSHOP, TruthLevel.VERIFIED, "inRepair")
        add(CaseEvent.FinishRepair, CaseRole.WORKSHOP, TruthLevel.REVIEWED, "awaitingApproval")
        add(CaseEvent.ApproveRepair, CaseRole.DRIVER, TruthLevel.VERIFIED, "handedOver")
      }
      CaseState.CLOSED -> {
        add(CaseEvent.Submit, CaseRole.DRIVER, TruthLevel.REPORTED, "submitted")
        add(CaseEvent.Assign, CaseRole.OPERATIONS, TruthLevel.VERIFIED, "assigned")
        add(CaseEvent.SignDossier, CaseRole.ASSESSOR, TruthLevel.REVIEWED, "reviewed")
        add(CaseEvent.Decide(true), CaseRole.ADJUSTER, TruthLevel.OFFICIAL, "decided:8450")
        add(CaseEvent.StartRepair, CaseRole.WORKSHOP, TruthLevel.VERIFIED, "inRepair")
        add(CaseEvent.FinishRepair, CaseRole.WORKSHOP, TruthLevel.REVIEWED, "awaitingApproval")
        add(CaseEvent.ApproveRepair, CaseRole.DRIVER, TruthLevel.VERIFIED, "handedOver")
        add(CaseEvent.Close, CaseRole.OPERATIONS, TruthLevel.OFFICIAL, "closed")
      }
    }
    return seq
  }

  /**
   * Recomputes SHA-256 locally for every evidence file stored under filesDir/evidence/.
   * Virtual seeded items without backing disk files are checked for valid 64-hex SHA-256 integrity.
   */
  fun verifyLocalEvidence(items: List<EvidenceItem>, filesDir: File): List<IntegrityCheckRow> {
    val evidenceDir = File(filesDir, "evidence")
    return items.map { item ->
      val candidates =
        listOf(
          File(evidenceDir, "${item.id}.jpg"),
          File(evidenceDir, "${item.id}.m4a"),
          File(evidenceDir, "${item.id}.bin"),
        )
      val file = candidates.firstOrNull { it.exists() && it.isFile }
      if (file != null) {
        val computed = sha256Hex(file.readBytes())
        IntegrityCheckRow(
          evidenceId = item.id,
          verified = computed.equals(item.sha256, ignoreCase = true),
          computedSha256 = computed,
          fromDisk = true,
        )
      } else {
        val validHex = item.sha256.length == 64 && item.sha256.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        IntegrityCheckRow(
          evidenceId = item.id,
          verified = validHex,
          computedSha256 = item.sha256,
          fromDisk = false,
        )
      }
    }
  }
}
