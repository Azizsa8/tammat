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
        #expect(o.actions == [.hazardLights, .moveToShoulder, .stayAwayFromTraffic])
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

@Suite("Submission")
struct SubmissionTests {
    static func item(_ id: String) -> EvidenceItem {
        EvidenceItem(id: id, kind: .photo, data: Data(id.utf8), capturedAt: Date(timeIntervalSince1970: 0))
    }

    @Test func listsEveryBlockerInOrder() {
        let s = CaptureSession(plan: [.front, .plate])
        #expect(Submission.blockers(session: s, confirmed: false) == [.shotsPending([.front, .plate]), .noPhotos, .notConfirmed])
    }

    @Test func optionalShotsNeverBlock() {
        var s = CaptureSession(plan: [.front, .roof])
        s.record(.front, evidenceID: "a")
        #expect(Submission.blockers(session: s, confirmed: true).isEmpty)
    }

    @Test func allSkippedStillNeedsOnePhoto() {
        var s = CaptureSession(plan: [.front])
        s.skip(.front, reason: .unsafe)
        #expect(Submission.blockers(session: s, confirmed: true) == [.noPhotos])
    }

    @Test func submitFreezesEvidenceAndMovesState() throws {
        var s = CaptureSession(plan: [.front, .plate])
        s.record(.front, evidenceID: "a")
        s.skip(.plate, reason: .blocked)
        let done = try Submission.submit(caseID: "c1", session: s, items: [Self.item("a")], confirmed: true)
        #expect(done.state == .submitted)
        #expect(done.manifest.isIntact)
        #expect(done.skipped == [.plate: .blocked])
        #expect(done.reference.hasPrefix("TM-") && done.reference.count == 11)
    }

    @Test func referenceChangesWhenEvidenceChanges() throws {
        var s = CaptureSession(plan: [.front])
        s.record(.front, evidenceID: "a")
        let one = try Submission.submit(caseID: "c1", session: s, items: [Self.item("a")], confirmed: true)
        let two = try Submission.submit(caseID: "c1", session: s, items: [Self.item("a"), Self.item("b")], confirmed: true)
        #expect(one.reference != two.reference)
    }

    @Test func refusesWhenBlocked() {
        let s = CaptureSession(plan: [.front])
        #expect(throws: SubmissionError.self) {
            try Submission.submit(caseID: "c1", session: s, items: [], confirmed: true)
        }
    }

    @Test func refusesWhenAPhotoIsMissingFromThePhone() {
        var s = CaptureSession(plan: [.front])
        s.record(.front, evidenceID: "gone")
        #expect(throws: SubmissionError.missingEvidence(evidenceID: "gone")) {
            try Submission.submit(caseID: "c1", session: s, items: [], confirmed: true)
        }
    }
}
