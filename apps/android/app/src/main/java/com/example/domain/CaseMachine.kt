package com.example.domain

enum class CaseRole(val wireName: String) {
  DRIVER("driver"),
  ASSESSOR("assessor"),
  ADJUSTER("adjuster"),
  WORKSHOP("workshop"),
  OPERATIONS("operations"),
  SYSTEM("system"),
}

enum class CaseState(val wireName: String) {
  DRAFT("draft"),
  SUBMITTED("submitted"),
  ASSIGNED("assigned"),
  INFO_REQUESTED("infoRequested"),
  REVIEWED("reviewed"),
  DECIDED("decided"),
  IN_REPAIR("inRepair"),
  AWAITING_APPROVAL("awaitingApproval"),
  HANDED_OVER("handedOver"),
  CLOSED("closed"),
  WITHDRAWN("withdrawn"),
}

sealed class CaseEvent(val eventName: String, val allowedRoles: Set<CaseRole>) {
  data object Submit : CaseEvent("submit", setOf(CaseRole.DRIVER))

  data object Assign : CaseEvent("assign", setOf(CaseRole.OPERATIONS, CaseRole.SYSTEM))

  data object RequestInfo : CaseEvent("requestInfo", setOf(CaseRole.ASSESSOR, CaseRole.ADJUSTER))

  data object ProvideInfo : CaseEvent("provideInfo", setOf(CaseRole.DRIVER))

  data object SignDossier : CaseEvent("signDossier", setOf(CaseRole.ASSESSOR))

  data class Decide(val approved: Boolean) :
    CaseEvent("decide", setOf(CaseRole.ADJUSTER, CaseRole.SYSTEM))

  data object StartRepair : CaseEvent("startRepair", setOf(CaseRole.WORKSHOP))

  data object FinishRepair : CaseEvent("finishRepair", setOf(CaseRole.WORKSHOP))

  data object ApproveRepair : CaseEvent("approveRepair", setOf(CaseRole.DRIVER, CaseRole.ADJUSTER))

  data object RejectRepair : CaseEvent("rejectRepair", setOf(CaseRole.DRIVER, CaseRole.ADJUSTER))

  data object Close : CaseEvent("close", setOf(CaseRole.ADJUSTER, CaseRole.OPERATIONS, CaseRole.SYSTEM))

  data object Withdraw : CaseEvent("withdraw", setOf(CaseRole.DRIVER))
}

data class CaseEventRecord(
  val id: String,
  val caseId: String,
  val event: CaseEvent,
  val role: CaseRole,
  val timestamp: String,
  val truthLevel: TruthLevel,
  val noteKey: String = "",
)

sealed class CaseTransitionError(message: String) : RuntimeException(message) {
  class UnauthorizedRole(val event: CaseEvent, val role: CaseRole) :
    CaseTransitionError("Role ${role.wireName} is not permitted to send ${event.eventName}")

  class InvalidTransition(val state: CaseState, val event: CaseEvent) :
    CaseTransitionError("Event ${event.eventName} is not allowed from state ${state.wireName}")
}

object CaseMachine {
  fun next(state: CaseState, event: CaseEvent, role: CaseRole): CaseState {
    if (role !in event.allowedRoles) {
      throw CaseTransitionError.UnauthorizedRole(event, role)
    }

    return when (event) {
      CaseEvent.Submit ->
        if (state == CaseState.DRAFT) CaseState.SUBMITTED
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.Assign ->
        if (state == CaseState.SUBMITTED) CaseState.ASSIGNED
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.RequestInfo ->
        if (state == CaseState.ASSIGNED) CaseState.INFO_REQUESTED
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.ProvideInfo ->
        if (state == CaseState.INFO_REQUESTED) CaseState.ASSIGNED
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.SignDossier ->
        if (state == CaseState.ASSIGNED) CaseState.REVIEWED
        else throw CaseTransitionError.InvalidTransition(state, event)

      is CaseEvent.Decide ->
        if (state == CaseState.REVIEWED) {
          if (event.approved) CaseState.DECIDED else CaseState.INFO_REQUESTED
        } else {
          throw CaseTransitionError.InvalidTransition(state, event)
        }

      CaseEvent.StartRepair ->
        if (state == CaseState.DECIDED) CaseState.IN_REPAIR
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.FinishRepair ->
        if (state == CaseState.IN_REPAIR) CaseState.AWAITING_APPROVAL
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.ApproveRepair ->
        if (state == CaseState.AWAITING_APPROVAL) CaseState.HANDED_OVER
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.RejectRepair ->
        if (state == CaseState.AWAITING_APPROVAL) CaseState.IN_REPAIR
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.Close ->
        if (state == CaseState.HANDED_OVER) CaseState.CLOSED
        else throw CaseTransitionError.InvalidTransition(state, event)

      CaseEvent.Withdraw ->
        if (state == CaseState.DRAFT || state == CaseState.SUBMITTED) CaseState.WITHDRAWN
        else throw CaseTransitionError.InvalidTransition(state, event)
    }
  }

  fun replay(events: List<CaseEventRecord>, initialState: CaseState = CaseState.DRAFT): CaseState {
    var current = initialState
    for (record in events) {
      current = next(current, record.event, record.role)
    }
    return current
  }

  fun eventFromWire(eventName: String, approved: Boolean? = null): CaseEvent =
    when (eventName) {
      "submit" -> CaseEvent.Submit
      "assign" -> CaseEvent.Assign
      "requestInfo" -> CaseEvent.RequestInfo
      "provideInfo" -> CaseEvent.ProvideInfo
      "signDossier" -> CaseEvent.SignDossier
      "decide" -> CaseEvent.Decide(approved ?: true)
      "startRepair" -> CaseEvent.StartRepair
      "finishRepair" -> CaseEvent.FinishRepair
      "approveRepair" -> CaseEvent.ApproveRepair
      "rejectRepair" -> CaseEvent.RejectRepair
      "close" -> CaseEvent.Close
      "withdraw" -> CaseEvent.Withdraw
      else -> throw IllegalArgumentException("Unknown case event: $eventName")
    }

  fun roleFromWire(roleName: String): CaseRole =
    CaseRole.entries.firstOrNull { it.wireName == roleName }
      ?: throw IllegalArgumentException("Unknown role: $roleName")
}
