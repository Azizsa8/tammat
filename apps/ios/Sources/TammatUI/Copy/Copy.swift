import SwiftUI

public enum Lang: String, Sendable, CaseIterable {
    case ar, en
    var direction: LayoutDirection { self == .ar ? .rightToLeft : .leftToRight }
    var locale: Locale { Locale(identifier: self == .ar ? "ar_SA" : "en_SA") }
}

/// One piece of UI copy in both languages. Arabic is written first; English translates intent.
public struct Phrase: Sendable {
    public let ar: String
    public let en: String
    public func callAsFunction(_ lang: Lang) -> String { lang == .ar ? ar : en }
}

private struct LangKey: EnvironmentKey { static let defaultValue: Lang = .ar }
public extension EnvironmentValues {
    var tammatLang: Lang { get { self[LangKey.self] } set { self[LangKey.self] = newValue } }
}

public extension View {
    /// Sets language, direction and locale together so they never disagree.
    func tammatLanguage(_ lang: Lang) -> some View {
        environment(\.tammatLang, lang)
            .environment(\.layoutDirection, lang.direction)
            .environment(\.locale, lang.locale)
    }
}

/// Text that resolves a `Phrase` for the current language.
public struct T: View {
    @Environment(\.tammatLang) private var lang
    private let phrase: Phrase
    public init(_ phrase: Phrase) { self.phrase = phrase }
    public var body: some View { Text(phrase(lang)) }
}

/// All UI copy. Banned words (AGENTS.md §7) must never appear here.
public enum Copy {
    // Shell
    static let tabHome = Phrase(ar: "الرئيسية", en: "Home")
    static let tabCases = Phrase(ar: "بلاغاتي", en: "My cases")
    static let tabCapture = Phrase(ar: "التوثيق", en: "Capture")
    static let tabSettings = Phrase(ar: "الإعدادات", en: "Settings")
    static let menu = Phrase(ar: "القائمة", en: "Menu")
    static let notifications = Phrase(ar: "التنبيهات", en: "Notifications")
    static let more = Phrase(ar: "المزيد", en: "More")

    // Home
    static let vehicleName = Phrase(ar: "تويوتا كامري 2024", en: "Toyota Camry 2024")
    static let plate = Phrase(ar: "أ ب ج 1234", en: "ABJ 1234")
    static let activeCase = Phrase(ar: "البلاغ الحالي", en: "Current case")
    static let underReview = Phrase(ar: "قيد المراجعة", en: "Under review")
    static let stepOf = Phrase(ar: "الخطوة 4 من 9", en: "Step 4 of 9")
    static let updatedAgo = Phrase(ar: "آخر تحديث قبل 14 دقيقة", en: "Updated 14 min ago")
    static let insurance = Phrase(ar: "التأمين", en: "Insurance")
    static let valid = Phrase(ar: "ساري", en: "Valid")
    static let callNajm = Phrase(ar: "نجم", en: "Najm")
    static let tow = Phrase(ar: "سطحة", en: "Tow")
    static let documents = Phrase(ar: "المستندات", en: "Documents")
    static let emergency = Phrase(ar: "طوارئ", en: "Emergency")
    static let nextStep = Phrase(ar: "الخطوة التالية", en: "Next step")
    static let nextStepBody = Phrase(ar: "المقيّم يراجع الصور. لا يلزمك شيء الآن.", en: "An assessor is reviewing the photos. Nothing needed from you now.")
    static let location = Phrase(ar: "موقع الحادث", en: "Accident location")
    static let locationBody = Phrase(ar: "طريق الملك فهد، العليا\nالرياض", en: "King Fahd Rd, Al Olaya\nRiyadh")
    static let reportAccident = Phrase(ar: "الإبلاغ عن حادث", en: "Report an accident")

    // Coverage
    static let documentDamage = Phrase(ar: "توثيق الأضرار", en: "Document the damage")
    static let caseNumber = Phrase(ar: "TMT-2026-000102", en: "TMT-2026-000102")
    static let angles = Phrase(ar: "الزوايا", en: "Angles")
    static let damage = Phrase(ar: "الأضرار", en: "Damage")
    static let papers = Phrase(ar: "الأوراق", en: "Papers")
    static let coverageCount = Phrase(ar: "تم توثيق 6 من 9 زوايا", en: "6 of 9 angles captured")
    static let coverageHint = Phrase(ar: "باقي: الخلف، والزاوية الخلفية اليسرى، والسقف", en: "Left: rear, rear-left corner, roof")
    static let legendDone = Phrase(ar: "تم", en: "Captured")
    static let legendDamage = Phrase(ar: "ضرر مُسجّل", en: "Damage noted")
    static let legendLeft = Phrase(ar: "متبقٍ", en: "Remaining")
    static let captureNext = Phrase(ar: "تصوير الزاوية التالية", en: "Capture next angle")
    static let savedOnPhone = Phrase(ar: "كل الصور محفوظة على جوالك", en: "Every photo is saved on your phone")

    // Timeline
    static let myCase = Phrase(ar: "بلاغي", en: "My case")
    static let evReported = Phrase(ar: "تم إنشاء البلاغ", en: "Case opened")
    static let evEvidence = Phrase(ar: "قُفلت الأدلة وأُرسلت", en: "Evidence locked and sent")
    static let evSecondDriver = Phrase(ar: "انضم الطرف الثاني", en: "Second driver joined")
    static let evAssessor = Phrase(ar: "المقيّم يراجع الحالة", en: "Assessor reviewing")
    static let evDecision = Phrase(ar: "قرار شركة التأمين", en: "Insurer decision")
    static let evRepair = Phrase(ar: "الإصلاح في الورشة", en: "Repair at workshop")
    static let evHandover = Phrase(ar: "استلام السيارة", en: "Car handover")
    static let reported = Phrase(ar: "مُبلَّغ", en: "Reported")
    static let verified = Phrase(ar: "موثّق", en: "Verified")
    static let official = Phrase(ar: "رسمي", en: "Official")
    static let today = Phrase(ar: "اليوم", en: "Today")
    static let waiting = Phrase(ar: "بانتظار", en: "Waiting")
    static let assessorName = Phrase(ar: "م. سارة العتيبي", en: "Eng. Sara Alotaibi")
    static let language = Phrase(ar: "اللغة", en: "Language")
    static let arabic = Phrase(ar: "العربية", en: "العربية")
    static let appearance = Phrase(ar: "المظهر", en: "Appearance")
    static let appearanceAuto = Phrase(ar: "تلقائي حسب الجهاز", en: "Match device")
    static let privacy = Phrase(ar: "الخصوصية وبياناتي", en: "Privacy and my data")
    static let privacyBody = Phrase(ar: "بياناتك محفوظة داخل المملكة", en: "Your data stays in Saudi Arabia")
    static let assessorRole = Phrase(ar: "مقيّمة أضرار معتمدة", en: "Licensed damage assessor")
}
