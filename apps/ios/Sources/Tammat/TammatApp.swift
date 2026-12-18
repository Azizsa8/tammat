import SwiftUI
import TammatCore

// App shell only. Visual design is blocked on the approved UI references (docs/STATUS.md, T-0003).
// Do not add colours, fonts or layouts here until packages/design-tokens exists.

@main
struct TammatApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(\.layoutDirection, .rightToLeft)
                .environment(\.locale, Locale(identifier: "ar_SA"))
        }
    }
}

struct RootView: View {
    var body: some View {
        NavigationStack {
            Text("تمت")
                .font(.largeTitle.weight(.semibold))
                .accessibilityLabel("Tammat")
        }
    }
}
