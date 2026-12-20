package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.features.vehicle.drawSideCar
import com.example.features.vehicle.sideCarScale
import com.example.i18n.AppLanguage
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cold-start splash: the mark pops in and draws its check, the wordmark rises, and a car
 * drives in along a lit road and brakes to a stop while a progress line fills.
 */
@Composable
fun ColdStartSplash(
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  val reduced = TammatTheme.motion.reducedMotion
  val isAr = TammatTheme.language == AppLanguage.AR
  val mark = remember { Animatable(if (reduced) 1f else 0f) }
  val words = remember { Animatable(if (reduced) 1f else 0f) }
  val drive = remember { Animatable(if (reduced) 1f else 0f) }
  val bar = remember { Animatable(if (reduced) 1f else 0f) }

  LaunchedEffect(Unit) {
    if (!reduced) {
      launch { mark.animateTo(1f, tween(durationMillis = 950, easing = FastOutSlowInEasing)) }
      launch {
        delay(380)
        words.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
      }
      launch {
        delay(250)
        drive.animateTo(1f, tween(durationMillis = 1700, easing = FastOutSlowInEasing))
      }
      launch { bar.animateTo(1f, tween(durationMillis = 2200, easing = LinearEasing)) }
    }
  }

  val loop = rememberInfiniteTransition(label = "splashLoop")
  val glow by
    loop.animateFloat(
      initialValue = 0.55f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 1100), RepeatMode.Reverse),
      label = "splashGlow",
    )
  val lanes by
    loop.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = 650, easing = LinearEasing)),
      label = "splashLanes",
    )

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(animationSpec = tween(if (reduced) 1 else 380)) + scaleOut(targetScale = 1.06f, animationSpec = tween(if (reduced) 1 else 380)),
    modifier = modifier,
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Brush.verticalGradient(listOf(Color(0xFF0A1A14), Color(0xFF0C0E12), Color(0xFF050607)))),
    ) {
      // Soft green halo behind the mark.
      Canvas(Modifier.fillMaxSize()) {
        drawCircle(
          brush =
            Brush.radialGradient(
              listOf(TammatGreen.copy(alpha = 0.22f * glow), Color.Transparent),
              center = Offset(size.width / 2f, size.height * 0.36f),
              radius = size.minDimension * 0.62f,
            ),
          radius = size.minDimension * 0.62f,
          center = Offset(size.width / 2f, size.height * 0.36f),
        )
      }

      Column(
        modifier = Modifier.align(Alignment.Center).offset(y = (-70).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        TammatMark(progress = mark.value, modifier = Modifier.size(104.dp))
        Spacer(Modifier.height(22.dp))
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.alpha(words.value).offset(y = (14f * (1f - words.value)).dp),
        ) {
          Text(text = "تمّت", style = TammatTheme.type.display, color = Color.White)
          Text(
            text = "TAMMAT",
            style = TammatTheme.type.caption.copy(letterSpacing = 6.sp),
            color = Color.White.copy(alpha = 0.55f),
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text = if (isAr) "بلاغ الحادث، خطوة بخطوة" else "Accident reporting, step by step",
            style = TammatTheme.type.body,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
          )
        }
      }

      // Road with the car driving in, always left to right.
      Canvas(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(190.dp).padding(bottom = 56.dp)
      ) {
        val roadY = size.height * 0.92f
        drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, roadY), Offset(size.width, roadY), strokeWidth = 2.dp.toPx())
        val dash = 34.dp.toPx()
        val gap = 24.dp.toPx()
        val speed = if (reduced) 0f else (1f - drive.value).coerceAtLeast(0.08f)
        var x = -lanes * (dash + gap) * speed * 3f
        while (x < size.width) {
          drawLine(
            Color.White.copy(alpha = 0.22f),
            Offset(x, roadY + 10.dp.toPx()),
            Offset(x + dash, roadY + 10.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
          )
          x += dash + gap
        }
        val scale = sideCarScale(size.width, size.height, 0.92f)
        val startOffset = -(size.width / scale / 2f + 560f)
        val d = drive.value
        val offsetX = startOffset * (1f - d)
        val brake = ((d - 0.8f) / 0.2f).coerceIn(0f, 1f)
        drawSideCar(
          paint = CarPaintToken.WHITE,
          isDark = true,
          offsetX = offsetX,
          wheelAngle = offsetX / 62f * 57.29578f,
          dipDegrees = kotlin.math.sin(brake * Math.PI.toFloat()) * 1.4f,
          sweep = if (reduced) -1f else (d * 0.8f + 0.1f),
          lightGlow = glow,
          fit = 0.92f,
        )
      }

      // Progress line.
      Box(
        Modifier.align(Alignment.BottomCenter)
          .padding(bottom = 32.dp)
          .width(120.dp)
          .height(3.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color.White.copy(alpha = 0.12f))
      ) {
        Box(
          Modifier.width((120f * bar.value).dp)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(TammatGreen)
        )
      }
    }
  }
}
