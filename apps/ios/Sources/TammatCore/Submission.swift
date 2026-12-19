import Foundation

/// What still stands between a draft and a submitted report.
public enum SubmissionBlocker: Equatable, Sendable {
    case shotsPending([ShotTarget])   // required shots neither captured nor skipped
    case noPhotos                     // a report needs at least one photo
    case notConfirmed                 // the driver has not confirmed the photos
}

public enum SubmissionError: Error, Equatable, Sendable {
    case blocked([SubmissionBlocker])
    /// A captured shot points at evidence that is not on the phone. Never submit around a gap.
    case missingEvidence(evidenceID: String)
}

/// A report after submit: evidence frozen, state moved, a reference the driver can quote.
public struct SubmittedCase: Equatable, Sendable {
    public let caseID: String
    public let state: CaseState
    public let manifest: EvidenceManifest
    public let skipped: [ShotTarget: SkipReason]
    public let submittedAt: Date

    /// Short code read out to Najm or the insurer, e.g. "TM-3F2A91C0". Derived from the manifest,
    /// so the same evidence always gives the same reference and any change gives a new one.
    public var reference: String { "TM-" + manifest.rootHash.prefix(8).uppercased() }
}

public enum Submission {
    /// Everything the driver must still do, in the order the screen shows it. Empty means ready.
    public static func blockers(session: CaptureSession, confirmed: Bool) -> [SubmissionBlocker] {
        var out: [SubmissionBlocker] = []
        let pending = session.plan.filter { $0.isRequired && session.states[$0] == .pending }
        if !pending.isEmpty { out.append(.shotsPending(pending)) }
        if session.capturedCount == 0 { out.append(.noPhotos) }
        if !confirmed { out.append(.notConfirmed) }
        return out
    }

    /// Freezes the evidence and moves the case from draft to submitted.
    /// - Parameter items: every evidence item saved on the phone for this case, retakes included.
    public static func submit(caseID: String, session: CaptureSession, items: [EvidenceItem],
                              confirmed: Bool, at date: Date = Date()) throws -> SubmittedCase {
        let blocking = blockers(session: session, confirmed: confirmed)
        guard blocking.isEmpty else { throw SubmissionError.blocked(blocking) }

        let known = Set(items.map(\.id))
        var skipped: [ShotTarget: SkipReason] = [:]
        for target in session.plan {
            switch session.states[target] {
            case .captured(let id, _)?:
                guard known.contains(id) else { throw SubmissionError.missingEvidence(evidenceID: id) }
            case .skipped(let reason)?:
                skipped[target] = reason
            default:
                break
            }
        }

        let state = try CaseMachine.next(from: .draft, on: .submit, by: .driver)
        return SubmittedCase(caseID: caseID, state: state,
                             manifest: EvidenceManifest(caseID: caseID, items: items),
                             skipped: skipped, submittedAt: date)
    }
}
