package com.example.features.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CapturePlan
import com.example.domain.ShotStatus
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.ui.TammatViewModel
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StepBar
import com.example.ui.components.TammatCard
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme
import kotlin.math.roundToInt

private enum class CoverageFilter {
  ALL,
  DAMAGE,
  REMAINING,
}

@Composable
fun CoverageScreen(
  caseId: String,
  viewModel: TammatViewModel,
  onBack: () -> Unit,
  onOpenCamera: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val session by
    remember(caseId) { viewModel.observeCaptureSession(caseId) }
      .collectAsStateWithLifecycle(initialValue = CapturePlan.newSession(caseId))
  var filter by remember { mutableStateOf(CoverageFilter.ALL) }

  val colorKey = uiState.selectedVehicle?.colorKey ?: "black"
  val capturedCount = CapturePlan.capturedCount(session)
  val damageCount = CapturePlan.damageCount(session)
  val remainingCount = CapturePlan.remainingCount(session)

  val visibleSlots =
    when (filter) {
      CoverageFilter.ALL -> session.slots
      CoverageFilter.DAMAGE -> session.slots.filter { it.status is ShotStatus.Captured && it.status.damage }
      CoverageFilter.REMAINING -> session.slots.filter { it.status is ShotStatus.Pending }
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
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      TopBar(
        title = s.coverageTitle,
        subtitle = s.coverageSubtitle,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "coverage_back_button",
          )
        },
      )

      ChipGroup(
        options =
          listOf(
            ChipOption(CoverageFilter.ALL, "${s.coverageFilterAll} (${session.slots.size})", "cov_filter_all"),
            ChipOption(CoverageFilter.DAMAGE, "${s.coverageFilterDamage} ($damageCount)", "cov_filter_damage"),
            ChipOption(CoverageFilter.REMAINING, "${s.coverageFilterRemaining} ($remainingCount)", "cov_filter_remaining"),
          ),
        selected = filter,
        onSelected = { filter = it },
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))

      // Top-down car diagram with glossy 34dp status pins (physical left/right never mirror!)
      TammatCard(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = TammatTheme.spacing.lg),
        contentPadding = TammatTheme.spacing.md,
      ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          val wPx = constraints.maxWidth.toFloat()
          val hPx = constraints.maxHeight.toFloat()
          val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

          Car3D(
            colorKey = colorKey,
            view = CarView.TOP_DOWN,
            interactive = false,
            modifier = Modifier.fillMaxSize(),
          )

          visibleSlots.forEach { slot ->
            val physicalX = slot.spec.zoneX * (wPx * 0.36f)
            val offsetX = if (isRtl) -physicalX else physicalX
            val offsetY = slot.spec.zoneY * (hPx * 0.38f)
            val status = slot.status
            val (ringSoft, pinColor, icon) =
              when {
                status is ShotStatus.Captured && status.damage ->
                  Triple(c.dangerSoft, c.danger, Icons.Rounded.PriorityHigh)
                status is ShotStatus.Captured ->
                  Triple(c.successSoft, c.success, Icons.Rounded.Check)
                else ->
                  Triple(c.surfaceSunken, c.ink2, Icons.Rounded.PhotoCamera)
              }

            Box(
              modifier =
                Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(ringSoft.copy(alpha = 0.55f))
                  .clickable { onOpenCamera(caseId) }
                  .testTag("coverage_pin_${slot.spec.id}"),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier.size(TammatTheme.sizes.statusPin)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(c.raisedHi, ringSoft)))
                    .border(BorderStroke(1.5.dp, pinColor), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = captureShotLabel(slot.spec.id, s),
                  tint = pinColor,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(TammatTheme.spacing.md))

      // Bottom summary card: count, StepBar, legend
      TammatCard(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = TammatTheme.spacing.lg)
            .padding(bottom = TammatTheme.spacing.md),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = s.coverageShotsCount(capturedCount, session.slots.size),
            style = TammatTheme.type.headline,
            color = c.ink,
          )
          Text(
            text = "$capturedCount/${session.slots.size}",
            style = TammatTheme.type.title,
            color = c.ink,
          )
        }
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        StepBar(currentStep = capturedCount, totalSteps = session.slots.size)
        Spacer(Modifier.height(TammatTheme.spacing.md))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          LegendDot(color = c.success, label = s.coverageLegendCaptured)
          LegendDot(color = c.danger, label = s.coverageLegendDamage)
          LegendDot(color = c.ink3, label = s.coverageLegendRemaining)
        }
        Spacer(Modifier.height(TammatTheme.spacing.md))
        PrimaryButton(
          text = s.reportOpenCameraButton,
          leadingIcon = Icons.Rounded.PhotoCamera,
          onClick = { onOpenCamera(caseId) },
          testTag = "coverage_open_camera_button",
        )
      }
    }
  }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
  ) {
    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
    Text(text = label, style = TammatTheme.type.micro, color = TammatTheme.colors.ink2)
  }
}
