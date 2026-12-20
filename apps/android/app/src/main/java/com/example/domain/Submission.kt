package com.example.domain

sealed interface SubmissionBlocker {
  data class ShotsPending(val shotIds: List<String>) : SubmissionBlocker
  data object NoPhotos : SubmissionBlocker
  data class MissingRequiredDetails(val fields: List<String>) : SubmissionBlocker
  data object NotConfirmed : SubmissionBlocker
}

sealed class SubmissionException(message: String) : RuntimeException(message) {
  class Blocked(val blockers: List<SubmissionBlocker>) :
    SubmissionException("Cannot submit while blockers remain: ${blockers.size}")

  class MissingEvidence(val missingIds: List<String>) :
    SubmissionException("Missing evidence items in local store: ${missingIds.joinToString()}")
}

data class SubmissionResult(
  val caseId: String,
  val manifest: EvidenceManifest,
  val reference: String,
  val nextState: CaseState,
)

object Submission {
  fun blockers(
    session: CaptureSession,
    details: AccidentDetails,
    confirmed: Boolean,
  ): List<SubmissionBlocker> =
    buildList {
      val pendingRequired =
        session.slots
          .filter { !it.spec.optional && it.status is ShotStatus.Pending }
          .map { it.spec.id }
      if (pendingRequired.isNotEmpty()) {
        add(SubmissionBlocker.ShotsPending(pendingRequired))
      }

      val capturedCount = session.slots.count { it.status is ShotStatus.Captured }
      if (capturedCount == 0) {
        add(SubmissionBlocker.NoPhotos)
      }

      val missingDetails =
        buildList {
          if (details.whenWhere.dateTime.isBlank()) add("dateTime")
          if (details.whenWhere.address.isBlank()) add("address")
        }
      if (missingDetails.isNotEmpty()) {
        add(SubmissionBlocker.MissingRequiredDetails(missingDetails))
      }

      if (!confirmed) {
        add(SubmissionBlocker.NotConfirmed)
      }
    }

  fun referenceFromRootHash(rootSha256: String): String =
    "TM-" + rootSha256.take(8).uppercase()

  fun formatFingerprintGroups(rootSha256: String): String =
    rootSha256
      .take(16)
      .uppercase()
      .chunked(4)
      .joinToString(" ")

  fun submit(
    caseId: String,
    currentState: CaseState,
    session: CaptureSession,
    details: AccidentDetails,
    evidenceItems: List<EvidenceItem>,
    confirmed: Boolean,
  ): SubmissionResult {
    val activeBlockers = blockers(session, details, confirmed)
    if (activeBlockers.isNotEmpty()) {
      throw SubmissionException.Blocked(activeBlockers)
    }

    val knownIds = evidenceItems.map { it.id }.toSet()
    val missingIds =
      session.slots
        .mapNotNull { (it.status as? ShotStatus.Captured)?.evidenceId }
        .filter { it !in knownIds }
    if (missingIds.isNotEmpty()) {
      throw SubmissionException.MissingEvidence(missingIds)
    }

    val manifest = buildManifest(caseId, evidenceItems)
    val nextState =
      if (currentState == CaseState.DRAFT) {
        CaseMachine.next(currentState, CaseEvent.Submit, CaseRole.DRIVER)
      } else {
        currentState
      }
    return SubmissionResult(
      caseId = caseId,
      manifest = manifest,
      reference = referenceFromRootHash(manifest.rootSha256),
      nextState = nextState,
    )
  }
}
