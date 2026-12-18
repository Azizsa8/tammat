import Foundation
import Crypto

/// One captured file, identified by its SHA-256 so any later change is detectable.
public struct EvidenceItem: Codable, Sendable, Equatable {
    public let id: String
    public let kind: Kind
    public let sha256: String
    public let capturedAt: Date
    public let byteCount: Int

    public enum Kind: String, Codable, Sendable { case photo, video, audio, document, statement }

    public init(id: String, kind: Kind, data: Data, capturedAt: Date) {
        self.id = id
        self.kind = kind
        self.sha256 = Hashing.sha256Hex(data)
        self.capturedAt = capturedAt
        self.byteCount = data.count
    }

    /// True when `data` is byte-for-byte the file that was captured.
    public func matches(_ data: Data) -> Bool { Hashing.sha256Hex(data) == sha256 }
}

/// The frozen list of evidence at submit. Its own hash covers every item in a fixed order.
public struct EvidenceManifest: Codable, Sendable, Equatable {
    public let caseID: String
    public let items: [EvidenceItem]
    public let rootHash: String

    public init(caseID: String, items: [EvidenceItem]) {
        let sorted = items.sorted { $0.id < $1.id }
        self.caseID = caseID
        self.items = sorted
        self.rootHash = Self.computeRoot(caseID: caseID, items: sorted)
    }

    /// Recomputes the root; false means the manifest was altered after it was frozen.
    public var isIntact: Bool { Self.computeRoot(caseID: caseID, items: items) == rootHash }

    private static func computeRoot(caseID: String, items: [EvidenceItem]) -> String {
        let lines = ["tammat-manifest-v1", caseID] + items.map { "\($0.id)|\($0.kind.rawValue)|\($0.sha256)|\($0.byteCount)" }
        return Hashing.sha256Hex(Data(lines.joined(separator: "\n").utf8))
    }
}

public enum Hashing {
    public static func sha256Hex(_ data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
    }
}
