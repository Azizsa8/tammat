import Foundation
import Testing
@testable import TammatCore

@Suite("Safety triage")
struct SafetyTriageTests {
    @Test func injuryStopsQuestionsAndCallsEmergency() {
        let a: [TriageQuestion: TriageAnswer] = [.injury: .yes]
        #expect(SafetyTriage.nextQuestion(after: a) == nil)
        let o = SafetyTriage.outcome(a)
        #expect(o.isEmergency)
        #expect(o.actions.first == .callEmergency)
        #expect(o.services == [.unified, .ambulance])
    }

    @Test func unsureCountsAsYes() {
        let o = SafetyTriage.outcome([.injury: .unsure])
        #expect(o.isEmergency)
        #expect(SafetyTriage.nextQuestion(after: [.injury: .no, .fire: .unsure]) == nil)
    }

    @Test func fireMeansLeaveTheCarFirst() {
        let o = SafetyTriage.outcome([.injury: .no, .fire: .yes])
        #expect(o.actions.first == .leaveVehicle)
        #expect(o.services.contains(.civilDefense))
    }

    @Test func fireAndInjuryCallOnceButListBothServices() {
        let o = SafetyTriage.outcome([.injury: .yes, .fire: .yes])
        #expect(o.actions.filter { $0 == .callEmergency }.count == 1)
        #expect(Set(o.services) == [.unified, .civilDefense, .ambulance])
    }

    @Test func questionsAskedInOrder() {
        #expect(SafetyTriage.nextQuestion(after: [:]) == .injury)
        #expect(SafetyTriage.nextQuestion(after: [.injury: .no]) == .fire)
        #expect(SafetyTriage.nextQuestion(after: [.injury: .no, .fire: .no]) == .inTraffic)
        #expect(SafetyTriage.nextQuestion(after: [.injury: .no, .fire: .no, .inTraffic: .no, .carsMovable: .yes]) == nil)
    }

    @Test func movableCarsInTrafficMoveToShoulder() {
        let o = SafetyTriage.outcome([.injury: .no, .fire: .no, .inTraffic: .yes, .carsMovable: .yes])
        #expect(!o.isEmergency)
        #expect(o.actions == [.hazardLights, .stayAwayFromTraffic, .moveToShoulder])
        #expect(o.services.isEmpty)
    }

    @Test func stuckCarsInTrafficCallTrafficPolice() {
        let o = SafetyTriage.outcome([.injury: .no, .fire: .no, .inTraffic: .yes, .carsMovable: .no])
        #expect(o.services == [.traffic])
        #expect(!o.actions.contains(.moveToShoulder))
    }

    @Test func calmSceneJustNeedsHazardLights() {
        let o = SafetyTriage.outcome([.injury: .no, .fire: .no, .inTraffic: .no, .carsMovable: .yes])
        #expect(o.actions == [.hazardLights])
        #expect(o.captureAllowedAfterConfirm)
    }
}

@Suite("Capture session")
struct CaptureSessionTests {
    @Test func walksThePlanInOrder() {
        var s = CaptureSession(plan: [.front, .frontRight, .plate])
        #expect(s.next == .front)
        s.record(.front, evidenceID: "e1")
        #expect(s.next == .frontRight)
        #expect(s.capturedCount == 1)
    }

    @Test func completeOnlyWhenEveryRequiredShotIsResolved() {
        var s = CaptureSession(plan: [.front, .roof, .plate])
        s.record(.front, evidenceID: "e1")
        #expect(!s.isComplete)
        s.skip(.plate, reason: .blocked)
        #expect(s.isComplete) // roof is optional
    }

    @Test func retakeReopensTheSlot() {
        var s = CaptureSession(plan: [.front])
        s.record(.front, evidenceID: "e1", damage: true)
        s.reopen(.front)
        #expect(s.next == .front)
        #expect(s.capturedCount == 0)
    }

    @Test func unknownTargetsAreIgnored() {
        var s = CaptureSession(plan: [.front])
        s.record(.rear, evidenceID: "x")
        #expect(s.states[.rear] == nil)
    }
}

@Suite("Frame quality")
struct FrameQualityTests {
    static let n = 32

    static func image(_ f: (Int, Int) -> UInt8) -> [UInt8] {
        (0..<(n * n)).map { f($0 % n, $0 / n) }
    }

    @Test func sharpWellLitFrameIsAcceptable() {
        let checker = Self.image { x, y in (x / 2 + y / 2) % 2 == 0 ? 60 : 200 }
        let q = FrameQuality.assess(luma: checker, width: Self.n, height: Self.n)
        #expect(q.light == .ok)
        #expect(q.isSharp)
        #expect(q.isAcceptable)
    }

    @Test func flatFrameIsBlurry() {
        let flat = Self.image { _, _ in 128 }
        let q = FrameQuality.assess(luma: flat, width: Self.n, height: Self.n)
        #expect(!q.isSharp)
        #expect(!q.isAcceptable)
    }

    @Test func darkAndBrightAreRejected() {
        #expect(FrameQuality.assess(luma: Self.image { x, y in (x + y) % 2 == 0 ? 0 : 40 }, width: Self.n, height: Self.n).light == .tooDark)
        #expect(FrameQuality.assess(luma: Self.image { x, y in (x + y) % 2 == 0 ? 230 : 255 }, width: Self.n, height: Self.n).light == .tooBright)
    }

    @Test func smoothGradientIsNotSharp() {
        let ramp = Self.image { x, _ in UInt8(60 + x * 4) }
        #expect(!FrameQuality.assess(luma: ramp, width: Self.n, height: Self.n).isSharp)
    }
}
