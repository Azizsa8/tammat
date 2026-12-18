#if os(macOS)
import AppKit
import SwiftUI
import Testing
@testable import TammatUI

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
        for (lang, scheme) in [(Lang.ar, ColorScheme.light), (.ar, .dark), (.en, .light)] {
            let view = AppShell(tab: tab)
                .padding(.top, 54) // status-bar inset, which real devices supply
                .background(TColor.canvas)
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
}
#endif
