package com.example.features.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Person
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.CaseState
import com.example.features.cases.caseStateLabel
import com.example.i18n.AppLanguage
import com.example.ui.TammatUiState
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.CircleButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPin
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatDivider
import com.example.ui.components.TammatToggle
import com.example.ui.components.TopBar
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
  state: TammatUiState,
  onLanguageChange: (AppLanguage) -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  onOpenVehicles: () -> Unit,
  onOpenDeveloper: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val driver = state.driver

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = TammatTheme.spacing.sm,
        bottom = TammatTheme.spacing.xxl,
      ),
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
  ) {
    item {
      TopBar(title = s.settingsTitle, subtitle = s.settingsSubtitle)
    }

    item {
      Column(
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        SectionHeader(title = s.settingsLanguageSection)
        TammatCard {
          ChipGroup(
            options =
              listOf(
                ChipOption(AppLanguage.AR, s.settingsLanguageArabic, "lang_ar_chip"),
                ChipOption(AppLanguage.EN, s.settingsLanguageEnglish, "lang_en_chip"),
              ),
            selected = state.preferences.language,
            onSelected = onLanguageChange,
          )
        }
      }
    }

    item {
      Column(
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        SectionHeader(title = s.settingsAppearanceSection)
        TammatCard {
          ChipGroup(
            options =
              listOf(
                ChipOption(ThemeMode.SYSTEM, s.settingsThemeSystem, "theme_system_chip"),
                ChipOption(ThemeMode.LIGHT, s.settingsThemeLight, "theme_light_chip"),
                ChipOption(ThemeMode.DARK, s.settingsThemeDark, "theme_dark_chip"),
              ),
            selected = state.preferences.themeMode,
            onSelected = onThemeModeChange,
          )
        }
      }
    }

    if (driver != null) {
      item {
        Column(
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          SectionHeader(title = s.settingsDriverSection)
          TammatCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            ) {
              StatusPin(
                tone = TagTone.NEUTRAL,
                icon = Icons.Rounded.Person,
                contentDescription = s.settingsDriverSection,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (isArabic) driver.nameAr else driver.nameEn,
                  style = TammatTheme.type.headline,
                  color = c.ink,
                )
                Text(
                  text = s.driverRoleLabel,
                  style = TammatTheme.type.caption,
                  color = c.ink2,
                )
              }
              TruthTag(level = driver.truthLevel)
            }
            Spacer(Modifier.height(TammatTheme.spacing.md))
            TammatDivider()
            Spacer(Modifier.height(TammatTheme.spacing.sm))
            ProfileRow(
              label = s.settingsInsurerLabel,
              value = "${if (isArabic) driver.insurerAr else driver.insurerEn} · ${driver.policyNumber}",
            )
            Spacer(Modifier.height(TammatTheme.spacing.xs))
            ProfileRow(
              label = s.settingsPlateLabel,
              value = if (isArabic) driver.plateAr else driver.plateEn,
            )
          }
        }
      }
    }

    item {
      Column(
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        SectionHeader(title = s.settingsVehiclesSection)
        TammatCard(onClick = onOpenVehicles, testTag = "settings_open_vehicles") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
          ) {
            StatusPin(
              tone = TagTone.NEUTRAL,
              icon = Icons.Rounded.DirectionsCar,
              contentDescription = s.settingsVehiclesSection,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = s.settingsVehiclesOpen,
                style = TammatTheme.type.headline,
                color = c.ink,
              )
              val v = state.selectedVehicle
              Text(
                text =
                  if (v != null) {
                    "${if (isArabic) v.modelAr else v.modelEn} ${v.year} · ${v.plateEn}"
                  } else {
                    s.vehiclesSubtitle
                  },
                style = TammatTheme.type.caption,
                color = c.ink2,
              )
            }
          }
        }
      }
    }

    item {
      Column(
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        SectionHeader(title = s.settingsDeveloperSection)
        TammatCard(onClick = onOpenDeveloper, testTag = "settings_open_developer") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
          ) {
            StatusPin(
              tone = if (state.preferences.simulateFailureEnabled) TagTone.WARNING else TagTone.NEUTRAL,
              icon = Icons.Rounded.Code,
              contentDescription = s.settingsDeveloperSection,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = s.settingsDeveloperOpen,
                style = TammatTheme.type.headline,
                color = c.ink,
              )
              Text(
                text = s.settingsLatencyInfo,
                style = TammatTheme.type.caption,
                color = c.ink2,
              )
            }
          }
        }
      }
    }

    item {
      Text(
        text = s.settingsRulesNotice,
        style = TammatTheme.type.micro,
        color = c.ink3,
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeveloperSettingsScreen(
  state: TammatUiState,
  onBack: () -> Unit,
  onSimulateFailureChange: (Boolean) -> Unit,
  onResetLocalData: () -> Unit,
  onJumpCaseToState: (caseId: String, state: CaseState) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var targetCaseId by remember(state.cases) {
    mutableStateOf(state.cases.firstOrNull()?.id ?: "")
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = TammatTheme.spacing.sm,
        bottom = TammatTheme.spacing.xxl,
      ),
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
  ) {
    item {
      TopBar(
        title = s.settingsDeveloperTitle,
        subtitle = s.settingsDeveloperSubtitle,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "dev_settings_back_button",
          )
        },
      )
    }

    item {
      TammatCard(modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg)) {
        TammatToggle(
          checked = state.preferences.simulateFailureEnabled,
          onCheckedChange = onSimulateFailureChange,
          title = s.settingsSimulateFailureTitle,
          description = s.settingsSimulateFailureDesc,
          testTag = "dev_simulate_failure_toggle",
        )
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        TammatDivider()
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        Text(text = s.settingsLatencyInfo, style = TammatTheme.type.caption, color = c.ink2)
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(text = s.settingsLocalStorageNote, style = TammatTheme.type.caption, color = c.ink2)
      }
    }

    if (state.cases.isNotEmpty()) {
      item {
        TammatCard(modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg)) {
          Text(text = s.devJumpStateTitle, style = TammatTheme.type.headline, color = c.ink)
          Spacer(Modifier.height(TammatTheme.spacing.xxs))
          Text(text = s.devJumpStateDesc, style = TammatTheme.type.caption, color = c.ink2)
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          ChipGroup(
            options = state.cases.map { ChipOption(it.id, it.referenceCode, "dev_case_${it.id}") },
            selected = targetCaseId,
            onSelected = { targetCaseId = it },
          )
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
          ) {
            CaseState.entries.forEach { st ->
              androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(TammatTheme.radius.chip),
                color = c.surfaceSunken,
                border = androidx.compose.foundation.BorderStroke(1.dp, c.line),
                onClick = {
                  if (targetCaseId.isNotBlank()) onJumpCaseToState(targetCaseId, st)
                },
                modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp),
              ) {
                androidx.compose.foundation.layout.Box(
                  contentAlignment = Alignment.Center,
                  modifier = androidx.compose.ui.Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.sm),
                ) {
                  Text(
                    text = caseStateLabel(st, s),
                    style = TammatTheme.type.caption,
                    color = c.ink,
                  )
                }
              }
            }
          }
        }
      }
    }

    item {
      TammatCard(modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg)) {
        Text(text = s.settingsResetDesc, style = TammatTheme.type.body, color = c.ink2)
        Spacer(Modifier.height(TammatTheme.spacing.md))
        SecondaryButton(
          text = s.actionResetDemo,
          loading = state.isRefreshing,
          onClick = onResetLocalData,
          testTag = "dev_reset_data_button",
        )
      }
    }
  }
}

@Composable
private fun ProfileRow(label: String, value: String) {
  val c = TammatTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = TammatTheme.type.caption, color = c.ink2)
    Text(text = value, style = TammatTheme.type.caption, color = c.ink)
  }
}
