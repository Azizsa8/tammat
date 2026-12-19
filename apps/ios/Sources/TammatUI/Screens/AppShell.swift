import SwiftUI
import TammatCore

/// Root of the driver app: canvas, current tab, tab bar, and the accident-report flow on top.
public struct AppShell: View {
    /// The report flow, in order. One full-screen cover hosts all of it, so steps change without re-presenting.
    enum ReportStep: Equatable { case triage, capture, review, submitted(SubmittedCase) }

    @State private var tab: AppTab
    @State private var report: ReportStep?
    /// Held in @State so a finished report can be replaced with a fresh one.
    @State private var capture = CaptureModel()

    public init(tab: AppTab = .home) { _tab = State(initialValue: tab) }

    private var presenting: Binding<Bool> {
        Binding(get: { report != nil }, set: { if !$0 { report = nil } })
    }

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
        .fullScreenCover(isPresented: presenting) { flow }
        #else
        .sheet(isPresented: presenting) { flow }
        #endif
    }

    @ViewBuilder private var flow: some View {
        Group {
            switch report {
            case .triage, .none:
                SafetyTriageView(onClose: { report = nil }, onStartCapture: { go(.capture) })
            case .capture:
                CaptureView(model: capture, onClose: { report = nil }, onReview: { go(.review) })
            case .review:
                ReviewView(model: capture, onBack: { go(.capture) }, onSubmitted: { go(.submitted($0)) })
            case .submitted(let done):
                SubmittedView(submitted: done) {
                    report = nil
                    capture = CaptureModel()
                    tab = .cases
                }
            }
        }
        .transition(.opacity)
    }

    private func go(_ step: ReportStep) { withAnimation(.snappy) { report = step } }
}
