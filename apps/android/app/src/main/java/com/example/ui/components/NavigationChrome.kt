package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.TammatStrings
import com.example.ui.theme.TammatTheme

enum class TammatTab(
  val route: String,
  val testTag: String,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
) {
  HOME("home", "tab_home", Icons.Filled.Home, Icons.Outlined.Home),
  CASES("cases", "tab_cases", Icons.Filled.Folder, Icons.Outlined.Folder),
  REPORT("report", "tab_report", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
  SETTINGS("settings", "tab_settings", Icons.Filled.Settings, Icons.Outlined.Settings);

  fun label(strings: TammatStrings): String =
    when (this) {
      HOME -> strings.navHome
      CASES -> strings.navCases
      REPORT -> strings.navReport
      SETTINGS -> strings.navSettings
    }
}

@Composable
fun TopBar(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val c = TammatTheme.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = TammatTheme.spacing.lg,
          vertical = TammatTheme.spacing.md,
        ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
  ) {
    if (leading != null) {
      leading()
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = TammatTheme.type.display,
        color = c.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(TammatTheme.spacing.xxs))
        Text(
          text = subtitle,
          style = TammatTheme.type.caption,
          color = c.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (trailing != null) {
      trailing()
    }
  }
}

@Composable
fun TammatTabBar(
  selectedTab: TammatTab,
  onSelect: (TammatTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = c.surface,
    shadowElevation = 0.dp,
    border = BorderStroke(TammatTheme.sizes.strokeThin, c.line),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .height(TammatTheme.sizes.tabBarHeight)
          .padding(horizontal = TammatTheme.spacing.md),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      TammatTab.entries.forEach { tab ->
        val isActive = tab == selectedTab
        val interactionSource = remember { MutableInteractionSource() }
        val label = tab.label(s)
        Box(
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .testTag(tab.testTag)
              .semantics { selected = isActive }
              .pressScale(interactionSource)
              .clip(RoundedCornerShape(TammatTheme.radius.control))
              .clickable(
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = ripple(color = c.ink2),
                onClick = { onSelect(tab) },
              )
              .padding(vertical = TammatTheme.spacing.xs),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
          ) {
            Icon(
              imageVector = if (isActive) tab.activeIcon else tab.inactiveIcon,
              contentDescription = label,
              tint = if (isActive) c.ink else c.ink3,
              modifier = Modifier.size(TammatTheme.sizes.iconLg),
            )
            Box(
              modifier =
                Modifier.size(5.dp)
                  .clip(CircleShape)
                  .background(if (isActive) c.ink else c.surface)
            )
          }
        }
      }
    }
  }
}

@Composable
fun TammatNavRail(
  selectedTab: TammatTab,
  onSelect: (TammatTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Column(
    modifier =
      modifier
        .fillMaxHeight()
        .width(TammatTheme.sizes.railWidth)
        .background(c.surface)
        .border(BorderStroke(TammatTheme.sizes.strokeThin, c.line))
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding()
        .padding(vertical = TammatTheme.spacing.xl, horizontal = TammatTheme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
  ) {
    Text(
      text = s.appName,
      style = TammatTheme.type.headline,
      color = c.ink,
      maxLines = 1,
      modifier = Modifier.padding(bottom = TammatTheme.spacing.sm),
    )
    TammatTab.entries.forEach { tab ->
      val isActive = tab == selectedTab
      val interactionSource = remember { MutableInteractionSource() }
      val label = tab.label(s)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("${tab.testTag}_rail")
            .semantics { selected = isActive }
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(TammatTheme.radius.control))
            .background(if (isActive) c.surfaceSunken else c.surface)
            .clickable(
              role = Role.Tab,
              interactionSource = interactionSource,
              indication = ripple(color = c.ink2),
              onClick = { onSelect(tab) },
            )
            .padding(vertical = TammatTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
      ) {
        Icon(
          imageVector = if (isActive) tab.activeIcon else tab.inactiveIcon,
          contentDescription = label,
          tint = if (isActive) c.ink else c.ink3,
          modifier = Modifier.size(TammatTheme.sizes.iconMd),
        )
        Text(
          text = label,
          style = TammatTheme.type.micro,
          color = if (isActive) c.ink else c.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
