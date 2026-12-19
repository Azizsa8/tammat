import SwiftUI
import TammatCore

extension ShotTarget {
    var phrase: Phrase {
        switch self {
        case .front: Copy.shotFront
        case .frontRight: Copy.shotFrontRight
        case .right: Copy.shotRight
        case .rearRight: Copy.shotRearRight
        case .rear: Copy.shotRear
        case .rearLeft: Copy.shotRearLeft
        case .left: Copy.shotLeft
        case .frontLeft: Copy.shotFrontLeft
        case .roof: Copy.shotRoof
        case .damageCloseUp: Copy.shotDamage
        case .plate: Copy.shotPlate
        case .otherPlate: Copy.shotOtherPlate
        case .scene: Copy.shotScene
        }
    }

    /// Where on the car the driver should stand, for the mini map. Nil for close-ups and documents.
    var zone: CarZone? {
        switch self {
        case .front: .front
        case .frontRight: .frontRight
        case .right: .right
        case .rearRight: .rearRight
        case .rear: .rear
        case .rearLeft: .rearLeft
        case .left: .left
        case .frontLeft: .frontLeft
        case .roof: .roof
        default: nil
        }
    }
}

/// Screen state, shared by the live camera and by previews/snapshots.
public final class CaptureModel: ObservableObject {
    /// Local draft ID until the server issues one. Lives only on the phone.
    public let caseID: String
    @Published public var session: CaptureSession
    /// Every photo saved for this report, retakes included, by evidence ID.
    @Published public private(set) var items: [String: EvidenceItem] = [:]
    /// Image bytes for thumbnails, by evidence ID. Already on disk; this is a display cache.
    @Published public private(set) var photos: [String: Data] = [:]
    @Published public var lastPhoto: Data?
    @Published public var askSkipReason = false
    @Published public var confirmed = false
    @Published var flashOn = false

    public init(caseID: String = UUID().uuidString, session: CaptureSession = CaptureSession(),
                items: [EvidenceItem] = [], photos: [String: Data] = [:]) {
        self.caseID = caseID
        self.session = session
        self.items = Dictionary(uniqueKeysWithValues: items.map { ($0.id, $0) })
        self.photos = photos
    }

    func didCapture(_ data: Data) {
        guard let target = session.next, let item = EvidenceStore.save(data, target: target) else { return }
        lastPhoto = data
        items[item.id] = item
        photos[item.id] = data
        withAnimation(.snappy) { session.record(target, evidenceID: item.id) }
    }

    /// Reopens a shot for a retake. The earlier photo stays in `items`, so it is still in the manifest.
    public func retake(_ target: ShotTarget) {
        withAnimation(.snappy) { session.reopen(target) }
        confirmed = false
    }

    public var blockers: [SubmissionBlocker] { Submission.blockers(session: session, confirmed: confirmed) }

    public func submit() throws -> SubmittedCase {
        try Submission.submit(caseID: caseID, session: session, items: Array(items.values), confirmed: confirmed)
    }

    func skip(_ reason: SkipReason) {
        guard let target = session.next else { return }
        withAnimation(.snappy) { session.skip(target, reason: reason) }
        askSkipReason = false
    }

    var coverage: [CarZone: ZoneStatus] {
        var map: [CarZone: ZoneStatus] = [:]
        for t in session.plan {
            guard let z = t.zone else { continue }
            switch session.states[t] {
            case .captured(_, let damage)?: map[z] = damage ? .damage : .captured
            default: map[z] = .remaining
            }
        }
        return map
    }
}

/// F4 guided capture. Full-screen camera; the shutter only enables on a sharp, well-lit frame.
public struct CaptureView: View {
    @ObservedObject var model: CaptureModel
    /// Injected for previews and CI snapshots, where there is no camera.
    private let previewQuality: FrameQuality?
    private let onClose: () -> Void
    private let onReview: () -> Void
    @Environment(\.tammatLang) private var lang
    #if os(iOS)
    @StateObject private var camera = CameraController()
    #endif

    public init(model: CaptureModel, previewQuality: FrameQuality? = nil,
                onClose: @escaping () -> Void = {}, onReview: @escaping () -> Void = {}) {
        self.model = model
        self.previewQuality = previewQuality
        self.onClose = onClose
        self.onReview = onReview
    }

    private var quality: FrameQuality? {
        #if os(iOS)
        previewQuality ?? camera.quality
        #else
        previewQuality
        #endif
    }

    public var body: some View {
        ZStack {
            viewfinder.ignoresSafeArea()
            // Legibility scrims, top and bottom only.
            VStack {
                LinearGradient(colors: [.black.opacity(0.55), .clear], startPoint: .top, endPoint: .bottom).frame(height: 190)
                Spacer()
                LinearGradient(colors: [.clear, .black.opacity(0.7)], startPoint: .top, endPoint: .bottom).frame(height: 300)
            }
            .ignoresSafeArea()
            .allowsHitTesting(false)

            VStack(spacing: TSpace.m) {
                topBar
                if let q = quality { QualityChips(quality: q) }
                Spacer()
                GuideFrame(ok: quality?.isAcceptable ?? false)
                T(Copy.fitWholeCar).font(TFont.caption.weight(.medium)).foregroundStyle(.white.opacity(0.9))
                    .padding(.horizontal, TSpace.m).frame(height: 32)
                    .background(.black.opacity(0.35), in: Capsule())
                Spacer()
                bottomBar
            }
            .padding(.horizontal, TSpace.l)
            .padding(.bottom, TSpace.s)
        }
        .environment(\.colorScheme, .dark)
        .confirmationDialog(Copy.skipWhy(lang), isPresented: $model.askSkipReason, titleVisibility: .visible) {
            Button(Copy.skipUnsafe(lang)) { model.skip(.unsafe) }
            Button(Copy.skipBlocked(lang)) { model.skip(.blocked) }
            Button(Copy.skipNA(lang)) { model.skip(.notApplicable) }
        }
        #if os(iOS)
        .onAppear {
            camera.onPhoto = { model.didCapture($0) }
            if previewQuality == nil { camera.start() }
        }
        .onDisappear { camera.stop() }
        #endif
    }

    @ViewBuilder private var viewfinder: some View {
        #if os(iOS)
        if previewQuality == nil {
            if camera.access == .denied {
                CameraDenied()
            } else {
                CameraPreview(session: camera.session)
            }
        } else {
            SimulatedScene()
        }
        #else
        SimulatedScene()
        #endif
    }

    private var topBar: some View {
        HStack {
            GlassCircle(symbol: "xmark", label: Copy.close, action: onClose)
            Spacer()
            if let next = model.session.next {
                HStack(spacing: TSpace.xs) {
                    Text(verbatim: "\(model.session.capturedCount + 1)/\(model.session.plan.count)")
                        .font(TFont.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.white.opacity(0.7))
                    T(next.phrase).font(TFont.headline).foregroundStyle(.white)
                }
                .padding(.horizontal, TSpace.m).frame(height: 40)
                .background(.black.opacity(0.4), in: Capsule())
            } else {
                T(Copy.allDone).font(TFont.headline).foregroundStyle(.white)
            }
            Spacer()
            GlassCircle(symbol: model.flashOn ? "bolt.fill" : "bolt.slash", label: Copy.flash) {
                #if os(iOS)
                camera.toggleTorch(); model.flashOn = camera.torchOn
                #else
                model.flashOn.toggle()
                #endif
            }
        }
    }

    private var bottomBar: some View {
        HStack(alignment: .center) {
            // Where to stand, on a mini car.
            MiniCoverage(statuses: model.coverage, current: model.session.next?.zone)
                .frame(width: 64, height: 86)
                .frame(maxWidth: .infinity, alignment: .leading)

            Shutter(enabled: (quality?.isAcceptable ?? false) && model.session.next != nil) {
                #if os(iOS)
                camera.capture()
                #endif
            }

            Group {
                if model.session.isComplete {
                    // Every required shot is resolved: the way forward is review, optional shots stay open.
                    Button(action: onReview) {
                        HStack(spacing: 6) {
                            T(Copy.review).font(TFont.body.weight(.semibold))
                            Image(systemName: "chevron.forward").font(.system(size: 13, weight: .bold))
                        }
                        .foregroundStyle(.black)
                        .padding(.horizontal, TSpace.m).frame(height: 40)
                        .background(Color.white, in: Capsule())
                    }
                } else {
                    Button { model.askSkipReason = true } label: {
                        T(Copy.skip).font(TFont.body.weight(.medium)).foregroundStyle(.white)
                            .padding(.horizontal, TSpace.m).frame(height: 40)
                            .background(.black.opacity(0.35), in: Capsule())
                    }
                    .disabled(model.session.next == nil)
                }
            }
            .buttonStyle(PressStyle())
            .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }
}

// MARK: Parts

private struct GlassCircle: View {
    let symbol: String
    let label: Phrase
    let action: () -> Void
    @Environment(\.tammatLang) private var lang
    var body: some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 16, weight: .semibold)).foregroundStyle(.white)
                .frame(width: 44, height: 44)
                .background(.black.opacity(0.4), in: Circle())
                .overlay(Circle().stroke(.white.opacity(0.18), lineWidth: 1))
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label(lang))
    }
}

/// Live verdicts on the frame. Green when fine, amber with the fix when not.
private struct QualityChips: View {
    let quality: FrameQuality
    var body: some View {
        HStack(spacing: TSpace.xs) {
            chip(ok: quality.isSharp, text: quality.isSharp ? Copy.sharp : Copy.blurry,
                 symbol: quality.isSharp ? "checkmark" : "hand.raised")
            chip(ok: quality.light == .ok,
                 text: quality.light == .ok ? Copy.lightOK : (quality.light == .tooDark ? Copy.tooDark : Copy.tooBright),
                 symbol: quality.light == .ok ? "sun.max" : "exclamationmark")
        }
    }
    private func chip(ok: Bool, text: Phrase, symbol: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: symbol).font(.system(size: 11, weight: .bold))
            T(text).font(TFont.caption.weight(.semibold))
        }
        .foregroundStyle(ok ? TColor.success : TColor.warning)
        .padding(.horizontal, TSpace.s).frame(height: 30)
        .background(.black.opacity(0.45), in: Capsule())
        .overlay(Capsule().stroke((ok ? TColor.success : TColor.warning).opacity(0.5), lineWidth: 1))
    }
}

/// Corner brackets the car should fill. Turns green when the frame is good enough to keep.
private struct GuideFrame: View {
    static let corners: [Alignment] = [.topLeading, .topTrailing, .bottomTrailing, .bottomLeading]
    let ok: Bool
    var body: some View {
        let color = ok ? TColor.success : Color.white.opacity(0.85)
        ZStack {
            ForEach(0..<4, id: \.self) { i in
                CornerBracket()
                    .stroke(color, style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
                    .frame(width: 44, height: 44)
                    .rotationEffect(.degrees(Double(i) * 90))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: Self.corners[i])
            }
        }
        .frame(height: 260)
        .environment(\.layoutDirection, .leftToRight)
        .animation(.snappy, value: ok)
    }
}

private struct CornerBracket: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + 14))
        p.addQuadCurve(to: CGPoint(x: r.minX + 14, y: r.minY), control: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        return p
    }
}

private struct Shutter: View {
    let enabled: Bool
    let action: () -> Void
    @Environment(\.tammatLang) private var lang
    var body: some View {
        Button(action: action) {
            ZStack {
                Circle().stroke(.white.opacity(enabled ? 1 : 0.4), lineWidth: 5).frame(width: 82, height: 82)
                Circle().fill(enabled ? Color.white : Color.white.opacity(0.25)).frame(width: 66, height: 66)
            }
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
        .accessibilityLabel(Copy.shutter(lang))
    }
}

/// Mini top-down car with the current position pulsing.
private struct MiniCoverage: View {
    let statuses: [CarZone: ZoneStatus]
    let current: CarZone?
    var body: some View {
        CarTopView()
            .overlay {
                GeometryReader { g in
                    ForEach(CarZone.allCases, id: \.self) { z in
                        let s = statuses[z] ?? .remaining
                        Circle()
                            .fill(z == current ? Color.white : (s == .captured ? TColor.success : (s == .damage ? TColor.danger : Color.white.opacity(0.35))))
                            .frame(width: z == current ? 12 : 7, height: z == current ? 12 : 7)
                            .overlay(Circle().stroke(z == current ? TColor.success : .clear, lineWidth: 3).frame(width: 20, height: 20))
                            .position(x: g.size.width * z.anchor.x, y: g.size.height * z.anchor.y)
                    }
                }
            }
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
    }
}

/// Stand-in viewfinder for previews and CI: a car in a car park at dusk.
private struct SimulatedScene: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(white: 0.30), Color(white: 0.16), Color(white: 0.10)], startPoint: .top, endPoint: .bottom)
            VStack {
                Spacer()
                CarSideView().frame(height: 190).padding(.horizontal, -30).opacity(0.95)
                Rectangle().fill(Color(white: 0.08)).frame(height: 260)
            }
        }
        .environment(\.colorScheme, .light)
    }
}

private struct CameraDenied: View {
    var body: some View {
        ZStack {
            Color.black
            VStack(spacing: TSpace.m) {
                Image(systemName: "camera.badge.ellipsis").font(.system(size: 44)).foregroundStyle(.white.opacity(0.8))
                T(Copy.cameraDenied).font(TFont.body).foregroundStyle(.white).multilineTextAlignment(.center)
                    .padding(.horizontal, TSpace.xxl)
            }
        }
    }
}
