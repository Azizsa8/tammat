package com.example.features.review

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatSheet
import com.example.ui.theme.TammatTheme

@Composable
fun ReportSubmittedScreen(
  reference: String,
  onCopyToast: (String) -> Unit,
  onDone: () -> Unit,
  shouldPromptPush: Boolean = false,
  onPushPromptDismissed: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onDone)
  val context = LocalContext.current
  val c = TammatTheme.colors
  val s = TammatTheme.strings

  val alreadyGranted =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
  var showPushSheet by remember(shouldPromptPush, alreadyGranted) {
    mutableStateOf(shouldPromptPush && !alreadyGranted)
  }
  val permLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      showPushSheet = false
      onPushPromptDismissed()
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 600.dp)
          .verticalScroll(rememberScrollState())
          .padding(TammatTheme.spacing.lg),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
    ) {
      Spacer(Modifier.height(TammatTheme.spacing.md))

      // Green check halo (two soft rings around raised disc)
      Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(116.dp).clip(CircleShape).background(c.successSoft.copy(alpha = 0.4f)))
        Box(modifier = Modifier.size(92.dp).clip(CircleShape).background(c.successSoft.copy(alpha = 0.78f)))
        Box(
          modifier =
            Modifier.size(68.dp)
              .clip(CircleShape)
              .background(Brush.verticalGradient(listOf(c.raisedHi, c.successSoft))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Rounded.Check,
            contentDescription = s.submittedTitle,
            tint = c.success,
            modifier = Modifier.size(34.dp),
          )
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = s.submittedTitle,
          style = TammatTheme.type.display,
          color = c.ink,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(
          text = s.submittedSubtitle,
          style = TammatTheme.type.body,
          color = c.ink2,
          textAlign = TextAlign.Center,
        )
      }

      // Copyable monospace reference card
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.card),
        color = c.surface,
        border = BorderStroke(1.dp, c.line),
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(TammatTheme.radius.card))
            .clickable {
              val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cb?.setPrimaryClip(ClipData.newPlainText("Tammat Reference", reference))
              onCopyToast(s.submittedCopiedToast)
            }
            .testTag("submitted_reference_card"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.lg),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
        ) {
          Text(text = s.submittedRefLabel, style = TammatTheme.type.caption, color = c.ink3)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
          ) {
            Text(
              text = reference,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.SemiBold,
              fontSize = 26.sp,
              letterSpacing = 1.5.sp,
              color = c.ink,
            )
            Icon(
              Icons.Rounded.ContentCopy,
              contentDescription = s.actionCopyHash,
              tint = c.ink2,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = s.submittedRefQuoteHint,
            style = TammatTheme.type.micro,
            color = c.ink2,
            textAlign = TextAlign.Center,
          )
        }
      }

      // Vertical next-steps timeline
      TammatCard {
        Text(text = s.submittedNextStepsTitle, style = TammatTheme.type.headline, color = c.ink)
        Spacer(Modifier.height(TammatTheme.spacing.md))
        TimelineRow(done = true, title = s.submittedStepSent, badge = s.submittedStepNow, icon = Icons.Rounded.Check)
        TimelineConnector()
        TimelineRow(done = false, title = s.submittedStepAssigned, badge = null, icon = Icons.Rounded.PersonSearch)
        TimelineConnector()
        TimelineRow(done = false, title = s.submittedStepReview, badge = null, icon = Icons.Rounded.RateReview)
        TimelineConnector()
        TimelineRow(done = false, title = s.submittedStepDecision, badge = null, icon = Icons.Rounded.Gavel)
      }

      Spacer(Modifier.weight(1f))

      PrimaryButton(
        text = s.submittedDone,
        onClick = onDone,
        testTag = "submitted_done_button",
      )
    }
  }

  if (showPushSheet) {
    TammatSheet(
      visible = true,
      title = s.pushPromptTitle,
      onDismiss = {
        showPushSheet = false
        onPushPromptDismissed()
      },
      useDialogLayout = false,
    ) {
      Text(text = s.pushPromptBody, style = TammatTheme.type.body, color = c.ink2)
      Spacer(Modifier.height(TammatTheme.spacing.lg))
      PrimaryButton(
        text = s.pushPromptEnable,
        onClick = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          } else {
            showPushSheet = false
            onPushPromptDismissed()
          }
        },
        testTag = "push_prompt_enable_button",
      )
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      SecondaryButton(
        text = s.pushPromptLater,
        onClick = {
          showPushSheet = false
          onPushPromptDismissed()
        },
        testTag = "push_prompt_later_button",
      )
    }
  }
}

@Composable
private fun TimelineRow(
  done: Boolean,
  title: String,
  badge: String?,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
  val c = TammatTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(34.dp)
          .clip(CircleShape)
          .background(if (done) c.successSoft else c.surfaceSunken),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = if (done) c.success else c.ink3,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(TammatTheme.spacing.sm))
    Text(
      text = title,
      style = TammatTheme.type.body,
      color = if (done) c.ink else c.ink2,
      modifier = Modifier.weight(1f),
    )
    if (!badge.isNullOrBlank()) {
      Tag(text = badge, tone = TagTone.SUCCESS)
    }
  }
}

@Composable
private fun TimelineConnector() {
  Box(
    modifier =
      Modifier.padding(start = 16.dp)
        .size(width = 2.dp, height = 18.dp)
        .background(TammatTheme.colors.line)
  )
}
