import Foundation

/// Safety comes before evidence. These questions run before sign-in and before the camera opens.
/// "Not sure" is treated as "yes" for anything that could hurt someone.
public enum TriageQuestion: String, CaseIterable, Codable, Sendable {
    case injury        // Is anyone hurt, even slightly?
    case fire          // Smoke, fire, or leaking fuel?
    case inTraffic     // Are you or the cars standing in moving traffic?
    case carsMovable   // Can the cars be driven?
}

public enum TriageAnswer: String, Codable, Sendable { case yes, no, unsure }

/// Who to call. Numbers are Saudi public services.
public enum EmergencyService: String, Codable, Sendable, CaseIterable {
    case unified = "911"        // Unified emergency (Riyadh, Makkah, Eastern Province)
    case ambulance = "997"      // Saudi Red Crescent
    case civilDefense = "998"   // Fire and rescue
    case traffic = "993"        // Traffic police
}

public enum SafetyAction: String, Codable, Sendable, Equatable {
    case callEmergency       // ring 911 now
    case leaveVehicle        // get everyone away from the car
    case hazardLights        // switch on hazard lights, place triangle
    case moveToShoulder      // drive both cars off the road before photos
    case stayAwayFromTraffic // stand behind a barrier, not between cars
}

public struct TriageOutcome: Equatable, Sendable {
    /// True when the driver must deal with an emergency before anything else.
    public let isEmergency: Bool
    /// Ordered: the first action is the most urgent.
    public let actions: [SafetyAction]
    /// Who to call, most relevant first. Empty when no call is needed.
    public let services: [EmergencyService]
    /// Capture is allowed once the driver confirms they are safe. It is never forced.
    public let captureAllowedAfterConfirm: Bool
}

public enum SafetyTriage {
    /// Questions in the order they are asked. Later questions are skipped once an emergency is clear.
    public static let order: [TriageQuestion] = [.injury, .fire, .inTraffic, .carsMovable]

    /// The next question to ask, or nil when triage is complete.
    public static func nextQuestion(after answers: [TriageQuestion: TriageAnswer]) -> TriageQuestion? {
        if isRisky(answers[.injury]) || isRisky(answers[.fire]) { return nil }
        return order.first { answers[$0] == nil }
    }

    public static func outcome(_ answers: [TriageQuestion: TriageAnswer]) -> TriageOutcome {
        let injury = isRisky(answers[.injury])
        let fire = isRisky(answers[.fire])
        let traffic = isRisky(answers[.inTraffic])
        let movable = answers[.carsMovable] == .yes

        var actions: [SafetyAction] = []
        var services: [EmergencyService] = []

        if fire { actions += [.leaveVehicle, .callEmergency]; services += [.unified, .civilDefense] }
        if injury {
            if !actions.contains(.callEmergency) { actions.append(.callEmergency) }
            if !services.contains(.unified) { services.append(.unified) }
            services.append(.ambulance)
        }
        if injury || fire {
            return TriageOutcome(isEmergency: true, actions: actions + [.stayAwayFromTraffic],
                                 services: services, captureAllowedAfterConfirm: true)
        }

        actions.append(.hazardLights)
        // Clear the lane first, then get people out of harm's way.
        if traffic && movable { actions.append(.moveToShoulder) }
        if traffic { actions.append(.stayAwayFromTraffic) }
        if traffic && !movable { services.append(.traffic) }
        return TriageOutcome(isEmergency: false, actions: actions, services: services, captureAllowedAfterConfirm: true)
    }

    /// "Not sure" counts as risk. A missing answer does not.
    static func isRisky(_ a: TriageAnswer?) -> Bool { a == .yes || a == .unsure }
}
