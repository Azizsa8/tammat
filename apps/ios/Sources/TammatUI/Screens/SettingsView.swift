import SwiftUI

public struct SettingsView: View {
    public init() {}
    public var body: some View {
        ScrollView {
            VStack(spacing: TSpace.m) {
                TopBar(title: Copy.tabSettings) { Avatar() }
                TCard(padding: 0) {
                    VStack(spacing: 0) {
                        SettingRow(icon: "globe", title: Copy.language, value: Copy.arabic)
                        Divider().overlay(TColor.line)
                        SettingRow(icon: "circle.lefthalf.filled", title: Copy.appearance, value: Copy.appearanceAuto)
                        Divider().overlay(TColor.line)
                        SettingRow(icon: "lock.shield", title: Copy.privacy, value: Copy.privacyBody)
                    }
                }
            }
            .padding(.horizontal, TSpace.l)
        }
    }
}

struct SettingRow: View {
    let icon: String
    let title: Phrase
    let value: Phrase
    var body: some View {
        HStack(spacing: TSpace.m) {
            Image(systemName: icon).font(.system(size: 17)).foregroundStyle(TColor.ink)
                .frame(width: 40, height: 40).background(TColor.surfaceSunken, in: Circle())
            VStack(alignment: .leading, spacing: 2) {
                T(title).font(TFont.body).foregroundStyle(TColor.ink)
                T(value).font(TFont.caption).foregroundStyle(TColor.inkTertiary)
            }
            Spacer()
            Image(systemName: "chevron.forward").font(.system(size: 13, weight: .semibold)).foregroundStyle(TColor.inkTertiary)
        }
        .padding(TSpace.m)
    }
}
