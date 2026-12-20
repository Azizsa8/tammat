package com.example.features.details

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.DetailsValidator
import com.example.domain.OtherDriverDetails
import com.example.domain.SaudiInsurers
import com.example.i18n.AppLanguage
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatField
import com.example.ui.components.TammatSheet
import com.example.ui.theme.TammatTheme
import java.util.UUID

@Composable
fun DetailsStep3OtherDriver(
  caseId: String,
  data: OtherDriverDetails,
  hitAndRun: Boolean,
  useDialogLayout: Boolean,
  onChange: (OtherDriverDetails) -> Unit,
  onToast: (String) -> Unit,
) {
  val context = LocalContext.current
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR

  var showInsurerSheet by remember { mutableStateOf(false) }
  var insurerQuery by remember { mutableStateOf("") }
  var showInviteSheet by remember { mutableStateOf(false) }

  val selectedInsurer = SaudiInsurers.findById(data.insurerId)
  val insurerLabel =
    selectedInsurer?.let { if (isArabic) it.nameAr else it.nameEn }.orEmpty()

  if (hitAndRun) {
    TammatCard {
      Text(text = s.detailsStepOtherDriver, style = TammatTheme.type.title, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      Tag(text = s.detailsHitAndRunNote, tone = TagTone.WARNING)
    }
    return
  }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Text(text = s.detailsStepOtherDriver, style = TammatTheme.type.title, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.md))

      ValidatedField(
        value = data.name,
        onValueChange = { onChange(data.copy(name = it, verifiedFields = data.verifiedFields - "name")) },
        label = s.detailsDriverNameLabel,
        placeholder = s.detailsDriverNamePlaceholder,
        badge = { PartyTruthBadge("name" in data.verifiedFields) },
        testTag = "other_driver_name_input",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))
      ValidatedField(
        value = data.mobile,
        onValueChange = { onChange(data.copy(mobile = it, verifiedFields = data.verifiedFields - "mobile")) },
        label = s.detailsDriverMobileLabel,
        placeholder = "+966 5X XXX XXXX",
        keyboardType = KeyboardType.Phone,
        isValid = DetailsValidator.isValidSaudiMobile(data.mobile),
        errorText = s.detailsDriverMobileError,
        badge = { PartyTruthBadge("mobile" in data.verifiedFields) },
        testTag = "other_driver_mobile_input",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))
      ValidatedField(
        value = data.nationalId,
        onValueChange = {
          val digits = DetailsValidator.normalizeWesternDigits(it).take(10)
          onChange(data.copy(nationalId = digits, verifiedFields = data.verifiedFields - "nationalId"))
        },
        label = s.detailsDriverIdLabel,
        placeholder = s.detailsDriverIdPlaceholder,
        keyboardType = KeyboardType.Number,
        maskWhenUnfocused = true,
        supportingText = s.detailsDriverIdMaskedHint,
        isValid = DetailsValidator.isValidNationalId(data.nationalId),
        errorText = s.detailsDriverIdError,
        badge = { PartyTruthBadge("nationalId" in data.verifiedFields) },
        testTag = "other_driver_id_input",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))
      TammatCard(
        onClick = { showInsurerSheet = true },
        contentPadding = TammatTheme.spacing.sm,
        testTag = "other_driver_insurer_picker",
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(text = s.detailsInsurerLabel, style = TammatTheme.type.micro, color = c.ink3)
            Text(
              text = insurerLabel.ifBlank { s.detailsInsurerSearchPlaceholder },
              style = TammatTheme.type.body,
              color = if (insurerLabel.isBlank()) c.ink3 else c.ink,
            )
          }
          PartyTruthBadge("insurerId" in data.verifiedFields)
        }
      }

      Spacer(Modifier.height(TammatTheme.spacing.md))
      ValidatedField(
        value = data.policyNumber,
        onValueChange = {
          onChange(data.copy(policyNumber = it, verifiedFields = data.verifiedFields - "policyNumber"))
        },
        label = s.detailsPolicyNumberLabel,
        placeholder = "TW-2026-...",
        badge = { PartyTruthBadge("policyNumber" in data.verifiedFields) },
        testTag = "other_driver_policy_input",
      )
    }

    TammatCard {
      Text(text = s.detailsInviteTitle, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(text = s.detailsInviteBody, style = TammatTheme.type.caption, color = c.ink2)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      SecondaryButton(
        text = s.detailsInviteDriverButton,
        leadingIcon = Icons.Rounded.QrCode2,
        onClick = {
          if (data.inviteLink.isNullOrBlank()) {
            val token = UUID.randomUUID().toString().take(6).uppercase()
            onChange(data.copy(inviteLink = "https://tammat.sa/invite/${caseId.takeLast(6)}/$token"))
          }
          showInviteSheet = true
        },
        testTag = "invite_other_driver_button",
      )
    }
  }

  TammatSheet(
    visible = showInsurerSheet,
    title = s.detailsInsurerLabel,
    onDismiss = { showInsurerSheet = false },
    useDialogLayout = useDialogLayout,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
      TammatField(
        value = insurerQuery,
        onValueChange = { insurerQuery = it },
        label = s.detailsInsurerLabel,
        placeholder = s.detailsInsurerSearchPlaceholder,
        testTag = "insurer_search_input",
      )
      val filtered = remember(insurerQuery) { SaudiInsurers.search(insurerQuery) }
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
      ) {
        items(filtered, key = { it.id }) { ins ->
          TammatCard(
            onClick = {
              onChange(data.copy(insurerId = ins.id, verifiedFields = data.verifiedFields - "insurerId"))
              showInsurerSheet = false
            },
            contentPadding = TammatTheme.spacing.sm,
            testTag = "insurer_option_${ins.id}",
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = if (isArabic) ins.nameAr else ins.nameEn,
                  style = TammatTheme.type.body,
                  color = c.ink,
                )
                Text(
                  text = if (isArabic) ins.nameEn else ins.nameAr,
                  style = TammatTheme.type.micro,
                  color = c.ink3,
                )
              }
              if (data.insurerId == ins.id) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = c.ink)
              }
            }
          }
        }
      }
    }
  }

  TammatSheet(
    visible = showInviteSheet,
    title = s.detailsInviteTitle,
    onDismiss = { showInviteSheet = false },
    useDialogLayout = useDialogLayout,
  ) {
    val link = data.inviteLink ?: "https://tammat.sa/invite/demo"
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
    ) {
      InviteQrCanvas(payload = link)
      Text(
        text = link,
        style = TammatTheme.type.caption,
        color = c.ink,
        modifier =
          Modifier.clickable {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText("Tammat Invite", link))
            onToast(s.detailsInviteLinkCopied)
          },
      )
      SecondaryButton(
        text = s.actionCopyHash,
        leadingIcon = Icons.Rounded.ContentCopy,
        onClick = {
          val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
          cb?.setPrimaryClip(ClipData.newPlainText("Tammat Invite", link))
          onToast(s.detailsInviteLinkCopied)
        },
        testTag = "copy_invite_link_button",
      )
      SecondaryButton(
        text = s.detailsInviteSimulateConfirm,
        onClick = {
          onChange(
            data.copy(
              verifiedFields = setOf("name", "mobile", "nationalId", "insurerId", "policyNumber"),
            )
          )
          showInviteSheet = false
        },
        testTag = "simulate_party_confirm_button",
      )
    }
  }
}
