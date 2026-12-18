import Foundation

/// Who is acting on a case. Each role sees its own app or portal.
public enum Role: String, Codable, Sendable, CaseIterable {
    case driver, secondDriver, assessor, adjuster, workshop, tow, operations, system
}

/// How far a fact can be trusted. AI output is only ever `.suggested`.
public enum TruthLevel: Int, Codable, Sendable, Comparable, CaseIterable {
    case reported = 0   // said by a participant
    case suggested      // produced by a model; never shown as fact
    case verified       // checked against a registry (Yaqeen, Elm)
    case reviewed       // confirmed by a licensed human
    case official       // issued by Najm or the insurer

    public static func < (lhs: Self, rhs: Self) -> Bool { lhs.rawValue < rhs.rawValue }
}

/// The states a case moves through, from first report to handover.
public enum CaseState: String, Codable, Sendable, CaseIterable {
    case draft            // driver is reporting; nothing sent
    case submitted        // evidence locked and sent
    case assigned         // an assessor owns it
    case infoRequested    // assessor needs something from a driver
    case reviewed         // assessor signed the dossier
    case decided          // insurer issued a claim decision
    case inRepair         // workshop working on the car
    case awaitingApproval // driver must approve the repair
    case handedOver       // car returned to the driver
    case closed
    case withdrawn        // driver cancelled before review

    public var isTerminal: Bool { self == .closed || self == .withdrawn }
}

/// Everything that can happen to a case. The case state is derived from these, never set directly.
public enum CaseEvent: Codable, Sendable, Equatable {
    case submit
    case assign(assessorID: String)
    case requestInfo(note: String)
    case provideInfo
    case signDossier
    case decide(approved: Bool)
    case startRepair
    case finishRepair
    case approveRepair
    case rejectRepair(reason: String)
    case close
    case withdraw
}

public struct TransitionError: Error, Equatable, Sendable {
    public let from: CaseState
    public let event: CaseEvent
    public let role: Role
    public let reason: Reason

    public enum Reason: Equatable, Sendable {
        case notAllowedInState
        case roleNotPermitted
    }
}

public enum CaseMachine {
    /// The only way a case changes state. Throws instead of guessing.
    public static func next(from state: CaseState, on event: CaseEvent, by role: Role) throws -> CaseState {
        guard let (target, allowed) = rule(state, event) else {
            throw TransitionError(from: state, event: event, role: role, reason: .notAllowedInState)
        }
        guard allowed.contains(role) || role == .system else {
            throw TransitionError(from: state, event: event, role: role, reason: .roleNotPermitted)
        }
        return target
    }

    /// Replays an event log from the start. Used to rebuild state and to audit it.
    public static func replay(_ log: [(CaseEvent, Role)]) throws -> CaseState {
        try log.reduce(CaseState.draft) { try next(from: $0, on: $1.0, by: $1.1) }
    }

    private static let drivers: Set<Role> = [.driver, .secondDriver]

    private static func rule(_ s: CaseState, _ e: CaseEvent) -> (CaseState, Set<Role>)? {
        switch (s, e) {
        case (.draft, .submit):                    return (.submitted, drivers)
        case (.draft, .withdraw),
             (.submitted, .withdraw):              return (.withdrawn, drivers)
        case (.submitted, .assign):                return (.assigned, [.operations])
        case (.assigned, .requestInfo):            return (.infoRequested, [.assessor])
        case (.infoRequested, .provideInfo):       return (.assigned, drivers)
        case (.assigned, .signDossier):            return (.reviewed, [.assessor])
        case (.reviewed, .decide(let approved)):   return (approved ? .decided : .closed, [.adjuster])
        case (.decided, .startRepair):             return (.inRepair, [.workshop])
        case (.inRepair, .finishRepair):           return (.awaitingApproval, [.workshop])
        case (.awaitingApproval, .approveRepair):  return (.handedOver, [.driver])
        case (.awaitingApproval, .rejectRepair):   return (.inRepair, [.driver])
        case (.handedOver, .close):                return (.closed, [.operations, .adjuster])
        default:                                   return nil
        }
    }
}
