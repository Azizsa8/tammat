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
    static let vehicleName = Phrase(ar: "كامري 2024", en: "Camry 2024")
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

    // Safety triage
    static let close = Phrase(ar: "إغلاق", en: "Close")
    static let questionOf = Phrase(ar: "سؤال", en: "Question")
    static let qInjury = Phrase(ar: "هل أُصيب أحد، ولو إصابة بسيطة؟", en: "Is anyone hurt, even slightly?")
    static let qInjuryHelp = Phrase(ar: "يشمل ذلك الركاب والمارّة وأنت.", en: "This includes passengers, people nearby and you.")
    static let qFire = Phrase(ar: "هل ترى دخانًا أو نارًا أو تسرّب وقود؟", en: "Do you see smoke, fire or leaking fuel?")
    static let qFireHelp = Phrase(ar: "انظر تحت السيارتين وحول المحرك.", en: "Look under both cars and around the engine.")
    static let qTraffic = Phrase(ar: "هل أنت أو السيارات في طريق السير؟", en: "Are you or the cars in moving traffic?")
    static let qTrafficHelp = Phrase(ar: "حارات تمر فيها سيارات الآن.", en: "Lanes where cars are passing right now.")
    static let qMovable = Phrase(ar: "هل يمكن قيادة السيارتين؟", en: "Can both cars be driven?")
    static let qMovableHelp = Phrase(ar: "إن لم تكن متأكدًا فاختر «لا».", en: "If you're not sure, choose No.")
    static let yes = Phrase(ar: "نعم", en: "Yes")
    static let no = Phrase(ar: "لا", en: "No")
    static let unsure = Phrase(ar: "لست متأكدًا", en: "I'm not sure")
    static let inDanger = Phrase(ar: "في خطر الآن؟", en: "In danger now?")
    static let call911 = Phrase(ar: "اتصل 911", en: "Call 911")
    static let emergencyTitle = Phrase(ar: "اتصل بالطوارئ الآن", en: "Call emergency services now")
    static let emergencyBody = Phrase(ar: "التوثيق ينتظر. بلاغك محفوظ ويمكنك إكماله لاحقًا.", en: "The photos can wait. Your report is saved and you can finish it later.")
    static let safeTitle = Phrase(ar: "قبل التصوير", en: "Before you take photos")
    static let safeBody = Phrase(ar: "نفّذ هذه الخطوات أولًا، ثم ابدأ التوثيق.", en: "Do these first, then start documenting.")
    static let iAmSafeContinue = Phrase(ar: "أنا في مكان آمن، ابدأ التوثيق", en: "I'm safe, start documenting")
    static let continueLater = Phrase(ar: "أنا بأمان، أكمل التوثيق", en: "I'm safe now, continue documenting")
    static let ambulance = Phrase(ar: "الهلال الأحمر 997", en: "Red Crescent 997")
    static let civilDefense = Phrase(ar: "الدفاع المدني 998", en: "Civil Defense 998")
    static let trafficPolice = Phrase(ar: "المرور 993", en: "Traffic police 993")
    static let actCall = Phrase(ar: "اتصل بالطوارئ 911", en: "Call 911")
    static let actLeave = Phrase(ar: "أخرج الجميع وابتعدوا عن السيارة", en: "Get everyone out and away from the car")
    static let actHazard = Phrase(ar: "شغّل إشارات التحذير وضع المثلث خلف السيارة", en: "Turn on hazard lights and place the triangle behind the car")
    static let actShoulder = Phrase(ar: "انقل السيارتين إلى جانب الطريق", en: "Move both cars to the side of the road")
    static let actStayAway = Phrase(ar: "قف خلف الحاجز، لا بين السيارتين", en: "Stand behind the barrier, not between the cars")

    // Capture
    static let shotOf = Phrase(ar: "من", en: "of")
    static let flash = Phrase(ar: "الفلاش", en: "Flash")
    static let skip = Phrase(ar: "تخطي", en: "Skip")
    static let shutter = Phrase(ar: "التقاط الصورة", en: "Take photo")
    static let sharp = Phrase(ar: "واضحة", en: "Sharp")
    static let blurry = Phrase(ar: "ثبّت الجوال", en: "Hold steady")
    static let lightOK = Phrase(ar: "الإضاءة جيدة", en: "Good light")
    static let tooDark = Phrase(ar: "مظلمة، شغّل الفلاش", en: "Too dark, use flash")
    static let tooBright = Phrase(ar: "ساطعة جدًا", en: "Too bright")
    static let fitWholeCar = Phrase(ar: "ابتعد خطوتين حتى تظهر الزاوية كاملة", en: "Step back two paces so the whole corner fits")
    static let cameraDenied = Phrase(ar: "لا يمكن فتح الكاميرا. بلاغك محفوظ. اسمح بالكاميرا من الإعدادات ثم عد هنا.", en: "The camera can't open. Your report is saved. Allow camera access in Settings, then come back.")
    static let skipWhy = Phrase(ar: "لماذا تتخطى هذه الصورة؟", en: "Why are you skipping this photo?")
    static let skipUnsafe = Phrase(ar: "الوقوف هناك غير آمن", en: "Standing there isn't safe")
    static let skipBlocked = Phrase(ar: "شيء يحجبها", en: "Something is blocking it")
    static let skipNA = Phrase(ar: "لا تنطبق", en: "Doesn't apply")
    static let allDone = Phrase(ar: "اكتمل التوثيق", en: "Documentation complete")
    static let shotFront = Phrase(ar: "الأمام", en: "Front")
    static let shotFrontRight = Phrase(ar: "الزاوية الأمامية اليمنى", en: "Front-right corner")
    static let shotRight = Phrase(ar: "الجانب الأيمن", en: "Right side")
    static let shotRearRight = Phrase(ar: "الزاوية الخلفية اليمنى", en: "Rear-right corner")
    static let shotRear = Phrase(ar: "الخلف", en: "Rear")
    static let shotRearLeft = Phrase(ar: "الزاوية الخلفية اليسرى", en: "Rear-left corner")
    static let shotLeft = Phrase(ar: "الجانب الأيسر", en: "Left side")
    static let shotFrontLeft = Phrase(ar: "الزاوية الأمامية اليسرى", en: "Front-left corner")
    static let shotRoof = Phrase(ar: "السقف", en: "Roof")
    static let shotDamage = Phrase(ar: "قرب الضرر", en: "Damage close-up")
    static let shotPlate = Phrase(ar: "لوحة سيارتك", en: "Your number plate")
    static let shotOtherPlate = Phrase(ar: "لوحة السيارة الأخرى", en: "Other car's plate")
    static let shotScene = Phrase(ar: "المشهد كاملًا", en: "The whole scene")

    // Review and submit
    static let review = Phrase(ar: "مراجعة", en: "Review")
    static let back = Phrase(ar: "رجوع", en: "Back")
    static let reviewTitle = Phrase(ar: "راجع بلاغك", en: "Review your report")
    static let reviewSubtitle = Phrase(ar: "لن يُرسل شيء حتى تضغط إرسال", en: "Nothing is sent until you tap Submit")
    static let photosTaken = Phrase(ar: "صورة", en: "photos")
    static let skippedCount = Phrase(ar: "متخطاة", en: "skipped")
    static let photosSection = Phrase(ar: "الصور", en: "Photos")
    static let skippedSection = Phrase(ar: "صور متخطاة", en: "Skipped photos")
    static let skippedNote = Phrase(ar: "يرى المقيّم السبب بجانب كل صورة.", en: "The assessor sees the reason next to each one.")
    static let retake = Phrase(ar: "إعادة", en: "Retake")
    static let stillNeeded = Phrase(ar: "صور مطلوبة لم تُلتقط بعد", en: "required photos not taken yet")
    static let continueCapture = Phrase(ar: "أكمل التصوير", en: "Continue taking photos")
    static let fingerprintTitle = Phrase(ar: "البصمة الرقمية للأدلة", en: "Evidence fingerprint")
    static let fingerprintBody = Phrase(ar: "أي تعديل على صورة بعد الإرسال يغيّر هذه البصمة.", en: "Changing any photo after submitting changes this fingerprint.")
    static let confirmTitle = Phrase(ar: "أؤكد أن هذه الصور من هذا الحادث، كما هو الآن.", en: "I confirm these photos show this accident as it is now.")
    static let confirmBody = Phrase(ar: "تُسجّل الصور كما أبلغت عنها حتى يراجعها مقيّم مرخّص.", en: "Your photos are recorded as reported until a licensed assessor reviews them.")
    static let submitReport = Phrase(ar: "إرسال البلاغ", en: "Submit report")
    static let submittedTitle = Phrase(ar: "أُرسل بلاغك", en: "Report sent")
    static let submittedBody = Phrase(ar: "سيصلك إشعار عند كل خطوة. لا يلزمك شيء الآن.", en: "You'll get a notification at each step. Nothing needed from you now.")
    static let referenceLabel = Phrase(ar: "رقم المرجع", en: "Reference")
    static let referenceHint = Phrase(ar: "اذكره عند التواصل مع نجم أو شركة التأمين.", en: "Quote it when you contact Najm or your insurer.")
    static let stepSubmitted = Phrase(ar: "أُرسل البلاغ", en: "Report sent")
    static let stepAssign = Phrase(ar: "تعيين مقيّم", en: "Assessor assigned")
    static let stepReview = Phrase(ar: "مراجعة الأضرار", en: "Damage review")
    static let stepDecision = Phrase(ar: "قرار التأمين", en: "Insurance decision")
    static let now = Phrase(ar: "الآن", en: "Now")
    static let done = Phrase(ar: "تم", en: "Done")
    static let missingPhoto = Phrase(ar: "صورة غير موجودة على الجوال. أعد التقاطها ثم أرسل.", en: "A photo is missing from the phone. Retake it, then submit.")
    static let assessorRole = Phrase(ar: "مقيّمة أضرار معتمدة", en: "Licensed damage assessor")
}
