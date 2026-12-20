package com.example.features.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.DamageEstimateItem
import com.example.ai.SummaryDrafter
import com.example.domain.AccidentDetails
import com.example.domain.CapturePlan
import com.example.domain.CaptureSlot
import com.example.domain.CaseState
import com.example.domain.SaudiInsurers
import com.example.domain.ShotStatus
import com.example.domain.SkipReason
import com.example.domain.Submission
import com.example.domain.SubmissionBlocker
import com.example.domain.SubmissionException
import com.example.domain.SubmissionResult
import com.example.domain.TruthLevel
import com.example.domain.buildManifest
import com.example.features.capture.captureShotLabel
import com.example.features.capture.loadThumbnailBitmap
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.i18n.AppLanguage
import com.example.i18n.TammatStrings
import com.example.ui.TammatViewModel
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StepBar
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatCheckbox
import com.example.ui.components.TammatDivider
import com.example.ui.components.TextAction
import com.example.ui.components.TopBar
import com.example.ui.components.TruthTag
import com.example.ui.theme.CameraOverlayColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ReportReviewScreen(
  caseId: String,
  viewModel: TammatViewModel,
  onBack: () -> Unit,
  onContinuePhotos: (String) -> Unit,
  onEditDetails: (String) -> Unit,
  onSubmitted: (caseId: String, reference: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val scope = rememberCoroutineScope()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val isArabic = uiState.preferences.language == AppLanguage.AR

  val session by
    remember(caseId) { viewModel.observeCaptureSession(caseId) }
      .collectAsStateWithLifecycle(initialValue = CapturePlan.newSession(caseId))
  val evidenceItems by
    remember(caseId) { viewModel.observeEvidenceForCase(caseId) }
      .collectAsStateWithLifecycle(initialValue = emptyList())

  var details by remember(caseId) { mutableStateOf(AccidentDetails(caseId = caseId)) }
  var detailsLoaded by remember(caseId) { mutableStateOf(false) }
  LaunchedEffect(caseId) {
    details = viewModel.loadOrInitReportDetails(caseId)
    detailsLoaded = true
  }

  var confirmed by remember { mutableStateOf(false) }
  var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

  var isEstimatingDamage by remember { mutableStateOf(false) }
  var damageItems by remember { mutableStateOf<List<DamageEstimateItem>?>(null) }
  var damageError by remember { mutableStateOf<String?>(null) }

  var pendingSubmission by remember { mutableStateOf<SubmissionResult?>(null) }

  val colorKey = uiState.selectedVehicle?.colorKey ?: "black"
  val capturedSlots = remember(session) { session.slots.filter { it.status is ShotStatus.Captured } }
  val skippedSlots = remember(session) { session.slots.filter { it.status is ShotStatus.Skipped } }
  val blockers =
    remember(session, details, confirmed) {
      Submission.blockers(session = session, details = details, confirmed = confirmed)
    }
  val canSubmit = detailsLoaded && blockers.isEmpty()
  val manifest =
    remember(caseId, evidenceItems) {
      if (evidenceItems.isNotEmpty()) buildManifest(caseId, evidenceItems) else null
    }

  val caseState =
    uiState.cases.firstOrNull { it.id == caseId }?.derivedState ?: CaseState.DRAFT

  // Active uploading overlay
  val activeSubmission = pendingSubmission
  if (activeSubmission != null) {
    SubmittingOverlay(
      totalPhotos = capturedSlots.size,
      simulateFailure = uiState.preferences.simulateFailureEnabled,
      onUploadComplete = {
        scope.launch {
          viewModel.submitReportCase(
            caseId = caseId,
            reference = activeSubmission.reference,
            details = details,
            manifestRootSha256 = activeSubmission.manifest.rootSha256,
          )
          pendingSubmission = null
          onSubmitted(caseId, activeSubmission.reference)
        }
      },
      onCancelBack = { pendingSubmission = null },
    )
    return
  }

  // Full-screen pinch-zoom & swipe viewer
  val openIndex = viewerStartIndex
  if (openIndex != null && capturedSlots.isNotEmpty()) {
    ReviewPhotoViewer(
      photos = capturedSlots,
      initialIndex = openIndex,
      onDismiss = { viewerStartIndex = null },
    )
    return
  }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isDesktop = maxWidth >= 840.dp
    val gridCols = if (isDesktop) 5 else 3

    Column(modifier = Modifier.fillMaxSize().widthIn(max = 960.dp)) {
      TopBar(
        title = s.reviewTitle,
        subtitle = s.reviewSubtitle,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "review_back_button",
          )
        },
      )

      Column(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TammatTheme.spacing.lg)
            .padding(bottom = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
      ) {
        // 1. Summary Card: top-down car with status pins, big count, StepBar, skipped count
        TammatCard(testTag = "review_summary_card") {
          BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            contentAlignment = Alignment.Center,
          ) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

            Car3D(
              colorKey = colorKey,
              view = CarView.TOP_DOWN,
              interactive = false,
              modifier = Modifier.fillMaxSize(),
            )

            session.slots.forEach { slot ->
              val physicalX = slot.spec.zoneX * (wPx * 0.34f)
              val offsetX = if (isRtl) -physicalX else physicalX
              val offsetY = slot.spec.zoneY * (hPx * 0.38f)
              val status = slot.status
              val (ringSoft, pinColor, icon) =
                when {
                  status is ShotStatus.Captured && status.damage ->
                    Triple(c.dangerSoft, c.danger, Icons.Rounded.PriorityHigh)
                  status is ShotStatus.Captured ->
                    Triple(c.successSoft, c.success, Icons.Rounded.Check)
                  status is ShotStatus.Skipped ->
                    Triple(c.warningSoft, c.warning, Icons.Rounded.WarningAmber)
                  else ->
                    Triple(c.surfaceSunken, c.ink3, Icons.Rounded.PhotoCamera)
                }

              Box(
                modifier =
                  Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(c.raisedHi, ringSoft)))
                    .border(BorderStroke(1.dp, pinColor), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = captureShotLabel(slot.spec.id, s),
                  tint = pinColor,
                  modifier = Modifier.size(13.dp),
                )
              }
            }
          }

          Spacer(Modifier.height(TammatTheme.spacing.md))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.Bottom) {
              Text(
                text = capturedSlots.size.toString(),
                style = TammatTheme.type.display,
                color = c.ink,
              )
              Spacer(Modifier.width(TammatTheme.spacing.xs))
              Text(
                text = s.reviewPhotosCountSuffix(capturedSlots.size, session.slots.size),
                style = TammatTheme.type.body,
                color = c.ink2,
                modifier = Modifier.padding(bottom = 4.dp),
              )
            }
            if (skippedSlots.isNotEmpty()) {
              Tag(
                text = s.reviewSkippedCount(skippedSlots.size),
                tone = TagTone.WARNING,
              )
            }
          }

          Spacer(Modifier.height(TammatTheme.spacing.sm))
          StepBar(currentStep = capturedSlots.size, totalSteps = session.slots.size)
        }

        // 2. Pending / Actionable Blockers Warning-Soft Card
        val nonConfirmBlockers = blockers.filter { it !is SubmissionBlocker.NotConfirmed }
        if (detailsLoaded && nonConfirmBlockers.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(TammatTheme.radius.card),
            color = c.warningSoft,
            border = BorderStroke(1.dp, c.warning.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("review_blockers_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.md),
              verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
            ) {
              nonConfirmBlockers.forEach { blocker ->
                when (blocker) {
                  is SubmissionBlocker.ShotsPending -> {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
                    ) {
                      Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = c.warning,
                        modifier = Modifier.size(20.dp),
                      )
                      Text(
                        text = s.reviewPendingBanner(blocker.shotIds.size),
                        style = TammatTheme.type.headline,
                        color = c.ink,
                        modifier = Modifier.weight(1f),
                      )
                    }
                    TextAction(
                      text = s.reviewContinuePhotos,
                      onClick = { onContinuePhotos(caseId) },
                      testTag = "review_continue_photos_button",
                    )
                  }
                  SubmissionBlocker.NoPhotos -> {
                    Text(
                      text = s.reviewNoPhotosBlocker,
                      style = TammatTheme.type.body,
                      color = c.ink,
                    )
                    TextAction(
                      text = s.reviewContinuePhotos,
                      onClick = { onContinuePhotos(caseId) },
                      testTag = "review_add_first_photo_button",
                    )
                  }
                  is SubmissionBlocker.MissingRequiredDetails -> {
                    Text(
                      text = s.reviewMissingDetailsBlocker,
                      style = TammatTheme.type.body,
                      color = c.ink,
                    )
                    TextAction(
                      text = s.reviewEditAction,
                      onClick = {
                        viewModel.saveReportDetails(details.copy(currentStep = 1))
                        onEditDetails(caseId)
                      },
                      testTag = "review_fix_details_button",
                    )
                  }
                  SubmissionBlocker.NotConfirmed -> Unit
                }
              }
            }
          }
        }

        // 3. Photos Grid (3 cols phone / 5 cols desktop)
        if (capturedSlots.isNotEmpty()) {
          TammatCard(testTag = "review_photos_card") {
            Text(text = s.reviewPhotosSection, style = TammatTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(TammatTheme.spacing.md))
            val rows = capturedSlots.chunked(gridCols)
            Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
              rows.forEachIndexed { rowIdx, rowSlots ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
                ) {
                  rowSlots.forEachIndexed { colIdx, slot ->
                    val globalIndex = rowIdx * gridCols + colIdx
                    ReviewPhotoTile(
                      slot = slot,
                      label = captureShotLabel(slot.spec.id, s),
                      onOpen = { viewerStartIndex = globalIndex },
                      onRetake = {
                        viewModel.retakeCaptureSlot(caseId, slot.spec.id)
                        onContinuePhotos(caseId)
                      },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  repeat(gridCols - rowSlots.size) {
                    Spacer(Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }

        // 4. Skipped Photos Card
        if (skippedSlots.isNotEmpty()) {
          TammatCard(testTag = "review_skipped_card") {
            Text(text = s.reviewSkippedSection, style = TammatTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(TammatTheme.spacing.xxs))
            Text(text = s.reviewSkippedNote, style = TammatTheme.type.caption, color = c.ink2)
            Spacer(Modifier.height(TammatTheme.spacing.sm))
            skippedSlots.forEachIndexed { idx, slot ->
              val reason = (slot.status as? ShotStatus.Skipped)?.reason
              val reasonText =
                when (reason) {
                  SkipReason.UNSAFE -> s.captureSkipUnsafe
                  SkipReason.BLOCKED -> s.captureSkipBlocked
                  SkipReason.NOT_APPLICABLE, null -> s.captureSkipNotApplicable
                }
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = captureShotLabel(slot.spec.id, s),
                  style = TammatTheme.type.body,
                  color = c.ink,
                  modifier = Modifier.weight(1f),
                )
                Tag(text = reasonText, tone = TagTone.WARNING)
              }
              if (idx < skippedSlots.lastIndex) TammatDivider()
            }
          }
        }

        // 5. Details Summary Card with Edit links & TruthLevel tags
        TammatCard(testTag = "review_details_card") {
          Text(text = s.reviewDetailsSection, style = TammatTheme.type.headline, color = c.ink)
          Spacer(Modifier.height(TammatTheme.spacing.sm))

          val verified = details.otherDriver.verifiedFields
          val editStep: (Int) -> Unit = { stepNum ->
            viewModel.saveReportDetails(details.copy(currentStep = stepNum))
            onEditDetails(caseId)
          }

          ReviewDetailSection(
            title = s.detailsStepWhenWhere,
            value =
              listOf(details.whenWhere.dateTime, details.whenWhere.address)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { "—" },
            level = TruthLevel.REPORTED,
            editLabel = s.reviewEditAction,
            onEdit = { editStep(1) },
            testTag = "review_edit_step_1",
          )
          TammatDivider()

          val otherVehicleSummary =
            when {
              details.otherVehicle.involved == false -> s.triageNo
              details.otherVehicle.hitAndRun -> s.detailsHitAndRunTitle
              details.otherVehicle.involved == true ->
                listOf(
                  details.otherVehicle.plateLatin,
                  details.otherVehicle.make,
                  details.otherVehicle.model,
                )
                  .filter { it.isNotBlank() }
                  .joinToString(" · ")
                  .ifBlank { s.triageYes }
              else -> "—"
            }
          ReviewDetailSection(
            title = s.detailsStepOtherVehicle,
            value = otherVehicleSummary,
            level = if ("plate" in verified) TruthLevel.VERIFIED else TruthLevel.REPORTED,
            editLabel = s.reviewEditAction,
            onEdit = { editStep(2) },
            testTag = "review_edit_step_2",
          )
          TammatDivider()

          val insurerObj = SaudiInsurers.findById(details.otherDriver.insurerId)
          val insurerName = if (isArabic) insurerObj?.nameAr else insurerObj?.nameEn
          val driverSummary =
            if (details.otherVehicle.involved == false || details.otherVehicle.hitAndRun) {
              "—"
            } else {
              listOfNotNull(
                details.otherDriver.name.ifBlank { null },
                details.otherDriver.mobile.ifBlank { null },
                insurerName,
              ).joinToString(" · ").ifBlank { "—" }
            }
          val driverVerified =
            "name" in verified || "mobile" in verified || "insurer" in verified
          ReviewDetailSection(
            title = s.detailsStepOtherDriver,
            value = driverSummary,
            level = if (driverVerified) TruthLevel.VERIFIED else TruthLevel.REPORTED,
            editLabel = s.reviewEditAction,
            onEdit = { editStep(3) },
            testTag = "review_edit_step_3",
          )
          TammatDivider()

          ReviewDetailSection(
            title = s.detailsStepWhatHappened,
            value =
              details.happened.statementText.ifBlank {
                details.happened.aiDraftText.orEmpty().ifBlank { "—" }
              },
            level = TruthLevel.REPORTED,
            editLabel = s.reviewEditAction,
            onEdit = { editStep(4) },
            testTag = "review_edit_step_4",
          )
          TammatDivider()

          val peopleText =
            buildString {
              append("${details.people.ownPassengers}")
              if (details.otherVehicle.involved == true && !details.otherVehicle.hitAndRun) {
                append(" / ${details.people.otherPassengers}")
              }
              if (details.people.witnesses.isNotEmpty()) {
                append(" · ${details.people.witnesses.size}")
              }
            }
          ReviewDetailSection(
            title = s.detailsStepPeople,
            value = peopleText,
            level = TruthLevel.REPORTED,
            editLabel = s.reviewEditAction,
            onEdit = { editStep(5) },
            testTag = "review_edit_step_5",
          )
        }

        // 6. Evidence Fingerprint Card
        TammatCard(testTag = "review_fingerprint_card") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
          ) {
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(c.successSoft),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Rounded.Lock,
                contentDescription = s.reviewFingerprintTitle,
                tint = c.success,
                modifier = Modifier.size(22.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(text = s.reviewFingerprintTitle, style = TammatTheme.type.headline, color = c.ink)
              Spacer(Modifier.height(TammatTheme.spacing.xxs))
              Text(
                text =
                  manifest?.let { Submission.formatFingerprintGroups(it.rootSha256) }
                    ?: "0000 0000 0000 0000",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 1.sp,
                color = c.ink,
              )
            }
          }
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Text(text = s.reviewFingerprintBody, style = TammatTheme.type.caption, color = c.ink2)
        }

        // 7. Optional Suggested Damage Notes (Gemini — NO prices ever)
        TammatCard(testTag = "review_damage_estimate_card") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
            ) {
              Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = c.ink2,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = s.reviewDamageEstimateTitle,
                style = TammatTheme.type.headline,
                color = c.ink,
              )
            }
            TruthTag(level = TruthLevel.SUGGESTED)
          }

          Spacer(Modifier.height(TammatTheme.spacing.sm))

          if (damageItems == null) {
            SecondaryButton(
              text = if (isEstimatingDamage) s.reviewDamageEstimateLoading else s.reviewDamageEstimateButton,
              loading = isEstimatingDamage,
              enabled = !isEstimatingDamage && capturedSlots.isNotEmpty(),
              onClick = {
                isEstimatingDamage = true
                damageError = null
                scope.launch {
                  val targetSlots =
                    capturedSlots
                      .filter { it.status is ShotStatus.Captured && it.status.damage }
                      .ifEmpty {
                        capturedSlots.filter { it.spec.id == "damageCloseUp" }.ifEmpty { capturedSlots }
                      }
                      .take(4)
                  val bitmaps =
                    withContext(Dispatchers.IO) {
                      targetSlots.mapNotNull { loadThumbnailBitmap(it.localFilePath, maxDim = 960) }
                    }
                  if (bitmaps.isEmpty()) {
                    isEstimatingDamage = false
                    damageError = s.reviewDamageEstimateEmpty
                    return@launch
                  }
                  val res = SummaryDrafter.estimateVisibleDamage(bitmaps = bitmaps, isArabic = isArabic)
                  isEstimatingDamage = false
                  res
                    .onSuccess { items -> damageItems = items }
                    .onFailure { err ->
                      damageError = err.message ?: s.errorNetworkMessage
                    }
                }
              },
              testTag = "review_damage_estimate_button",
            )
          } else {
            val list = damageItems.orEmpty()
            if (list.isEmpty()) {
              Text(
                text = s.reviewDamageEstimateEmpty,
                style = TammatTheme.type.body,
                color = c.ink2,
              )
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
                list.forEach { item ->
                  val (sevLabel, sevTone) =
                    when (item.severity) {
                      "severe" -> s.reviewDamageSeveritySevere to TagTone.DANGER
                      "moderate" -> s.reviewDamageSeverityModerate to TagTone.WARNING
                      else -> s.reviewDamageSeverityMinor to TagTone.NEUTRAL
                    }
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.xxs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = item.part,
                      style = TammatTheme.type.body,
                      color = c.ink,
                      modifier = Modifier.weight(1f),
                    )
                    Tag(text = sevLabel, tone = sevTone)
                  }
                }
              }
            }
            Spacer(Modifier.height(TammatTheme.spacing.xs))
            Text(
              text = s.reviewDamageEstimateNote,
              style = TammatTheme.type.micro,
              color = c.ink2,
            )
          }

          if (!damageError.isNullOrBlank()) {
            Spacer(Modifier.height(TammatTheme.spacing.xs))
            Text(
              text = damageError.orEmpty(),
              style = TammatTheme.type.caption,
              color = c.danger,
            )
          }
          if (damageItems == null) {
            Spacer(Modifier.height(TammatTheme.spacing.xs))
            Text(
              text = s.reviewDamageEstimateNote,
              style = TammatTheme.type.micro,
              color = c.ink2,
            )
          }
        }

        // 8. Confirmation Checkbox Card
        TammatCard(testTag = "review_confirm_card") {
          TammatCheckbox(
            checked = confirmed,
            onCheckedChange = { confirmed = it },
            label = s.reviewConfirmLabel,
            testTag = "review_confirm_checkbox",
          )
          Text(
            text = s.reviewConfirmSubtext,
            style = TammatTheme.type.caption,
            color = c.ink2,
            modifier = Modifier.padding(start = TammatTheme.spacing.xl),
          )
        }
      }

      // Sticky Bottom Submit Bar
      Surface(
        color = c.surface,
        border = BorderStroke(TammatTheme.sizes.strokeThin, c.line),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.md),
        ) {
          PrimaryButton(
            text = s.reviewSubmitButton,
            leadingIcon = Icons.AutoMirrored.Rounded.Send,
            enabled = canSubmit,
            modifier = Modifier.alpha(if (canSubmit) 1f else 0.35f),
            onClick = {
              try {
                val result =
                  Submission.submit(
                    caseId = caseId,
                    currentState = caseState,
                    session = session,
                    details = details,
                    evidenceItems = evidenceItems,
                    confirmed = confirmed,
                  )
                pendingSubmission = result
              } catch (e: SubmissionException.MissingEvidence) {
                viewModel.showToast(e.message ?: s.errorDataSafe)
              } catch (e: SubmissionException.Blocked) {
                viewModel.showToast(s.reviewMissingDetailsBlocker)
              }
            },
            testTag = "review_submit_button",
          )
        }
      }
    }
  }
}

@Composable
private fun ReviewPhotoTile(
  slot: CaptureSlot,
  label: String,
  onOpen: () -> Unit,
  onRetake: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val bmp = remember(slot.localFilePath) { loadThumbnailBitmap(slot.localFilePath, maxDim = 320) }
  val isDamage = (slot.status as? ShotStatus.Captured)?.damage == true
  val shape = RoundedCornerShape(TammatTheme.radius.control)

  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        .clip(shape)
        .background(c.surfaceSunken)
        .border(BorderStroke(1.dp, c.line), shape)
        .clickable(onClick = onOpen)
        .testTag("review_photo_${slot.spec.id}"),
  ) {
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = label,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Damage indicator dot (top-start)
    if (isDamage) {
      Box(
        modifier =
          Modifier.align(Alignment.TopStart)
            .padding(6.dp)
            .size(10.dp)
            .clip(CircleShape)
            .background(c.danger)
            .border(BorderStroke(1.5.dp, c.surface), CircleShape),
      )
    }

    // Retake button (top-end) with 48dp min touch target
    Box(
      modifier =
        Modifier.align(Alignment.TopEnd)
          .minimumInteractiveComponentSize()
          .size(28.dp)
          .clip(CircleShape)
          .background(CameraOverlayColors.glassPill)
          .clickable(onClick = onRetake)
          .testTag("review_retake_${slot.spec.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Rounded.Refresh,
        contentDescription = s.captureRetake,
        tint = CameraOverlayColors.onGlass,
        modifier = Modifier.size(14.dp),
      )
    }

    // Shot name pill (bottom)
    Surface(
      shape = RoundedCornerShape(TammatTheme.radius.chip),
      color = CameraOverlayColors.glassPill,
      modifier =
        Modifier.align(Alignment.BottomStart)
          .padding(6.dp),
    ) {
      Text(
        text = label,
        style = TammatTheme.type.micro,
        color = CameraOverlayColors.onGlass,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun ReviewDetailSection(
  title: String,
  value: String,
  level: TruthLevel,
  editLabel: String,
  onEdit: () -> Unit,
  testTag: String,
) {
  val c = TammatTheme.colors
  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
        modifier = Modifier.weight(1f),
      ) {
        Text(text = title, style = TammatTheme.type.caption, color = c.ink2)
        TruthTag(level = level)
      }
      TextAction(text = editLabel, onClick = onEdit, testTag = testTag)
    }
    Text(
      text = value,
      style = TammatTheme.type.body,
      color = c.ink,
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
