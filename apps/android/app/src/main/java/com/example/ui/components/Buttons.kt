package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TammatTheme

enum class PrimaryButtonTone {
  ACTION,
  DANGER,
}

@Composable
fun PrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tone: PrimaryButtonTone = PrimaryButtonTone.ACTION,
  enabled: Boolean = true,
  loading: Boolean = false,
  leadingIcon: ImageVector? = null,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  val shape = RoundedCornerShape(TammatTheme.radius.chip)
  val interactionSource = remember { MutableInteractionSource() }
  val interactive = enabled && !loading

  val brush =
    when {
      !enabled -> Brush.verticalGradient(listOf(c.surfaceSunken, c.surfaceSunken))
      tone == PrimaryButtonTone.DANGER -> Brush.verticalGradient(listOf(c.danger, c.danger))
      else -> Brush.verticalGradient(listOf(c.actionHi, c.actionLo))
    }

  val contentColor =
    when {
      !enabled -> c.ink3
      tone == PrimaryButtonTone.DANGER -> c.onAction
      else -> c.onAction
    }

  Box(
    modifier =
      modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .fillMaxWidth()
        .height(TammatTheme.sizes.primaryButtonHeight)
        .then(if (interactive) Modifier.pressScale(interactionSource) else Modifier)
        .clip(shape)
        .background(brush, shape)
        .drawBehind {
          if (enabled && tone == PrimaryButtonTone.ACTION) {
            drawLine(
              color = c.actionHighlight,
              start = Offset(size.height * 0.45f, 1.dp.toPx()),
              end = Offset(size.width - size.height * 0.45f, 1.dp.toPx()),
              strokeWidth = 1.dp.toPx(),
            )
          }
        }
        .clickable(
          enabled = interactive,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(color = contentColor),
          onClick = onClick,
        )
        .padding(horizontal = TammatTheme.spacing.xl),
    contentAlignment = Alignment.Center,
  ) {
    if (loading) {
      CircularProgressIndicator(
        modifier = Modifier.size(TammatTheme.sizes.iconMd),
        color = contentColor,
        strokeWidth = 2.dp,
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (leadingIcon != null) {
          Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(TammatTheme.sizes.iconSm),
          )
          Spacer(Modifier.width(TammatTheme.spacing.xs))
        }
        Text(
          text = text,
          style = TammatTheme.type.headline,
          color = contentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun SecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  loading: Boolean = false,
  leadingIcon: ImageVector? = null,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  val shape = RoundedCornerShape(TammatTheme.radius.chip)
  val interactionSource = remember { MutableInteractionSource() }
  val interactive = enabled && !loading
  val fg = if (enabled) c.ink else c.ink3

  Box(
    modifier =
      modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .fillMaxWidth()
        .height(TammatTheme.sizes.primaryButtonHeight)
        .then(if (interactive) Modifier.pressScale(interactionSource) else Modifier)
        .clip(shape)
        .background(if (enabled) c.surface else c.surfaceSunken, shape)
        .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), shape)
        .clickable(
          enabled = interactive,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(color = c.ink2),
          onClick = onClick,
        )
        .padding(horizontal = TammatTheme.spacing.xl),
    contentAlignment = Alignment.Center,
  ) {
    if (loading) {
      CircularProgressIndicator(
        modifier = Modifier.size(TammatTheme.sizes.iconSm),
        color = fg,
        strokeWidth = 2.dp,
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (leadingIcon != null) {
          Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(TammatTheme.sizes.iconSm),
          )
          Spacer(Modifier.width(TammatTheme.spacing.xs))
        }
        Text(
          text = text,
          style = TammatTheme.type.headline,
          color = fg,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun TextAction(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  val interactionSource = remember { MutableInteractionSource() }
  Box(
    modifier =
      modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(TammatTheme.radius.chip))
        .clickable(
          enabled = enabled,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(color = c.ink2),
          onClick = onClick,
        )
        .padding(horizontal = TammatTheme.spacing.sm, vertical = TammatTheme.spacing.xs),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = TammatTheme.type.caption,
      color = if (enabled) c.ink else c.ink3,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun CircleButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  raised: Boolean = true,
  large: Boolean = false,
  showBadgeDot: Boolean = false,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  val interactionSource = remember { MutableInteractionSource() }
  val discSize = if (large) TammatTheme.sizes.circleButtonLarge else TammatTheme.sizes.circleButton
  val outerRingSize = discSize + 4.dp

  Box(
    modifier =
      modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .minimumInteractiveComponentSize()
        .size(outerRingSize)
        .then(if (enabled) Modifier.pressScale(interactionSource) else Modifier)
        .clip(CircleShape)
        .background(if (raised) c.surfaceSunken else c.surface, CircleShape)
        .clickable(
          enabled = enabled,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = c.ink2),
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(discSize)
          .clip(CircleShape)
          .background(
            brush =
              if (raised) Brush.verticalGradient(listOf(c.raisedHi, c.raisedLo))
              else Brush.verticalGradient(listOf(c.surface, c.surface)),
            shape = CircleShape,
          )
          .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (enabled) c.ink else c.ink3,
        modifier = Modifier.size(TammatTheme.sizes.iconMd),
      )
    }
    if (showBadgeDot) {
      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(TammatTheme.spacing.xxs)
            .size(10.dp)
            .clip(CircleShape)
            .background(c.danger)
            .border(BorderStroke(1.5.dp, c.surface), CircleShape)
      )
    }
  }
}

@Composable
fun QuickAction(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  showBadgeDot: Boolean = false,
  testTag: String? = null,
) {
  Column(
    modifier = modifier.width(76.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
  ) {
    CircleButton(
      icon = icon,
      contentDescription = label,
      onClick = onClick,
      raised = true,
      large = true,
      showBadgeDot = showBadgeDot,
      testTag = testTag,
    )
    Text(
      text = label,
      style = TammatTheme.type.caption,
      color = TammatTheme.colors.ink2,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
