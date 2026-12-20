package com.example.features.details

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.RoadType
import com.example.domain.TruthLevel
import com.example.domain.WhenWhereDetails
import com.example.i18n.AppLanguage
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.SecondaryButton
import com.example.ui.components.TammatCard
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.launch

@Composable
fun DetailsStep1WhenWhere(
  data: WhenWhereDetails,
  onChange: (WhenWhereDetails) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR

  fun updateCoords(lat: Double, lon: Double) {
    onChange(data.copy(latitude = lat, longitude = lon))
    scope.launch {
      val resolved = reverseGeocodeAddress(context, lat, lon, isArabic)
      onChange(data.copy(latitude = lat, longitude = lon, address = resolved))
    }
  }

  val locationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      val coords = resolveLastKnownLocation(context)
      if (coords != null) {
        updateCoords(coords.first, coords.second)
      } else {
        updateCoords(data.latitude, data.longitude)
      }
    }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsStepWhenWhere, style = TammatTheme.type.title, color = c.ink)
        TruthTag(level = TruthLevel.REPORTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.md))

      ValidatedField(
        value = data.dateTime,
        onValueChange = { onChange(data.copy(dateTime = it)) },
        label = s.detailsDateTimeLabel,
        placeholder = s.detailsDateTimePlaceholder,
        keyboardType = KeyboardType.Number,
        supportingText = s.detailsDateTimeHelper,
        testTag = "details_datetime_input",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))

      LocationMapCard(
        latitude = data.latitude,
        longitude = data.longitude,
        onLocationChanged = { lat, lon -> updateCoords(lat, lon) },
        onRequestGps = {
          locationPermLauncher.launch(
            arrayOf(
              Manifest.permission.ACCESS_FINE_LOCATION,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            )
          )
        },
      )

      Spacer(Modifier.height(TammatTheme.spacing.xs))
      Text(
        text = s.detailsLocationPinHint,
        style = TammatTheme.type.micro,
        color = c.ink3,
      )

      Spacer(Modifier.height(TammatTheme.spacing.sm))
      SecondaryButton(
        text = s.detailsUseMyLocation,
        leadingIcon = Icons.Rounded.MyLocation,
        onClick = {
          locationPermLauncher.launch(
            arrayOf(
              Manifest.permission.ACCESS_FINE_LOCATION,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            )
          )
        },
        testTag = "details_use_location_button",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))
      ValidatedField(
        value = data.address,
        onValueChange = { onChange(data.copy(address = it)) },
        label = s.detailsAddressLabel,
        placeholder = s.detailsAddressPlaceholder,
        testTag = "details_address_input",
      )
    }

    TammatCard {
      Text(text = s.detailsRoadTypeLabel, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      ChipGroup(
        options =
          listOf(
            ChipOption(RoadType.CITY_STREET, s.detailsRoadCityStreet, "road_city"),
            ChipOption(RoadType.HIGHWAY, s.detailsRoadHighway, "road_highway"),
            ChipOption(RoadType.PARKING, s.detailsRoadParking, "road_parking"),
            ChipOption(RoadType.ROUNDABOUT, s.detailsRoadRoundabout, "road_roundabout"),
            ChipOption(RoadType.INTERSECTION, s.detailsRoadIntersection, "road_intersection"),
          ),
        selected = data.roadType,
        onSelected = { onChange(data.copy(roadType = it)) },
      )
    }
  }
}
