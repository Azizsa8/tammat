package com.example.features.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.domain.DetailsValidator
import com.example.domain.PeopleDetails
import com.example.domain.TruthLevel
import com.example.domain.WitnessRecord
import com.example.ui.components.SecondaryButton
import com.example.ui.components.TammatCard
import com.example.ui.components.TextAction
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme
import java.util.UUID

@Composable
fun DetailsStep5People(
  data: PeopleDetails,
  otherVehicleInvolved: Boolean,
  onChange: (PeopleDetails) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsStepPeople, style = TammatTheme.type.title, color = c.ink)
        TruthTag(level = TruthLevel.REPORTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.md))
      NumberStepperRow(
        label = s.detailsOwnPassengersLabel,
        value = data.ownPassengers,
        minValue = 0,
        maxValue = 8,
        onChange = { onChange(data.copy(ownPassengers = it)) },
        testTagPrefix = "own_passengers",
      )
      if (otherVehicleInvolved) {
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        NumberStepperRow(
          label = s.detailsOtherPassengersLabel,
          value = data.otherPassengers,
          minValue = 0,
          maxValue = 8,
          onChange = { onChange(data.copy(otherPassengers = it)) },
          testTagPrefix = "other_passengers",
        )
      }
    }

    TammatCard {
      Text(text = s.detailsWitnessesTitle, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.sm))

      data.witnesses.forEachIndexed { idx, witness ->
        Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "#${idx + 1}", style = TammatTheme.type.caption, color = c.ink3)
            TextAction(
              text = s.detailsRemoveAction,
              onClick = { onChange(data.copy(witnesses = data.witnesses.filterNot { it.id == witness.id })) },
              testTag = "remove_witness_$idx",
            )
          }
          ValidatedField(
            value = witness.name,
            onValueChange = { nextName ->
              val updated = data.witnesses.map { if (it.id == witness.id) it.copy(name = nextName) else it }
              onChange(data.copy(witnesses = updated))
            },
            label = s.detailsWitnessNamePlaceholder,
            placeholder = s.detailsWitnessNamePlaceholder,
            testTag = "witness_name_$idx",
          )
          ValidatedField(
            value = witness.mobile,
            onValueChange = { nextMobile ->
              val updated = data.witnesses.map { if (it.id == witness.id) it.copy(mobile = nextMobile) else it }
              onChange(data.copy(witnesses = updated))
            },
            label = s.detailsDriverMobileLabel,
            placeholder = s.detailsWitnessMobilePlaceholder,
            keyboardType = KeyboardType.Phone,
            isValid = DetailsValidator.isValidSaudiMobile(witness.mobile),
            errorText = s.detailsDriverMobileError,
            testTag = "witness_mobile_$idx",
          )
          Spacer(Modifier.height(TammatTheme.spacing.xs))
        }
      }

      SecondaryButton(
        text = s.detailsAddWitness,
        leadingIcon = Icons.Rounded.Add,
        onClick = {
          onChange(
            data.copy(
              witnesses = data.witnesses + WitnessRecord(id = "w-${UUID.randomUUID().toString().take(6)}"),
            )
          )
        },
        testTag = "add_witness_button",
      )
    }

    TammatCard {
      Text(text = s.detailsAuthoritiesQuestion, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      YesNoChoiceRow(
        selected = data.authoritiesAttended,
        onSelect = { onChange(data.copy(authoritiesAttended = it)) },
        yesTag = "authorities_yes",
        noTag = "authorities_no",
      )
      if (data.authoritiesAttended == true) {
        Spacer(Modifier.height(TammatTheme.spacing.md))
        ValidatedField(
          value = data.najmReportNumber,
          onValueChange = { onChange(data.copy(najmReportNumber = it)) },
          label = s.detailsNajmReportLabel,
          placeholder = s.detailsNajmReportPlaceholder,
          keyboardType = KeyboardType.Text,
          testTag = "najm_report_number_input",
        )
      }
    }
  }
}
