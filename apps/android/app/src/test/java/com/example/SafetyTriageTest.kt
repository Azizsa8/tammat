package com.example

import com.example.domain.SafetyTriage
import com.example.domain.TriageAction
import com.example.domain.TriageAnswer
import com.example.domain.TriageAnswers
import com.example.domain.TriageQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyTriageTest {
  @Test
  fun unsureCountsAsYes_forInjury_andStopsAsking() {
    val answers = TriageAnswers(injury = TriageAnswer.UNSURE)
    assertNull(SafetyTriage.nextQuestion(answers))
    val out = SafetyTriage.outcome(answers)
    assertTrue(out.isEmergency)
    assertEquals(listOf("911", "997"), out.services)
    assertEquals(
      listOf(TriageAction.CALL_EMERGENCY, TriageAction.STAY_AWAY_FROM_TRAFFIC),
      out.actions,
    )
  }

  @Test
  fun unsureCountsAsYes_forFire_andStopsAsking() {
    val answers = TriageAnswers(injury = TriageAnswer.NO, fire = TriageAnswer.UNSURE)
    assertNull(SafetyTriage.nextQuestion(answers))
    val out = SafetyTriage.outcome(answers)
    assertTrue(out.isEmergency)
    assertEquals(listOf("911", "998"), out.services)
    assertEquals(
      listOf(
        TriageAction.LEAVE_VEHICLE,
        TriageAction.CALL_EMERGENCY,
        TriageAction.STAY_AWAY_FROM_TRAFFIC,
      ),
      out.actions,
    )
  }

  @Test
  fun fireAndInjury_lists911Once_andIncludesBoth997And998() {
    val answers = TriageAnswers(injury = TriageAnswer.YES, fire = TriageAnswer.YES)
    assertNull(SafetyTriage.nextQuestion(answers))
    val out = SafetyTriage.outcome(answers)
    assertTrue(out.isEmergency)
    assertEquals(listOf("911", "998", "997"), out.services)
    assertEquals(1, out.services.count { it == "911" })
    assertEquals(1, out.actions.count { it == TriageAction.CALL_EMERGENCY })
    assertEquals(
      listOf(
        TriageAction.LEAVE_VEHICLE,
        TriageAction.CALL_EMERGENCY,
        TriageAction.STAY_AWAY_FROM_TRAFFIC,
      ),
      out.actions,
    )
  }

  @Test
  fun movableCarsInTraffic_clearLaneFirstThenStayAway() {
    val answers =
      TriageAnswers(
        injury = TriageAnswer.NO,
        fire = TriageAnswer.NO,
        inTraffic = TriageAnswer.YES,
        carsMovable = TriageAnswer.YES,
      )
    assertNull(SafetyTriage.nextQuestion(answers))
    val out = SafetyTriage.outcome(answers)
    assertFalse(out.isEmergency)
    assertEquals(
      listOf(
        TriageAction.HAZARD_LIGHTS,
        TriageAction.MOVE_TO_SHOULDER,
        TriageAction.STAY_AWAY_FROM_TRAFFIC,
      ),
      out.actions,
    )
    assertTrue(out.services.isEmpty())
  }

  @Test
  fun stuckCarsInTraffic_includesService993() {
    val answers =
      TriageAnswers(
        injury = TriageAnswer.NO,
        fire = TriageAnswer.NO,
        inTraffic = TriageAnswer.YES,
        carsMovable = TriageAnswer.NO,
      )
    assertNull(SafetyTriage.nextQuestion(answers))
    val out = SafetyTriage.outcome(answers)
    assertFalse(out.isEmergency)
    assertEquals(listOf("993"), out.services)
    assertEquals(
      listOf(
        TriageAction.HAZARD_LIGHTS,
        TriageAction.STAY_AWAY_FROM_TRAFFIC,
      ),
      out.actions,
    )
  }

  @Test
  fun nextQuestion_walksInOrderWhenSafe() {
    var a = TriageAnswers()
    assertEquals(TriageQuestion.INJURY, SafetyTriage.nextQuestion(a))
    a = a.withAnswer(TriageQuestion.INJURY, TriageAnswer.NO)
    assertEquals(TriageQuestion.FIRE, SafetyTriage.nextQuestion(a))
    a = a.withAnswer(TriageQuestion.FIRE, TriageAnswer.NO)
    assertEquals(TriageQuestion.IN_TRAFFIC, SafetyTriage.nextQuestion(a))
    a = a.withAnswer(TriageQuestion.IN_TRAFFIC, TriageAnswer.NO)
    assertEquals(TriageQuestion.CARS_MOVABLE, SafetyTriage.nextQuestion(a))
    a = a.withAnswer(TriageQuestion.CARS_MOVABLE, TriageAnswer.YES)
    assertNull(SafetyTriage.nextQuestion(a))
  }
}
