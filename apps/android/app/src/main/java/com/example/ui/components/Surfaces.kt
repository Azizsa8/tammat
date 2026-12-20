package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.TruthLevel
import com.example.ui.theme.TammatTheme

fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier = composed {
  val isPressed by interactionSource.collectIsPressedAsState()
  val motion = TammatTheme.motion
  val targetScale = if (isPressed && !motion.reducedMotion) motion.pressScale else 1f
  val scale by
    animateFloatAsState(
      targetValue = targetScale,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = Spring.StiffnessHigh,
        ),
      label = "pressScale",
    )
  this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

@Composable
fun TammatCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  testTag: String? = null,
  contentPadding: Dp = TammatTheme.spacing.lg,
  content: @Composable ColumnScope.() -> Unit,
) {
  val c = TammatTheme.colors
  val r = TammatTheme.radius
  val shape = RoundedCornerShape(r.card)
  val interactionSource = remember { MutableInteractionSource() }

  val baseModifier =
    modifier
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .then(if (onClick != null) Modifier.pressScale(interactionSource) else Modifier)
      .shadow(
        elevation = 2.dp,
        shape = shape,
        ambientColor = c.shadowAmbient,
        spotColor = c.shadowAmbient,
        clip = false,
      )
      .shadow(
        elevation = 16.dp,
        shape = shape,
        ambientColor = c.shadowKey,
        spotColor = c.shadowKey,
        clip = false,
      )
      .clip(shape)
      .background(c.surface, shape)
      .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), shape)
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = c.ink2),
            onClick = onClick,
          )
        } else {
          Modifier
        }
      )

  Column(modifier = baseModifier.padding(contentPadding), content = content)
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = TammatTheme.type.caption,
      color = TammatTheme.colors.ink2,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (trailing != null) {
      Spacer(Modifier.width(TammatTheme.spacing.xs))
      trailing()
    }
  }
}

@Composable
fun TammatDivider(modifier: Modifier = Modifier) {
  HorizontalDivider(
    modifier = modifier.fillMaxWidth(),
    thickness = TammatTheme.sizes.strokeThin,
    color = TammatTheme.colors.line,
  )
}

enum class TagTone {
  NEUTRAL,
  SUCCESS,
  WARNING,
  DANGER,
}

@Composable
fun Tag(
  text: String,
  tone: TagTone = TagTone.NEUTRAL,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
) {
  val c = TammatTheme.colors
  val (bg, fg) =
    when (tone) {
      TagTone.NEUTRAL -> c.surfaceSunken to c.ink2
      TagTone.SUCCESS -> c.successSoft to c.success
      TagTone.WARNING -> c.warningSoft to c.warning
      TagTone.DANGER -> c.dangerSoft to c.danger
    }
  // Use ink for high AA contrast on soft tints where saturated text is lighter in light mode
  val textColor =
    when {
      tone == TagTone.NEUTRAL -> c.ink2
      !c.isDark && tone == TagTone.WARNING -> c.ink
      !c.isDark && tone == TagTone.SUCCESS -> c.ink
      else -> fg
    }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(TammatTheme.radius.chip),
    color = bg,
    border = BorderStroke(TammatTheme.sizes.strokeThin, fg.copy(alpha = 0.22f)),
  ) {
    Row(
      modifier =
        Modifier.padding(
          horizontal = TammatTheme.spacing.sm,
          vertical = TammatTheme.spacing.xxs,
        ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = fg,
          modifier = Modifier.size(12.dp),
        )
      }
      Text(
        text = text,
        style = TammatTheme.type.micro,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun TruthTag(
  level: TruthLevel,
  modifier: Modifier = Modifier,
) {
  val s = TammatTheme.strings
  val (label, tone) =
    when (level) {
      TruthLevel.REPORTED -> s.truthReported to TagTone.NEUTRAL
      TruthLevel.SUGGESTED -> s.truthSuggested to TagTone.WARNING
      TruthLevel.VERIFIED -> s.truthVerified to TagTone.SUCCESS
      TruthLevel.REVIEWED -> s.truthReviewed to TagTone.SUCCESS
      TruthLevel.OFFICIAL -> s.truthOfficial to TagTone.SUCCESS
    }
  Tag(text = label, tone = tone, modifier = modifier)
}

@Composable
fun StatusPin(
  tone: TagTone,
  icon: ImageVector,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val (bg, fg) =
    when (tone) {
      TagTone.NEUTRAL -> c.surfaceSunken to c.ink2
      TagTone.SUCCESS -> c.successSoft to c.success
      TagTone.WARNING -> c.warningSoft to c.warning
      TagTone.DANGER -> c.dangerSoft to c.danger
    }
  Box(
    modifier =
      modifier
        .size(TammatTheme.sizes.statusPin)
        .clip(CircleShape)
        .background(bg)
        .border(BorderStroke(TammatTheme.sizes.strokeThin, fg.copy(alpha = 0.25f)), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = fg,
      modifier = Modifier.size(TammatTheme.sizes.iconSm),
    )
  }
}

@Composable
fun TammatAvatar(
  initials: String,
  modifier: Modifier = Modifier,
  size: Dp = TammatTheme.sizes.circleButtonLarge,
) {
  val c = TammatTheme.colors
  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(c.surfaceSunken)
        .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials,
      style = TammatTheme.type.headline,
      color = c.ink,
      maxLines = 1,
    )
  }
}
