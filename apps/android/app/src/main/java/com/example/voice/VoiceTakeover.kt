package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.AppLanguage
import com.example.ui.theme.TammatTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Night = Color(0xFF031A13)
private val Deep = Color(0xFF00432A)
private val Green = Color(0xFF2FBF71)
private val Gold = Color(0xFFC8A45A)
private val Danger = Color(0xFFE5484D)

private val REPORT_ROUTES = listOf("report", "report/capture", "report/details", "report/review")

/**
 * The voice layer sits above the NavHost. It shows a launcher on report screens,
 * a full-screen takeover while the assistant is leading, and a slim pill while the
 * driver is using the camera.
 */
@Composable
fun BoxScope.VoiceLayer(agent: VoiceAgent, currentRoute: String) {
  val ui by agent.ui.collectAsStateWithLifecycle()
  val ar = TammatTheme.language == AppLanguage.AR
  val context = LocalContext.current
  val onReport = REPORT_ROUTES.any { currentRoute == it || currentRoute.startsWith("$it/") }

  LaunchedEffect(onReport) { if (onReport) agent.prewarm() }
  LaunchedEffect(currentRoute) { agent.onRouteChanged(currentRoute) }

  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) startAgent(agent)
  }
  val launch: () -> Unit = {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startAgent(agent)
    else permission.launch(Manifest.permission.RECORD_AUDIO)
  }

  // Launcher
  AnimatedVisibility(
    visible = currentRoute == "report" && !ui.active,
    enter = fadeIn() + scaleIn(initialScale = .8f),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 132.dp),
  ) {
    Launcher(ar = ar, error = ui.errorMessage, onClick = launch)
  }

  // Full-screen takeover
  AnimatedVisibility(
    visible = ui.active && ui.expanded,
    enter = fadeIn(tween(260)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 6 },
    exit = fadeOut(tween(200)) + slideOutVertically(tween(300)) { it / 6 },
    modifier = Modifier.fillMaxSize(),
  ) {
    Takeover(ui = ui, ar = ar, onMinimize = { agent.setExpanded(false) }, onEnd = agent::stop)
  }

  // Pill while the camera or review is open
  AnimatedVisibility(
    visible = ui.active && !ui.expanded,
    enter = fadeIn() + slideInVertically { -it },
    exit = fadeOut() + slideOutVertically { -it },
    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
  ) {
    Pill(ui = ui, ar = ar, onExpand = { agent.setExpanded(true) }, onEnd = agent::stop)
  }
}

/** Only called after RECORD_AUDIO is granted (checked or requested just above). */
@SuppressLint("MissingPermission")
private fun startAgent(agent: VoiceAgent) = agent.start()

@Composable
private fun Launcher(ar: Boolean, error: String?, onClick: () -> Unit) {
  val t = rememberInfiniteTransition(label = "launcher")
  val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "ring")
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    if (error != null) {
      Text(
        error, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(12.dp)).background(Danger.copy(alpha = .92f)).padding(10.dp),
      )
      Spacer(Modifier.height(8.dp))
    }
    Box(contentAlignment = Alignment.Center) {
      Box(
        Modifier.size(64.dp).scale(1f + ring * .45f).clip(CircleShape)
          .background(Green.copy(alpha = (1f - ring) * .35f)),
      )
      Row(
        Modifier.clip(RoundedCornerShape(32.dp))
          .background(Brush.horizontalGradient(listOf(Deep, Color(0xFF0A8A4A))))
          .border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(32.dp))
          .clickable(onClick = onClick)
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
          if (ar) "خلّ المساعد يمشي معك" else "Let the assistant guide you",
          color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        )
      }
    }
  }
}

@Composable
private fun Takeover(ui: VoiceUi, ar: Boolean, onMinimize: () -> Unit, onEnd: () -> Unit) {
  Box(
    Modifier.fillMaxSize()
      .background(Brush.verticalGradient(listOf(Night, Color(0xFF02281C), Deep)))
      .clickable(enabled = false) {},
  ) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
      // Top bar
      Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (ar) "تمّت · المساعد" else "Tammat · Assistant", color = Color.White.copy(alpha = .8f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        RoundIcon(Icons.Rounded.ExpandMore, if (ar) "تصغير" else "Minimise", onMinimize)
      }
      Spacer(Modifier.height(14.dp))
      StageBar(ui.stage, ar)

      if (ui.emergency) {
        Spacer(Modifier.height(14.dp))
        EmergencyBanner(ar)
      }

      // Orb + captions
      Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          VoiceOrb(ui.status, Modifier.size(200.dp))
          Spacer(Modifier.height(10.dp))
          StatusChip(ui.status, ar)
          Spacer(Modifier.height(18.dp))
          AnimatedContent(
            targetState = ui.assistantCaption.ifBlank { if (ui.status == VoiceStatus.CONNECTING) (if (ar) "لحظة، أجهّز لك المساعد…" else "One moment…") else "" },
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "caption",
          ) { caption ->
            Text(
              caption, color = Color.White, fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp),
            )
          }
          if (ui.userCaption.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
              "“${ui.userCaption.trim()}”", color = Color.White.copy(alpha = .55f), fontSize = 15.sp,
              textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // Report building up
      FactsPanel(ui, ar, Modifier.fillMaxWidth().height(200.dp))
      Spacer(Modifier.height(14.dp))
      Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.Center) {
        Row(
          Modifier.clip(RoundedCornerShape(28.dp)).background(Danger).clickable(onClick = onEnd).padding(horizontal = 22.dp, vertical = 13.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Rounded.CallEnd, null, tint = Color.White)
          Spacer(Modifier.width(8.dp))
          Text(if (ar) "إنهاء المساعد" else "End assistant", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

@Composable
private fun StageBar(stage: VoiceStage, ar: Boolean) {
  val labels = if (ar) listOf("السلامة", "الصور", "التفاصيل", "المراجعة") else listOf("Safety", "Photos", "Details", "Review")
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    VoiceStage.entries.forEachIndexed { i, st ->
      val done = st.ordinal < stage.ordinal
      val now = st == stage
      val fill by animateFloatAsState(if (done) 1f else if (now) .5f else 0f, tween(600), label = "fill$i")
      Column(Modifier.weight(1f)) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .15f))) {
          Box(Modifier.fillMaxWidth(fill).height(4.dp).background(if (done) Green else Gold))
        }
        Spacer(Modifier.height(6.dp))
        Text(labels[i], fontSize = 12.sp, color = if (now) Color.White else Color.White.copy(alpha = .5f), fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal)
      }
    }
  }
}

@Composable
private fun EmergencyBanner(ar: Boolean) {
  val ctx = LocalContext.current
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Danger.copy(alpha = .95f)).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(if (ar) "اتصل الحين" else "Call now", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    listOf("997", "998", "911").forEach { n ->
      Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).clickable {
          ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Phone, null, tint = Danger, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(n, color = Danger, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun FactsPanel(ui: VoiceUi, ar: Boolean, modifier: Modifier) {
  val list = rememberLazyListState()
  LaunchedEffect(ui.facts.size) { if (ui.facts.isNotEmpty()) list.animateScrollToItem(ui.facts.size - 1) }
  Column(
    modifier.clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .06f))
      .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(20.dp)).padding(14.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(if (ar) "البلاغ يتعبّى" else "Your report so far", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
      Spacer(Modifier.weight(1f))
      if (ui.stage.ordinal >= VoiceStage.PHOTOS.ordinal) {
        Text("${ui.photosDone}/${ui.photosTotal} ${if (ar) "صور" else "photos"}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }
    }
    Spacer(Modifier.height(8.dp))
    if (ui.facts.isEmpty()) {
      Text(if (ar) "كل إجابة تقولها تنكتب هنا مباشرة." else "Every answer you give is written here as you speak.", color = Color.White.copy(alpha = .5f), fontSize = 13.sp)
    }
    LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      items(ui.facts, key = { it.key }) { f -> FactRow(f, ar) }
    }
  }
}

@Composable
private fun FactRow(f: CollectedFact, ar: Boolean) {
  val appear = remember { Animatable(0f) }
  LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = .7f, stiffness = 300f)) }
  Row(
    Modifier.fillMaxWidth().scale(.9f + .1f * appear.value).clip(RoundedCornerShape(12.dp))
      .background(Color.White.copy(alpha = .07f * appear.value + .01f)).padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(20.dp).clip(CircleShape).background(Green), contentAlignment = Alignment.Center) {
      Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
    Spacer(Modifier.width(10.dp))
    Text(if (ar) f.labelAr else f.labelEn, color = Color.White.copy(alpha = .6f), fontSize = 13.sp)
    Spacer(Modifier.width(8.dp))
    Text(f.value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
  }
}

@Composable
private fun StatusChip(status: VoiceStatus, ar: Boolean) {
  val (label, color) = when (status) {
    VoiceStatus.CONNECTING -> (if (ar) "يتصل" else "Connecting") to Gold
    VoiceStatus.SPEAKING -> (if (ar) "يتكلم" else "Speaking") to Green
    VoiceStatus.LISTENING -> (if (ar) "يسمعك" else "Listening") to Color.White
    else -> "" to Color.White
  }
  Row(
    Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .08f)).padding(horizontal = 12.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(if (status == VoiceStatus.LISTENING) Icons.Rounded.Mic else Icons.Rounded.GraphicEq, null, tint = color, modifier = Modifier.size(14.dp))
    Spacer(Modifier.width(6.dp))
    Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
  }
}

/** A breathing ring of waves: fast and wide while speaking, slow and tight while listening. */
@Composable
fun VoiceOrb(status: VoiceStatus, modifier: Modifier = Modifier) {
  val t = rememberInfiniteTransition(label = "orb")
  val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase")
  val breath by t.animateFloat(.96f, 1.04f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
  val energy by animateFloatAsState(
    when (status) { VoiceStatus.SPEAKING -> 1f; VoiceStatus.CONNECTING -> .5f; else -> .25f },
    tween(350), label = "energy",
  )
  Canvas(modifier) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = size.minDimension * .3f
    drawCircle(Brush.radialGradient(listOf(Green.copy(alpha = .45f * (.5f + energy)), Color.Transparent), c, r * 2.2f), r * 2.2f, c)
    for (k in 0 until 4) {
      val path = Path()
      val amp = (5f + k * 4f) * energy * density
      val speed = 1f + k * .35f
      var a = 0.0
      var first = true
      while (a <= 2 * PI + .01) {
        val rr = r + k * 9 * density + sin(a * (3 + k) + phase * speed).toFloat() * amp + sin(a * 7 - phase * 2).toFloat() * amp * .4f
        val p = Offset(c.x + cos(a).toFloat() * rr, c.y + sin(a).toFloat() * rr)
        if (first) { path.moveTo(p.x, p.y); first = false } else path.lineTo(p.x, p.y)
        a += PI / 90
      }
      path.close()
      drawPath(path, if (k == 0) Color.White.copy(alpha = .9f) else (if (k % 2 == 1) Gold else Green).copy(alpha = .55f - k * .1f), style = Stroke(width = (if (k == 0) 2f else 1.4f) * density))
    }
    drawCircle(
      Brush.radialGradient(listOf(Color(0xFF4BE29A), Color(0xFF0A8A4A), Deep), Offset(c.x - r * .3f, c.y - r * .3f), r * 1.2f),
      r * .92f * breath, c,
    )
  }
}

@Composable
private fun Pill(ui: VoiceUi, ar: Boolean, onExpand: () -> Unit, onEnd: () -> Unit) {
  Row(
    Modifier.padding(horizontal = 12.dp).widthIn(max = 520.dp).fillMaxWidth()
      .clip(RoundedCornerShape(26.dp)).background(Night.copy(alpha = .92f))
      .border(1.dp, Color.White.copy(alpha = .15f), RoundedCornerShape(26.dp))
      .clickable(onClick = onExpand).padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    VoiceOrb(ui.status, Modifier.size(42.dp))
    Spacer(Modifier.width(8.dp))
    Column(Modifier.weight(1f)) {
      Text(
        ui.assistantCaption.ifBlank { if (ar) "المساعد معك" else "Assistant is with you" },
        color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
      )
      if (ui.stage == VoiceStage.PHOTOS) {
        Text("${ui.photosDone}/${ui.photosTotal} ${if (ar) "صور" else "photos"}", color = Gold, fontSize = 11.sp)
      }
    }
    RoundIcon(Icons.Rounded.ExpandLess, if (ar) "تكبير" else "Expand", onExpand, small = true)
    Spacer(Modifier.width(6.dp))
    RoundIcon(Icons.Rounded.Close, if (ar) "إنهاء" else "End", onEnd, small = true, tint = Danger)
  }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, small: Boolean = false, tint: Color = Color.White) {
  Box(
    Modifier.size(if (small) 34.dp else 40.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) { Icon(icon, label, tint = tint, modifier = Modifier.size(if (small) 18.dp else 22.dp)) }
}
