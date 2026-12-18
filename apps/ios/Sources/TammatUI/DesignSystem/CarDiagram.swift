import SwiftUI

/// Parts of the car a driver must photograph. Positions are fractions of the car's bounding box,
/// in physical terms (left = driver's left when seated), so they never flip with RTL layout.
public enum CarZone: String, CaseIterable, Sendable {
    case front, frontLeft, frontRight, left, right, roof, rearLeft, rearRight, rear

    var anchor: CGPoint {
        switch self {
        case .front:      CGPoint(x: 0.50, y: 0.02)
        case .frontLeft:  CGPoint(x: 0.02, y: 0.22)
        case .frontRight: CGPoint(x: 0.98, y: 0.22)
        case .left:       CGPoint(x: -0.04, y: 0.50)
        case .right:      CGPoint(x: 1.04, y: 0.50)
        case .roof:       CGPoint(x: 0.50, y: 0.50)
        case .rearLeft:   CGPoint(x: 0.02, y: 0.80)
        case .rearRight:  CGPoint(x: 0.98, y: 0.80)
        case .rear:       CGPoint(x: 0.50, y: 0.98)
        }
    }
}

public enum ZoneStatus: Sendable { case captured, damage, remaining }

/// Status pin: soft halo, solid core, one glyph. Green = done, red = damage noted, white = still to do.
struct ZonePin: View {
    let status: ZoneStatus
    var body: some View {
        let (core, halo, glyph, glyphColor): (Color, Color, String, Color) = switch status {
        case .captured:  (TColor.successSoft, TColor.success.opacity(0.22), "checkmark", TColor.success)
        case .damage:    (TColor.danger, TColor.danger.opacity(0.22), "exclamationmark", .white)
        case .remaining: (TColor.surface, Color.black.opacity(0.06), "camera", TColor.inkSecondary)
        }
        ZStack {
            Circle().fill(halo).frame(width: TSize.pin + 12, height: TSize.pin + 12)
            Circle().fill(core).frame(width: TSize.pin, height: TSize.pin)
                .overlay(Circle().stroke(Color.white.opacity(0.9), lineWidth: 2))
            Image(systemName: glyph).font(.system(size: 13, weight: .bold)).foregroundStyle(glyphColor)
        }
        .tShadow(TShadows.card)
    }
}

/// Stylised top-down car drawn in vector, so it is sharp at every size and themable.
public struct CarTopView: View {
    public init() {}
    public var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                // Wheels peek out from under the body.
                ForEach([0.2, 0.78], id: \.self) { y in
                    ForEach([-1.0, 1.0], id: \.self) { side in
                        RoundedRectangle(cornerRadius: w * 0.04)
                            .fill(Color.black.opacity(0.85))
                            .frame(width: w * 0.1, height: h * 0.15)
                            .position(x: w * 0.5 + side * w * 0.47, y: h * y)
                    }
                }
                // Mirrors.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(TColor.car)
                        .frame(width: w * 0.16, height: h * 0.035)
                        .position(x: w * 0.5 + side * w * 0.52, y: h * 0.34)
                }
                // Body.
                RoundedRectangle(cornerRadius: w * 0.32, style: .continuous)
                    .fill(TColor.car)
                    .frame(width: w * 0.94, height: h)
                    .overlay(
                        RoundedRectangle(cornerRadius: w * 0.32, style: .continuous)
                            .stroke(Color.white.opacity(0.08), lineWidth: 1.5)
                    )
                // Hood crease lines.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(Color.white.opacity(0.06))
                        .frame(width: 1.5, height: h * 0.18)
                        .position(x: w * 0.5 + side * w * 0.2, y: h * 0.14)
                }
                // Windshield.
                Trapezoid(inset: 0.14)
                    .fill(TColor.carGlass)
                    .frame(width: w * 0.74, height: h * 0.15)
                    .position(x: w * 0.5, y: h * 0.33)
                // Roof / sunroof.
                RoundedRectangle(cornerRadius: w * 0.1, style: .continuous)
                    .fill(Color.black.opacity(0.35))
                    .frame(width: w * 0.62, height: h * 0.3)
                    .position(x: w * 0.5, y: h * 0.56)
                RoundedRectangle(cornerRadius: w * 0.06, style: .continuous)
                    .stroke(Color.white.opacity(0.08), lineWidth: 1)
                    .frame(width: w * 0.44, height: h * 0.16)
                    .position(x: w * 0.5, y: h * 0.53)
                // Rear window.
                Trapezoid(inset: 0.14)
                    .rotation(.degrees(180))
                    .fill(TColor.carGlass)
                    .frame(width: w * 0.66, height: h * 0.1)
                    .position(x: w * 0.5, y: h * 0.78)
                // Tail lights.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(TColor.danger.opacity(0.85))
                        .frame(width: w * 0.18, height: 3)
                        .position(x: w * 0.5 + side * w * 0.24, y: h * 0.975)
                }
            }
        }
        .aspectRatio(0.46, contentMode: .fit)
        .accessibilityHidden(true)
    }
}

struct Trapezoid: Shape {
    let inset: CGFloat
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX + r.width * inset, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX - r.width * inset, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.maxX - r.width * 0.02, y: r.midY))
            p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
            p.addQuadCurve(to: CGPoint(x: r.minX + r.width * inset, y: r.minY), control: CGPoint(x: r.minX + r.width * 0.02, y: r.midY))
            p.closeSubpath()
        }
    }
}

/// Car with a pin on every zone. Always laid out left-to-right: physical sides must not mirror.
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
    }
}
