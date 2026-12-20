package com.example.features.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.example.data.DriverProfile
import com.example.data.NotificationItem
import com.example.data.TammatCase
import com.example.domain.TruthLevel
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusPin
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatSheet
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme

fun dialPhone(context: android.content.Context, phone: String) {
  val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
  runCatching { context.startActivity(intent) }
}

@Composable
fun EmergencySheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  val services =
    listOf(
      Triple("911", s.emergencyUnified, Icons.Rounded.Warning),
      Triple("997", s.emergencyRedCrescent, Icons.Rounded.LocalHospital),
      Triple("998", s.emergencyCivilDefense, Icons.Rounded.Security),
      Triple("993", s.emergencyTrafficPolice, Icons.Rounded.LocalPolice),
    )

  TammatSheet(
    visible = visible,
    title = s.emergencyTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    Text(text = s.emergencySubtitle, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.md))
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
      services.forEach { (number, label, icon) ->
        EmergencyRow(
          number = number,
          label = label,
          icon = icon,
          onCall = { dialPhone(context, number) },
        )
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.md))
    SecondaryButton(
      text = s.actionClose,
      onClick = onDismiss,
      testTag = "emergency_close_button",
    )
  }
}

@Composable
private fun EmergencyRow(
  number: String,
  label: String,
  icon: ImageVector,
  onCall: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  TammatCard(
    onClick = onCall,
    contentPadding = TammatTheme.spacing.md,
    testTag = "emergency_call_$number",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(tone = TagTone.DANGER, icon = icon, contentDescription = label)
      Column(modifier = Modifier.weight(1f)) {
        Text(text = label, style = TammatTheme.type.headline, color = c.ink)
        Text(text = number, style = TammatTheme.type.caption, color = c.ink2)
      }
      CircleButton(
        icon = Icons.Rounded.Call,
        contentDescription = "${s.actionCall} $number",
        onClick = onCall,
        raised = true,
        testTag = "emergency_dial_btn_$number",
      )
    }
  }
}

@Composable
fun NotificationsSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  notifications: List<NotificationItem>,
  onMarkAllRead: () -> Unit,
  onDismiss: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  TammatSheet(
    visible = visible,
    title = s.notificationsTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    if (notifications.isEmpty()) {
      Text(text = s.notificationsEmpty, style = TammatTheme.type.body, color = c.ink2)
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
        notifications.forEach { n ->
          val title = if (n.titleKey == "assigned") s.notifAssignedTitle else s.notifPolicyTitle
          val body = if (n.bodyKey == "assigned") s.notifAssignedBody else s.notifPolicyBody
          TammatCard(contentPadding = TammatTheme.spacing.md) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            ) {
              StatusPin(
                tone = if (n.isUnread) TagTone.WARNING else TagTone.NEUTRAL,
                icon = Icons.Rounded.Notifications,
                contentDescription = title,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = TammatTheme.type.headline, color = c.ink)
                Spacer(Modifier.height(TammatTheme.spacing.xxs))
                Text(text = body, style = TammatTheme.type.caption, color = c.ink2)
                Spacer(Modifier.height(TammatTheme.spacing.xs))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(text = n.timestamp, style = TammatTheme.type.micro, color = c.ink3)
                  TruthTag(level = n.truthLevel)
                }
              }
            }
          }
        }
      }
      if (notifications.any { it.isUnread }) {
        Spacer(Modifier.height(TammatTheme.spacing.md))
        PrimaryButton(
          text = s.actionMarkAllRead,
          onClick = onMarkAllRead,
          testTag = "notifications_mark_read_button",
        )
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    SecondaryButton(text = s.actionClose, onClick = onDismiss)
  }
}

@Composable
fun TowRequestSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  TammatSheet(
    visible = visible,
    title = s.towTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(tone = TagTone.NEUTRAL, icon = Icons.Rounded.LocalShipping, contentDescription = s.towTitle)
      Text(text = s.towBody, style = TammatTheme.type.body, color = c.ink2, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(TammatTheme.spacing.lg))
    PrimaryButton(
      text = s.towConfirmAction,
      onClick = onConfirm,
      testTag = "tow_confirm_button",
    )
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    SecondaryButton(text = s.actionCancel, onClick = onDismiss)
  }
}

@Composable
fun DocumentsSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  driver: DriverProfile?,
  activeCase: TammatCase?,
  onOpenCaseDetail: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  TammatSheet(
    visible = visible,
    title = s.documentsTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
      TammatCard(contentPadding = TammatTheme.spacing.md) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          StatusPin(tone = TagTone.SUCCESS, icon = Icons.Rounded.Shield, contentDescription = s.documentsPolicyRow)
          Column(modifier = Modifier.weight(1f)) {
            Text(text = s.documentsPolicyRow, style = TammatTheme.type.headline, color = c.ink)
            if (driver != null) {
              Text(
                text = "${driver.policyNumber} · ${driver.policyValidUntil}",
                style = TammatTheme.type.caption,
                color = c.ink2,
              )
            }
          }
          TruthTag(level = TruthLevel.VERIFIED)
        }
      }
      if (activeCase != null) {
        TammatCard(
          onClick = {
            onDismiss()
            onOpenCaseDetail(activeCase.id)
          },
          contentPadding = TammatTheme.spacing.md,
          testTag = "documents_active_manifest_card",
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
          ) {
            StatusPin(tone = TagTone.NEUTRAL, icon = Icons.Rounded.Description, contentDescription = s.documentsManifestRow)
            Column(modifier = Modifier.weight(1f)) {
              Text(text = s.documentsManifestRow, style = TammatTheme.type.headline, color = c.ink)
              Text(
                text = "${activeCase.referenceCode} · ${s.casesEvidenceCount(activeCase.evidence.size)}",
                style = TammatTheme.type.caption,
                color = c.ink2,
              )
            }
            TruthTag(level = TruthLevel.REPORTED)
          }
        }
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.md))
    SecondaryButton(text = s.actionClose, onClick = onDismiss)
  }
}

@Composable
fun HomeMenuSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  onOpenVehicles: () -> Unit,
  onOpenCases: () -> Unit,
  onOpenSettings: () -> Unit,
  onToggleLanguage: () -> Unit,
  onDismiss: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  TammatSheet(
    visible = visible,
    title = s.menuTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      MenuRow(s.menuVehicles, Icons.Rounded.DirectionsCar, "menu_vehicles") {
        onDismiss()
        onOpenVehicles()
      }
      MenuRow(s.menuCases, Icons.Rounded.Folder, "menu_cases") {
        onDismiss()
        onOpenCases()
      }
      MenuRow(s.menuSettings, Icons.Rounded.Settings, "menu_settings") {
        onDismiss()
        onOpenSettings()
      }
      MenuRow(s.menuLanguageToggle, Icons.Rounded.Translate, "menu_language_toggle") {
        onToggleLanguage()
        onDismiss()
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.md))
    SecondaryButton(text = s.actionClose, onClick = onDismiss)
  }
}

@Composable
private fun MenuRow(
  label: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
) {
  val c = TammatTheme.colors
  TammatCard(
    onClick = onClick,
    contentPadding = TammatTheme.spacing.md,
    testTag = testTag,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      StatusPin(tone = TagTone.NEUTRAL, icon = icon, contentDescription = label)
      Text(text = label, style = TammatTheme.type.headline, color = c.ink)
    }
  }
}
