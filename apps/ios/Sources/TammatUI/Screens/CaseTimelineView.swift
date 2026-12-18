import SwiftUI

/// The driver's view of their case: every step, who confirmed it, and how far it can be trusted.
public struct CaseTimelineView: View {
    public init() {}

    enum Step { case done, current, pending }
    struct Row: Identifiable {
        let id = UUID()
        let title: Phrase
        let when: Phrase
        let step: Step
        let truth: Phrase?
    }

    let rows: [Row] = [
        Row(title: Copy.evReported, when: Phrase(ar: "10:42 ص", en: "10:42 AM"), step: .done, truth: Copy.reported),
        Row(title: Copy.evEvidence, when: Phrase(ar: "10:58 ص", en: "10:58 AM"), step: .done, truth: Copy.verified),
        Row(title: Copy.evSecondDriver, when: Phrase(ar: "11:05 ص", en: "11:05 AM"), step: .done, truth: Copy.verified),
        Row(title: Copy.evAssessor, when: Copy.today, step: .current, truth: nil),
        Row(title: Copy.evDecision, when: Copy.waiting, step: .pending, truth: nil),
        Row(title: Copy.evRepair, when: Copy.waiting, step: .pending, truth: nil),
        Row(title: Copy.evHandover, when: Copy.waiting, step: .pending, truth: nil),
    ]

    public var body: some View {
        ScrollView {
            VStack(spacing: TSpace.m) {
                TopBar(title: Copy.myCase, subtitle: Copy.caseNumber) {
                    CircleButton("ellipsis", label: Copy.more, style: .flat)
                }

                TCard(padding: TSpace.l) {
                    HStack(spacing: TSpace.m) {
                        Text("س").font(TFont.title).foregroundStyle(TColor.ink)
                            .frame(width: 52, height: 52).background(TColor.surfaceSunken, in: Circle())
                        VStack(alignment: .leading, spacing: 2) {
                            T(Copy.assessorName).font(TFont.headline).foregroundStyle(TColor.ink)
                            T(Copy.assessorRole).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                        }
                        Spacer()
                        Tag(text: Copy.underReview, bg: TColor.warningSoft)
                    }
                }

                TCard(padding: TSpace.l) {
                    VStack(alignment: .leading, spacing: 0) {
                        ForEach(Array(rows.enumerated()), id: \.element.id) { i, row in
                            HStack(alignment: .top, spacing: TSpace.m) {
                                VStack(spacing: 0) {
                                    Dot(step: row.step)
                                    if i < rows.count - 1 {
                                        Rectangle().fill(row.step == .done ? TColor.success : TColor.line)
                                            .frame(width: 2, height: 38)
                                    }
                                }
                                VStack(alignment: .leading, spacing: 4) {
                                    T(row.title).font(row.step == .current ? TFont.headline : TFont.body)
                                        .foregroundStyle(row.step == .pending ? TColor.inkTertiary : TColor.ink)
                                    T(row.when).font(TFont.micro).foregroundStyle(TColor.inkTertiary)
                                }
                                Spacer()
                                if let truth = row.truth {
                                    Tag(text: truth, fg: TColor.inkSecondary)
                                }
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, TSpace.l)
            .padding(.bottom, TSpace.xl)
        }
        .scrollIndicators(.hidden)
    }

    struct Dot: View {
        let step: Step
        var body: some View {
            switch step {
            case .done:
                Image(systemName: "checkmark").font(.system(size: 10, weight: .bold)).foregroundStyle(TColor.success)
                    .frame(width: 24, height: 24).background(TColor.successSoft, in: Circle())
            case .current:
                Circle().fill(TColor.action).frame(width: 12, height: 12)
                    .frame(width: 24, height: 24).background(TColor.surfaceSunken, in: Circle())
            case .pending:
                Circle().stroke(TColor.line, lineWidth: 2).frame(width: 14, height: 14).frame(width: 24, height: 24)
            }
        }
    }
}
