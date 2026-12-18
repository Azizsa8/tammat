import SwiftUI

// MARK: Card

/// White rounded surface. Everything grouped on a screen sits on one of these.
public struct TCard<Content: View>: View {
    private let padding: CGFloat
    private let content: Content
    public init(padding: CGFloat = TSpace.m, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }
    public var body: some View {
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(TColor.surface, in: RoundedRectangle(cornerRadius: TRadius.card, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: TRadius.card, style: .continuous).stroke(TColor.line, lineWidth: 1))
            .tShadow(TShadows.card)
    }
}

// MARK: Buttons

/// The one primary action of a screen: black pill, full width.
public struct PrimaryButton: View {
    private let title: Phrase
    private let icon: String?
    private let action: () -> Void
    public init(_ title: Phrase, icon: String? = nil, action: @escaping () -> Void = {}) {
        self.title = title; self.icon = icon; self.action = action
    }
    public var body: some View {
        Button(action: action) {
            HStack(spacing: TSpace.xs) {
                if let icon { Image(systemName: icon).font(.system(size: 17, weight: .medium)) }
                T(title).font(TFont.headline)
            }
            .foregroundStyle(TColor.onAction)
            .frame(maxWidth: .infinity, minHeight: TSize.primaryButton)
            .background(TColor.action, in: Capsule())
            .tShadow(TShadows.float)
        }
        .buttonStyle(.plain)
    }
}

/// Round icon button with a soft ring, as in the reference's control row.
public struct CircleButton: View {
    public enum Style { case raised, flat }
    private let icon: String
    private let label: Phrase
    private let size: CGFloat
    private let style: Style
    private let badge: Bool
    private let action: () -> Void
    public init(_ icon: String, label: Phrase, size: CGFloat = TSize.circleButtonSmall, style: Style = .raised,
                badge: Bool = false, action: @escaping () -> Void = {}) {
        self.icon = icon; self.label = label; self.size = size; self.style = style; self.badge = badge; self.action = action
    }
    @Environment(\.tammatLang) private var lang
    public var body: some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: size * 0.36, weight: .regular))
                .foregroundStyle(TColor.ink)
                .frame(width: size, height: size)
                .background(TColor.surface, in: Circle())
                .overlay(Circle().stroke(TColor.line, lineWidth: style == .raised ? 4 : 1))
                .tShadow(style == .raised ? TShadows.card : TShadow(y: 0, blur: 0, opacity: 0))
                .overlay(alignment: .topTrailing) {
                    if badge { Circle().fill(TColor.danger).frame(width: 8, height: 8).offset(x: -size * 0.2, y: size * 0.2) }
                }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label(lang))
    }
}

/// Circle action with its label underneath. Used for the quick-action row.
public struct QuickAction: View {
    let icon: String
    let label: Phrase
    var tint: Color = TColor.ink
    public var body: some View {
        VStack(spacing: TSpace.xs) {
            Image(systemName: icon)
                .font(.system(size: 21, weight: .regular))
                .foregroundStyle(tint)
                .frame(width: 64, height: 64)
                .background(TColor.surface, in: Circle())
                .overlay(Circle().stroke(TColor.line, lineWidth: 5))
                .tShadow(TShadows.card)
            T(label).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
        }
        .frame(maxWidth: .infinity)
    }
}

// MARK: Chips

public struct ChipGroup: View {
    let items: [Phrase]
    @Binding var selected: Int
    public var body: some View {
        HStack(spacing: TSpace.xs) {
            ForEach(items.indices, id: \.self) { i in
                Button { selected = i } label: {
                    T(items[i])
                        .font(TFont.caption.weight(.medium))
                        .foregroundStyle(TColor.ink)
                        .padding(.horizontal, TSpace.l)
                        .frame(height: 40)
                        .background(i == selected ? TColor.surfaceSunken : TColor.surface, in: Capsule())
                        .overlay(Capsule().stroke(TColor.line, lineWidth: i == selected ? 0 : 1))
                        .tShadow(i == selected ? TShadow(y: 0, blur: 0, opacity: 0) : TShadows.card)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

/// Small status tag, e.g. "Valid" or a truth level.
public struct Tag: View {
    let text: Phrase
    var fg: Color = TColor.ink
    var bg: Color = TColor.surfaceSunken
    public var body: some View {
        T(text).font(TFont.micro).foregroundStyle(fg)
            .padding(.horizontal, 10).frame(height: 24)
            .background(bg, in: Capsule())
    }
}

// MARK: Progress

/// Segmented progress: one segment per lifecycle step. Never animates fake progress.
public struct StepBar: View {
    let total: Int
    let done: Int
    public var body: some View {
        HStack(spacing: 3) {
            ForEach(0..<total, id: \.self) { i in
                Capsule().fill(i < done ? TColor.success : TColor.surfaceSunken).frame(height: 8)
            }
        }
    }
}

// MARK: Top bar

public struct TopBar<Trailing: View>: View {
    let title: Phrase
    let subtitle: Phrase?
    let trailing: Trailing
    public init(title: Phrase, subtitle: Phrase? = nil, @ViewBuilder trailing: () -> Trailing) {
        self.title = title; self.subtitle = subtitle; self.trailing = trailing()
    }
    public var body: some View {
        ZStack {
            VStack(spacing: 2) {
                T(title).font(TFont.headline).foregroundStyle(TColor.ink)
                if let subtitle { T(subtitle).font(TFont.caption).foregroundStyle(TColor.inkTertiary) }
            }
            HStack {
                CircleButton("line.3.horizontal", label: Copy.menu)
                Spacer()
                trailing
            }
        }
        .padding(.horizontal, TSpace.l)
    }
}

// MARK: AppTab bar

public enum AppTab: Int, CaseIterable, Sendable { case home, cases, capture, settings }

public struct TabBar: View {
    @Binding var tab: AppTab
    @Environment(\.tammatLang) private var lang
    private func item(_ t: AppTab) -> (String, Phrase) {
        switch t {
        case .home: ("house", Copy.tabHome)
        case .cases: ("shield.lefthalf.filled", Copy.tabCases)
        case .capture: ("camera.viewfinder", Copy.tabCapture)
        case .settings: ("gearshape", Copy.tabSettings)
        }
    }
    public var body: some View {
        HStack {
            ForEach(AppTab.allCases, id: \.self) { t in
                let (icon, label) = item(t)
                Button { tab = t } label: {
                    Image(systemName: icon)
                        .font(.system(size: 21, weight: t == tab ? .semibold : .regular))
                        .foregroundStyle(t == tab ? TColor.ink : TColor.inkTertiary)
                        .frame(maxWidth: .infinity, minHeight: 48)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(label(lang))
            }
        }
        .padding(.horizontal, TSpace.xl)
        .frame(height: TSize.tabBar)
        .background(TColor.surface)
        .overlay(alignment: .top) { Rectangle().fill(TColor.line).frame(height: 1) }
    }
}

// MARK: Scroll container

private struct SnapshotModeKey: EnvironmentKey { static let defaultValue = false }
public extension EnvironmentValues {
    /// True only when rendering screenshots: ImageRenderer cannot draw ScrollView contents.
    var tammatSnapshotMode: Bool { get { self[SnapshotModeKey.self] } set { self[SnapshotModeKey.self] = newValue } }
}

/// Use instead of ScrollView on every screen so screenshots show real content.
public struct TScroll<Content: View>: View {
    @Environment(\.tammatSnapshotMode) private var snapshot
    private let content: Content
    public init(@ViewBuilder content: () -> Content) { self.content = content() }
    public var body: some View {
        if snapshot {
            VStack(spacing: 0) { content; Spacer(minLength: 0) }
        } else {
            ScrollView { content }.scrollIndicators(.hidden)
        }
    }
}
