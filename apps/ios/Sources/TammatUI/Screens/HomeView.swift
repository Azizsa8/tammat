import SwiftUI

/// Driver home: their car, the open case and what happens next. One primary action: report.
public struct HomeView: View {
    public init() {}
    public var body: some View {
        ScrollView {
            VStack(spacing: TSpace.m) {
                TopBar(title: Copy.vehicleName, subtitle: Copy.plate) {
                    HStack(spacing: TSpace.xs) {
                        CircleButton("bell", label: Copy.notifications, style: .flat, badge: true)
                        Avatar()
                    }
                }

                // Hero: the driver's car, side-on, resting on a soft floor shadow.
                ZStack {
                    Ellipse().fill(Color.black.opacity(0.10)).frame(width: 260, height: 26).blur(radius: 12).offset(y: 52)
                    CarTopView().frame(height: 300).rotationEffect(.degrees(-90))
                }
                .frame(height: 170)
                .environment(\.layoutDirection, .leftToRight)

                HStack(alignment: .top, spacing: TSpace.s) {
                    TCard {
                        VStack(alignment: .leading, spacing: TSpace.s) {
                            HStack {
                                T(Copy.activeCase).font(TFont.headline).foregroundStyle(TColor.ink)
                                Spacer()
                                Tag(text: Copy.underReview, fg: TColor.ink, bg: TColor.warningSoft)
                            }
                            T(Copy.updatedAgo).font(TFont.micro).foregroundStyle(TColor.inkTertiary)
                            StepBar(total: 9, done: 4)
                            HStack(alignment: .firstTextBaseline) {
                                Text("4").font(TFont.display).foregroundStyle(TColor.ink)
                                Text("/9").font(TFont.title.weight(.light)).foregroundStyle(TColor.inkTertiary)
                                Spacer()
                                T(Copy.stepOf).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)

                    TCard {
                        VStack(alignment: .leading, spacing: TSpace.s) {
                            T(Copy.insurance).font(TFont.headline).foregroundStyle(TColor.ink)
                            Tag(text: Copy.valid, fg: TColor.success, bg: TColor.successSoft)
                            Spacer(minLength: 0)
                            HStack {
                                Image(systemName: "shield.lefthalf.filled").font(.system(size: 30, weight: .light))
                                    .foregroundStyle(TColor.inkSecondary)
                                Spacer()
                                Image(systemName: "checkmark").font(.system(size: 10, weight: .bold))
                                    .foregroundStyle(TColor.success)
                                    .frame(width: 20, height: 20).background(TColor.successSoft, in: Circle())
                            }
                        }
                        .frame(minHeight: 120)
                    }
                    .frame(width: 128)
                }

                HStack {
                    QuickAction(icon: "phone", label: Copy.callNajm)
                    QuickAction(icon: "box.truck", label: Copy.tow)
                    QuickAction(icon: "doc.text", label: Copy.documents)
                    QuickAction(icon: "light.beacon.max", label: Copy.emergency, tint: TColor.danger)
                }
                .padding(.vertical, TSpace.xs)

                HStack(alignment: .top, spacing: TSpace.s) {
                    TCard {
                        VStack(alignment: .leading, spacing: TSpace.xs) {
                            T(Copy.nextStep).font(TFont.headline).foregroundStyle(TColor.ink)
                            T(Copy.nextStepBody).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    TCard {
                        VStack(alignment: .leading, spacing: TSpace.xs) {
                            T(Copy.location).font(TFont.headline).foregroundStyle(TColor.ink)
                            Image(systemName: "mappin.and.ellipse").font(.system(size: 18, weight: .light))
                                .foregroundStyle(TColor.inkTertiary)
                            T(Copy.locationBody).font(TFont.caption).foregroundStyle(TColor.inkSecondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                }
            }
            .padding(.horizontal, TSpace.l)
            .padding(.bottom, 100)
        }
        .scrollIndicators(.hidden)
        .safeAreaInset(edge: .bottom) {
            PrimaryButton(Copy.reportAccident, icon: "camera")
                .padding(.horizontal, TSpace.l)
                .padding(.bottom, TSpace.s)
        }
    }
}

struct Avatar: View {
    var body: some View {
        Text("ع")
            .font(TFont.headline)
            .foregroundStyle(TColor.ink)
            .frame(width: TSize.circleButtonSmall, height: TSize.circleButtonSmall)
            .background(TColor.surfaceSunken, in: Circle())
            .overlay(Circle().stroke(TColor.surface, lineWidth: 2))
            .accessibilityHidden(true)
    }
}
