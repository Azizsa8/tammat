package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TammatTheme

data class ChipOption<T>(
  val value: T,
  val label: String,
  val testTag: String? = null,
)

@Composable
fun <T> ChipGroup(
  options: List<ChipOption<T>>,
  selected: T,
  onSelected: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val chipShape = RoundedCornerShape(TammatTheme.radius.chip)
  Row(
    modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
  ) {
    options.forEach { option ->
      val isSelected = option.value == selected
      val interactionSource = remember { MutableInteractionSource() }
      Box(
        modifier =
          Modifier.then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource)
            .clip(chipShape)
            .background(if (isSelected) c.surfaceSunken else c.surface, chipShape)
            .border(
              BorderStroke(
                width = if (isSelected) 1.5.dp else TammatTheme.sizes.strokeThin,
                color = if (isSelected) c.ink else c.line,
              ),
              chipShape,
            )
            .clickable(
              role = Role.RadioButton,
              interactionSource = interactionSource,
              indication = ripple(color = c.ink2),
              onClick = { onSelected(option.value) },
            )
            .padding(
              horizontal = TammatTheme.spacing.md,
              vertical = TammatTheme.spacing.sm,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
        ) {
          if (isSelected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = c.ink,
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = option.label,
            style = TammatTheme.type.caption,
            color = if (isSelected) c.ink else c.ink2,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
fun StepBar(
  currentStep: Int,
  totalSteps: Int,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val safeTotal = totalSteps.coerceAtLeast(1)
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
  ) {
    for (step in 1..safeTotal) {
      val filled = step <= currentStep
      Box(
        modifier =
          Modifier.weight(1f)
            .height(6.dp)
            .clip(RoundedCornerShape(TammatTheme.radius.chip))
            .background(if (filled) c.action else c.surfaceSunken)
      )
    }
  }
}

enum class FieldKind {
  TEXT,
  PHONE,
  PLATE,
  DATE,
}

@Composable
fun TammatField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  kind: FieldKind = FieldKind.TEXT,
  enabled: Boolean = true,
  singleLine: Boolean = true,
  supportingText: String? = null,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  val keyboardOptions =
    when (kind) {
      FieldKind.PHONE -> KeyboardOptions(keyboardType = KeyboardType.Phone)
      FieldKind.DATE -> KeyboardOptions(keyboardType = KeyboardType.Number)
      FieldKind.PLATE -> KeyboardOptions(keyboardType = KeyboardType.Text)
      FieldKind.TEXT -> KeyboardOptions(keyboardType = KeyboardType.Text)
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = TammatTheme.type.caption,
      color = c.ink2,
      modifier = Modifier.padding(bottom = TammatTheme.spacing.xs),
    )
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      enabled = enabled,
      singleLine = singleLine,
      placeholder = {
        Text(
          text = placeholder,
          style = TammatTheme.type.body,
          color = c.ink3,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      textStyle = TammatTheme.type.body.copy(color = c.ink),
      shape = RoundedCornerShape(TammatTheme.radius.control),
      keyboardOptions = keyboardOptions,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = c.ink,
          unfocusedBorderColor = c.line,
          focusedContainerColor = c.surface,
          unfocusedContainerColor = c.surfaceSunken,
          disabledContainerColor = c.surfaceSunken,
          disabledBorderColor = c.line,
          focusedTextColor = c.ink,
          unfocusedTextColor = c.ink,
          cursorColor = c.ink,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
    if (!supportingText.isNullOrBlank()) {
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(
        text = supportingText,
        style = TammatTheme.type.micro,
        color = c.ink3,
      )
    }
  }
}

@Composable
fun TammatToggle(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  title: String,
  modifier: Modifier = Modifier,
  description: String? = null,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(TammatTheme.radius.control))
        .clickable(enabled = enabled, onClick = { onCheckedChange(!checked) })
        .padding(vertical = TammatTheme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = TammatTheme.spacing.md)) {
      Text(text = title, style = TammatTheme.type.headline, color = c.ink)
      if (!description.isNullOrBlank()) {
        Spacer(Modifier.height(TammatTheme.spacing.xxs))
        Text(text = description, style = TammatTheme.type.caption, color = c.ink2)
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = c.onAction,
          checkedTrackColor = c.action,
          uncheckedThumbColor = c.ink2,
          uncheckedTrackColor = c.surfaceSunken,
          uncheckedBorderColor = c.line,
        ),
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
fun TammatCheckbox(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(TammatTheme.radius.control))
        .clickable(enabled = enabled, onClick = { onCheckedChange(!checked) })
        .padding(vertical = TammatTheme.spacing.xxs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors =
        CheckboxDefaults.colors(
          checkedColor = c.action,
          uncheckedColor = c.ink2,
          checkmarkColor = c.onAction,
        ),
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
    Spacer(Modifier.width(TammatTheme.spacing.xs))
    Text(text = label, style = TammatTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
  }
}
