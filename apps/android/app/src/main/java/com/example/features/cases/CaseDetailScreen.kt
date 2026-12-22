package com.example.features.cases

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CapturePlan
import com.example.domain.CaseLifecycle
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.i18n.AppLanguage
import com.example.ui.TammatViewModel
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.CircleButton
import com.example.ui.components.EmptyState
import com.example.ui.components.Tag
import com.example.ui.components.TammatCard
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme

private enum class CaseDetailTab {
  TIMELINE,
  EVIDENCE,
  DOCUMENTS,
  MESSAGES,
}

@Composable
fun CaseDetailScreen(
  caseId: String,
  viewModel: TammatViewModel,
  useDialogForSheet: Boolean,
  onBack: () -> Unit,
  onOpenRequestedCamera: (String) -> Unit,
  onOpenWorkshops: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val tammatCase = uiState.cases.firstOrNull { it.id == caseId }
  val captureSession by
    remember(caseId) { viewModel.observeCaptureSession(caseId) }
      .collectAsStateWithLifecycle(initialValue = CapturePlan.newSession(caseId))
  val messages by
    remember(caseId) { viewModel.observeMessagesForCase(caseId) }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val workshopSelection by
    remember(caseId) { viewModel.observeWorkshopSelection(caseId) }
      .collectAsStateWithLifecycle(initialValue = null)

  var selectedTab by remember { mutableStateOf(CaseDetailTab.TIMELINE) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 920.dp)) {
      TopBar(
        title = tammatCase?.referenceCode ?: s.casesDetailTitle,
        subtitle = if (tammatCase != null) (if (isArabic) tammatCase.locationAr else tammatCase.locationEn) else "",
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "case_detail_back_button",
          )
        },
        trailing = {
          if (tammatCase != null) {
            Tag(
              text = caseStateLabel(tammatCase.derivedState, s),
              tone = caseStateTone(tammatCase.derivedState),
            )
          }
        },
      )

      if (tammatCase == null) {
        Box(modifier = Modifier.fillMaxSize().padding(TammatTheme.spacing.lg), contentAlignment = Alignment.Center) {
          EmptyState(
            title = s.notFoundTitle,
            body = s.notFoundBody,
            actionLabel = s.actionBack,
            onAction = onBack,
          )
        }
        return@Column
      }

      val vehicle = uiState.selectedVehicle
      val colorKey = vehicle?.colorKey ?: "black"
      val vehicleTitle =
        when {
          vehicle == null -> if (isArabic) "كامري 2024" else "Camry 2024"
          isArabic -> "${vehicle.modelAr} ${vehicle.year}"
          else -> "${vehicle.modelEn} ${vehicle.year}"
        }
      val beforePhotoPath = captureSession.slots.firstOrNull { !it.localFilePath.isNullOrBlank() }?.localFilePath
      val needsYou = CaseLifecycle.needsDriverAction(tammatCase.derivedState)

      Column(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TammatTheme.spacing.lg)
            .padding(bottom = TammatTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
      ) {
        // Vehicle summary header with small 3D car thumbnail
        TammatCard(contentPadding = TammatTheme.spacing.md) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
          ) {
            Car3D(
              colorKey = colorKey,
              view = CarView.HERO,
              interactive = false,
              modifier = Modifier.size(width = 96.dp, height = 58.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = vehicleTitle,
                style = TammatTheme.type.headline,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${vehicle?.plateEn ?: "ABJ 1234"} · ${tammatCase.incidentDate}",
                style = TammatTheme.type.caption,
                color = c.ink2,
              )
            }
          }
        }

        // Needs you banner when waiting on the driver
        if (needsYou) {
          Surface(
            shape = RoundedCornerShape(TammatTheme.radius.card),
            color = c.warningSoft,
            border = BorderStroke(1.dp, c.warning.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("case_needs_you_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.md),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            ) {
              Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = c.warning)
              Column(modifier = Modifier.weight(1f)) {
                Text(text = s.casesNeedsYouBannerTitle, style = TammatTheme.type.headline, color = c.ink)
                Text(text = s.casesNeedsYouBannerBody, style = TammatTheme.type.caption, color = c.ink2)
              }
            }
          }
        }

        // Segmented control tabs
        ChipGroup(
          options =
            listOf(
              ChipOption(CaseDetailTab.TIMELINE, s.casesTabTimeline, "case_tab_timeline"),
              ChipOption(CaseDetailTab.EVIDENCE, s.casesTabEvidence, "case_tab_evidence"),
              ChipOption(CaseDetailTab.DOCUMENTS, s.casesTabDocuments, "case_tab_documents"),
              ChipOption(CaseDetailTab.MESSAGES, s.casesTabMessages, "case_tab_messages"),
            ),
          selected = selectedTab,
          onSelected = { selectedTab = it },
        )

        Spacer(Modifier.height(TammatTheme.spacing.xxs))

        when (selectedTab) {
          CaseDetailTab.TIMELINE ->
            CaseTimelineTab(
              tammatCase = tammatCase,
              vehicleColorKey = colorKey,
              workshopSelection = workshopSelection,
              beforePhotoPath = beforePhotoPath,
              isArabic = isArabic,
              useDialogForSheet = useDialogForSheet,
              onOpenRequestedCamera = { onOpenRequestedCamera(caseId) },
              onChooseWorkshop = { ws ->
                viewModel.chooseWorkshopAndStartRepair(caseId, ws, s.workshopStartedToast)
              },
              onApproveRepair = {
                viewModel.approveRepair(caseId, s.approvalApprovedToast)
              },
              onRejectRepair = { note, photoCount ->
                viewModel.rejectRepair(caseId, note, photoCount, s.approvalRejectedToast)
              },
              onOpenDocuments = { selectedTab = CaseDetailTab.DOCUMENTS },
              insurerAr = uiState.driver?.insurerAr,
              insurerEn = uiState.driver?.insurerEn,
              onOpenWorkshops = { onOpenWorkshops(caseId) },
            )

          CaseDetailTab.EVIDENCE ->
            CaseEvidenceTab(
              tammatCase = tammatCase,
              captureSession = captureSession,
              isArabic = isArabic,
              onVerifyIntegrity = { items -> viewModel.verifyEvidenceIntegrity(items) },
              onCopyHash = { viewModel.showToast(s.hashCopiedToast) },
            )

          CaseDetailTab.DOCUMENTS ->
            CaseDocumentsTab(
              tammatCase = tammatCase,
              driver = uiState.driver,
              isArabic = isArabic,
              useDialogForSheet = useDialogForSheet,
            )

          CaseDetailTab.MESSAGES ->
            CaseMessagesTab(
              messages = messages,
              onSendMessage = { body, attachment ->
                viewModel.sendAssessorMessage(caseId, body, attachment)
              },
            )
        }
      }
    }
  }
}
