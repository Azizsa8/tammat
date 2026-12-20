package com.example.features.report

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.TruthLevel
import com.example.domain.sha256Hex
import com.example.i18n.AppLanguage
import com.example.ui.TammatUiState
import com.example.ui.components.CircleButton
import com.example.ui.components.FieldKind
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusPin
import com.example.ui.components.StepBar
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatCheckbox
import com.example.ui.components.TammatField
import com.example.ui.components.TopBar
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme

@Composable
fun ReportScreen(
  state: TammatUiState,
  onExit: () -> Unit,
  onSaveTriageDraft: (
    answers: com.example.domain.TriageAnswers,
    onSaved: (String) -> Unit,
  ) -> Unit,
  onSaveReport: (
    location: String,
    phone: String,
    plate: String,
    incidentDate: String,
    submitAfterSave: Boolean,
    existingCaseId: String?,
  ) -> Unit,
  onOpenCapture: (caseId: String) -> Unit,
  onOpenDetails: (caseId: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR

  var triageDone by rememberSaveable { mutableStateOf(false) }
  var draftCaseId by rememberSaveable { mutableStateOf<String?>(null) }

  if (!triageDone) {
    SafetyTriageScreen(
      onClose = onExit,
      onTriageComplete = { answers, _ ->
        // Save triage answers locally on the draft case immediately as Reported fact
        onSaveTriageDraft(answers) { savedId ->
          draftCaseId = savedId
        }
      },
      onProceedToDocumentation = { _, _ ->
        triageDone = true
      },
      modifier = modifier,
    )
    return
  }

  var step by rememberSaveable { mutableIntStateOf(1) }
  var location by rememberSaveable { mutableStateOf("") }
  var incidentDate by rememberSaveable { mutableStateOf("2026-12-19") }
  var phone by rememberSaveable { mutableStateOf(state.driver?.phone ?: "0504821930") }
  var plate by rememberSaveable {
    mutableStateOf(
      if (isArabic) state.selectedVehicle?.plateAr ?: state.driver?.plateAr ?: "أ ب ج 1234"
      else state.selectedVehicle?.plateEn ?: state.driver?.plateEn ?: "ABJ 1234"
    )
  }
  var consentChecked by rememberSaveable { mutableStateOf(false) }

  BackHandler {
    if (step > 1) step -= 1 else onExit()
  }

  val previewDigest =
    remember(location, incidentDate, phone, plate) {
      sha256Hex("location=$location|phone=$phone|plate=$plate|date=$incidentDate")
    }

  val stepName =
    when (step) {
      1 -> s.reportStepScene
      2 -> s.reportStepDetails
      else -> s.reportStepConfirm
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
    ) {
      TopBar(
        title = s.reportTitle,
        subtitle = "${s.reportStepLabel(step, 3)} · $stepName",
        leading = {
          CircleButton(
            icon = if (step > 1) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
            contentDescription = if (step > 1) s.actionBack else s.actionClose,
            onClick = { if (step > 1) step -= 1 else onExit() },
            raised = true,
            testTag = "report_back_button",
          )
        },
      )

      StepBar(
        currentStep = step,
        totalSteps = 3,
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
      )

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding =
          PaddingValues(
            horizontal = TammatTheme.spacing.lg,
            vertical = TammatTheme.spacing.lg,
          ),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
      ) {
        when (step) {
          1 -> {
            item {
              TammatCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = s.reportPlaceholderTitle,
                    style = TammatTheme.type.headline,
                    color = c.ink,
                  )
                  TruthTag(level = TruthLevel.REPORTED)
                }
                Spacer(Modifier.height(TammatTheme.spacing.xs))
                Text(
                  text = s.reportPlaceholderBody,
                  style = TammatTheme.type.body,
                  color = c.ink2,
                )
                Spacer(Modifier.height(TammatTheme.spacing.lg))
                TammatField(
                  value = location,
                  onValueChange = { location = it },
                  label = s.reportLocationFieldLabel,
                  placeholder = s.reportLocationPlaceholder,
                  kind = FieldKind.TEXT,
                  supportingText = s.reportVehicleSideNote,
                  testTag = "report_location_input",
                )
                Spacer(Modifier.height(TammatTheme.spacing.md))
                TammatField(
                  value = incidentDate,
                  onValueChange = { incidentDate = it },
                  label = s.reportDateFieldLabel,
                  placeholder = s.reportDatePlaceholder,
                  kind = FieldKind.DATE,
                  supportingText = s.plateDirectionHint,
                  testTag = "report_date_input",
                )
                Spacer(Modifier.height(TammatTheme.spacing.md))
                SecondaryButton(
                  text = s.reportOpenCameraButton,
                  onClick = { onOpenCapture(draftCaseId ?: "case-draft-active") },
                  testTag = "report_open_camera_button",
                )
                Spacer(Modifier.height(TammatTheme.spacing.xs))
                SecondaryButton(
                  text = s.detailsContinueToDetails,
                  onClick = { onOpenDetails(draftCaseId ?: "case-draft-active") },
                  testTag = "report_open_details_button",
                )
              }
            }
          }

          2 -> {
            item {
              TammatCard {
                TammatField(
                  value = phone,
                  onValueChange = { phone = it },
                  label = s.reportPhoneFieldLabel,
                  placeholder = s.reportPhonePlaceholder,
                  kind = FieldKind.PHONE,
                  testTag = "report_phone_input",
                )
                Spacer(Modifier.height(TammatTheme.spacing.md))
                TammatField(
                  value = plate,
                  onValueChange = { plate = it },
                  label = s.reportPlateFieldLabel,
                  placeholder = s.reportPlatePlaceholder,
                  kind = FieldKind.PLATE,
                  testTag = "report_plate_input",
                )
                Spacer(Modifier.height(TammatTheme.spacing.md))
                TammatCheckbox(
                  checked = consentChecked,
                  onCheckedChange = { consentChecked = it },
                  label = s.reportConsentLabel,
                  testTag = "report_consent_checkbox",
                )
              }
            }
          }

          else -> {
            item {
              TammatCard {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
                ) {
                  StatusPin(
                    tone = TagTone.SUCCESS,
                    icon = Icons.Rounded.VerifiedUser,
                    contentDescription = s.reportHashComputedLabel,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = s.reportHashComputedLabel,
                      style = TammatTheme.type.caption,
                      color = c.ink2,
                    )
                    Text(
                      text = "${previewDigest.take(28)}...",
                      style = TammatTheme.type.caption,
                      color = c.ink,
                    )
                  }
                  TruthTag(level = TruthLevel.REPORTED)
                }
                Spacer(Modifier.height(TammatTheme.spacing.md))
                Text(
                  text = s.homeLiabilityNotice,
                  style = TammatTheme.type.body,
                  color = c.ink2,
                )
              }
            }
          }
        }
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = TammatTheme.spacing.lg)
            .padding(bottom = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
      ) {
        if (step < 3) {
          PrimaryButton(
            text = s.actionContinue,
            onClick = { step += 1 },
            testTag = "report_continue_button",
          )
        } else {
          PrimaryButton(
            text = s.reportSubmitAction,
            loading = state.isSavingReport,
            enabled = consentChecked,
            onClick = {
              onSaveReport(location, phone, plate, incidentDate, true, draftCaseId)
            },
            testTag = "report_submit_button",
          )
          SecondaryButton(
            text = s.reportSaveDraftAction,
            enabled = !state.isSavingReport,
            onClick = {
              onSaveReport(location, phone, plate, incidentDate, false, draftCaseId)
            },
            testTag = "report_save_draft_button",
          )
        }
      }
    }
  }
}
