import SwiftUI

/// Parts of the car a driver must photograph. Positions are fractions of the car's bounding box,
/// in physical terms (left = driver's left when seated), so they never flip with RTL layout.
public enum CarZone: String, CaseIterable, Sendable {
    case front, frontLeft, frontRight, left, right, roof, rearLeft, rearRight, rear

    var anchor: CGPoint {
        switch self {
        case .front:      CGPoint(x: 0.50, y: 0.03)
        case .frontLeft:  CGPoint(x: 0.04, y: 0.20)
        case .frontRight: CGPoint(x: 0.96, y: 0.20)
        case .left:       CGPoint(x: -0.02, y: 0.50)
        case .right:      CGPoint(x: 1.02, y: 0.50)
        case .roof:       CGPoint(x: 0.50, y: 0.55)
        case .rearLeft:   CGPoint(x: 0.04, y: 0.80)
        case .rearRight:  CGPoint(x: 0.96, y: 0.80)
        case .rear:       CGPoint(x: 0.50, y: 0.97)
        }
    }
}

public enum ZoneStatus: Sendable { case captured, damage, remaining }

/// Status pin: two halo rings, a glossy core, one glyph.
/// Green = captured, red = damage noted, white = still to photograph.
struct ZonePin: View {
    let status: ZoneStatus

    private var style: (core: [Color], halo: Color, glyph: String, glyphColor: Color) {
        switch status {
        case .captured:  ([TColor.successSoft, TColor.successSoft], TColor.success, "checkmark", TColor.success)
        case .damage:    ([TColor.danger.opacity(0.85), TColor.danger], TColor.danger, "exclamationmark", .white)
        case .remaining: ([TColor.raisedHi, TColor.raisedLo], Color.black, "camera.fill", TColor.inkSecondary)
        }
    }

    var body: some View {
        let s = style
        let d = TSize.pin
        ZStack {
            Circle().fill(s.halo.opacity(status == .remaining ? 0.05 : 0.12)).frame(width: d + 22, height: d + 22)
            Circle().fill(s.halo.opacity(status == .remaining ? 0.07 : 0.20)).frame(width: d + 10, height: d + 10)
            Circle()
                .fill(LinearGradient(colors: s.core, startPoint: .top, endPoint: .bottom))
                .frame(width: d, height: d)
                .overlay(Circle().stroke(LinearGradient(colors: [Color.white, Color.white.opacity(0.4)], startPoint: .top, endPoint: .bottom), lineWidth: 2))
                .shadow(color: (status == .remaining ? Color.black : s.halo).opacity(0.25), radius: 6, y: 3)
            Image(systemName: s.glyph).font(.system(size: 13, weight: .bold)).foregroundStyle(s.glyphColor)
        }
    }
}

/// Car with a pin on every zone. Always laid out left-to-right: physical sides must not mirror.
/// Drag to tilt it in 3D.
public struct CarCoverageDiagram: View {
    let statuses: [CarZone: ZoneStatus]
    public init(statuses: [CarZone: ZoneStatus]) { self.statuses = statuses }
    public var body: some View {
        CarTopView()
            .overlay {
                GeometryReader { g in
                    ForEach(CarZone.allCases, id: \.self) { zone in
                        ZonePin(status: statuses[zone] ?? .remaining)
                            .position(x: g.size.width * zone.anchor.x, y: g.size.height * zone.anchor.y)
                            .accessibilityLabel(zone.rawValue)
                    }
                }
            }
            .environment(\.layoutDirection, .leftToRight)
            .tiltable()
    }
}
