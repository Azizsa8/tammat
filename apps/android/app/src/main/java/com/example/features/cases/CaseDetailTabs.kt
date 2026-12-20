package com.example.features.cases

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TammatCase
import com.example.domain.ApprovedWorkshop
import com.example.domain.CaseEvent
import com.example.domain.CaseLifecycle
import com.example.domain.CaseState
import com.example.domain.CaseWorkshopSelection
import com.example.domain.RepairStage
import com.example.domain.TruthLevel
import com.example.features.capture.loadThumbnailBitmap
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.i18n.TammatStrings
import com.example.ui.components.FieldKind
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatDivider
import com.example.ui.components.TammatField
import com.example.ui.components.TammatSheet
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme

private fun eventTitle(event: CaseEvent, s: TammatStrings): String =
  when (event) {
    CaseEvent.Submit -> s.caseEventSubmitted
    CaseEvent.Assign -> s.caseEventAssigned
    CaseEvent.RequestInfo -> s.stateInfoRequested
    CaseEvent.ProvideInfo -> s.infoReqCompleteSend
    CaseEvent.SignDossier -> s.caseEventReviewed
    is CaseEvent.Decide -> s.caseEventDecided
    CaseEvent.StartRepair -> s.caseEventInRepair
    CaseEvent.FinishRepair -> s.caseEventAwaitingApproval
    CaseEvent.ApproveRepair -> s.caseEventHandedOver
    CaseEvent.RejectRepair -> s.approvalRejectSheetTitle
    CaseEvent.Close -> s.caseEventClosed
    CaseEvent.Withdraw -> s.stateWithdrawn
  }

private fun repairStageLabel(stage: RepairStage, s: TammatStrings): String =
  when (stage) {
    RepairStage.RECEIVED -> s.repairStageReceived
    RepairStage.INSPECTION -> s.repairStageInspection
    RepairStage.PARTS_ORDERED -> s.repairStagePartsOrdered
    RepairStage.REPAIR -> s.repairStageRepair
    RepairStage.PAINT -> s.repairStagePaint
    RepairStage.QUALITY_CHECK -> s.repairStageQualityCheck
    RepairStage.READY -> s.repairStageReady
  }

@Composable
fun CaseTimelineTab(
  tammatCase: TammatCase,
  vehicleColorKey: String,
  workshopSelection: CaseWorkshopSelection?,
  beforePhotoPath: String?,
  isArabic: Boolean,
  useDialogForSheet: Boolean,
  onOpenRequestedCamera: () -> Unit,
  onChooseWorkshop: (ApprovedWorkshop) -> Unit,
  onApproveRepair: () -> Unit,
  onRejectRepair: (String, Int) -> Unit,
  onOpenDocuments: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val derived = tammatCase.derivedState

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    // 1. State-specific actionable card at top of Timeline
    when (derived) {
      CaseState.INFO_REQUESTED -> {
        InfoRequestCard(onOpenCamera = onOpenRequestedCamera)
      }
      CaseState.REVIEWED -> {
        AssessmentResultCard(
          decided = false,
          isArabic = isArabic,
          onOpenDocuments = onOpenDocuments,
        )
      }
      CaseState.DECIDED -> {
        AssessmentResultCard(
          decided = true,
          isArabic = isArabic,
          onOpenDocuments = onOpenDocuments,
        )
        WorkshopChoiceCard(
          isArabic = isArabic,
          onChooseWorkshop = onChooseWorkshop,
        )
      }
      CaseState.IN_REPAIR -> {
        RepairProgressCard(
          selection = workshopSelection,
          vehicleColorKey = vehicleColorKey,
          beforePhotoPath = beforePhotoPath,
          isArabic = isArabic,
        )
      }
      CaseState.AWAITING_APPROVAL -> {
        RepairApprovalCard(
          vehicleColorKey = vehicleColorKey,
          beforePhotoPath = beforePhotoPath,
          useDialogForSheet = useDialogForSheet,
          onApprove = onApproveRepair,
          onReject = onRejectRepair,
        )
      }
      else -> Unit
    }

    // 2. Vertical lifecycle event log strictly from CaseMachine replay
    TammatCard(testTag = "case_timeline_card") {
      Text(text = s.casesEventLogTitle, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.md))

      val events = tammatCase.events
      events.forEachIndexed { idx, evt ->
        val isLatest = idx == events.lastIndex
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isLatest && tammatCase.isActive) {
              Box(
                modifier =
                  Modifier.size(24.dp)
                    .clip(CircleShape)
                    .background(c.surfaceSunken)
                    .border(BorderStroke(2.dp, c.ink), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.ink))
              }
            } else {
              Box(
                modifier =
                  Modifier.size(24.dp)
                    .clip(CircleShape)
                    .background(c.successSoft),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  Icons.Rounded.Check,
                  contentDescription = null,
                  tint = c.success,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
            if (idx < events.lastIndex || tammatCase.isActive) {
              Box(
                modifier =
                  Modifier.width(2.dp)
                    .height(34.dp)
                    .background(c.line),
              )
            }
          }

          Column(modifier = Modifier.weight(1f).padding(bottom = TammatTheme.spacing.sm)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = eventTitle(evt.event, s),
                style = TammatTheme.type.body.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
                modifier = Modifier.weight(1f),
              )
              TruthTag(level = evt.truthLevel)
            }
            Spacer(Modifier.height(2.dp))
            Text(
              text = "${caseRoleLabel(evt.role, s)} · ${evt.timestamp.take(16).replace("T", " ")}",
              style = TammatTheme.type.micro,
              color = c.ink3,
            )
          }
        }
      }

      // Next pending step indicator (outlined circle)
      if (tammatCase.isActive) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Box(
            modifier =
              Modifier.size(24.dp)
                .clip(CircleShape)
                .border(BorderStroke(1.5.dp, c.ink3), CircleShape),
          )
          Text(
            text = caseNextActionLabel(derived, s),
            style = TammatTheme.type.caption,
            color = c.ink2,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun InfoRequestCard(onOpenCamera: () -> Unit) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Surface(
    shape = RoundedCornerShape(TammatTheme.radius.card),
    color = c.warningSoft,
    border = BorderStroke(1.dp, c.warning.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().testTag("case_info_request_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.lg),
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
      ) {
        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = c.warning)
        Text(text = s.infoReqTitle, style = TammatTheme.type.headline, color = c.ink)
      }
      Text(text = s.infoReqBody, style = TammatTheme.type.body, color = c.ink2)
      Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        Tag(text = s.infoReqShotLeftWheel, tone = TagTone.WARNING)
        Tag(text = s.infoReqShotVinPlate, tone = TagTone.WARNING)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      PrimaryButton(
        text = s.infoReqOpenCamera,
        leadingIcon = Icons.Rounded.PhotoCamera,
        onClick = onOpenCamera,
        testTag = "info_request_open_camera_button",
      )
    }
  }
}

@Composable
private fun AssessmentResultCard(
  decided: Boolean,
  isArabic: Boolean,
  onOpenDocuments: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  TammatCard(testTag = "case_assessment_card") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = s.assessmentTitle, style = TammatTheme.type.headline, color = c.ink)
      TruthTag(level = if (decided) TruthLevel.OFFICIAL else TruthLevel.REVIEWED)
    }
    Spacer(Modifier.height(TammatTheme.spacing.sm))

    Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      Tag(text = s.assessmentRepairDecision, tone = TagTone.SUCCESS)
      if (decided) {
        Tag(text = "8,450 SAR", tone = TagTone.NEUTRAL)
      }
    }
    if (decided) {
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(
        text = "${s.assessmentApprovedAmountLabel}: 8,450 SAR",
        style = TammatTheme.type.caption,
        color = c.ink2,
      )
    }

    Spacer(Modifier.height(TammatTheme.spacing.md))
    Text(text = s.assessmentDamagedPartsTitle, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.xs))

    CaseLifecycle.sampleReviewedParts.forEachIndexed { idx, part ->
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isArabic) part.partAr else part.partEn,
            style = TammatTheme.type.body,
            color = c.ink,
          )
          Text(
            text = if (isArabic) part.actionAr else part.actionEn,
            style = TammatTheme.type.micro,
            color = c.ink3,
          )
        }
        TruthTag(level = TruthLevel.REVIEWED)
      }
      if (idx < CaseLifecycle.sampleReviewedParts.lastIndex) TammatDivider()
    }

    if (decided) {
      Spacer(Modifier.height(TammatTheme.spacing.md))
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.control),
        color = c.surfaceSunken,
        border = BorderStroke(1.dp, c.line),
        onClick = onOpenDocuments,
        modifier = Modifier.fillMaxWidth().testTag("assessment_decision_pdf_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = c.ink)
          Column(modifier = Modifier.weight(1f)) {
            Text(text = s.assessmentInsurerLetterTitle, style = TammatTheme.type.caption, color = c.ink)
            Text(text = "PDF · 412 KB", style = TammatTheme.type.micro, color = c.ink3)
          }
          TruthTag(level = TruthLevel.OFFICIAL)
        }
      }
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.control),
        color = c.surfaceSunken,
        border = BorderStroke(1.dp, c.line),
        onClick = onOpenDocuments,
        modifier = Modifier.fillMaxWidth().testTag("assessment_najm_pdf_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Icon(Icons.Rounded.Gavel, contentDescription = null, tint = c.ink)
          Column(modifier = Modifier.weight(1f)) {
            Text(text = s.assessmentNajmDecisionTitle, style = TammatTheme.type.caption, color = c.ink)
            Text(text = s.assessmentNajmDecisionNote, style = TammatTheme.type.micro, color = c.ink2)
          }
          TruthTag(level = TruthLevel.OFFICIAL)
        }
      }
    }
  }
}

@Composable
private fun WorkshopChoiceCard(
  isArabic: Boolean,
  onChooseWorkshop: (ApprovedWorkshop) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var selectedId by remember { mutableStateOf(CaseLifecycle.approvedWorkshops.first().id) }
  val selected = CaseLifecycle.findWorkshop(selectedId) ?: CaseLifecycle.approvedWorkshops.first()

  TammatCard(testTag = "case_workshop_card") {
    Text(text = s.workshopSectionTitle, style = TammatTheme.type.headline, color = c.ink)
    Text(text = s.workshopSectionBody, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.sm))

    // Minimal monochrome schematic map card with workshop pins
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(132.dp)
          .clip(RoundedCornerShape(TammatTheme.radius.control))
          .background(c.surfaceSunken)
          .border(BorderStroke(1.dp, c.line), RoundedCornerShape(TammatTheme.radius.control)),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
        drawLine(c.line, Offset(0f, size.height * 0.35f), Offset(size.width, size.height * 0.35f), strokeWidth = 2f)
        drawLine(c.line, Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.65f), strokeWidth = 2f, pathEffect = dash)
        drawLine(c.line, Offset(size.width * 0.28f, 0f), Offset(size.width * 0.32f, size.height), strokeWidth = 2f)
        drawLine(c.line, Offset(size.width * 0.68f, 0f), Offset(size.width * 0.64f, size.height), strokeWidth = 2f, pathEffect = dash)
      }
      CaseLifecycle.approvedWorkshops.forEachIndexed { idx, ws ->
        val align =
          when (idx) {
            0 -> Alignment.CenterStart
            1 -> Alignment.TopCenter
            else -> Alignment.BottomEnd
          }
        val active = ws.id == selectedId
        Surface(
          shape = CircleShape,
          color = if (active) c.action else c.surface,
          border = BorderStroke(1.dp, if (active) c.action else c.ink3),
          modifier = Modifier.align(align).padding(16.dp),
        ) {
          Icon(
            Icons.Rounded.LocationOn,
            contentDescription = if (isArabic) ws.nameAr else ws.nameEn,
            tint = if (active) c.onAction else c.ink2,
            modifier = Modifier.padding(6.dp).size(18.dp),
          )
        }
      }
    }

    Spacer(Modifier.height(TammatTheme.spacing.sm))
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      CaseLifecycle.approvedWorkshops.forEach { ws ->
        val active = ws.id == selectedId
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.control),
          color = if (active) c.surfaceSunken else c.surface,
          border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) c.ink else c.line),
          onClick = { selectedId = ws.id },
          modifier = Modifier.fillMaxWidth().testTag("workshop_option_${ws.id}"),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.sm)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isArabic) ws.nameAr else ws.nameEn,
                style = TammatTheme.type.body.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
                modifier = Modifier.weight(1f),
              )
              Tag(
                text = if (ws.isAgency) s.workshopTagAgency else s.workshopTagIndependent,
                tone = if (ws.isAgency) TagTone.SUCCESS else TagTone.NEUTRAL,
              )
            }
            Spacer(Modifier.height(4.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = c.warning, modifier = Modifier.size(14.dp))
                Text(text = ws.rating.toString(), style = TammatTheme.type.micro, color = c.ink)
              }
              Text(text = s.workshopDistanceKm(ws.distanceKm), style = TammatTheme.type.micro, color = c.ink2)
              Text(text = s.workshopEstDays(ws.estimatedDays), style = TammatTheme.type.micro, color = c.ink2)
            }
          }
        }
      }
    }

    Spacer(Modifier.height(TammatTheme.spacing.md))
    PrimaryButton(
      text = s.workshopChooseAction,
      leadingIcon = Icons.Rounded.Build,
      onClick = { onChooseWorkshop(selected) },
      testTag = "workshop_choose_button",
    )
  }
}

@Composable
private fun RepairProgressCard(
  selection: CaseWorkshopSelection?,
  vehicleColorKey: String,
  beforePhotoPath: String?,
  isArabic: Boolean,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val ws = CaseLifecycle.findWorkshop(selection?.workshopId) ?: CaseLifecycle.approvedWorkshops.first()
  val activeStage = selection?.repairStage ?: RepairStage.REPAIR

  TammatCard(testTag = "case_repair_progress_card") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = s.repairProgressTitle, style = TammatTheme.type.headline, color = c.ink)
        Text(
          text = if (isArabic) ws.nameAr else ws.nameEn,
          style = TammatTheme.type.caption,
          color = c.ink2,
        )
      }
      Tag(text = repairStageLabel(activeStage, s), tone = TagTone.NEUTRAL)
    }

    Spacer(Modifier.height(TammatTheme.spacing.md))
    RepairStage.entries.forEach { stage ->
      val done = stage.index < activeStage.index
      val current = stage.index == activeStage.index
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        Box(
          modifier =
            Modifier.size(20.dp)
              .clip(CircleShape)
              .background(
                when {
                  done -> c.successSoft
                  current -> c.action
                  else -> c.surfaceSunken
                }
              )
              .border(
                BorderStroke(1.dp, if (done) c.success else if (current) c.action else c.line),
                CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (done) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = c.success, modifier = Modifier.size(12.dp))
          } else if (current) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c.onAction))
          }
        }
        Text(
          text = repairStageLabel(stage, s),
          style = TammatTheme.type.caption.copy(fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal),
          color = if (done || current) c.ink else c.ink3,
        )
      }
    }

    Spacer(Modifier.height(TammatTheme.spacing.md))
    Text(text = s.repairPhotosTitle, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      listOf(s.repairPhotoBefore, s.repairPhotoProgress, s.repairPhotoAfter).forEachIndexed { idx, label ->
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.control),
          color = c.surfaceSunken,
          border = BorderStroke(1.dp, c.line),
          modifier = Modifier.weight(1f).height(88.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            val bmp = if (idx == 0) remember(beforePhotoPath) { loadThumbnailBitmap(beforePhotoPath, 240) } else null
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Car3D(
                colorKey = vehicleColorKey,
                view = if (idx == 1) CarView.TOP_DOWN else CarView.HERO,
                interactive = false,
                modifier = Modifier.fillMaxSize().padding(4.dp),
              )
            }
            Surface(
              shape = RoundedCornerShape(TammatTheme.radius.chip),
              color = c.surface.copy(alpha = 0.88f),
              modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            ) {
              Text(
                text = label,
                style = TammatTheme.type.micro,
                color = c.ink,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RepairApprovalCard(
  vehicleColorKey: String,
  beforePhotoPath: String?,
  useDialogForSheet: Boolean,
  onApprove: () -> Unit,
  onReject: (String, Int) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var sliderPos by remember { mutableFloatStateOf(0.5f) }
  var showRejectSheet by remember { mutableStateOf(false) }
  var rejectNote by remember { mutableStateOf("") }
  var rejectPhotoCount by remember { mutableIntStateOf(0) }

  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) rejectPhotoCount += 1
    }

  TammatCard(testTag = "case_approval_card") {
    Text(text = s.approvalTitle, style = TammatTheme.type.headline, color = c.ink)
    Text(text = s.approvalSubtitle, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.sm))

    // Interactive Before / After comparison slider
    val beforeBmp = remember(beforePhotoPath) { loadThumbnailBitmap(beforePhotoPath, 600) }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(190.dp)
          .clip(RoundedCornerShape(TammatTheme.radius.control))
          .background(c.surfaceSunken)
          .border(BorderStroke(1.dp, c.line), RoundedCornerShape(TammatTheme.radius.control))
          .pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
              change.consume()
              sliderPos = (sliderPos + (dragAmount / size.width.coerceAtLeast(1))).coerceIn(0.08f, 0.92f)
            }
          }
          .testTag("before_after_slider"),
    ) {
      // Base layer: After (repaired)
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Car3D(
          colorKey = vehicleColorKey,
          view = CarView.HERO,
          interactive = false,
          modifier = Modifier.fillMaxSize().padding(12.dp),
        )
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = c.successSoft,
          modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        ) {
          Text(s.repairPhotoAfter, style = TammatTheme.type.micro, color = c.ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
        }
      }

      // Clipped overlay layer: Before
      Box(
        modifier =
          Modifier.fillMaxWidth(sliderPos)
            .fillMaxHeight()
            .clipToBounds()
            .background(c.warningSoft.copy(alpha = 0.55f)),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (beforeBmp != null) {
          Image(
            bitmap = beforeBmp.asImageBitmap(),
            contentDescription = s.repairPhotoBefore,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Car3D(
            colorKey = vehicleColorKey,
            view = CarView.TOP_DOWN,
            interactive = false,
            modifier = Modifier.fillMaxSize().padding(12.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = c.warningSoft,
          modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        ) {
          Text(s.repairPhotoBefore, style = TammatTheme.type.micro, color = c.ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
        }
      }

      // Divider handle
      Box(
        modifier =
          Modifier.fillMaxWidth(sliderPos)
            .fillMaxHeight(),
        contentAlignment = Alignment.CenterEnd,
      ) {
        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(c.ink))
        Surface(
          shape = CircleShape,
          color = c.surface,
          border = BorderStroke(1.5.dp, c.ink),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Compare, contentDescription = s.approvalSliderHint, tint = c.ink, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    Spacer(Modifier.height(TammatTheme.spacing.xs))
    Text(text = s.approvalSliderHint, style = TammatTheme.type.micro, color = c.ink3)
    Spacer(Modifier.height(TammatTheme.spacing.md))

    PrimaryButton(
      text = s.approvalApproveButton,
      leadingIcon = Icons.Rounded.Check,
      onClick = onApprove,
      testTag = "approve_repair_button",
    )
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    SecondaryButton(
      text = s.approvalRejectButton,
      onClick = { showRejectSheet = true },
      testTag = "reject_repair_button",
    )
  }

  if (showRejectSheet) {
    TammatSheet(
      visible = true,
      title = s.approvalRejectSheetTitle,
      onDismiss = { showRejectSheet = false },
      useDialogLayout = useDialogForSheet,
    ) {
      TammatField(
        value = rejectNote,
        onValueChange = { rejectNote = it },
        label = s.approvalRejectNoteLabel,
        placeholder = s.approvalRejectNotePlaceholder,
        kind = FieldKind.TEXT,
        singleLine = false,
        testTag = "reject_repair_note_input",
      )
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      SecondaryButton(
        text = s.approvalRejectAddPhoto,
        leadingIcon = Icons.Rounded.AddPhotoAlternate,
        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        testTag = "reject_repair_add_photo_button",
      )
      if (rejectPhotoCount > 0) {
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Tag(text = s.approvalRejectPhotosAttached(rejectPhotoCount), tone = TagTone.NEUTRAL)
      }
      Spacer(Modifier.height(TammatTheme.spacing.md))
      PrimaryButton(
        text = s.approvalRejectSubmit,
        enabled = rejectNote.isNotBlank() || rejectPhotoCount > 0,
        onClick = {
          onReject(rejectNote.trim(), rejectPhotoCount)
          showRejectSheet = false
        },
        testTag = "reject_repair_submit_button",
      )
    }
  }
}
