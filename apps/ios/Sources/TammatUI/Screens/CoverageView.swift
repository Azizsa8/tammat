import SwiftUI

/// Damage documentation: which angles are captured, which are left. Mirrors the reference's safety screen.
public struct CoverageView: View {
    @State private var chip = 0
    let statuses: [CarZone: ZoneStatus]

    public init(statuses: [CarZone: ZoneStatus] = CoverageView.sample) { self.statuses = statuses }

    public static let sample: [CarZone: ZoneStatus] = [
        .front: .damage, .frontLeft: .captured, .frontRight: .damage, .left: .captured,
        .right: .captured, .roof: .remaining, .rearLeft: .remaining, .rearRight: .captured, .rear: .remaining,
    ]

    public var body: some View {
        VStack(spacing: TSpace.l) {
            TopBar(title: Copy.documentDamage, subtitle: Copy.caseNumber) {
                CircleButton("ellipsis", label: Copy.more, style: .flat)
            }
            ChipGroup(items: [Copy.angles, Copy.damage, Copy.papers], selected: $chip)

            CarCoverageDiagram(statuses: statuses)
                .frame(maxHeight: .infinity)
                .padding(.horizontal, 70)
                .padding(.vertical, TSpace.s)

            TCard(padding: TSpace.l) {
                VStack(alignment: .leading, spacing: TSpace.s) {
                    T(Copy.coverageCount).font(TFont.title).foregroundStyle(TColor.ink)
                    T(Copy.coverageHint).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                    StepBar(total: 9, done: 6)
                    HStack(spacing: TSpace.m) {
                        Legend(color: TColor.success, text: Copy.legendDone)
                        Legend(color: TColor.danger, text: Copy.legendDamage)
                        Legend(color: TColor.inkTertiary, text: Copy.legendLeft)
                    }
                    PrimaryButton(Copy.captureNext, icon: "camera").padding(.top, TSpace.xs)
                    HStack(spacing: 6) {
                        Image(systemName: "lock").font(.system(size: 11))
                        T(Copy.savedOnPhone).font(TFont.micro)
                    }
                    .foregroundStyle(TColor.inkTertiary)
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(.horizontal, TSpace.m)
            .padding(.bottom, TSpace.s)
        }
    }
}

struct Legend: View {
    let color: Color
    let text: Phrase
    var body: some View {
        HStack(spacing: 6) {
            Circle().fill(color).frame(width: 8, height: 8)
            T(text).font(TFont.micro).foregroundStyle(TColor.inkSecondary)
        }
    }
}
