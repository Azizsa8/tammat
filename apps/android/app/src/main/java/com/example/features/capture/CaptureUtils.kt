package com.example.features.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.example.i18n.TammatStrings
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

fun captureShotLabel(shotId: String, s: TammatStrings): String =
  when (shotId) {
    "front" -> s.captureShotFront
    "frontRightCorner" -> s.captureShotFrontRight
    "rightSide" -> s.captureShotRightSide
    "rearRightCorner" -> s.captureShotRearRight
    "rear" -> s.captureShotRear
    "rearLeftCorner" -> s.captureShotRearLeft
    "leftSide" -> s.captureShotLeftSide
    "frontLeftCorner" -> s.captureShotFrontLeft
    "roof" -> s.captureShotRoof
    "damageCloseUp" -> s.captureShotDamageCloseUp
    "ownPlate" -> s.captureShotOwnPlate
    "otherPlate" -> s.captureShotOtherPlate
    "wholeScene" -> s.captureShotWholeScene
    else -> shotId
  }

fun sampleImageProxyLuma64(image: ImageProxy): IntArray {
  val yPlane = image.planes[0]
  val buffer = yPlane.buffer
  val rowStride = yPlane.rowStride
  val pixelStride = yPlane.pixelStride
  val srcW = image.width
  val srcH = image.height
  val out = IntArray(64 * 64)
  if (srcW <= 0 || srcH <= 0) return out
  val limit = buffer.limit()

  for (dy in 0 until 64) {
    val sy = (dy * srcH) / 64
    val rowBase = sy * rowStride
    for (dx in 0 until 64) {
      val sx = (dx * srcW) / 64
      val index = rowBase + sx * pixelStride
      if (index in 0 until limit) {
        out[dy * 64 + dx] = buffer.get(index).toInt() and 0xFF
      }
    }
  }
  return out
}

fun sampleBitmapLuma64(bitmap: Bitmap): IntArray {
  val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
  val pixels = IntArray(64 * 64)
  scaled.getPixels(pixels, 0, 64, 0, 0, 64, 64)
  val luma = IntArray(64 * 64)
  for (i in pixels.indices) {
    val p = pixels[i]
    val r = (p shr 16) and 0xFF
    val g = (p shr 8) and 0xFF
    val b = p and 0xFF
    luma[i] = ((0.299 * r) + (0.587 * g) + (0.114 * b)).roundToInt().coerceIn(0, 255)
  }
  if (scaled !== bitmap) scaled.recycle()
  return luma
}

fun compressToEvidenceJpeg(bitmap: Bitmap, maxSidePx: Int = 2560, quality: Int = 85): ByteArray {
  val longest = max(bitmap.width, bitmap.height)
  val target =
    if (longest > maxSidePx) {
      val ratio = maxSidePx.toFloat() / longest.toFloat()
      val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
      val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
      Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    } else {
      bitmap
    }
  val stream = ByteArrayOutputStream()
  target.compress(Bitmap.CompressFormat.JPEG, quality, stream)
  if (target !== bitmap) target.recycle()
  return stream.toByteArray()
}

fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
  return runCatching {
    val bmp = image.toBitmap()
    val rotation = image.imageInfo.rotationDegrees
    if (rotation != 0) {
      val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
      val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
      if (rotated !== bmp) bmp.recycle()
      rotated
    } else {
      bmp
    }
  }.getOrNull()
}

fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? =
  runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream)
    }
  }.getOrNull()

fun loadThumbnailBitmap(filePath: String?, maxDim: Int = 220): Bitmap? {
  if (filePath.isNullOrBlank()) return null
  return runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(filePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
      sample *= 2
    }
    BitmapFactory.decodeFile(filePath, BitmapFactory.Options().apply { inSampleSize = sample })
  }.getOrNull()
}

/**
 * A small upright JPEG of a camera frame for the voice assistant to look at (Gemini Live
 * video input). Null when the frame can't be converted; the caller just skips that frame.
 */
fun imageProxyToSmallJpeg(proxy: ImageProxy, maxSide: Int = 640, quality: Int = 60): ByteArray? =
  runCatching {
    val src = proxy.toBitmap()
    val scale = maxSide.toFloat() / max(src.width, src.height)
    val m = Matrix().apply {
      if (scale < 1f) postScale(scale, scale)
      postRotate(proxy.imageInfo.rotationDegrees.toFloat())
    }
    val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    ByteArrayOutputStream().use { b ->
      out.compress(Bitmap.CompressFormat.JPEG, quality, b)
      if (out !== src) out.recycle()
      src.recycle()
      b.toByteArray()
    }
  }.getOrNull()
