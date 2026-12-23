// Text sent to the driver by SMS or WhatsApp. Arabic first, English second, Western digits.
// Najm issues the liability decision; these messages never describe or judge it.
export const DRIVER_TEXT = {
  "claim.opened": {
    ar: "نجم سجّل حادث مركبتك {plate}. فتحنا لك مطالبة لدى {insurer}. تابعها هنا: {link}",
    en: "Najm recorded an accident for your car {plate}. We opened a claim with {insurer}. Follow it here: {link}",
  },
  "assessment.issued": {
    ar: "وصل تقرير تقدير الأضرار لمركبتك. راجعه واقبله أو اعترض عليه خلال 10 أيام عمل.",
    en: "The damage report for your car is ready. Review it, then accept it or object within 10 working days.",
  },
  "assessment.revised": {
    ar: "أعاد مركز التقدير النظر في التقرير بعد اعتراضك. راجع التقرير الجديد.",
    en: "The centre reviewed the report after your objection. Read the new report.",
  },
  "claim.accepted": { ar: "قبلت شركة التأمين مطالبتك. الخطوة التالية تظهر في التطبيق.", en: "Your insurer accepted the claim. The next step is in the app." },
  "claim.rejected": { ar: "رفضت شركة التأمين المطالبة، والسبب في التطبيق. يمكنك الشكوى لهيئة التأمين.", en: "Your insurer declined the claim. The reason is in the app. You can complain to the Insurance Authority." },
  "plan.proposed": { ar: "خطة إصلاح مركبتك جاهزة: الورشة ونوع القطع والمدة. راجعها في التطبيق.", en: "Your repair plan is ready: workshop, parts and time. Review it in the app." },
  "tow.accepted": { ar: "السطحة في الطريق إليك.", en: "A tow truck is on its way." },
  "vehicle.ready": { ar: "مركبتك جاهزة للاستلام من الورشة.", en: "Your car is ready to collect from the workshop." },
  "claim.closed": { ar: "أُغلقت مطالبتك. شكرًا لك.", en: "Your claim is closed. Thank you." },
};

export function driverText(type, vars, lang = "ar") {
  const t = DRIVER_TEXT[type];
  if (!t) return null;
  return t[lang].replace(/\{(\w+)\}/g, (_, k) => vars[k] ?? "");
}
