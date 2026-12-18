import SwiftUI
import TammatCore

/// Root of the driver app: canvas, current tab, tab bar, and the accident-report flow on top.
public struct AppShell: View {
    enum ReportStep: Identifiable { case triage, capture; var id: Self { self } }

    @State private var tab: AppTab
    @State private var report: ReportStep?
    @StateObject private var capture = CaptureModel()

    public init(tab: AppTab = .home) { _tab = State(initialValue: tab) }

    public var body: some View {
        VStack(spacing: 0) {
            Group {
                switch tab {
                case .home: HomeView(onReport: { report = .triage })
                case .cases: CaseTimelineView()
                case .capture: CoverageView()
                case .settings: SettingsView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .clipped()
            TabBar(tab: $tab)
        }
        .background(TColor.canvas.ignoresSafeArea())
        #if os(iOS)
        .fullScreenCover(item: $report) { step in flow(step) }
        #else
        .sheet(item: $report) { step in flow(step) }
        #endif
    }

    @ViewBuilder private func flow(_ step: ReportStep) -> some View {
        switch step {
        case .triage:
            SafetyTriageView(onClose: { report = nil }, onStartCapture: { report = .capture })
        case .capture:
            CaptureView(model: capture, onClose: { report = nil })
        }
    }
}
