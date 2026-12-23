package com.example.features.capture

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CapturePlan
import com.example.domain.CaptureSession
import com.example.domain.FrameQuality
import com.example.domain.LightQuality
import com.example.domain.SharpnessQuality
import com.example.domain.ShotStatus
import com.example.domain.SkipReason
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.ui.TammatViewModel
import com.example.ui.components.CircleButton
import com.example.ui.components.ErrorState
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusPin
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatSheet
import com.example.ui.components.TammatToggle
import com.example.ui.theme.CameraOverlayColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@Composable
fun CaptureScreen(
  caseId: String,
  viewModel: TammatViewModel,
  onClose: () -> Unit,
  onOpenCoverage: (String) -> Unit,
  onReview: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val session by
    remember(caseId) { viewModel.observeCaptureSession(caseId) }
      .collectAsStateWithLifecycle(initialValue = CapturePlan.newSession(caseId))

  var activeSlotIndex by remember { mutableIntStateOf(0) }
  // Sync index to first pending when Room restores session initially
  var initializedFromRoom by remember { mutableStateOf(false) }
  LaunchedEffect(session.slots) {
    if (!initializedFromRoom && session.slots.any { it.status !is ShotStatus.Pending }) {
      activeSlotIndex = session.currentIndex
      initializedFromRoom = true
    }
  }

  val safeIndex = activeSlotIndex.coerceIn(0, (session.slots.size - 1).coerceAtLeast(0))
  val activeSlot = session.slots[safeIndex]
  val isComplete = CapturePlan.isComplete(session)

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
    }
  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  var frameQuality by remember {
    mutableStateOf(FrameQuality(0.0, 0.0, LightQuality.TOO_DARK, SharpnessQuality.BLURRY))
  }
  var lastAnalysisMs by remember { mutableLongStateOf(0L) }
  var torchEnabled by remember { mutableStateOf(false) }
  var torchSupported by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
  var isSaving by remember { mutableStateOf(false) }
  var storageFailed by remember { mutableStateOf(false) }
  var showSkipSheet by remember { mutableStateOf(false) }
  var flashVisible by remember { mutableStateOf(false) }

  // 3-second floating thumbnail + Damage? toggle after capture
  var lastCapturedSlotId by remember { mutableStateOf<String?>(null) }
  var lastCapturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var lastCapturedDamage by remember { mutableStateOf(false) }

  LaunchedEffect(lastCapturedSlotId) {
    if (lastCapturedSlotId != null) {
      delay(3000L)
      lastCapturedSlotId = null
      lastCapturedBitmap = null
    }
  }

  fun persistBitmap(slotId: String, bitmap: Bitmap) {
    scope.launch {
      isSaving = true
      storageFailed = false
      val jpegBytes = compressToEvidenceJpeg(bitmap)
      val shotName = captureShotLabel(slotId, s)
      val result =
        viewModel.saveCapturedPhoto(
          caseId = caseId,
          slotId = slotId,
          jpegBytes = jpegBytes,
          labelAr = shotName,
          labelEn = shotName,
          damage = false,
        )
      isSaving = false
      result
        .onSuccess {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          flashVisible = true
          delay(150L)
          flashVisible = false
          lastCapturedSlotId = slotId
          lastCapturedBitmap = bitmap
          lastCapturedDamage = false
          viewModel.showToast(s.captureSavedToast)
          val updated = CapturePlan.capture(session, slotId, "temp")
          activeSlotIndex = updated.currentIndex
        }
        .onFailure {
          storageFailed = true
        }
    }
  }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        val bmp = loadBitmapFromUri(context, uri)
        if (bmp != null) {
          val quality = CapturePlan.evaluateQualitySample(sampleBitmapLuma64(bmp))
          frameQuality = quality
          if (quality.canCapture) {
            persistBitmap(activeSlot.spec.id, bmp)
          } else {
            viewModel.showToast(s.captureUploadQualityRejected)
          }
        }
      }
    }

  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  DisposableEffect(Unit) {
    onDispose { analysisExecutor.shutdown() }
  }

  BackHandler(onBack = onClose)

  val colorKey = uiState.selectedVehicle?.colorKey ?: "black"

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(CameraOverlayColors.backdrop)
  ) {
    val isDesktop = maxWidth >= 840.dp

    if (isDesktop) {
      Row(
        modifier =
          Modifier.fillMaxSize()
            .background(c.canvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(TammatTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
      ) {
        // Left: 16:9 camera card
        Box(
          modifier =
            Modifier.weight(0.62f)
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(TammatTheme.radius.card))
              .background(CameraOverlayColors.backdrop),
        ) {
          CameraContentPane(
            hasPermission = hasCameraPermission,
            session = session,
            activeIndex = safeIndex,
            frameQuality = frameQuality,
            isComplete = isComplete,
            torchEnabled = torchEnabled,
            torchSupported = torchSupported,
            isSaving = isSaving,
            storageFailed = storageFailed,
            flashVisible = flashVisible,
            lastCapturedBitmap = lastCapturedBitmap,
            lastCapturedDamage = lastCapturedDamage,
            colorKey = colorKey,
            onClose = onClose,
            onToggleTorch = {
              val next = !torchEnabled
              torchEnabled = next
              boundCamera?.cameraControl?.enableTorch(next)
            },
            onOpenCoverage = { onOpenCoverage(caseId) },
            onShutter = {
              val cap = imageCapture ?: return@CameraContentPane
              if (!frameQuality.canCapture || isSaving || storageFailed) return@CameraContentPane
              cap.takePicture(
                analysisExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                  override fun onCaptureSuccess(image: androidx.camera.core.ImageProxy) {
                    val bmp = imageProxyToBitmap(image)
                    image.close()
                    if (bmp != null) persistBitmap(activeSlot.spec.id, bmp)
                  }

                  override fun onError(exception: ImageCaptureException) {
                    scope.launch { storageFailed = true }
                  }
                },
              )
            },
            onSkipOrReview = {
              if (isComplete) onReview(caseId) else showSkipSheet = true
            },
            onUploadClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onToggleDamage = { checked ->
              lastCapturedDamage = checked
              lastCapturedSlotId?.let { viewModel.setCaptureSlotDamage(caseId, it, checked) }
            },
            onRetryStorage = { storageFailed = false },
            bindCamera = { previewView ->
              val future = ProcessCameraProvider.getInstance(context)
              future.addListener({
                runCatching {
                  val provider = future.get()
                  val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(previewView.surfaceProvider)
                  }
                  val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                  val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                  analyzer.setAnalyzer(analysisExecutor) { proxy ->
                    val now = System.currentTimeMillis()
                    if (now - lastAnalysisMs >= 200L) {
                      lastAnalysisMs = now
                      val luma = sampleImageProxyLuma64(proxy)
                      val evaluated = CapturePlan.evaluateQualitySample(luma)
                      scope.launch { frameQuality = evaluated }
                    }
                    // The voice assistant sees the camera while a conversation runs (about 1 fps).
                    if (viewModel.voice.wantsFrames) imageProxyToSmallJpeg(proxy)?.let(viewModel.voice::sendCameraFrame)
                    proxy.close()
                  }
                  provider.unbindAll()
                  val cam =
                    provider.bindToLifecycle(
                      lifecycleOwner,
                      CameraSelector.DEFAULT_BACK_CAMERA,
                      preview,
                      capture,
                      analyzer,
                    )
                  boundCamera = cam
                  torchSupported = cam.cameraInfo.hasFlashUnit()
                  imageCapture = capture
                }
              }, ContextCompat.getMainExecutor(context))
            },
          )
        }

        // Right: shot list with thumbnails
        TammatCard(modifier = Modifier.weight(0.38f).fillMaxHeight()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = s.captureTitle, style = TammatTheme.type.title, color = c.ink)
            Tag(
              text = s.coverageShotsCount(CapturePlan.capturedCount(session), session.slots.size),
              tone = if (isComplete) TagTone.SUCCESS else TagTone.NEUTRAL,
            )
          }
          Spacer(Modifier.height(TammatTheme.spacing.md))
          LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
            contentPadding = PaddingValues(bottom = TammatTheme.spacing.md),
          ) {
            itemsIndexed(session.slots, key = { _, slot -> slot.spec.id }) { idx, slot ->
              DesktopShotRow(
                slot = slot,
                isCurrent = idx == safeIndex,
                onSelect = { activeSlotIndex = idx },
                onRetake = {
                  viewModel.retakeCaptureSlot(caseId, slot.spec.id)
                  activeSlotIndex = idx
                },
              )
            }
          }
        }
      }
    } else {
      // Phone: full-screen edge-to-edge guided camera
      CameraContentPane(
        hasPermission = hasCameraPermission,
        session = session,
        activeIndex = safeIndex,
        frameQuality = frameQuality,
        isComplete = isComplete,
        torchEnabled = torchEnabled,
        torchSupported = torchSupported,
        isSaving = isSaving,
        storageFailed = storageFailed,
        flashVisible = flashVisible,
        lastCapturedBitmap = lastCapturedBitmap,
        lastCapturedDamage = lastCapturedDamage,
        colorKey = colorKey,
        onClose = onClose,
        onToggleTorch = {
          val next = !torchEnabled
          torchEnabled = next
          boundCamera?.cameraControl?.enableTorch(next)
        },
        onOpenCoverage = { onOpenCoverage(caseId) },
        onShutter = {
          val cap = imageCapture ?: return@CameraContentPane
          if (!frameQuality.canCapture || isSaving || storageFailed) return@CameraContentPane
          cap.takePicture(
            analysisExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
              override fun onCaptureSuccess(image: androidx.camera.core.ImageProxy) {
                val bmp = imageProxyToBitmap(image)
                image.close()
                if (bmp != null) persistBitmap(activeSlot.spec.id, bmp)
              }

              override fun onError(exception: ImageCaptureException) {
                scope.launch { storageFailed = true }
              }
            },
          )
        },
        onSkipOrReview = {
          if (isComplete) onReview(caseId) else showSkipSheet = true
        },
        onUploadClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onToggleDamage = { checked ->
          lastCapturedDamage = checked
          lastCapturedSlotId?.let { viewModel.setCaptureSlotDamage(caseId, it, checked) }
        },
        onRetryStorage = { storageFailed = false },
        bindCamera = { previewView ->
          val future = ProcessCameraProvider.getInstance(context)
          future.addListener({
            runCatching {
              val provider = future.get()
              val preview = Preview.Builder().build().apply {
                setSurfaceProvider(previewView.surfaceProvider)
              }
              val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
              val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
              analyzer.setAnalyzer(analysisExecutor) { proxy ->
                val now = System.currentTimeMillis()
                if (now - lastAnalysisMs >= 200L) {
                  lastAnalysisMs = now
                  val luma = sampleImageProxyLuma64(proxy)
                  val evaluated = CapturePlan.evaluateQualitySample(luma)
                  scope.launch { frameQuality = evaluated }
                }
                if (viewModel.voice.wantsFrames) imageProxyToSmallJpeg(proxy)?.let(viewModel.voice::sendCameraFrame)
                proxy.close()
              }
              provider.unbindAll()
              val cam =
                provider.bindToLifecycle(
                  lifecycleOwner,
                  CameraSelector.DEFAULT_BACK_CAMERA,
                  preview,
                  capture,
                  analyzer,
                )
              boundCamera = cam
              torchSupported = cam.cameraInfo.hasFlashUnit()
              imageCapture = capture
            }
          }, ContextCompat.getMainExecutor(context))
        },
      )
    }
  }

  SkipReasonSheet(
    visible = showSkipSheet,
    useDialogLayout = false,
    onDismiss = { showSkipSheet = false },
    onSelectReason = { reason ->
      showSkipSheet = false
      viewModel.skipCaptureSlot(caseId, activeSlot.spec.id, reason)
      val nextIdx = CapturePlan.skip(session, activeSlot.spec.id, reason).currentIndex
      activeSlotIndex = nextIdx
    },
  )
}

@Composable
private fun CameraContentPane(
  hasPermission: Boolean,
  session: CaptureSession,
  activeIndex: Int,
  frameQuality: FrameQuality,
  isComplete: Boolean,
  torchEnabled: Boolean,
  torchSupported: Boolean,
  isSaving: Boolean,
  storageFailed: Boolean,
  flashVisible: Boolean,
  lastCapturedBitmap: Bitmap?,
  lastCapturedDamage: Boolean,
  colorKey: String,
  onClose: () -> Unit,
  onToggleTorch: () -> Unit,
  onOpenCoverage: () -> Unit,
  onShutter: () -> Unit,
  onSkipOrReview: () -> Unit,
  onUploadClick: () -> Unit,
  onToggleDamage: (Boolean) -> Unit,
  onRetryStorage: () -> Unit,
  bindCamera: (PreviewView) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val activeSlot = session.slots[activeIndex]
  val shutterEnabled = hasPermission && frameQuality.canCapture && !isSaving && !storageFailed

  Box(modifier = Modifier.fillMaxSize().background(CameraOverlayColors.backdrop)) {
    if (!hasPermission) {
      // Camera denied state
      Column(
        modifier =
          Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(TammatTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        StatusPin(
          tone = TagTone.WARNING,
          icon = Icons.Rounded.NoPhotography,
          contentDescription = s.captureCameraDeniedTitle,
        )
        Spacer(Modifier.height(TammatTheme.spacing.md))
        Text(
          text = s.captureCameraDeniedTitle,
          style = TammatTheme.type.title,
          color = CameraOverlayColors.onGlass,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(
          text = s.captureCameraDeniedBody,
          style = TammatTheme.type.body,
          color = CameraOverlayColors.guideNeutral,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TammatTheme.spacing.xl))
        SecondaryButton(
          text = s.captureUploadInstead,
          leadingIcon = Icons.Rounded.PhotoLibrary,
          onClick = onUploadClick,
          testTag = "capture_upload_instead_button",
        )
        Spacer(Modifier.height(TammatTheme.spacing.md))
        GlassPillButton(text = s.actionClose, onClick = onClose, testTag = "capture_denied_close")
      }
      return@Box
    }

    // Full-bleed CameraX preview (no letterboxing)
    AndroidView(
      factory = { ctx ->
        PreviewView(ctx).apply {
          scaleType = PreviewView.ScaleType.FILL_CENTER
          implementationMode = PreviewView.ImplementationMode.COMPATIBLE
          bindCamera(this)
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Corner-bracket guide frame (green when acceptable)
    val guideColor = if (frameQuality.canCapture) c.success else CameraOverlayColors.guideNeutral
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = 32.dp, vertical = 150.dp)
    ) {
      val corner = 34.dp.toPx()
      val stroke = 3.dp.toPx()
      // Top-left
      drawLine(guideColor, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
      drawLine(guideColor, Offset(0f, 0f), Offset(0f, corner), stroke, StrokeCap.Round)
      // Top-right
      drawLine(guideColor, Offset(size.width, 0f), Offset(size.width - corner, 0f), stroke, StrokeCap.Round)
      drawLine(guideColor, Offset(size.width, 0f), Offset(size.width, corner), stroke, StrokeCap.Round)
      // Bottom-left
      drawLine(guideColor, Offset(0f, size.height), Offset(corner, size.height), stroke, StrokeCap.Round)
      drawLine(guideColor, Offset(0f, size.height), Offset(0f, size.height - corner), stroke, StrokeCap.Round)
      // Bottom-right
      drawLine(guideColor, Offset(size.width, size.height), Offset(size.width - corner, size.height), stroke, StrokeCap.Round)
      drawLine(guideColor, Offset(size.width, size.height), Offset(size.width, size.height - corner), stroke, StrokeCap.Round)
    }

    // Top overlay bar + live quality chips
    Column(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.sm),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        GlassCircleButton(
          icon = Icons.Rounded.Close,
          contentDescription = s.actionClose,
          onClick = onClose,
          testTag = "capture_close_button",
        )
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = CameraOverlayColors.glassPill,
          border = BorderStroke(1.dp, CameraOverlayColors.glassBorder),
        ) {
          Text(
            text = "${activeSlot.spec.index}/${session.slots.size} · ${captureShotLabel(activeSlot.spec.id, s)}",
            style = TammatTheme.type.caption,
            color = CameraOverlayColors.onGlass,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.xs),
          )
        }
        GlassCircleButton(
          icon = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
          contentDescription = s.captureFlashToggle,
          onClick = onToggleTorch,
          enabled = torchSupported,
          testTag = "capture_flash_toggle",
        )
      }

      // Live quality chips
      Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        val sharpOk = frameQuality.sharpness == SharpnessQuality.SHARP
        Tag(
          text = if (sharpOk) s.captureSharp else s.captureHoldSteady,
          tone = if (sharpOk) TagTone.SUCCESS else TagTone.WARNING,
        )
        val lightOk = frameQuality.light == LightQuality.GOOD_LIGHT
        val lightText =
          when (frameQuality.light) {
            LightQuality.GOOD_LIGHT -> s.captureGoodLight
            LightQuality.TOO_DARK -> s.captureTooDark
            LightQuality.TOO_BRIGHT -> s.captureTooBright
          }
        Tag(
          text = lightText,
          tone = if (lightOk) TagTone.SUCCESS else TagTone.WARNING,
        )
      }
    }

    if (storageFailed) {
      Box(
        modifier = Modifier.align(Alignment.Center).padding(TammatTheme.spacing.lg),
      ) {
        ErrorState(
          whatHappened = s.captureStorageError,
          onRetry = onRetryStorage,
        )
      }
    }

    // Hint pill + 3s captured thumbnail & Damage? toggle + Bottom controls
    Column(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.md),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      // 3-second captured thumbnail with Damage? toggle
      AnimatedVisibility(
        visible = lastCapturedBitmap != null,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(220)),
      ) {
        lastCapturedBitmap?.let { bmp ->
          Surface(
            shape = RoundedCornerShape(TammatTheme.radius.control),
            color = c.surface,
            border = BorderStroke(1.dp, c.line),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = TammatTheme.spacing.sm, vertical = TammatTheme.spacing.xs),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            ) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = s.captureSavedToast,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(TammatTheme.radius.control)),
              )
              Box(modifier = Modifier.width(136.dp)) {
                TammatToggle(
                  checked = lastCapturedDamage,
                  onCheckedChange = onToggleDamage,
                  title = s.captureDamageToggle,
                  testTag = "capture_damage_toggle",
                )
              }
            }
          }
        }
      }

      // Hint pill
      Surface(
        shape = RoundedCornerShape(TammatTheme.radius.chip),
        color = CameraOverlayColors.glassPill,
        border = BorderStroke(1.dp, CameraOverlayColors.glassBorder),
      ) {
        Text(
          text = s.captureHintStepBack,
          style = TammatTheme.type.micro,
          color = CameraOverlayColors.onGlass,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.xxs),
        )
      }

      // Bottom bar: mini top-down car | Shutter | Skip / Review →
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        MiniCarCoverageButton(
          session = session,
          activeIndex = activeIndex,
          colorKey = colorKey,
          onClick = onOpenCoverage,
        )

        ShutterButton(
          enabled = shutterEnabled,
          contentDescription = s.captureShutterDesc,
          onClick = onShutter,
        )

        if (isComplete) {
          Surface(
            shape = RoundedCornerShape(TammatTheme.radius.chip),
            color = CameraOverlayColors.onGlass,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(TammatTheme.radius.chip))
                .clickable(onClick = onSkipOrReview)
                .testTag("capture_review_button"),
          ) {
            Text(
              text = s.captureReview,
              style = TammatTheme.type.caption,
              color = CameraOverlayColors.backdrop,
              modifier = Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.sm),
            )
          }
        } else {
          GlassPillButton(
            text = s.captureSkip,
            onClick = onSkipOrReview,
            testTag = "capture_skip_button",
          )
        }
      }
    }

    // 150ms white capture flash
    AnimatedVisibility(
      visible = flashVisible,
      enter = fadeIn(tween(40)),
      exit = fadeOut(tween(150)),
    ) {
      Box(modifier = Modifier.fillMaxSize().background(CameraOverlayColors.flashOverlay))
    }
  }
}

@Composable
private fun MiniCarCoverageButton(
  session: CaptureSession,
  activeIndex: Int,
  colorKey: String,
  onClick: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val pulseTransition = rememberInfiniteTransition(label = "zonePulse")
  val pulse by
    pulseTransition.animateFloat(
      initialValue = 0.7f,
      targetValue = 1.25f,
      animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
      label = "zonePulseScale",
    )

  Box(
    modifier =
      Modifier.size(width = 64.dp, height = 76.dp)
        .clip(RoundedCornerShape(TammatTheme.radius.control))
        .background(CameraOverlayColors.glassPill)
        .border(BorderStroke(1.dp, CameraOverlayColors.glassBorder), RoundedCornerShape(TammatTheme.radius.control))
        .clickable(onClick = onClick)
        .semantics { contentDescription = s.coverageTitle }
        .testTag("capture_mini_car_coverage"),
    contentAlignment = Alignment.Center,
  ) {
    Car3D(
      colorKey = colorKey,
      view = CarView.TOP_DOWN,
      interactive = false,
      modifier = Modifier.fillMaxSize().padding(6.dp),
    )
    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      session.slots.forEachIndexed { idx, slot ->
        val px = cx + slot.spec.zoneX * (size.width * 0.42f)
        val py = cy + slot.spec.zoneY * (size.height * 0.44f)
        val status = slot.status
        when {
          idx == activeIndex -> {
            drawCircle(
              color = CameraOverlayColors.onGlass.copy(alpha = 0.65f),
              radius = 5.dp.toPx() * pulse,
              center = Offset(px, py),
              style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(CameraOverlayColors.onGlass, radius = 2.5.dp.toPx(), center = Offset(px, py))
          }
          status is ShotStatus.Captured && status.damage ->
            drawCircle(c.danger, radius = 3.2.dp.toPx(), center = Offset(px, py))
          status is ShotStatus.Captured ->
            drawCircle(c.success, radius = 3.0.dp.toPx(), center = Offset(px, py))
        }
      }
    }
  }
}

@Composable
private fun ShutterButton(
  enabled: Boolean,
  contentDescription: String,
  onClick: () -> Unit,
) {
  val ringColor = if (enabled) CameraOverlayColors.shutterRing else CameraOverlayColors.shutterDisabled
  Box(
    modifier =
      Modifier.size(72.dp)
        .clip(CircleShape)
        .border(BorderStroke(3.dp, ringColor), CircleShape)
        .clickable(enabled = enabled, onClick = onClick)
        .semantics { this.contentDescription = contentDescription }
        .testTag("capture_shutter_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(56.dp)
          .clip(CircleShape)
          .background(ringColor)
    )
  }
}

@Composable
private fun GlassCircleButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  enabled: Boolean = true,
  testTag: String,
) {
  Box(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .size(44.dp)
        .clip(CircleShape)
        .background(CameraOverlayColors.glassPill)
        .border(BorderStroke(1.dp, CameraOverlayColors.glassBorder), CircleShape)
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (enabled) CameraOverlayColors.onGlass else CameraOverlayColors.shutterDisabled,
      modifier = Modifier.size(TammatTheme.sizes.iconMd),
    )
  }
}

@Composable
private fun GlassPillButton(
  text: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(TammatTheme.radius.chip),
    color = CameraOverlayColors.glassPill,
    border = BorderStroke(1.dp, CameraOverlayColors.glassBorder),
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(TammatTheme.radius.chip))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Text(
      text = text,
      style = TammatTheme.type.caption,
      color = CameraOverlayColors.onGlass,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.sm),
    )
  }
}

@Composable
private fun DesktopShotRow(
  slot: com.example.domain.CaptureSlot,
  isCurrent: Boolean,
  onSelect: () -> Unit,
  onRetake: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val thumb = remember(slot.localFilePath) { loadThumbnailBitmap(slot.localFilePath, 96) }
  val status = slot.status

  TammatCard(
    onClick = onSelect,
    contentPadding = TammatTheme.spacing.sm,
    testTag = "desktop_shot_${slot.spec.id}",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      if (thumb != null) {
        Image(
          bitmap = thumb.asImageBitmap(),
          contentDescription = captureShotLabel(slot.spec.id, s),
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(40.dp).clip(RoundedCornerShape(TammatTheme.radius.control)),
        )
      } else {
        StatusPin(
          tone =
            when {
              status is ShotStatus.Captured && status.damage -> TagTone.DANGER
              status is ShotStatus.Captured -> TagTone.SUCCESS
              isCurrent -> TagTone.WARNING
              else -> TagTone.NEUTRAL
            },
          icon = if (status is ShotStatus.Captured) Icons.Rounded.Check else Icons.Rounded.PhotoLibrary,
          contentDescription = captureShotLabel(slot.spec.id, s),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${slot.spec.index}. ${captureShotLabel(slot.spec.id, s)}",
          style = TammatTheme.type.caption,
          color = c.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (slot.spec.optional) {
          Text(text = s.captureOptionalTag, style = TammatTheme.type.micro, color = c.ink3)
        }
      }
      if (status is ShotStatus.Captured) {
        CircleButton(
          icon = Icons.Rounded.Refresh,
          contentDescription = s.captureRetake,
          onClick = onRetake,
          raised = true,
          testTag = "retake_${slot.spec.id}",
        )
      }
    }
  }
}

@Composable
private fun SkipReasonSheet(
  visible: Boolean,
  useDialogLayout: Boolean,
  onDismiss: () -> Unit,
  onSelectReason: (SkipReason) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val reasons =
    listOf(
      Triple(SkipReason.UNSAFE, s.captureSkipUnsafe, Icons.Rounded.Warning),
      Triple(SkipReason.BLOCKED, s.captureSkipBlocked, Icons.Rounded.Block),
      Triple(SkipReason.NOT_APPLICABLE, s.captureSkipNotApplicable, Icons.Rounded.RemoveCircleOutline),
    )

  TammatSheet(
    visible = visible,
    title = s.captureSkipSheetTitle,
    onDismiss = onDismiss,
    useDialogLayout = useDialogLayout,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      reasons.forEach { (reason, label, icon) ->
        TammatCard(
          onClick = { onSelectReason(reason) },
          contentPadding = TammatTheme.spacing.md,
          testTag = "skip_reason_${reason.wireName}",
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
          ) {
            StatusPin(
              tone = if (reason == SkipReason.UNSAFE) TagTone.WARNING else TagTone.NEUTRAL,
              icon = icon,
              contentDescription = label,
            )
            Text(text = label, style = TammatTheme.type.headline, color = c.ink)
          }
        }
      }
    }
  }
}
