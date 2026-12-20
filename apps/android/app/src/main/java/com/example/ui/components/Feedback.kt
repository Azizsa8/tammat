package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.TammatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TammatSheet(
  visible: Boolean,
  title: String,
  onDismiss: () -> Unit,
  useDialogLayout: Boolean,
  content: @Composable ColumnScope.() -> Unit,
) {
  if (!visible) return
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  if (useDialogLayout) {
    Dialog(
      onDismissRequest = onDismiss,
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        modifier =
          Modifier.padding(TammatTheme.spacing.xl)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .shadow(20.dp, RoundedCornerShape(TammatTheme.radius.card), ambientColor = c.floatShadow, spotColor = c.floatShadow),
        shape = RoundedCornerShape(TammatTheme.radius.card),
        color = c.surface,
        border = BorderStroke(TammatTheme.sizes.strokeThin, c.line),
      ) {
        Column(
          modifier =
            Modifier.padding(TammatTheme.spacing.xl)
              .verticalScroll(rememberScrollState()),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(text = title, style = TammatTheme.type.title, color = c.ink, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(TammatTheme.spacing.sm))
            CircleButton(
              icon = Icons.Rounded.Close,
              contentDescription = s.actionClose,
              onClick = onDismiss,
              raised = false,
              testTag = "sheet_close_button",
            )
          }
          Spacer(Modifier.height(TammatTheme.spacing.md))
          content()
        }
      }
    }
  } else {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = onDismiss,
      sheetState = sheetState,
      containerColor = c.surface,
      contentColor = c.ink,
      shape = RoundedCornerShape(topStart = TammatTheme.radius.card, topEnd = TammatTheme.radius.card),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = TammatTheme.spacing.lg)
            .padding(bottom = TammatTheme.spacing.xl)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
      ) {
        Text(text = title, style = TammatTheme.type.title, color = c.ink)
        Spacer(Modifier.height(TammatTheme.spacing.md))
        content()
      }
    }
  }
}

@Composable
fun TammatToast(
  message: String?,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val reduced = TammatTheme.motion.reducedMotion
  AnimatedVisibility(
    visible = !message.isNullOrBlank(),
    enter = if (reduced) fadeIn(tween(1)) else fadeIn(tween(180)) + slideInVertically { it / 2 },
    exit = if (reduced) fadeOut(tween(1)) else fadeOut(tween(160)) + slideOutVertically { it / 2 },
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(TammatTheme.radius.chip),
      color = c.action,
      contentColor = c.onAction,
      modifier =
        Modifier.padding(horizontal = TammatTheme.spacing.lg)
          .shadow(16.dp, RoundedCornerShape(TammatTheme.radius.chip), ambientColor = c.floatShadow, spotColor = c.floatShadow)
          .testTag("toast_banner"),
    ) {
      Text(
        text = message.orEmpty(),
        style = TammatTheme.type.caption,
        color = c.onAction,
        modifier =
          Modifier.padding(
            horizontal = TammatTheme.spacing.lg,
            vertical = TammatTheme.spacing.sm,
          ),
      )
    }
  }
}

@Composable
fun Skeleton(
  modifier: Modifier = Modifier,
  height: Dp = 20.dp,
  cornerRadius: Dp = TammatTheme.radius.control,
) {
  val c = TammatTheme.colors
  val reduced = TammatTheme.motion.reducedMotion
  val alpha =
    if (reduced) {
      0.5f
    } else {
      val transition = rememberInfiniteTransition(label = "skeleton")
      val value by
        transition.animateFloat(
          initialValue = 0.35f,
          targetValue = 0.85f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 850, easing = LinearEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "skeletonAlpha",
        )
      value
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(cornerRadius))
        .background(
          Brush.horizontalGradient(
            listOf(
              c.surfaceSunken.copy(alpha = alpha),
              c.line.copy(alpha = alpha),
              c.surfaceSunken.copy(alpha = alpha),
            )
          )
        )
  )
}

@Composable
fun EmptyState(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  icon: ImageVector = Icons.Rounded.Inbox,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  val c = TammatTheme.colors
  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "empty_state") {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.lg),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(
        tone = TagTone.NEUTRAL,
        icon = icon,
        contentDescription = title,
      )
      Text(
        text = title,
        style = TammatTheme.type.headline,
        color = c.ink,
        textAlign = TextAlign.Center,
      )
      Text(
        text = body,
        style = TammatTheme.type.body,
        color = c.ink2,
        textAlign = TextAlign.Center,
      )
      if (!actionLabel.isNullOrBlank() && onAction != null) {
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        SecondaryButton(
          text = actionLabel,
          onClick = onAction,
          testTag = "empty_state_action",
        )
      }
    }
  }
}

@Composable
fun ErrorState(
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
  whatHappened: String? = null,
  dataSafeMessage: String? = null,
  nextStepMessage: String? = null,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "error_state") {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        StatusPin(
          tone = TagTone.DANGER,
          icon = Icons.Rounded.ErrorOutline,
          contentDescription = s.errorTitle,
        )
        Text(text = s.errorTitle, style = TammatTheme.type.headline, color = c.ink)
      }
      Text(
        text = whatHappened ?: s.errorNetworkMessage,
        style = TammatTheme.type.body,
        color = c.ink,
      )
      Text(
        text = dataSafeMessage ?: s.errorDataSafe,
        style = TammatTheme.type.caption,
        color = c.success,
      )
      Text(
        text = nextStepMessage ?: s.errorNextStep,
        style = TammatTheme.type.caption,
        color = c.ink2,
      )
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      SecondaryButton(
        text = s.actionRetry,
        onClick = onRetry,
        testTag = "error_retry_button",
      )
    }
  }
}

@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Box(
    modifier = modifier.fillMaxSize().background(c.canvas).testTag("loading_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
    ) {
      RoadLoader(modifier = Modifier.size(width = 150.dp, height = 70.dp))
      Text(text = s.loadingLabel, style = TammatTheme.type.caption, color = c.ink2)
    }
  }
}
