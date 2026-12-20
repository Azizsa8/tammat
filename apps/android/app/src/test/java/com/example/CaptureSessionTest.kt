package com.example

import com.example.domain.CapturePlan
import com.example.domain.LightQuality
import com.example.domain.SharpnessQuality
import com.example.domain.ShotStatus
import com.example.domain.SkipReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureSessionTest {
  @Test
  fun planOrder_containsExact13ShotsWithOptionalRoofAndOtherPlate() {
    assertEquals(13, CapturePlan.shots.size)
    val ids = CapturePlan.shots.map { it.id }
    assertEquals(
      listOf(
        "front",
        "frontRightCorner",
        "rightSide",
        "rearRightCorner",
        "rear",
        "rearLeftCorner",
        "leftSide",
        "frontLeftCorner",
        "roof",
        "damageCloseUp",
        "ownPlate",
        "otherPlate",
        "wholeScene",
      ),
      ids,
    )
    assertTrue(CapturePlan.shots.first { it.id == "roof" }.optional)
    assertTrue(CapturePlan.shots.first { it.id == "otherPlate" }.optional)
    assertFalse(CapturePlan.shots.first { it.id == "front" }.optional)
  }

  @Test
  fun completeness_ignoresOptionalShots() {
    var session = CapturePlan.newSession("case-1")
    for (spec in CapturePlan.shots) {
      if (!spec.optional) {
        session = CapturePlan.capture(session, spec.id, "ev-${spec.id}")
      }
    }
    assertTrue(CapturePlan.isComplete(session))
    assertEquals(11, CapturePlan.capturedCount(session))
    assertEquals(2, CapturePlan.remainingCount(session))
  }

  @Test
  fun skipReasons_countRequiredSlotAsDone() {
    var session = CapturePlan.newSession("case-2")
    session = CapturePlan.skip(session, "front", SkipReason.UNSAFE)
    session = CapturePlan.skip(session, "rear", SkipReason.BLOCKED)
    session = CapturePlan.skip(session, "roof", SkipReason.NOT_APPLICABLE)

    val front = session.slots.first { it.spec.id == "front" }.status
    assertEquals(ShotStatus.Skipped(SkipReason.UNSAFE), front)
    val rear = session.slots.first { it.spec.id == "rear" }.status
    assertEquals(ShotStatus.Skipped(SkipReason.BLOCKED), rear)
    assertFalse(CapturePlan.isComplete(session))
  }

  @Test
  fun retake_reopensSlotAndArchivesPreviousEvidenceId() {
    var session = CapturePlan.newSession("case-3")
    session = CapturePlan.capture(session, "front", "ev-old-01", damage = true)
    session = CapturePlan.retake(session, "front")
    assertEquals(ShotStatus.Pending, session.slots.first { it.spec.id == "front" }.status)
    assertEquals(listOf("ev-old-01"), session.archivedEvidenceIds)
    assertEquals(0, session.currentIndex)
  }

  @Test
  fun qualityGate_rejectsBlackAndBrightAndBlurryFrames_acceptsSharpWellLit() {
    val black = IntArray(64 * 64) { 10 }
    val qBlack = CapturePlan.evaluateQualitySample(black)
    assertEquals(LightQuality.TOO_DARK, qBlack.light)
    assertEquals(SharpnessQuality.BLURRY, qBlack.sharpness)
    assertFalse(qBlack.canCapture)

    val bright = IntArray(64 * 64) { 245 }
    val qBright = CapturePlan.evaluateQualitySample(bright)
    assertEquals(LightQuality.TOO_BRIGHT, qBright.light)
    assertFalse(qBright.canCapture)

    val flatMid = IntArray(64 * 64) { 128 }
    val qFlat = CapturePlan.evaluateQualitySample(flatMid)
    assertEquals(LightQuality.GOOD_LIGHT, qFlat.light)
    assertEquals(SharpnessQuality.BLURRY, qFlat.sharpness)
    assertFalse(qFlat.canCapture)

    val sharpChecker = IntArray(64 * 64) { i ->
      val x = i % 64
      val y = i / 64
      if ((x / 4 + y / 4) % 2 == 0) 90 else 170
    }
    val qSharp = CapturePlan.evaluateQualitySample(sharpChecker)
    assertEquals(LightQuality.GOOD_LIGHT, qSharp.light)
    assertEquals(SharpnessQuality.SHARP, qSharp.sharpness)
    assertTrue(qSharp.canCapture)
  }
}
