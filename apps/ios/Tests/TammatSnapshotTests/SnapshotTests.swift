#if os(macOS)
import AppKit
import SwiftUI
import Testing
@testable import TammatUI
import TammatCore

/// Renders every driver screen to PNG at iPhone 15 size. CI uploads the folder as review proof.
@MainActor
@Suite("Screen snapshots")
struct SnapshotTests {
    static let outDir: URL = {
        let path = ProcessInfo.processInfo.environment["SNAPSHOT_DIR"] ?? NSTemporaryDirectory() + "tammat-snapshots"
        let url = URL(fileURLWithPath: path)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }()

    func render(_ name: String, tab: AppTab, height: CGFloat = 844) throws {
        try render(name, height: height) { AppShell(tab: tab) }
    }

    func render<V: View>(_ name: String, height: CGFloat = 844, background: Color = TColor.canvas, @ViewBuilder _ make: () -> V) throws {
        for (lang, scheme) in [(Lang.ar, ColorScheme.light), (.ar, .dark), (.en, .light)] {
            let view = make()
                .padding(.top, 54) // status-bar inset, which real devices supply
                .background(background)
                .frame(width: 390, height: height)
                .tammatLanguage(lang)
                .environment(\.colorScheme, scheme)
                .environment(\.tammatSnapshotMode, true)
            let renderer = ImageRenderer(content: view)
            renderer.scale = 2
            NSApplication.shared.appearance = NSAppearance(named: scheme == .dark ? .darkAqua : .aqua)
            let image = try #require(renderer.nsImage)
            let tiff = try #require(image.tiffRepresentation)
            let rep = try #require(NSBitmapImageRep(data: tiff))
            let png = try #require(rep.representation(using: NSBitmapImageRep.FileType.png, properties: [:]))
            try png.write(to: Self.outDir.appendingPathComponent("\(name)-\(lang.rawValue)-\(scheme == .dark ? "dark" : "light").png"))
        }
    }

    @Test func home() throws { try render("01-home", tab: .home, height: 1000) }
    @Test func timeline() throws { try render("02-case", tab: .cases) }
    @Test func coverage() throws { try render("03-coverage", tab: .capture) }
    @Test func settings() throws { try render("04-settings", tab: .settings) }

    @Test func triageQuestion() throws {
        try render("05-triage-question") { SafetyTriageView().background(TColor.canvas) }
    }
    @Test func triageEmergency() throws {
        try render("06-triage-emergency") { SafetyTriageView(answers: [.injury: .yes, .fire: .yes]).background(TColor.canvas) }
    }
    @Test func triageSafe() throws {
        try render("07-triage-safe") {
            SafetyTriageView(answers: [.injury: .no, .fire: .no, .inTraffic: .yes, .carsMovable: .yes]).background(TColor.canvas)
        }
    }
    @Test func captureGood() throws {
        var session = CaptureSession()
        for t in [ShotTarget.front, .frontRight, .right, .rearRight] { session.record(t, evidenceID: t.rawValue, damage: t == .frontRight) }
        let good = FrameQuality(meanLuma: 120, sharpness: 300, light: .ok, isSharp: true)
        try render("08-capture-ready", background: .black) { CaptureView(model: CaptureModel(session: session), previewQuality: good) }
    }
    @Test func captureBlocked() throws {
        let blurry = FrameQuality(meanLuma: 30, sharpness: 12, light: .tooDark, isSharp: false)
        try render("09-capture-blocked", background: .black) { CaptureView(model: CaptureModel(), previewQuality: blurry) }
    }
}
#endif
