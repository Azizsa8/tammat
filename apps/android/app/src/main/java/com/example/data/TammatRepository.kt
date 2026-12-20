package com.example.data

import com.example.domain.ApprovedWorkshop
import com.example.domain.CaseEvent
import com.example.domain.CaseEventRecord
import com.example.domain.CaseLifecycle
import com.example.domain.CaseMachine
import com.example.domain.CaseMessage
import com.example.domain.CaseRole
import com.example.domain.CaseState
import com.example.domain.CaseWorkshopSelection
import com.example.domain.EvidenceItem
import com.example.domain.EvidenceKind
import com.example.domain.RepairStage
import com.example.domain.SaudiPlate
import com.example.domain.TruthLevel
import com.example.domain.sha256Hex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class TammatRepository(
  private val dao: TammatDao,
  private val mockApi: MockTammatApi = MockTammatApi(),
) {
  val driverProfile: Flow<DriverProfile?> =
    dao.observeDriverProfile().map { entity -> entity?.toDomain() }.flowOn(Dispatchers.IO)

  val vehicles: Flow<List<Vehicle>> =
    dao.observeVehicles().map { list -> list.map { it.toDomain() } }.flowOn(Dispatchers.IO)

  val cases: Flow<List<TammatCase>> =
    combine(
      dao.observeCases(),
      dao.observeAllEvents(),
      dao.observeAllEvidence(),
    ) { caseEntities, eventEntities, evidenceEntities ->
      val eventsByCase = eventEntities.groupBy { it.caseId }
      val evidenceByCase = evidenceEntities.groupBy { it.caseId }
      caseEntities.map { c ->
        val domainEvents =
          eventsByCase[c.id].orEmpty().sortedBy { it.sequenceIndex }.map { it.toDomain() }
        val domainEvidence = evidenceByCase[c.id].orEmpty().map { it.toDomain() }
        TammatCase(
          id = c.id,
          referenceCode = c.referenceCode,
          titleAr = c.titleAr,
          titleEn = c.titleEn,
          locationAr = c.locationAr,
          locationEn = c.locationEn,
          incidentDate = c.incidentDate,
          updatedAt = c.updatedAt,
          truthLevel = truthFromWire(c.truthLevel),
          events = domainEvents,
          evidence = domainEvidence,
        )
      }
    }
      .flowOn(Dispatchers.IO)

  val notifications: Flow<List<NotificationItem>> =
    dao.observeNotifications()
      .map { rows -> rows.map { it.toDomain() } }
      .flowOn(Dispatchers.IO)

  suspend fun ensureSeeded() =
    withContext(Dispatchers.IO) {
      if (dao.getDriverProfileOnce() == null) {
        dao.upsertDriverProfile(SeedData.driver)
      }
      if (dao.countVehicles() == 0) {
        dao.upsertVehicles(SeedData.vehicles)
      }
      if (dao.countCases() == 0) {
        dao.upsertCases(SeedData.cases)
        dao.upsertEvents(SeedData.events)
        dao.upsertEvidence(SeedData.evidence)
      }
      if (dao.countNotifications() == 0) {
        dao.upsertNotifications(SeedData.notifications)
      }
      if (dao.countMessagesForCase("case-2026-0142") == 0) {
        SeedData.messages.forEach { dao.upsertMessage(it) }
      }
    }

  suspend fun syncWithServer(simulateFailure: Boolean) {
    mockApi.execute(failureToggleEnabled = simulateFailure) {
      ensureSeeded()
    }
  }

  suspend fun selectVehicle(vehicleId: String) =
    withContext(Dispatchers.IO) {
      dao.selectVehicle(vehicleId)
    }

  suspend fun addVehicle(
    make: String,
    model: String,
    year: Int,
    colorKey: String,
    plateLettersAr: String,
    plateDigits: String,
    vin: String?,
  ): Vehicle =
    withContext(Dispatchers.IO) {
      val id = "veh-${UUID.randomUUID().toString().take(8)}"
      val cleanPlateAr = SaudiPlate.formatArabicPlate(plateLettersAr, plateDigits)
      val cleanPlateEn = SaudiPlate.formatLatinPlate(plateLettersAr, plateDigits)
      val entity =
        VehicleEntity(
          id = id,
          makeAr = make.trim(),
          makeEn = make.trim(),
          modelAr = model.trim(),
          modelEn = model.trim(),
          year = year,
          colorKey = colorKey,
          plateAr = cleanPlateAr,
          plateEn = cleanPlateEn,
          vin = vin?.trim()?.takeIf { it.isNotEmpty() },
          isSelected = true,
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      dao.upsertVehicle(entity)
      dao.selectVehicle(id)
      entity.toDomain()
    }

  suspend fun saveLocalTriageDraft(
    triageAnswers: com.example.domain.TriageAnswers,
    plateHint: String,
    existingCaseId: String? = null,
  ): Pair<String, String> =
    withContext(Dispatchers.IO) {
      val timestamp = nowIsoUtc()
      val shortId = UUID.randomUUID().toString().take(8)
      val caseId = existingCaseId ?: "case-draft-$shortId"
      val refCode = "TM-2026-${caseId.takeLast(4).uppercase(Locale.US)}"
      val payload = "${triageAnswers.canonicalPayload()}|plate=$plateHint|at=$timestamp"
      val digest = sha256Hex(payload)

      dao.upsertCase(
        CaseEntity(
          id = caseId,
          referenceCode = refCode,
          titleAr = "مسودة بلاغ — فحص السلامة",
          titleEn = "Report draft — safety triage",
          locationAr = "لم يُحدد الموقع بعد",
          locationEn = "Location pending",
          incidentDate = timestamp.take(10),
          updatedAt = timestamp,
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      dao.upsertEvidenceItem(
        EvidenceEntity(
          id = "ev-triage-${caseId.takeLast(8)}",
          caseId = caseId,
          kind = EvidenceKind.STATEMENT.wireName,
          sha256 = digest,
          capturedAt = timestamp,
          byteCount = payload.toByteArray(Charsets.UTF_8).size.toLong(),
          labelAr = "فحص السلامة الأولي (مُبلَّغ عنه)",
          labelEn = "Initial safety triage (Reported)",
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      caseId to digest
    }

  suspend fun createLocalDraft(
    location: String,
    phone: String,
    plate: String,
    incidentDate: String,
    submitAfterSave: Boolean,
    simulateFailure: Boolean,
    existingCaseId: String? = null,
  ): Result<Pair<String, String>> {
    val timestamp = nowIsoUtc()
    val shortId = UUID.randomUUID().toString().take(8)
    val caseId = existingCaseId ?: "case-$shortId"
    val refCode = "TM-2026-${caseId.takeLast(4).uppercase(Locale.US)}"
    val statementText = "location=$location|phone=$phone|plate=$plate|date=$incidentDate|at=$timestamp"
    val statementHash = sha256Hex(statementText)

    withContext(Dispatchers.IO) {
      dao.upsertCase(
        CaseEntity(
          id = caseId,
          referenceCode = refCode,
          titleAr = "بلاغ حادث — $location",
          titleEn = "Incident report — $location",
          locationAr = location,
          locationEn = location,
          incidentDate = incidentDate,
          updatedAt = timestamp,
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      dao.upsertEvidenceItem(
        EvidenceEntity(
          id = "ev-$shortId-01",
          caseId = caseId,
          kind = EvidenceKind.STATEMENT.wireName,
          sha256 = statementHash,
          capturedAt = timestamp,
          byteCount = statementText.toByteArray(Charsets.UTF_8).size.toLong(),
          labelAr = "بيان البلاغ الأولي",
          labelEn = "Initial report statement",
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      if (submitAfterSave) {
        dao.upsertEvent(
          CaseEventEntity(
            id = "evt-$shortId-01",
            caseId = caseId,
            sequenceIndex = 1,
            eventName = CaseEvent.Submit.eventName,
            approved = null,
            role = CaseRole.DRIVER.wireName,
            timestamp = timestamp,
            truthLevel = TruthLevel.REPORTED.wireName,
            noteKey = "submitted",
          )
        )
      }
    }

    return try {
      mockApi.execute(failureToggleEnabled = simulateFailure) { caseId to statementHash }
      Result.success(caseId to statementHash)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun appendLocalStatementEvidence(
    caseId: String,
    textPayload: String,
    simulateFailure: Boolean,
  ): Result<String> {
    val timestamp = nowIsoUtc()
    val shortId = UUID.randomUUID().toString().take(8)
    val bytes = "$caseId|$timestamp|$textPayload".toByteArray(Charsets.UTF_8)
    val digest = sha256Hex(bytes)

    withContext(Dispatchers.IO) {
      dao.upsertEvidenceItem(
        EvidenceEntity(
          id = "ev-$shortId",
          caseId = caseId,
          kind = EvidenceKind.STATEMENT.wireName,
          sha256 = digest,
          capturedAt = timestamp,
          byteCount = bytes.size.toLong(),
          labelAr = "إفادة إضافية محفوظة محلياً",
          labelEn = "Additional local statement",
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
    }

    return try {
      mockApi.execute(failureToggleEnabled = simulateFailure) { digest }
      Result.success(digest)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun observeCaptureSession(caseId: String): Flow<com.example.domain.CaptureSession> =
    dao.observeCaptureSlots(caseId)
      .map { rows ->
        val bySlot = rows.associateBy { it.slotId }
        val slots =
          com.example.domain.CapturePlan.shots.map { spec ->
            val row = bySlot[spec.id]
            val status =
              when (row?.status) {
                "captured" ->
                  com.example.domain.ShotStatus.Captured(
                    evidenceId = row.evidenceId.orEmpty(),
                    damage = row.damage,
                  )
                "skipped" ->
                  com.example.domain.ShotStatus.Skipped(
                    com.example.domain.SkipReason.entries.firstOrNull { it.wireName == row.skipReason }
                      ?: com.example.domain.SkipReason.NOT_APPLICABLE
                  )
                else -> com.example.domain.ShotStatus.Pending
              }
            com.example.domain.CaptureSlot(
              spec = spec,
              status = status,
              localFilePath = row?.localFilePath,
            )
          }
        val firstPending = slots.indexOfFirst { it.status is com.example.domain.ShotStatus.Pending }
        com.example.domain.CaptureSession(
          caseId = caseId,
          slots = slots,
          currentIndex = if (firstPending >= 0) firstPending else 0,
        )
      }
      .flowOn(Dispatchers.IO)

  suspend fun saveCapturedPhoto(
    filesDir: java.io.File,
    caseId: String,
    slotId: String,
    jpegBytes: ByteArray,
    labelAr: String,
    labelEn: String,
    damage: Boolean = false,
  ): Result<Pair<String, String>> =
    runCatching {
      withContext(Dispatchers.IO) {
        val timestamp = nowIsoUtc()
        val evidenceId = "ev-photo-${UUID.randomUUID().toString().take(8)}"
        val digest = sha256Hex(jpegBytes)
        val dir = java.io.File(filesDir, "evidence").apply { mkdirs() }
        val outFile = java.io.File(dir, "$evidenceId.jpg")
        outFile.writeBytes(jpegBytes)

        dao.upsertEvidenceItem(
          EvidenceEntity(
            id = evidenceId,
            caseId = caseId,
            kind = EvidenceKind.PHOTO.wireName,
            sha256 = digest,
            capturedAt = timestamp,
            byteCount = jpegBytes.size.toLong(),
            labelAr = labelAr,
            labelEn = labelEn,
            truthLevel = TruthLevel.REPORTED.wireName,
          )
        )
        dao.upsertCaptureSlot(
          CaptureSlotEntity(
            caseId = caseId,
            slotId = slotId,
            status = "captured",
            evidenceId = evidenceId,
            damage = damage,
            skipReason = null,
            localFilePath = outFile.absolutePath,
            updatedAt = timestamp,
          )
        )
        evidenceId to outFile.absolutePath
      }
    }

  suspend fun skipCaptureSlot(
    caseId: String,
    slotId: String,
    reason: com.example.domain.SkipReason,
  ) =
    withContext(Dispatchers.IO) {
      dao.upsertCaptureSlot(
        CaptureSlotEntity(
          caseId = caseId,
          slotId = slotId,
          status = "skipped",
          evidenceId = null,
          damage = false,
          skipReason = reason.wireName,
          localFilePath = null,
          updatedAt = nowIsoUtc(),
        )
      )
    }

  suspend fun setCaptureSlotDamage(
    caseId: String,
    slotId: String,
    damage: Boolean,
  ) =
    withContext(Dispatchers.IO) {
      val existing = dao.getCaptureSlotsOnce(caseId).firstOrNull { it.slotId == slotId } ?: return@withContext
      dao.upsertCaptureSlot(existing.copy(damage = damage, updatedAt = nowIsoUtc()))
    }

  suspend fun retakeCaptureSlot(caseId: String, slotId: String) =
    withContext(Dispatchers.IO) {
      // Evidence item remains untouched in evidence_items log; only the active slot reopens
      dao.deleteCaptureSlot(caseId, slotId)
    }

  fun observeReportDetails(caseId: String): Flow<com.example.domain.AccidentDetails?> =
    dao.observeReportDetails(caseId)
      .map { row -> row?.let { AccidentDetailsCodec.decode(it.payloadJson) } }
      .flowOn(Dispatchers.IO)

  suspend fun loadOrInitReportDetails(caseId: String): com.example.domain.AccidentDetails =
    withContext(Dispatchers.IO) {
      val existing = dao.getReportDetailsOnce(caseId)
      if (existing != null) {
        AccidentDetailsCodec.decode(existing.payloadJson)?.let { return@withContext it }
      }
      val firstPhotoAt = dao.getFirstPhotoEvidence(caseId)?.capturedAt
      val formattedDateTime =
        if (!firstPhotoAt.isNullOrBlank() && firstPhotoAt.length >= 16) {
          firstPhotoAt.take(10) + " " + firstPhotoAt.substring(11, 16)
        } else {
          nowIsoUtc().let { it.take(10) + " " + it.substring(11, 16) }
        }
      com.example.domain.AccidentDetails(
        caseId = caseId,
        currentStep = 1,
        whenWhere = com.example.domain.WhenWhereDetails(dateTime = formattedDateTime),
        updatedAt = nowIsoUtc(),
      )
    }

  suspend fun saveReportDetails(details: com.example.domain.AccidentDetails): String =
    withContext(Dispatchers.IO) {
      val ts = nowIsoUtc()
      val stamped = details.copy(updatedAt = ts)
      val json = AccidentDetailsCodec.encode(stamped)
      val digest = sha256Hex(json)
      dao.upsertReportDetails(
        ReportDetailsEntity(
          caseId = details.caseId,
          currentStep = details.currentStep,
          payloadJson = json,
          sha256 = digest,
          updatedAt = ts,
        )
      )
      dao.upsertEvidenceItem(
        EvidenceEntity(
          id = "ev-details-${details.caseId.takeLast(8)}",
          caseId = details.caseId,
          kind = EvidenceKind.STATEMENT.wireName,
          sha256 = digest,
          capturedAt = ts,
          byteCount = json.toByteArray(Charsets.UTF_8).size.toLong(),
          labelAr = "تفاصيل الحادث (مُبلَّغ عنه)",
          labelEn = "Accident details (Reported)",
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      digest
    }

  suspend fun getOtherPlatePhotoPath(caseId: String): String? =
    withContext(Dispatchers.IO) { dao.getOtherPlatePhotoPath(caseId) }

  suspend fun saveVoiceNoteEvidence(
    filesDir: java.io.File,
    caseId: String,
    audioFile: java.io.File,
    durationSec: Int,
  ): Result<Pair<String, String>> =
    runCatching {
      withContext(Dispatchers.IO) {
        val bytes = audioFile.readBytes()
        val digest = sha256Hex(bytes)
        val ts = nowIsoUtc()
        val evId = "ev-audio-${UUID.randomUUID().toString().take(8)}"
        val dir = java.io.File(filesDir, "evidence").apply { mkdirs() }
        val permanent = java.io.File(dir, "$evId.m4a")
        if (audioFile.absolutePath != permanent.absolutePath) {
          audioFile.copyTo(permanent, overwrite = true)
          audioFile.delete()
        }
        dao.upsertEvidenceItem(
          EvidenceEntity(
            id = evId,
            caseId = caseId,
            kind = EvidenceKind.AUDIO.wireName,
            sha256 = digest,
            capturedAt = ts,
            byteCount = bytes.size.toLong(),
            labelAr = "تسجيل صوتي (${durationSec} ثانية)",
            labelEn = "Voice statement (${durationSec}s)",
            truthLevel = TruthLevel.REPORTED.wireName,
          )
        )
        permanent.absolutePath to digest
      }
    }

  fun observeEvidenceForCase(caseId: String): Flow<List<EvidenceItem>> =
    dao.observeAllEvidence()
      .map { items -> items.filter { it.caseId == caseId }.map { it.toDomain() } }
      .flowOn(Dispatchers.IO)

  suspend fun getCaseOnce(caseId: String): TammatCase? =
    withContext(Dispatchers.IO) {
      val events = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }.map { it.toDomain() }
      if (events.isEmpty()) return@withContext null
      TammatCase(
        id = caseId,
        referenceCode = "",
        titleAr = "",
        titleEn = "",
        locationAr = "",
        locationEn = "",
        incidentDate = "",
        updatedAt = "",
        truthLevel = TruthLevel.REPORTED,
        events = events,
        evidence = emptyList(),
      )
    }

  fun observeMessagesForCase(caseId: String): Flow<List<CaseMessage>> =
    dao.observeMessagesForCase(caseId)
      .map { rows -> rows.map { it.toDomain() } }
      .flowOn(Dispatchers.IO)

  fun observeWorkshopSelection(caseId: String): Flow<CaseWorkshopSelection?> =
    dao.observeWorkshopSelection(caseId)
      .map { row -> row?.toDomain() }
      .flowOn(Dispatchers.IO)

  suspend fun markAllNotificationsRead() =
    withContext(Dispatchers.IO) { dao.markAllNotificationsRead() }

  suspend fun markNotificationRead(id: String) =
    withContext(Dispatchers.IO) { dao.markNotificationRead(id) }

  private suspend fun appendNotification(
    caseId: String?,
    titleAr: String,
    titleEn: String,
    bodyAr: String,
    bodyEn: String,
    truthLevel: TruthLevel,
  ) {
    dao.upsertNotification(
      NotificationEntity(
        id = "n-${UUID.randomUUID().toString().take(8)}",
        caseId = caseId,
        titleAr = titleAr,
        titleEn = titleEn,
        bodyAr = bodyAr,
        bodyEn = bodyEn,
        timestamp = nowIsoUtc(),
        isUnread = true,
        truthLevel = truthLevel.wireName,
      )
    )
  }

  private suspend fun appendCaseEventChecked(
    caseId: String,
    event: CaseEvent,
    role: CaseRole,
    truthLevel: TruthLevel,
    noteKey: String,
  ): CaseState =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      val currentState = CaseMachine.replay(existing.map { it.toDomain() })
      val nextState = CaseMachine.next(currentState, event, role)
      val ts = nowIsoUtc()
      dao.upsertEvent(
        CaseEventEntity(
          id = "evt-${event.eventName}-${UUID.randomUUID().toString().take(6)}",
          caseId = caseId,
          sequenceIndex = existing.size + 1,
          eventName = event.eventName,
          approved = (event as? CaseEvent.Decide)?.approved,
          role = role.wireName,
          timestamp = ts,
          truthLevel = truthLevel.wireName,
          noteKey = noteKey,
        )
      )
      nextState
    }

  suspend fun submitReportCase(
    caseId: String,
    reference: String,
    details: com.example.domain.AccidentDetails,
    manifestRootSha256: String,
  ) =
    withContext(Dispatchers.IO) {
      val ts = nowIsoUtc()
      val addr = details.whenWhere.address.ifBlank { "Riyadh" }
      dao.upsertCase(
        CaseEntity(
          id = caseId,
          referenceCode = reference,
          titleAr = "بلاغ حادث — $addr",
          titleEn = "Incident report — $addr",
          locationAr = addr,
          locationEn = addr,
          incidentDate = details.whenWhere.dateTime.take(10).ifBlank { ts.take(10) },
          updatedAt = ts,
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      val existingEvents = dao.getEventsForCase(caseId)
      val alreadySubmitted = existingEvents.any { it.eventName == CaseEvent.Submit.eventName }
      if (!alreadySubmitted) {
        dao.upsertEvent(
          CaseEventEntity(
            id = "evt-submit-${caseId.takeLast(8)}",
            caseId = caseId,
            sequenceIndex = existingEvents.size + 1,
            eventName = CaseEvent.Submit.eventName,
            approved = null,
            role = CaseRole.DRIVER.wireName,
            timestamp = ts,
            truthLevel = TruthLevel.REPORTED.wireName,
            noteKey = "submitted:$manifestRootSha256",
          )
        )
        appendNotification(
          caseId = caseId,
          titleAr = "تم إرسال البلاغ",
          titleEn = "Report sent",
          bodyAr = "تم استلام البلاغ $reference بنجاح.",
          bodyEn = "Report $reference has been received.",
          truthLevel = TruthLevel.REPORTED,
        )
      }
    }

  suspend fun triggerSimulatedAssessorInfoRequest(caseId: String): Boolean =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      if (existing.isEmpty()) return@withContext false
      val state = CaseMachine.replay(existing.map { it.toDomain() })
      if (state == CaseState.SUBMITTED) {
        appendCaseEventChecked(
          caseId = caseId,
          event = CaseEvent.Assign,
          role = CaseRole.OPERATIONS,
          truthLevel = TruthLevel.VERIFIED,
          noteKey = "assigned",
        )
        appendCaseEventChecked(
          caseId = caseId,
          event = CaseEvent.RequestInfo,
          role = CaseRole.ASSESSOR,
          truthLevel = TruthLevel.REVIEWED,
          noteKey = "requestInfo:leftWheel,vinPlate",
        )
        appendNotification(
          caseId = caseId,
          titleAr = "طلب صور إضافية",
          titleEn = "Additional photos requested",
          bodyAr = "يطلب المُقدِّر صورتين إضافيتين: لقطة قريبة للعجلة اليسرى ولوحة رقم الهيكل.",
          bodyEn = "The assessor needs 2 more photos: left wheel close-up and VIN plate.",
          truthLevel = TruthLevel.REVIEWED,
        )
        return@withContext true
      }
      if (state == CaseState.ASSIGNED) {
        appendCaseEventChecked(
          caseId = caseId,
          event = CaseEvent.RequestInfo,
          role = CaseRole.ASSESSOR,
          truthLevel = TruthLevel.REVIEWED,
          noteKey = "requestInfo:leftWheel,vinPlate",
        )
        appendNotification(
          caseId = caseId,
          titleAr = "طلب صور إضافية",
          titleEn = "Additional photos requested",
          bodyAr = "يطلب المُقدِّر صورتين إضافيتين: لقطة قريبة للعجلة اليسرى ولوحة رقم الهيكل.",
          bodyEn = "The assessor needs 2 more photos: left wheel close-up and VIN plate.",
          truthLevel = TruthLevel.REVIEWED,
        )
        return@withContext true
      }
      false
    }

  suspend fun provideRequestedInfo(caseId: String): Boolean =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      if (existing.isEmpty()) return@withContext false
      val state = CaseMachine.replay(existing.map { it.toDomain() })
      if (state != CaseState.INFO_REQUESTED) return@withContext false
      appendCaseEventChecked(
        caseId = caseId,
        event = CaseEvent.ProvideInfo,
        role = CaseRole.DRIVER,
        truthLevel = TruthLevel.REPORTED,
        noteKey = "provideInfo:leftWheel,vinPlate",
      )
      appendNotification(
        caseId = caseId,
        titleAr = "تم إرسال الصور الإضافية",
        titleEn = "Requested photos sent",
        bodyAr = "وصلت الصور للمُقدِّر واستؤنفت المراجعة.",
        bodyEn = "Your extra photos reached the assessor and review resumed.",
        truthLevel = TruthLevel.VERIFIED,
      )
      true
    }

  suspend fun chooseWorkshopAndStartRepair(caseId: String, workshop: ApprovedWorkshop): Boolean =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      if (existing.isEmpty()) return@withContext false
      val state = CaseMachine.replay(existing.map { it.toDomain() })
      if (state != CaseState.DECIDED) return@withContext false
      val ts = nowIsoUtc()
      dao.upsertWorkshopSelection(
        CaseWorkshopEntity(
          caseId = caseId,
          workshopId = workshop.id,
          repairStage = RepairStage.RECEIVED.wireName,
          rejectionNote = "",
          rejectionPhotoCount = 0,
          updatedAt = ts,
        )
      )
      appendCaseEventChecked(
        caseId = caseId,
        event = CaseEvent.StartRepair,
        role = CaseRole.WORKSHOP,
        truthLevel = TruthLevel.VERIFIED,
        noteKey = "workshop:${workshop.id}",
      )
      appendNotification(
        caseId = caseId,
        titleAr = "بدء الإصلاح",
        titleEn = "Repair started",
        bodyAr = "تم اختيار ${workshop.nameAr} واستُلمت المركبة.",
        bodyEn = "${workshop.nameEn} selected and vehicle intake scheduled.",
        truthLevel = TruthLevel.VERIFIED,
      )
      true
    }

  suspend fun approveRepair(caseId: String): Boolean =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      if (existing.isEmpty()) return@withContext false
      val state = CaseMachine.replay(existing.map { it.toDomain() })
      if (state != CaseState.AWAITING_APPROVAL) return@withContext false
      appendCaseEventChecked(
        caseId = caseId,
        event = CaseEvent.ApproveRepair,
        role = CaseRole.DRIVER,
        truthLevel = TruthLevel.VERIFIED,
        noteKey = "handedOver",
      )
      appendNotification(
        caseId = caseId,
        titleAr = "تم اعتماد الإصلاح والاستلام",
        titleEn = "Repair approved & handed over",
        bodyAr = "تم تسجيل استلامك للمركبة بنجاح.",
        bodyEn = "Your vehicle handover confirmation has been recorded.",
        truthLevel = TruthLevel.VERIFIED,
      )
      true
    }

  suspend fun rejectRepair(caseId: String, note: String, photoCount: Int): Boolean =
    withContext(Dispatchers.IO) {
      val existing = dao.getEventsForCase(caseId).sortedBy { it.sequenceIndex }
      if (existing.isEmpty()) return@withContext false
      val state = CaseMachine.replay(existing.map { it.toDomain() })
      if (state != CaseState.AWAITING_APPROVAL) return@withContext false
      val ts = nowIsoUtc()
      val existingWs = dao.getWorkshopSelectionOnce(caseId)
      dao.upsertWorkshopSelection(
        CaseWorkshopEntity(
          caseId = caseId,
          workshopId = existingWs?.workshopId ?: CaseLifecycle.approvedWorkshops.first().id,
          repairStage = RepairStage.QUALITY_CHECK.wireName,
          rejectionNote = note,
          rejectionPhotoCount = photoCount,
          updatedAt = ts,
        )
      )
      dao.upsertEvidenceItem(
        EvidenceEntity(
          id = "ev-reject-${UUID.randomUUID().toString().take(8)}",
          caseId = caseId,
          kind = EvidenceKind.STATEMENT.wireName,
          sha256 = sha256Hex("rejectRepair|$caseId|$note|$ts"),
          capturedAt = ts,
          byteCount = note.toByteArray(Charsets.UTF_8).size.toLong(),
          labelAr = "ملاحظة إعادة فحص الإصلاح",
          labelEn = "Repair re-inspection note",
          truthLevel = TruthLevel.REPORTED.wireName,
        )
      )
      appendCaseEventChecked(
        caseId = caseId,
        event = CaseEvent.RejectRepair,
        role = CaseRole.DRIVER,
        truthLevel = TruthLevel.REPORTED,
        noteKey = "rejectRepair",
      )
      appendNotification(
        caseId = caseId,
        titleAr = "تم طلب مراجعة الإصلاح",
        titleEn = "Repair re-check requested",
        bodyAr = "أُعيدت المركبة للورشة لمعالجة ملاحظاتك.",
        bodyEn = "The workshop was notified to review your notes before handover.",
        truthLevel = TruthLevel.REPORTED,
      )
      true
    }

  suspend fun sendMessage(
    caseId: String,
    body: String,
    attachmentLabel: String?,
  ): CaseMessage =
    withContext(Dispatchers.IO) {
      val msg =
        CaseMessageEntity(
          id = "msg-${UUID.randomUUID().toString().take(8)}",
          caseId = caseId,
          fromAssessor = false,
          body = body.trim(),
          attachmentLabel = attachmentLabel,
          timestamp = nowIsoUtc(),
          isRead = true,
        )
      dao.upsertMessage(msg)
      msg.toDomain()
    }

  suspend fun appendAssessorMockReply(caseId: String, isArabic: Boolean) =
    withContext(Dispatchers.IO) {
      val reply =
        if (isArabic) {
          "شكرًا لك، تم استلام رسالتك وإرفاقها بملف البلاغ. سأتواصل معك فور تحديث الحالة."
        } else {
          "Thank you, your message has been added to the case file. I will update you as soon as the review progresses."
        }
      dao.upsertMessage(
        CaseMessageEntity(
          id = "msg-assessor-${UUID.randomUUID().toString().take(8)}",
          caseId = caseId,
          fromAssessor = true,
          body = reply,
          attachmentLabel = null,
          timestamp = nowIsoUtc(),
          isRead = true,
        )
      )
    }

  suspend fun jumpCaseToState(caseId: String, targetState: CaseState) =
    withContext(Dispatchers.IO) {
      val ts = nowIsoUtc()
      val newEvents = CaseLifecycle.buildEventsForState(caseId, targetState, ts)
      dao.deleteEventsForCase(caseId)
      newEvents.forEachIndexed { idx, rec ->
        dao.upsertEvent(
          CaseEventEntity(
            id = rec.id,
            caseId = caseId,
            sequenceIndex = idx + 1,
            eventName = rec.event.eventName,
            approved = (rec.event as? CaseEvent.Decide)?.approved,
            role = rec.role.wireName,
            timestamp = rec.timestamp,
            truthLevel = rec.truthLevel.wireName,
            noteKey = rec.noteKey,
          )
        )
      }
      if (targetState == CaseState.IN_REPAIR || targetState == CaseState.AWAITING_APPROVAL) {
        val existingWs = dao.getWorkshopSelectionOnce(caseId)
        val stage =
          if (targetState == CaseState.AWAITING_APPROVAL) RepairStage.READY
          else RepairStage.REPAIR
        dao.upsertWorkshopSelection(
          CaseWorkshopEntity(
            caseId = caseId,
            workshopId = existingWs?.workshopId ?: CaseLifecycle.approvedWorkshops.first().id,
            repairStage = stage.wireName,
            rejectionNote = existingWs?.rejectionNote.orEmpty(),
            rejectionPhotoCount = existingWs?.rejectionPhotoCount ?: 0,
            updatedAt = ts,
          )
        )
      }
      appendNotification(
        caseId = caseId,
        titleAr = "تحديث حالة البلاغ",
        titleEn = "Case state updated",
        bodyAr = "الحالة الحالية: ${targetState.wireName}.",
        bodyEn = "Current state: ${targetState.wireName}.",
        truthLevel = TruthLevel.VERIFIED,
      )
    }

  suspend fun resetLocalSeed(simulateFailure: Boolean): Result<Unit> =
    try {
      mockApi.execute(failureToggleEnabled = simulateFailure) {
        withContext(Dispatchers.IO) {
          dao.clearWorkshops()
          dao.clearMessages()
          dao.clearNotifications()
          dao.clearReportDetails()
          dao.clearCaptureSlots()
          dao.clearEvents()
          dao.clearEvidence()
          dao.clearCases()
          dao.clearVehicles()
          dao.clearProfiles()
          dao.upsertDriverProfile(SeedData.driver)
          dao.upsertVehicles(SeedData.vehicles)
          dao.upsertCases(SeedData.cases)
          dao.upsertEvents(SeedData.events)
          dao.upsertEvidence(SeedData.evidence)
          dao.upsertNotifications(SeedData.notifications)
          SeedData.messages.forEach { dao.upsertMessage(it) }
        }
      }
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }

  private fun VehicleEntity.toDomain(): Vehicle =
    Vehicle(
      id = id,
      makeAr = makeAr,
      makeEn = makeEn,
      modelAr = modelAr,
      modelEn = modelEn,
      year = year,
      colorKey = colorKey,
      plateAr = plateAr,
      plateEn = plateEn,
      vin = vin,
      isSelected = isSelected,
      truthLevel = truthFromWire(truthLevel),
    )

  private fun DriverProfileEntity.toDomain(): DriverProfile =
    DriverProfile(
      id = id,
      nameAr = nameAr,
      nameEn = nameEn,
      phone = phone,
      vehicleMakeModel = vehicleMakeModel,
      vehicleYear = vehicleYear,
      vehicleColorAr = vehicleColorAr,
      vehicleColorEn = vehicleColorEn,
      plateAr = plateAr,
      plateEn = plateEn,
      insurerAr = insurerAr,
      insurerEn = insurerEn,
      policyNumber = policyNumber,
      policyType = policyType,
      policyValidUntil = policyValidUntil,
      truthLevel = truthFromWire(truthLevel),
    )

  private fun CaseEventEntity.toDomain(): CaseEventRecord =
    CaseEventRecord(
      id = id,
      caseId = caseId,
      event = CaseMachine.eventFromWire(eventName, approved),
      role = CaseMachine.roleFromWire(role),
      timestamp = timestamp,
      truthLevel = truthFromWire(truthLevel),
      noteKey = noteKey,
    )

  private fun EvidenceEntity.toDomain(): EvidenceItem =
    EvidenceItem(
      id = id,
      kind = EvidenceKind.entries.firstOrNull { it.wireName == kind } ?: EvidenceKind.STATEMENT,
      sha256 = sha256,
      capturedAt = capturedAt,
      byteCount = byteCount,
      labelAr = labelAr,
      labelEn = labelEn,
      truthLevel = truthFromWire(truthLevel),
    )

  private fun truthFromWire(wire: String): TruthLevel =
    TruthLevel.entries.firstOrNull { it.wireName == wire } ?: TruthLevel.REPORTED

  private fun NotificationEntity.toDomain(): NotificationItem =
    NotificationItem(
      id = id,
      titleKey = caseId ?: id,
      bodyKey = caseId ?: id,
      timestamp = timestamp,
      isUnread = isUnread,
      truthLevel = truthFromWire(truthLevel),
      caseId = caseId,
      titleAr = titleAr,
      titleEn = titleEn,
      bodyAr = bodyAr,
      bodyEn = bodyEn,
    )

  private fun CaseMessageEntity.toDomain(): CaseMessage =
    CaseMessage(
      id = id,
      caseId = caseId,
      fromAssessor = fromAssessor,
      body = body,
      attachmentLabel = attachmentLabel,
      timestamp = timestamp,
      isRead = isRead,
    )

  private fun CaseWorkshopEntity.toDomain(): CaseWorkshopSelection =
    CaseWorkshopSelection(
      caseId = caseId,
      workshopId = workshopId,
      repairStage = RepairStage.entries.firstOrNull { it.wireName == repairStage } ?: RepairStage.RECEIVED,
      rejectionNote = rejectionNote,
      rejectionPhotoCount = rejectionPhotoCount,
      updatedAt = updatedAt,
    )

  private fun nowIsoUtc(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date())
  }
}
