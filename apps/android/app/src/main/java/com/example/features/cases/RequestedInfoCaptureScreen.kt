package com.example.features.cases

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.CaseLifecycle
import com.example.features.capture.compressToEvidenceJpeg
import com.example.features.capture.loadBitmapFromUri
import com.example.features.capture.loadThumbnailBitmap
import com.example.i18n.AppLanguage
import com.example.ui.TammatViewModel
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RequestedInfoCaptureScreen(
  caseId: String,
  viewModel: TammatViewModel,
  onBack: () -> Unit,
  onCompleted: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val scope = rememberCoroutineScope()

  val requestedShots = CaseLifecycle.defaultRequestedShots
  val capturedPaths = remember { mutableStateMapOf<String, String>() }
  var activeShotId by remember { mutableStateOf(requestedShots.first().id) }
  var saving by remember { mutableStateOf(false) }

  fun persistBitmap(slotId: String, bytes: ByteArray) {
    val spec = requestedShots.firstOrNull { it.id == slotId } ?: return
    saving = true
    scope.launch {
      val res =
        viewModel.saveCapturedPhoto(
          caseId = caseId,
          slotId = "req_$slotId",
          jpegBytes = bytes,
          labelAr = spec.labelAr,
          labelEn = spec.labelEn,
          damage = slotId == "leftWheel",
        )
      saving = false
      res.onSuccess { (_, path) ->
        capturedPaths[slotId] = path
        val nextMissing = requestedShots.firstOrNull { !capturedPaths.containsKey(it.id) }
        if (nextMissing != null) activeShotId = nextMissing.id
      }
    }
  }

  val cameraPreviewLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
      if (bitmap != null) {
        scope.launch {
          val bytes = withContext(Dispatchers.Default) { compressToEvidenceJpeg(bitmap) }
          persistBitmap(activeShotId, bytes)
        }
      }
    }

  val cameraPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) cameraPreviewLauncher.launch(null)
    }

  val pickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val bytes =
            withContext(Dispatchers.IO) {
              loadBitmapFromUri(context, uri)?.let { compressToEvidenceJpeg(it) }
            }
          if (bytes != null) persistBitmap(activeShotId, bytes)
        }
      }
    }

  val allDone = requestedShots.all { capturedPaths.containsKey(it.id) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      TopBar(
        title = s.captureRequestedHeader,
        subtitle = s.infoReqBody,
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            raised = true,
            testTag = "requested_capture_back",
          )
        },
      )

      Column(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TammatTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
      ) {
        requestedShots.forEach { spec ->
          val path = capturedPaths[spec.id]
          val bmp = remember(path) { loadThumbnailBitmap(path, 480) }
          TammatCard(
            onClick = { activeShotId = spec.id },
            testTag = "requested_shot_card_${spec.id}",
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isArabic) spec.labelAr else spec.labelEn,
                style = TammatTheme.type.headline,
                color = c.ink,
                modifier = Modifier.weight(1f),
              )
              if (path != null) {
                Tag(text = s.coverageLegendCaptured, tone = TagTone.SUCCESS, leadingIcon = Icons.Rounded.Check)
              } else {
                Tag(text = s.coverageLegendRemaining, tone = TagTone.WARNING)
              }
            }
            Spacer(Modifier.height(TammatTheme.spacing.sm))
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = if (isArabic) spec.labelAr else spec.labelEn,
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(TammatTheme.radius.control))
                    .border(BorderStroke(1.dp, c.line), RoundedCornerShape(TammatTheme.radius.control)),
              )
            } else {
              Surface(
                shape = RoundedCornerShape(TammatTheme.radius.control),
                color = c.surfaceSunken,
                border = BorderStroke(1.dp, c.line),
                modifier = Modifier.fillMaxWidth().height(92.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = c.ink3, modifier = Modifier.size(28.dp))
                }
              }
            }
            Spacer(Modifier.height(TammatTheme.spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs), modifier = Modifier.fillMaxWidth()) {
              SecondaryButton(
                text = s.reportOpenCameraButton,
                leadingIcon = Icons.Rounded.PhotoCamera,
                enabled = !saving,
                onClick = {
                  activeShotId = spec.id
                  val hasCam =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                      PackageManager.PERMISSION_GRANTED
                  if (hasCam) cameraPreviewLauncher.launch(null)
                  else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                },
                modifier = Modifier.weight(1f),
                testTag = "requested_camera_btn_${spec.id}",
              )
              SecondaryButton(
                text = s.captureUploadInstead,
                leadingIcon = Icons.Rounded.PhotoLibrary,
                enabled = !saving,
                onClick = {
                  activeShotId = spec.id
                  pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f),
                testTag = "requested_upload_btn_${spec.id}",
              )
            }
          }
        }
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.md),
      ) {
        PrimaryButton(
          text = s.infoReqCompleteSend,
          enabled = allDone && !saving,
          loading = saving,
          leadingIcon = Icons.Rounded.Check,
          onClick = {
            viewModel.provideRequestedInfo(caseId, s.captureRequestedDoneToast)
            onCompleted()
          },
          testTag = "requested_info_submit_button",
        )
      }
    }
  }
}
