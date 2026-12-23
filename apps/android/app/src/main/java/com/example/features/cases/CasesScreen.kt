package com.example.features.cases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TammatCase
import com.example.domain.CaseLifecycle
import com.example.domain.CaseRole
import com.example.domain.CaseState
import com.example.domain.EvidenceKind
import com.example.i18n.AppLanguage
import com.example.i18n.TammatStrings
import com.example.ui.CasesFilter
import com.example.ui.DataLoadState
import com.example.ui.TammatUiState
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.CircleButton
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.Skeleton
import com.example.ui.components.StatusPin
import com.example.ui.components.StepBar
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatDivider
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme

fun caseStateLabel(state: CaseState, s: TammatStrings): String =
  when (state) {
    CaseState.DRAFT -> s.stateDraft
    CaseState.SUBMITTED -> s.stateSubmitted
    CaseState.ASSIGNED -> s.stateAssigned
    CaseState.INFO_REQUESTED -> s.stateInfoRequested
    CaseState.REVIEWED -> s.stateReviewed
    CaseState.DECIDED -> s.stateDecided
    CaseState.IN_REPAIR -> s.stateInRepair
    CaseState.AWAITING_APPROVAL -> s.stateAwaitingApproval
    CaseState.HANDED_OVER -> s.stateHandedOver
    CaseState.CLOSED -> s.stateClosed
    CaseState.WITHDRAWN -> s.stateWithdrawn
  }

fun caseStateTone(state: CaseState): TagTone =
  when (state) {
    CaseState.CLOSED, CaseState.DECIDED, CaseState.HANDED_OVER -> TagTone.SUCCESS
    CaseState.INFO_REQUESTED, CaseState.AWAITING_APPROVAL -> TagTone.WARNING
    CaseState.WITHDRAWN -> TagTone.DANGER
    else -> TagTone.NEUTRAL
  }

fun caseNextActionLabel(state: CaseState, s: TammatStrings): String =
  when (state) {
    CaseState.DRAFT -> s.casesNextDraft
    CaseState.SUBMITTED -> s.casesNextSubmitted
    CaseState.ASSIGNED -> s.casesNextAssigned
    CaseState.INFO_REQUESTED -> s.casesNextInfoRequested
    CaseState.REVIEWED -> s.casesNextReviewed
    CaseState.DECIDED -> s.casesNextDecided
    CaseState.IN_REPAIR -> s.casesNextInRepair
    CaseState.AWAITING_APPROVAL -> s.casesNextAwaitingApproval
    CaseState.HANDED_OVER -> s.casesNextHandedOver
    CaseState.CLOSED -> s.casesNextClosed
    CaseState.WITHDRAWN -> s.casesNextWithdrawn
  }

fun caseRoleLabel(role: CaseRole, s: TammatStrings): String =
  when (role) {
    CaseRole.DRIVER -> s.caseRoleDriver
    CaseRole.ASSESSOR -> s.caseRoleAssessor
    CaseRole.ADJUSTER -> s.caseRoleAdjuster
    CaseRole.WORKSHOP -> s.caseRoleWorkshop
    CaseRole.OPERATIONS -> s.caseRoleOperations
    CaseRole.SYSTEM -> s.caseRoleSystem
  }

fun evidenceKindLabel(kind: EvidenceKind, s: TammatStrings): String =
  when (kind) {
    EvidenceKind.PHOTO -> s.evidencePhoto
    EvidenceKind.VIDEO -> s.evidenceVideo
    EvidenceKind.AUDIO -> s.evidenceAudio
    EvidenceKind.DOCUMENT -> s.evidenceDocument
    EvidenceKind.STATEMENT -> s.evidenceStatement
  }

@Composable
fun CasesScreen(
  state: TammatUiState,
  onSelectFilter: (CasesFilter) -> Unit,
  onOpenCase: (String) -> Unit,
  onStartReport: () -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val vehicle = state.selectedVehicle
  val vehicleLabel =
    when {
      vehicle == null -> if (isArabic) "كامري 2024" else "Camry 2024"
      isArabic -> "${vehicle.modelAr} ${vehicle.year} · ${vehicle.plateEn}"
      else -> "${vehicle.modelEn} ${vehicle.year} · ${vehicle.plateEn}"
    }

  val activeCases = state.filteredCases.filter { it.isActive }
  val pastCases = state.filteredCases.filter { !it.isActive }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = TammatTheme.spacing.sm,
        bottom = TammatTheme.spacing.xxl,
      ),
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
  ) {
    item {
      TopBar(
        title = s.casesTitle,
        subtitle = s.casesSubtitle,
        trailing = {
          CircleButton(
            icon = Icons.Rounded.Refresh,
            contentDescription = s.actionRefresh,
            onClick = onRefresh,
            raised = true,
            testTag = "cases_refresh_button",
          )
        },
      )
    }

    item {
      ChipGroup(
        options =
          listOf(
            ChipOption(CasesFilter.ALL, s.casesFilterAll, "filter_all"),
            ChipOption(CasesFilter.ACTIVE, s.casesFilterActive, "filter_active"),
            ChipOption(CasesFilter.NEEDS_YOU, s.casesFilterNeedsYou, "filter_needs_you"),
            ChipOption(CasesFilter.CLOSED, s.casesFilterClosed, "filter_closed"),
          ),
        selected = state.filter,
        onSelected = onSelectFilter,
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
      )
    }

    if (state.loadState is DataLoadState.Error) {
      item {
        ErrorState(
          onRetry = onRefresh,
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        )
      }
    }

    if (state.loadState is DataLoadState.Loading && state.cases.isEmpty()) {
      items(2) {
        TammatCard(modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg)) {
          Skeleton(height = 18.dp)
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Skeleton(height = 14.dp)
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Skeleton(height = 14.dp)
        }
      }
    } else if (state.filteredCases.isEmpty()) {
      item {
        EmptyState(
          title = s.casesEmptyTitle,
          body = s.casesEmptyBody,
          icon = Icons.Rounded.Folder,
          actionLabel = if (com.example.app.Features.SELF_REPORT) s.actionStartReport else null,
          onAction = if (com.example.app.Features.SELF_REPORT) onStartReport else null,
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        )
      }
    } else {
      if (activeCases.isNotEmpty()) {
        item {
          SectionHeader(
            title = s.casesActiveSection,
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          )
        }
        items(activeCases, key = { it.id }) { item ->
          ActiveCaseCard(
            tammatCase = item,
            vehicleLabel = vehicleLabel,
            isArabic = isArabic,
            onClick = { onOpenCase(item.id) },
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          )
        }
      }

      if (pastCases.isNotEmpty()) {
        item {
          SectionHeader(
            title = s.casesPastSection,
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          )
        }
        items(pastCases, key = { it.id }) { item ->
          PastCaseCompactRow(
            tammatCase = item,
            vehicleLabel = vehicleLabel,
            onClick = { onOpenCase(item.id) },
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          )
        }
      }
    }

    if (com.example.app.Features.SELF_REPORT) item {
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      PrimaryButton(
        text = s.actionStartReport,
        leadingIcon = Icons.Rounded.Add,
        onClick = onStartReport,
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        testTag = "cases_start_report_button",
      )
    }
  }
}

@Composable
private fun ActiveCaseCard(
  tammatCase: TammatCase,
  vehicleLabel: String,
  isArabic: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val derived = tammatCase.derivedState
  val tone = caseStateTone(derived)
  val needsYou = CaseLifecycle.needsDriverAction(derived)
  val step = CaseLifecycle.lifecycleStepIndex(derived)
  val icon = if (needsYou) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule

  TammatCard(
    onClick = onClick,
    testTag = "case_card_${tammatCase.id}",
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(tone = tone, icon = icon, contentDescription = caseStateLabel(derived, s))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = tammatCase.referenceCode,
          style = TammatTheme.type.micro,
          color = c.ink3,
        )
        Text(
          text = vehicleLabel,
          style = TammatTheme.type.headline,
          color = c.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Tag(text = caseStateLabel(derived, s), tone = tone)
    }

    Spacer(Modifier.height(TammatTheme.spacing.xs))
    Text(
      text = "${if (isArabic) tammatCase.locationAr else tammatCase.locationEn} · ${tammatCase.incidentDate}",
      style = TammatTheme.type.caption,
      color = c.ink2,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(Modifier.height(TammatTheme.spacing.md))
    StepBar(currentStep = step, totalSteps = 9)
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatDivider()
    Spacer(Modifier.height(TammatTheme.spacing.sm))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = caseNextActionLabel(derived, s),
        style = TammatTheme.type.caption,
        color = if (needsYou) c.ink else c.ink2,
        modifier = Modifier.weight(1f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        Icons.Rounded.ChevronRight,
        contentDescription = s.actionViewDetails,
        tint = c.ink3,
      )
    }
  }
}

@Composable
private fun PastCaseCompactRow(
  tammatCase: TammatCase,
  vehicleLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val derived = tammatCase.derivedState
  val tone = caseStateTone(derived)

  TammatCard(
    onClick = onClick,
    contentPadding = TammatTheme.spacing.md,
    testTag = "case_row_${tammatCase.id}",
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(
        tone = tone,
        icon = Icons.Rounded.CheckCircle,
        contentDescription = caseStateLabel(derived, s),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${tammatCase.referenceCode} · ${tammatCase.incidentDate}",
          style = TammatTheme.type.caption,
          color = c.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = vehicleLabel,
          style = TammatTheme.type.micro,
          color = c.ink3,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Tag(text = caseStateLabel(derived, s), tone = tone)
    }
  }
}
