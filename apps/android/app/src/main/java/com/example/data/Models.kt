package com.example.data

import com.example.domain.CaseEventRecord
import com.example.domain.CaseMachine
import com.example.domain.CaseState
import com.example.domain.EvidenceItem
import com.example.domain.EvidenceManifest
import com.example.domain.TruthLevel
import com.example.domain.buildManifest

data class Vehicle(
  val id: String,
  val makeAr: String,
  val makeEn: String,
  val modelAr: String,
  val modelEn: String,
  val year: Int,
  val colorKey: String,
  val plateAr: String,
  val plateEn: String,
  val vin: String? = null,
  val isSelected: Boolean = false,
  val truthLevel: TruthLevel = TruthLevel.VERIFIED,
)

data class DriverProfile(
  val id: String,
  val nameAr: String,
  val nameEn: String,
  val phone: String,
  val vehicleMakeModel: String,
  val vehicleYear: Int,
  val vehicleColorAr: String,
  val vehicleColorEn: String,
  val plateAr: String,
  val plateEn: String,
  val insurerAr: String,
  val insurerEn: String,
  val policyNumber: String,
  val policyType: String,
  val policyValidUntil: String,
  val truthLevel: TruthLevel = TruthLevel.VERIFIED,
)

data class TammatCase(
  val id: String,
  val referenceCode: String,
  val titleAr: String,
  val titleEn: String,
  val locationAr: String,
  val locationEn: String,
  val incidentDate: String,
  val updatedAt: String,
  val truthLevel: TruthLevel,
  val events: List<CaseEventRecord>,
  val evidence: List<EvidenceItem>,
) {
  val derivedState: CaseState
    get() = CaseMachine.replay(events)

  val manifest: EvidenceManifest
    get() = buildManifest(id, evidence)

  val isActive: Boolean
    get() = derivedState != CaseState.CLOSED && derivedState != CaseState.WITHDRAWN
}

data class NotificationItem(
  val id: String,
  val titleKey: String,
  val bodyKey: String,
  val timestamp: String,
  val isUnread: Boolean,
  val truthLevel: TruthLevel,
  val caseId: String? = null,
  val titleAr: String = "",
  val titleEn: String = "",
  val bodyAr: String = "",
  val bodyEn: String = "",
)
