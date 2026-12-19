import SwiftUI
import TammatCore
#if canImport(UIKit)
import UIKit
#else
import AppKit
#endif

/// F5 review. Everything the assessor will see, in one place, before anything leaves the phone.
/// Submit stays disabled until every blocker is cleared; the screen says what is left and how to fix it.
public struct ReviewView: View {
    @ObservedObject var model: CaptureModel
    private let onBack: () -> Void
    private let onSubmitted: (SubmittedCase) -> Void
    @State private var failure: SubmissionError?

    public init(model: CaptureModel, onBack: @escaping () -> Void = {}, onSubmitted: @escaping (SubmittedCase) -> Void = { _ in }) {
        self.model = model
        self.onBack = onBack
        self.onSubmitted = onSubmitted
    }

    private var captured: [(ShotTarget, String, Bool)] {
        model.session.plan.compactMap { t in
            if case .captured(let id, let damage)? = model.session.states[t] { return (t, id, damage) }
            return nil
        }
    }

    private var skipped: [(ShotTarget, SkipReason)] {
        model.session.plan.compactMap { t in
            if case .skipped(let r)? = model.session.states[t] { return (t, r) }
            return nil
        }
    }

    private var pending: [ShotTarget] {
        for b in model.blockers { if case .shotsPending(let p) = b { return p } }
        return []
    }

    public var body: some View {
        VStack(spacing: 0) {
            header
            TScroll {
                VStack(alignment: .leading, spacing: TSpace.l) {
                    summary
                    if !pending.isEmpty { pendingCard }
                    photosSection
                    if !skipped.isEmpty { skippedSection }
                    fingerprint
                    confirmRow
                    if let failure { FailureNote(error: failure) }
                }
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.l)
            }
            PrimaryButton(Copy.submitReport, icon: "paperplane.fill", action: submit)
                .disabled(!model.blockers.isEmpty)
                .opacity(model.blockers.isEmpty ? 1 : 0.35)
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.s)
                .animation(.snappy, value: model.blockers.isEmpty)
        }
        .background(TColor.canvas.ignoresSafeArea())
    }

    private func submit() {
        do { onSubmitted(try model.submit()) }
        catch let e as SubmissionError { failure = e }
        catch { failure = nil }
    }

    // MARK: Sections

    private var header: some View {
        VStack(alignment: .leading, spacing: TSpace.xs) {
            CircleButton("chevron.backward", label: Copy.back, style: .flat, action: onBack)
            T(Copy.reviewTitle).font(.system(size: 30, weight: .semibold)).foregroundStyle(TColor.ink)
                .padding(.top, TSpace.s)
            T(Copy.reviewSubtitle).font(TFont.body).foregroundStyle(TColor.inkSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, TSpace.l)
        .padding(.bottom, TSpace.m)
    }

    private var summary: some View {
        TCard {
            HStack(spacing: TSpace.l) {
                // Side pins sit just outside the body; pad so their halos stay inside the card.
                CarCoverageDiagram(statuses: model.coverage)
                    .frame(width: 92, height: 200)
                    .padding(.horizontal, 22)
                    .padding(.vertical, TSpace.s)
                VStack(alignment: .leading, spacing: TSpace.s) {
                    HStack(alignment: .firstTextBaseline, spacing: 4) {
                        Text(verbatim: "\(model.session.capturedCount)")
                            .font(.system(size: 54, weight: .light)).foregroundStyle(TColor.ink)
                        Text(verbatim: "/\(model.session.plan.count)")
                            .font(.system(size: 22, weight: .light)).foregroundStyle(TColor.inkTertiary)
                    }
                    T(Copy.photosTaken).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                    StepBar(total: model.session.plan.count, done: model.session.capturedCount + skipped.count)
                    if !skipped.isEmpty {
                        HStack(spacing: 6) {
                            Text(verbatim: "\(skipped.count)").font(TFont.caption.weight(.semibold))
                            T(Copy.skippedCount).font(TFont.caption)
                        }
                        .foregroundStyle(TColor.inkSecondary)
                    }
                }
                Spacer(minLength: 0)
            }
        }
    }

    private var pendingCard: some View {
        HStack(spacing: TSpace.s) {
            Image(systemName: "exclamationmark.circle.fill").foregroundStyle(TColor.warning)
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(verbatim: "\(pending.count)").font(TFont.body.weight(.semibold))
                    T(Copy.stillNeeded).font(TFont.body.weight(.medium))
                }
                .foregroundStyle(TColor.ink)
                Button(action: onBack) {
                    T(Copy.continueCapture).font(TFont.caption.weight(.semibold)).foregroundStyle(TColor.ink).underline()
                }
                .buttonStyle(PressStyle())
            }
            Spacer(minLength: 0)
        }
        .padding(TSpace.m)
        .background(TColor.warningSoft, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private var photosSection: some View {
        VStack(alignment: .leading, spacing: TSpace.s) {
            SectionTitle(text: Copy.photosSection)
            // Grid, not LazyVGrid: the set is small and fixed, and it renders in snapshots too.
            let rows = stride(from: 0, to: captured.count, by: 3).map { Array(captured[$0..<min($0 + 3, captured.count)]) }
            Grid(horizontalSpacing: TSpace.s, verticalSpacing: TSpace.s) {
                ForEach(rows.indices, id: \.self) { r in
                    GridRow {
                        ForEach(rows[r].indices, id: \.self) { c in
                            let shot = rows[r][c]
                            PhotoTile(target: shot.0, data: model.photos[shot.1], damage: shot.2) { model.retake(shot.0); onBack() }
                        }
                        ForEach(0..<(3 - rows[r].count), id: \.self) { _ in Color.clear.gridCellUnsizedAxes([.horizontal, .vertical]) }
                    }
                }
            }
        }
    }

    private var skippedSection: some View {
        VStack(alignment: .leading, spacing: TSpace.s) {
            SectionTitle(text: Copy.skippedSection)
            TCard(padding: 0) {
                VStack(spacing: 0) {
                    ForEach(Array(skipped.enumerated()), id: \.offset) { i, row in
                        if i > 0 { Divider().overlay(TColor.line).padding(.leading, TSpace.m) }
                        HStack {
                            T(row.0.phrase).font(TFont.body).foregroundStyle(TColor.ink)
                            Spacer()
                            Tag(text: row.1.phrase)
                        }
                        .padding(.horizontal, TSpace.m).padding(.vertical, 14)
                    }
                }
            }
            T(Copy.skippedNote).font(TFont.caption).foregroundStyle(TColor.inkTertiary)
        }
    }

    private var fingerprint: some View {
        let root = EvidenceManifest(caseID: model.caseID, items: Array(model.items.values)).rootHash
        let groups = stride(from: 0, to: 16, by: 4).map { i in
            String(root[root.index(root.startIndex, offsetBy: i)..<root.index(root.startIndex, offsetBy: i + 4)])
        }
        return HStack(alignment: .top, spacing: TSpace.s) {
            Image(systemName: "lock.fill").font(.system(size: 14)).foregroundStyle(TColor.success)
                .frame(width: 32, height: 32).background(TColor.successSoft, in: Circle())
            VStack(alignment: .leading, spacing: 4) {
                T(Copy.fingerprintTitle).font(TFont.body.weight(.medium)).foregroundStyle(TColor.ink)
                Text(verbatim: groups.joined(separator: " "))
                    .font(.system(size: 15, weight: .medium, design: .monospaced)).foregroundStyle(TColor.inkSecondary)
                    .environment(\.layoutDirection, .leftToRight)
                T(Copy.fingerprintBody).font(TFont.caption).foregroundStyle(TColor.inkTertiary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
    }

    private var confirmRow: some View {
        Button { withAnimation(.snappy) { model.confirmed.toggle() } } label: {
            HStack(alignment: .top, spacing: TSpace.m) {
                ZStack {
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(model.confirmed ? TColor.ink : TColor.surface)
                        .overlay(RoundedRectangle(cornerRadius: 8, style: .continuous).stroke(model.confirmed ? .clear : TColor.line, lineWidth: 1.5))
                    if model.confirmed {
                        Image(systemName: "checkmark").font(.system(size: 14, weight: .bold)).foregroundStyle(TColor.onAction)
                    }
                }
                .frame(width: 28, height: 28)
                VStack(alignment: .leading, spacing: 4) {
                    T(Copy.confirmTitle).font(TFont.body.weight(.medium)).foregroundStyle(TColor.ink)
                        .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                    T(Copy.confirmBody).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                        .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }
            .padding(TSpace.m)
            .background(TColor.surface, in: RoundedRectangle(cornerRadius: TRadius.card, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: TRadius.card, style: .continuous).stroke(TColor.line, lineWidth: 1))
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(model.confirmed ? .isSelected : [])
    }
}

// MARK: Submitted

/// What the driver sees after submit: a reference to quote and what happens next.
public struct SubmittedView: View {
    let submitted: SubmittedCase
    private let onDone: () -> Void

    public init(submitted: SubmittedCase, onDone: @escaping () -> Void = {}) {
        self.submitted = submitted
        self.onDone = onDone
    }

    public var body: some View {
        VStack(spacing: 0) {
            TScroll {
                VStack(spacing: TSpace.l) {
                    HaloIcon(symbol: "checkmark", tint: TColor.success, size: 84).padding(.top, TSpace.xl)
                    VStack(spacing: TSpace.xs) {
                        T(Copy.submittedTitle).font(.system(size: 30, weight: .semibold)).foregroundStyle(TColor.ink)
                        T(Copy.submittedBody).font(TFont.body).foregroundStyle(TColor.inkSecondary)
                            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.horizontal, TSpace.l)

                    TCard {
                        VStack(spacing: TSpace.xs) {
                            T(Copy.referenceLabel).font(TFont.caption).foregroundStyle(TColor.inkTertiary)
                            Text(verbatim: submitted.reference)
                                .font(.system(size: 30, weight: .semibold, design: .monospaced)).foregroundStyle(TColor.ink)
                                .textSelection(.enabled)
                            T(Copy.referenceHint).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                    }

                    TCard {
                        VStack(alignment: .leading, spacing: 0) {
                            NextStepRow(title: Copy.stepSubmitted, detail: Copy.now, state: .done, last: false)
                            NextStepRow(title: Copy.stepAssign, detail: nil, state: .current, last: false)
                            NextStepRow(title: Copy.stepReview, detail: nil, state: .pending, last: false)
                            NextStepRow(title: Copy.stepDecision, detail: nil, state: .pending, last: true)
                        }
                    }
                }
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.l)
            }
            PrimaryButton(Copy.done, action: onDone)
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.s)
        }
        .background(TColor.canvas.ignoresSafeArea())
    }
}

private struct NextStepRow: View {
    enum Phase { case done, current, pending }
    let title: Phrase
    let detail: Phrase?
    let state: Phase
    let last: Bool

    var body: some View {
        HStack(alignment: .top, spacing: TSpace.m) {
            VStack(spacing: 0) {
                ZStack {
                    Circle().fill(state == .done ? TColor.success : (state == .current ? TColor.ink : TColor.surfaceSunken))
                        .overlay(Circle().stroke(state == .pending ? TColor.line : .clear, lineWidth: 1.5))
                        .frame(width: 22, height: 22)
                    if state == .done {
                        Image(systemName: "checkmark").font(.system(size: 11, weight: .bold)).foregroundStyle(.white)
                    } else if state == .current {
                        Circle().fill(TColor.surface).frame(width: 8, height: 8)
                    }
                }
                if !last { Rectangle().fill(TColor.line).frame(width: 2, height: 26) }
            }
            T(title).font(TFont.body.weight(state == .pending ? .regular : .medium))
                .foregroundStyle(state == .pending ? TColor.inkTertiary : TColor.ink)
                .padding(.top, 1)
            Spacer()
            if let detail { T(detail).font(TFont.caption).foregroundStyle(TColor.inkTertiary).padding(.top, 2) }
        }
    }
}

// MARK: Parts

private struct SectionTitle: View {
    let text: Phrase
    var body: some View {
        T(text).font(TFont.headline).foregroundStyle(TColor.ink)
    }
}

private struct PhotoTile: View {
    let target: ShotTarget
    let data: Data?
    let damage: Bool
    let onRetake: () -> Void
    @Environment(\.tammatLang) private var lang

    var body: some View {
        RoundedRectangle(cornerRadius: 16, style: .continuous)
            .fill(TColor.surfaceSunken)
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                if let image = data.flatMap(decodedImage) {
                    image.resizable().scaledToFill()
                } else {
                    Image(systemName: "car.side").font(.system(size: 26, weight: .light)).foregroundStyle(TColor.inkTertiary)
                }
            }
            .overlay(alignment: .bottomLeading) {
                T(target.phrase).font(.system(size: 11, weight: .semibold)).foregroundStyle(.white)
                    .lineLimit(2).minimumScaleFactor(0.8).multilineTextAlignment(.leading)
                    .padding(.horizontal, 8).padding(.vertical, 4)
                    .background(.black.opacity(0.45), in: Capsule())
                    .padding(6)
            }
            .overlay(alignment: .topTrailing) {
                Button(action: onRetake) {
                    Image(systemName: "arrow.counterclockwise").font(.system(size: 11, weight: .bold)).foregroundStyle(TColor.ink)
                        .frame(width: 26, height: 26).background(TColor.surface, in: Circle())
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel("\(Copy.retake(lang)) \(target.phrase(lang))")
                .padding(6)
            }
            .overlay(alignment: .topLeading) {
                if damage { Circle().fill(TColor.danger).frame(width: 10, height: 10).padding(10) }
            }
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }

    private func decodedImage(_ data: Data) -> Image? {
        #if canImport(UIKit)
        UIImage(data: data).map { Image(uiImage: $0) }
        #else
        NSImage(data: data).map { Image(nsImage: $0) }
        #endif
    }
}

private struct FailureNote: View {
    let error: SubmissionError
    var body: some View {
        HStack(spacing: TSpace.s) {
            Image(systemName: "xmark.octagon.fill").foregroundStyle(TColor.danger)
            T(Copy.missingPhoto).font(TFont.caption).foregroundStyle(TColor.ink)
        }
        .padding(TSpace.m)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(TColor.dangerSoft, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

extension SkipReason {
    var phrase: Phrase {
        switch self {
        case .unsafe: Copy.skipUnsafe
        case .blocked: Copy.skipBlocked
        case .notApplicable: Copy.skipNA
        }
    }
}
