package com.example

import com.example.domain.CaseLifecycle
import com.example.domain.CaseMachine
import com.example.domain.CaseState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaseLifecycleTest {
  @Test
  fun jumpToStateSequencesAlwaysReplayToExactTargetState() {
    for (target in CaseState.entries) {
      val events = CaseLifecycle.buildEventsForState("case-test-01", target)
      val replayed = CaseMachine.replay(events)
      assertEquals("Replay mismatch for target=$target", target, replayed)
    }
  }

  @Test
  fun needsDriverActionMatchesOnlyWaitingStates() {
    assertTrue(CaseLifecycle.needsDriverAction(CaseState.INFO_REQUESTED))
    assertTrue(CaseLifecycle.needsDriverAction(CaseState.AWAITING_APPROVAL))
    assertFalse(CaseLifecycle.needsDriverAction(CaseState.SUBMITTED))
    assertFalse(CaseLifecycle.needsDriverAction(CaseState.ASSIGNED))
    assertFalse(CaseLifecycle.needsDriverAction(CaseState.DECIDED))
    assertFalse(CaseLifecycle.needsDriverAction(CaseState.IN_REPAIR))
    assertFalse(CaseLifecycle.needsDriverAction(CaseState.CLOSED))
  }

  @Test
  fun defaultRequestedShotsAreLeftWheelAndVinPlate() {
    val ids = CaseLifecycle.defaultRequestedShots.map { it.id }
    assertEquals(listOf("leftWheel", "vinPlate"), ids)
  }

  @Test
  fun approvedWorkshopsIncludeBothAgencyAndIndependent() {
    assertTrue(CaseLifecycle.approvedWorkshops.any { it.isAgency })
    assertTrue(CaseLifecycle.approvedWorkshops.any { !it.isAgency })
  }
}
