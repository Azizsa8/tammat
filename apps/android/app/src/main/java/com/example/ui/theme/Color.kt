package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class TammatColors(
  val canvas: Color,
  val surface: Color,
  val surfaceSunken: Color,
  val line: Color,
  val ink: Color,
  val ink2: Color,
  val ink3: Color,
  val action: Color,
  val onAction: Color,
  val success: Color,
  val successSoft: Color,
  val danger: Color,
  val dangerSoft: Color,
  val warning: Color,
  val warningSoft: Color,
  val raisedHi: Color,
  val raisedLo: Color,
  val actionHi: Color,
  val actionLo: Color,
  val actionHighlight: Color,
  val shadowAmbient: Color,
  val shadowKey: Color,
  val floatShadow: Color,
  val isDark: Boolean,
)

val LightTammatColors =
  TammatColors(
    canvas = Color(0xFFEEF0F3),
    surface = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFE6E8EC),
    line = Color(0xFFE2E4E8),
    ink = Color(0xFF121316),
    ink2 = Color(0xFF5C616A),
    ink3 = Color(0xFF9DA2AA),
    action = Color(0xFF121316),
    onAction = Color(0xFFFFFFFF),
    success = Color(0xFF2FBF71),
    successSoft = Color(0xFFD8F6E5),
    danger = Color(0xFFEE3F2C),
    dangerSoft = Color(0xFFFDE1DC),
    warning = Color(0xFFE9A800),
    warningSoft = Color(0xFFFCF0CC),
    raisedHi = Color(0xFFFFFFFF),
    raisedLo = Color(0xFFE8EAEE),
    actionHi = Color(0xFF383B42),
    actionLo = Color(0xFF08090B),
    actionHighlight = Color(0x33FFFFFF),
    shadowAmbient = Color(0x0A000000),
    shadowKey = Color(0x0F121316),
    floatShadow = Color(0x24121316),
    isDark = false,
  )

val DarkTammatColors =
  TammatColors(
    canvas = Color(0xFF0D0E10),
    surface = Color(0xFF17191C),
    surfaceSunken = Color(0xFF101113),
    line = Color(0xFF26292E),
    ink = Color(0xFFF3F4F6),
    ink2 = Color(0xFFA3A8B0),
    ink3 = Color(0xFF6A7079),
    action = Color(0xFFF3F4F6),
    onAction = Color(0xFF121316),
    success = Color(0xFF3DD685),
    successSoft = Color(0xFF123323),
    danger = Color(0xFFFF5A47),
    dangerSoft = Color(0xFF3A1612),
    warning = Color(0xFFF5BF2A),
    warningSoft = Color(0xFF3A2E0A),
    raisedHi = Color(0xFF23262B),
    raisedLo = Color(0xFF131518),
    actionHi = Color(0xFFFFFFFF),
    actionLo = Color(0xFFD6D9DE),
    actionHighlight = Color(0x40FFFFFF),
    shadowAmbient = Color(0x33000000),
    shadowKey = Color(0x52000000),
    floatShadow = Color(0x66000000),
    isDark = true,
  )

enum class CarPaintToken(
  val wireName: String,
  val base: Color,
  val accentHighlight: Color,
  val deepShadow: Color,
) {
  BLACK("black", Color(0xFF1A1C20), Color(0xFF4A4F5A), Color(0xFF0A0B0E)),
  WHITE("white", Color(0xFFF1F3F6), Color(0xFFFFFFFF), Color(0xFFC2C7D0)),
  SILVER("silver", Color(0xFFB7BDC6), Color(0xFFE6EAF0), Color(0xFF727882)),
  GREY("grey", Color(0xFF5D636D), Color(0xFF8C939E), Color(0xFF2D3138)),
  NAVY("navy", Color(0xFF1F3047), Color(0xFF496285), Color(0xFF0F1824)),
  BURGUNDY("burgundy", Color(0xFF5E1D27), Color(0xFF8D3A47), Color(0xFF2E0D12));

  companion object {
    fun fromWire(value: String): CarPaintToken =
      entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: BLACK
  }
}

object CarStudioColors {
  val glassDark = Color(0xFF11151B)
  val glassReflect = Color(0xFF4A5A6E)
  val glassEdge = Color(0xFF2B323C)
  val tyre = Color(0xFF151619)
  val tyreSidewall = Color(0xFF222429)
  val rimMetal = Color(0xFFBCC3CC)
  val rimDark = Color(0xFF4F555F)
  val headlightLed = Color(0xFFF8FBFF)
  val headlightGlow = Color(0xFFD6E8FF)
  val taillightLed = Color(0xFFEE3F2C)
  val taillightGlow = Color(0xFFFF6B5A)
  val seamLine = Color(0xFF0B0C0F)
  val underbodyShadow = Color(0xFF000000)
  val grilleDark = Color(0xFF0E1013)
  val grilleChrome = Color(0xFF6B727D)
}

object CameraOverlayColors {
  val backdrop = Color(0xFF0D0E10)
  val glassPill = Color(0x99121316)
  val glassBorder = Color(0x33FFFFFF)
  val onGlass = Color(0xFFFFFFFF)
  val shutterRing = Color(0xFFFFFFFF)
  val shutterDisabled = Color(0x66FFFFFF)
  val guideNeutral = Color(0xCCFFFFFF)
  val flashOverlay = Color(0xFFFFFFFF)
}

object SketchColors {
  val roadLight = Color(0xFFD5D9DF)
  val roadDark = Color(0xFF23262C)
  val laneLight = Color(0xFFF3F4F6)
  val laneDark = Color(0xFF4D525C)
  val ownCar = Color(0xFF121316)
  val otherCar = Color(0xFF5C616A)
  val carWindow = Color(0xFFD6DCE4)
  val impactRed = Color(0xFFEE3F2C)
  val arrowOwn = Color(0xFF121316)
  val arrowOther = Color(0xFF5C616A)
  val mapWaterLight = Color(0xFFDBE0E6)
  val mapGridLight = Color(0xFFC5CBD4)
  val mapWaterDark = Color(0xFF181A1F)
  val mapGridDark = Color(0xFF2C3038)
}

/** Muted tones for workshop monograms: neutral marks, never a business's own colours. */
val MonogramTones: List<Color> =
  listOf(
    Color(0xFF3E5C76),
    Color(0xFF5B6C5D),
    Color(0xFF7A5C61),
    Color(0xFF5F5A86),
    Color(0xFF4F6D7A),
    Color(0xFF8C6A4F),
    Color(0xFF55707A),
    Color(0xFF6E6658),
  )
