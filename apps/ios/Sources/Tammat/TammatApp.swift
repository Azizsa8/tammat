import SwiftUI
import TammatUI

@main
struct TammatApp: App {
    @State private var lang: Lang = .ar

    var body: some Scene {
        WindowGroup {
            AppShell()
                .tammatLanguage(lang)
        }
    }
}
