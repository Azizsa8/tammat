package com.example.domain

enum class SkipReason(val wireName: String) {
  UNSAFE("unsafe"),
  BLOCKED("blocked"),
  NOT_APPLICABLE("notApplicable"),
}

sealed interface ShotStatus {
  data object Pending : ShotStatus

  data class Captured(
    val evidenceId: String,
    val damage: Boolean = false,
  ) : ShotStatus

  data class Skipped(val reason: SkipReason) : ShotStatus
}

data class CaptureShotSpec(
  val id: String,
  val index: Int, // 1..13
  val optional: Boolean = false,
  val zoneX: Float, // normalized physical car diagram coords: -1 (left) .. +1 (right)
  val zoneY: Float, // normalized physical car diagram coords: -1 (front/top) .. +1 (rear/bottom)
)

data class CaptureSlot(
  val spec: CaptureShotSpec,
  val status: ShotStatus = ShotStatus.Pending,
  val localFilePath: String? = null,
)

data class CaptureSession(
  val caseId: String,
  val slots: List<CaptureSlot>,
  val currentIndex: Int = 0, // 0-based index into slots
  val archivedEvidenceIds: List<String> = emptyList(),
)

enum class LightQuality {
  GOOD_LIGHT,
  TOO_DARK,
  TOO_BRIGHT,
}

enum class SharpnessQuality {
  SHARP,
  BLURRY,
}

data class FrameQuality(
  val meanLuma: Double,
  val laplacianVariance: Double,
  val light: LightQuality,
  val sharpness: SharpnessQuality,
) {
  val canCapture: Boolean
    get() = light == LightQuality.GOOD_LIGHT && sharpness == SharpnessQuality.SHARP
}

object CapturePlan {
  val shots: List<CaptureShotSpec> =
    listOf(
      CaptureShotSpec("front", 1, optional = false, zoneX = 0.0f, zoneY = -0.92f),
      CaptureShotSpec("frontRightCorner", 2, optional = false, zoneX = 0.72f, zoneY = -0.78f),
      CaptureShotSpec("rightSide", 3, optional = false, zoneX = 0.90f, zoneY = 0.0f),
      CaptureShotSpec("rearRightCorner", 4, optional = false, zoneX = 0.72f, zoneY = 0.78f),
      CaptureShotSpec("rear", 5, optional = false, zoneX = 0.0f, zoneY = 0.92f),
      CaptureShotSpec("rearLeftCorner", 6, optional = false, zoneX = -0.72f, zoneY = 0.78f),
      CaptureShotSpec("leftSide", 7, optional = false, zoneX = -0.90f, zoneY = 0.0f),
      CaptureShotSpec("frontLeftCorner", 8, optional = false, zoneX = -0.72f, zoneY = -0.78f),
      CaptureShotSpec("roof", 9, optional = true, zoneX = 0.0f, zoneY = -0.05f),
      CaptureShotSpec("damageCloseUp", 10, optional = false, zoneX = 0.36f, zoneY = -0.38f),
      CaptureShotSpec("ownPlate", 11, optional = false, zoneX = 0.0f, zoneY = -0.58f),
      CaptureShotSpec("otherPlate", 12, optional = true, zoneX = -0.36f, zoneY = 0.42f),
      CaptureShotSpec("wholeScene", 13, optional = false, zoneX = 0.0f, zoneY = 0.56f),
    )

  fun newSession(caseId: String): CaptureSession =
    CaptureSession(
      caseId = caseId,
      slots = shots.map { CaptureSlot(spec = it, status = ShotStatus.Pending) },
      currentIndex = 0,
    )

  fun isComplete(session: CaptureSession): Boolean =
    session.slots
      .filter { !it.spec.optional }
      .all { it.status !is ShotStatus.Pending }

  fun capturedCount(session: CaptureSession): Int =
    session.slots.count { it.status is ShotStatus.Captured }

  fun damageCount(session: CaptureSession): Int =
    session.slots.count { it.status is ShotStatus.Captured && it.status.damage }

  fun remainingCount(session: CaptureSession): Int =
    session.slots.count { it.status is ShotStatus.Pending }

  fun nextPendingIndex(session: CaptureSession, afterIndex: Int): Int {
    val size = session.slots.size
    if (size == 0) return 0
    for (offset in 1..size) {
      val idx = (afterIndex + offset) % size
      if (session.slots[idx].status is ShotStatus.Pending) return idx
    }
    return afterIndex.coerceIn(0, size - 1)
  }

  fun capture(
    session: CaptureSession,
    slotId: String,
    evidenceId: String,
    damage: Boolean = false,
    localFilePath: String? = null,
  ): CaptureSession {
    val idx = session.slots.indexOfFirst { it.spec.id == slotId }
    if (idx < 0) return session
    val updated =
      session.slots.toMutableList().also { list ->
        list[idx] = list[idx].copy(
          status = ShotStatus.Captured(evidenceId = evidenceId, damage = damage),
          localFilePath = localFilePath,
        )
      }
    val draft = session.copy(slots = updated)
    return draft.copy(currentIndex = nextPendingIndex(draft, idx))
  }

  fun setDamageFlag(session: CaptureSession, slotId: String, damage: Boolean): CaptureSession {
    val updated =
      session.slots.map { slot ->
        if (slot.spec.id == slotId && slot.status is ShotStatus.Captured) {
          slot.copy(status = slot.status.copy(damage = damage))
        } else {
          slot
        }
      }
    return session.copy(slots = updated)
  }

  fun skip(session: CaptureSession, slotId: String, reason: SkipReason): CaptureSession {
    val idx = session.slots.indexOfFirst { it.spec.id == slotId }
    if (idx < 0) return session
    val updated =
      session.slots.toMutableList().also { list ->
        list[idx] = list[idx].copy(status = ShotStatus.Skipped(reason))
      }
    val draft = session.copy(slots = updated)
    return draft.copy(currentIndex = nextPendingIndex(draft, idx))
  }

  /**
   * Reopens a slot to Pending while preserving the prior captured evidenceId in archivedEvidenceIds.
   */
  fun retake(session: CaptureSession, slotId: String): CaptureSession {
    val idx = session.slots.indexOfFirst { it.spec.id == slotId }
    if (idx < 0) return session
    val oldStatus = session.slots[idx].status
    val newArchive =
      if (oldStatus is ShotStatus.Captured) session.archivedEvidenceIds + oldStatus.evidenceId
      else session.archivedEvidenceIds
    val updated =
      session.slots.toMutableList().also { list ->
        list[idx] = list[idx].copy(status = ShotStatus.Pending, localFilePath = null)
      }
    return session.copy(slots = updated, currentIndex = idx, archivedEvidenceIds = newArchive)
  }

  /**
   * Pure 64x64 greyscale quality gate:
   * - mean luma < 45 -> TOO_DARK
   * - mean luma > 225 -> TOO_BRIGHT
   * - 4-neighbour Laplacian variance < 60 -> BLURRY
   */
  fun evaluateQualitySample(luma64x64: IntArray, width: Int = 64, height: Int = 64): FrameQuality {
    val total = width * height
    if (luma64x64.size < total || width < 3 || height < 3) {
      return FrameQuality(0.0, 0.0, LightQuality.TOO_DARK, SharpnessQuality.BLURRY)
    }
    var sum = 0.0
    for (i in 0 until total) {
      sum += luma64x64[i].coerceIn(0, 255)
    }
    val mean = sum / total

    var lapSum = 0.0
    var lapSqSum = 0.0
    var count = 0
    for (y in 1 until height - 1) {
      val rowOffset = y * width
      for (x in 1 until width - 1) {
        val center = luma64x64[rowOffset + x]
        val lap =
          (luma64x64[rowOffset + x - 1] +
            luma64x64[rowOffset + x + 1] +
            luma64x64[rowOffset - width + x] +
            luma64x64[rowOffset + width + x] -
            4 * center).toDouble()
        lapSum += lap
        lapSqSum += lap * lap
        count += 1
      }
    }
    val lapMean = if (count > 0) lapSum / count else 0.0
    val lapVar = if (count > 0) (lapSqSum / count) - (lapMean * lapMean) else 0.0

    val light =
      when {
        mean < 45.0 -> LightQuality.TOO_DARK
        mean > 225.0 -> LightQuality.TOO_BRIGHT
        else -> LightQuality.GOOD_LIGHT
      }
    val sharpness = if (lapVar < 60.0) SharpnessQuality.BLURRY else SharpnessQuality.SHARP
    return FrameQuality(
      meanLuma = mean,
      laplacianVariance = lapVar,
      light = light,
      sharpness = sharpness,
    )
  }
}
