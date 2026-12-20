package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val IbmPlexSansArabicFamily =
  FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
  )

val InterFontFamily =
  FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
  )

@Immutable
data class TammatTypography(
  val display: TextStyle,
  val title: TextStyle,
  val headline: TextStyle,
  val body: TextStyle,
  val caption: TextStyle,
  val micro: TextStyle,
)

fun tammatTypographyFor(isArabic: Boolean): TammatTypography {
  val family = if (isArabic) IbmPlexSansArabicFamily else InterFontFamily
  return TammatTypography(
    display =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = if (isArabic) 0.sp else (-0.5).sp,
      ),
    title =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = if (isArabic) 0.sp else (-0.25).sp,
      ),
    headline =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
      ),
    body =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
      ),
    caption =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    micro =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
      ),
  )
}

fun materialTypographyFor(tokens: TammatTypography): Typography =
  Typography(
    displaySmall = tokens.display,
    headlineSmall = tokens.title,
    titleMedium = tokens.headline,
    bodyLarge = tokens.body,
    bodyMedium = tokens.caption,
    labelSmall = tokens.micro,
  )
