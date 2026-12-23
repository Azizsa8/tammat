package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.DriverProfile
import com.example.data.NotificationItem
import com.example.data.PreferencesRepository
import com.example.data.TammatCase
import com.example.data.TammatDatabase
import com.example.data.TammatRepository
import com.example.data.Vehicle
import com.example.domain.CaseState
import com.example.domain.TruthLevel
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CasesFilter {
  ALL,
  ACTIVE,
  NEEDS_YOU,
  CLOSED,
}

sealed interface DataLoadState {
  data object Loading : DataLoadState
  data object Ready : DataLoadState
  data class Error(val message: String) : DataLoadState
}

data class TammatUiState(
  val preferences: AppPreferences = AppPreferences(),
  val driver: DriverProfile? = null,
  val vehicles: List<Vehicle> = emptyList(),
  val cases: List<TammatCase> = emptyList(),
  val notifications: List<NotificationItem> = emptyList(),
  val filter: CasesFilter = CasesFilter.ALL,
  val loadState: DataLoadState = DataLoadState.Loading,
  val isRefreshing: Boolean = false,
  val isSavingReport: Boolean = false,
  val isOfflineFallback: Boolean = false,
  val showColdSplash: Boolean = true,
  val selectedCaseId: String? = null,
  val toastMessage: String? = null,
  val lastDraftHash: String? = null,
) {
  val selectedVehicle: Vehicle?
    get() = vehicles.firstOrNull { it.isSelected } ?: vehicles.firstOrNull()

  val unreadNotificationsCount: Int
    get() = notifications.count { it.isUnread }

  val activeCase: TammatCase?
    get() = cases.firstOrNull { it.isActive }

  val filteredCases: List<TammatCase>
    get() =
      when (filter) {
        CasesFilter.ALL -> cases
        CasesFilter.ACTIVE -> cases.filter { it.isActive }
        CasesFilter.NEEDS_YOU -> cases.filter { com.example.domain.CaseLifecycle.needsDriverAction(it.derivedState) }
        CasesFilter.CLOSED ->
          cases.filter { it.derivedState == CaseState.CLOSED || it.derivedState == CaseState.WITHDRAWN }
      }

  val selectedCase: TammatCase?
    get() = selectedCaseId?.let { id -> cases.firstOrNull { it.id == id } }
}

class TammatViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = PreferencesRepository(application)
  private val db = TammatDatabase.getInstance(application)
  private val repository = TammatRepository(db.tammatDao())

  private val _filter = MutableStateFlow(CasesFilter.ALL)
  private val _loadState = MutableStateFlow<DataLoadState>(DataLoadState.Loading)
  private val _isRefreshing = MutableStateFlow(false)
  private val _isSavingReport = MutableStateFlow(false)
  private val _isOfflineFallback = MutableStateFlow(false)
  private val _showColdSplash = MutableStateFlow(true)
  private val _selectedCaseId = MutableStateFlow<String?>(null)
  private val _toastMessage = MutableStateFlow<String?>(null)
  private val _lastDraftHash = MutableStateFlow<String?>(null)

  /** Live voice guide for the report flow (Firebase AI Logic, no key in the app). */
  val voice: com.example.voice.VoiceAgent by lazy { com.example.voice.VoiceAgent(this) }

  val preferences: StateFlow<AppPreferences> =
    prefsRepo.preferences.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppPreferences(),
    )

  private val metaFlow =
    combine(
      _filter,
      _loadState,
      _isRefreshing,
      _isSavingReport,
      _selectedCaseId,
    ) { filter, loadState, refreshing, saving, selectedId ->
      MetaSlice(filter, loadState, refreshing, saving, selectedId)
    }

  private val statusFlow =
    combine(
      _isOfflineFallback,
      _showColdSplash,
      repository.notifications,
      _toastMessage,
      _lastDraftHash,
    ) { offline, splash, notifs, toast, draftHash ->
      StatusSlice(offline, splash, notifs, toast, draftHash)
    }

  private val dataFlow =
    combine(
      repository.driverProfile,
      repository.vehicles,
      repository.cases,
    ) { driver, vehicles, cases ->
      Triple(driver, vehicles, cases)
    }

  val uiState: StateFlow<TammatUiState> =
    combine(preferences, dataFlow, metaFlow, statusFlow) { prefs, data, meta, status ->
      TammatUiState(
        preferences = prefs,
        driver = data.first,
        vehicles = data.second,
        cases = data.third,
        notifications = status.notifications,
        filter = meta.filter,
        loadState = meta.loadState,
        isRefreshing = meta.isRefreshing,
        isSavingReport = meta.isSavingReport,
        isOfflineFallback = status.isOfflineFallback,
        showColdSplash = status.showColdSplash,
        selectedCaseId = meta.selectedCaseId,
        toastMessage = status.toastMessage,
        lastDraftHash = status.lastDraftHash,
      )
    }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TammatUiState(),
      )

  init {
    viewModelScope.launch {
      // Cold-start splash: plays the drive-in once, never blocked on network
      delay(2400L)
      _showColdSplash.value = false
    }
    viewModelScope.launch {
      // Seed immediately so Room has data even if simulated network fails
      repository.ensureSeeded()
      refresh(isInitial = true)
    }
  }

  fun refresh(isInitial: Boolean = false) {
    viewModelScope.launch {
      if (isInitial) {
        _loadState.value = DataLoadState.Loading
      } else {
        _isRefreshing.value = true
      }
      try {
        repository.syncWithServer(simulateFailure = preferences.value.simulateFailureEnabled)
        _loadState.value = DataLoadState.Ready
        _isOfflineFallback.value = false
      } catch (e: Exception) {
        _loadState.value = DataLoadState.Error(e.message ?: "Simulated network error")
        _isOfflineFallback.value = true
      } finally {
        _isRefreshing.value = false
      }
    }
  }

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch { prefsRepo.setLanguage(language) }
  }

  fun toggleLanguage() {
    val next = if (preferences.value.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
    setLanguage(next)
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepo.setThemeMode(mode) }
  }

  fun setSimulateFailure(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setSimulateFailure(enabled) }
  }

  fun setCasesFilter(filter: CasesFilter) {
    _filter.value = filter
  }

  private val evaluatorSync by lazy { com.example.data.EvaluatorSync(getApplication<Application>().filesDir) }

  /**
   * After the scene, the car goes to the evaluation centre (towed or driven). The report
   * and its photos are sent there now, so the centre has the file before the car arrives.
   */
  private fun sendToEvaluationCentre(
    caseId: String,
    reference: String,
    details: com.example.domain.AccidentDetails,
    manifestRoot: String,
  ) {
    viewModelScope.launch {
      val st = uiState.value
      val ar = st.preferences.language == AppLanguage.AR
      val v = st.selectedVehicle
      val d = st.driver
      val party =
        com.example.data.EvaluatorSync.Party(
          driverName = (if (ar) d?.nameAr else d?.nameEn).orEmpty(),
          driverPhone = d?.phone.orEmpty(),
          make = v?.makeEn ?: d?.vehicleMakeModel.orEmpty(),
          model = v?.modelEn.orEmpty(),
          year = v?.year ?: d?.vehicleYear,
          color = (if (ar) d?.vehicleColorAr else d?.vehicleColorEn) ?: v?.colorKey.orEmpty(),
          plate = (if (ar) v?.plateAr ?: d?.plateAr else v?.plateEn ?: d?.plateEn).orEmpty(),
          vin = v?.vin,
        )
      val session = repository.observeCaptureSession(caseId).first()
      val evidence = repository.observeEvidenceForCase(caseId).first()
      val ok =
        runCatching {
          evaluatorSync.send(caseId, reference, manifestRoot, if (ar) "ar" else "en", party, details, session, evidence)
        }.getOrDefault(false)
      showToast(
        when {
          ok && ar -> "وصل بلاغك لمركز التقييم. الخطوة الجاية: السيارة تروح للمركز بالسطحة أو تسوقها انت."
          ok -> "Your report reached the evaluation centre. Next: the car goes there, on a tow truck or driven by you."
          ar -> "البلاغ محفوظ في جوالك، بس ما وصل لمركز التقييم. تأكد من الإنترنت وأرسله مرة ثانية."
          else -> "Your report is saved on the phone but did not reach the evaluation centre. Check your connection and send it again."
        }
      )
    }
  }

  override fun onCleared() {
    voice.stop()
    super.onCleared()
  }

  fun selectCase(caseId: String?) {
    _selectedCaseId.value = caseId
  }

  fun selectVehicle(vehicleId: String) {
    viewModelScope.launch { repository.selectVehicle(vehicleId) }
  }

  fun addVehicle(
    make: String,
    model: String,
    year: Int,
    colorKey: String,
    plateLettersAr: String,
    plateDigits: String,
    vin: String?,
    successToast: String,
  ) {
    viewModelScope.launch {
      repository.addVehicle(
        make = make,
        model = model,
        year = year,
        colorKey = colorKey,
        plateLettersAr = plateLettersAr,
        plateDigits = plateDigits,
        vin = vin,
      )
      showToast(successToast)
    }
  }

  fun markAllNotificationsRead() {
    viewModelScope.launch { repository.markAllNotificationsRead() }
  }

  fun markNotificationRead(id: String) {
    viewModelScope.launch { repository.markNotificationRead(id) }
  }

  fun setPushPromptShown(shown: Boolean) {
    viewModelScope.launch { prefsRepo.setPushPromptShown(shown) }
  }

  fun saveTriageDraft(
    triageAnswers: com.example.domain.TriageAnswers,
    onSaved: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      val plate = uiState.value.selectedVehicle?.plateEn ?: uiState.value.driver?.plateEn ?: ""
      val (caseId, hash) =
        repository.saveLocalTriageDraft(
          triageAnswers = triageAnswers,
          plateHint = plate,
        )
      _lastDraftHash.value = hash
      onSaved(caseId)
    }
  }

  fun saveReport(
    location: String,
    phone: String,
    plate: String,
    incidentDate: String,
    submitAfterSave: Boolean,
    savedToast: String,
    errorToast: String,
    existingCaseId: String? = null,
    onDone: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isSavingReport.value = true
      val result =
        repository.createLocalDraft(
          location = location.ifBlank { "Riyadh" },
          phone = phone,
          plate = plate,
          incidentDate = incidentDate,
          submitAfterSave = submitAfterSave,
          simulateFailure = preferences.value.simulateFailureEnabled,
          existingCaseId = existingCaseId,
        )
      _isSavingReport.value = false
      result
        .onSuccess { (_, hash) ->
          _lastDraftHash.value = hash
          _isOfflineFallback.value = false
          showToast(savedToast)
          onDone()
        }
        .onFailure {
          _isOfflineFallback.value = true
          showToast(errorToast)
        }
    }
  }

  fun addSampleEvidence(caseId: String, toastMessage: String, errorToast: String) {
    viewModelScope.launch {
      val result =
        repository.appendLocalStatementEvidence(
          caseId = caseId,
          textPayload = "Driver follow-up verification note",
          simulateFailure = preferences.value.simulateFailureEnabled,
        )
      result
        .onSuccess {
          _isOfflineFallback.value = false
          showToast(toastMessage)
        }
        .onFailure {
          _isOfflineFallback.value = true
          showToast(errorToast)
        }
    }
  }

  fun observeCaptureSession(caseId: String): kotlinx.coroutines.flow.Flow<com.example.domain.CaptureSession> =
    repository.observeCaptureSession(caseId)

  suspend fun saveCapturedPhoto(
    caseId: String,
    slotId: String,
    jpegBytes: ByteArray,
    labelAr: String,
    labelEn: String,
    damage: Boolean = false,
  ): Result<Pair<String, String>> =
    repository.saveCapturedPhoto(
      filesDir = getApplication<Application>().filesDir,
      caseId = caseId,
      slotId = slotId,
      jpegBytes = jpegBytes,
      labelAr = labelAr,
      labelEn = labelEn,
      damage = damage,
    )

  fun skipCaptureSlot(caseId: String, slotId: String, reason: com.example.domain.SkipReason) {
    viewModelScope.launch { repository.skipCaptureSlot(caseId, slotId, reason) }
  }

  fun setCaptureSlotDamage(caseId: String, slotId: String, damage: Boolean) {
    viewModelScope.launch { repository.setCaptureSlotDamage(caseId, slotId, damage) }
  }

  fun retakeCaptureSlot(caseId: String, slotId: String) {
    viewModelScope.launch { repository.retakeCaptureSlot(caseId, slotId) }
  }

  suspend fun loadOrInitReportDetails(caseId: String): com.example.domain.AccidentDetails =
    repository.loadOrInitReportDetails(caseId)

  fun saveReportDetails(details: com.example.domain.AccidentDetails) {
    viewModelScope.launch {
      val hash = repository.saveReportDetails(details)
      _lastDraftHash.value = hash
    }
  }

  suspend fun getOtherPlatePhotoPath(caseId: String): String? =
    repository.getOtherPlatePhotoPath(caseId)

  suspend fun saveVoiceNoteEvidence(
    caseId: String,
    audioFile: java.io.File,
    durationSec: Int,
  ): Result<Pair<String, String>> =
    repository.saveVoiceNoteEvidence(
      filesDir = getApplication<Application>().filesDir,
      caseId = caseId,
      audioFile = audioFile,
      durationSec = durationSec,
    )

  fun observeEvidenceForCase(caseId: String): kotlinx.coroutines.flow.Flow<List<com.example.domain.EvidenceItem>> =
    repository.observeEvidenceForCase(caseId)

  suspend fun submitReportCase(
    caseId: String,
    reference: String,
    details: com.example.domain.AccidentDetails,
    manifestRootSha256: String,
  ) {
    repository.submitReportCase(caseId, reference, details, manifestRootSha256)
    sendToEvaluationCentre(caseId, reference, details, manifestRootSha256)
  }

  fun observeMessagesForCase(caseId: String): kotlinx.coroutines.flow.Flow<List<com.example.domain.CaseMessage>> =
    repository.observeMessagesForCase(caseId)

  fun observeWorkshopSelection(caseId: String): kotlinx.coroutines.flow.Flow<com.example.domain.CaseWorkshopSelection?> =
    repository.observeWorkshopSelection(caseId)

  fun provideRequestedInfo(caseId: String, toastMessage: String) {
    viewModelScope.launch {
      val ok = repository.provideRequestedInfo(caseId)
      if (ok) showToast(toastMessage)
    }
  }

  fun chooseWorkshopAndStartRepair(
    caseId: String,
    workshop: com.example.domain.ApprovedWorkshop,
    toastMessage: String,
  ) {
    viewModelScope.launch {
      val ok = repository.chooseWorkshopAndStartRepair(caseId, workshop)
      if (ok) showToast(toastMessage)
    }
  }

  fun approveRepair(caseId: String, toastMessage: String) {
    viewModelScope.launch {
      val ok = repository.approveRepair(caseId)
      if (ok) showToast(toastMessage)
    }
  }

  fun rejectRepair(caseId: String, note: String, photoCount: Int, toastMessage: String) {
    viewModelScope.launch {
      val ok = repository.rejectRepair(caseId, note, photoCount)
      if (ok) showToast(toastMessage)
    }
  }

  fun sendAssessorMessage(caseId: String, body: String, attachmentLabel: String?) {
    if (body.isBlank() && attachmentLabel.isNullOrBlank()) return
    viewModelScope.launch {
      repository.sendMessage(caseId, body.ifBlank { attachmentLabel.orEmpty() }, attachmentLabel)
      delay(1600L)
      repository.appendAssessorMockReply(caseId, preferences.value.language == AppLanguage.AR)
    }
  }

  fun jumpCaseToState(caseId: String, targetState: CaseState, toastMessage: String) {
    viewModelScope.launch {
      repository.jumpCaseToState(caseId, targetState)
      _selectedCaseId.value = caseId
      showToast(toastMessage)
    }
  }

  suspend fun verifyEvidenceIntegrity(items: List<com.example.domain.EvidenceItem>): List<com.example.domain.IntegrityCheckRow> =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      com.example.domain.CaseLifecycle.verifyLocalEvidence(
        items = items,
        filesDir = getApplication<Application>().filesDir,
      )
    }

  fun resetLocalData(doneToast: String, errorToast: String) {
    viewModelScope.launch {
      _isRefreshing.value = true
      val result =
        repository.resetLocalSeed(simulateFailure = preferences.value.simulateFailureEnabled)
      _isRefreshing.value = false
      result
        .onSuccess {
          _loadState.value = DataLoadState.Ready
          _isOfflineFallback.value = false
          _selectedCaseId.value = null
          clearNajm()
          showToast(doneToast)
        }
        .onFailure {
          _isOfflineFallback.value = true
          showToast(errorToast)
        }
    }
  }

  fun showToast(message: String) {
    _toastMessage.update { message }
    viewModelScope.launch {
      delay(2600L)
      if (_toastMessage.value == message) {
        _toastMessage.value = null
      }
    }
  }

  // ---------- Najm-issued accidents ----------
  // The driver does not report: a Najm officer issues the report and this phone picks it up by
  // plate number plus full VIN. Reports live in app-private files, apart from the Room cases.

  private val najmClient = com.example.data.NajmClient(application.noBackupFilesDir)
  private val _najmReports = MutableStateFlow<List<com.example.data.NajmReport>>(emptyList())
  val najmReports: StateFlow<List<com.example.data.NajmReport>> = _najmReports
  private var najmPolling = false

  init {
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { _najmReports.value = najmClient.stored() }
  }

  /** Cars this phone can ask Najm about. A car without a full 17-character VIN is never sent. */
  val najmReadyCars: Int
    get() = uiState.value.vehicles.count { com.example.data.NajmClient.vinOf(it.vin).length == 17 }

  /** Asks the server once. New reports are saved, shown on Home and announced with a notification. */
  fun pollNajm(onFresh: (List<com.example.data.NajmReport>) -> Unit = {}) {
    if (najmPolling) return
    najmPolling = true
    viewModelScope.launch {
      try {
        val cars =
          repository.vehicles.first().mapNotNull { v ->
            val vin = com.example.data.NajmClient.vinOf(v.vin)
            val (letters, digits) = com.example.data.NajmClient.splitPlate(v.plateEn.ifBlank { v.plateAr })
            if (vin.length == 17 && letters.isNotEmpty() && digits.isNotEmpty())
              com.example.data.NajmClient.Car(letters, digits, vin)
            else null
          }
        when (val r = najmClient.poll(cars)) {
          is com.example.data.NajmClient.PollResult.Ok ->
            if (r.fresh.isNotEmpty()) {
              _najmReports.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { najmClient.stored() }
              onFresh(r.fresh)
            }
          else -> Unit
        }
      } finally {
        najmPolling = false
      }
    }
  }

  /** Set when the driver taps a Najm notification; the app shell opens the report and clears it. */
  val pendingNajm = MutableStateFlow<String?>(null)

  fun openNajmFromNotification(accidentId: String) {
    if (Regex("^acc-[a-f0-9]{24}$").matches(accidentId)) pendingNajm.value = accidentId
  }

  fun consumePendingNajm() {
    pendingNajm.value = null
  }

  /** Reset: Najm reports, photos and the device key go, and their notifications are withdrawn. */
  private fun clearNajm() {
    val app = getApplication<Application>()
    val ids = _najmReports.value.map { it.accidentId }
    _najmReports.value = emptyList()
    pendingNajm.value = null
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { najmClient.clear() }
    val nm = androidx.core.app.NotificationManagerCompat.from(app)
    ids.forEach { runCatching { nm.cancel(it.hashCode()) } }
  }

  fun markNajmSeen(accidentId: String) {
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
      najmClient.markSeen(accidentId)
      _najmReports.value = najmClient.stored()
    }
  }

  suspend fun najmPhoto(report: com.example.data.NajmReport, photoId: String, maxSide: Int): android.graphics.Bitmap? =
    najmClient.photo(report, photoId, maxSide)

  private data class MetaSlice(
    val filter: CasesFilter,
    val loadState: DataLoadState,
    val isRefreshing: Boolean,
    val isSavingReport: Boolean,
    val selectedCaseId: String?,
  )

  private data class StatusSlice(
    val isOfflineFallback: Boolean,
    val showColdSplash: Boolean,
    val notifications: List<NotificationItem>,
    val toastMessage: String?,
    val lastDraftHash: String?,
  )
}
