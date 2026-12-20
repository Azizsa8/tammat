package com.example.domain

enum class TriageQuestion(val wireName: String) {
  INJURY("injury"),
  FIRE("fire"),
  IN_TRAFFIC("inTraffic"),
  CARS_MOVABLE("carsMovable"),
}

enum class TriageAnswer(val wireName: String) {
  YES("yes"),
  NO("no"),
  UNSURE("unsure"),
}

enum class TriageAction(val wireName: String, val urgent: Boolean) {
  LEAVE_VEHICLE("leaveVehicle", urgent = true),
  CALL_EMERGENCY("callEmergency", urgent = true),
  HAZARD_LIGHTS("hazardLights", urgent = false),
  MOVE_TO_SHOULDER("moveToShoulder", urgent = false),
  STAY_AWAY_FROM_TRAFFIC("stayAwayFromTraffic", urgent = false),
}

data class TriageAnswers(
  val injury: TriageAnswer? = null,
  val fire: TriageAnswer? = null,
  val inTraffic: TriageAnswer? = null,
  val carsMovable: TriageAnswer? = null,
) {
  fun answerFor(question: TriageQuestion): TriageAnswer? =
    when (question) {
      TriageQuestion.INJURY -> injury
      TriageQuestion.FIRE -> fire
      TriageQuestion.IN_TRAFFIC -> inTraffic
      TriageQuestion.CARS_MOVABLE -> carsMovable
    }

  fun withAnswer(question: TriageQuestion, answer: TriageAnswer): TriageAnswers =
    when (question) {
      TriageQuestion.INJURY -> copy(injury = answer)
      TriageQuestion.FIRE -> copy(fire = answer)
      TriageQuestion.IN_TRAFFIC -> copy(inTraffic = answer)
      TriageQuestion.CARS_MOVABLE -> copy(carsMovable = answer)
    }

  fun canonicalPayload(): String =
    "tammat-triage-v1|" +
      "injury=${injury?.wireName ?: "none"}|" +
      "fire=${fire?.wireName ?: "none"}|" +
      "inTraffic=${inTraffic?.wireName ?: "none"}|" +
      "carsMovable=${carsMovable?.wireName ?: "none"}"
}

data class TriageOutcome(
  val isEmergency: Boolean,
  val actions: List<TriageAction>,
  val services: List<String>,
)

object SafetyTriage {
  val orderedQuestions: List<TriageQuestion> =
    listOf(
      TriageQuestion.INJURY,
      TriageQuestion.FIRE,
      TriageQuestion.IN_TRAFFIC,
      TriageQuestion.CARS_MOVABLE,
    )

  fun isRisky(answer: TriageAnswer?): Boolean =
    answer == TriageAnswer.YES || answer == TriageAnswer.UNSURE

  fun nextQuestion(answers: TriageAnswers): TriageQuestion? {
    // Stop asking immediately if injury or fire is risky (YES or UNSURE)
    if (isRisky(answers.injury) || isRisky(answers.fire)) {
      return null
    }
    return orderedQuestions.firstOrNull { answers.answerFor(it) == null }
  }

  fun outcome(answers: TriageAnswers): TriageOutcome {
    val injuryRisky = isRisky(answers.injury)
    val fireRisky = isRisky(answers.fire)

    val actions = mutableListOf<TriageAction>()
    val services = mutableListOf<String>()

    fun addAction(action: TriageAction) {
      if (action !in actions) actions.add(action)
    }

    fun addService(code: String) {
      if (code !in services) services.add(code)
    }

    if (fireRisky || injuryRisky) {
      if (fireRisky) {
        addAction(TriageAction.LEAVE_VEHICLE)
        addAction(TriageAction.CALL_EMERGENCY)
        addService("911")
        addService("998")
      }
      if (injuryRisky) {
        addAction(TriageAction.CALL_EMERGENCY)
        addService("911")
        addService("997")
      }
      addAction(TriageAction.STAY_AWAY_FROM_TRAFFIC)
      return TriageOutcome(
        isEmergency = true,
        actions = actions,
        services = services,
      )
    }

    addAction(TriageAction.HAZARD_LIGHTS)
    if (answers.inTraffic == TriageAnswer.YES) {
      if (answers.carsMovable == TriageAnswer.YES) {
        // Clear the lane first, then get people out of harm's way
        addAction(TriageAction.MOVE_TO_SHOULDER)
        addAction(TriageAction.STAY_AWAY_FROM_TRAFFIC)
      } else {
        addAction(TriageAction.STAY_AWAY_FROM_TRAFFIC)
        addService("993")
      }
    }

    return TriageOutcome(
      isEmergency = false,
      actions = actions,
      services = services,
    )
  }
}
