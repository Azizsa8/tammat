package com.example.data

import com.example.domain.TruthLevel
import com.example.domain.sha256Hex

object SeedData {
  val driver =
    DriverProfileEntity(
      id = "drv-001",
      nameAr = "عبدالله العتيبي",
      nameEn = "Abdullah Alotaibi",
      phone = "0504821930",
      vehicleMakeModel = "Toyota Camry",
      vehicleYear = 2024,
      vehicleColorAr = "أسود",
      vehicleColorEn = "Black",
      plateAr = "أ ب ج 1234",
      plateEn = "ABJ 1234",
      insurerAr = "التعاونية",
      insurerEn = "Tawuniya",
      policyNumber = "TW-2026-884210",
      policyType = "comprehensive",
      policyValidUntil = "2027-03-31",
      truthLevel = TruthLevel.VERIFIED.wireName,
    )

  val vehicles =
    listOf(
      VehicleEntity(
        id = "veh-camry-2024",
        makeAr = "تويوتا",
        makeEn = "Toyota",
        modelAr = "كامري",
        modelEn = "Camry",
        year = 2024,
        colorKey = "black",
        plateAr = "أ ب ج 1234",
        plateEn = "ABJ 1234",
        vin = "4T1BZ1HK7RU104928",
        isSelected = true,
        truthLevel = TruthLevel.VERIFIED.wireName,
      )
    )

  val cases =
    listOf(
      CaseEntity(
        id = "case-2026-0142",
        referenceCode = "TM-2026-0142",
        titleAr = "حادث مروري — طريق الملك فهد",
        titleEn = "Road incident — King Fahd Road",
        locationAr = "طريق الملك فهد، مخرج 5، الرياض",
        locationEn = "King Fahd Road, Exit 5, Riyadh",
        incidentDate = "2026-12-17",
        updatedAt = "2026-12-18T14:20:00Z",
        truthLevel = TruthLevel.REVIEWED.wireName,
      ),
      CaseEntity(
        id = "case-2026-0098",
        referenceCode = "TM-2026-0098",
        titleAr = "حادث مروري — حي العليا",
        titleEn = "Road incident — Al Olaya District",
        locationAr = "شارع التحلية، حي العليا، الرياض",
        locationEn = "Al Tahlia Street, Al Olaya, Riyadh",
        incidentDate = "2026-09-04",
        updatedAt = "2026-09-22T11:05:00Z",
        truthLevel = TruthLevel.OFFICIAL.wireName,
      ),
    )

  val events =
    listOf(
      // Active case: draft -> submitted -> assigned
      CaseEventEntity(
        id = "evt-0142-01",
        caseId = "case-2026-0142",
        sequenceIndex = 1,
        eventName = "submit",
        approved = null,
        role = "driver",
        timestamp = "2026-12-17T16:12:00Z",
        truthLevel = TruthLevel.REPORTED.wireName,
        noteKey = "submitted",
      ),
      CaseEventEntity(
        id = "evt-0142-02",
        caseId = "case-2026-0142",
        sequenceIndex = 2,
        eventName = "assign",
        approved = null,
        role = "operations",
        timestamp = "2026-12-18T09:05:00Z",
        truthLevel = TruthLevel.VERIFIED.wireName,
        noteKey = "assigned",
      ),
      // Past closed case: full lifecycle
      CaseEventEntity(
        id = "evt-0098-01",
        caseId = "case-2026-0098",
        sequenceIndex = 1,
        eventName = "submit",
        approved = null,
        role = "driver",
        timestamp = "2026-09-04T08:40:00Z",
        truthLevel = TruthLevel.REPORTED.wireName,
        noteKey = "submitted",
      ),
      CaseEventEntity(
        id = "evt-0098-02",
        caseId = "case-2026-0098",
        sequenceIndex = 2,
        eventName = "assign",
        approved = null,
        role = "system",
        timestamp = "2026-09-04T09:00:00Z",
        truthLevel = TruthLevel.VERIFIED.wireName,
        noteKey = "assigned",
      ),
      CaseEventEntity(
        id = "evt-0098-03",
        caseId = "case-2026-0098",
        sequenceIndex = 3,
        eventName = "signDossier",
        approved = null,
        role = "assessor",
        timestamp = "2026-09-06T12:15:00Z",
        truthLevel = TruthLevel.REVIEWED.wireName,
        noteKey = "reviewed",
      ),
      CaseEventEntity(
        id = "evt-0098-04",
        caseId = "case-2026-0098",
        sequenceIndex = 4,
        eventName = "decide",
        approved = true,
        role = "adjuster",
        timestamp = "2026-09-08T10:30:00Z",
        truthLevel = TruthLevel.OFFICIAL.wireName,
        noteKey = "decided",
      ),
      CaseEventEntity(
        id = "evt-0098-05",
        caseId = "case-2026-0098",
        sequenceIndex = 5,
        eventName = "startRepair",
        approved = null,
        role = "workshop",
        timestamp = "2026-09-10T07:50:00Z",
        truthLevel = TruthLevel.VERIFIED.wireName,
        noteKey = "inRepair",
      ),
      CaseEventEntity(
        id = "evt-0098-06",
        caseId = "case-2026-0098",
        sequenceIndex = 6,
        eventName = "finishRepair",
        approved = null,
        role = "workshop",
        timestamp = "2026-09-19T15:10:00Z",
        truthLevel = TruthLevel.REVIEWED.wireName,
        noteKey = "awaitingApproval",
      ),
      CaseEventEntity(
        id = "evt-0098-07",
        caseId = "case-2026-0098",
        sequenceIndex = 7,
        eventName = "approveRepair",
        approved = null,
        role = "driver",
        timestamp = "2026-09-20T11:25:00Z",
        truthLevel = TruthLevel.REPORTED.wireName,
        noteKey = "handedOver",
      ),
      CaseEventEntity(
        id = "evt-0098-08",
        caseId = "case-2026-0098",
        sequenceIndex = 8,
        eventName = "close",
        approved = null,
        role = "operations",
        timestamp = "2026-09-22T11:05:00Z",
        truthLevel = TruthLevel.OFFICIAL.wireName,
        noteKey = "closed",
      ),
    )

  val evidence =
    listOf(
      EvidenceEntity(
        id = "ev-0142-a",
        caseId = "case-2026-0142",
        kind = "photo",
        sha256 = sha256Hex("tammat-seed-0142-front-right-bumper"),
        capturedAt = "2026-12-17T16:08:12Z",
        byteCount = 2483120L,
        labelAr = "صورة المصد الأمامي الأيمن",
        labelEn = "Front-right bumper photo",
        truthLevel = TruthLevel.REPORTED.wireName,
      ),
      EvidenceEntity(
        id = "ev-0142-b",
        caseId = "case-2026-0142",
        kind = "statement",
        sha256 = sha256Hex("tammat-seed-0142-driver-statement"),
        capturedAt = "2026-12-17T16:10:44Z",
        byteCount = 1248L,
        labelAr = "إفادة السائق المكتوبة",
        labelEn = "Driver written statement",
        truthLevel = TruthLevel.REPORTED.wireName,
      ),
      EvidenceEntity(
        id = "ev-0098-a",
        caseId = "case-2026-0098",
        kind = "document",
        sha256 = sha256Hex("tammat-seed-0098-najm-decision"),
        capturedAt = "2026-09-08T10:28:00Z",
        byteCount = 412800L,
        labelAr = "وثيقة قرار نجم",
        labelEn = "Najm decision document",
        truthLevel = TruthLevel.OFFICIAL.wireName,
      ),
      EvidenceEntity(
        id = "ev-0098-b",
        caseId = "case-2026-0098",
        kind = "photo",
        sha256 = sha256Hex("tammat-seed-0098-rear-left-quarter"),
        capturedAt = "2026-09-04T08:35:00Z",
        byteCount = 1984300L,
        labelAr = "صورة الرفرف الخلفي الأيسر",
        labelEn = "Rear-left quarter photo",
        truthLevel = TruthLevel.REVIEWED.wireName,
      ),
    )

  val notifications =
    listOf(
      NotificationEntity(
        id = "n-001",
        caseId = "case-2026-0142",
        titleAr = "تم إسناد البلاغ لمُقدِّر",
        titleEn = "Assessor assigned to case",
        bodyAr = "البلاغ TM-2026-0142 قيد المراجعة الآن من قِبل مُقدِّر معتمد.",
        bodyEn = "Case TM-2026-0142 is now under review by a licensed assessor.",
        timestamp = "2026-12-18T09:05:00Z",
        isUnread = true,
        truthLevel = TruthLevel.VERIFIED.wireName,
      ),
      NotificationEntity(
        id = "n-002",
        caseId = null,
        titleAr = "وثيقة التأمين سارية",
        titleEn = "Insurance policy active",
        bodyAr = "وثيقة التعاونية رقم TW-2026-884210 سارية حتى 2027-03-31.",
        bodyEn = "Tawuniya policy TW-2026-884210 is valid until 2027-03-31.",
        timestamp = "2026-12-10T14:22:00Z",
        isUnread = false,
        truthLevel = TruthLevel.OFFICIAL.wireName,
      ),
    )

  val messages =
    listOf(
      CaseMessageEntity(
        id = "msg-0142-1",
        caseId = "case-2026-0142",
        fromAssessor = true,
        body = "مرحبًا، تم استلام بلاغك ويجري فحص الصور والأدلة المرفقة. يمكنك مراسلتي هنا عند أي استفسار.",
        attachmentLabel = null,
        timestamp = "2026-12-18T09:10:00Z",
        isRead = true,
      ),
    )
}
