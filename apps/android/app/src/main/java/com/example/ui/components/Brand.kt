package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.features.vehicle.drawSideCar
import com.example.i18n.AppLanguage
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.TammatTheme

/** Brand green used by the Tammat mark. */
val TammatGreen = Color(0xFF2FBF71)
val TammatGreenDeep = Color(0xFF128A5A)

/**
 * The Tammat mark: a rounded green tile with a check that draws itself in.
 * [progress] 0..1 drives the pop-in and the check stroke.
 */
@Composable
fun TammatMark(progress: Float, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val w = size.width
    val h = size.height
    val p = progress.coerceIn(0f, 1f)
    val pop = 0.55f + 0.45f * FastOutSlowInEasing.transform((p * 1.7f).coerceAtMost(1f))
    scale(pop, pivot = center) {
      drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF4BE29A), TammatGreen, TammatGreenDeep), start = Offset.Zero, end = Offset(w, h)),
        cornerRadius = CornerRadius(w * 0.30f),
      )
      drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(w * 0.04f, h * 0.04f),
        size = androidx.compose.ui.geometry.Size(w * 0.92f, h * 0.92f),
        cornerRadius = CornerRadius(w * 0.27f),
        style = Stroke(width = w * 0.02f),
      )
      val check =
        Path().apply {
          moveTo(w * 0.27f, h * 0.52f)
          lineTo(w * 0.44f, h * 0.68f)
          lineTo(w * 0.74f, h * 0.34f)
        }
      val measure = PathMeasure()
      measure.setPath(check, false)
      val drawn = Path()
      val t = ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
      if (t > 0f) {
        measure.getSegment(0f, measure.length * t, drawn, true)
        drawPath(drawn, Color.White, style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round))
      }
    }
  }
}

/**
 * A small looping loader: a car driving along a road with moving lane dashes.
 * Used for loading screens instead of a plain spinner.
 */
@Composable
fun RoadLoader(modifier: Modifier = Modifier, paintKey: String = "silver") {
  val c = TammatTheme.colors
  val reduced = TammatTheme.motion.reducedMotion
  val loop = rememberInfiniteTransition(label = "roadLoader")
  val travel by
    loop.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
      label = "roadTravel",
    )
  val bob by
    loop.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 260), RepeatMode.Reverse),
      label = "roadBob",
    )
  val t = if (reduced) 0f else travel
  Canvas(modifier.testTag("road_loader")) {
    val roadY = size.height * 0.9f
    drawLine(c.line, Offset(0f, roadY), Offset(size.width, roadY), strokeWidth = 2.dp.toPx())
    val dash = 16.dp.toPx()
    val gap = 12.dp.toPx()
    var x = -t * (dash + gap) * 2f
    while (x < size.width) {
      drawLine(c.ink3, Offset(x, roadY + 5.dp.toPx()), Offset(x + dash, roadY + 5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      x += dash + gap
    }
    drawSideCar(
      paint = CarPaintToken.fromWire(paintKey),
      isDark = c.isDark,
      wheelAngle = t * 360f * 2f,
      bob = if (reduced) 0f else bob * 2f,
      lightGlow = 1f,
      fit = 0.9f,
    )
  }
}

/** One party a report travels through. Neutral marks; official logos can replace them later. */
data class EntityInfo(
  val nameAr: String,
  val nameEn: String,
  val roleAr: String,
  val roleEn: String,
  val icon: ImageVector,
  val tint: Color,
)

@Composable
fun EntityBadge(entity: EntityInfo, modifier: Modifier = Modifier, highlight: Float = 0f) {
  val c = TammatTheme.colors
  val isAr = TammatTheme.language == AppLanguage.AR
  Column(
    modifier = modifier.width(72.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier =
        Modifier.size(48.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(
              listOf(entity.tint.copy(alpha = 0.95f), entity.tint.copy(alpha = 0.65f)),
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      if (highlight > 0f) {
        Canvas(Modifier.size(48.dp)) {
          drawCircle(Color.White.copy(alpha = 0.35f * highlight), radius = size.minDimension / 2f, style = Stroke(width = 3.dp.toPx()))
        }
      }
      Icon(entity.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
    Text(
      text = if (isAr) entity.nameAr else entity.nameEn,
      style = TammatTheme.type.caption,
      color = c.ink,
      maxLines = 1,
      textAlign = TextAlign.Center,
    )
    Text(
      text = if (isAr) entity.roleAr else entity.roleEn,
      style = TammatTheme.type.micro,
      color = c.ink2,
      maxLines = 1,
      textAlign = TextAlign.Center,
    )
  }
}

/**
 * Shows where a report goes: the driver, Najm, the insurer, then the workshop, joined by
 * a dashed line with a dot that travels along it.
 */
@Composable
fun PartnerStrip(insurerAr: String?, insurerEn: String?, modifier: Modifier = Modifier) {
  val c = TammatTheme.colors
  val isAr = TammatTheme.language == AppLanguage.AR
  val reduced = TammatTheme.motion.reducedMotion
  val entities =
    listOf(
      EntityInfo("تمّت", "Tammat", "بلاغك", "Your report", Icons.Rounded.TaskAlt, TammatGreen),
      EntityInfo("نجم", "Najm", "المعاينة", "Assessment", Icons.Rounded.Star, Color(0xFFE0A400)),
      EntityInfo(insurerAr ?: "التأمين", insurerEn ?: "Insurer", "المطالبة", "Claim", Icons.Rounded.Shield, Color(0xFF2F6FDE)),
      EntityInfo("الورشة", "Workshop", "الإصلاح", "Repair", Icons.Rounded.Build, Color(0xFF6B5BD6)),
    )
  val loop = rememberInfiniteTransition(label = "partners")
  val run by
    loop.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 3600, easing = LinearEasing)),
      label = "partnerRun",
    )
  val progress = if (reduced) 0f else run

  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "partner_strip") {
    Text(
      text = if (isAr) "أين يذهب بلاغك" else "Where your report goes",
      style = TammatTheme.type.title,
      color = c.ink,
    )
    Box(Modifier.fillMaxWidth().height(96.dp)) {
      // Connector line sits behind the badge circles (badge centre is 24dp from the top).
      Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val y = size.height / 2f
        val start = size.width / 8f
        val end = size.width - start
        drawLine(
          c.line,
          Offset(start, y),
          Offset(end, y),
          strokeWidth = 2.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
        )
        if (!reduced) {
          // The row mirrors in Arabic, so the dot follows reading order.
          val x = if (isAr) end - (end - start) * progress else start + (end - start) * progress
          drawCircle(TammatGreen.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(x, y))
          drawCircle(TammatGreen, radius = 4.dp.toPx(), center = Offset(x, y))
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        entities.forEachIndexed { i, e ->
          val at = i / 3f
          val near = (1f - kotlin.math.abs(progress - at) * 5f).coerceIn(0f, 1f)
          EntityBadge(e, highlight = if (reduced) 0f else near)
        }
      }
    }
    Text(
      text =
        if (isAr) "قرار المسؤولية يصدر من نجم. تمّت ينظّم الأدلة ويتابع الخطوات."
        else "Najm issues the liability decision. Tammat organises the evidence and tracks each step.",
      style = TammatTheme.type.micro,
      color = c.ink2,
    )
  }
}
