package com.example.features.vehicle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.components.TagTone
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.CarStudioColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class CarView {
  HERO,
  TOP_DOWN,
}

/*
 * The hero car is an illustrated side-profile sedan drawn in a fixed 1000 x 380 unit box
 * (rear bumper at x≈34, nose at x≈968, ground at y≈362). Everything is vector paths, so it
 * stays sharp at any size and needs no image assets. Car diagrams are always drawn
 * left-to-right, whatever the layout direction.
 */

private const val UNIT_W = 1000f
private const val CONTENT_H = 300f
private const val CENTER_Y = 228f
private const val WHEEL_R = 62f
private const val ARCH_R = 78f
private val REAR_WHEEL = Offset(215f, 300f)
private val FRONT_WHEEL = Offset(775f, 300f)
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

/** Pixels per car unit when the car is fitted into a [width] x [height] area. */
internal fun sideCarScale(width: Float, height: Float, fit: Float = 0.94f): Float =
  min(width * fit / UNIT_W, height * fit / CONTENT_H)

private val sideBody: Path by lazy {
  Path().apply {
    moveTo(38f, 292f)
    lineTo(34f, 236f)
    cubicTo(34f, 214f, 44f, 200f, 70f, 196f)
    lineTo(170f, 188f)
    cubicTo(210f, 184f, 240f, 176f, 262f, 160f)
    cubicTo(300f, 128f, 340f, 104f, 400f, 98f)
    lineTo(560f, 96f)
    cubicTo(620f, 98f, 660f, 112f, 700f, 142f)
    cubicTo(720f, 156f, 740f, 166f, 770f, 170f)
    lineTo(880f, 184f)
    cubicTo(930f, 190f, 958f, 204f, 966f, 226f)
    lineTo(968f, 262f)
    cubicTo(968f, 282f, 958f, 292f, 940f, 294f)
    lineTo(FRONT_WHEEL.x + ARCH_R, 294f)
    arcTo(
      rect = androidx.compose.ui.geometry.Rect(FRONT_WHEEL, ARCH_R),
      startAngleDegrees = 0f,
      sweepAngleDegrees = -180f,
      forceMoveTo = false,
    )
    lineTo(REAR_WHEEL.x + ARCH_R, 294f)
    arcTo(
      rect = androidx.compose.ui.geometry.Rect(REAR_WHEEL, ARCH_R),
      startAngleDegrees = 0f,
      sweepAngleDegrees = -180f,
      forceMoveTo = false,
    )
    close()
  }
}

private val sideGlass: Path by lazy {
  Path().apply {
    moveTo(286f, 164f)
    cubicTo(320f, 132f, 356f, 114f, 406f, 110f)
    lineTo(556f, 108f)
    cubicTo(604f, 110f, 640f, 124f, 676f, 150f)
    cubicTo(684f, 156f, 680f, 161f, 670f, 161f)
    lineTo(298f, 168f)
    close()
  }
}

private val bPillar: Path by lazy {
  Path().apply {
    moveTo(470f, 109f)
    lineTo(488f, 108f)
    lineTo(492f, 164f)
    lineTo(472f, 165f)
    close()
  }
}

private val sideMirror: Path by lazy {
  Path().apply {
    moveTo(686f, 152f)
    lineTo(716f, 145f)
    cubicTo(728f, 144f, 734f, 156f, 724f, 163f)
    lineTo(692f, 166f)
    close()
  }
}

private val headLamp: Path by lazy {
  Path().apply {
    moveTo(896f, 202f)
    lineTo(948f, 206f)
    cubicTo(958f, 210f, 963f, 218f, 964f, 228f)
    lineTo(914f, 222f)
    close()
  }
}

private val tailLamp: Path by lazy {
  Path().apply {
    moveTo(35f, 212f)
    cubicTo(38f, 203f, 50f, 199f, 76f, 198f)
    lineTo(82f, 214f)
    lineTo(36f, 224f)
    close()
  }
}

private val shoulderLine: Path by lazy {
  Path().apply {
    moveTo(78f, 204f)
    cubicTo(300f, 196f, 600f, 186f, 900f, 190f)
  }
}

private val lowerCrease: Path by lazy {
  Path().apply {
    moveTo(300f, 262f)
    cubicTo(450f, 258f, 600f, 256f, 700f, 254f)
  }
}

/** Where damage pins sit on the side view, in car units. */
private val sidePinAnchors =
  mapOf(
    "front" to Offset(950f, 240f),
    "rear" to Offset(50f, 240f),
    "left" to Offset(380f, 226f),
    "right" to Offset(610f, 222f),
  )

/**
 * Draws the side-profile car fitted to this DrawScope. All motion values are in car units
 * or degrees so callers (home hero, splash, loaders) can drive them from any animation.
 */
internal fun DrawScope.drawSideCar(
  paint: CarPaintToken,
  isDark: Boolean,
  offsetX: Float = 0f,
  wheelAngle: Float = 0f,
  bob: Float = 0f,
  dipDegrees: Float = 0f,
  sweep: Float = -1f,
  lightGlow: Float = 1f,
  fit: Float = 0.94f,
  zoneStatuses: Map<String, TagTone> = emptyMap(),
  pinPulse: Float = 0f,
  successColor: Color = Color(0xFF2FBF71),
  warningColor: Color = Color(0xFFE9A800),
  dangerColor: Color = Color(0xFFEE3F2C),
) {
  val scale = sideCarScale(size.width, size.height, fit)
  val originX = size.width / 2f - (UNIT_W / 2f) * scale
  val originY = size.height / 2f - CENTER_Y * scale

  withTransform(
    {
      translate(originX, originY)
      scale(scale, scale, pivot = Offset.Zero)
    }
  ) {
    // Ground: long soft shadow plus darker contact patches under each tyre.
    val shadowAlpha = if (isDark) 0.55f else 0.22f
    for (i in 0 until 3) {
      val inset = i * 70f
      drawOval(
        color = CarStudioColors.underbodyShadow.copy(alpha = shadowAlpha * 0.34f),
        topLeft = Offset(60f + inset + offsetX, 344f + i * 3f),
        size = Size(880f - inset * 2f, 28f - i * 6f),
      )
    }
    listOf(REAR_WHEEL, FRONT_WHEEL).forEach { w ->
      drawOval(
        color = CarStudioColors.underbodyShadow.copy(alpha = shadowAlpha * 1.3f),
        topLeft = Offset(w.x - 70f + offsetX, 354f),
        size = Size(140f, 14f),
      )
    }

    withTransform(
      {
        translate(offsetX, bob)
        rotate(dipDegrees, pivot = FRONT_WHEEL)
      }
    ) {
      // Wheel wells, seen through the arches.
      listOf(REAR_WHEEL, FRONT_WHEEL).forEach { w ->
        drawArc(
          color = Color(0xFF07080A),
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = true,
          topLeft = Offset(w.x - ARCH_R, w.y - ARCH_R),
          size = Size(ARCH_R * 2f, ARCH_R * 2f),
        )
      }

      // Body paint: top highlight falling into the base colour, then the rocker shadow.
      drawPath(
        path = sideBody,
        brush =
          Brush.verticalGradient(
            0f to lerp(paint.base, paint.accentHighlight, 0.85f),
            0.32f to paint.base,
            0.62f to lerp(paint.base, paint.deepShadow, 0.25f),
            1f to paint.deepShadow,
            startY = 96f,
            endY = 296f,
          ),
      )
      clipPath(sideBody) {
        // Soft reflection band along the shoulder.
        drawRect(
          brush =
            Brush.verticalGradient(
              listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
              startY = 180f,
              endY = 216f,
            ),
          topLeft = Offset(0f, 180f),
          size = Size(UNIT_W, 36f),
        )
        // Rocker panel.
        drawRect(
          brush =
            Brush.verticalGradient(
              listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
              startY = 252f,
              endY = 296f,
            ),
          topLeft = Offset(0f, 252f),
          size = Size(UNIT_W, 44f),
        )
        // Moving studio light sweep.
        if (sweep >= 0f) {
          val x = -260f + sweep * 1520f
          drawRect(
            brush =
              Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent),
                start = Offset(x - 110f, 96f),
                end = Offset(x + 50f, 296f),
              ),
            topLeft = Offset(0f, 90f),
            size = Size(UNIT_W, 210f),
          )
        }
      }
      drawPath(sideBody, color = Color.Black.copy(alpha = 0.35f), style = Stroke(width = 2f))

      // Feature lines.
      drawPath(shoulderLine, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
      drawPath(lowerCrease, color = Color.Black.copy(alpha = 0.28f), style = Stroke(width = 2f, cap = StrokeCap.Round))

      // Greenhouse.
      drawPath(
        path = sideGlass,
        brush =
          Brush.linearGradient(
            listOf(CarStudioColors.glassReflect, CarStudioColors.glassDark, Color(0xFF0A0C10)),
            start = Offset(320f, 104f),
            end = Offset(600f, 170f),
          ),
      )
      clipPath(sideGlass) {
        val streak =
          Path().apply {
            moveTo(420f, 100f)
            lineTo(470f, 100f)
            lineTo(400f, 175f)
            lineTo(370f, 175f)
            close()
          }
        drawPath(streak, color = Color.White.copy(alpha = 0.14f))
        val streak2 =
          Path().apply {
            moveTo(560f, 100f)
            lineTo(580f, 100f)
            lineTo(520f, 175f)
            lineTo(508f, 175f)
            close()
          }
        drawPath(streak2, color = Color.White.copy(alpha = 0.10f))
      }
      drawPath(sideGlass, color = Color(0xFF0B0C0F), style = Stroke(width = 4f, join = StrokeJoin.Round))
      drawPath(bPillar, color = Color(0xFF0E1013))

      // Door shut lines and handles.
      val seam = CarStudioColors.seamLine.copy(alpha = 0.55f)
      drawLine(seam, Offset(482f, 168f), Offset(486f, 288f), strokeWidth = 1.8f)
      drawLine(seam, Offset(692f, 162f), Offset(704f, 230f), strokeWidth = 1.8f)
      drawLine(seam, Offset(300f, 170f), Offset(298f, 236f), strokeWidth = 1.8f)
      val handle = lerp(paint.base, Color.White, 0.35f)
      drawRoundRect(handle, Offset(540f, 186f), Size(42f, 8f), CornerRadius(4f))
      drawRoundRect(handle, Offset(350f, 190f), Size(38f, 8f), CornerRadius(4f))
      drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(540f, 192f), Size(42f, 3f), CornerRadius(2f))
      drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(350f, 196f), Size(38f, 3f), CornerRadius(2f))

      // Mirror.
      drawPath(
        sideMirror,
        brush = Brush.verticalGradient(listOf(paint.accentHighlight, paint.deepShadow), startY = 144f, endY = 166f),
      )
      drawPath(sideMirror, color = Color.Black.copy(alpha = 0.4f), style = Stroke(width = 1.5f))

      // Front intake and rear reflector.
      drawRoundRect(Color(0xFF0E1013), Offset(902f, 262f), Size(58f, 16f), CornerRadius(6f))
      drawRoundRect(Color(0xFF8A1E16), Offset(40f, 256f), Size(26f, 7f), CornerRadius(3f))

      // Lamps with glow.
      val glow = lightGlow.coerceIn(0f, 1f)
      drawCircle(
        brush =
          Brush.radialGradient(
            listOf(CarStudioColors.headlightGlow.copy(alpha = 0.55f * glow), Color.Transparent),
            center = Offset(944f, 214f),
            radius = 90f,
          ),
        radius = 90f,
        center = Offset(944f, 214f),
      )
      drawPath(
        headLamp,
        brush = Brush.linearGradient(listOf(Color.White, CarStudioColors.headlightGlow), start = Offset(900f, 202f), end = Offset(964f, 228f)),
      )
      drawLine(Color.White, Offset(902f, 204f), Offset(950f, 208f), strokeWidth = 3f, cap = StrokeCap.Round)
      drawPath(headLamp, color = Color.Black.copy(alpha = 0.45f), style = Stroke(width = 1.6f))
      drawCircle(
        brush =
          Brush.radialGradient(
            listOf(CarStudioColors.taillightGlow.copy(alpha = 0.5f * glow), Color.Transparent),
            center = Offset(52f, 212f),
            radius = 70f,
          ),
        radius = 70f,
        center = Offset(52f, 212f),
      )
      drawPath(tailLamp, color = CarStudioColors.taillightLed)
      drawLine(CarStudioColors.taillightGlow, Offset(40f, 208f), Offset(76f, 204f), strokeWidth = 2.4f, cap = StrokeCap.Round)

      // Damage pins.
      zoneStatuses.forEach { (zone, tone) ->
        val anchor = sidePinAnchors[zone] ?: return@forEach
        val pinColor =
          when (tone) {
            TagTone.SUCCESS -> successColor
            TagTone.WARNING -> warningColor
            TagTone.DANGER -> dangerColor
            TagTone.NEUTRAL -> CarStudioColors.rimMetal
          }
        if (tone == TagTone.DANGER || tone == TagTone.WARNING) {
          drawCircle(pinColor.copy(alpha = 0.45f * (1f - pinPulse)), radius = 14f + 22f * pinPulse, center = anchor)
        }
        drawCircle(Color.White, radius = 13f, center = anchor)
        drawCircle(pinColor, radius = 9f, center = anchor)
      }
    }

    // Wheels roll with the car but do not bob with the body.
    drawWheel(Offset(REAR_WHEEL.x + offsetX, REAR_WHEEL.y), wheelAngle)
    drawWheel(Offset(FRONT_WHEEL.x + offsetX, FRONT_WHEEL.y), wheelAngle)
  }
}

private fun DrawScope.drawWheel(c: Offset, angle: Float) {
  drawCircle(CarStudioColors.tyre, radius = WHEEL_R, center = c)
  drawCircle(CarStudioColors.tyreSidewall, radius = WHEEL_R - 5f, center = c, style = Stroke(width = 6f))
  drawArc(
    color = Color.White.copy(alpha = 0.10f),
    startAngle = 200f,
    sweepAngle = 130f,
    useCenter = false,
    topLeft = Offset(c.x - 55f, c.y - 55f),
    size = Size(110f, 110f),
    style = Stroke(width = 3f, cap = StrokeCap.Round),
  )
  // Rim face and barrel.
  drawCircle(
    brush = Brush.radialGradient(listOf(CarStudioColors.rimMetal, CarStudioColors.rimDark), center = c, radius = 46f),
    radius = 44f,
    center = c,
  )
  drawCircle(Color(0xFF16181C), radius = 37f, center = c)
  // Brake disc and a fixed caliper.
  drawCircle(Color(0xFF5A5F68), radius = 28f, center = c)
  drawCircle(Color(0xFF3E4249), radius = 28f, center = c, style = Stroke(width = 2f))
  drawArc(
    color = Color(0xFFD23A2C),
    startAngle = 195f,
    sweepAngle = 55f,
    useCenter = false,
    topLeft = Offset(c.x - 22f, c.y - 22f),
    size = Size(44f, 44f),
    style = Stroke(width = 10f, cap = StrokeCap.Round),
  )
  // Five split spokes turn with the wheel.
  rotate(angle, pivot = c) {
    for (i in 0 until 5) {
      rotate(i * 72f, pivot = c) {
        val spoke =
          Path().apply {
            moveTo(c.x - 4f, c.y - 9f)
            lineTo(c.x + 4f, c.y - 9f)
            lineTo(c.x + 10f, c.y - 41f)
            lineTo(c.x + 2f, c.y - 41f)
            close()
            moveTo(c.x - 4f, c.y - 9f)
            lineTo(c.x - 2f, c.y - 41f)
            lineTo(c.x - 10f, c.y - 41f)
            close()
          }
        drawPath(spoke, color = Color(0xFFD9DEE5))
        drawPath(spoke, color = Color(0xFF6B717B), style = Stroke(width = 1.2f))
      }
    }
  }
  drawCircle(CarStudioColors.rimMetal, radius = 44f, center = c, style = Stroke(width = 3f))
  drawCircle(Color(0xFF9AA1AB), radius = 10f, center = c)
  drawCircle(Color(0xFF2A2E35), radius = 5f, center = c)
}

@Composable
fun Car3D(
  colorKey: String,
  modifier: Modifier = Modifier,
  view: CarView = CarView.HERO,
  interactive: Boolean = true,
  zoneStatuses: Map<String, TagTone> = emptyMap(),
  contentDescriptionText: String = "",
) {
  val paint = CarPaintToken.fromWire(colorKey)
  val colors = TammatTheme.colors
  val reducedMotion = TammatTheme.motion.reducedMotion
  val scope = rememberCoroutineScope()
  val animate = !reducedMotion && view == CarView.HERO

  // The car drives in from the left and settles, braking slightly on the front wheels.
  val driveIn = remember(view) { Animatable(if (animate) 0f else 1f) }
  LaunchedEffect(view, reducedMotion) {
    if (animate) driveIn.animateTo(1f, tween(durationMillis = 1250, easing = FastOutSlowInEasing))
  }
  // Horizontal drag rolls the car; it springs back when released.
  val roll = remember { Animatable(0f) }

  val loop = rememberInfiniteTransition(label = "carStudio")
  val sweep by
    loop.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 4600, easing = LinearEasing)),
      label = "carSweep",
    )
  val bob by
    loop.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "carBob",
    )
  val pulse by
    loop.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
      label = "carPinPulse",
    )

  val dragModifier =
    if (interactive && view == CarView.HERO) {
      Modifier.pointerInput(view) {
        detectHorizontalDragGestures(
          onDragEnd = {
            scope.launch {
              roll.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
            }
          },
          onDragCancel = { scope.launch { roll.animateTo(0f, spring(stiffness = Spring.StiffnessLow)) } },
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            val unit = sideCarScale(size.width.toFloat(), size.height.toFloat()).coerceAtLeast(0.01f)
            scope.launch { roll.snapTo((roll.value + dragAmount / unit).coerceIn(-240f, 240f)) }
          },
        )
      }
    } else {
      Modifier
    }

  Box(
    modifier =
      modifier
        .testTag(if (view == CarView.TOP_DOWN) "car_3d_top_down" else "car_3d_hero")
        .semantics {
          if (contentDescriptionText.isNotBlank()) {
            contentDescription = contentDescriptionText
          }
        }
        .then(dragModifier)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (view == CarView.TOP_DOWN) {
        drawTopDownSedan(paint, zoneStatuses, colors.success, colors.warning, colors.danger)
      } else {
        val d = driveIn.value
        val travel = -(1f - d) * 820f + roll.value
        val brake = ((d - 0.78f) / 0.22f).coerceIn(0f, 1f)
        val dip = if (animate) sin(brake * PI.toFloat()) * 1.1f else 0f
        drawSideCar(
          paint = paint,
          isDark = colors.isDark,
          offsetX = travel,
          wheelAngle = travel / WHEEL_R * RAD_TO_DEG,
          bob = if (animate) bob * 1.3f else 0f,
          dipDegrees = dip,
          sweep = if (animate) sweep else -1f,
          lightGlow = if (colors.isDark) 1f else 0.6f,
          zoneStatuses = zoneStatuses,
          pinPulse = if (reducedMotion) 0f else pulse,
          successColor = colors.success,
          warningColor = colors.warning,
          dangerColor = colors.danger,
        )
      }
    }
  }
}

private data class Projected(val x: Float, val y: Float)

private fun DrawScope.drawTopDownSedan(
  paint: CarPaintToken,
  zoneStatuses: Map<String, TagTone>,
  successColor: Color,
  warningColor: Color,
  dangerColor: Color,
) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  val scale = minOf(size.width * 0.36f, size.height * 0.19f)

  // Car nose points up; physical left stays on the left of the screen.
  fun ortho(x: Float, z: Float) = Projected(x = cx + x * scale, y = cy - z * scale)

  drawPath(
    Path().apply {
      addRoundRect(
        RoundRect(
          left = cx - 0.96f * scale,
          top = cy - 2.38f * scale,
          right = cx + 0.96f * scale,
          bottom = cy + 2.38f * scale,
          radiusX = 0.46f * scale,
          radiusY = 0.62f * scale,
        )
      )
    },
    color = CarStudioColors.underbodyShadow.copy(alpha = 0.18f),
  )

  val bodyPath =
    Path().apply {
      addRoundRect(
        RoundRect(
          left = cx - 0.90f * scale,
          top = cy - 2.30f * scale,
          right = cx + 0.90f * scale,
          bottom = cy + 2.30f * scale,
          radiusX = 0.42f * scale,
          radiusY = 0.58f * scale,
        )
      )
    }
  drawPath(
    path = bodyPath,
    brush =
      Brush.horizontalGradient(
        colors = listOf(paint.deepShadow, paint.base, paint.accentHighlight, paint.base, paint.deepShadow),
        startX = cx - 0.90f * scale,
        endX = cx + 0.90f * scale,
      ),
  )

  drawPath(
    Path().apply {
      addRoundRect(
        RoundRect(
          left = cx - 0.72f * scale,
          top = cy - 0.98f * scale,
          right = cx + 0.72f * scale,
          bottom = cy + 1.48f * scale,
          radiusX = 0.24f * scale,
          radiusY = 0.34f * scale,
        )
      )
    },
    color = CarStudioColors.glassDark,
  )
  drawPath(
    Path().apply {
      addRoundRect(
        RoundRect(
          left = cx - 0.58f * scale,
          top = cy - 0.42f * scale,
          right = cx + 0.58f * scale,
          bottom = cy + 0.95f * scale,
          radiusX = 0.18f * scale,
          radiusY = 0.22f * scale,
        )
      )
    },
    color = paint.base,
  )

  drawLine(CarStudioColors.headlightLed, Offset(cx - 0.68f * scale, cy - 2.18f * scale), Offset(cx - 0.26f * scale, cy - 2.24f * scale), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(CarStudioColors.headlightLed, Offset(cx + 0.26f * scale, cy - 2.24f * scale), Offset(cx + 0.68f * scale, cy - 2.18f * scale), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(CarStudioColors.taillightLed, Offset(cx - 0.68f * scale, cy + 2.22f * scale), Offset(cx + 0.68f * scale, cy + 2.22f * scale), strokeWidth = 3.5f, cap = StrokeCap.Round)

  drawCircle(paint.base, radius = 0.11f * scale, center = Offset(cx - 1.00f * scale, cy - 0.68f * scale))
  drawCircle(paint.base, radius = 0.11f * scale, center = Offset(cx + 1.00f * scale, cy - 0.68f * scale))

  if (zoneStatuses.isEmpty()) return
  val anchors =
    mapOf(
      "front" to ortho(0f, 2.25f),
      "rear" to ortho(0f, -2.25f),
      "left" to ortho(-0.96f, 0f),
      "right" to ortho(0.96f, 0f),
    )
  zoneStatuses.forEach { (zone, tone) ->
    val p = anchors[zone] ?: return@forEach
    val pinColor =
      when (tone) {
        TagTone.SUCCESS -> successColor
        TagTone.WARNING -> warningColor
        TagTone.DANGER -> dangerColor
        TagTone.NEUTRAL -> CarStudioColors.rimMetal
      }
    drawCircle(CarStudioColors.headlightLed, radius = 9f, center = Offset(p.x, p.y))
    drawCircle(pinColor, radius = 6.5f, center = Offset(p.x, p.y))
  }
}
