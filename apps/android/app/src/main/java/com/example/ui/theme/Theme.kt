package com.example.ui.theme

import android.animation.ValueAnimator
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.ArStrings
import com.example.i18n.EnStrings
import com.example.i18n.LocalStrings
import com.example.i18n.TammatStrings

enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

@Immutable
data class TammatSpacing(
  val xxs: Dp = 4.dp,
  val xs: Dp = 8.dp,
  val sm: Dp = 12.dp,
  val md: Dp = 16.dp,
  val lg: Dp = 20.dp,
  val xl: Dp = 24.dp,
  val xxl: Dp = 32.dp,
  val xxxl: Dp = 40.dp,
  val section: Dp = 56.dp,
)

@Immutable
data class TammatRadius(
  val card: Dp = 26.dp,
  val control: Dp = 18.dp,
  val chip: Dp = 999.dp,
)

@Immutable
data class TammatSizes(
  val primaryButtonHeight: Dp = 56.dp,
  val circleButton: Dp = 44.dp,
  val circleButtonLarge: Dp = 56.dp,
  val minTouchTarget: Dp = 48.dp,
  val statusPin: Dp = 34.dp,
  val tabBarHeight: Dp = 72.dp,
  val railWidth: Dp = 88.dp,
  val maxContentWidth: Dp = 1200.dp,
  val strokeThin: Dp = 1.dp,
  val iconSm: Dp = 18.dp,
  val iconMd: Dp = 22.dp,
  val iconLg: Dp = 26.dp,
)

@Immutable
data class TammatMotion(
  val reducedMotion: Boolean = false,
  val pressScale: Float = 0.97f,
  val pressDurationMs: Int = 120,
  val pageTransitionMs: Int = 220,
  val pageSlideOffset: Dp = 8.dp,
)

val LocalTammatColors = staticCompositionLocalOf { LightTammatColors }
val LocalTammatTypography = staticCompositionLocalOf { tammatTypographyFor(isArabic = true) }
val LocalTammatSpacing = staticCompositionLocalOf { TammatSpacing() }
val LocalTammatRadius = staticCompositionLocalOf { TammatRadius() }
val LocalTammatSizes = staticCompositionLocalOf { TammatSizes() }
val LocalTammatMotion = staticCompositionLocalOf { TammatMotion() }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.AR }

object TammatTheme {
  val colors: TammatColors
    @Composable @ReadOnlyComposable get() = LocalTammatColors.current

  val type: TammatTypography
    @Composable @ReadOnlyComposable get() = LocalTammatTypography.current

  val spacing: TammatSpacing
    @Composable @ReadOnlyComposable get() = LocalTammatSpacing.current

  val radius: TammatRadius
    @Composable @ReadOnlyComposable get() = LocalTammatRadius.current

  val sizes: TammatSizes
    @Composable @ReadOnlyComposable get() = LocalTammatSizes.current

  val motion: TammatMotion
    @Composable @ReadOnlyComposable get() = LocalTammatMotion.current

  val language: AppLanguage
    @Composable @ReadOnlyComposable get() = LocalAppLanguage.current

  val strings: TammatStrings
    @Composable @ReadOnlyComposable get() = LocalStrings.current
}

private fun toMaterialColorScheme(c: TammatColors) =
  if (c.isDark) {
    darkColorScheme(
      primary = c.action,
      onPrimary = c.onAction,
      secondary = c.ink2,
      onSecondary = c.surface,
      background = c.canvas,
      onBackground = c.ink,
      surface = c.surface,
      onSurface = c.ink,
      surfaceVariant = c.surfaceSunken,
      onSurfaceVariant = c.ink2,
      outline = c.line,
      outlineVariant = c.line,
      error = c.danger,
      onError = c.surface,
      errorContainer = c.dangerSoft,
      onErrorContainer = c.danger,
    )
  } else {
    lightColorScheme(
      primary = c.action,
      onPrimary = c.onAction,
      secondary = c.ink2,
      onSecondary = c.surface,
      background = c.canvas,
      onBackground = c.ink,
      surface = c.surface,
      onSurface = c.ink,
      surfaceVariant = c.surfaceSunken,
      onSurfaceVariant = c.ink2,
      outline = c.line,
      outlineVariant = c.line,
      error = c.danger,
      onError = c.surface,
      errorContainer = c.dangerSoft,
      onErrorContainer = c.danger,
    )
  }

@Composable
fun TammatAppTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  language: AppLanguage = AppLanguage.AR,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val useDark =
    when (themeMode) {
      ThemeMode.SYSTEM -> systemDark
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
    }

  val colors = if (useDark) DarkTammatColors else LightTammatColors
  val isArabic = language == AppLanguage.AR
  val typography = remember(isArabic) { tammatTypographyFor(isArabic) }
  val strings = if (isArabic) ArStrings else EnStrings
  val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
  val reducedMotion = remember {
    try {
      !ValueAnimator.areAnimatorsEnabled()
    } catch (_: Throwable) {
      false
    }
  }
  val radius = TammatRadius()
  val shapes =
    remember(radius) {
      Shapes(
        small = RoundedCornerShape(radius.chip),
        medium = RoundedCornerShape(radius.control),
        large = RoundedCornerShape(radius.card),
      )
    }
  val materialColors = remember(colors) { toMaterialColorScheme(colors) }
  val materialTypography = remember(typography) { materialTypographyFor(typography) }

  CompositionLocalProvider(
    LocalTammatColors provides colors,
    LocalTammatTypography provides typography,
    LocalTammatSpacing provides TammatSpacing(),
    LocalTammatRadius provides radius,
    LocalTammatSizes provides TammatSizes(),
    LocalTammatMotion provides TammatMotion(reducedMotion = reducedMotion),
    LocalAppLanguage provides language,
    LocalStrings provides strings,
    LocalLayoutDirection provides layoutDirection,
  ) {
    MaterialTheme(
      colorScheme = materialColors,
      typography = materialTypography,
      shapes = shapes,
      content = content,
    )
  }
}
