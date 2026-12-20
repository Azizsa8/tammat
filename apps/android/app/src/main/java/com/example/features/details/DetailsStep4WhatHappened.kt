package com.example.features.details

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.SummaryDrafter
import com.example.domain.AccidentDetails
import com.example.domain.SketchArrow
import com.example.domain.SketchCar
import com.example.domain.SketchState
import com.example.domain.TruthLevel
import com.example.domain.WhatHappenedDetails
import com.example.i18n.AppLanguage
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TextAction
import com.example.ui.components.TruthTag
import com.example.ui.theme.SketchColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class SketchMode {
  MOVE,
  ARROW,
  IMPACT,
}

@Composable
fun DetailsStep4WhatHappened(
  details: AccidentDetails,
  onChangeHappened: (WhatHappenedDetails) -> Unit,
  onSaveVoiceNote: suspend (File, Int) -> Result<Pair<String, String>>,
  onToast: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val data = details.happened

  var aiLoading by remember { mutableStateOf(false) }
  var aiError by remember { mutableStateOf<String?>(null) }
  var editingAiDraft by remember { mutableStateOf(false) }

  // Voice recording state
  var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
  var tempAudioFile by remember { mutableStateOf<File?>(null) }
  var isRecording by remember { mutableStateOf(false) }
  var recordSeconds by remember { mutableIntStateOf(0) }
  val waveform = remember { mutableStateListOf<Float>() }
  var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
  var isPlaying by remember { mutableStateOf(false) }

  val audioPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted) onToast(s.detailsVoicePermissionDenied)
    }

  DisposableEffect(Unit) {
    onDispose {
      runCatching {
        recorder?.stop()
        recorder?.release()
      }
      runCatching {
        mediaPlayer?.stop()
        mediaPlayer?.release()
      }
    }
  }

  fun stopRecordingAndPersist() {
    val active = recorder ?: return
    val outFile = tempAudioFile
    val dur = recordSeconds.coerceAtLeast(1)
    recorder = null
    isRecording = false
    runCatching {
      active.stop()
      active.release()
    }
    if (outFile != null && outFile.exists() && outFile.length() > 0L) {
      scope.launch {
        onSaveVoiceNote(outFile, dur)
          .onSuccess { (path, sha) ->
            onChangeHappened(
              data.copy(
                voiceNotePath = path,
                voiceNoteSha256 = sha,
                voiceNoteDurationSec = dur,
              )
            )
            onToast(s.detailsVoiceSaved)
          }
          .onFailure { onToast(s.captureStorageError) }
      }
    }
  }

  @Suppress("DEPRECATION")
  fun startRecording() {
    val hasMic =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
      return
    }
    runCatching {
      val f = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
      val rec =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
        else MediaRecorder()
      rec.setAudioSource(MediaRecorder.AudioSource.MIC)
      rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      rec.setAudioEncodingBitRate(64_000)
      rec.setAudioSamplingRate(16_000)
      rec.setMaxDuration(120_000)
      rec.setOutputFile(f.absolutePath)
      rec.prepare()
      rec.start()
      tempAudioFile = f
      recorder = rec
      recordSeconds = 0
      waveform.clear()
      isRecording = true
    }.onFailure {
      isRecording = false
      onToast(s.detailsVoicePermissionDenied)
    }
  }

  LaunchedEffect(isRecording) {
    if (isRecording) {
      var ticks = 0
      while (isRecording && recordSeconds < 120) {
        delay(120L)
        ticks++
        val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0.15f)
        waveform.add(amp.coerceIn(0.12f, 1f))
        if (waveform.size > 36) waveform.removeAt(0)
        if (ticks % 8 == 0) {
          recordSeconds += 1
          if (recordSeconds >= 120) stopRecordingAndPersist()
        }
      }
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsSketchTitle, style = TammatTheme.type.title, color = c.ink)
        TruthTag(level = TruthLevel.REPORTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(text = s.detailsSketchHint, style = TammatTheme.type.micro, color = c.ink3)
      Spacer(Modifier.height(TammatTheme.spacing.sm))

      IncidentSketchBuilder(
        sketch = data.sketch,
        onChange = { next -> onChangeHappened(data.copy(sketch = next)) },
      )
    }

    // Statement + hold-to-record voice note
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsStatementTitle, style = TammatTheme.type.headline, color = c.ink)
        TruthTag(level = TruthLevel.REPORTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xs))
      ValidatedField(
        value = data.statementText,
        onValueChange = { onChangeHappened(data.copy(statementText = it)) },
        label = s.detailsStatementTitle,
        placeholder = s.detailsStatementPlaceholder,
        singleLine = false,
        testTag = "details_statement_input",
      )

      Spacer(Modifier.height(TammatTheme.spacing.md))
      Text(text = s.detailsVoiceTitle, style = TammatTheme.type.caption, color = c.ink2)
      Spacer(Modifier.height(TammatTheme.spacing.xs))

      // Hold-to-record control + live waveform
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.control),
        color = if (isRecording) c.dangerSoft else c.surfaceSunken,
        border = BorderStroke(1.dp, if (isRecording) c.danger else c.line),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(TammatTheme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(if (isRecording) c.danger else c.action)
                .pointerInput(Unit) {
                  awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    startRecording()
                    waitForUpOrCancellation()
                    if (isRecording) stopRecordingAndPersist()
                  }
                }
                .testTag("hold_to_record_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
              contentDescription = s.detailsVoiceHoldHint,
              tint = c.onAction,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isRecording) "${s.detailsVoiceRecording} ${recordSeconds}s / 120s" else s.detailsVoiceHoldHint,
              style = TammatTheme.type.caption,
              color = if (isRecording) c.danger else c.ink,
            )
            if (isRecording && waveform.isNotEmpty()) {
              Spacer(Modifier.height(4.dp))
              Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                val barW = size.width / 36f
                waveform.forEachIndexed { idx, v ->
                  val h = (v * size.height).coerceAtLeast(3f)
                  drawRect(
                    color = c.danger,
                    topLeft = Offset(idx * barW, (size.height - h) / 2f),
                    size = Size((barW * 0.65f).coerceAtLeast(2f), h),
                  )
                }
              }
            } else {
              Text(text = s.detailsVoiceMaxHint, style = TammatTheme.type.micro, color = c.ink3)
            }
          }
        }
      }

      if (!data.voiceNotePath.isNullOrBlank()) {
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
        ) {
          Tag(
            text = "${data.voiceNoteDurationSec}s · SHA-256 ${(data.voiceNoteSha256 ?: "").take(8)}",
            tone = TagTone.SUCCESS,
          )
          Spacer(Modifier.weight(1f))
          Surface(
            shape = CircleShape,
            color = c.surfaceSunken,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(40.dp)
                .clip(CircleShape)
                .clickable {
                  if (isPlaying) {
                    runCatching {
                      mediaPlayer?.stop()
                      mediaPlayer?.release()
                    }
                    mediaPlayer = null
                    isPlaying = false
                  } else {
                    runCatching {
                      val mp = MediaPlayer().apply {
                        setDataSource(data.voiceNotePath)
                        prepare()
                        setOnCompletionListener {
                          isPlaying = false
                          release()
                          mediaPlayer = null
                        }
                        start()
                      }
                      mediaPlayer = mp
                      isPlaying = true
                    }
                  }
                }
                .testTag("play_voice_note_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) s.detailsVoiceStop else s.detailsVoicePlay,
                tint = c.ink,
              )
            }
          }
          TextAction(
            text = s.detailsVoiceRerecord,
            onClick = {
              onChangeHappened(data.copy(voiceNotePath = null, voiceNoteSha256 = null, voiceNoteDurationSec = 0))
            },
            testTag = "rerecord_voice_note_button",
          )
        }
      }
    }

    // Optional Gemini summary drafter (labelled Suggested)
    TammatCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = s.detailsAiDraftTitle, style = TammatTheme.type.headline, color = c.ink)
        TruthTag(level = TruthLevel.SUGGESTED)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(text = s.detailsAiDraftNote, style = TammatTheme.type.micro, color = c.ink3)
      Spacer(Modifier.height(TammatTheme.spacing.sm))

      SecondaryButton(
        text = if (aiLoading) s.detailsAiDrafting else s.detailsAiDraftButton,
        leadingIcon = Icons.Rounded.AutoAwesome,
        enabled = !aiLoading,
        onClick = {
          aiError = null
          aiLoading = true
          editingAiDraft = false
          scope.launch {
            SummaryDrafter.draftNeutralSummary(
              details = details,
              isArabic = isArabic,
              onStreamingChunk = { streamed ->
                onChangeHappened(data.copy(aiDraftText = streamed, aiDraftAccepted = false))
              },
            ).onSuccess { text ->
              onChangeHappened(data.copy(aiDraftText = text, aiDraftAccepted = false))
            }.onFailure { err ->
              aiError = err.localizedMessage ?: "Could not draft summary."
            }
            aiLoading = false
          }
        },
        testTag = "draft_ai_summary_button",
      )

      if (!aiError.isNullOrBlank()) {
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(text = aiError.orEmpty(), style = TammatTheme.type.micro, color = c.danger)
      }

      if (!data.aiDraftText.isNullOrBlank()) {
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        if (editingAiDraft) {
          ValidatedField(
            value = data.aiDraftText,
            onValueChange = { onChangeHappened(data.copy(aiDraftText = it)) },
            label = s.detailsAiDraftTitle,
            singleLine = false,
            testTag = "ai_draft_edit_input",
          )
        } else {
          Surface(
            shape = RoundedCornerShape(TammatTheme.radius.control),
            color = c.surfaceSunken,
            border = BorderStroke(1.dp, c.line),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = data.aiDraftText,
              style = TammatTheme.type.body,
              color = c.ink,
              modifier = Modifier.padding(TammatTheme.spacing.sm),
            )
          }
        }
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          TextAction(
            text = s.detailsAiDraftAccept,
            onClick = {
              onChangeHappened(
                data.copy(
                  statementText = data.aiDraftText,
                  aiDraftAccepted = true,
                )
              )
              editingAiDraft = false
            },
            testTag = "ai_draft_accept_button",
          )
          TextAction(
            text = s.detailsAiDraftEdit,
            onClick = { editingAiDraft = !editingAiDraft },
            testTag = "ai_draft_edit_button",
          )
          TextAction(
            text = s.detailsAiDraftDiscard,
            onClick = {
              onChangeHappened(data.copy(aiDraftText = null, aiDraftAccepted = false))
              editingAiDraft = false
            },
            testTag = "ai_draft_discard_button",
          )
        }
      }
    }
  }
}

@Composable
private fun IncidentSketchBuilder(
  sketch: SketchState,
  onChange: (SketchState) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var mode by remember { mutableStateOf(SketchMode.MOVE) }
  var selectedCar by remember { mutableStateOf("own") }
  var draftArrowStart by remember { mutableStateOf<Offset?>(null) }
  var draftArrowEnd by remember { mutableStateOf<Offset?>(null) }

  val roadColor = if (c.isDark) SketchColors.roadDark else SketchColors.roadLight
  val laneColor = if (c.isDark) SketchColors.laneDark else SketchColors.laneLight

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
    ChipGroup(
      options =
        listOf(
          ChipOption(SketchMode.MOVE, s.detailsSketchModeMove, "sketch_mode_move"),
          ChipOption(SketchMode.ARROW, s.detailsSketchModeArrow, "sketch_mode_arrow"),
          ChipOption(SketchMode.IMPACT, s.detailsSketchModeImpact, "sketch_mode_impact"),
        ),
      selected = mode,
      onSelected = { mode = it },
    )

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(250.dp)
          .clip(RoundedCornerShape(TammatTheme.radius.control))
          .background(roadColor)
          .border(1.dp, c.line, RoundedCornerShape(TammatTheme.radius.control))
          .pointerInput(mode, selectedCar, sketch) {
            when (mode) {
              SketchMode.MOVE -> {
                detectTransformGestures { centroid, pan, _, rotation ->
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val h = size.height.toFloat().coerceAtLeast(1f)
                  val dOwn = hypot(centroid.x - sketch.ownCar.xNorm * w, centroid.y - sketch.ownCar.yNorm * h)
                  val dOther = hypot(centroid.x - sketch.otherCar.xNorm * w, centroid.y - sketch.otherCar.yNorm * h)
                  val targetOwn = dOwn <= dOther
                  selectedCar = if (targetOwn) "own" else "other"
                  if (targetOwn) {
                    val nx = (sketch.ownCar.xNorm + pan.x / w).coerceIn(0.1f, 0.9f)
                    val ny = (sketch.ownCar.yNorm + pan.y / h).coerceIn(0.1f, 0.9f)
                    onChange(sketch.copy(ownCar = sketch.ownCar.copy(xNorm = nx, yNorm = ny, rotationDeg = (sketch.ownCar.rotationDeg + rotation) % 360f)))
                  } else {
                    val nx = (sketch.otherCar.xNorm + pan.x / w).coerceIn(0.1f, 0.9f)
                    val ny = (sketch.otherCar.yNorm + pan.y / h).coerceIn(0.1f, 0.9f)
                    onChange(sketch.copy(otherCar = sketch.otherCar.copy(xNorm = nx, yNorm = ny, rotationDeg = (sketch.otherCar.rotationDeg + rotation) % 360f)))
                  }
                }
              }

              SketchMode.ARROW -> {
                detectDragGestures(
                  onDragStart = { start ->
                    draftArrowStart = start
                    draftArrowEnd = start
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    draftArrowEnd = change.position
                  },
                  onDragEnd = {
                    val a = draftArrowStart
                    val b = draftArrowEnd
                    draftArrowStart = null
                    draftArrowEnd = null
                    if (a != null && b != null && hypot(b.x - a.x, b.y - a.y) > 20f) {
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      val newArrow =
                        SketchArrow(
                          id = UUID.randomUUID().toString().take(6),
                          startX = (a.x / w).coerceIn(0f, 1f),
                          startY = (a.y / h).coerceIn(0f, 1f),
                          endX = (b.x / w).coerceIn(0f, 1f),
                          endY = (b.y / h).coerceIn(0f, 1f),
                          isOwnCar = selectedCar == "own",
                        )
                      onChange(sketch.copy(arrows = sketch.arrows.takeLast(3) + newArrow))
                    }
                  },
                )
              }

              SketchMode.IMPACT -> {
                detectTapGestures { pos ->
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val h = size.height.toFloat().coerceAtLeast(1f)
                  onChange(
                    sketch.copy(
                      impactX = (pos.x / w).coerceIn(0.05f, 0.95f),
                      impactY = (pos.y / h).coerceIn(0.05f, 0.95f),
                    )
                  )
                }
              }
            }
          }
          .testTag("incident_sketch_canvas"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        // Road lane markings (physical, never mirrored)
        val dash = PathEffect.dashPathEffect(floatArrayOf(22f, 16f), 0f)
        drawLine(laneColor, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeWidth = 4f, pathEffect = dash)
        drawLine(laneColor.copy(alpha = 0.7f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 3f, pathEffect = dash)

        // Direction arrows
        sketch.arrows.forEach { a ->
          drawArrow(
            start = Offset(a.startX * size.width, a.startY * size.height),
            end = Offset(a.endX * size.width, a.endY * size.height),
            color = if (a.isOwnCar) SketchColors.arrowOwn else SketchColors.arrowOther,
          )
        }
        val ds = draftArrowStart
        val de = draftArrowEnd
        if (ds != null && de != null) {
          drawArrow(ds, de, SketchColors.arrowOwn)
        }

        // Cars
        drawTopDownCar(sketch.ownCar, size, SketchColors.ownCar, selectedCar == "own", c.success)
        drawTopDownCar(sketch.otherCar, size, SketchColors.otherCar, selectedCar == "other", c.warning)

        // Point of impact marker
        if (sketch.impactX != null && sketch.impactY != null) {
          val p = Offset(sketch.impactX * size.width, sketch.impactY * size.height)
          drawCircle(SketchColors.impactRed.copy(alpha = 0.25f), radius = 22f, center = p)
          drawCircle(SketchColors.impactRed, radius = 9f, center = p)
        }
      }
    }

    // Accessible rotation sliders (ideal for single-finger / mouse users too)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      Text(text = s.detailsSketchRotateOwn, style = TammatTheme.type.micro, color = c.ink2, modifier = Modifier.width(86.dp))
      Slider(
        value = sketch.ownCar.rotationDeg,
        onValueChange = { angle -> onChange(sketch.copy(ownCar = sketch.ownCar.copy(rotationDeg = angle))) },
        valueRange = -180f..180f,
        colors = SliderDefaults.colors(thumbColor = c.action, activeTrackColor = c.action),
        modifier = Modifier.weight(1f),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      Text(text = s.detailsSketchRotateOther, style = TammatTheme.type.micro, color = c.ink2, modifier = Modifier.width(86.dp))
      Slider(
        value = sketch.otherCar.rotationDeg,
        onValueChange = { angle -> onChange(sketch.copy(otherCar = sketch.otherCar.copy(rotationDeg = angle))) },
        valueRange = -180f..180f,
        colors = SliderDefaults.colors(thumbColor = c.ink2, activeTrackColor = c.ink2),
        modifier = Modifier.weight(1f),
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      TextAction(
        text = s.detailsSketchReset,
        onClick = { onChange(SketchState()) },
        testTag = "sketch_reset_button",
      )
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTopDownCar(
  car: SketchCar,
  canvasSize: Size,
  fill: Color,
  selected: Boolean,
  ringColor: Color,
) {
  val cx = car.xNorm * canvasSize.width
  val cy = car.yNorm * canvasSize.height
  val cw = 36f
  val ch = 66f
  rotate(degrees = car.rotationDeg, pivot = Offset(cx, cy)) {
    if (selected) {
      drawRoundRect(
        color = ringColor,
        topLeft = Offset(cx - cw / 2f - 5f, cy - ch / 2f - 5f),
        size = Size(cw + 10f, ch + 10f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 3f),
      )
    }
    drawRoundRect(
      color = fill,
      topLeft = Offset(cx - cw / 2f, cy - ch / 2f),
      size = Size(cw, ch),
      cornerRadius = CornerRadius(9f, 9f),
    )
    // Windshield marks the front unambiguously
    drawRoundRect(
      color = SketchColors.carWindow,
      topLeft = Offset(cx - cw / 2f + 5f, cy - ch / 2f + 13f),
      size = Size(cw - 10f, 12f),
      cornerRadius = CornerRadius(3f, 3f),
    )
    // Rear window
    drawRoundRect(
      color = SketchColors.carWindow.copy(alpha = 0.7f),
      topLeft = Offset(cx - cw / 2f + 6f, cy + ch / 2f - 17f),
      size = Size(cw - 12f, 8f),
      cornerRadius = CornerRadius(2f, 2f),
    )
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrow(
  start: Offset,
  end: Offset,
  color: Color,
) {
  drawLine(color = color, start = start, end = end, strokeWidth = 6f, cap = StrokeCap.Round)
  val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
  val headLen = 18.0
  val p1 = Offset((end.x - headLen * cos(angle - 0.5)).toFloat(), (end.y - headLen * sin(angle - 0.5)).toFloat())
  val p2 = Offset((end.x - headLen * cos(angle + 0.5)).toFloat(), (end.y - headLen * sin(angle + 0.5)).toFloat())
  val path = Path().apply {
    moveTo(end.x, end.y)
    lineTo(p1.x, p1.y)
    lineTo(p2.x, p2.y)
    close()
  }
  drawPath(path, color = color)
}
