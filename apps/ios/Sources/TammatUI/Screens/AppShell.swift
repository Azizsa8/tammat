import SwiftUI

/// Root of the driver app: canvas, current tab, tab bar.
public struct AppShell: View {
    @State private var tab: AppTab
    public init(tab: AppTab = .home) { _tab = State(initialValue: tab) }

    public var body: some View {
        VStack(spacing: 0) {
            Group {
                switch tab {
                case .home: HomeView()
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
    }
}
