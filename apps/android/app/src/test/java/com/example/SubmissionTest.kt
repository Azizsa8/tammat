package com.example

import com.example.domain.AccidentDetails
import com.example.domain.CapturePlan
import com.example.domain.CaseState
import com.example.domain.EvidenceItem
import com.example.domain.EvidenceKind
import com.example.domain.SkipReason
import com.example.domain.Submission
import com.example.domain.SubmissionBlocker
import com.example.domain.SubmissionException
import com.example.domain.WhenWhereDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmissionTest {
  private fun readySession(): com.example.domain.CaptureSession {
    var s = CapturePlan.newSession("case-sub-1")
    s.slots.forEachIndexed { idx, slot ->
      s =
        if (slot.spec.optional) {
          CapturePlan.skip(s, slot.spec.id, SkipReason.NOT_APPLICABLE)
        } else {
          CapturePlan.capture(s, slot.spec.id, "ev-$idx")
        }
    }
    return s
  }

  private fun evidenceFor(session: com.example.domain.CaptureSession): List<EvidenceItem> =
    session.slots.mapNotNull { slot ->
      val captured = slot.status as? com.example.domain.ShotStatus.Captured ?: return@mapNotNull null
      EvidenceItem(
        id = captured.evidenceId,
        kind = EvidenceKind.PHOTO,
        sha256 = "abc123${captured.evidenceId}",
        capturedAt = "2026-12-19T10:00:00Z",
        byteCount = 2048L,
      )
    }

  private fun readyDetails() =
    AccidentDetails(
      caseId = "case-sub-1",
      whenWhere = WhenWhereDetails(dateTime = "2026-12-19 10:00", address = "King Fahd Rd"),
    )

  @Test
  fun blockers_returnedInExactOrder() {
    val session = CapturePlan.newSession("case-sub-1")
    val details = AccidentDetails(caseId = "case-sub-1")
    val result = Submission.blockers(session, details, confirmed = false)
    assertEquals(4, result.size)
    assertTrue(result[0] is SubmissionBlocker.ShotsPending)
    assertTrue(result[1] is SubmissionBlocker.NoPhotos)
    assertTrue(result[2] is SubmissionBlocker.MissingRequiredDetails)
    assertTrue(result[3] is SubmissionBlocker.NotConfirmed)
  }

  @Test
  fun sameEvidence_sameReference_addingPhotoChangesIt() {
    val session = readySession()
    val details = readyDetails()
    val items = evidenceFor(session)

    val r1 = Submission.submit("case-sub-1", CaseState.DRAFT, session, details, items, confirmed = true)
    val r2 = Submission.submit("case-sub-1", CaseState.DRAFT, session, details, items.reversed(), confirmed = true)
    assertEquals(r1.reference, r2.reference)
    assertTrue(r1.reference.startsWith("TM-"))
    assertEquals(11, r1.reference.length)
    assertEquals(CaseState.SUBMITTED, r1.nextState)

    val extra =
      items +
        EvidenceItem(
          id = "ev-extra",
          kind = EvidenceKind.PHOTO,
          sha256 = "ff99887766",
          capturedAt = "2026-12-19T10:05:00Z",
          byteCount = 1024L,
        )
    val r3 = Submission.submit("case-sub-1", CaseState.DRAFT, session, details, extra, confirmed = true)
    assertNotEquals(r1.reference, r3.reference)
  }

  @Test(expected = SubmissionException.MissingEvidence::class)
  fun submit_refusesMissingEvidence() {
    val session = readySession()
    val items = evidenceFor(session).drop(1)
    Submission.submit("case-sub-1", CaseState.DRAFT, session, readyDetails(), items, confirmed = true)
  }

  @Test(expected = SubmissionException.Blocked::class)
  fun submit_refusesWhileBlocked() {
    val session = readySession()
    Submission.submit("case-sub-1", CaseState.DRAFT, session, readyDetails(), evidenceFor(session), confirmed = false)
  }

  @Test
  fun formatFingerprintGroups_formatsFourGroupsOfFour() {
    assertEquals("53BD 0F31 A92C 441E", Submission.formatFingerprintGroups("53bd0f31a92c441e9999"))
  }
}
