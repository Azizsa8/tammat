import Foundation

/// One shot the driver is asked to take.
public enum ShotTarget: String, CaseIterable, Codable, Sendable {
    // Vehicle angles, walked clockwise from the front.
    case front, frontRight, right, rearRight, rear, rearLeft, left, frontLeft, roof
    // Close-ups and documents.
    case damageCloseUp, plate, otherPlate, scene

    public var isRequired: Bool {
        switch self {
        case .roof, .otherPlate: false
        default: true
        }
    }
}

public enum ShotState: Equatable, Codable, Sendable {
    case pending
    case captured(evidenceID: String, damage: Bool)
    case skipped(reason: SkipReason)
}

public enum SkipReason: String, Codable, Sendable, CaseIterable {
    case unsafe          // standing there would be dangerous
    case blocked         // wall, barrier or another car in the way
    case notApplicable   // e.g. no second car
}

/// The guided capture plan and its progress. Pure state: the camera feeds it, the UI reads it.
public struct CaptureSession: Equatable, Codable, Sendable {
    public private(set) var plan: [ShotTarget]
    public private(set) var states: [ShotTarget: ShotState]

    public init(plan: [ShotTarget] = ShotTarget.allCases) {
        self.plan = plan
        self.states = Dictionary(uniqueKeysWithValues: plan.map { ($0, .pending) })
    }

    /// First shot still to take, in plan order.
    public var next: ShotTarget? { plan.first { states[$0] == .pending } }

    public var capturedCount: Int { plan.filter { if case .captured? = states[$0] { true } else { false } }.count }

    /// Done when every required shot is captured or skipped with a reason.
    public var isComplete: Bool {
        plan.allSatisfy { t in
            guard t.isRequired else { return true }
            return states[t] != .pending
        }
    }

    public mutating func record(_ target: ShotTarget, evidenceID: String, damage: Bool = false) {
        guard states[target] != nil else { return }
        states[target] = .captured(evidenceID: evidenceID, damage: damage)
    }

    /// Skipping always needs a reason, which reviewers see. Optional shots skip as not applicable.
    public mutating func skip(_ target: ShotTarget, reason: SkipReason) {
        guard states[target] != nil else { return }
        states[target] = .skipped(reason: reason)
    }

    /// Lets the driver retake a shot; the earlier evidence stays in the log, only the slot reopens.
    public mutating func reopen(_ target: ShotTarget) {
        guard states[target] != nil else { return }
        states[target] = .pending
    }
}
