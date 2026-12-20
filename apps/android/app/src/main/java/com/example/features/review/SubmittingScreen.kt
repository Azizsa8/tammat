package com.example.features.review

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.components.PrimaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun rememberIsNetworkOnline(): Boolean {
  val context = LocalContext.current
  val cm =
    remember(context) {
      context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

  fun checkNow(): Boolean {
    val active = cm?.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  var isOnline by remember { mutableStateOf(checkNow()) }

  DisposableEffect(cm) {
    if (cm == null) return@DisposableEffect onDispose {}
    val mainHandler = Handler(Looper.getMainLooper())
    val callback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          mainHandler.post { isOnline = true }
        }

        override fun onLost(network: Network) {
          mainHandler.post { isOnline = checkNow() }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
          val hasInternet =
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
          mainHandler.post { isOnline = hasInternet }
        }
      }
    val req =
      NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    runCatching { cm.registerNetworkCallback(req, callback) }
    onDispose {
      mainHandler.removeCallbacksAndMessages(null)
      runCatching { cm.unregisterNetworkCallback(callback) }
    }
  }
  return isOnline
}

@Composable
fun SubmittingOverlay(
  totalPhotos: Int,
  simulateFailure: Boolean,
  onUploadComplete: () -> Unit,
  onCancelBack: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isOnline = rememberIsNetworkOnline()

  val safeTotal = totalPhotos.coerceAtLeast(1)
  var sentCount by remember { mutableIntStateOf(0) }
  var retryAttempt by remember { mutableIntStateOf(0) }
  var failedExhausted by remember { mutableStateOf(false) }

  val flyTransition = rememberInfiniteTransition(label = "photoFly")
  val flyProgress by
    flyTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
      label = "flyProg",
    )

  // Automatic resumable upload with network awareness and backoff retries
  LaunchedEffect(isOnline, failedExhausted, retryAttempt) {
    if (failedExhausted || !isOnline) return@LaunchedEffect
    while (sentCount < safeTotal && isOnline) {
      delay(340L)
      if (!isOnline) break
      if (simulateFailure && sentCount == safeTotal / 2 && retryAttempt < 2) {
        retryAttempt += 1
        delay(600L * retryAttempt)
        continue
      }
      if (simulateFailure && retryAttempt >= 2) {
        failedExhausted = true
        return@LaunchedEffect
      }
      sentCount += 1
    }
    if (sentCount >= safeTotal) {
      delay(280L)
      onUploadComplete()
    }
  }

  val progress = (sentCount.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

  Box(
    modifier = Modifier.fillMaxSize().background(c.canvas).padding(TammatTheme.spacing.lg),
    contentAlignment = Alignment.Center,
  ) {
    TammatCard(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
      ) {
        if (failedExhausted) {
          Icon(
            Icons.Rounded.CloudOff,
            contentDescription = s.uploadingFailedTitle,
            tint = c.danger,
            modifier = Modifier.size(48.dp),
          )
          Text(text = s.uploadingFailedTitle, style = TammatTheme.type.title, color = c.ink, textAlign = TextAlign.Center)
          Text(text = s.uploadingFailedBody, style = TammatTheme.type.body, color = c.ink2, textAlign = TextAlign.Center)
          PrimaryButton(
            text = s.uploadingSendAgain,
            onClick = {
              retryAttempt = 0
              failedExhausted = false
            },
            testTag = "upload_send_again_button",
          )
        } else {
          // Animated flying photo stack into envelope card + progress ring
          Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val stroke = 10.dp.toPx()
              drawArc(
                color = c.surfaceSunken,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
              )
              drawArc(
                color = c.action,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
              )
            }

            // Flying miniature photo card into envelope
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = c.surface,
              border = BorderStroke(1.dp, c.line),
              modifier =
                Modifier.offset {
                  val dy = (-42f * (1f - flyProgress)).roundToInt()
                  IntOffset(0, dy)
                }.size(34.dp, 26.dp),
            ) {}

            // Envelope-like card
            Surface(
              shape = RoundedCornerShape(TammatTheme.radius.control),
              color = c.surfaceSunken,
              border = BorderStroke(1.dp, c.line),
              modifier = Modifier.offset(y = 14.dp).size(76.dp, 54.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.MarkEmailRead,
                  contentDescription = null,
                  tint = c.ink,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }

          Text(
            text = s.uploadingProgress(sentCount.coerceAtMost(safeTotal), safeTotal),
            style = TammatTheme.type.title,
            color = c.ink,
            textAlign = TextAlign.Center,
          )
          Text(
            text = s.uploadingLockHint,
            style = TammatTheme.type.body,
            color = c.ink2,
            textAlign = TextAlign.Center,
          )
          if (!isOnline) {
            Tag(text = s.uploadingWaitingNetwork, tone = TagTone.WARNING)
          }
          Spacer(Modifier.height(TammatTheme.spacing.xs))
        }
      }
    }
  }
}
