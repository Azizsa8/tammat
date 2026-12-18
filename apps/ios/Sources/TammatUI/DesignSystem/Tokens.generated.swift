// GENERATED from packages/design-tokens/tokens.json — do not edit by hand.
import SwiftUI

public enum TColor {
    public static let canvas = Color(light: 0xEEF0F3, dark: 0x0D0E10)
    public static let surface = Color(light: 0xFFFFFF, dark: 0x17191C)
    public static let surfaceSunken = Color(light: 0xE6E8EC, dark: 0x101113)
    public static let line = Color(light: 0xE2E4E8, dark: 0x26292E)
    public static let ink = Color(light: 0x121316, dark: 0xF3F4F6)
    public static let inkSecondary = Color(light: 0x5C616A, dark: 0xA3A8B0)
    public static let inkTertiary = Color(light: 0x9DA2AA, dark: 0x6A7079)
    public static let action = Color(light: 0x121316, dark: 0xF3F4F6)
    public static let onAction = Color(light: 0xFFFFFF, dark: 0x121316)
    public static let success = Color(light: 0x2FBF71, dark: 0x3DD685)
    public static let successSoft = Color(light: 0xD8F6E5, dark: 0x123323)
    public static let danger = Color(light: 0xEE3F2C, dark: 0xFF5A47)
    public static let dangerSoft = Color(light: 0xFDE1DC, dark: 0x3A1612)
    public static let warning = Color(light: 0xE9A800, dark: 0xF5BF2A)
    public static let warningSoft = Color(light: 0xFCF0CC, dark: 0x3A2E0A)
    public static let car = Color(light: 0x1C1E22, dark: 0x2A2D33)
    public static let carGlass = Color(light: 0x3A3E46, dark: 0x454A53)
}

public enum TRadius {
    public static let card: CGFloat = 26
    public static let control: CGFloat = 999
    public static let chip: CGFloat = 999
    public static let sheet: CGFloat = 34
    public static let small: CGFloat = 12
}

public enum TSpace {
    public static let xxs: CGFloat = 4
    public static let xs: CGFloat = 8
    public static let s: CGFloat = 12
    public static let m: CGFloat = 16
    public static let l: CGFloat = 20
    public static let xl: CGFloat = 24
    public static let xxl: CGFloat = 32
}

public enum TSize {
    public static let circleButton: CGFloat = 56
    public static let circleButtonSmall: CGFloat = 44
    public static let primaryButton: CGFloat = 56
    public static let tabBar: CGFloat = 72
    public static let pin: CGFloat = 34
}

public struct TShadow: Sendable { public let y: CGFloat; public let blur: CGFloat; public let opacity: Double }
public enum TShadows {
    public static let card = TShadow(y: 10, blur: 30, opacity: 0.07)
    public static let float = TShadow(y: 16, blur: 40, opacity: 0.12)
}

public enum TFont {
    public static let display = Font.system(size: 44, weight: .light)
    public static let title = Font.system(size: 22, weight: .semibold)
    public static let headline = Font.system(size: 17, weight: .semibold)
    public static let body = Font.system(size: 16, weight: .regular)
    public static let caption = Font.system(size: 13, weight: .regular)
    public static let micro = Font.system(size: 11, weight: .medium)
}
