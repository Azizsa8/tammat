package com.example.features.report

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.SafetyTriage
import com.example.domain.TriageAction
import com.example.domain.TriageAnswer
import com.example.domain.TriageAnswers
import com.example.domain.TriageOutcome
import com.example.domain.TriageQuestion
import com.example.domain.TruthLevel
import com.example.features.home.dialPhone
import com.example.i18n.TammatStrings
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.PrimaryButtonTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TextAction
import com.example.ui.components.TruthTag
import com.example.ui.components.pressScale
import com.example.ui.theme.TammatTheme

private enum class HaloTone {
  DANGER,
  WARNING,
  SUCCESS,
  NEUTRAL,
}

@Composable
fun SafetyTriageScreen(
  onClose: () -> Unit,
  onTriageComplete: (TriageAnswers, TriageOutcome) -> Unit,
  onProceedToDocumentation: (TriageAnswers, TriageOutcome) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val motion = TammatTheme.motion
  val haptic = LocalHapticFeedback.current
  val context = LocalContext.current
  val layoutDirection = LocalLayoutDirection.current
  val density = LocalDensity.current
  val slidePx = with(density) { 40.dp.roundToPx() }
  val dirSign = if (layoutDirection == LayoutDirection.Rtl) -1 else 1

  var answers by remember { mutableStateOf(TriageAnswers()) }
  var history by remember { mutableStateOf(listOf<TriageQuestion>()) }
  var savedOutcomeForAnswers by remember { mutableStateOf<TriageOutcome?>(null) }

  val currentQuestion = SafetyTriage.nextQuestion(answers)
  val activeOutcome = if (currentQuestion == null) SafetyTriage.outcome(answers) else null

  fun answerCurrent(question: TriageQuestion, answer: TriageAnswer) {
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    val updated = answers.withAnswer(question, answer)
    history = history + question
    answers = updated
    if (SafetyTriage.nextQuestion(updated) == null) {
      val computed = SafetyTriage.outcome(updated)
      savedOutcomeForAnswers = computed
      onTriageComplete(updated, computed)
    }
  }

  fun goBack() {
    if (history.isEmpty()) {
      onClose()
      return
    }
    val previous = history.last()
    history = history.dropLast(1)
    answers =
      when (previous) {
        TriageQuestion.INJURY -> TriageAnswers()
        TriageQuestion.FIRE -> answers.copy(fire = null, inTraffic = null, carsMovable = null)
        TriageQuestion.IN_TRAFFIC -> answers.copy(inTraffic = null, carsMovable = null)
        TriageQuestion.CARS_MOVABLE -> answers.copy(carsMovable = null)
      }
    savedOutcomeForAnswers = null
  }

  BackHandler { goBack() }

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
      modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
    ) {
      // Header: Close button at start, elongated step dots centered, optional Back at end
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        CircleButton(
          icon = Icons.Rounded.Close,
          contentDescription = s.actionClose,
          onClick = onClose,
          raised = true,
          testTag = "triage_close_button",
        )

        if (currentQuestion != null) {
          val activeIndex = SafetyTriage.orderedQuestions.indexOf(currentQuestion)
          TriageStepDots(
            total = SafetyTriage.orderedQuestions.size,
            activeIndex = activeIndex,
          )
        } else {
          TruthTag(level = TruthLevel.REPORTED)
        }

        if (history.isNotEmpty()) {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = ::goBack,
            raised = false,
            testTag = "triage_back_button",
          )
        } else {
          Spacer(Modifier.size(TammatTheme.sizes.circleButton + 4.dp))
        }
      }

      AnimatedContent(
        targetState = currentQuestion?.wireName ?: if (activeOutcome?.isEmergency == true) "emergency" else "safe",
        modifier = Modifier.weight(1f).fillMaxWidth(),
        transitionSpec = {
          if (motion.reducedMotion) {
            fadeIn(tween(1)) togetherWith fadeOut(tween(1))
          } else {
            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { dirSign * slidePx }) togetherWith
              (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -dirSign * slidePx })
          }
        },
        label = "triageStepTransition",
      ) { key ->
        val q = SafetyTriage.orderedQuestions.firstOrNull { it.wireName == key }
        if (q != null) {
          TriageQuestionContent(
            question = q,
            onAnswer = { ans -> answerCurrent(q, ans) },
            onCall911 = { dialPhone(context, "911") },
          )
        } else {
          val out = savedOutcomeForAnswers ?: activeOutcome ?: SafetyTriage.outcome(answers)
          if (out.isEmergency) {
            EmergencyOutcomeContent(
              outcome = out,
              onDial = { number -> dialPhone(context, number) },
              onContinue = { onProceedToDocumentation(answers, out) },
            )
          } else {
            SafeOutcomeContent(
              outcome = out,
              onDial = { number -> dialPhone(context, number) },
              onContinue = { onProceedToDocumentation(answers, out) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TriageStepDots(total: Int, activeIndex: Int) {
  val c = TammatTheme.colors
  Row(
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(total) { index ->
      val isCurrent = index == activeIndex
      val isPast = index < activeIndex
      val width by animateDpAsState(
        targetValue = if (isCurrent) 24.dp else 8.dp,
        animationSpec = tween(220),
        label = "stepDotWidth",
      )
      Box(
        modifier =
          Modifier.size(width = width, height = 8.dp)
            .clip(RoundedCornerShape(TammatTheme.radius.chip))
            .background(
              when {
                isCurrent -> c.ink
                isPast -> c.ink2
                else -> c.line
              }
            )
      )
    }
  }
}

@Composable
private fun TriageQuestionContent(
  question: TriageQuestion,
  onAnswer: (TriageAnswer) -> Unit,
  onCall911: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  val (title, helper, icon, tone) =
    when (question) {
      TriageQuestion.INJURY ->
        Quad(s.triageInjuryQuestion, s.triageInjuryHelper, Icons.Rounded.MedicalServices, HaloTone.DANGER)
      TriageQuestion.FIRE ->
        Quad(s.triageFireQuestion, s.triageFireHelper, Icons.Rounded.LocalFireDepartment, HaloTone.DANGER)
      TriageQuestion.IN_TRAFFIC ->
        Quad(s.triageTrafficQuestion, s.triageTrafficHelper, Icons.Rounded.Traffic, HaloTone.WARNING)
      TriageQuestion.CARS_MOVABLE ->
        Quad(s.triageMovableQuestion, s.triageMovableHelper, Icons.Rounded.DirectionsCar, HaloTone.NEUTRAL)
    }

  // Designed so ALL elements + pinned 911 strip fit cleanly at 360x640 WITHOUT scrolling
  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = TammatTheme.spacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.weight(0.6f))

    HaloIcon(icon = icon, tone = tone, contentDescription = title)

    Spacer(Modifier.height(TammatTheme.spacing.lg))

    Text(
      text = title,
      style = TammatTheme.type.title,
      color = c.ink,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = TammatTheme.spacing.xs),
    )

    Spacer(Modifier.height(TammatTheme.spacing.xs))

    Text(
      text = helper,
      style = TammatTheme.type.caption,
      color = c.ink2,
      textAlign = TextAlign.Center,
      maxLines = 2,
    )

    Spacer(Modifier.weight(0.8f))

    // Two large answer cards side by side
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      AnswerCard(
        label = s.triageYes,
        icon = Icons.Rounded.Check,
        onClick = { onAnswer(TriageAnswer.YES) },
        testTag = "triage_answer_yes",
        modifier = Modifier.weight(1f),
      )
      AnswerCard(
        label = s.triageNo,
        icon = Icons.Rounded.Close,
        onClick = { onAnswer(TriageAnswer.NO) },
        testTag = "triage_answer_no",
        modifier = Modifier.weight(1f),
      )
    }

    Spacer(Modifier.height(TammatTheme.spacing.xs))

    TextAction(
      text = s.triageUnsure,
      onClick = { onAnswer(TriageAnswer.UNSURE) },
      testTag = "triage_answer_unsure",
    )

    Spacer(Modifier.height(TammatTheme.spacing.sm))

    // Pinned bottom danger-soft strip with Call 911 pill — ALWAYS visible at 360x640
    Surface(
      modifier = Modifier.fillMaxWidth().padding(bottom = TammatTheme.spacing.md),
      shape = RoundedCornerShape(TammatTheme.radius.control),
      color = c.dangerSoft,
      border = BorderStroke(TammatTheme.sizes.strokeThin, c.danger.copy(alpha = 0.25f)),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(
              horizontal = TammatTheme.spacing.md,
              vertical = TammatTheme.spacing.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = s.triageInDangerNow,
          style = TammatTheme.type.caption,
          color = c.ink,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(TammatTheme.spacing.sm))
        val pillInteraction = remember { MutableInteractionSource() }
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = c.danger,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .pressScale(pillInteraction)
              .clip(RoundedCornerShape(TammatTheme.radius.chip))
              .clickable(
                role = Role.Button,
                interactionSource = pillInteraction,
                indication = ripple(color = c.onAction),
                onClick = onCall911,
              )
              .testTag("triage_pinned_911_button"),
        ) {
          Row(
            modifier =
              Modifier.padding(
                horizontal = TammatTheme.spacing.md,
                vertical = TammatTheme.spacing.xs,
              ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
          ) {
            Icon(
              imageVector = Icons.Rounded.Call,
              contentDescription = null,
              tint = c.onAction,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = s.triageCall911,
              style = TammatTheme.type.caption,
              color = c.onAction,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AnswerCard(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  TammatCard(
    onClick = onClick,
    testTag = testTag,
    contentPadding = TammatTheme.spacing.lg,
    modifier = modifier.height(124.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(CircleShape)
            .background(c.surfaceSunken)
            .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = c.ink,
          modifier = Modifier.size(TammatTheme.sizes.iconMd),
        )
      }
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      Text(
        text = label,
        style = TammatTheme.type.headline,
        color = c.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun EmergencyOutcomeContent(
  outcome: TriageOutcome,
  onDial: (String) -> Unit,
  onContinue: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val otherServices = outcome.services.filter { it != "911" }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(horizontal = TammatTheme.spacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      HaloIcon(icon = Icons.Rounded.Call, tone = HaloTone.DANGER, contentDescription = s.triageEmergencyTitle)
      Spacer(Modifier.height(TammatTheme.spacing.md))
      Text(
        text = s.triageEmergencyTitle,
        style = TammatTheme.type.title,
        color = c.ink,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Text(
        text = s.triageEmergencyBody,
        style = TammatTheme.type.body,
        color = c.ink2,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(TammatTheme.spacing.lg))

      ActionChecklistCard(actions = outcome.actions, strings = s)

      if (otherServices.isNotEmpty()) {
        Spacer(Modifier.height(TammatTheme.spacing.md))
        ServiceChipsRow(services = otherServices, strings = s, onDial = onDial)
      }
      Spacer(Modifier.height(TammatTheme.spacing.md))
    }

    PrimaryButton(
      text = s.triageCall911,
      leadingIcon = Icons.Rounded.Call,
      tone = PrimaryButtonTone.DANGER,
      onClick = { onDial("911") },
      testTag = "triage_emergency_call_911",
    )
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    TextAction(
      text = s.triageEmergencyContinue,
      onClick = onContinue,
      testTag = "triage_emergency_continue",
    )
    Spacer(Modifier.height(TammatTheme.spacing.md))
  }
}

@Composable
private fun SafeOutcomeContent(
  outcome: TriageOutcome,
  onDial: (String) -> Unit,
  onContinue: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(horizontal = TammatTheme.spacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      HaloIcon(icon = Icons.Rounded.Shield, tone = HaloTone.SUCCESS, contentDescription = s.triageSafeTitle)
      Spacer(Modifier.height(TammatTheme.spacing.md))
      Text(
        text = s.triageSafeTitle,
        style = TammatTheme.type.title,
        color = c.ink,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Text(
        text = s.triageSafeBody,
        style = TammatTheme.type.body,
        color = c.ink2,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(TammatTheme.spacing.lg))

      ActionChecklistCard(actions = outcome.actions, strings = s)

      if (outcome.services.isNotEmpty()) {
        Spacer(Modifier.height(TammatTheme.spacing.md))
        ServiceChipsRow(services = outcome.services, strings = s, onDial = onDial)
      }
      Spacer(Modifier.height(TammatTheme.spacing.md))
    }

    PrimaryButton(
      text = s.triageSafeContinue,
      onClick = onContinue,
      testTag = "triage_safe_continue",
    )
    Spacer(Modifier.height(TammatTheme.spacing.lg))
  }
}

@Composable
private fun ActionChecklistCard(
  actions: List<TriageAction>,
  strings: TammatStrings,
) {
  val c = TammatTheme.colors
  TammatCard(modifier = Modifier.fillMaxWidth(), testTag = "triage_actions_card") {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
      actions.forEachIndexed { idx, action ->
        val label =
          when (action) {
            TriageAction.LEAVE_VEHICLE -> strings.triageActionLeaveVehicle
            TriageAction.CALL_EMERGENCY -> strings.triageActionCallEmergency
            TriageAction.HAZARD_LIGHTS -> strings.triageActionHazardLights
            TriageAction.MOVE_TO_SHOULDER -> strings.triageActionMoveToShoulder
            TriageAction.STAY_AWAY_FROM_TRAFFIC -> strings.triageActionStayAway
          }
        val circleBg = if (action.urgent) c.danger else c.surfaceSunken
        val circleFg = if (action.urgent) c.onAction else c.ink

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Box(
            modifier =
              Modifier.size(30.dp)
                .clip(CircleShape)
                .background(circleBg),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "${idx + 1}",
              style = TammatTheme.type.caption,
              color = circleFg,
            )
          }
          Text(
            text = label,
            style = TammatTheme.type.body,
            color = c.ink,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun ServiceChipsRow(
  services: List<String>,
  strings: TammatStrings,
  onDial: (String) -> Unit,
) {
  val c = TammatTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs, Alignment.CenterHorizontally),
  ) {
    services.forEach { code ->
      val label =
        when (code) {
          "997" -> "${strings.emergencyRedCrescent} · 997"
          "998" -> "${strings.emergencyCivilDefense} · 998"
          "993" -> "${strings.emergencyTrafficPolice} · 993"
          else -> code
        }
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.chip),
        color = c.surface,
        border = BorderStroke(TammatTheme.sizes.strokeThin, c.line),
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(TammatTheme.radius.chip))
            .clickable { onDial(code) }
            .testTag("triage_service_chip_$code"),
      ) {
        Row(
          modifier =
            Modifier.padding(
              horizontal = TammatTheme.spacing.md,
              vertical = TammatTheme.spacing.xs,
            ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = null,
            tint = c.ink,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = label,
            style = TammatTheme.type.caption,
            color = c.ink,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun HaloIcon(
  icon: ImageVector,
  tone: HaloTone,
  contentDescription: String,
) {
  val c = TammatTheme.colors
  val (ringColor, iconTint) =
    when (tone) {
      HaloTone.DANGER -> c.dangerSoft to c.danger
      HaloTone.WARNING -> c.warningSoft to c.warning
      HaloTone.SUCCESS -> c.successSoft to c.success
      HaloTone.NEUTRAL -> c.surfaceSunken to c.ink
    }

  Box(
    modifier =
      Modifier.size(108.dp)
        .clip(CircleShape)
        .background(ringColor.copy(alpha = 0.45f)),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(84.dp)
          .clip(CircleShape)
          .background(ringColor),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(62.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(c.raisedHi, c.raisedLo)))
            .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = contentDescription,
          tint = iconTint,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
