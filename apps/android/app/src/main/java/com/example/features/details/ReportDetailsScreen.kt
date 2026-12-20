package com.example.features.details

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.AccidentDetails
import com.example.ui.TammatViewModel
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StepBar
import com.example.ui.components.TextAction
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay

@Composable
fun ReportDetailsScreen(
  caseId: String,
  viewModel: TammatViewModel,
  onBack: () -> Unit,
  onFinished: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val motion = TammatTheme.motion
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val dirSign = if (isRtl) -1 else 1

  var details by remember(caseId) { mutableStateOf<AccidentDetails?>(null) }
  var otherPlatePhotoPath by remember(caseId) { mutableStateOf<String?>(null) }

  LaunchedEffect(caseId) {
    details = viewModel.loadOrInitReportDetails(caseId)
    otherPlatePhotoPath = viewModel.getOtherPlatePhotoPath(caseId)
  }

  // Autosave every change locally to Room as Reported facts (including currentStep)
  LaunchedEffect(details) {
    val current = details ?: return@LaunchedEffect
    delay(160L)
    viewModel.saveReportDetails(current)
  }

  val loaded = details ?: return

  fun updateAndPersistImmediately(next: AccidentDetails) {
    details = next
    viewModel.saveReportDetails(next)
  }

  fun goPrevious() {
    if (loaded.currentStep > 1) {
      val prev =
        if (loaded.currentStep == 4 && loaded.otherVehicle.hitAndRun) 2
        else if (loaded.currentStep == 4 && loaded.otherVehicle.involved == false) 2
        else loaded.currentStep - 1
      updateAndPersistImmediately(loaded.copy(currentStep = prev.coerceAtLeast(1)))
    } else {
      onBack()
    }
  }

  fun goNext() {
    if (loaded.currentStep < 5) {
      val next =
        if (loaded.currentStep == 2 && (loaded.otherVehicle.hitAndRun || loaded.otherVehicle.involved == false)) 4
        else loaded.currentStep + 1
      updateAndPersistImmediately(loaded.copy(currentStep = next.coerceAtMost(5)))
    } else {
      updateAndPersistImmediately(loaded)
      viewModel.showToast(s.detailsSavedSummaryToast)
      onFinished(caseId)
    }
  }

  BackHandler(onBack = ::goPrevious)

  val stepTitle =
    when (loaded.currentStep) {
      1 -> s.detailsStepWhenWhere
      2 -> s.detailsStepOtherVehicle
      3 -> s.detailsStepOtherDriver
      4 -> s.detailsStepWhatHappened
      else -> s.detailsStepPeople
    }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
  ) {
    val useDialog = maxWidth >= 600.dp

    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
        TopBar(
          title = s.detailsTitle,
          subtitle = "${s.reportStepLabel(loaded.currentStep, 5)} · $stepTitle",
          leading = {
            CircleButton(
              icon = if (loaded.currentStep > 1) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
              contentDescription = if (loaded.currentStep > 1) s.actionBack else s.actionClose,
              onClick = ::goPrevious,
              raised = true,
              testTag = "details_back_button",
            )
          },
        )

        StepBar(
          currentStep = loaded.currentStep,
          totalSteps = 5,
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        )
        Spacer(Modifier.height(TammatTheme.spacing.xxs))
        Text(
          text = s.detailsAutosavedHint,
          style = TammatTheme.type.micro,
          color = c.ink3,
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          AnimatedContent(
            targetState = loaded.currentStep,
            transitionSpec = {
              val forward = targetState >= initialState
              val sign = if (forward) dirSign else -dirSign
              if (motion.reducedMotion) {
                fadeIn(tween(1)) togetherWith fadeOut(tween(1))
              } else {
                (fadeIn(tween(motion.pageTransitionMs)) +
                  slideInHorizontally(tween(motion.pageTransitionMs)) { sign * 80 }) togetherWith
                  (fadeOut(tween(motion.pageTransitionMs)) +
                    slideOutHorizontally(tween(motion.pageTransitionMs)) { -sign * 80 })
              }
            },
            label = "detailsStep",
          ) { step ->
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.md),
              verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
            ) {
              item {
                when (step) {
                  1 ->
                    DetailsStep1WhenWhere(
                      data = loaded.whenWhere,
                      onChange = { next -> details = loaded.copy(whenWhere = next) },
                    )
                  2 ->
                    DetailsStep2OtherVehicle(
                      data = loaded.otherVehicle,
                      otherPlatePhotoPath = otherPlatePhotoPath,
                      onChange = { next -> details = loaded.copy(otherVehicle = next) },
                      onToast = viewModel::showToast,
                    )
                  3 ->
                    DetailsStep3OtherDriver(
                      caseId = caseId,
                      data = loaded.otherDriver,
                      hitAndRun = loaded.otherVehicle.hitAndRun,
                      useDialogLayout = useDialog,
                      onChange = { next -> details = loaded.copy(otherDriver = next) },
                      onToast = viewModel::showToast,
                    )
                  4 ->
                    DetailsStep4WhatHappened(
                      details = loaded,
                      onChangeHappened = { next -> details = loaded.copy(happened = next) },
                      onSaveVoiceNote = { file, dur ->
                        viewModel.saveVoiceNoteEvidence(caseId, file, dur)
                      },
                      onToast = viewModel::showToast,
                    )
                  else ->
                    DetailsStep5People(
                      data = loaded.people,
                      otherVehicleInvolved = loaded.otherVehicle.involved == true && !loaded.otherVehicle.hitAndRun,
                      onChange = { next -> details = loaded.copy(people = next) },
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
              .padding(bottom = TammatTheme.spacing.md),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
        ) {
          PrimaryButton(
            text = if (loaded.currentStep < 5) s.actionContinue else s.detailsFinish,
            onClick = ::goNext,
            testTag = "details_continue_button",
          )
          // Every step except step 1 can be skipped with "I'll add this later"
          if (loaded.currentStep > 1) {
            TextAction(
              text = s.detailsSkipLater,
              onClick = ::goNext,
              testTag = "details_skip_later_button",
            )
          }
        }
      }
    }
  }
}
