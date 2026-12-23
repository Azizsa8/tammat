package com.example.i18n

/**
 * Copy for the Najm-issued accident flow. Najm issues the liability decision; Tammat only shows it.
 * Kept apart from TammatStrings so the flow can be switched off without touching the main tables.
 */
interface NajmStrings {
  val newFromNajm: String
  val reportHereTitle: String
  val reportHereBody: String
  val yourShare: String
  val openReport: String
  val screenTitle: String
  val issuedOn: String
  val reference: String
  val liabilityTitle: String
  val liabilityNote: String
  val liabilityOpen: String
  val partiesTitle: String
  val you: String
  val party: String
  val insurer: String
  val policy: String
  val mobile: String
  val nationalId: String
  val damage: String
  val injuries: String
  val injuryNone: String
  val injuryMinor: String
  val injurySerious: String
  val whatHappened: String
  val whereWhen: String
  val officer: String
  val photosTitle: String
  val photoLoading: String
  val photoFailed: String
  val catScene: String
  val catVehicle: String
  val catDamage: String
  val catPlate: String
  val catDocument: String
  val catOther: String
  val roadCity: String
  val roadHighway: String
  val roadParking: String
  val roadRoundabout: String
  val roadIntersection: String
  val notFound: String
  val myReportsTitle: String
  val howTitle: String
  val howIntro: String
  val howStep1: String
  val howStep2: String
  val howStep3: String
  val howStep4: String
  val howVinNote: String
  val callNajm: String
  val openVehicles: String
  val homeCta: String
  val notifTitle: String
  val notifBody: String
  val channelName: String
  val noVinCars: String
}

object ArNajmStrings : NajmStrings {
  override val newFromNajm = "جديد من نجم"
  override val reportHereTitle = "وصلك تقرير الحادث كاملاً"
  override val reportHereBody = "عبّاه مندوب نجم في الموقع. افتحه وشوف التفاصيل والصور"
  override val yourShare = "نسبتك"
  override val openReport = "افتح التقرير"
  override val screenTitle = "تقرير نجم"
  override val issuedOn = "صدر"
  override val reference = "رقم الملف في تمّت"
  override val liabilityTitle = "نسبة المسؤولية"
  override val liabilityNote = "نجم يصدر قرار نسبة المسؤولية. تمّت تعرضه كما وصل ولا تغيّره"
  override val liabilityOpen = "لم تُحدد بعد"
  override val partiesTitle = "أطراف الحادث"
  override val you = "أنت"
  override val party = "طرف"
  override val insurer = "شركة التأمين"
  override val policy = "رقم الوثيقة"
  override val mobile = "الجوال"
  override val nationalId = "الهوية"
  override val damage = "الضرر"
  override val injuries = "الإصابات"
  override val injuryNone = "لا توجد"
  override val injuryMinor = "بسيطة"
  override val injurySerious = "بليغة"
  override val whatHappened = "وصف الحادث"
  override val whereWhen = "الموقع والوقت"
  override val officer = "مندوب نجم"
  override val photosTitle = "صور نجم"
  override val photoLoading = "جاري التحميل"
  override val photoFailed = "تعذّر تحميل الصورة"
  override val catScene = "المشهد"
  override val catVehicle = "المركبة"
  override val catDamage = "الضرر"
  override val catPlate = "اللوحة"
  override val catDocument = "مستند"
  override val catOther = "صورة"
  override val roadCity = "داخل المدينة"
  override val roadHighway = "طريق سريع"
  override val roadParking = "موقف"
  override val roadRoundabout = "دوّار"
  override val roadIntersection = "تقاطع"
  override val notFound = "ما لقينا هذا التقرير على الجهاز"
  override val myReportsTitle = "تقارير نجم"
  override val howTitle = "كيف يوصلك تقرير الحادث"
  override val howIntro = "ما تحتاج تبلّغ عن الحادث من التطبيق. نجم هو اللي يعبّي التقرير"
  override val howStep1 = "إذا صار حادث، اتصل على نجم واطلب مندوب"
  override val howStep2 = "المندوب يسجّل الحادث ويصوّر ويحدد نسبة المسؤولية"
  override val howStep3 = "أول ما يصدر التقرير يوصلك إشعار من تمّت"
  override val howStep4 = "تفتحه وتلقى كل التفاصيل والصور، وتكمل مطالبتك من هنا"
  override val howVinNote = "عشان يوصلك التقرير لازم تكون لوحة سيارتك ورقم الهيكل (17 خانة) مسجّلة في مركباتك"
  override val callNajm = "اتصل على نجم"
  override val openVehicles = "مركباتي"
  override val homeCta = "صار لك حادث؟ اتصل على نجم"
  override val notifTitle = "وصلك تقرير نجم عن حادثك"
  override val notifBody = "نسبتك"
  override val channelName = "تقارير نجم"
  override val noVinCars = "أضف رقم الهيكل لسيارتك عشان توصلك تقارير نجم"
}

object EnNajmStrings : NajmStrings {
  override val newFromNajm = "New from Najm"
  override val reportHereTitle = "Your full accident report is here"
  override val reportHereBody = "A Najm officer filled it in at the scene. Open it to see the details and photos"
  override val yourShare = "Your share"
  override val openReport = "Open report"
  override val screenTitle = "Najm report"
  override val issuedOn = "Issued"
  override val reference = "Tammat file"
  override val liabilityTitle = "Liability split"
  override val liabilityNote = "Najm issues the liability decision. Tammat shows it as received and never changes it"
  override val liabilityOpen = "Not set yet"
  override val partiesTitle = "Parties"
  override val you = "You"
  override val party = "Party"
  override val insurer = "Insurer"
  override val policy = "Policy no."
  override val mobile = "Mobile"
  override val nationalId = "ID"
  override val damage = "Damage"
  override val injuries = "Injuries"
  override val injuryNone = "None"
  override val injuryMinor = "Minor"
  override val injurySerious = "Serious"
  override val whatHappened = "What happened"
  override val whereWhen = "Where and when"
  override val officer = "Najm officer"
  override val photosTitle = "Najm photos"
  override val photoLoading = "Loading"
  override val photoFailed = "Couldn't load this photo"
  override val catScene = "Scene"
  override val catVehicle = "Vehicle"
  override val catDamage = "Damage"
  override val catPlate = "Plate"
  override val catDocument = "Document"
  override val catOther = "Photo"
  override val roadCity = "City street"
  override val roadHighway = "Highway"
  override val roadParking = "Parking"
  override val roadRoundabout = "Roundabout"
  override val roadIntersection = "Intersection"
  override val notFound = "This report isn't on this phone"
  override val myReportsTitle = "Najm reports"
  override val howTitle = "How your accident report reaches you"
  override val howIntro = "You don't report the accident in the app. Najm fills in the report"
  override val howStep1 = "After an accident, call Najm and ask for an officer"
  override val howStep2 = "The officer records the accident, takes photos and sets the liability split"
  override val howStep3 = "As soon as the report is issued, Tammat notifies you"
  override val howStep4 = "Open it to see every detail and photo, and carry on with your claim here"
  override val howVinNote = "To receive the report, your car's plate and 17-character VIN must be saved in My vehicles"
  override val callNajm = "Call Najm"
  override val openVehicles = "My vehicles"
  override val homeCta = "Had an accident? Call Najm"
  override val notifTitle = "Najm's report on your accident is here"
  override val notifBody = "Your share"
  override val channelName = "Najm reports"
  override val noVinCars = "Add your car's VIN to receive Najm reports"
}

fun najmStringsFor(language: AppLanguage): NajmStrings =
  if (language == AppLanguage.AR) ArNajmStrings else EnNajmStrings
