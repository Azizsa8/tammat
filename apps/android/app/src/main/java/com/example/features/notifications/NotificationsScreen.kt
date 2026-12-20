package com.example.features.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.ui.TammatUiState
import com.example.ui.components.CircleButton
import com.example.ui.components.EmptyState
import com.example.ui.components.TammatCard
import com.example.ui.components.TextAction
import com.example.ui.components.TopBar
import com.example.ui.components.TruthTag
import com.example.ui.theme.TammatTheme

@Composable
fun NotificationsScreen(
  state: TammatUiState,
  onBack: () -> Unit,
  onMarkAllRead: () -> Unit,
  onOpenNotification: (notificationId: String, caseId: String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
      TopBar(
        title = s.notificationsTitle,
        subtitle = s.notificationsPageSubtitle,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "notifications_back_button",
          )
        },
        trailing = {
          if (state.unreadNotificationsCount > 0) {
            CircleButton(
              icon = Icons.Rounded.DoneAll,
              contentDescription = s.actionMarkAllRead,
              onClick = onMarkAllRead,
              raised = false,
              testTag = "notifications_mark_all_read",
            )
          }
        },
      )

      if (state.notifications.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(TammatTheme.spacing.lg), contentAlignment = Alignment.Center) {
          EmptyState(
            title = s.notificationsTitle,
            body = s.notificationsEmpty,
            icon = Icons.Rounded.Notifications,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(
              horizontal = TammatTheme.spacing.lg,
              vertical = TammatTheme.spacing.md,
            ),
          verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          items(state.notifications, key = { it.id }) { item ->
            val title =
              when {
                isArabic && item.titleAr.isNotBlank() -> item.titleAr
                !isArabic && item.titleEn.isNotBlank() -> item.titleEn
                item.titleKey == "assigned" -> s.notifAssignedTitle
                else -> s.notifPolicyTitle
              }
            val body =
              when {
                isArabic && item.bodyAr.isNotBlank() -> item.bodyAr
                !isArabic && item.bodyEn.isNotBlank() -> item.bodyEn
                item.bodyKey == "assigned" -> s.notifAssignedBody
                else -> s.notifPolicyBody
              }

            TammatCard(
              onClick = { onOpenNotification(item.id, item.caseId) },
              testTag = "notification_card_${item.id}",
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
              ) {
                if (item.isUnread) {
                  Box(
                    modifier =
                      Modifier.size(8.dp)
                        .clip(CircleShape)
                        .background(c.danger),
                  )
                }
                Text(
                  text = title,
                  style = TammatTheme.type.headline,
                  color = c.ink,
                  modifier = Modifier.weight(1f),
                )
                TruthTag(level = item.truthLevel)
              }
              Spacer(Modifier.height(TammatTheme.spacing.xxs))
              Text(text = body, style = TammatTheme.type.body, color = c.ink2)
              Spacer(Modifier.height(TammatTheme.spacing.xs))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = item.timestamp.take(16).replace("T", " "),
                  style = TammatTheme.type.micro,
                  color = c.ink3,
                )
                if (!item.caseId.isNullOrBlank()) {
                  TextAction(
                    text = s.notificationsOpenCase,
                    onClick = { onOpenNotification(item.id, item.caseId) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
