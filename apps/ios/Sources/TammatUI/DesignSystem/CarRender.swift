import SwiftUI

// Vector car renders. Every surface is shaded from material tokens (paint, glass, rim) so the car
// reads as a solid object, stays sharp at any size, follows dark mode, and renders in CI snapshots.

// MARK: - Top-down car

/// Body outline seen from above, nose at the top. Wider at the wheel arches, tapered at nose and tail.
struct CarTopBodyShape: Shape {
    func path(in r: CGRect) -> Path {
        let w = r.width, h = r.height
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.minX + x * w, y: r.minY + y * h) }
        var path = Path()
        path.move(to: p(0.5, 0.0))
        // Right side, nose to tail.
        path.addCurve(to: p(0.90, 0.06), control1: p(0.72, 0.0), control2: p(0.86, 0.02))
        path.addCurve(to: p(0.99, 0.22), control1: p(0.96, 0.10), control2: p(0.99, 0.16))
        path.addCurve(to: p(0.94, 0.48), control1: p(0.99, 0.32), control2: p(0.94, 0.40))
        path.addCurve(to: p(0.99, 0.76), control1: p(0.94, 0.58), control2: p(0.99, 0.68))
        path.addCurve(to: p(0.90, 0.95), control1: p(0.99, 0.86), control2: p(0.96, 0.92))
        path.addCurve(to: p(0.5, 1.0), control1: p(0.84, 0.99), control2: p(0.70, 1.0))
        // Left side, mirrored.
        path.addCurve(to: p(0.10, 0.95), control1: p(0.30, 1.0), control2: p(0.16, 0.99))
        path.addCurve(to: p(0.01, 0.76), control1: p(0.04, 0.92), control2: p(0.01, 0.86))
        path.addCurve(to: p(0.06, 0.48), control1: p(0.01, 0.68), control2: p(0.06, 0.58))
        path.addCurve(to: p(0.01, 0.22), control1: p(0.06, 0.40), control2: p(0.01, 0.32))
        path.addCurve(to: p(0.10, 0.06), control1: p(0.01, 0.16), control2: p(0.04, 0.10))
        path.addCurve(to: p(0.5, 0.0), control1: p(0.14, 0.02), control2: p(0.28, 0.0))
        path.closeSubpath()
        return path
    }
}

/// Glass panel with curved top and bottom edges.
struct GlassShape: Shape {
    var topInset: CGFloat = 0.16
    var bow: CGFloat = 0.18
    func path(in r: CGRect) -> Path {
        let w = r.width, h = r.height
        var p = Path()
        p.move(to: CGPoint(x: r.minX + w * topInset, y: r.minY + h * bow))
        p.addQuadCurve(to: CGPoint(x: r.maxX - w * topInset, y: r.minY + h * bow), control: CGPoint(x: r.midX, y: r.minY - h * bow * 0.6))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.maxX - w * 0.03, y: r.midY))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.maxY), control: CGPoint(x: r.midX, y: r.maxY - h * bow))
        p.addQuadCurve(to: CGPoint(x: r.minX + w * topInset, y: r.minY + h * bow), control: CGPoint(x: r.minX + w * 0.03, y: r.midY))
        p.closeSubpath()
        return p
    }
}

public struct CarTopView: View {
    public init() {}

    private var paint: LinearGradient {
        // Darker at the flanks, lighter along the spine: reads as a curved roof and hood.
        LinearGradient(stops: [
            .init(color: TColor.paintLo, location: 0.0),
            .init(color: TColor.paintMid, location: 0.18),
            .init(color: TColor.paintHi, location: 0.5),
            .init(color: TColor.paintMid, location: 0.82),
            .init(color: TColor.paintLo, location: 1.0),
        ], startPoint: .leading, endPoint: .trailing)
    }

    private var glass: LinearGradient {
        LinearGradient(colors: [TColor.glassHi, TColor.glassLo], startPoint: .top, endPoint: .bottom)
    }

    public var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                // Ground contact shadow.
                CarTopBodyShape()
                    .fill(Color.black.opacity(0.28))
                    .blur(radius: w * 0.06)
                    .offset(y: h * 0.015)

                // Tyres peeking out from under the arches.
                ForEach([0.215, 0.775], id: \.self) { y in
                    ForEach([-1.0, 1.0], id: \.self) { side in
                        RoundedRectangle(cornerRadius: w * 0.03, style: .continuous)
                            .fill(LinearGradient(colors: [TColor.tire, Color(white: 0.22), TColor.tire], startPoint: .leading, endPoint: .trailing))
                            .frame(width: w * 0.085, height: h * 0.14)
                            .position(x: w * (0.5 + side * 0.475), y: h * y)
                    }
                }

                // Mirrors.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule()
                        .fill(paint)
                        .frame(width: w * 0.15, height: h * 0.032)
                        .rotationEffect(.degrees(side * 8))
                        .position(x: w * (0.5 + side * 0.52), y: h * 0.335)
                }

                // Body.
                CarTopBodyShape().fill(paint)
                CarTopBodyShape()
                    .fill(LinearGradient(colors: [Color.white.opacity(0.10), .clear, Color.black.opacity(0.25)],
                                         startPoint: .top, endPoint: .bottom))
                // Rim light along the edge so the silhouette holds on dark backgrounds.
                CarTopBodyShape().stroke(Color.white.opacity(0.10), lineWidth: max(1, w * 0.006))

                // Hood: reflection strip and creases.
                Capsule().fill(Color.white.opacity(0.10)).frame(width: w * 0.16, height: h * 0.2)
                    .blur(radius: w * 0.03).position(x: w * 0.5, y: h * 0.13)
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(Color.white.opacity(0.08)).frame(width: max(1, w * 0.006), height: h * 0.17)
                        .position(x: w * (0.5 + side * 0.2), y: h * 0.14)
                }

                // Windshield.
                GlassShape(topInset: 0.12, bow: 0.22)
                    .fill(glass)
                    .frame(width: w * 0.76, height: h * 0.15)
                    .position(x: w * 0.5, y: h * 0.335)
                GlassShape(topInset: 0.12, bow: 0.22)
                    .fill(LinearGradient(colors: [Color.white.opacity(0.22), .clear], startPoint: .topLeading, endPoint: .center))
                    .frame(width: w * 0.76, height: h * 0.15)
                    .position(x: w * 0.5, y: h * 0.335)

                // Side windows.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(glass)
                        .frame(width: w * 0.06, height: h * 0.32)
                        .position(x: w * (0.5 + side * 0.33), y: h * 0.56)
                }

                // Roof with panoramic glass.
                RoundedRectangle(cornerRadius: w * 0.12, style: .continuous)
                    .fill(paint)
                    .frame(width: w * 0.6, height: h * 0.34)
                    .position(x: w * 0.5, y: h * 0.565)
                RoundedRectangle(cornerRadius: w * 0.08, style: .continuous)
                    .fill(LinearGradient(colors: [TColor.glassLo, TColor.glassHi.opacity(0.7), TColor.glassLo], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 0.46, height: h * 0.24)
                    .position(x: w * 0.5, y: h * 0.55)
                RoundedRectangle(cornerRadius: w * 0.08, style: .continuous)
                    .stroke(Color.white.opacity(0.10), lineWidth: 1)
                    .frame(width: w * 0.46, height: h * 0.24)
                    .position(x: w * 0.5, y: h * 0.55)
                Capsule().fill(Color.white.opacity(0.14)).frame(width: w * 0.05, height: h * 0.2)
                    .rotationEffect(.degrees(12)).blur(radius: 1).position(x: w * 0.42, y: h * 0.55)

                // Rear window.
                GlassShape(topInset: 0.12, bow: 0.22)
                    .rotation(.degrees(180))
                    .fill(glass)
                    .frame(width: w * 0.66, height: h * 0.09)
                    .position(x: w * 0.5, y: h * 0.79)

                // Headlights: thin LED blades with a soft glow.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    Capsule().fill(TColor.led)
                        .frame(width: w * 0.15, height: max(2, h * 0.007))
                        .rotationEffect(.degrees(side * -10))
                        .shadow(color: TColor.led.opacity(0.9), radius: w * 0.02)
                        .position(x: w * (0.5 + side * 0.24), y: h * 0.06)
                }
                // Tail light bar across the rear.
                Capsule().fill(TColor.tail)
                    .frame(width: w * 0.62, height: max(2, h * 0.008))
                    .shadow(color: TColor.tail.opacity(0.8), radius: w * 0.025)
                    .position(x: w * 0.5, y: h * 0.975)
            }
        }
        .aspectRatio(0.46, contentMode: .fit)
        .accessibilityHidden(true)
    }
}

// MARK: - Side-profile car

/// Saloon silhouette in a 100 x 40 unit box, nose on the leading (left) edge.
struct CarSideBodyShape: Shape {
    func path(in r: CGRect) -> Path {
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.minX + x / 100 * r.width, y: r.minY + y / 40 * r.height) }
        var path = Path()
        path.move(to: p(3, 31))
        path.addCurve(to: p(4, 21.5), control1: p(1.5, 28), control2: p(2, 23))
        path.addCurve(to: p(14, 18), control1: p(6, 19.5), control2: p(10, 18.5))
        path.addLine(to: p(34, 16.5))
        path.addCurve(to: p(50, 6.5), control1: p(40, 13), control2: p(45, 8))
        path.addCurve(to: p(74, 6.8), control1: p(58, 5.2), control2: p(68, 5.4))
        path.addCurve(to: p(91, 15.5), control1: p(80, 8.5), control2: p(86, 12.5))
        path.addCurve(to: p(98, 18.5), control1: p(94, 16), control2: p(97, 16.8))
        path.addCurve(to: p(97.5, 30.5), control1: p(99, 22), control2: p(99, 28))
        path.addLine(to: p(89, 31))
        // Rear wheel arch.
        path.addCurve(to: p(68, 31), control1: p(88, 22), control2: p(69, 22))
        path.addLine(to: p(32, 31))
        // Front wheel arch.
        path.addCurve(to: p(11, 31), control1: p(31, 22), control2: p(12, 22))
        path.closeSubpath()
        return path
    }
}

struct CarSideGlassShape: Shape {
    func path(in r: CGRect) -> Path {
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.minX + x / 100 * r.width, y: r.minY + y / 40 * r.height) }
        var path = Path()
        path.move(to: p(37, 16.2))
        path.addCurve(to: p(51, 8.2), control1: p(42, 12.5), control2: p(46, 9))
        path.addCurve(to: p(73, 8.4), control1: p(58, 7.3), control2: p(67, 7.4))
        path.addCurve(to: p(86, 15.4), control1: p(78, 9.6), control2: p(83, 12.8))
        path.closeSubpath()
        return path
    }
}

struct Wheel: View {
    var body: some View {
        GeometryReader { g in
            let d = min(g.size.width, g.size.height)
            ZStack {
                Circle().fill(TColor.tire)
                Circle().stroke(Color.white.opacity(0.06), lineWidth: d * 0.03).padding(d * 0.04)
                Circle().fill(RadialGradient(colors: [TColor.rim, TColor.rimShade], center: .topLeading, startRadius: 0, endRadius: d * 0.6))
                    .padding(d * 0.17)
                ForEach(0..<5, id: \.self) { i in
                    Capsule().fill(TColor.tire.opacity(0.75))
                        .frame(width: d * 0.09, height: d * 0.28)
                        .offset(y: -d * 0.17)
                        .rotationEffect(.degrees(Double(i) * 72 + 36))
                }
                Circle().fill(TColor.rimShade).frame(width: d * 0.16, height: d * 0.16)
                Circle().stroke(Color.white.opacity(0.35), lineWidth: 1).frame(width: d * 0.16, height: d * 0.16)
            }
            .frame(width: d, height: d)
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// The driver's car, side-on, as the Home hero.
public struct CarSideView: View {
    public init() {}
    public var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let u = w / 100
            ZStack {
                // Ground shadow.
                Ellipse().fill(Color.black.opacity(0.32))
                    .frame(width: w * 0.92, height: h * 0.1)
                    .blur(radius: u * 2.2)
                    .position(x: w * 0.5, y: h * 0.8)

                // Body with vertical paint falloff.
                CarSideBodyShape()
                    .fill(LinearGradient(stops: [
                        .init(color: TColor.paintHi, location: 0.15),
                        .init(color: TColor.paintMid, location: 0.5),
                        .init(color: TColor.paintLo, location: 0.85),
                    ], startPoint: .top, endPoint: .bottom))
                CarSideBodyShape().stroke(Color.white.opacity(0.10), lineWidth: 1)

                // Shoulder highlight line.
                Path { p in
                    p.move(to: CGPoint(x: 6 * u, y: h * 20.5 / 40))
                    p.addCurve(to: CGPoint(x: 96 * u, y: h * 19.5 / 40),
                               control1: CGPoint(x: 40 * u, y: h * 18.6 / 40), control2: CGPoint(x: 70 * u, y: h * 18.4 / 40))
                }
                .stroke(Color.white.opacity(0.22), lineWidth: max(1, u * 0.25))
                // Sill shadow.
                Path { p in
                    p.move(to: CGPoint(x: 33 * u, y: h * 28.5 / 40))
                    p.addLine(to: CGPoint(x: 67 * u, y: h * 28.5 / 40))
                }
                .stroke(Color.black.opacity(0.35), lineWidth: max(1, u * 0.6))

                // Greenhouse.
                CarSideGlassShape()
                    .fill(LinearGradient(colors: [TColor.glassHi, TColor.glassLo], startPoint: .top, endPoint: .bottom))
                CarSideGlassShape()
                    .fill(LinearGradient(colors: [Color.white.opacity(0.22), .clear], startPoint: .topLeading, endPoint: .center))
                // B-pillar.
                Rectangle().fill(TColor.paintLo)
                    .frame(width: u * 1.4, height: h * 8.2 / 40)
                    .position(x: 62 * u, y: h * 12.2 / 40)
                // Door seams and handle.
                ForEach([44.0, 62.0], id: \.self) { x in
                    Rectangle().fill(Color.black.opacity(0.35)).frame(width: 1, height: h * 11 / 40)
                        .position(x: x * u, y: h * 22.5 / 40)
                }
                Capsule().fill(Color.white.opacity(0.18)).frame(width: u * 3.5, height: max(1.5, u * 0.5))
                    .position(x: 55 * u, y: h * 20.6 / 40)
                // Mirror.
                Capsule().fill(TColor.paintMid).frame(width: u * 4, height: u * 1.6)
                    .position(x: 36.5 * u, y: h * 15.6 / 40)

                // Lights.
                Capsule().fill(TColor.led)
                    .frame(width: u * 6, height: max(1.5, u * 0.6))
                    .shadow(color: TColor.led, radius: u * 1.2)
                    .position(x: 7 * u, y: h * 21.4 / 40)
                Capsule().fill(TColor.tail)
                    .frame(width: u * 4, height: max(1.5, u * 0.7))
                    .shadow(color: TColor.tail, radius: u * 1.2)
                    .position(x: 96 * u, y: h * 19.6 / 40)

                // Wheels.
                ForEach([21.5, 78.5], id: \.self) { x in
                    Wheel().frame(width: u * 16, height: u * 16).position(x: x * u, y: h * 30.5 / 40)
                }
            }
        }
        .aspectRatio(100.0 / 40.0, contentMode: .fit)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }
}

// MARK: - 3D tilt

/// Lets the user tilt the car in 3D by dragging; springs back on release.
public struct Tiltable: ViewModifier {
    @State private var drag: CGSize = .zero
    let maxAngle: Double
    public func body(content: Content) -> some View {
        content
            .rotation3DEffect(.degrees(Double(-drag.height) / 6), axis: (x: 1, y: 0, z: 0), perspective: 0.6)
            .rotation3DEffect(.degrees(Double(drag.width) / 6), axis: (x: 0, y: 1, z: 0), perspective: 0.6)
            .gesture(
                DragGesture()
                    .onChanged { v in
                        let limit = maxAngle * 6
                        drag = CGSize(width: max(-limit, min(limit, v.translation.width)),
                                      height: max(-limit, min(limit, v.translation.height)))
                    }
                    .onEnded { _ in withAnimation(.spring(response: 0.5, dampingFraction: 0.6)) { drag = .zero } }
            )
    }
}

public extension View {
    func tiltable(max: Double = 22) -> some View { modifier(Tiltable(maxAngle: max)) }
}
