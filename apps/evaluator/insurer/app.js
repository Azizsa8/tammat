// Tammat claims desk: the insurer's side of a case. Same server as the evaluation centre;
// a claim is the insurer's view of a driver's report (server.js, /api/claims).
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const clientId = Math.random().toString(36).slice(2, 10);
  let lang = localStorage.getItem("tm.ins.lang") || "ar";
  const L = (pair) => (Array.isArray(pair) ? pair[lang === "ar" ? 0 : 1] : pair);

  const T = {
    ar: {
      brand: "تمّت", desk: "مكتب مطالبات المركبات", signinTitle: "دخول موظفي المطالبات", signinBody: "أدخل رمز الدخول الخاص بشركة التأمين.",
      signin: "دخول", signout: "خروج", proto: "نموذج أولي. لا يرتبط رسمياً بنجم أو بأي شركة تأمين.", wrongCode: "الرمز غير صحيح.", tooMany: "محاولات كثيرة، انتظر 15 دقيقة.",
      namePh: "اسمك (يظهر في سجل المطالبة)", codePh: "رمز الدخول", live: "مباشر", offline: "غير متصل",
      inbox: "صندوق المطالبات", dashboard: "لوحة الأداء", inboxSub: "كل بلاغ يرسله سائق يصل هنا كمطالبة، مباشرة.",
      kOpen: "مطالبات مفتوحة", kNew: "بانتظار المراجعة", kAwait: "عروض بانتظار السائق", kApproved: "موافقة السائق", kValue: "قيمة العروض المرسلة",
      searchPh: "ابحث بالمرجع، الاسم، اللوحة أو المركبة", all: "الكل",
      thRef: "المرجع", thDriver: "السائق", thVehicle: "المركبة", thStatus: "الحالة", thQuote: "العرض", thAge: "العمر", thOwner: "المسؤول",
      emptyTitle: "لا توجد مطالبات بعد", emptyBody: "أرسل بلاغاً من تطبيق السائق وسيظهر هنا خلال ثوانٍ.",
      received: "مستلمة", reviewing: "قيد المراجعة", info_requested: "بانتظار معلومات", quoted: "عرض مرسل", approved: "وافق السائق", declined: "رفض السائق",
      authorized: "إصلاح معتمد", settled: "مسوّاة", closed: "مغلقة",
      back: "صندوق المطالبات", startReview: "بدء المراجعة", requestInfo: "طلب معلومات", authorize: "اعتماد الإصلاح", settle: "تسوية", close: "إغلاق", assignMe: "إسناد لي",
      tOverview: "ملخص", tEvidence: "الأدلة", tEstimate: "تقدير المقيّم", tQuote: "عرض السعر", tMessages: "الرسائل", tTimeline: "السجل",
      vehicle: "المركبة", driver: "السائق", accident: "الحادث", name: "الاسم", mobile: "الجوال", plate: "اللوحة", vin: "رقم الهيكل", color: "اللون",
      when: "الوقت", where: "المكان", map: "الخريطة", najmNo: "رقم تقرير نجم", statement: "إفادة السائق", otherParty: "الطرف الثاني", involved: "طرف ثاني",
      liability: "المسؤولية حسب نجم", liabilityNote: "نجم يصدر قرار المسؤولية. سجّل هنا ما ورد في تقريره فقط.", ratio: "نسبة تحمّل عميلنا", unknownYet: "لم يصدر بعد",
      coverage: "التغطية", policy: "رقم الوثيقة", policyType: "نوع الوثيقة", comp: "شامل", tpl: "ضد الغير", valid: "الوثيقة سارية", save: "حفظ", saved: "تم الحفظ",
      photos: "صورة", verified: "متحقق", unverified: "غير متحقق", damage: "ضرر", missing: "لم تصل", noPhotos: "لم تصل صور بعد.",
      estNone: "المقيّم لم يبدأ التقدير بعد. يمكنك بناء العرض يدوياً.", estFrom: "تقدير مركز التقييم", useEstimate: "استخدم تقدير المقيّم في العرض",
      part: "القطعة / العمل", action: "الإجراء", qty: "الكمية", unit: "سعر القطعة", hours: "ساعات", lineTotal: "المجموع",
      replace: "استبدال", repair: "إصلاح", paint: "دهان", check: "فحص", addLine: "إضافة بند", quickAdd: "إضافة سريعة",
      laborRate: "أجر الساعة", deductible: "التحمّل على العميل", workshop: "الورشة", workshopPh: "ابحث في ورش الشبكة المعتمدة", validDays: "صلاحية العرض (أيام)",
      note: "ملاحظة للعميل", parts: "قطع", labor: "أجور", subtotal: "قبل الضريبة", vat: "ضريبة 15%", total: "الإجمالي", insurerPays: "تدفعه الشركة", customerPays: "يدفعه العميل",
      sendQuote: "إرسال العرض للعميل", sendRevised: "إرسال عرض معدّل", confirmSend: "سيصل العرض لتطبيق السائق فوراً ليوافق أو يرفض. إرسال؟",
      quoteSent: "وصل العرض لتطبيق السائق.", versions: "نسخ العرض", v: "نسخة", sent: "مرسل", superseded: "استُبدل", driverNote: "ملاحظة السائق",
      msgPh: "اكتب رسالة للسائق", send: "إرسال", noMsgs: "لا توجد رسائل بعد.", you: "الشركة", drv: "السائق",
      newClaim: "مطالبة جديدة", driverApproved: "وافق السائق على العرض", driverDeclined: "رفض السائق العرض", driverMsg: "رسالة من السائق", open: "فتح",
      byStatus: "المطالبات حسب الحالة", feed: "آخر الأحداث", approvalRate: "نسبة موافقة السائقين", avgQuote: "متوسط العرض", sar: "ر.س",
      needLine: "أضف بنداً واحداً على الأقل.", needLogin: "انتهت الجلسة، سجّل الدخول.", failed: "تعذّر الحفظ، حاول مرة أخرى.",
      "received:": "وصل البلاغ", "photo:verified": "صورة متحققة", "photo:unverified": "صورة غير متحققة", "quote:sent": "أُرسل عرض سعر", "quote:approved": "وافق السائق على العرض", "quote:declined": "رفض السائق العرض",
      evStatus: "مركز التقييم", evNone: "لم تصل للمركز بعد", demo: "تجريبي", unread: "غير مقروءة", hoursShort: "س", daysShort: "ي", minShort: "د",
      tRepair: "الإصلاح والورشة", sendToWs: "تحويل السيارة لورشة", sendToWsB: "اختر ورشة معتمدة. تضيف الورشة القطع المتضررة، تطلب أسعارها من الموردين، ثم ترسل لك عرضها لتعتمده أو ترفضه.",
      onTammat: "ورش لها حساب في تمّت", noAccount: "هذه الورشة ليس لها حساب في تمّت بعد، ولن تستطيع فتح الحالة.", sendWs: "تحويل للورشة", wsSent: "حُوّلت السيارة للورشة.", changeWs: "تغيير الورشة", changeWsQ: "تحويل السيارة لورشة أخرى؟ يبدأ التسعير من جديد عند الورشة الجديدة.",
      assignedAt: "تاريخ التحويل", rfqs: "طلبات أسعار القطع", offersN: "عروض موردين", wsQuote: "عرض الورشة", noWsQuote: "لم ترسل الورشة عرضها بعد. يصلك هنا مباشرة حين ترسله.",
      supplier: "المورد", ownStock: "من الورشة", paintT: "دهان", approveRepair: "اعتماد عرض الورشة", declineRepair: "رفض العرض", decisionNote: "ملاحظة للورشة (مطلوبة عند الرفض)",
      approveQ: "اعتماد عرض الورشة؟ يصل القرار للورشة فوراً لتبدأ الإصلاح.", declineNeedsNote: "اكتب سبب الرفض لتعدّل الورشة عرضها.", approvedOk: "اعتُمد عرض الورشة.", declinedOk: "أُرسل الرفض للورشة.",
      wsNote: "ملاحظة الورشة", yourNote: "ملاحظتك", reviewWsQuote: "مراجعة عرض الورشة", wsQuoteIn: "وصل عرض من الورشة",
      rs_none: "لم تُحوّل لورشة", rs_assigned: "عند الورشة", rs_estimating: "الورشة تسعّر", rs_rfq: "بانتظار أسعار الموردين", rs_submitted: "عرض الورشة بانتظارك", rs_approved: "عرض الورشة معتمد", rs_declined: "عرض الورشة مرفوض",
      oem: "وكالة", aftermarket: "تجاري", used: "مستعمل", superseded2: "استُبدل", useRepair: "بناء عرض السائق من عرض الورشة",
      "repair:assigned": "حُوّلت لورشة", "repair:reassigned": "حُوّلت لورشة أخرى", "repair:rfq": "طلبت الورشة أسعار قطع", "repair:offer": "وصل عرض مورد", "repair:offer-updated": "عدّل مورد عرضه",
      "repair:submitted": "أرسلت الورشة عرضها", "repair:approved": "اعتُمد عرض الورشة", "repair:declined": "رُفض عرض الورشة",
    },
    en: {
      brand: "Tammat", desk: "Motor claims desk", signinTitle: "Claims staff sign-in", signinBody: "Enter your insurer access code.",
      signin: "Sign in", signout: "Sign out", proto: "Prototype. Not affiliated with Najm or any insurer.", wrongCode: "Wrong code.", tooMany: "Too many attempts, wait 15 minutes.",
      namePh: "Your name (shown in the claim log)", codePh: "Access code", live: "Live", offline: "Offline",
      inbox: "Claims inbox", dashboard: "Performance", inboxSub: "Every report a driver sends arrives here as a claim, live.",
      kOpen: "Open claims", kNew: "Waiting for review", kAwait: "Quotes with the driver", kApproved: "Driver approved", kValue: "Value of quotes sent",
      searchPh: "Search by reference, name, plate or vehicle", all: "All",
      thRef: "Reference", thDriver: "Driver", thVehicle: "Vehicle", thStatus: "Status", thQuote: "Quote", thAge: "Age", thOwner: "Owner",
      emptyTitle: "No claims yet", emptyBody: "Send a report from the driver app and it shows up here within seconds.",
      received: "Received", reviewing: "In review", info_requested: "Waiting for info", quoted: "Quote sent", approved: "Driver approved", declined: "Driver declined",
      authorized: "Repair authorized", settled: "Settled", closed: "Closed",
      back: "Claims inbox", startReview: "Start review", requestInfo: "Request info", authorize: "Authorize repair", settle: "Settle", close: "Close", assignMe: "Assign to me",
      tOverview: "Overview", tEvidence: "Evidence", tEstimate: "Assessor estimate", tQuote: "Quotation", tMessages: "Messages", tTimeline: "Log",
      vehicle: "Vehicle", driver: "Driver", accident: "Accident", name: "Name", mobile: "Mobile", plate: "Plate", vin: "VIN", color: "Colour",
      when: "When", where: "Where", map: "Map", najmNo: "Najm report no.", statement: "Driver statement", otherParty: "Other party", involved: "Other party",
      liability: "Liability per Najm", liabilityNote: "Najm issues the liability decision. Record only what its report says.", ratio: "Our customer's share", unknownYet: "Not issued yet",
      coverage: "Coverage", policy: "Policy no.", policyType: "Policy type", comp: "Comprehensive", tpl: "Third party", valid: "Policy in force", save: "Save", saved: "Saved",
      photos: "photos", verified: "Verified", unverified: "Unverified", damage: "Damage", missing: "Not received", noPhotos: "No photos received yet.",
      estNone: "The assessor hasn't started an estimate. You can build the quote by hand.", estFrom: "Evaluation centre estimate", useEstimate: "Use the assessor's estimate in the quote",
      part: "Part / work", action: "Action", qty: "Qty", unit: "Part price", hours: "Hours", lineTotal: "Total",
      replace: "Replace", repair: "Repair", paint: "Paint", check: "Inspect", addLine: "Add line", quickAdd: "Quick add",
      laborRate: "Labour rate / hr", deductible: "Customer deductible", workshop: "Workshop", workshopPh: "Search the approved network", validDays: "Valid for (days)",
      note: "Note to the customer", parts: "Parts", labor: "Labour", subtotal: "Before VAT", vat: "VAT 15%", total: "Total", insurerPays: "Insurer pays", customerPays: "Customer pays",
      sendQuote: "Send quote to customer", sendRevised: "Send revised quote", confirmSend: "The quote goes to the driver's app at once to approve or decline. Send?",
      quoteSent: "The quote reached the driver's app.", versions: "Quote versions", v: "Version", sent: "Sent", superseded: "Replaced", driverNote: "Driver's note",
      msgPh: "Write to the driver", send: "Send", noMsgs: "No messages yet.", you: "Insurer", drv: "Driver",
      newClaim: "New claim", driverApproved: "The driver approved the quote", driverDeclined: "The driver declined the quote", driverMsg: "Message from the driver", open: "Open",
      byStatus: "Claims by status", feed: "Latest events", approvalRate: "Driver approval rate", avgQuote: "Average quote", sar: "SAR",
      needLine: "Add at least one line.", needLogin: "Session ended, sign in again.", failed: "Couldn't save, try again.",
      "received:": "Report received", "photo:verified": "Verified photo", "photo:unverified": "Unverified photo", "quote:sent": "Quote sent", "quote:approved": "Driver approved the quote", "quote:declined": "Driver declined the quote",
      evStatus: "Evaluation centre", evNone: "Not at the centre yet", demo: "Demo", unread: "unread", hoursShort: "h", daysShort: "d", minShort: "m",
      tRepair: "Repair & workshop", sendToWs: "Send the car to a workshop", sendToWsB: "Pick a certified workshop. It adds the damaged parts, asks suppliers for their prices, then sends you its quote to approve or decline.",
      onTammat: "Workshops with a Tammat account", noAccount: "This workshop has no Tammat account yet, so it can't open the case.", sendWs: "Send to workshop", wsSent: "The car was sent to the workshop.", changeWs: "Change workshop", changeWsQ: "Send the car to another workshop? Pricing starts over at the new workshop.",
      assignedAt: "Sent on", rfqs: "Parts price requests", offersN: "supplier offers", wsQuote: "Workshop's quote", noWsQuote: "The workshop hasn't sent its quote yet. It shows up here as soon as they send it.",
      supplier: "Supplier", ownStock: "Workshop's own", paintT: "Paint", approveRepair: "Approve the workshop's quote", declineRepair: "Decline", decisionNote: "Note to the workshop (needed to decline)",
      approveQ: "Approve the workshop's quote? The workshop sees the decision at once and can start the repair.", declineNeedsNote: "Say why you decline it, so the workshop can revise it.", approvedOk: "The workshop's quote is approved.", declinedOk: "The decline reached the workshop.",
      wsNote: "Workshop's note", yourNote: "Your note", reviewWsQuote: "Review the workshop's quote", wsQuoteIn: "A workshop sent its quote",
      rs_none: "No workshop yet", rs_assigned: "With the workshop", rs_estimating: "Workshop pricing", rs_rfq: "Waiting for supplier prices", rs_submitted: "Workshop quote waiting for you", rs_approved: "Workshop quote approved", rs_declined: "Workshop quote declined",
      oem: "Dealer (OEM)", aftermarket: "Aftermarket", used: "Used", superseded2: "Replaced", useRepair: "Build the driver quotation from the workshop's quote",
      "repair:assigned": "Sent to a workshop", "repair:reassigned": "Sent to another workshop", "repair:rfq": "Workshop asked for parts prices", "repair:offer": "A supplier sent an offer", "repair:offer-updated": "A supplier updated its offer",
      "repair:submitted": "Workshop sent its quote", "repair:approved": "Workshop quote approved", "repair:declined": "Workshop quote declined",
    },
  };
  const t = (k) => T[lang][k] ?? T.en[k] ?? k;

  const STATUSES = ["received", "reviewing", "info_requested", "quoted", "approved", "declined", "authorized", "settled", "closed"];
  const OPEN = ["received", "reviewing", "info_requested", "quoted", "approved", "declined", "authorized"];
  const STEPS = ["received", "reviewing", "quoted", "approved", "authorized", "settled"];
  const EV_STATUS = { new: ["جديد", "New"], arrived: ["وصلت السيارة", "Car arrived"], evaluating: ["قيد التقييم", "Evaluating"], awaiting_parts: ["بانتظار القطع", "Awaiting parts"], quoted: ["مسعّر", "Priced"], report_issued: ["التقرير صادر", "Report issued"], closed: ["مغلق", "Closed"] };
  const SHOTS = {
    front: ["الواجهة الأمامية", "Front"], frontRightCorner: ["الزاوية الأمامية اليمين", "Front-right corner"], rightSide: ["الجانب الأيمن", "Right side"],
    rearRightCorner: ["الزاوية الخلفية اليمين", "Rear-right corner"], rear: ["الخلف", "Rear"], rearLeftCorner: ["الزاوية الخلفية اليسار", "Rear-left corner"],
    leftSide: ["الجانب الأيسر", "Left side"], frontLeftCorner: ["الزاوية الأمامية اليسار", "Front-left corner"], roof: ["السقف", "Roof"],
    damageCloseUp: ["لقطة قريبة للضرر", "Damage close-up"], ownPlate: ["لوحة السيارة", "Own plate"], otherPlate: ["لوحة الطرف الثاني", "Other car's plate"], wholeScene: ["المشهد كاملاً", "Whole scene"],
  };
  // Same part ids as the evaluation centre (public/app.js), so its estimate maps line by line.
  const PARTS = {
    frontBumper: ["الصدام الأمامي", "Front bumper"], headlightL: ["الشمعة الأمامية اليسار", "Left headlight"], headlightR: ["الشمعة الأمامية اليمين", "Right headlight"],
    hood: ["الكبوت", "Hood"], fenderFL: ["الرفرف الأمامي اليسار", "Front-left fender"], fenderFR: ["الرفرف الأمامي اليمين", "Front-right fender"],
    windshield: ["الزجاج الأمامي", "Windshield"], mirrorL: ["المرآة اليسار", "Left mirror"], mirrorR: ["المرآة اليمين", "Right mirror"],
    doorFL: ["الباب الأمامي اليسار", "Front-left door"], doorFR: ["الباب الأمامي اليمين", "Front-right door"], roof: ["السقف", "Roof"],
    doorRL: ["الباب الخلفي اليسار", "Rear-left door"], doorRR: ["الباب الخلفي اليمين", "Rear-right door"], quarterL: ["الرفرف الخلفي اليسار", "Rear-left quarter panel"],
    quarterR: ["الرفرف الخلفي اليمين", "Rear-right quarter panel"], rearGlass: ["الزجاج الخلفي", "Rear glass"], trunk: ["الشنطة", "Trunk lid"],
    taillightL: ["الشمعة الخلفية اليسار", "Left taillight"], taillightR: ["الشمعة الخلفية اليمين", "Right taillight"], rearBumper: ["الصدام الخلفي", "Rear bumper"],
  };
  const VAT = 0.15;

  const state = { claims: new Map(), view: "inbox", filter: "open", q: "", current: null, tab: "overview", fresh: new Set(), feed: [] };
  let staffName = localStorage.getItem("tm.ins.name") || "";
  let workshops = null, partnerWs = new Set(), partnerList = [];
  // Demo workshops (named in WORKSHOP_CODES, not in the directory) join the picker once both lists are in.
  const mergeDemo = () => { if (!workshops) return; for (const p of partnerList) if (p.demo && !workshops.some((w) => w.id === p.id)) workshops.unshift({ id: p.id, name: p.name, city: { ar: "", en: "" } }); };

  /* ---------- helpers ---------- */
  const money = (n) => (n == null || isNaN(n) ? "—" : Number(n).toLocaleString("en-US", { minimumFractionDigits: 0, maximumFractionDigits: 2 }));
  const r2 = (n) => Math.round(n * 100) / 100;
  const fmtTime = (iso) => { if (!iso) return "—"; const d = new Date(iso); return isNaN(d) ? "—" : d.toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn-ca-gregory" : "en-GB", { dateStyle: "medium", timeStyle: "short" }); };
  const age = (iso) => {
    const m = Math.max(0, (Date.now() - new Date(iso)) / 60000);
    if (m < 60) return `${Math.round(m)}${t("minShort")}`;
    if (m < 2880) return `${Math.round(m / 60)}${t("hoursShort")}`;
    return `${Math.round(m / 1440)}${t("daysShort")}`;
  };
  const slaClass = (c) => {
    if (!["received", "reviewing", "info_requested"].includes(c.claimStatus)) return "";
    const h = (Date.now() - new Date(c.receivedAt)) / 3.6e6;
    return h < 4 ? "okk" : h < 24 ? "near" : "late";
  };
  const veh = (v) => [v?.make, v?.model, v?.year].filter(Boolean).join(" ") || "—";
  const pill = (s) => `<span class="pill p-${esc(s)}">${esc(t(s))}</span>`;
  const icon = {
    back: '<svg viewBox="0 0 24 24"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>',
    send: '<svg viewBox="0 0 24 24"><path d="M22 2 11 13M22 2l-7 20-4-9-9-4 20-7Z"/></svg>',
    plus: '<svg viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></svg>',
    wand: '<svg viewBox="0 0 24 24"><path d="m15 4 5 5L9 20H4v-5L15 4Z"/></svg>',
    bell: '<svg viewBox="0 0 24 24"><path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10 21h4"/></svg>',
  };

  async function api(path, opts = {}) {
    const r = await fetch(path, { method: opts.method || "GET", credentials: "same-origin", headers: opts.body ? { "Content-Type": "application/json" } : {}, body: opts.body ? JSON.stringify(opts.body) : undefined });
    if (r.status === 401) { showLogin(); throw Object.assign(new Error(t("needLogin")), { status: 401 }); }
    const data = await r.json().catch(() => ({}));
    if (!r.ok) throw Object.assign(new Error(data.error || t("failed")), { status: r.status });
    return data;
  }
  function toast(text, onClick) {
    const el = $("#toast");
    el.innerHTML = `${icon.bell}<span>${esc(text)}</span>`; el.hidden = false; el.onclick = () => { el.hidden = true; onClick?.(); };
    clearTimeout(toast.tm); toast.tm = setTimeout(() => { el.hidden = true; }, 6000);
  }
  function chime() {
    try { const a = new AudioContext(), o = a.createOscillator(), g = a.createGain(); o.connect(g); g.connect(a.destination);
      o.frequency.value = 880; g.gain.setValueAtTime(0.0001, a.currentTime); g.gain.exponentialRampToValueAtTime(0.12, a.currentTime + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, a.currentTime + 0.4);
      o.start(); o.stop(a.currentTime + 0.42); } catch {}
  }

  /* ---------- language ---------- */
  function applyLang() {
    document.documentElement.lang = lang; document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => { el.textContent = t(el.dataset.t); });
    $("#code").placeholder = t("codePh"); $("#staffName").placeholder = t("namePh");
    $("#langBtn").textContent = lang === "ar" ? "EN" : "ع";
    document.title = `${t("brand")} · ${t("desk")}`;
  }

  /* ---------- session ---------- */
  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; $("#staffName").value = staffName; setTimeout(() => $("#code").focus(), 50); }
  async function boot() {
    applyLang();
    const s = await fetch("/api/session", { credentials: "same-origin" }).then((r) => r.json()).catch(() => ({}));
    if (!s.insurer) return showLogin();
    await enter();
  }
  async function enter() {
    $("#login").hidden = true; $("#app").hidden = false;
    const list = await api("/api/claims");
    state.claims = new Map(list.map((c) => [c.id, c]));
    connect(); route();
    fetch("workshops.json").then((r) => r.json()).then((d) => { workshops = d.workshops || []; mergeDemo(); if (["quote", "repair"].includes(state.tab) && state.current) renderClaim(); }).catch(() => { workshops = []; });
    api("/api/partners").then((d) => { partnerList = d.workshops || []; partnerWs = new Set(partnerList.map((w) => w.id)); mergeDemo(); if (state.tab === "repair" && state.current) renderClaim(); }).catch(() => {});
  }
  $("#loginForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const err = $("#loginErr"); err.hidden = true;
    staffName = $("#staffName").value.trim().slice(0, 60); localStorage.setItem("tm.ins.name", staffName);
    const r = await fetch("/api/session", { method: "POST", credentials: "same-origin", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ code: $("#code").value, role: "insurer" }) });
    if (!r.ok) { err.textContent = r.status === 429 ? t("tooMany") : t("wrongCode"); err.hidden = false; return; }
    $("#code").value = ""; enter();
  });
  $("#outBtn").addEventListener("click", async () => { await fetch("/api/session?role=insurer", { method: "DELETE", credentials: "same-origin" }); es?.close(); showLogin(); });
  $("#langBtn").addEventListener("click", () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.ins.lang", lang); applyLang(); render(); });

  /* ---------- live ---------- */
  let es = null;
  function connect() {
    es?.close();
    es = new EventSource("/api/stream?as=insurer");
    es.onopen = () => $("#live").classList.add("on");
    // A dropped stream after a server restart means the session is gone too: back to sign-in.
    es.onerror = () => { $("#live").classList.remove("on");
      fetch("/api/session", { credentials: "same-origin" }).then((r) => r.json()).then((x) => { if (!x.insurer) { es.close(); showLogin(); } }).catch(() => {}); };
    es.addEventListener("claim", (ev) => {
      const { id, summary: s, by } = JSON.parse(ev.data);
      const prev = state.claims.get(id);
      state.claims.set(id, s);
      if (by === clientId) return;
      let note = null;
      if (!prev) note = `${t("newClaim")} · ${s.driverName || s.reference}`;
      else if (prev.claimStatus !== s.claimStatus && s.claimStatus === "approved") note = `${t("driverApproved")} · ${s.reference}`;
      else if (prev.claimStatus !== s.claimStatus && s.claimStatus === "declined") note = `${t("driverDeclined")} · ${s.reference}`;
      else if (prev.repair?.status !== s.repair?.status && s.repair?.status === "submitted") note = `${t("wsQuoteIn")} · ${s.reference}`;
      else if (s.unread > (prev.unread || 0)) note = `${t("driverMsg")} · ${s.driverName || s.reference}`;
      if (note) { state.fresh.add(id); state.feed.unshift({ at: new Date().toISOString(), text: note, id }); state.feed.length = Math.min(state.feed.length, 30); chime(); toast(note, () => openClaim(id)); }
      if (state.current?.id === id) refreshCurrent(); else render();
    });
    // Photo uploads and evaluator changes touch the case, not the claim.
    for (const name of ["photo", "update"]) es.addEventListener(name, (ev) => { const d = JSON.parse(ev.data); if (state.current?.id === d.id && state.tab !== "quote") refreshCurrent(); });
  }
  async function refreshCurrent() {
    if (!state.current) return;
    try { state.current = await api(`/api/claims/${encodeURIComponent(state.current.id)}`); } catch { return; }
    // Keep a half-written quotation and any focused field intact: only repaint the parts that read from the server.
    if (state.tab === "repair" && ["decNote", "wsPick"].includes(document.activeElement?.id)) { renderHead(); return; }
    if (state.tab === "quote" && document.activeElement?.closest?.("#quoteEditor")) { $("#versions") && ($("#versions").innerHTML = versionsHTML()); renderHead(); return; }
    renderClaim();
  }

  /* ---------- routing ---------- */
  function route() {
    const h = decodeURIComponent(location.hash.slice(1));
    if (h.startsWith("claim/")) return openClaim(h.slice(6), true);
    state.view = h === "dashboard" ? "dashboard" : "inbox"; state.current = null; render();
  }
  window.addEventListener("hashchange", route);
  $$(".nav").forEach((b) => b.addEventListener("click", () => { location.hash = b.dataset.view; }));
  function render() {
    $$(".nav").forEach((b) => b.classList.toggle("on", b.dataset.view === (state.current ? "inbox" : state.view)));
    const open = [...state.claims.values()].filter((c) => ["received", "approved", "declined"].includes(c.claimStatus) || c.unread).length;
    $("#navCount").textContent = open || "";
    if (state.current) return renderClaim();
    return state.view === "dashboard" ? renderDashboard() : renderInbox();
  }

  /* ---------- inbox ---------- */
  function kpis(list) {
    const quoted = list.filter((c) => c.quote);
    return [
      ["kOpen", list.filter((c) => OPEN.includes(c.claimStatus)).length, "var(--navy3)"],
      ["kNew", list.filter((c) => c.claimStatus === "received").length, "var(--info)", true],
      ["kAwait", list.filter((c) => c.claimStatus === "quoted").length, "var(--teal)"],
      ["kApproved", list.filter((c) => c.claimStatus === "approved").length, "var(--ok)"],
      ["kValue", `${money(quoted.reduce((a, c) => a + (c.quote.total || 0), 0))} <small style="font-size:13px;font-weight:500">${t("sar")}</small>`, "var(--warn)"],
    ].map(([k, v, col, hot]) => `<div class="kpi${hot && v ? " hot" : ""}" style="--k:${col}"><b class="num">${v}</b><span>${t(k)}</span></div>`).join("");
  }
  function matches(c) {
    const q = state.q.trim().toLowerCase();
    if (state.filter === "open" && !OPEN.includes(c.claimStatus)) return false;
    if (!["open", "all"].includes(state.filter) && c.claimStatus !== state.filter) return false;
    if (!q) return true;
    return [c.reference, c.driverName, c.vehicle?.plate, c.vehicle?.make, c.vehicle?.model, c.address, c.najmRef].some((x) => String(x || "").toLowerCase().includes(q));
  }
  function renderInbox() {
    const list = [...state.claims.values()];
    const shown = list.filter(matches).sort((a, b) => (b.updatedAt || b.receivedAt || "").localeCompare(a.updatedAt || a.receivedAt || ""));
    const count = (f) => list.filter((c) => (f === "open" ? OPEN.includes(c.claimStatus) : f === "all" ? true : c.claimStatus === f)).length;
    const filters = ["open", "received", "reviewing", "quoted", "approved", "declined", "authorized", "all"];
    $("#main").innerHTML = `
      <div class="ph"><div><h1>${t("inbox")}</h1><p>${t("inboxSub")}</p></div></div>
      <div class="kpis">${kpis(list)}</div>
      <div class="toolbar">
        <input id="q" type="search" placeholder="${esc(t("searchPh"))}" value="${esc(state.q)}" />
        <div class="chips">${filters.map((f) => `<button class="chip${state.filter === f ? " on" : ""}" data-f="${f}">${f === "open" ? t("kOpen") : f === "all" ? t("all") : t(f)}<span class="n num">${count(f)}</span></button>`).join("")}</div>
      </div>
      ${shown.length ? `<div class="table-wrap"><table class="table"><thead><tr>
        <th>${t("thRef")}</th><th>${t("thDriver")}</th><th>${t("thVehicle")}</th><th>${t("thStatus")}</th><th>${t("thQuote")}</th><th>${t("thAge")}</th><th>${t("thOwner")}</th></tr></thead>
        <tbody>${shown.map(rowHTML).join("")}</tbody></table></div>`
      : `<div class="card empty"><div class="orb"></div><h2>${t("emptyTitle")}</h2><p>${t("emptyBody")}</p></div>`}`;
    $("#q").addEventListener("input", (e) => { state.q = e.target.value; const pos = e.target.selectionStart; renderInbox(); const q = $("#q"); q.focus(); q.setSelectionRange(pos, pos); });
    $$("[data-f]").forEach((b) => b.addEventListener("click", () => { state.filter = b.dataset.f; renderInbox(); }));
    $$("tr[data-id]").forEach((tr) => tr.addEventListener("click", () => { location.hash = "claim/" + tr.dataset.id; }));
    state.fresh.clear();
  }
  function rowHTML(c) {
    return `<tr data-id="${esc(c.id)}" class="${state.fresh.has(c.id) ? "fresh" : ""}">
      <td><div class="ref">${esc(c.reference || c.id.slice(0, 10))}</div><div class="sub">${fmtTime(c.receivedAt)}${c.demo ? ` · <span class="tagx">${t("demo")}</span>` : ""}</div></td>
      <td><div class="row gap8">${c.unread ? '<i class="dot-unread" title="unread"></i>' : ""}<b style="font-weight:600">${esc(c.driverName || "—")}</b></div><div class="sub">${esc(c.address || "")}</div></td>
      <td>${esc(veh(c.vehicle))}<div class="sub num">${esc(c.vehicle?.plate || "")}</div></td>
      <td>${pill(c.claimStatus)}${c.repair ? `<div class="sub" style="margin-top:4px"><span class="pill p-rs-${esc(c.repair.status)}">${esc(t("rs_" + c.repair.status))}</span></div>` : ""}</td>
      <td class="num">${c.quote ? `<b>${money(c.quote.total)}</b> <span class="sub">${t("sar")} · ${t("v")} ${c.quote.version}</span>` : c.estimate ? `<span class="sub">${t("estFrom")}: ${money(c.estimate)}</span>` : "—"}</td>
      <td><span class="sla ${slaClass(c)} num">${age(c.receivedAt)}</span></td>
      <td>${esc(c.assignee || "—")}</td></tr>`;
  }

  /* ---------- dashboard ---------- */
  function renderDashboard() {
    const list = [...state.claims.values()];
    const max = Math.max(1, ...STATUSES.map((s) => list.filter((c) => c.claimStatus === s).length));
    const answered = list.filter((c) => ["approved", "declined", "authorized", "settled"].includes(c.claimStatus) && c.quote);
    const approvedN = answered.filter((c) => c.claimStatus !== "declined").length;
    const quoted = list.filter((c) => c.quote);
    $("#main").innerHTML = `
      <div class="ph"><div><h1>${t("dashboard")}</h1><p>${t("inboxSub")}</p></div></div>
      <div class="kpis">${kpis(list)}</div>
      <div class="grid2">
        <section class="card"><h3>${t("byStatus")}</h3><div class="bars">${STATUSES.map((s) => { const n = list.filter((c) => c.claimStatus === s).length;
          return `<div class="bar"><span>${t(s)}</span><div class="track"><div class="fill" style="width:${(n / max) * 100}%"></div></div><b class="num">${n}</b></div>`; }).join("")}</div></section>
        <section class="card"><div class="grid2" style="margin-bottom:16px">
            <div class="kpi" style="--k:var(--ok)"><b class="num">${answered.length ? Math.round((approvedN / answered.length) * 100) : 0}%</b><span>${t("approvalRate")}</span></div>
            <div class="kpi" style="--k:var(--teal)"><b class="num">${money(quoted.length ? quoted.reduce((a, c) => a + c.quote.total, 0) / quoted.length : 0)}</b><span>${t("avgQuote")} (${t("sar")})</span></div></div>
          <h3>${t("feed")}</h3><div class="feed">${state.feed.length ? state.feed.slice(0, 10).map((f) => `<div><i></i><div><b style="font-weight:600">${esc(f.text)}</b><div class="sub">${fmtTime(f.at)}</div></div></div>`).join("") : `<p class="note">—</p>`}</div></section>
      </div>`;
  }

  /* ---------- claim ---------- */
  async function openClaim(id, fromRoute = false) {
    if (!fromRoute) { location.hash = "claim/" + id; return; }
    try { state.current = await api(`/api/claims/${encodeURIComponent(id)}`); } catch { location.hash = "inbox"; return; }
    state.view = "inbox";
    if (!["overview", "evidence", "estimate", "repair", "quote", "messages", "timeline"].includes(state.tab)) state.tab = "overview";
    const cl = state.current.claim;
    if (cl.messages?.some((m) => m.from === "driver" && !m.read)) api(`/api/claims/${encodeURIComponent(id)}`, { method: "PATCH", body: { readMessages: true, clientId } }).catch(() => {});
    render(); $("#main").scrollTop = 0; window.scrollTo(0, 0);
  }
  async function patchClaim(body) {
    state.current = await api(`/api/claims/${encodeURIComponent(state.current.id)}`, { method: "PATCH", body: { ...body, by: staffName || "insurer", clientId } });
    state.claims.set(state.current.id, { ...state.claims.get(state.current.id), claimStatus: state.current.claim.status, assignee: state.current.claim.assignee });
    renderClaim();
  }
  function renderClaim() {
    const c = state.current;
    $("#main").innerHTML = `<button class="back" id="backBtn">${icon.back}${t("back")}</button><div id="head"></div>
      <nav class="tabs">${[["overview", "tOverview"], ["evidence", "tEvidence"], ["estimate", "tEstimate"], ["repair", "tRepair"], ["quote", "tQuote"], ["messages", "tMessages"], ["timeline", "tTimeline"]].map(([k, l]) => {
        const unread = k === "messages" ? c.claim.messages.filter((m) => m.from === "driver" && !m.read).length : 0;
        const waiting = k === "repair" && c.repair?.quotes?.at(-1)?.status === "submitted" ? 1 : 0;
        return `<button class="tab${state.tab === k ? " on" : ""}" data-tab="${k}">${t(l)}${unread || waiting ? `<em class="num">${unread || waiting}</em>` : ""}</button>`; }).join("")}</nav>
      <div id="pane"></div>`;
    $("#backBtn").onclick = () => { location.hash = "inbox"; };
    $$("[data-tab]").forEach((b) => b.addEventListener("click", () => { state.tab = b.dataset.tab; renderClaim(); }));
    renderHead();
    const pane = $("#pane");
    ({ overview: paneOverview, evidence: paneEvidence, estimate: paneEstimate, repair: paneRepair, quote: paneQuote, messages: paneMessages, timeline: paneTimeline })[state.tab](pane);
  }
  function renderHead() {
    const c = state.current, cl = c.claim, s = cl.status;
    const stepIdx = { info_requested: 1, declined: 2 }[s] ?? STEPS.indexOf(s);
    const act = [];
    if (cl.assignee !== staffName && staffName) act.push(`<button class="btn ghost sm" data-act="assign">${t("assignMe")}</button>`);
    if (s === "received") act.push(`<button class="btn navy sm" data-act="reviewing">${t("startReview")}</button>`);
    if (["received", "reviewing"].includes(s)) act.push(`<button class="btn ghost sm" data-act="info_requested">${t("requestInfo")}</button>`);
    if (["reviewing", "info_requested", "received", "declined"].includes(s)) act.push(`<button class="btn primary sm" data-act="goquote">${icon.send}${t("tQuote")}</button>`);
    const rs = repairStatus(c);
    if (rs === "submitted") act.push(`<button class="btn primary sm" data-act="gorepair">${t("reviewWsQuote")}</button>`);
    if (s === "approved" || (rs === "approved" && !["authorized", "settled", "closed"].includes(s))) act.push(`<button class="btn primary sm" data-act="authorized">${t("authorize")}</button>`);
    if (s === "authorized") act.push(`<button class="btn navy sm" data-act="settled">${t("settle")}</button>`);
    if (["settled", "declined"].includes(s)) act.push(`<button class="btn ghost sm" data-act="closed">${t("close")}</button>`);
    $("#head").innerHTML = `
      <div class="claim-head"><div>
        <h1><span class="ref" style="font-size:22px">${esc(c.reference || c.id.slice(0, 10))}</span>${pill(s)}${c.demo ? `<span class="tagx">${t("demo")}</span>` : ""}</h1>
        <p class="sub" style="margin:4px 0 0">${esc(c.driver?.name || "—")} · ${esc(veh(c.vehicle))} · <span class="num">${esc(c.vehicle?.plate || "")}</span> · ${t("evStatus")}: ${esc(L(EV_STATUS[c.status] || ["—", "—"]))}${cl.assignee ? ` · ${t("thOwner")}: ${esc(cl.assignee)}` : ""}</p>
      </div><div class="actions">${act.join("")}</div></div>
      <div class="stepper">${STEPS.map((k, i) => `<div class="step ${i < stepIdx ? "done" : i === stepIdx ? "now" : ""}"><i></i>${i === stepIdx && s === "declined" ? t("declined") : i === stepIdx && s === "info_requested" ? t("info_requested") : t(k)}</div>`).join("")}</div>`;
    $$("[data-act]").forEach((b) => b.addEventListener("click", async () => {
      const a = b.dataset.act;
      if (a === "goquote") { state.tab = "quote"; return renderClaim(); }
      if (a === "gorepair") { state.tab = "repair"; return renderClaim(); }
      b.disabled = true;
      try { await patchClaim(a === "assign" ? { assignee: staffName } : { status: a }); } catch (e) { toast(e.message); b.disabled = false; }
    }));
  }

  function paneOverview(pane) {
    const c = state.current, cl = c.claim, d = c.details || {}, ww = d.whenWhere || {}, ov = d.otherVehicle || {}, od = d.otherDriver || {}, pp = d.people || {}, hp = d.happened || {};
    const map = ww.latitude && ww.longitude ? ` <a href="https://maps.google.com/?q=${Number(ww.latitude)},${Number(ww.longitude)}" target="_blank" rel="noopener">${t("map")}</a>` : "";
    const li = cl.liability || {}, co = cl.coverage || {};
    pane.innerHTML = `
      <div class="grid3">
        <section class="card"><h3>${t("vehicle")}</h3><dl class="kv"><dt>${t("vehicle")}</dt><dd>${esc(veh(c.vehicle))}</dd><dt>${t("color")}</dt><dd>${esc(c.vehicle?.color || "—")}</dd>
          <dt>${t("plate")}</dt><dd class="num">${esc(c.vehicle?.plate || "—")}</dd><dt>${t("vin")}</dt><dd class="num">${esc(c.vehicle?.vin || "—")}</dd></dl></section>
        <section class="card"><h3>${t("driver")}</h3><dl class="kv"><dt>${t("name")}</dt><dd>${esc(c.driver?.name || "—")}</dd>
          <dt>${t("mobile")}</dt><dd class="num">${c.driver?.phone ? `<a href="tel:${esc(c.driver.phone)}">${esc(c.driver.phone)}</a>` : "—"}</dd></dl></section>
        <section class="card"><h3>${t("accident")}</h3><dl class="kv"><dt>${t("when")}</dt><dd>${fmtTime(ww.dateTime)}</dd><dt>${t("where")}</dt><dd>${esc(ww.address || "—")}${map}</dd>
          <dt>${t("najmNo")}</dt><dd class="num">${esc(pp.najmReportNumber || "—")}</dd><dt>${t("involved")}</dt><dd>${ov.involved ? esc([ov.make, ov.model, ov.plateLettersAr, ov.plateDigits].filter(Boolean).join(" ") || "✓") : "—"}</dd></dl></section>
      </div>
      <div class="grid2" style="margin-top:16px">
        <section class="card"><h3>${t("liability")}</h3><p class="note" style="margin:0 0 12px">${t("liabilityNote")}</p>
          <div class="grid2"><div class="field"><label>${t("najmNo")}</label><input id="najmRef" class="num" value="${esc(li.najmRef || pp.najmReportNumber || "")}" /></div>
          <div class="field"><label>${t("ratio")}</label><div class="seg" id="ratio">${[null, 0, 25, 50, 75, 100].map((r) => `<button type="button" data-r="${r}" class="${(li.ratio ?? null) === r ? "on" : ""}">${r == null ? t("unknownYet") : r + "%"}</button>`).join("")}</div></div></div>
          <h3 style="margin-top:18px">${t("coverage")}</h3>
          <div class="grid2"><div class="field"><label>${t("policy")}</label><input id="policy" class="num" value="${esc(co.policy || "")}" /></div>
          <div class="field"><label>${t("policyType")}</label><select id="ptype"><option value="">—</option><option value="comprehensive" ${co.type === "comprehensive" ? "selected" : ""}>${t("comp")}</option><option value="tpl" ${co.type === "tpl" ? "selected" : ""}>${t("tpl")}</option></select></div></div>
          <label class="row gap8" style="margin-top:10px"><input type="checkbox" id="pvalid" ${co.valid ? "checked" : ""}/> ${t("valid")}</label>
          <div class="row gap8" style="margin-top:14px"><button class="btn navy sm" id="saveLi">${t("save")}</button><span class="sub" id="liState"></span></div></section>
        <section class="card"><h3>${t("statement")}</h3><div class="statement">${esc(hp.statementText || hp.aiDraftText || "—")}</div></section>
      </div>`;
    let ratio = li.ratio ?? null;
    $$("#ratio button").forEach((b) => b.addEventListener("click", () => { ratio = b.dataset.r === "null" ? null : Number(b.dataset.r); $$("#ratio button").forEach((x) => x.classList.toggle("on", x === b)); }));
    $("#saveLi").onclick = async () => {
      try { await patchClaim({ liability: { najmRef: $("#najmRef").value.trim(), ratio }, coverage: { policy: $("#policy").value.trim(), type: $("#ptype").value, valid: $("#pvalid").checked } }); toast(t("saved")); }
      catch (e) { toast(e.message); }
    };
  }

  function paneEvidence(pane) {
    const c = state.current, shots = (c.shots || []).filter((s) => s.status === "captured");
    pane.innerHTML = shots.length ? `<div class="photos">${shots.map((s) => s.photo
      ? `<button class="ph-card" data-shot="${esc(s.id)}"><img loading="lazy" src="/api/cases/${encodeURIComponent(c.id)}/photos/${encodeURIComponent(s.id)}" alt="" />
          <span class="vf ${s.verified === false ? "no" : ""}">${s.verified === false ? t("unverified") : t("verified")}</span>${s.damage ? `<span class="dmg">${t("damage")}</span>` : ""}
          <span class="cap"><span>${esc(L(SHOTS[s.id] || [s.id, s.id]))}</span></span></button>`
      : `<div class="ph-miss">${esc(L(SHOTS[s.id] || [s.id, s.id]))}<br>${t("missing")}</div>`).join("")}</div>` : `<div class="card empty"><p>${t("noPhotos")}</p></div>`;
    $$("[data-shot]").forEach((b) => b.addEventListener("click", () => {
      $("#lbImg").src = `/api/cases/${encodeURIComponent(c.id)}/photos/${encodeURIComponent(b.dataset.shot)}`; $("#lbCap").textContent = L(SHOTS[b.dataset.shot] || [b.dataset.shot, b.dataset.shot]); $("#lightbox").hidden = false;
    }));
  }
  $("#lbClose").onclick = () => { $("#lightbox").hidden = true; };
  $("#lightbox").addEventListener("click", (e) => { if (e.target.id === "lightbox") $("#lightbox").hidden = true; });

  // The evaluation centre's estimate (public/app.js computeTotals) turned into quotation lines.
  function estimateLines(e) {
    if (!e?.parts) return [];
    const lines = [];
    for (const [id, p] of Object.entries(e.parts)) {
      if (!p.severity) continue;
      const chosen = (e.quotes?.[id] || []).find((x) => x.chosen);
      const name = L(PARTS[id] || [id, id]);
      lines.push({ part: name, action: p.action === "replace" ? "replace" : "repair", qty: 1, price: p.action === "replace" && chosen ? Number(chosen.price) || 0 : 0, hours: Number(p.hours) || 0 });
      if (p.paint) lines.push({ part: `${name} · ${t("paint")}`, action: "paint", qty: 1, price: Number(e.rates?.paint) || 0, hours: 0 });
    }
    return lines;
  }
  function paneEstimate(pane) {
    const e = state.current.evaluation || {}, lines = estimateLines(e), tot = e.totals;
    pane.innerHTML = lines.length ? `<section class="card"><h3>${t("estFrom")}</h3>
      <table class="qtable"><thead><tr><th>${t("part")}</th><th>${t("action")}</th><th>${t("unit")}</th><th>${t("hours")}</th></tr></thead>
      <tbody>${lines.map((l) => `<tr><td>${esc(l.part)}</td><td>${t(l.action)}</td><td class="num">${money(l.price)}</td><td class="num">${l.hours}</td></tr>`).join("")}</tbody></table>
      ${tot ? `<p class="note">${t("total")}: <b class="num">${money(tot.total)}</b> ${t("sar")} (${t("vat")}: ${money(tot.vat)})</p>` : ""}
      <button class="btn primary sm" id="useEst" style="margin-top:12px">${icon.wand}${t("useEstimate")}</button></section>`
      : `<div class="card empty"><p>${t("estNone")}</p></div>`;
    $("#useEst")?.addEventListener("click", () => { const dr = draft(); dr.items = lines.map((l) => ({ ...l })); if (e.rates?.labor) dr.laborRate = Number(e.rates.labor) || dr.laborRate; saveDraft(); state.tab = "quote"; renderClaim(); });
  }

  /* ---------- repair: workshop, suppliers, approval ---------- */
  const repairStatus = (c) => { const r = c.repair; if (!r) return "none"; const q = r.quotes.at(-1);
    if (q && ["submitted", "approved", "declined"].includes(q.status)) return q.status; if (r.rfqs.some((x) => x.status === "open")) return "rfq"; return r.lines.length ? "estimating" : "assigned"; };
  // The approved workshop quote as driver-quotation lines: paint folds into the part's price, labour stays in hours.
  function repairLines(c) {
    const q = c.repair?.quotes?.at(-1);
    if (q?.status !== "approved") return null;
    return q.items.map((i) => ({ part: i.part, action: i.action, qty: i.qty, price: r2(((i.parts || 0) + (i.paintCost || 0)) / (i.qty || 1)), hours: i.hours }));
  }
  function wsPicker(changing) {
    const tam = (workshops || []).filter((w) => partnerWs.has(w.id));
    return `<div class="field"><label>${t("workshop")}</label><input id="wsPick" list="wsPickList" placeholder="${esc(t("workshopPh"))}" />
        <datalist id="wsPickList">${tam.concat((workshops || []).filter((w) => !partnerWs.has(w.id))).slice(0, 900).map((w) => `<option value="${esc(w.name)}">${partnerWs.has(w.id) ? "★ " : ""}${esc(L([w.city?.ar, w.city?.en]))}</option>`).join("")}</datalist></div>
      ${tam.length ? `<p class="sub" style="margin:10px 0 6px">${t("onTammat")}:</p><div class="quick">${tam.map((w) => `<button type="button" data-wsq="${esc(w.id)}">${esc(w.name)} · ${esc(L([w.city?.ar, w.city?.en]))}</button>`).join("")}</div>` : ""}
      <p class="note" id="wsWarn" hidden>${t("noAccount")}</p>
      <div class="row gap8" style="margin-top:12px"><button class="btn primary sm" id="wsSend" disabled>${icon.send}${changing ? t("changeWs") : t("sendWs")}</button></div>`;
  }
  function paneRepair(pane) {
    const c = state.current, r = c.repair, rs = repairStatus(c);
    if (!r) {
      pane.innerHTML = `<section class="card"><h3>${t("sendToWs")}</h3><p class="note" style="margin:0 0 12px">${t("sendToWsB")}</p>${wsPicker(false)}</section>`;
      return bindWsPicker(false);
    }
    const q = r.quotes.at(-1), offers = r.rfqs.reduce((a, x) => a + x.offers.length, 0);
    const kindL = (k) => t(k);
    const items = q ? q.items.map((i) => `<tr><td>${esc(i.part)}<div class="sub">${t(i.action)} · ${t("qty")} <span class="num">${i.qty}</span>${i.paint ? ` · ${t("paintT")}` : ""}</div></td>
        <td>${i.source?.supplierName ? `${esc(i.source.supplierName)}<div class="sub">${kindL(i.source.kind)} · <span class="num">${i.source.days}</span> ${t("daysShort")}</div>` : i.source?.self ? t("ownStock") : "—"}</td>
        <td class="num">${money(i.parts)}</td><td class="num">${money(i.labor)}</td><td class="num">${money(i.paintCost)}</td><td class="num"><b>${money(i.total)}</b></td></tr>`).join("") : "";
    const hist = r.quotes.length > 1 ? `<div class="versions" style="margin-top:12px">${r.quotes.slice(0, -1).reverse().map((x) => `<div class="ver"><span class="vn num">${x.version}</span><div><b class="num">${money(x.totals.total)} ${t("sar")}</b> <span class="sub">· ${fmtTime(x.submittedAt)}</span>${x.insurerNote ? `<div class="note">${t("yourNote")}: ${esc(x.insurerNote)}</div>` : ""}</div><span class="pill p-rs-${esc(x.status === "superseded" ? "none" : x.status)}">${esc(t(x.status === "superseded" ? "superseded2" : "rs_" + x.status))}</span></div>`).join("")}</div>` : "";
    pane.innerHTML = `<div class="grid2">
      <section class="card"><h3>${t("workshop")}</h3><dl class="kv"><dt>${t("workshop")}</dt><dd>${esc(r.workshop.name)}${partnerWs.has(r.workshop.id) ? "" : ` <span class="tagx">${t("noAccount")}</span>`}</dd>
        <dt>${t("where")}</dt><dd>${esc(r.workshop.city || "—")}</dd><dt>${t("assignedAt")}</dt><dd>${fmtTime(r.assignedAt)}</dd>
        <dt>${t("thStatus")}</dt><dd><span class="pill p-rs-${esc(rs)}">${esc(t("rs_" + rs))}</span></dd>
        <dt>${t("rfqs")}</dt><dd class="num">${r.rfqs.length} · ${offers} ${t("offersN")}</dd></dl>
        ${rs !== "approved" ? `<details style="margin-top:12px"><summary class="sub" style="cursor:pointer">${t("changeWs")}</summary><div style="margin-top:10px">${wsPicker(true)}</div></details>` : ""}</section>
      <section class="card"><h3>${t("wsQuote")}${q ? ` <span class="sub">· ${t("v")} <span class="num">${q.version}</span> · ${fmtTime(q.submittedAt)}</span>` : ""}</h3>
        ${q ? `<div class="rep-tot"><div class="t-big"><span>${t("total")}</span><b class="num">${money(q.totals.total)} <small style="font-size:13px">${t("sar")}</small></b></div>
          <div class="t-row"><span>${t("parts")}</span><b class="num">${money(q.totals.parts)}</b></div><div class="t-row"><span>${t("labor")}</span><b class="num">${money(q.totals.labor)}</b></div>
          <div class="t-row"><span>${t("paintT")}</span><b class="num">${money(q.totals.paint)}</b></div><div class="t-row"><span>${t("vat")}</span><b class="num">${money(q.totals.vat)}</b></div></div>
          ${q.note ? `<p class="note">${t("wsNote")}: ${esc(q.note)}</p>` : ""}
          ${q.status === "submitted" ? `<div class="field" style="margin-top:12px"><label for="decNote">${t("decisionNote")}</label><textarea id="decNote" maxlength="1000" rows="2"></textarea></div>
            <div class="row gap8" style="margin-top:10px"><button class="btn primary sm" id="repApprove">${t("approveRepair")}</button><button class="btn ghost sm" id="repDecline">${t("declineRepair")}</button></div>`
          : `<p style="margin-top:10px"><span class="pill p-rs-${esc(q.status)}">${esc(t("rs_" + q.status))}</span>${q.insurerNote ? ` <span class="note">${t("yourNote")}: ${esc(q.insurerNote)}</span>` : ""}</p>`}
          ${q.status === "approved" && !c.claim.quotes.length ? `<button class="btn ghost sm" id="useRepair" style="margin-top:10px">${icon.wand}${t("useRepair")}</button>` : ""}`
        : `<p class="note">${t("noWsQuote")}</p>`}</section></div>
      ${q ? `<section class="card" style="margin-top:16px"><table class="qtable"><thead><tr><th style="width:30%">${t("part")}</th><th>${t("supplier")}</th><th>${t("parts")}</th><th>${t("labor")}</th><th>${t("paintT")}</th><th>${t("total")}</th></tr></thead><tbody>${items}</tbody></table>${hist}</section>` : ""}`;
    bindWsPicker(true);
    const decide = async (decision) => {
      const note = $("#decNote").value.trim();
      if (decision === "decline" && !note) { toast(t("declineNeedsNote")); $("#decNote").focus(); return; }
      if (decision === "approve" && !confirm(t("approveQ"))) return;
      $$("#repApprove, #repDecline").forEach((b) => (b.disabled = true));
      try {
        state.current = await api(`/api/claims/${encodeURIComponent(c.id)}/repair-decision`, { method: "POST", body: { quoteId: q.id, decision, note, by: staffName || "insurer" } });
        toast(t(decision === "approve" ? "approvedOk" : "declinedOk")); renderClaim();
      } catch (e) { toast(e.message); $$("#repApprove, #repDecline").forEach((b) => (b.disabled = false)); }
    };
    $("#repApprove")?.addEventListener("click", () => decide("approve"));
    $("#repDecline")?.addEventListener("click", () => decide("decline"));
    $("#useRepair")?.addEventListener("click", () => { drafts.delete(c.id); localStorage.removeItem("tm.ins.draft." + c.id); state.tab = "quote"; renderClaim(); });
  }
  function bindWsPicker(changing) {
    const inp = $("#wsPick"); if (!inp) return;
    let chosen = null;
    const pick = (w) => { chosen = w; $("#wsSend").disabled = !w; $("#wsWarn").hidden = !w || partnerWs.has(w.id); };
    inp.addEventListener("input", () => pick((workshops || []).find((w) => w.name === inp.value) || null));
    $$("[data-wsq]").forEach((b) => b.addEventListener("click", () => { const w = (workshops || []).find((x) => x.id === b.dataset.wsq); if (w) { inp.value = w.name; pick(w); } }));
    $("#wsSend").addEventListener("click", async () => {
      if (!chosen || (changing && !confirm(t("changeWsQ")))) return;
      $("#wsSend").disabled = true;
      try { state.current = await api(`/api/claims/${encodeURIComponent(state.current.id)}/workshop`, { method: "POST", body: { workshopId: chosen.id, by: staffName || "insurer" } }); toast(t("wsSent")); renderClaim(); }
      catch (e) { toast(e.message); $("#wsSend").disabled = false; }
    });
  }

  /* ---------- quotation ---------- */
  const drafts = new Map();
  function draft() {
    const id = state.current.id;
    if (!drafts.has(id)) {
      let d = null; try { d = JSON.parse(localStorage.getItem("tm.ins.draft." + id)); } catch {}
      const last = state.current.claim.quotes.at(-1);
      d ||= last ? { items: last.items.map((i) => ({ ...i })), laborRate: last.laborRate, deductible: last.totals.deductible, workshop: { ...last.workshop }, note: "", validDays: last.validDays }
        : repairLines(state.current) ? { items: repairLines(state.current), laborRate: state.current.repair.quotes.at(-1).laborRate, deductible: 500, workshop: { id: state.current.repair.workshop.id, name: state.current.repair.workshop.name, city: state.current.repair.workshop.city }, note: "", validDays: 14 }
        : { items: estimateLines(state.current.evaluation), laborRate: Number(state.current.evaluation?.rates?.labor) || 180, deductible: 500, workshop: {}, note: "", validDays: 14 };
      drafts.set(id, d);
    }
    return drafts.get(id);
  }
  const saveDraft = () => localStorage.setItem("tm.ins.draft." + state.current.id, JSON.stringify(draft()));
  function totals(d) {
    const parts = r2(d.items.reduce((a, i) => a + (Number(i.qty) || 0) * (Number(i.price) || 0), 0));
    const labor = r2(d.items.reduce((a, i) => a + (Number(i.hours) || 0), 0) * (Number(d.laborRate) || 0));
    const subtotal = r2(parts + labor), vat = r2(subtotal * VAT), total = r2(subtotal + vat), ded = r2(Math.min(total, Number(d.deductible) || 0));
    return { parts, labor, subtotal, vat, total, deductible: ded, insurerPays: r2(total - ded), customerPays: ded };
  }
  function versionsHTML() {
    const qs = state.current.claim.quotes.slice().reverse();
    if (!qs.length) return "";
    return `<section class="card" style="margin-top:16px"><h3>${t("versions")}</h3><div class="versions">${qs.map((q) => `
      <div class="ver"><span class="vn num">${q.version}</span><div><b class="num">${money(q.totals.total)} ${t("sar")}</b> <span class="sub">· ${esc(q.workshop?.name || "—")} · ${fmtTime(q.sentAt)}</span>
        ${q.driverNote ? `<div class="note">${t("driverNote")}: ${esc(q.driverNote)}</div>` : ""}</div>
        <span class="pill p-${q.status === "sent" ? "quoted" : q.status === "superseded" ? "closed" : q.status}">${t(q.status === "sent" ? "sent" : q.status)}</span></div>`).join("")}</div></section>`;
  }
  function paneQuote(pane) {
    const d = draft(), cl = state.current.claim;
    const locked = ["approved", "authorized", "settled", "closed"].includes(cl.status);
    const quick = Object.entries(PARTS).slice(0, 12);
    pane.innerHTML = `<div class="qgrid" id="quoteEditor">
      <section class="card"><div class="row between wrap gap8" style="margin-bottom:8px"><h3 style="margin:0">${t("tQuote")}</h3>
          ${estimateLines(state.current.evaluation).length ? `<button class="btn ghost sm" id="fromEst" ${locked ? "disabled" : ""}>${icon.wand}${t("useEstimate")}</button>` : ""}</div>
        <table class="qtable"><thead><tr><th style="width:38%">${t("part")}</th><th>${t("action")}</th><th style="width:60px">${t("qty")}</th><th>${t("unit")}</th><th style="width:70px">${t("hours")}</th><th style="text-align:end">${t("lineTotal")}</th><th></th></tr></thead>
          <tbody id="lines"></tbody></table>
        <button class="btn ghost sm" id="addLine" style="margin-top:10px" ${locked ? "disabled" : ""}>${icon.plus}${t("addLine")}</button>
        <div class="quick"><span class="sub" style="align-self:center">${t("quickAdd")}:</span>${quick.map(([k, n]) => `<button data-quick="${k}" ${locked ? "disabled" : ""}>${esc(L(n))}</button>`).join("")}</div>
        <div class="grid2" style="margin-top:18px">
          <div class="field"><label>${t("workshop")}</label><input id="ws" list="wsList" placeholder="${esc(t("workshopPh"))}" value="${esc(d.workshop?.name || "")}" ${locked ? "disabled" : ""}/>
            <datalist id="wsList">${(workshops || []).slice(0, 900).map((w) => `<option value="${esc(w.name)}">${esc(L([w.city?.ar, w.city?.en]))}</option>`).join("")}</datalist></div>
          <div class="field"><label>${t("note")}</label><input id="qnote" value="${esc(d.note || "")}" ${locked ? "disabled" : ""}/></div>
        </div>
      </section>
      <aside class="totals" id="totals"></aside></div><div id="versions">${versionsHTML()}</div>`;
    const drawLines = () => {
      $("#lines").innerHTML = d.items.map((i, n) => `<tr data-n="${n}">
        <td><input data-k="part" value="${esc(i.part)}" ${locked ? "disabled" : ""}/></td>
        <td><select data-k="action" ${locked ? "disabled" : ""}>${["replace", "repair", "paint", "check"].map((a) => `<option value="${a}" ${i.action === a ? "selected" : ""}>${t(a)}</option>`).join("")}</select></td>
        <td><input data-k="qty" class="n" inputmode="numeric" value="${esc(i.qty)}" ${locked ? "disabled" : ""}/></td>
        <td><input data-k="price" class="n" inputmode="decimal" value="${esc(i.price)}" ${locked ? "disabled" : ""}/></td>
        <td><input data-k="hours" class="n" inputmode="decimal" value="${esc(i.hours)}" ${locked ? "disabled" : ""}/></td>
        <td class="lt num">${money((Number(i.qty) || 0) * (Number(i.price) || 0) + (Number(i.hours) || 0) * (Number(d.laborRate) || 0))}</td>
        <td>${locked ? "" : `<button class="x" data-del="${n}" aria-label="remove">×</button>`}</td></tr>`).join("");
    };
    const drawTotals = () => {
      const tt = totals(d), revised = cl.quotes.length > 0;
      $("#totals").innerHTML = `
        <div class="field"><label>${t("laborRate")} (${t("sar")})</label><input id="rate" class="num" inputmode="decimal" value="${esc(d.laborRate)}" ${locked ? "disabled" : ""}/></div>
        <div class="t-row"><span>${t("parts")}</span><b class="num">${money(tt.parts)}</b></div>
        <div class="t-row"><span>${t("labor")}</span><b class="num">${money(tt.labor)}</b></div>
        <div class="t-row"><span>${t("subtotal")}</span><b class="num">${money(tt.subtotal)}</b></div>
        <div class="t-row"><span>${t("vat")}</span><b class="num">${money(tt.vat)}</b></div>
        <div class="t-big"><span>${t("total")}</span><b class="num">${money(tt.total)} <small style="font-size:13px">${t("sar")}</small></b></div>
        <div class="field"><label>${t("deductible")} (${t("sar")})</label><input id="ded" class="num" inputmode="decimal" value="${esc(d.deductible)}" ${locked ? "disabled" : ""}/></div>
        <div class="split"><div>${t("insurerPays")}<b class="num">${money(tt.insurerPays)}</b></div><div>${t("customerPays")}<b class="num">${money(tt.customerPays)}</b></div></div>
        <div class="field"><label>${t("validDays")}</label><input id="valid" class="num" inputmode="numeric" value="${esc(d.validDays)}" ${locked ? "disabled" : ""}/></div>
        ${locked ? "" : `<button class="btn primary" id="sendQ" style="margin-top:4px">${icon.send}${revised ? t("sendRevised") : t("sendQuote")}</button>`}`;
      bindTotals();
    };
    const bindTotals = () => {
      for (const [sel, key] of [["#rate", "laborRate"], ["#ded", "deductible"], ["#valid", "validDays"]]) $(sel)?.addEventListener("input", (e) => {
        d[key] = e.target.value; saveDraft(); refreshNumbers();
      });
      $("#sendQ")?.addEventListener("click", sendQuote);
    };
    // Typing must not rebuild the inputs (that would drop focus): update the computed cells only.
    const refreshNumbers = () => {
      $$("#lines tr").forEach((tr) => { const i = d.items[tr.dataset.n]; tr.querySelector(".lt").textContent = money((Number(i.qty) || 0) * (Number(i.price) || 0) + (Number(i.hours) || 0) * (Number(d.laborRate) || 0)); });
      const tt = totals(d), b = $$("#totals .t-row b, #totals .t-big b, #totals .split b");
      [tt.parts, tt.labor, tt.subtotal, tt.vat].forEach((v, k) => { b[k].textContent = money(v); });
      b[4].innerHTML = `${money(tt.total)} <small style="font-size:13px">${t("sar")}</small>`; b[5].textContent = money(tt.insurerPays); b[6].textContent = money(tt.customerPays);
    };
    drawLines(); drawTotals();
    $("#lines").addEventListener("input", (e) => {
      const k = e.target.dataset.k, n = e.target.closest("tr")?.dataset.n; if (!k || n == null) return;
      d.items[n][k] = e.target.value; saveDraft(); refreshNumbers();
    });
    $("#lines").addEventListener("click", (e) => { const n = e.target.dataset?.del; if (n == null) return; d.items.splice(Number(n), 1); saveDraft(); drawLines(); refreshNumbers(); });
    $("#addLine")?.addEventListener("click", () => { d.items.push({ part: "", action: "repair", qty: 1, price: 0, hours: 1 }); saveDraft(); drawLines(); refreshNumbers(); $$("#lines tr:last-child input")[0]?.focus(); });
    $$("[data-quick]").forEach((b) => b.addEventListener("click", () => { d.items.push({ part: L(PARTS[b.dataset.quick]), action: "replace", qty: 1, price: 0, hours: 1 }); saveDraft(); drawLines(); refreshNumbers(); }));
    $("#fromEst")?.addEventListener("click", () => { d.items = estimateLines(state.current.evaluation); saveDraft(); drawLines(); refreshNumbers(); });
    $("#ws")?.addEventListener("input", (e) => { const w = (workshops || []).find((x) => x.name === e.target.value); d.workshop = w ? { id: w.id, name: w.name, city: L([w.city?.ar, w.city?.en]) } : { name: e.target.value }; saveDraft(); });
    $("#qnote")?.addEventListener("input", (e) => { d.note = e.target.value; saveDraft(); });
  }
  async function sendQuote() {
    const d = draft(), items = d.items.filter((i) => String(i.part).trim());
    if (!items.length) return toast(t("needLine"));
    if (!confirm(t("confirmSend"))) return;
    const btn = $("#sendQ"); btn.disabled = true; btn.innerHTML = `<span class="spin"></span>`;
    try {
      state.current = await api(`/api/claims/${encodeURIComponent(state.current.id)}/quotes`, { method: "POST", body: {
        items: items.map((i) => ({ part: i.part, action: i.action, qty: Number(i.qty) || 1, price: Number(i.price) || 0, hours: Number(i.hours) || 0 })),
        laborRate: Number(d.laborRate) || 0, deductible: Number(d.deductible) || 0, validDays: Number(d.validDays) || 14, workshop: d.workshop || {}, note: d.note || "", by: staffName || "insurer", clientId } });
      localStorage.removeItem("tm.ins.draft." + state.current.id); drafts.delete(state.current.id);
      toast(t("quoteSent")); renderClaim();
    } catch (e) { toast(e.message); btn.disabled = false; btn.textContent = t("sendQuote"); }
  }

  function paneMessages(pane) {
    const msgs = state.current.claim.messages;
    pane.innerHTML = `<section class="card"><div class="chat" id="chat">${msgs.length ? msgs.map((m) => `<div class="msg ${m.from === "insurer" ? "me" : ""}">${esc(m.text)}<small>${m.from === "insurer" ? t("you") : t("drv")} · ${fmtTime(m.at)}</small></div>`).join("") : `<p class="note">${t("noMsgs")}</p>`}</div>
      <form class="compose" id="compose"><input id="msg" placeholder="${esc(t("msgPh"))}" autocomplete="off" /><button class="btn primary">${icon.send}${t("send")}</button></form></section>`;
    const chat = $("#chat"); chat.scrollTop = chat.scrollHeight;
    $("#compose").addEventListener("submit", async (e) => {
      e.preventDefault(); const text = $("#msg").value.trim(); if (!text) return;
      try { state.current = await api(`/api/claims/${encodeURIComponent(state.current.id)}/messages`, { method: "POST", body: { text, clientId } }); renderClaim(); $("#msg").focus(); } catch (er) { toast(er.message); }
    });
  }
  function paneTimeline(pane) {
    const label = (x) => {
      if (x.event.startsWith("claim:")) return t(x.event.slice(6));
      if (x.event.startsWith("status:")) return `${t("evStatus")}: ${L(EV_STATUS[x.event.slice(7)] || [x.event, x.event])}`;
      if (x.event === "received") return t("received:");
      return T[lang][x.event] || x.event;
    };
    pane.innerHTML = `<section class="card"><ul class="tl">${(state.current.timeline || []).slice().reverse().map((x) => `<li><b style="font-weight:600">${esc(label(x))}</b>${x.total ? ` · <span class="num">${money(x.total)} ${t("sar")}</span>` : ""}<small>${fmtTime(x.at)} · ${esc(x.by || "")}</small></li>`).join("")}</ul></section>`;
  }

  boot();
})();
