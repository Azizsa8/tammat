import Foundation
import Testing
@testable import TammatCore

@Suite("Case lifecycle")
struct CaseLifecycleTests {
    @Test func happyPathReachesClosed() throws {
        let log: [(CaseEvent, Role)] = [
            (.submit, .driver),
            (.assign(assessorID: "A1"), .operations),
            (.signDossier, .assessor),
            (.decide(approved: true), .adjuster),
            (.startRepair, .workshop),
            (.finishRepair, .workshop),
            (.approveRepair, .driver),
            (.close, .operations),
        ]
        #expect(try CaseMachine.replay(log) == .closed)
    }

    @Test func driverCannotSignDossier() {
        #expect(throws: TransitionError(from: .assigned, event: .signDossier, role: .driver, reason: .roleNotPermitted)) {
            try CaseMachine.next(from: .assigned, on: .signDossier, by: .driver)
        }
    }

    @Test func cannotSkipReview() {
        #expect(throws: TransitionError.self) {
            try CaseMachine.next(from: .submitted, on: .decide(approved: true), by: .adjuster)
        }
    }

    @Test func infoRequestLoopsBackToAssessor() throws {
        let s = try CaseMachine.replay([
            (.submit, .driver), (.assign(assessorID: "A1"), .operations),
            (.requestInfo(note: "Rear photo"), .assessor), (.provideInfo, .secondDriver),
        ])
        #expect(s == .assigned)
    }

    @Test func rejectedClaimCloses() throws {
        #expect(try CaseMachine.next(from: .reviewed, on: .decide(approved: false), by: .adjuster) == .closed)
    }

    @Test func terminalStatesAcceptNothing() {
        for event in [CaseEvent.submit, .withdraw, .close] {
            #expect(throws: TransitionError.self) { try CaseMachine.next(from: .closed, on: event, by: .system) }
        }
    }

    @Test func aiNeverOutranksHumanReview() {
        #expect(TruthLevel.suggested < .verified)
        #expect(TruthLevel.suggested < .reviewed)
    }
}

@Suite("Evidence manifest")
struct EvidenceManifestTests {
    let date = Date(timeIntervalSince1970: 1_800_000_000)

    @Test func knownSHA256Vector() {
        #expect(Hashing.sha256Hex(Data("abc".utf8)) == "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test func detectsAlteredFile() {
        let item = EvidenceItem(id: "p1", kind: .photo, data: Data([1, 2, 3]), capturedAt: date)
        #expect(item.matches(Data([1, 2, 3])))
        #expect(!item.matches(Data([1, 2, 4])))
    }

    @Test func rootHashIgnoresInputOrder() {
        let a = EvidenceItem(id: "a", kind: .photo, data: Data([1]), capturedAt: date)
        let b = EvidenceItem(id: "b", kind: .video, data: Data([2]), capturedAt: date)
        #expect(EvidenceManifest(caseID: "TMT-1", items: [a, b]).rootHash
                == EvidenceManifest(caseID: "TMT-1", items: [b, a]).rootHash)
    }

    @Test func tamperedManifestIsNotIntact() throws {
        let a = EvidenceItem(id: "a", kind: .photo, data: Data([1]), capturedAt: date)
        let m = EvidenceManifest(caseID: "TMT-1", items: [a])
        #expect(m.isIntact)
        var json = try JSONSerialization.jsonObject(with: JSONEncoder().encode(m)) as! [String: Any]
        json["caseID"] = "TMT-2"
        let tampered = try JSONDecoder().decode(EvidenceManifest.self, from: JSONSerialization.data(withJSONObject: json))
        #expect(!tampered.isIntact)
    }
}
