package com.example.features.vehicle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.SaudiPlate
import com.example.i18n.AppLanguage
import com.example.i18n.TammatStrings
import com.example.ui.TammatUiState
import com.example.ui.components.CircleButton
import com.example.ui.components.FieldKind
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatField
import com.example.ui.components.TammatSheet
import com.example.ui.components.TopBar
import com.example.ui.components.TruthTag
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.TammatTheme

fun carColorLabel(colorKey: String, s: TammatStrings): String =
  when (CarPaintToken.fromWire(colorKey)) {
    CarPaintToken.BLACK -> s.colorBlack
    CarPaintToken.WHITE -> s.colorWhite
    CarPaintToken.SILVER -> s.colorSilver
    CarPaintToken.GREY -> s.colorGrey
    CarPaintToken.NAVY -> s.colorNavy
    CarPaintToken.BURGUNDY -> s.colorBurgundy
  }

@Composable
fun VehiclesScreen(
  state: TammatUiState,
  useDialogForSheet: Boolean,
  onBack: () -> Unit,
  onSelectVehicle: (String) -> Unit,
  onAddVehicle: (
    make: String,
    model: String,
    year: Int,
    colorKey: String,
    plateLettersAr: String,
    plateDigits: String,
    vin: String?,
  ) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  var showAddSheet by remember { mutableStateOf(false) }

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
        title = s.vehiclesTitle,
        subtitle = s.vehiclesSubtitle,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "vehicles_back_button",
          )
        },
      )
    }

    items(state.vehicles, key = { it.id }) { vehicle ->
      val paint = CarPaintToken.fromWire(vehicle.colorKey)
      TammatCard(
        onClick = { onSelectVehicle(vehicle.id) },
        testTag = "vehicle_card_${vehicle.id}",
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
        ) {
          Box(
            modifier =
              Modifier.size(width = 88.dp, height = 64.dp)
                .clip(RoundedCornerShape(TammatTheme.radius.control))
                .background(c.surfaceSunken),
            contentAlignment = Alignment.Center,
          ) {
            Car3D(
              colorKey = vehicle.colorKey,
              view = CarView.HERO,
              interactive = false,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  if (isArabic) "${vehicle.makeAr} ${vehicle.modelAr} ${vehicle.year}"
                  else "${vehicle.makeEn} ${vehicle.modelEn} ${vehicle.year}",
                style = TammatTheme.type.headline,
                color = c.ink,
                modifier = Modifier.weight(1f),
              )
              if (vehicle.isSelected) {
                Tag(text = s.vehiclesSelectedTag, tone = TagTone.SUCCESS)
              }
            }
            Spacer(Modifier.height(TammatTheme.spacing.xxs))
            Text(
              text = "${vehicle.plateAr}  ·  ${vehicle.plateEn}",
              style = TammatTheme.type.caption,
              color = c.ink2,
            )
            Spacer(Modifier.height(TammatTheme.spacing.xs))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
            ) {
              Box(
                modifier =
                  Modifier.size(12.dp)
                    .clip(CircleShape)
                    .background(paint.base)
                    .border(BorderStroke(1.dp, c.line), CircleShape)
              )
              Text(
                text = carColorLabel(vehicle.colorKey, s),
                style = TammatTheme.type.micro,
                color = c.ink2,
              )
              Spacer(Modifier.width(TammatTheme.spacing.xs))
              TruthTag(level = vehicle.truthLevel)
            }
          }
        }
        if (!vehicle.isSelected) {
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          SecondaryButton(
            text = s.vehiclesSetActive,
            onClick = { onSelectVehicle(vehicle.id) },
            testTag = "select_vehicle_${vehicle.id}",
          )
        }
      }
    }

    item {
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      PrimaryButton(
        text = s.vehiclesAddAction,
        leadingIcon = Icons.Rounded.Add,
        onClick = { showAddSheet = true },
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        testTag = "vehicles_add_button",
      )
    }
  }

  AddVehicleSheet(
    visible = showAddSheet,
    useDialogLayout = useDialogForSheet,
    onDismiss = { showAddSheet = false },
    onSubmit = { make, model, year, colorKey, letters, digits, vin ->
      onAddVehicle(make, model, year, colorKey, letters, digits, vin)
      showAddSheet = false
    },
  )
}

@Composable
private fun AddVehicleSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  onDismiss: () -> Unit,
  onSubmit: (
    make: String,
    model: String,
    year: Int,
    colorKey: String,
    plateLettersAr: String,
    plateDigits: String,
    vin: String?,
  ) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  var make by rememberSaveable { mutableStateOf("") }
  var model by rememberSaveable { mutableStateOf("") }
  var yearText by rememberSaveable { mutableStateOf("2025") }
  var selectedColor by rememberSaveable { mutableStateOf(CarPaintToken.WHITE.wireName) }
  var plateLetters by rememberSaveable { mutableStateOf("أ ب د") }
  var plateDigits by rememberSaveable { mutableStateOf("4521") }
  var vin by rememberSaveable { mutableStateOf("") }

  val cleanDigits = SaudiPlate.toWesternDigits(plateDigits)
  val latinPreview = SaudiPlate.formatLatinPlate(plateLetters, cleanDigits)
  val letterCount = plateLetters.count { it.isLetter() }
  val isValid = make.isNotBlank() && model.isNotBlank() && letterCount == 3 && cleanDigits.isNotEmpty()

  TammatSheet(
    visible = visible,
    title = s.vehiclesSheetTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    TammatField(
      value = make,
      onValueChange = { make = it },
      label = s.vehiclesMakeLabel,
      placeholder = s.vehiclesMakePlaceholder,
      testTag = "add_vehicle_make",
    )
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatField(
      value = model,
      onValueChange = { model = it },
      label = s.vehiclesModelLabel,
      placeholder = s.vehiclesModelPlaceholder,
      testTag = "add_vehicle_model",
    )
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatField(
      value = yearText,
      onValueChange = { yearText = SaudiPlate.toWesternDigits(it) },
      label = s.vehiclesYearLabel,
      placeholder = s.vehiclesYearPlaceholder,
      kind = FieldKind.DATE,
      testTag = "add_vehicle_year",
    )
    Spacer(Modifier.height(TammatTheme.spacing.md))
    Text(text = s.vehiclesColorLabel, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
    ) {
      CarPaintToken.entries.forEach { swatch ->
        val isPicked = swatch.wireName == selectedColor
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(40.dp)
              .clip(CircleShape)
              .background(swatch.base)
              .border(
                BorderStroke(if (isPicked) 2.5.dp else 1.dp, if (isPicked) c.ink else c.line),
                CircleShape,
              )
              .clickable { selectedColor = swatch.wireName }
              .testTag("swatch_${swatch.wireName}"),
          contentAlignment = Alignment.Center,
        ) {
          if (isPicked) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = carColorLabel(swatch.wireName, s),
              tint = if (swatch == CarPaintToken.WHITE || swatch == CarPaintToken.SILVER) c.ink else c.onAction,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.md))
    TammatField(
      value = plateLetters,
      onValueChange = { plateLetters = it },
      label = s.vehiclesPlateLettersLabel,
      placeholder = s.vehiclesPlateLettersPlaceholder,
      kind = FieldKind.PLATE,
      testTag = "add_vehicle_plate_letters",
    )
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatField(
      value = plateDigits,
      onValueChange = { plateDigits = SaudiPlate.toWesternDigits(it) },
      label = s.vehiclesPlateDigitsLabel,
      placeholder = s.vehiclesPlateDigitsPlaceholder,
      kind = FieldKind.DATE,
      testTag = "add_vehicle_plate_digits",
    )
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatCard(contentPadding = TammatTheme.spacing.sm) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.vehiclesPlateLatinPreview, style = TammatTheme.type.micro, color = c.ink2)
        Text(
          text = latinPreview.ifBlank { "—" },
          style = TammatTheme.type.headline,
          color = c.ink,
        )
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    TammatField(
      value = vin,
      onValueChange = { vin = it },
      label = s.vehiclesVinLabel,
      placeholder = s.vehiclesVinPlaceholder,
      testTag = "add_vehicle_vin",
    )
    if (!isValid) {
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Text(text = s.vehiclesValidationHint, style = TammatTheme.type.micro, color = c.ink3)
    }
    Spacer(Modifier.height(TammatTheme.spacing.lg))
    PrimaryButton(
      text = s.actionSave,
      enabled = isValid,
      onClick = {
        val parsedYear = yearText.toIntOrNull()?.coerceIn(1990, 2030) ?: 2024
        onSubmit(make, model, parsedYear, selectedColor, plateLetters, cleanDigits, vin.ifBlank { null })
      },
      testTag = "add_vehicle_submit_button",
    )
  }
}
