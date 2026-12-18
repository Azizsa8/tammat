import SwiftUI
import TammatCore

/// F1 safety triage. One question per screen, three answers, an emergency call always one tap away.
/// Runs before sign-in and before the camera: nobody photographs a car while someone is hurt.
public struct SafetyTriageView: View {
    @State private var answers: [TriageQuestion: TriageAnswer]
    private let onClose: () -> Void
    private let onStartCapture: () -> Void

    public init(answers: [TriageQuestion: TriageAnswer] = [:], onClose: @escaping () -> Void = {}, onStartCapture: @escaping () -> Void = {}) {
        _answers = State(initialValue: answers)
        self.onClose = onClose
        self.onStartCapture = onStartCapture
    }

    public var body: some View {
        Group {
            if let q = SafetyTriage.nextQuestion(after: answers) {
                QuestionStep(question: q, index: SafetyTriage.order.firstIndex(of: q) ?? 0, onClose: onClose) { answer in
                    withAnimation(.snappy) { answers[q] = answer }
                }
                .id(q)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
            } else {
                OutcomeStep(outcome: SafetyTriage.outcome(answers), onClose: onClose, onStartCapture: onStartCapture)
                    .transition(.opacity)
            }
        }
        .background(TColor.canvas.ignoresSafeArea())
    }
}

// MARK: Question

private struct QuestionStep: View {
    let question: TriageQuestion
    let index: Int
    let onClose: () -> Void
    let onAnswer: (TriageAnswer) -> Void

    private var content: (Phrase, Phrase, String, Color) {
        switch question {
        case .injury: (Copy.qInjury, Copy.qInjuryHelp, "cross.case", TColor.danger)
        case .fire: (Copy.qFire, Copy.qFireHelp, "flame", TColor.danger)
        case .inTraffic: (Copy.qTraffic, Copy.qTrafficHelp, "road.lanes", TColor.warning)
        case .carsMovable: (Copy.qMovable, Copy.qMovableHelp, "car.side", TColor.ink)
        }
    }

    var body: some View {
        let (title, help, symbol, tint) = content
        VStack(spacing: 0) {
            HStack {
                CircleButton("xmark", label: Copy.close, style: .flat, action: onClose)
                Spacer()
                StepDots(total: SafetyTriage.order.count, current: index)
                Spacer()
                Color.clear.frame(width: TSize.circleButtonSmall, height: TSize.circleButtonSmall)
            }
            .padding(.horizontal, TSpace.l)

            Spacer(minLength: TSpace.l)
            HaloIcon(symbol: symbol, tint: tint)
            Spacer(minLength: TSpace.l)

            VStack(spacing: TSpace.s) {
                T(title).font(.system(size: 28, weight: .semibold)).foregroundStyle(TColor.ink)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                T(help).font(TFont.body).foregroundStyle(TColor.inkSecondary)
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, TSpace.xxl)

            Spacer(minLength: TSpace.xl)

            HStack(spacing: TSpace.s) {
                AnswerCard(label: Copy.yes, symbol: "checkmark") { onAnswer(.yes) }
                AnswerCard(label: Copy.no, symbol: "xmark") { onAnswer(.no) }
            }
            .padding(.horizontal, TSpace.l)
            TextAction(title: Copy.unsure) { onAnswer(.unsure) }
                .padding(.top, TSpace.xs)

            EmergencyStrip().padding(.horizontal, TSpace.l).padding(.top, TSpace.s).padding(.bottom, TSpace.s)
        }
    }
}

private struct AnswerCard: View {
    let label: Phrase
    let symbol: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            VStack(spacing: TSpace.s) {
                Image(systemName: symbol).font(.system(size: 20, weight: .semibold)).foregroundStyle(TColor.inkSecondary)
                    .frame(width: 44, height: 44).background(TColor.surfaceSunken, in: Circle())
                T(label).font(.system(size: 22, weight: .semibold)).foregroundStyle(TColor.ink)
            }
            .frame(maxWidth: .infinity, minHeight: 128)
            .background(TColor.surface, in: RoundedRectangle(cornerRadius: TRadius.card, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: TRadius.card, style: .continuous).stroke(TColor.line, lineWidth: 1))
            .tShadow(TShadows.card)
        }
        .buttonStyle(PressStyle())
    }
}

private struct StepDots: View {
    let total: Int
    let current: Int
    var body: some View {
        HStack(spacing: 6) {
            ForEach(0..<total, id: \.self) { i in
                Capsule().fill(i <= current ? TColor.ink : TColor.line)
                    .frame(width: i == current ? 22 : 7, height: 7)
            }
        }
        .accessibilityElement()
        .accessibilityLabel("\(current + 1) / \(total)")
    }
}

/// Always-visible way out: one tap to call 911, on every triage screen.
private struct EmergencyStrip: View {
    var body: some View {
        HStack {
            Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(TColor.danger)
            T(Copy.inDanger).font(TFont.caption.weight(.medium)).foregroundStyle(TColor.ink)
            Spacer()
            Link(destination: URL(string: "tel:911")!) {
                HStack(spacing: 6) {
                    Image(systemName: "phone.fill").font(.system(size: 13))
                    T(Copy.call911).font(TFont.caption.weight(.semibold))
                }
                .foregroundStyle(.white)
                .padding(.horizontal, TSpace.m).frame(height: 36)
                .background(TColor.danger, in: Capsule())
            }
        }
        .padding(.leading, TSpace.m).padding(.trailing, 6).frame(height: 48)
        .background(TColor.dangerSoft, in: Capsule())
    }
}

// MARK: Outcome

private struct OutcomeStep: View {
    let outcome: TriageOutcome
    let onClose: () -> Void
    let onStartCapture: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                CircleButton("xmark", label: Copy.close, style: .flat, action: onClose)
                Spacer()
            }
            .padding(.horizontal, TSpace.l)

            TScroll {
                VStack(spacing: TSpace.l) {
                    HaloIcon(symbol: outcome.isEmergency ? "phone.fill" : "checkmark.shield",
                             tint: outcome.isEmergency ? TColor.danger : TColor.success, size: 84)
                        .padding(.top, TSpace.m)
                    VStack(spacing: TSpace.xs) {
                        T(outcome.isEmergency ? Copy.emergencyTitle : Copy.safeTitle)
                            .font(.system(size: 28, weight: .semibold)).foregroundStyle(TColor.ink)
                            .multilineTextAlignment(.center)
                        T(outcome.isEmergency ? Copy.emergencyBody : Copy.safeBody)
                            .font(TFont.body).foregroundStyle(TColor.inkSecondary)
                            .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.horizontal, TSpace.l)

                    TCard(padding: 0) {
                        VStack(spacing: 0) {
                            ForEach(Array(outcome.actions.enumerated()), id: \.offset) { i, action in
                                if i > 0 { Divider().overlay(TColor.line).padding(.leading, 64) }
                                ActionRow(number: i + 1, text: phrase(for: action), urgent: action == .callEmergency || action == .leaveVehicle)
                            }
                        }
                    }

                    let others = outcome.services.filter { $0 != .unified }
                    if !others.isEmpty {
                        HStack(spacing: TSpace.s) {
                            ForEach(others, id: \.self) { s in ServiceChip(service: s) }
                        }
                    }
                }
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.l)
            }

            VStack(spacing: TSpace.xs) {
                if outcome.isEmergency {
                    Link(destination: URL(string: "tel:911")!) {
                        PrimaryButtonLabel(title: Copy.call911, icon: "phone.fill", tone: .danger)
                    }
                    .buttonStyle(PressStyle())
                    TextAction(title: Copy.continueLater, action: onStartCapture)
                } else {
                    PrimaryButton(Copy.iAmSafeContinue, icon: "camera", action: onStartCapture)
                }
            }
            .padding(.horizontal, TSpace.l)
            .padding(.bottom, TSpace.s)
        }
    }

    private func phrase(for a: SafetyAction) -> Phrase {
        switch a {
        case .callEmergency: Copy.actCall
        case .leaveVehicle: Copy.actLeave
        case .hazardLights: Copy.actHazard
        case .moveToShoulder: Copy.actShoulder
        case .stayAwayFromTraffic: Copy.actStayAway
        }
    }
}

/// Visual of PrimaryButton for use inside a Link (tel: URLs need Link, not Button).
private struct PrimaryButtonLabel: View {
    let title: Phrase
    let icon: String
    let tone: PrimaryButton.Tone
    var body: some View {
        HStack(spacing: TSpace.xs) {
            Image(systemName: icon).font(.system(size: 17, weight: .semibold))
            T(title).font(TFont.headline)
        }
        .foregroundStyle(.white)
        .frame(maxWidth: .infinity, minHeight: TSize.primaryButton)
        .background(LinearGradient(colors: [TColor.danger.opacity(0.88), TColor.danger], startPoint: .top, endPoint: .bottom), in: Capsule())
        .overlay(Capsule().stroke(LinearGradient(colors: [Color.white.opacity(0.28), .clear], startPoint: .top, endPoint: .center), lineWidth: 1))
        .shadow(color: TColor.danger.opacity(0.25), radius: 20, y: 12)
    }
}

private struct ActionRow: View {
    let number: Int
    let text: Phrase
    let urgent: Bool
    var body: some View {
        HStack(spacing: TSpace.m) {
            Text("\(number)").font(TFont.headline.monospacedDigit())
                .foregroundStyle(urgent ? .white : TColor.ink)
                .frame(width: 34, height: 34)
                .background(urgent ? TColor.danger : TColor.surfaceSunken, in: Circle())
            T(text).font(TFont.body).foregroundStyle(TColor.ink).fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(TSpace.m)
    }
}

private struct ServiceChip: View {
    let service: EmergencyService
    private var label: Phrase {
        switch service {
        case .ambulance: Copy.ambulance
        case .civilDefense: Copy.civilDefense
        case .traffic: Copy.trafficPolice
        case .unified: Copy.call911
        }
    }
    var body: some View {
        Link(destination: URL(string: "tel:\(service.rawValue)")!) {
            HStack(spacing: 6) {
                Image(systemName: "phone").font(.system(size: 13))
                T(label).font(TFont.caption.weight(.medium))
            }
            .foregroundStyle(TColor.ink)
            .padding(.horizontal, TSpace.m).frame(height: 40)
            .background(TColor.surface, in: Capsule())
            .overlay(Capsule().stroke(TColor.line, lineWidth: 1))
        }
    }
}
