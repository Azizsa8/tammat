package com.example.features.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.SummaryDrafter
import com.example.domain.OtherVehicleDetails
import com.example.domain.SaudiPlate
import com.example.domain.TruthLevel
import com.example.features.capture.loadThumbnailBitmap
import com.example.features.vehicle.carColorLabel
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatToggle
import com.example.ui.components.TruthTag
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.launch

@Composable
fun DetailsStep2OtherVehicle(
  data: OtherVehicleDetails,
  otherPlatePhotoPath: String?,
  onChange: (OtherVehicleDetails) -> Unit,
  onToast: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var readingPlate by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsStepOtherVehicle, style = TammatTheme.type.title, color = c.ink)
        TruthTag(level = TruthLevel.REPORTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Text(text = s.detailsOtherVehicleQuestion, style = TammatTheme.type.body, color = c.ink2)
      Spacer(Modifier.height(TammatTheme.spacing.md))

      YesNoChoiceRow(
        selected = data.involved,
        onSelect = { onChange(data.copy(involved = it)) },
        yesTag = "other_vehicle_yes",
        noTag = "other_vehicle_no",
      )
    }

    if (data.involved == true) {
      TammatCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          ValidatedField(
            value = data.plateLettersAr,
            onValueChange = { onChange(data.copy(plateLettersAr = it.take(6))) },
            label = s.detailsOtherPlateLetters,
            placeholder = s.vehiclesPlateLettersPlaceholder,
            modifier = Modifier.weight(1f),
            testTag = "other_plate_letters_input",
          )
          ValidatedField(
            value = data.plateDigits,
            onValueChange = { onChange(data.copy(plateDigits = SaudiPlate.toWesternDigits(it))) },
            label = s.detailsOtherPlateDigits,
            placeholder = s.vehiclesPlateDigitsPlaceholder,
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(1f),
            testTag = "other_plate_digits_input",
          )
        }

        if (data.plateLatin.isNotBlank()) {
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
          ) {
            Text(text = s.vehiclesPlateLatinPreview, style = TammatTheme.type.micro, color = c.ink3)
            Tag(text = data.plateLatin, tone = TagTone.NEUTRAL)
          }
        }

        Spacer(Modifier.height(TammatTheme.spacing.sm))
        SecondaryButton(
          text = if (readingPlate) s.detailsReadingPlate else s.detailsReadPlateFromPhoto,
          leadingIcon = Icons.Rounded.DocumentScanner,
          enabled = !readingPlate,
          onClick = {
            if (otherPlatePhotoPath.isNullOrBlank()) {
              onToast(s.detailsNoOtherPlatePhoto)
              return@SecondaryButton
            }
            scope.launch {
              readingPlate = true
              val bmp = loadThumbnailBitmap(otherPlatePhotoPath, maxDim = 960)
              if (bmp == null) {
                readingPlate = false
                onToast(s.detailsNoOtherPlatePhoto)
                return@launch
              }
              SummaryDrafter.readSaudiPlateFromPhoto(bmp)
                .onSuccess { (letters, digits) ->
                  onChange(data.copy(plateLettersAr = letters, plateDigits = digits))
                }
                .onFailure {
                  onToast(s.detailsPlateReadFailed)
                }
              readingPlate = false
            }
          },
          testTag = "read_plate_from_photo_button",
        )

        Spacer(Modifier.height(TammatTheme.spacing.md))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          ValidatedField(
            value = data.make,
            onValueChange = { onChange(data.copy(make = it)) },
            label = s.vehiclesMakeLabel,
            placeholder = s.vehiclesMakePlaceholder,
            modifier = Modifier.weight(1f),
            testTag = "other_vehicle_make_input",
          )
          ValidatedField(
            value = data.model,
            onValueChange = { onChange(data.copy(model = it)) },
            label = s.vehiclesModelLabel,
            placeholder = s.vehiclesModelPlaceholder,
            modifier = Modifier.weight(1f),
            testTag = "other_vehicle_model_input",
          )
        }

        Spacer(Modifier.height(TammatTheme.spacing.md))
        Text(text = s.vehiclesColorLabel, style = TammatTheme.type.caption, color = c.ink2)
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
        ) {
          CarPaintToken.entries.forEach { paint ->
            val selected = data.colorKey == paint.wireName
            Surface(
              shape = RoundedCornerShape(TammatTheme.radius.chip),
              color = if (selected) c.surfaceSunken else c.surface,
              border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.ink else c.line),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(TammatTheme.radius.chip))
                  .clickable { onChange(data.copy(colorKey = paint.wireName)) }
                  .testTag("other_color_${paint.wireName}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.sm, vertical = TammatTheme.spacing.xs),
              ) {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(paint.base))
                Text(
                  text = carColorLabel(paint.wireName, s),
                  style = TammatTheme.type.caption,
                  color = c.ink,
                )
              }
            }
          }
        }

        Spacer(Modifier.height(TammatTheme.spacing.md))
        NumberStepperRow(
          label = s.detailsVehicleCountLabel,
          value = data.vehicleCount,
          minValue = 1,
          maxValue = 5,
          onChange = { onChange(data.copy(vehicleCount = it)) },
          testTagPrefix = "vehicle_count",
        )
      }

      TammatCard {
        TammatToggle(
          checked = data.hitAndRun,
          onCheckedChange = { onChange(data.copy(hitAndRun = it)) },
          title = s.detailsHitAndRunTitle,
          description = s.detailsHitAndRunDesc,
          testTag = "hit_and_run_toggle",
        )
        if (data.hitAndRun) {
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Tag(text = s.detailsHitAndRunNote, tone = TagTone.WARNING)
        }
      }
    }
  }
}
