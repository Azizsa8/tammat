import SwiftUI

// MARK: Surfaces

/// Soft raised fill used by every pressable round control: lit from above.
private var raisedFill: LinearGradient {
    LinearGradient(colors: [TColor.raisedHi, TColor.raisedLo], startPoint: .top, endPoint: .bottom)
}

/// Hairline that is brighter on top, like light catching the edge of a raised surface.
/// Strong in light mode, a faint rim in dark mode so controls never look outlined.
private func edgeLight(_ scheme: ColorScheme) -> LinearGradient {
    LinearGradient(colors: [Color.white.opacity(scheme == .dark ? 0.10 : 0.9), Color.white.opacity(0.0)], startPoint: .top, endPoint: .center)
}

// MARK: Card

/// White rounded surface. Everything grouped on a screen sits on one of these.
public struct TCard<Content: View>: View {
    private let padding: CGFloat
    private let content: Content
    @Environment(\.colorScheme) private var scheme
    public init(padding: CGFloat = TSpace.m, @ViewBuilder content: () -> Content) {
        self.padding = padding
        self.content = content()
    }
    public var body: some View {
        let shape = RoundedRectangle(cornerRadius: TRadius.card, style: .continuous)
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(TColor.surface, in: shape)
            .overlay(shape.stroke(TColor.line.opacity(scheme == .dark ? 1 : 0.6), lineWidth: 1))
            .overlay(shape.stroke(edgeLight(scheme), lineWidth: 1).padding(0.5))
            .tShadow(TShadows.ambient)
            .tShadow(TShadows.card)
    }
}

// MARK: Buttons

/// Pressed state: a slight sink, quick and physical.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: configuration.isPressed)
    }
}

/// The one primary action of a screen: black pill, full width, lit from above.
/// `.danger` is reserved for calling emergency services.
public struct PrimaryButton: View {
    public enum Tone { case action, danger }
    private let title: Phrase
    private let icon: String?
    private let tone: Tone
    private let action: () -> Void
    public init(_ title: Phrase, icon: String? = nil, tone: Tone = .action, action: @escaping () -> Void = {}) {
        self.title = title; self.icon = icon; self.tone = tone; self.action = action
    }
    private var fill: LinearGradient {
        switch tone {
        case .action: LinearGradient(colors: [TColor.actionHi, TColor.actionLo], startPoint: .top, endPoint: .bottom)
        case .danger: LinearGradient(colors: [TColor.danger.opacity(0.88), TColor.danger], startPoint: .top, endPoint: .bottom)
        }
    }
    public var body: some View {
        Button(action: action) {
            HStack(spacing: TSpace.xs) {
                if let icon { Image(systemName: icon).font(.system(size: 17, weight: .semibold)) }
                T(title).font(TFont.headline).lineLimit(1).minimumScaleFactor(0.8)
            }
            .padding(.horizontal, TSpace.l)
            .foregroundStyle(tone == .danger ? Color.white : TColor.onAction)
            .frame(maxWidth: .infinity, minHeight: TSize.primaryButton)
            .background(fill, in: Capsule())
            .overlay(Capsule().stroke(LinearGradient(colors: [Color.white.opacity(0.28), .clear], startPoint: .top, endPoint: .center), lineWidth: 1))
            .shadow(color: (tone == .danger ? TColor.danger : Color.black).opacity(0.22), radius: 20, y: 12)
        }
        .buttonStyle(PressStyle())
    }
}

/// Quiet text action, for the secondary path on a screen.
public struct TextAction: View {
    let title: Phrase
    var action: () -> Void = {}
    public var body: some View {
        Button(action: action) {
            T(title).font(TFont.body.weight(.medium)).foregroundStyle(TColor.inkSecondary)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(PressStyle())
    }
}

/// Large icon in a soft double halo, used as the visual anchor of a full-screen step.
public struct HaloIcon: View {
    let symbol: String
    var tint: Color = TColor.ink
    var size: CGFloat = 96
    public var body: some View {
        ZStack {
            Circle().fill(tint.opacity(0.06)).frame(width: size + 48, height: size + 48)
            Circle().fill(tint.opacity(0.10)).frame(width: size + 22, height: size + 22)
            Circle().fill(LinearGradient(colors: [TColor.raisedHi, TColor.raisedLo], startPoint: .top, endPoint: .bottom))
                .frame(width: size, height: size)
                .shadow(color: .black.opacity(0.10), radius: 10, y: 6)
            Image(systemName: symbol).font(.system(size: size * 0.38, weight: .regular)).foregroundStyle(tint)
        }
        .accessibilityHidden(true)
    }
}

/// Round control: sunken ring holding a raised disc, as in the reference.
public struct CircleButton: View {
    @Environment(\.colorScheme) private var scheme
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
            ZStack {
                if style == .raised {
                    Circle().fill(TColor.surfaceSunken).frame(width: size + 8, height: size + 8)
                }
                Circle().fill(raisedFill).frame(width: size, height: size)
                    .overlay(Circle().stroke(edgeLight(scheme), lineWidth: 1))
                    .shadow(color: .black.opacity(0.10), radius: 5, y: 3)
                Image(systemName: icon)
                    .font(.system(size: size * 0.36, weight: .regular))
                    .foregroundStyle(TColor.ink)
            }
            .overlay(alignment: .topTrailing) {
                if badge {
                    Circle().fill(TColor.danger).frame(width: 9, height: 9)
                        .overlay(Circle().stroke(TColor.surface, lineWidth: 2))
                        .offset(x: -size * 0.18, y: size * 0.18)
                }
            }
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label(lang))
    }
}

/// Circle action with its label underneath. Used for the quick-action row.
public struct QuickAction: View {
    @Environment(\.colorScheme) private var scheme
    let icon: String
    let label: Phrase
    var tint: Color = TColor.ink
    public var body: some View {
        Button {} label: {
            VStack(spacing: TSpace.xs) {
                ZStack {
                    Circle().fill(TColor.surfaceSunken).frame(width: 72, height: 72)
                        .overlay(Circle().stroke(Color.black.opacity(0.04), lineWidth: 1))
                    Circle().fill(raisedFill).frame(width: 60, height: 60)
                        .overlay(Circle().stroke(edgeLight(scheme), lineWidth: 1))
                        .shadow(color: .black.opacity(0.12), radius: 6, y: 4)
                    Image(systemName: icon).font(.system(size: 21, weight: .regular)).foregroundStyle(tint)
                }
                T(label).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(PressStyle())
    }
}

// MARK: Chips

/// Segmented pills. The selected one sinks into the surface; the others float.
public struct ChipGroup: View {
    @Environment(\.colorScheme) private var scheme
    let items: [Phrase]
    @Binding var selected: Int
    public var body: some View {
        HStack(spacing: TSpace.xs) {
            ForEach(items.indices, id: \.self) { i in
                let on = i == selected
                Button { withAnimation(.snappy) { selected = i } } label: {
                    T(items[i])
                        .font(TFont.caption.weight(on ? .semibold : .medium))
                        .foregroundStyle(on ? TColor.ink : TColor.inkSecondary)
                        .padding(.horizontal, TSpace.l)
                        .frame(height: 40)
                        .background {
                            if on {
                                Capsule().fill(TColor.surfaceSunken)
                                    .overlay(Capsule().stroke(LinearGradient(colors: [Color.black.opacity(0.10), .clear], startPoint: .top, endPoint: .center), lineWidth: 1.5))
                            } else {
                                Capsule().fill(raisedFill)
                                    .overlay(Capsule().stroke(edgeLight(scheme), lineWidth: 1))
                                    .shadow(color: .black.opacity(0.08), radius: 6, y: 3)
                            }
                        }
                }
                .buttonStyle(PressStyle())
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

/// Segmented progress: one segment per lifecycle step. The current step is half-filled.
public struct StepBar: View {
    let total: Int
    let done: Int
    public var body: some View {
        HStack(spacing: 4) {
            ForEach(0..<total, id: \.self) { i in
                Capsule().fill(TColor.surfaceSunken)
                    .overlay(alignment: .leading) {
                        GeometryReader { g in
                            Capsule()
                                .fill(LinearGradient(colors: [TColor.success.opacity(0.85), TColor.success], startPoint: .top, endPoint: .bottom))
                                .frame(width: i < done ? g.size.width : (i == done ? g.size.width * 0.45 : 0))
                        }
                    }
                    .frame(height: 8)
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
                if let subtitle { T(subtitle).font(TFont.caption.monospacedDigit()).foregroundStyle(TColor.inkTertiary) }
            }
            .padding(.horizontal, 64)
            HStack {
                CircleButton("line.3.horizontal", label: Copy.menu)
                Spacer()
                trailing
            }
        }
        .padding(.horizontal, TSpace.l)
    }
}

// MARK: Tab bar

public enum AppTab: Int, CaseIterable, Sendable { case home, cases, capture, settings }

public struct TabBar: View {
    @Binding var tab: AppTab
    @Environment(\.tammatLang) private var lang
    private func item(_ t: AppTab) -> (String, String, Phrase) {
        switch t {
        case .home: ("house", "house.fill", Copy.tabHome)
        case .cases: ("shield.lefthalf.filled", "shield.lefthalf.filled", Copy.tabCases)
        case .capture: ("camera.viewfinder", "camera.viewfinder", Copy.tabCapture)
        case .settings: ("gearshape", "gearshape.fill", Copy.tabSettings)
        }
    }
    public var body: some View {
        HStack {
            ForEach(AppTab.allCases, id: \.self) { t in
                let (icon, iconOn, label) = item(t)
                let on = t == tab
                Button { withAnimation(.snappy) { tab = t } } label: {
                    VStack(spacing: 5) {
                        Image(systemName: on ? iconOn : icon)
                            .font(.system(size: 21, weight: on ? .semibold : .regular))
                            .foregroundStyle(on ? TColor.ink : TColor.inkTertiary)
                        Circle().fill(on ? TColor.ink : .clear).frame(width: 4, height: 4)
                    }
                    .frame(maxWidth: .infinity, minHeight: 52)
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(label(lang))
            }
        }
        .padding(.horizontal, TSpace.xl)
        .padding(.top, TSpace.xs)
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
            VStack(spacing: 0) { content }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        } else {
            ScrollView { content }.scrollIndicators(.hidden)
        }
    }
}
