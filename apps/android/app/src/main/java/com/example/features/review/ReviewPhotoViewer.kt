package com.example.features.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.CaptureSlot
import com.example.features.capture.captureShotLabel
import com.example.features.capture.loadThumbnailBitmap
import com.example.ui.theme.CameraOverlayColors
import com.example.ui.theme.TammatTheme

@Composable
fun ReviewPhotoViewer(
  photos: List<CaptureSlot>,
  initialIndex: Int,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val s = TammatTheme.strings
  val pagerState =
    rememberPagerState(
      initialPage = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
      pageCount = { photos.size },
    )

  Box(modifier = Modifier.fillMaxSize().background(CameraOverlayColors.backdrop)) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize(),
    ) { page ->
      val slot = photos[page]
      val bmp = remember(slot.localFilePath) { loadThumbnailBitmap(slot.localFilePath, maxDim = 1440) }
      var scale by remember(page) { mutableFloatStateOf(1f) }
      var offsetX by remember(page) { mutableFloatStateOf(0f) }
      var offsetY by remember(page) { mutableFloatStateOf(0f) }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(page) {
              detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                scale = nextScale
                if (nextScale > 1f) {
                  offsetX += pan.x
                  offsetY += pan.y
                } else {
                  offsetX = 0f
                  offsetY = 0f
                }
              }
            },
        contentAlignment = Alignment.Center,
      ) {
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = captureShotLabel(slot.spec.id, s),
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer(
                  scaleX = scale,
                  scaleY = scale,
                  translationX = offsetX,
                  translationY = offsetY,
                ),
          )
        }
      }
    }

    // Top overlay bar
    Row(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(TammatTheme.spacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(CameraOverlayColors.glassPill)
            .clickable(onClick = onDismiss)
            .testTag("photo_viewer_close"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.Close,
          contentDescription = s.actionClose,
          tint = CameraOverlayColors.onGlass,
        )
      }
      val active = photos.getOrNull(pagerState.currentPage)
      if (active != null) {
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = CameraOverlayColors.glassPill,
          border = BorderStroke(1.dp, CameraOverlayColors.glassBorder),
          modifier = Modifier.padding(start = TammatTheme.spacing.sm),
        ) {
          Text(
            text = "${pagerState.currentPage + 1}/${photos.size} · ${captureShotLabel(active.spec.id, s)}",
            style = TammatTheme.type.caption,
            color = CameraOverlayColors.onGlass,
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.md, vertical = TammatTheme.spacing.xs),
          )
        }
      }
    }
  }
}
