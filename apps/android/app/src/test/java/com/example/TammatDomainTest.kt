package com.example

import com.example.domain.CaseEvent
import com.example.domain.CaseEventRecord
import com.example.domain.CaseMachine
import com.example.domain.CaseRole
import com.example.domain.CaseState
import com.example.domain.CaseTransitionError
import com.example.domain.EvidenceItem
import com.example.domain.EvidenceKind
import com.example.domain.TruthLevel
import com.example.domain.buildManifest
import com.example.domain.sha256Hex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TammatDomainTest {
  @Test
  fun caseMachine_replaysFullHappyPath() {
    val events =
      listOf(
        evt("1", CaseEvent.Submit, CaseRole.DRIVER),
        evt("2", CaseEvent.Assign, CaseRole.OPERATIONS),
        evt("3", CaseEvent.RequestInfo, CaseRole.ASSESSOR),
        evt("4", CaseEvent.ProvideInfo, CaseRole.DRIVER),
        evt("5", CaseEvent.SignDossier, CaseRole.ASSESSOR),
        evt("6", CaseEvent.Decide(approved = true), CaseRole.ADJUSTER),
        evt("7", CaseEvent.StartRepair, CaseRole.WORKSHOP),
        evt("8", CaseEvent.FinishRepair, CaseRole.WORKSHOP),
        evt("9", CaseEvent.ApproveRepair, CaseRole.DRIVER),
        evt("10", CaseEvent.Close, CaseRole.SYSTEM),
      )
    assertEquals(CaseState.CLOSED, CaseMachine.replay(events))
  }

  @Test
  fun caseMachine_rejectsUnauthorizedRole() {
    assertThrows(CaseTransitionError.UnauthorizedRole::class.java) {
      CaseMachine.next(CaseState.DRAFT, CaseEvent.Submit, CaseRole.WORKSHOP)
    }
  }

  @Test
  fun caseMachine_rejectsInvalidTransition() {
    assertThrows(CaseTransitionError.InvalidTransition::class.java) {
      CaseMachine.next(CaseState.ASSIGNED, CaseEvent.Withdraw, CaseRole.DRIVER)
    }
  }

  @Test
  fun evidenceManifest_isDeterministicAcrossInputOrder() {
    val a =
      EvidenceItem(
        id = "ev-a",
        kind = EvidenceKind.PHOTO,
        sha256 = sha256Hex("photo-a"),
        capturedAt = "2026-12-19T10:00:00Z",
        byteCount = 1024L,
        truthLevel = TruthLevel.REPORTED,
      )
    val b =
      EvidenceItem(
        id = "ev-b",
        kind = EvidenceKind.STATEMENT,
        sha256 = sha256Hex("stmt-b"),
        capturedAt = "2026-12-19T10:01:00Z",
        byteCount = 512L,
        truthLevel = TruthLevel.REPORTED,
      )
    val m1 = buildManifest("case-1", listOf(a, b))
    val m2 = buildManifest("case-1", listOf(b, a))
    assertEquals(m1.canonicalPayload, m2.canonicalPayload)
    assertEquals(m1.rootSha256, m2.rootSha256)
    assertEquals(64, m1.rootSha256.length)
  }

  @Test
  fun saudiPlate_mapsOfficialArabicLettersToLatin() {
    assertEquals("ABJ", com.example.domain.SaudiPlate.toLatinLetters("أ ب ج"))
    assertEquals("ABJ 1234", com.example.domain.SaudiPlate.formatLatinPlate("أ ب ح", "١٢٣٤"))
    assertEquals("DRS 908", com.example.domain.SaudiPlate.formatLatinPlate("د ر س", "908"))
    assertEquals(4, com.example.domain.caseProgressStep(CaseState.ASSIGNED))
    assertEquals(9, com.example.domain.caseProgressStep(CaseState.CLOSED))
  }

  private fun evt(id: String, event: CaseEvent, role: CaseRole) =
    CaseEventRecord(
      id = id,
      caseId = "case-1",
      event = event,
      role = role,
      timestamp = "2026-12-19T10:00:00Z",
      truthLevel = TruthLevel.REPORTED,
    )
}
