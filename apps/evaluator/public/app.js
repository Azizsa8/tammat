/* Tammat evaluation-centre portal. Vanilla JS; talks to ../server.js. */
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const clientId = Math.random().toString(36).slice(2, 10);

  let lang = localStorage.getItem("tm.eval.lang") || "ar";
  let cases = [];
  let filter = "all";
  let query = "";
  let current = null;
  let tab = "overview";
  let selPart = null;
  let saveTimer = null;
  let saving = false;
  let audio = null;

  /* ---------- copy ---------- */
  const D = {
    centre: ["مركز التقييم", "Evaluation centre"], signinTitle: ["دخول المقيّمين", "Evaluator sign in"],
    signinBody: ["أدخل رمز الدخول الخاص بمركز التقييم.", "Enter your evaluation centre access code."], signin: ["دخول", "Sign in"],
    wrongCode: ["الرمز غير صحيح.", "That code is not right."], proto: ["نموذج أولي. لا يرتبط رسمياً بنجم أو أي جهة.", "Prototype. Not affiliated with Najm or any authority."],
    live: ["مباشر", "Live"], searchPh: ["ابحث برقم البلاغ أو اللوحة أو الاسم", "Search reference, plate or name"],
    emptyTitle: ["بانتظار البلاغات", "Waiting for reports"], emptyBody: ["أي بلاغ يرسله سائق من تطبيق تمّت يظهر هنا مباشرة، وصوره تكتمل أمامك وهي ترتفع.", "Any report a driver sends from the Tammat app appears here at once, and its photos fill in as they upload."],
    all: ["الكل", "All"], new: ["في الطريق للمركز", "On the way"], arrived: ["وصلت المركز", "At the centre"],
    checkIn: ["سجّل وصول السيارة", "Check the car in"], towed: ["وصلت بالسطحة", "Arrived on a tow truck"], driven: ["وصلت بقيادة صاحبها", "Driven in by the owner"],
    arrivalTitle: ["وصول السيارة للمركز", "Arrival at the centre"], arrivalWait: ["البلاغ وصل من موقع الحادث. السيارة في الطريق للمركز بالسطحة أو بقيادة صاحبها.", "The report came in from the scene. The car is on its way, on a tow truck or driven by its owner."],
    "arrived:towed": ["وصلت السيارة بالسطحة", "Car arrived on a tow truck"], "arrived:driven": ["وصلت السيارة بقيادة صاحبها", "Car driven in by the owner"], evaluating: ["قيد التقييم", "Evaluating"], awaiting_parts: ["بانتظار عروض القطع", "Awaiting parts quotes"],
    quoted: ["تم التسعير", "Quoted"], report_issued: ["صدر التقرير", "Report issued"], closed: ["مغلق", "Closed"],
    statNew: ["جديدة", "New"], statOpen: ["مفتوحة", "Open"], statToday: ["اليوم", "Today"],
    overview: ["الملخص", "Overview"], photos: ["الصور", "Photos"], damage: ["الأضرار", "Damage"], sourcing: ["القطع والتوريد", "Parts & sourcing"],
    estimate: ["التسعير", "Estimate"], messages: ["المراسلات", "Messages"], report: ["التقرير", "Report"],
    startEval: ["ابدأ التقييم", "Start evaluation"], requestQuotes: ["اطلب عروض القطع", "Request parts quotes"], markQuoted: ["اعتمد التسعير", "Approve estimate"],
    issue: ["أصدر التقرير", "Issue report"], closeCase: ["أغلق الملف", "Close file"], reopen: ["أعد فتح الملف", "Reopen"],
    vehicle: ["المركبة", "Vehicle"], driver: ["السائق", "Driver"], accident: ["الحادث", "Accident"], otherParty: ["الطرف الثاني", "Other party"],
    people: ["الأشخاص والجهات", "People and authorities"], statement: ["أقوال السائق", "Driver's statement"], integrity: ["سلامة الأدلة", "Evidence integrity"], timeline: ["سجل الملف", "File history"],
    make: ["الصنع والطراز", "Make and model"], year: ["السنة", "Year"], color: ["اللون", "Colour"], plate: ["اللوحة", "Plate"], vin: ["رقم الهيكل", "VIN"],
    name: ["الاسم", "Name"], mobile: ["الجوال", "Mobile"], when: ["الوقت", "Time"], where: ["الموقع", "Location"], road: ["نوع الطريق", "Road type"], map: ["افتح الخريطة", "Open map"],
    involved: ["سيارة ثانية", "Second vehicle"], hitRun: ["هروب الطرف الثاني", "Hit and run"], insurer: ["شركة التأمين", "Insurer"], policy: ["رقم الوثيقة", "Policy number"], nationalId: ["الهوية", "ID"],
    ownPass: ["ركاب السائق", "Driver's passengers"], otherPass: ["ركاب الطرف الثاني", "Other passengers"], witnesses: ["الشهود", "Witnesses"], authorities: ["حضور الجهات", "Authorities attended"], najmNo: ["رقم بلاغ نجم", "Najm report no."],
    root: ["البصمة الجذرية", "Root fingerprint"], verified: ["مطابقة للبصمة", "match their fingerprint"], photosOf: ["صور وصلت", "photos received"],
    yes: ["نعم", "Yes"], no: ["لا", "No"], none: ["—", "—"],
    uploading: ["ترتفع…", "Uploading…"], skipped: ["تم تخطيها", "Skipped"], pending: ["لم تُلتقط", "Not taken"], damageFlag: ["ضرر", "Damage"],
    part: ["القطعة", "Part"], severity: ["الضرر", "Damage"], action: ["الإجراء", "Action"], hours: ["ساعات العمل", "Labour hours"], paint: ["دهان", "Paint"], notes: ["ملاحظات", "Notes"],
    sev0: ["سليم", "None"], sev1: ["خفيف", "Light"], sev2: ["متوسط", "Medium"], sev3: ["شديد", "Severe"],
    repair: ["إصلاح", "Repair"], replace: ["تبديل", "Replace"], noAction: ["—", "—"], relatedPhotos: ["صور هذه القطعة", "Photos of this part"],
    pickPart: ["اختر قطعة من الرسم أو الجدول.", "Pick a part on the drawing or in the table."], front: ["الأمام", "Front"], rear: ["الخلف", "Rear"],
    srcEmpty: ["ما فيه قطع للتبديل بعد. حدّد الإجراء «تبديل» لأي قطعة في تبويب الأضرار.", "No parts to replace yet. Set the action to Replace for a part in the Damage tab."],
    supplier: ["المورّد", "Supplier"], kind: ["النوع", "Type"], price: ["السعر (ريال)", "Price (SAR)"], days: ["التوفر (أيام)", "Lead time (days)"],
    oem: ["أصلي (وكالة)", "OEM"], aftermarket: ["تجاري", "Aftermarket"], used: ["مستعمل (تشليح)", "Used"], addQuote: ["أضف عرض", "Add quote"],
    best: ["أقل سعر", "Lowest price"], fastest: ["أسرع توفر", "Fastest"], chosen: ["المختار", "Chosen"],
    rates: ["الأسعار المعتمدة", "Rates"], laborRate: ["سعر ساعة العمل (ريال)", "Labour rate (SAR/hour)"], paintRate: ["دهان القطعة (ريال)", "Paint per panel (SAR)"], vat: ["ضريبة القيمة المضافة", "VAT"],
    partsCost: ["القطع", "Parts"], laborCost: ["العمل", "Labour"], paintCost: ["الدهان", "Paint"], subtotal: ["المجموع قبل الضريبة", "Subtotal"], total: ["الإجمالي", "Total"],
    noQuote: ["بدون عرض مختار", "no quote chosen"], estNote: ["تقدير لتكلفة الإصلاح فقط. تحديد المسؤولية يصدر من نجم.", "Repair cost estimate only. Najm issues the liability decision."],
    evaluator: ["اسم المقيّم", "Evaluator name"], generalNotes: ["ملاحظات عامة للتقرير", "General notes for the report"],
    to: ["إلى", "To"], toDriver: ["السائق", "Driver"], toInsurer: ["شركة التأمين", "Insurer"], toWorkshop: ["الورشة", "Workshop"], toNajm: ["نجم", "Najm"],
    send: ["أرسل", "Send"], msgPh: ["اكتب رسالة…", "Write a message…"], noMsgs: ["ما فيه مراسلات بعد.", "No messages yet."],
    msgNote: ["الرسائل محفوظة في ملف الحالة. وصولها لتطبيق السائق يأتي في التحديث القادم.", "Messages are kept in the case file. Delivery to the driver's app comes in the next update."],
    q1: ["نحتاج صورة أقرب للضرر", "We need a closer photo of the damage"], q2: ["تفضل بإحضار السيارة لمركز التقييم", "Please bring the car to the evaluation centre"], q3: ["التقييم جاهز ويمكنك المراجعة", "The evaluation is ready for you to review"],
    print: ["اطبع أو احفظ PDF", "Print or save PDF"], repTitle: ["تقرير تقييم أضرار مركبة", "Vehicle damage evaluation report"], repNo: ["رقم البلاغ", "Report no."], issued: ["تاريخ الإصدار", "Issued"],
    damagedParts: ["القطع المتضررة", "Damaged parts"], evidence: ["الصور المرفقة", "Attached photos"], signEval: ["توقيع المقيّم", "Evaluator signature"], signStamp: ["ختم المركز", "Centre stamp"],
    saved: ["محفوظ", "Saved"], savingNow: ["يحفظ…", "Saving…"], newCase: ["بلاغ جديد وصل", "New report received"], demo: ["تجريبي", "Demo"],
    received: ["استُلم البلاغ", "Report received"], signout: ["خروج", "Sign out"], photosShort: ["صور", "photos"], dmgShort: ["ضرر", "damage"],
    noPhoto: ["بدون صورة", "No photo"], unknown: ["غير محدد", "Not given"],
    "najm:issued": ["أصدر نجم تقرير الحادث", "Najm issued the accident report"], "najm:opened": ["فتح السائق تقرير نجم في التطبيق", "The driver opened the Najm report in the app"], najmSrc: ["من نجم", "From Najm"],
    modeCases: ["الحالات", "Cases"], modeCatalog: ["دليل المركبات والقطع", "Vehicles and parts"],
    catTitle: ["دليل المركبات والقطع", "Vehicles and parts reference"], catSub: ["فك رقم الهيكل، موديلات كل ماركة، وقائمة القطع الموحّدة للتقييم.", "Decode a VIN, see each brand's models, and the standard parts list for evaluation."],
    vinTitle: ["فك رقم الهيكل (VIN)", "Decode a VIN"], vinPh: ["17 حرف ورقم، مثال JTDKN3DU5A0000000", "17 letters and digits, e.g. JTDKN3DU5A0000000"], decode: ["فك الرقم", "Decode"],
    vinBad: ["رقم الهيكل 17 خانة من حروف وأرقام، بدون I و O و Q.", "A VIN is 17 letters and digits, without I, O or Q."], vinFail: ["خدمة NHTSA ما ردّت. جرّب بعد شوي.", "The NHTSA service did not answer. Try again shortly."],
    checkOk: ["خانة التحقق سليمة", "Check digit valid"], checkNa: ["خانة التحقق لا تنطبق (غالباً سيارة غير أمريكية المنشأ)", "Check digit does not match (common for non-North-American VINs)"],
    body: ["الهيكل", "Body"], engine: ["المحرك", "Engine"], drive: ["الدفع", "Drive"], fuel: ["الوقود", "Fuel"], plant: ["بلد التصنيع", "Built in"], maker: ["الشركة المصنّعة", "Manufacturer"], airbagsL: ["الوسائد الهوائية", "Airbags"], adasL: ["أنظمة مساعدة السائق", "Driver assistance"],
    openParts: ["افتح قطع هذا الطراز", "Open this model's parts"], brands: ["الماركات", "Brands"], brandSearch: ["ابحث عن ماركة", "Search brands"],
    oAll: ["الكل", "All"], oJP: ["اليابان", "Japan"], oKR: ["كوريا", "Korea"], oUS: ["أمريكا", "USA"], oEU: ["أوروبا", "Europe"], oCN: ["الصين", "China"],
    ksaModels: ["موديلات السوق السعودي", "Saudi market models"], ksaNote: ["قائمة مرجعية أعدّتها تمّت من معلومات الماركات المنشورة.", "A reference list prepared by Tammat from published brand information."],
    nhtsaModels: ["موديلات NHTSA (السوق الأمريكي)", "NHTSA models (US market)"], nhtsaNone: ["هذه الماركة غير موجودة في قاعدة NHTSA.", "This brand is not in the NHTSA database."], nhtsaLoad: ["نجيب الموديلات من NHTSA…", "Loading models from NHTSA…"],
    modelYear: ["سنة الصنع", "Model year"], pickModel: ["اختر الطراز", "Pick a model"], partsFor: ["قطع", "Parts for"], allParts: ["قائمة القطع الموحّدة", "Standard parts list"],
    partsNote: ["قائمة مرجعية وليست كتالوج الوكيل. رقم القطعة وسعرها من الوكيل أو المورّد.", "Reference list, not a dealer catalogue. Part number and price come from the dealer or supplier."],
    ops: ["الأعمال", "Work"], calib: ["معايرة", "Calibration"], inDiagram: ["على الرسم", "On the drawing"], sources: ["مصادر البيانات", "Data sources"],
    srcLogos: ["شعارات الماركات: car-logos-dataset (رخصة MIT). الشعارات علامات تجارية لأصحابها وتُعرض للتعريف بالمركبة فقط.", "Brand logos: car-logos-dataset (MIT licence). Logos are trademarks of their owners, shown only to identify the vehicle."],
    srcNhtsa: ["فك رقم الهيكل وموديلات السوق الأمريكي: قاعدة NHTSA vPIC المفتوحة.", "VIN decoding and US-market models: the open NHTSA vPIC database."],
    vinCheck: ["تحقّق من رقم الهيكل", "Check the VIN"], vinMatch: ["يطابق المركبة المسجّلة في البلاغ", "Matches the vehicle in the report"], vinMismatch: ["لا يطابق الصنع المسجّل في البلاغ، راجع الاستمارة", "Does not match the make in the report; check the registration"],
    catOpen: ["دليل القطع", "Parts reference"], back: ["رجوع", "Back"],
  };
  const t = (k) => (D[k] ? D[k][lang === "ar" ? 0 : 1] : k);
  const L = (pair) => (lang === "ar" ? pair[0] : pair[1]);

  const SHOTS = {
    front: ["الواجهة الأمامية", "Front"], frontRightCorner: ["الزاوية الأمامية اليمين", "Front-right corner"], rightSide: ["الجانب الأيمن", "Right side"],
    rearRightCorner: ["الزاوية الخلفية اليمين", "Rear-right corner"], rear: ["الخلف", "Rear"], rearLeftCorner: ["الزاوية الخلفية اليسار", "Rear-left corner"],
    leftSide: ["الجانب الأيسر", "Left side"], frontLeftCorner: ["الزاوية الأمامية اليسار", "Front-left corner"], roof: ["السقف", "Roof"],
    damageCloseUp: ["لقطة قريبة للضرر", "Damage close-up"], ownPlate: ["لوحة السيارة", "Own plate"], otherPlate: ["لوحة الطرف الثاني", "Other car's plate"], wholeScene: ["المشهد كامل", "Whole scene"],
  };

  // Car parts: label, shots that show it, top-view geometry (front at the top, the car's left on the left).
  const PARTS = [
    { id: "frontBumper", n: ["الصدام الأمامي", "Front bumper"], s: ["front", "frontRightCorner", "frontLeftCorner"], g: [50, 18, 140, 26, 12] },
    { id: "headlightL", n: ["الشمعة الأمامية اليسار", "Left headlight"], s: ["front", "frontLeftCorner"], g: [52, 46, 36, 14, 5] },
    { id: "headlightR", n: ["الشمعة الأمامية اليمين", "Right headlight"], s: ["front", "frontRightCorner"], g: [152, 46, 36, 14, 5] },
    { id: "hood", n: ["الكبوت", "Hood"], s: ["front", "frontRightCorner", "frontLeftCorner"], g: [64, 62, 112, 82, 10] },
    { id: "fenderFL", n: ["الرفرف الأمامي اليسار", "Front-left fender"], s: ["frontLeftCorner", "leftSide"], g: [32, 50, 28, 94, 8] },
    { id: "fenderFR", n: ["الرفرف الأمامي اليمين", "Front-right fender"], s: ["frontRightCorner", "rightSide"], g: [180, 50, 28, 94, 8] },
    { id: "windshield", n: ["الزجاج الأمامي", "Windshield"], s: ["front", "roof"], g: [68, 148, 104, 34, 8] },
    { id: "mirrorL", n: ["المرآة اليسار", "Left mirror"], s: ["leftSide", "frontLeftCorner"], g: [14, 152, 18, 12, 4] },
    { id: "mirrorR", n: ["المرآة اليمين", "Right mirror"], s: ["rightSide", "frontRightCorner"], g: [208, 152, 18, 12, 4] },
    { id: "doorFL", n: ["الباب الأمامي اليسار", "Front-left door"], s: ["leftSide"], g: [32, 148, 30, 84, 6] },
    { id: "doorFR", n: ["الباب الأمامي اليمين", "Front-right door"], s: ["rightSide"], g: [178, 148, 30, 84, 6] },
    { id: "roof", n: ["السقف", "Roof"], s: ["roof"], g: [70, 186, 100, 110, 10] },
    { id: "doorRL", n: ["الباب الخلفي اليسار", "Rear-left door"], s: ["leftSide", "rearLeftCorner"], g: [32, 236, 30, 82, 6] },
    { id: "doorRR", n: ["الباب الخلفي اليمين", "Rear-right door"], s: ["rightSide", "rearRightCorner"], g: [178, 236, 30, 82, 6] },
    { id: "quarterL", n: ["الرفرف الخلفي اليسار", "Rear-left quarter panel"], s: ["rearLeftCorner", "leftSide"], g: [32, 322, 30, 74, 8] },
    { id: "quarterR", n: ["الرفرف الخلفي اليمين", "Rear-right quarter panel"], s: ["rearRightCorner", "rightSide"], g: [178, 322, 30, 74, 8] },
    { id: "rearGlass", n: ["الزجاج الخلفي", "Rear glass"], s: ["rear"], g: [72, 300, 96, 26, 8] },
    { id: "trunk", n: ["الشنطة", "Trunk lid"], s: ["rear", "rearLeftCorner", "rearRightCorner"], g: [66, 330, 108, 60, 10] },
    { id: "taillightL", n: ["الشمعة الخلفية اليسار", "Left taillight"], s: ["rear", "rearLeftCorner"], g: [52, 392, 36, 12, 4] },
    { id: "taillightR", n: ["الشمعة الخلفية اليمين", "Right taillight"], s: ["rear", "rearRightCorner"], g: [152, 392, 36, 12, 4] },
    { id: "rearBumper", n: ["الصدام الخلفي", "Rear bumper"], s: ["rear", "rearLeftCorner", "rearRightCorner"], g: [50, 406, 140, 26, 12] },
    { id: "wheelFL", n: ["الجنط والكفر الأمامي اليسار", "Front-left wheel"], s: ["frontLeftCorner", "leftSide"], g: [16, 78, 14, 44, 5] },
    { id: "wheelFR", n: ["الجنط والكفر الأمامي اليمين", "Front-right wheel"], s: ["frontRightCorner", "rightSide"], g: [210, 78, 14, 44, 5] },
    { id: "wheelRL", n: ["الجنط والكفر الخلفي اليسار", "Rear-left wheel"], s: ["rearLeftCorner", "leftSide"], g: [16, 328, 14, 44, 5] },
    { id: "wheelRR", n: ["الجنط والكفر الخلفي اليمين", "Rear-right wheel"], s: ["rearRightCorner", "rightSide"], g: [210, 328, 14, 44, 5] },
    { id: "radiator", n: ["الرديتر وأنظمة التبريد", "Radiator and cooling"], s: ["front"] },
    { id: "airbags", n: ["الوسائد الهوائية", "Airbags"], s: ["damageCloseUp"] },
    { id: "suspension", n: ["نظام التعليق والمقصات", "Suspension"], s: ["damageCloseUp"] },
  ];
  const partById = Object.fromEntries(PARTS.map((p) => [p.id, p]));
  const SUPPLIERS = ["وكيل الماركة المعتمد", "مورد قطع تجارية", "سوق التشليح", "Authorised dealer", "Aftermarket supplier", "Salvage yard"];
  const ROAD = { highway: ["طريق سريع", "Highway"], urban: ["داخل المدينة", "City street"], city: ["داخل المدينة", "City street"], intersection: ["تقاطع", "Intersection"], parking: ["موقف", "Car park"], roundabout: ["دوّار", "Roundabout"], rural: ["طريق خارجي", "Rural road"] };
  const FLOW = ["new", "arrived", "evaluating", "awaiting_parts", "quoted", "report_issued", "closed"];

  /* ---------- api ---------- */
  async function api(path, opts = {}) {
    const res = await fetch(path, { credentials: "same-origin", headers: opts.body ? { "Content-Type": "application/json" } : {}, ...opts, body: opts.body ? JSON.stringify(opts.body) : undefined });
    if (res.status === 401) { showLogin(); throw new Error("auth"); }
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return res.json();
  }

  /* ---------- formatting ---------- */
  const fmtMoney = (n) => (n == null || Number.isNaN(n) ? "—" : new Intl.NumberFormat("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(n));
  const fmtTime = (iso) => { if (!iso) return "—"; const d = new Date(iso); return isNaN(d) ? esc(iso) : d.toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn-ca-gregory" : "en-GB", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }); };
  const ago = (iso) => { const s = (Date.now() - new Date(iso)) / 1000; if (s < 60) return lang === "ar" ? "الحين" : "now"; if (s < 3600) return lang === "ar" ? `قبل ${Math.floor(s / 60)} د` : `${Math.floor(s / 60)} min`; if (s < 86400) return lang === "ar" ? `قبل ${Math.floor(s / 3600)} س` : `${Math.floor(s / 3600)} h`; return fmtTime(iso); };
  const yesNo = (v) => (v === true ? t("yes") : v === false ? t("no") : t("unknown"));
  const vehLine = (v) => [v?.make, v?.model, v?.year].filter(Boolean).join(" ") || t("unknown");
  const maskId = (s) => (s && s.length > 4 ? "•••• " + s.slice(-4) : s || "—");
  const photoUrl = (id, shot, v) => `/api/cases/${encodeURIComponent(id)}/photos/${encodeURIComponent(shot)}?v=${encodeURIComponent(v || "")}`;

  /* ---------- language ---------- */
  function applyLang() {
    document.documentElement.lang = lang;
    document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => { el.textContent = t(el.dataset.t); });
    $$("[data-tp]").forEach((el) => { el.placeholder = t(el.dataset.tp); });
    $("#langBtn").textContent = lang === "ar" ? "EN" : "عربي";
    document.title = `${lang === "ar" ? "تمّت" : "Tammat"} · ${t("centre")}`;
    renderQueue();
    if (current) renderCase();
    if (mode === "catalog" && REF.brands) renderCatalog();
  }

  /* ---------- sign in ---------- */
  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; setTimeout(() => $("#code").focus(), 50); }
  $("#loginForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    $("#loginErr").hidden = true;
    const res = await fetch("/api/session", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ code: $("#code").value.trim() }) });
    if (!res.ok) { $("#loginErr").hidden = false; return; }
    $("#code").value = "";
    boot();
  });

  /* ---------- live stream ---------- */
  let es = null;
  function connect() {
    if (es) es.close();
    es = new EventSource("/api/stream");
    es.onopen = () => $("#live").classList.add("on");
    es.onerror = () => $("#live").classList.remove("on");
    es.addEventListener("case", (e) => {
      const s = JSON.parse(e.data);
      const isNew = !cases.some((c) => c.id === s.id);
      upsertSummary(s, isNew);
      if (isNew) { toast(`${t("newCase")} · ${s.reference || s.id}`, () => openCase(s.id)); beep(); }
      if (current?.id === s.id) refreshCurrent();
    });
    es.addEventListener("photo", (e) => {
      const p = JSON.parse(e.data);
      upsertSummary(p.summary);
      if (current?.id === p.id) {
        const sh = current.shots.find((x) => x.id === p.shot);
        if (sh) { sh.photo = true; sh.verified = p.verified; } else refreshCurrent();
        if (["overview", "photos", "damage", "report"].includes(tab)) renderPane();
      }
    });
    es.addEventListener("update", (e) => {
      const u = JSON.parse(e.data);
      upsertSummary(u.summary);
      if (current?.id === u.id && u.by !== clientId) refreshCurrent();
    });
  }
  function upsertSummary(s, fresh = false) {
    const i = cases.findIndex((c) => c.id === s.id);
    if (i >= 0) cases[i] = s; else cases.unshift(s);
    renderQueue(fresh ? s.id : null);
  }
  async function refreshCurrent() {
    if (!current || saving) return;
    current = await api(`/api/cases/${encodeURIComponent(current.id)}`);
    renderCase();
  }
  function beep() {
    try {
      audio = audio || new AudioContext();
      const o = audio.createOscillator(), g = audio.createGain();
      o.frequency.value = 880; g.gain.setValueAtTime(0.0001, audio.currentTime);
      g.gain.exponentialRampToValueAtTime(0.15, audio.currentTime + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, audio.currentTime + 0.35);
      o.connect(g).connect(audio.destination); o.start(); o.stop(audio.currentTime + 0.4);
    } catch {}
  }
  let toastTimer;
  function toast(text, onClick) {
    const el = $("#toast");
    el.innerHTML = `<i></i><span>${esc(text)}</span>`;
    el.hidden = false;
    el.onclick = () => { el.hidden = true; onClick && onClick(); };
    clearTimeout(toastTimer); toastTimer = setTimeout(() => (el.hidden = true), 6000);
  }

  /* ---------- queue ---------- */
  function renderQueue(freshId) {
    const today = new Date().toDateString();
    $("#qStats").innerHTML = [
      [cases.filter((c) => c.status === "new").length, t("statNew")],
      [cases.filter((c) => !["report_issued", "closed"].includes(c.status)).length, t("statOpen")],
      [cases.filter((c) => new Date(c.receivedAt).toDateString() === today).length, t("statToday")],
    ].map(([n, l]) => `<div><b class="num">${n}</b><span>${l}</span></div>`).join("");
    $("#filters").innerHTML = ["all", ...FLOW].map((f) => {
      const n = f === "all" ? cases.length : cases.filter((c) => c.status === f).length;
      return `<button data-f="${f}" class="${filter === f ? "on" : ""}">${t(f)} <span class="num">${n}</span></button>`;
    }).join("");
    const q = query.toLowerCase();
    const list = cases.filter((c) => (filter === "all" || c.status === filter) &&
      (!q || [c.reference, c.vehicle?.plate, c.driverName, c.vehicle?.make, c.vehicle?.model, c.address].join(" ").toLowerCase().includes(q)));
    $("#qList").innerHTML = list.map((c) => `
      <li class="q-item ${current?.id === c.id ? "on" : ""} ${freshId === c.id ? "fresh" : ""}" data-id="${esc(c.id)}">
        <div class="row1"><span class="ref num">${esc(c.reference || c.id)}</span><span class="time">${ago(c.receivedAt)}</span></div>
        <div class="veh">${esc(vehLine(c.vehicle))} · <span class="num">${esc(c.vehicle?.plate || "")}</span></div>
        <div class="meta">
          <span class="tag s-${esc(c.status)}">${t(c.status)}</span>
          ${c.arrival ? `<span class="tag">${c.arrival === "towed" ? "🚛" : "🚗"}</span>` : ""}
          <span class="tag num">${c.photos}/${c.shotsCaptured} ${t("photosShort")}</span>
          ${c.damageShots ? `<span class="tag dmg">${c.damageShots} ${t("dmgShort")}</span>` : ""}
          ${c.total != null ? `<span class="tag num">${fmtMoney(c.total)} SAR</span>` : ""}
          ${c.demo ? `<span class="tag demo">${t("demo")}</span>` : ""}
          ${c.unread ? `<span class="tag dmg">✉ ${c.unread}</span>` : ""}
        </div>
      </li>`).join("");
  }
  $("#filters").addEventListener("click", (e) => { const b = e.target.closest("button"); if (!b) return; filter = b.dataset.f; renderQueue(); });
  $("#search").addEventListener("input", (e) => { query = e.target.value; renderQueue(); });
  $("#qList").addEventListener("click", (e) => { const li = e.target.closest(".q-item"); if (li) openCase(li.dataset.id); });
  $("#langBtn").addEventListener("click", () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.eval.lang", lang); applyLang(); });

  /* ---------- case ---------- */
  async function openCase(id) {
    current = await api(`/api/cases/${encodeURIComponent(id)}`);
    current.evaluation = current.evaluation || {};
    selPart = null;
    if (!["overview", "photos", "damage", "sourcing", "estimate", "messages", "report"].includes(tab)) tab = "overview";
    if (mode !== "cases") setMode("cases");
    $("#empty").hidden = true; $("#case").hidden = false;
    renderQueue(); renderCase();
    $("#work").scrollTop = 0;
    history.replaceState(null, "", `#${encodeURIComponent(id)}`);
  }

  function ev() { const e = current.evaluation || (current.evaluation = {}); e.parts ||= {}; e.quotes ||= {}; e.rates ||= { labor: "", paint: "" }; return e; }

  function computeTotals() {
    const e = ev();
    let parts = 0, labor = 0, paint = 0;
    const rate = Number(e.rates.labor) || 0, pRate = Number(e.rates.paint) || 0;
    for (const [id, p] of Object.entries(e.parts)) {
      if (!p.severity) continue;
      if (p.action === "replace") { const q = (e.quotes[id] || []).find((x) => x.chosen); if (q) parts += Number(q.price) || 0; }
      labor += (Number(p.hours) || 0) * rate;
      if (p.paint) paint += pRate;
    }
    const subtotal = parts + labor + paint, vat = subtotal * 0.15;
    e.totals = { parts, labor, paint, subtotal, vat, total: subtotal + vat };
    return e.totals;
  }

  function persist(extra = {}) {
    computeTotals();
    $("#saveState") && ($("#saveState").textContent = t("savingNow"));
    clearTimeout(saveTimer);
    saving = true;
    saveTimer = setTimeout(async () => {
      try { await api(`/api/cases/${encodeURIComponent(current.id)}`, { method: "PATCH", body: { evaluation: current.evaluation, clientId, ...extra } }); }
      finally { saving = false; $("#saveState") && ($("#saveState").textContent = t("saved")); }
    }, 500);
  }
  async function setStatus(status) {
    current = await api(`/api/cases/${encodeURIComponent(current.id)}`, { method: "PATCH", body: { status, evaluation: current.evaluation, clientId, by: ev().evaluatorName || "evaluator" } });
    renderCase();
  }

  function renderCase() {
    const c = current;
    const idx = FLOW.indexOf(c.status);
    const unread = (c.messages || []).filter((m) => m.from === "driver" && !m.read).length;
    const next = {
      new: ["checkIn", "", "primary"], arrived: ["startEval", "evaluating", "primary"], evaluating: ["requestQuotes", "awaiting_parts", ""], awaiting_parts: ["markQuoted", "quoted", "primary"],
      quoted: ["issue", "report_issued", "primary"], report_issued: ["closeCase", "closed", ""], closed: ["reopen", "evaluating", ""],
    }[c.status] || ["startEval", "evaluating", "primary"];
    $("#case").innerHTML = `
      <header class="case-head">
        <div class="ch-top">
          <div class="ch-title">
            <h1><span class="num">${esc(c.reference || c.id)}</span><span class="status-pill tag s-${esc(c.status)}">${t(c.status)}</span>${c.demo ? `<span class="status-pill tag demo">${t("demo")}</span>` : ""}</h1>
            <p>${esc(vehLine(c.vehicle))} · <span class="num">${esc(c.vehicle?.plate || "")}</span> · ${esc(c.driver?.name || "")} · ${t("received")} ${fmtTime(c.receivedAt)}</p>
          </div>
          <div class="ch-actions">
            <span class="saving" id="saveState">${t("saved")}</span>
            ${c.status === "evaluating" ? `<button class="btn" data-status="quoted">${t("markQuoted")}</button>` : ""}
            ${c.status === "new" ? `<button class="btn" data-arrive="driven">${t("driven")}</button><button class="btn primary" data-arrive="towed">${t("towed")}</button>`
              : `<button class="btn ${next[2]}" data-status="${next[1]}">${t(next[0])}</button>`}
          </div>
        </div>
        <div class="steps">${FLOW.slice(0, 6).map((s, i) => `<span class="${i < idx ? "done" : i === idx ? "now" : ""}" title="${t(s)}"></span>`).join("")}</div>
        <nav class="tabs">${["overview", "photos", "damage", "sourcing", "estimate", "messages", "report"].map((k) =>
          `<button data-tab="${k}" class="${tab === k ? "on" : ""}">${t(k)}${k === "messages" && unread ? `<em>${unread}</em>` : ""}${k === "photos" ? ` <span class="num muted">${c.shots.filter((s) => s.photo).length}</span>` : ""}</button>`).join("")}</nav>
      </header>
      <div class="pane" id="pane"></div>`;
    renderPane();
  }
  $("#case").addEventListener("click", (e) => {
    const tb = e.target.closest("[data-tab]");
    if (tb) { tab = tb.dataset.tab; $$(".tabs button").forEach((b) => b.classList.toggle("on", b === tb)); renderPane(); if (tab === "messages") markRead(); return; }
    const ar = e.target.closest("[data-arrive]");
    if (ar) { api(`/api/cases/${encodeURIComponent(current.id)}`, { method: "PATCH", body: { arrival: { how: ar.dataset.arrive }, clientId, by: ev().evaluatorName || "evaluator" } }).then((c) => { current = c; renderCase(); }); return; }
    const st = e.target.closest("[data-status]");
    if (st) { if (st.dataset.status === "awaiting_parts") seedQuoteRequests(); setStatus(st.dataset.status); }
  });

  function renderPane() {
    const pane = $("#pane");
    if (!pane) return;
    pane.innerHTML = ({ overview, photos: photosPane, damage: damagePane, sourcing: sourcingPane, estimate: estimatePane, messages: messagesPane, report: reportPane })[tab]();
    if (tab === "messages") { const th = $(".thread"); th && (th.scrollTop = th.scrollHeight); }
  }

  /* overview */
  function overview() {
    const c = current, d = c.details || {}, ww = d.whenWhere || {}, ov = d.otherVehicle || {}, od = d.otherDriver || {}, pp = d.people || {}, hp = d.happened || {};
    const got = c.shots.filter((s) => s.photo), ok = got.filter((s) => s.verified !== false).length;
    const mapLink = ww.latitude && ww.longitude ? `<a href="https://maps.google.com/?q=${Number(ww.latitude)},${Number(ww.longitude)}" target="_blank" rel="noopener">${t("map")}</a>` : "";
    const road = ROAD[ww.roadType] ? L(ROAD[ww.roadType]) : esc(ww.roadType || t("unknown"));
    const otherPlate = [ov.plateLettersAr, ov.plateDigits].filter(Boolean).join(" ");
    const arr = c.arrival
      ? `<section class="card" style="margin-bottom:16px;border-color:#cfe9da;background:#f3faf6"><h3>${t("arrivalTitle")}</h3><p><b>${t("arrived:" + c.arrival.how)}</b> · ${fmtTime(c.arrival.at)} · ${esc(c.arrival.by)}</p></section>`
      : `<section class="card" style="margin-bottom:16px;border-color:#f0dcae;background:#fffaf0"><h3>${t("arrivalTitle")}</h3><p>${t("arrivalWait")}</p></section>`;
    return arr + `
      <div class="grid3">
        <section class="card"><h3>${t("vehicle")}${brandOf(c.vehicle?.make) ? `<button class="btn small" data-opencat="1">${t("catOpen")}</button>` : ""}</h3>
          ${brandOf(c.vehicle?.make) ? `<div class="veh-brand">${logo(brandOf(c.vehicle?.make), "logo")}<b>${esc(brandName(brandOf(c.vehicle?.make)))}</b></div>` : ""}<dl class="kv">
          <dt>${t("make")}</dt><dd>${esc(vehLine(c.vehicle))}</dd><dt>${t("color")}</dt><dd>${esc(c.vehicle?.color || "—")}</dd>
          <dt>${t("plate")}</dt><dd class="num">${esc(c.vehicle?.plate || "—")}</dd><dt>${t("vin")}</dt><dd><span class="num">${esc(c.vehicle?.vin || "—")}</span> ${caseVinLine(c)}</dd></dl></section>
        <section class="card"><h3>${t("driver")}</h3><dl class="kv">
          <dt>${t("name")}</dt><dd>${esc(c.driver?.name || "—")}</dd><dt>${t("mobile")}</dt><dd class="num">${c.driver?.phone ? `<a href="tel:${esc(c.driver.phone)}">${esc(c.driver.phone)}</a>` : "—"}</dd></dl></section>
        <section class="card"><h3>${t("accident")}</h3><dl class="kv">
          <dt>${t("when")}</dt><dd>${fmtTime(ww.dateTime)}</dd><dt>${t("where")}</dt><dd>${esc(ww.address || "—")} ${mapLink}</dd><dt>${t("road")}</dt><dd>${road}</dd></dl></section>
      </div>
      <div class="grid2" style="margin-top:16px">
        <section class="card"><h3>${t("otherParty")}</h3><dl class="kv">
          <dt>${t("involved")}</dt><dd>${yesNo(ov.involved)}</dd><dt>${t("plate")}</dt><dd class="num">${esc(otherPlate || "—")}</dd>
          <dt>${t("make")}</dt><dd>${esc([ov.make, ov.model].filter(Boolean).join(" ") || "—")}</dd><dt>${t("hitRun")}</dt><dd>${yesNo(ov.hitAndRun)}</dd>
          <dt>${t("name")}</dt><dd>${esc(od.name || "—")}</dd><dt>${t("mobile")}</dt><dd class="num">${esc(od.mobile || "—")}</dd>
          <dt>${t("insurer")}</dt><dd>${esc(od.insurerId || "—")}</dd><dt>${t("policy")}</dt><dd class="num">${esc(od.policyNumber || "—")}</dd>
          <dt>${t("nationalId")}</dt><dd class="num">${esc(maskId(od.nationalId))}</dd></dl></section>
        <section class="card"><h3>${t("people")}</h3><dl class="kv">
          <dt>${t("ownPass")}</dt><dd class="num">${esc(pp.ownPassengers ?? "—")}</dd><dt>${t("otherPass")}</dt><dd class="num">${esc(pp.otherPassengers ?? "—")}</dd>
          <dt>${t("witnesses")}</dt><dd>${(pp.witnesses || []).map((w) => `${esc(w.name)} <span class="num">${esc(w.mobile)}</span>`).join("<br>") || "—"}</dd>
          <dt>${t("authorities")}</dt><dd>${yesNo(pp.authoritiesAttended)}</dd><dt>${t("najmNo")}</dt><dd class="num">${esc(pp.najmReportNumber || "—")}</dd></dl></section>
      </div>
      <div class="grid2" style="margin-top:16px">
        <section class="card"><h3>${t("statement")}</h3><div class="statement">${esc(hp.statementText || hp.aiDraftText || "—")}</div></section>
        <section class="card"><h3>${t("integrity")}</h3>
          <p><b class="num">${got.length}</b> ${t("photosOf")} · <span class="${ok === got.length ? "badge-ok" : "badge-bad"}"><span class="num">${ok}/${got.length}</span> ${t("verified")}</span></p>
          <p class="note" style="margin-top:8px">${t("root")}</p><p class="hash">${esc(c.manifestRoot || "—")}</p>
          <h3 style="margin-top:16px">${t("timeline")}</h3>
          <ul class="timeline">${(c.timeline || []).slice().reverse().map((x) => `<li>${esc(x.event.startsWith("status:") ? t(x.event.slice(7)) : t(x.event))}<small>${fmtTime(x.at)} · ${esc(x.by)}</small></li>`).join("")}</ul>
        </section>
      </div>`;
  }

  /* photos */
  function shotCard(s) {
    const label = SHOTS[s.id] ? L(SHOTS[s.id]) : s.source === "najm" ? `${t("najmSrc")}${s.label ? " · " + esc(s.label) : ""}` : esc(s.id);
    let ph;
    if (s.photo) ph = `<img loading="lazy" src="${photoUrl(current.id, s.id, s.receivedSha256)}" alt="" data-zoom="${esc(s.id)}" />`;
    else if (s.status === "captured") ph = `<div class="loading"></div><span>${t("uploading")}</span>`;
    else if (s.status === "skipped") ph = `<span>${t("skipped")}${s.skipReason ? ` · ${esc(s.skipReason)}` : ""}</span>`;
    else ph = `<span>${t("pending")}</span>`;
    return `<figure class="shot ${s.status}"><div class="ph">${ph}${s.damage ? `<span class="flag">${t("damageFlag")}</span>` : ""}<span class="idx num">${s.index || ""}</span></div>
      <figcaption class="cap"><b>${label}</b>${s.photo ? `<span class="${s.verified === false ? "badge-bad" : "badge-ok"}">${s.verified === false ? "≠" : "✓"} SHA-256</span>` : ""}</figcaption></figure>`;
  }
  function photosPane() {
    const shots = current.shots.slice().sort((a, b) => (a.index || 99) - (b.index || 99));
    return `<div class="shots">${shots.map(shotCard).join("")}</div>`;
  }

  /* damage */
  function carSvg() {
    const e = ev();
    return `<svg class="carsvg" viewBox="0 0 240 450" role="img">
      <text x="120" y="12" text-anchor="middle">${t("front")} ▲</text>
      <rect x="30" y="16" width="180" height="420" rx="46" fill="#f3f6f5" stroke="#d5dfdb" />
      ${PARTS.filter((p) => p.g).map((p) => { const [x, y, w, h, r] = p.g; const sev = e.parts[p.id]?.severity || 0;
        return `<rect class="part sev${sev} ${selPart === p.id ? "sel" : ""}" data-part="${p.id}" x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}"><title>${esc(L(p.n))}</title></rect>`; }).join("")}
      <text x="120" y="447" text-anchor="middle">${t("rear")}</text>
    </svg>
    <div class="legend">${[0, 1, 2, 3].map((v) => `<span><i class="sev${v}" style="background:${["#dfe7e4", "#f3d27a", "#f09a55", "#e0505a"][v]}"></i>${t("sev" + v)}</span>`).join("")}</div>`;
  }
  function damagePane() {
    const e = ev();
    const rows = PARTS.map((p) => {
      const d = e.parts[p.id] || {};
      return `<tr data-row="${p.id}" class="${selPart === p.id ? "sel" : ""} ${d.severity ? "" : "dim"}">
        <td><a href="#" data-pick="${p.id}">${esc(L(p.n))}</a></td>
        <td><div class="seg sev" data-field="severity" data-part="${p.id}">${[0, 1, 2, 3].map((v) => `<button data-v="${v}" class="${(d.severity || 0) === v ? "on" : ""}">${t("sev" + v)}</button>`).join("")}</div></td>
        <td><div class="seg" data-field="action" data-part="${p.id}">${["repair", "replace"].map((v) => `<button data-v="${v}" class="${d.action === v ? "on" : ""}">${t(v)}</button>`).join("")}</div></td>
        <td><input class="in num" type="number" min="0" step="0.5" data-field="hours" data-part="${p.id}" value="${esc(d.hours ?? "")}" /></td>
        <td><input type="checkbox" data-field="paint" data-part="${p.id}" ${d.paint ? "checked" : ""} /></td>
      </tr>`;
    }).join("");
    const p = selPart && partById[selPart];
    const pd = p ? e.parts[p.id] || {} : null;
    const related = p ? current.shots.filter((s) => s.photo && p.s.includes(s.id)) : [];
    const ref = p && REF.parts?.parts.find((x) => x.id === p.id);
    return `<div class="dmg-layout">
      <div class="card">${carSvg()}
        <div style="margin-top:14px">${p ? `<h3>${esc(L(p.n))}</h3>
          ${ref?.adas ? `<p class="tag adas" style="display:inline-block;margin-bottom:8px">⚠ ${esc(L(REF.parts.adas[ref.adas]))}</p>` : ""}
          <label class="note">${t("relatedPhotos")}</label>
          <div class="part-photos">${related.map((s) => `<img src="${photoUrl(current.id, s.id, s.receivedSha256)}" data-zoom="${esc(s.id)}" alt="" />`).join("") || `<span class="note">${t("noPhoto")}</span>`}</div>
          <label class="note" style="display:block;margin-top:10px">${t("notes")}</label>
          <textarea class="in" data-field="notes" data-part="${p.id}">${esc(pd.notes || "")}</textarea>` : `<p class="note">${t("pickPart")}</p>`}</div>
      </div>
      <div class="card"><table class="parts-table"><thead><tr><th>${t("part")}</th><th>${t("severity")}</th><th>${t("action")}</th><th>${t("hours")}</th><th>${t("paint")}</th></tr></thead><tbody>${rows}</tbody></table></div>
    </div>`;
  }

  /* sourcing */
  function sourcingPane() {
    const e = ev();
    const list = PARTS.filter((p) => e.parts[p.id]?.severity && e.parts[p.id]?.action === "replace");
    if (!list.length) return `<div class="card"><p class="muted">${t("srcEmpty")}</p></div>`;
    return `<datalist id="sup">${SUPPLIERS.map((s) => `<option value="${esc(s)}">`).join("")}</datalist>` + list.map((p) => {
      const qs = e.quotes[p.id] || [];
      const priced = qs.filter((q) => Number(q.price) > 0);
      const best = priced.length ? priced.reduce((a, b) => (Number(a.price) <= Number(b.price) ? a : b)) : null;
      const fast = qs.filter((q) => q.days !== "" && q.days != null).reduce((a, b) => (!a || Number(b.days) < Number(a.days) ? b : a), null);
      return `<section class="card src-part">
        <h3>${esc(L(p.n))}<button class="btn small" data-addq="${p.id}">+ ${t("addQuote")}</button></h3>
        <div class="src-summary">${best ? `<span>${t("best")}: <b class="num">${fmtMoney(Number(best.price))}</b> · ${esc(best.supplier)}</span>` : ""}${fast ? `<span>${t("fastest")}: <b class="num">${esc(fast.days)}</b> · ${esc(fast.supplier)}</span>` : ""}</div>
        ${qs.length ? `<div class="qhead" style="margin-top:10px"><span></span><span>${t("supplier")}</span><span>${t("kind")}</span><span>${t("price")}</span><span>${t("days")}</span><span></span></div>` : ""}
        ${qs.map((q) => `<div class="quote ${best === q ? "best" : ""}" data-q="${esc(q.id)}" data-part="${p.id}">
          <input type="radio" name="ch-${p.id}" data-qf="chosen" ${q.chosen ? "checked" : ""} title="${t("chosen")}" />
          <input class="in" list="sup" data-qf="supplier" value="${esc(q.supplier)}" />
          <select class="in" data-qf="kind">${["oem", "aftermarket", "used"].map((k) => `<option value="${k}" ${q.kind === k ? "selected" : ""}>${t(k)}</option>`).join("")}</select>
          <input class="in num" type="number" min="0" step="1" data-qf="price" value="${esc(q.price)}" />
          <input class="in num" type="number" min="0" step="1" data-qf="days" value="${esc(q.days)}" />
          <button class="btn small danger" data-delq="1">×</button></div>`).join("")}
      </section>`;
    }).join("");
  }
  function seedQuoteRequests() {
    const e = ev();
    for (const [id, p] of Object.entries(e.parts)) {
      if (!p.severity || p.action !== "replace" || (e.quotes[id] || []).length) continue;
      const ar = lang === "ar";
      e.quotes[id] = [
        { id: rid(), supplier: ar ? "وكيل الماركة المعتمد" : "Authorised dealer", kind: "oem", price: "", days: "", chosen: false },
        { id: rid(), supplier: ar ? "مورد قطع تجارية" : "Aftermarket supplier", kind: "aftermarket", price: "", days: "", chosen: false },
        { id: rid(), supplier: ar ? "سوق التشليح" : "Salvage yard", kind: "used", price: "", days: "", chosen: false },
      ];
    }
    computeTotals();
  }
  const rid = () => Math.random().toString(36).slice(2, 10);

  /* estimate */
  function estimatePane() {
    const e = ev(), tt = computeTotals();
    const rate = Number(e.rates.labor) || 0, pRate = Number(e.rates.paint) || 0;
    const rows = PARTS.filter((p) => e.parts[p.id]?.severity).map((p) => {
      const d = e.parts[p.id], q = (e.quotes[p.id] || []).find((x) => x.chosen);
      const partCost = d.action === "replace" ? (q ? Number(q.price) || 0 : null) : 0;
      const lab = (Number(d.hours) || 0) * rate, pt = d.paint ? pRate : 0;
      return `<tr><td>${esc(L(p.n))}<div class="note">${t("sev" + d.severity)} · ${d.action ? t(d.action) : "—"}${d.action === "replace" ? ` · ${q ? esc(q.supplier) + " (" + t(q.kind) + ")" : t("noQuote")}` : ""}</div></td>
        <td class="money num">${partCost == null ? "—" : fmtMoney(partCost)}</td><td class="money num">${fmtMoney(lab)}</td><td class="money num">${fmtMoney(pt)}</td><td class="money num">${fmtMoney((partCost || 0) + lab + pt)}</td></tr>`;
    }).join("");
    return `<div class="card"><h3>${t("rates")}</h3><div class="rates">
        <label>${t("laborRate")}<input class="in num" type="number" min="0" data-rate="labor" value="${esc(e.rates.labor)}" /></label>
        <label>${t("paintRate")}<input class="in num" type="number" min="0" data-rate="paint" value="${esc(e.rates.paint)}" /></label>
        <label>${t("evaluator")}<input class="in" data-meta="evaluatorName" value="${esc(e.evaluatorName || "")}" /></label></div></div>
      <div class="card" style="margin-top:16px"><table class="est-table">
        <thead><tr><th>${t("part")}</th><th class="money">${t("partsCost")}</th><th class="money">${t("laborCost")}</th><th class="money">${t("paintCost")}</th><th class="money">${t("total")}</th></tr></thead>
        <tbody>${rows || `<tr><td colspan="5" class="muted">${t("pickPart")}</td></tr>`}
          <tr><td>${t("subtotal")}</td><td class="money num">${fmtMoney(tt.parts)}</td><td class="money num">${fmtMoney(tt.labor)}</td><td class="money num">${fmtMoney(tt.paint)}</td><td class="money num">${fmtMoney(tt.subtotal)}</td></tr>
          <tr><td>${t("vat")} 15%</td><td></td><td></td><td></td><td class="money num">${fmtMoney(tt.vat)}</td></tr>
          <tr class="est-total"><td>${t("total")}</td><td></td><td></td><td></td><td class="money num">${fmtMoney(tt.total)} SAR</td></tr></tbody></table>
        <p class="note" style="margin-top:10px">${t("estNote")}</p></div>
      <div class="card" style="margin-top:16px"><h3>${t("generalNotes")}</h3><textarea class="in" data-meta="notes">${esc(e.notes || "")}</textarea></div>`;
  }

  /* messages */
  function messagesPane() {
    const ms = current.messages || [];
    const who = { driver: t("toDriver"), insurer: t("toInsurer"), workshop: t("toWorkshop"), najm: t("toNajm") };
    return `<div class="card"><div class="thread">${ms.map((m) => `<div class="msg ${m.from === "evaluator" ? "me" : ""}">${esc(m.text)}<small>${m.from === "evaluator" ? `${t("to")} ${who[m.to] || ""}` : esc(who[m.from] || m.from)} · ${fmtTime(m.at)}</small></div>`).join("") || `<p class="muted">${t("noMsgs")}</p>`}</div>
      <form class="composer" id="composer"><select class="in" id="msgTo">${Object.entries(who).map(([k, v]) => `<option value="${k}">${v}</option>`).join("")}</select>
        <input class="in" id="msgText" placeholder="${t("msgPh")}" maxlength="2000" /><button class="btn primary" type="submit">${t("send")}</button></form>
      <div class="quick">${["q1", "q2", "q3"].map((k) => `<button data-quick="${k}">${t(k)}</button>`).join("")}</div>
      <p class="note" style="margin-top:10px">${t("msgNote")}</p></div>`;
  }
  async function markRead() {
    if (!(current.messages || []).some((m) => m.from === "driver" && !m.read)) return;
    current = await api(`/api/cases/${encodeURIComponent(current.id)}`, { method: "PATCH", body: { readMessages: true, clientId } });
  }

  /* report */
  function reportPane() {
    const c = current, e = ev(), tt = computeTotals(), d = c.details || {}, ww = d.whenWhere || {};
    const damaged = PARTS.filter((p) => e.parts[p.id]?.severity);
    const pics = c.shots.filter((s) => s.photo).sort((a, b) => (b.damage - a.damage) || (a.index - b.index)).slice(0, 8);
    return `<div class="no-print" style="display:flex;gap:8px;justify-content:flex-end;margin-bottom:12px">
        <button class="btn" id="printBtn">${t("print")}</button>
        ${c.status !== "report_issued" && c.status !== "closed" ? `<button class="btn primary" data-status="report_issued">${t("issue")}</button>` : ""}</div>
      <article class="report">
        <div class="rep-head"><div class="brand"><span class="mark">ت</span><div><b>${lang === "ar" ? "تمّت" : "Tammat"}</b><small>${t("centre")}</small></div></div>
          <div style="text-align:end"><h2>${t("repTitle")}</h2><p class="muted">${t("repNo")}: <span class="num">${esc(c.reference || c.id)}</span> · ${t("issued")}: ${fmtTime(new Date().toISOString())}</p></div></div>
        <div class="grid2">
          <dl class="kv"><dt>${t("vehicle")}</dt><dd>${esc(vehLine(c.vehicle))}</dd><dt>${t("plate")}</dt><dd class="num">${esc(c.vehicle?.plate || "—")}</dd><dt>${t("vin")}</dt><dd class="num">${esc(c.vehicle?.vin || "—")}</dd></dl>
          <dl class="kv"><dt>${t("driver")}</dt><dd>${esc(c.driver?.name || "—")}</dd><dt>${t("when")}</dt><dd>${fmtTime(ww.dateTime)}</dd><dt>${t("where")}</dt><dd>${esc(ww.address || "—")}</dd><dt>${t("najmNo")}</dt><dd class="num">${esc(d.people?.najmReportNumber || "—")}</dd></dl>
        </div>
        <h4>${t("damagedParts")}</h4>
        <table class="est-table"><thead><tr><th>${t("part")}</th><th>${t("severity")}</th><th>${t("action")}</th><th>${t("supplier")}</th><th class="money">${t("total")}</th></tr></thead><tbody>
          ${damaged.map((p) => { const pd = e.parts[p.id], q = (e.quotes[p.id] || []).find((x) => x.chosen);
            const sum = (pd.action === "replace" && q ? Number(q.price) || 0 : 0) + (Number(pd.hours) || 0) * (Number(e.rates.labor) || 0) + (pd.paint ? Number(e.rates.paint) || 0 : 0);
            return `<tr><td>${esc(L(p.n))}${pd.notes ? `<div class="note">${esc(pd.notes)}</div>` : ""}</td><td>${t("sev" + pd.severity)}</td><td>${pd.action ? t(pd.action) : "—"}${pd.paint ? ` + ${t("paint")}` : ""}</td><td>${q ? esc(q.supplier) + " · " + t(q.kind) : "—"}</td><td class="money num">${fmtMoney(sum)}</td></tr>`; }).join("") || `<tr><td colspan="5" class="muted">—</td></tr>`}
          <tr><td colspan="4">${t("subtotal")}</td><td class="money num">${fmtMoney(tt.subtotal)}</td></tr>
          <tr><td colspan="4">${t("vat")} 15%</td><td class="money num">${fmtMoney(tt.vat)}</td></tr>
          <tr class="est-total"><td colspan="4">${t("total")}</td><td class="money num">${fmtMoney(tt.total)} SAR</td></tr></tbody></table>
        ${e.notes ? `<h4>${t("generalNotes")}</h4><p class="statement">${esc(e.notes)}</p>` : ""}
        <h4>${t("evidence")}</h4><div class="rep-photos">${pics.map((s) => `<img src="${photoUrl(c.id, s.id, s.receivedSha256)}" alt="" />`).join("")}</div>
        <div class="sign"><div>${t("signEval")}: ${esc(e.evaluatorName || "")}</div><div>${t("signStamp")}</div></div>
        <div class="rep-foot"><span>${t("estNote")}</span><span class="hash">${t("root")}: ${esc((c.manifestRoot || "").slice(0, 32))}</span></div>
      </article>`;
  }

  /* ---------- pane interactions (delegated) ---------- */
  $("#case").addEventListener("click", (e) => {
    const z = e.target.closest("[data-zoom]");
    if (z) { const s = current.shots.find((x) => x.id === z.dataset.zoom); $("#lbImg").src = z.src; $("#lbCap").textContent = SHOTS[s?.id] ? L(SHOTS[s.id]) : s?.id || ""; $("#lightbox").hidden = false; return; }
    const pick = e.target.closest("[data-pick]") || e.target.closest(".part[data-part]");
    if (pick) { e.preventDefault(); selPart = pick.dataset.pick || pick.dataset.part; renderPane(); return; }
    const seg = e.target.closest(".seg button");
    if (seg) {
      const box = seg.parentElement, id = box.dataset.part, f = box.dataset.field, p = (ev().parts[id] ||= {});
      let v = seg.dataset.v; if (f === "severity") v = Number(v);
      p[f] = p[f] === v && f === "action" ? "" : v;
      if (f === "severity" && v > 0 && !p.action) p.action = v === 3 ? "replace" : "repair";
      selPart = id; persist(); renderPane(); return;
    }
    const addq = e.target.closest("[data-addq]");
    if (addq) { const e2 = ev(); (e2.quotes[addq.dataset.addq] ||= []).push({ id: rid(), supplier: "", kind: "oem", price: "", days: "", chosen: !(e2.quotes[addq.dataset.addq] || []).length }); persist(); renderPane(); return; }
    const delq = e.target.closest("[data-delq]");
    if (delq) { const row = delq.closest(".quote"), list = ev().quotes[row.dataset.part]; list.splice(list.findIndex((q) => q.id === row.dataset.q), 1); persist(); renderPane(); return; }
    const quick = e.target.closest("[data-quick]");
    if (quick) { $("#msgText").value = t(quick.dataset.quick); $("#msgText").focus(); return; }
    if (e.target.id === "printBtn") window.print();
  });
  $("#case").addEventListener("change", (e) => {
    const el = e.target;
    if (el.dataset.field && el.dataset.part) {
      const p = (ev().parts[el.dataset.part] ||= {});
      p[el.dataset.field] = el.type === "checkbox" ? el.checked : el.value;
      persist(); if (el.type === "checkbox") renderPane(); return;
    }
    if (el.dataset.qf) {
      const row = el.closest(".quote"), list = ev().quotes[row.dataset.part], q = list.find((x) => x.id === row.dataset.q);
      if (el.dataset.qf === "chosen") list.forEach((x) => (x.chosen = x === q)); else q[el.dataset.qf] = el.value;
      persist(); renderPane(); return;
    }
    if (el.dataset.rate) { ev().rates[el.dataset.rate] = el.value; persist(); renderPane(); return; }
    if (el.dataset.meta) { ev()[el.dataset.meta] = el.value; persist(); }
  });
  $("#case").addEventListener("input", (e) => {
    const el = e.target;
    if (el.tagName === "TEXTAREA" && el.dataset.part) { (ev().parts[el.dataset.part] ||= {}).notes = el.value; persist(); }
    if (el.dataset.meta) { ev()[el.dataset.meta] = el.value; persist(); }
  });
  $("#case").addEventListener("submit", async (e) => {
    if (e.target.id !== "composer") return;
    e.preventDefault();
    const text = $("#msgText").value.trim(); if (!text) return;
    current = await api(`/api/cases/${encodeURIComponent(current.id)}/messages`, { method: "POST", body: { to: $("#msgTo").value, text, clientId } });
    renderPane();
  });
  $("#lightbox").addEventListener("click", (e) => { if (e.target.id !== "lbImg") $("#lightbox").hidden = true; });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") $("#lightbox").hidden = true; });
  setInterval(() => renderQueue(), 60_000);

  /* ---------- vehicles and parts reference ---------- */
  // brands.json: real brand logos (open car-logos-dataset) and Saudi-market model lists.
  // parts.json: the standard parts list. NHTSA vPIC (via the server): VIN decoding, US-market models.
  let mode = "cases";
  const REF = { brands: null, parts: null, p: null };
  const CAT = { brand: null, model: null, year: new Date().getFullYear(), group: "front", q: "", origin: "all", vin: "", vinRes: null, vinErr: "", busy: false, nhtsa: {}, hover: null };
  const ORIGIN = { JP: "oJP", KR: "oKR", US: "oUS", DE: "oEU", GB: "oEU", FR: "oEU", CN: "oCN" };
  const norm = (s) => String(s || "").toLowerCase().replace(/[^a-z0-9\u0600-\u06ff]/g, "");
  const loadRef = () => REF.p || (REF.p = Promise.all([fetch("brands.json").then((r) => r.json()), fetch("parts.json").then((r) => r.json())])
    .then(([b, p]) => { REF.brands = b.brands; REF.parts = p; return REF; }).catch(() => { REF.p = null; return null; }));
  function brandOf(make) {
    const k = norm(make); if (!k || !REF.brands) return null;
    return REF.brands.find((b) => [b.slug, b.en, b.ar].some((x) => norm(x) === k)) || REF.brands.find((b) => k.startsWith(norm(b.en)) || norm(b.en).startsWith(k) && k.length > 2) || null;
  }
  const logo = (b, cls = "logo") => (b ? `<img class="${cls}" src="brands/${esc(b.slug)}.png" alt="${esc(b.en)}" loading="lazy" />` : "");
  const brandName = (b) => (lang === "ar" ? `${b.ar} · ${b.en}` : b.en);

  function setMode(m) {
    mode = m;
    $$("#modes button").forEach((b) => b.classList.toggle("on", b.dataset.mode === m));
    $("#catalog").hidden = m !== "catalog";
    $("#case").hidden = m !== "cases" || !current;
    $("#empty").hidden = m !== "cases" || !!current;
    if (m === "catalog") loadRef().then(renderCatalog);
  }
  $("#modes").addEventListener("click", (e) => { const b = e.target.closest("[data-mode]"); if (b) setMode(b.dataset.mode); });

  function vinCard() {
    const r = CAT.vinRes, b = r && brandOf(r.make);
    const row = (k, v) => (v ? `<dt>${t(k)}</dt><dd>${esc(v)}</dd>` : "");
    const adas = r ? Object.entries({ fcw: ["تحذير الاصطدام الأمامي", "Forward collision warning"], aeb: ["الفرملة التلقائية", "Automatic braking"], lane: ["تحذير مغادرة المسار", "Lane departure warning"], blindSpot: ["مراقبة النقطة العمياء", "Blind-spot monitor"], camera: ["كاميرا خلفية", "Rear camera"] })
      .filter(([k]) => r.adas?.[k] && !/not/i.test(r.adas[k])).map(([, l]) => L(l)) : [];
    return `<section class="card vin-card"><h3>${t("vinTitle")}</h3>
      <form class="vin-form" id="vinForm"><input class="in num" id="vinIn" maxlength="17" spellcheck="false" autocomplete="off" value="${esc(CAT.vin)}" placeholder="${t("vinPh")}" /><button class="btn primary" ${CAT.busy ? "disabled" : ""}>${CAT.busy ? "…" : t("decode")}</button></form>
      ${CAT.vinErr ? `<p class="badge-bad" style="margin-top:8px">${esc(CAT.vinErr)}</p>` : ""}
      ${r ? `<div class="vin-res">${b ? logo(b, "logo lg") : ""}<div class="grow">
        <h2>${esc([r.make, r.model, r.year].filter(Boolean).join(" ") || t("unknown"))}${r.trim ? ` <small class="muted">${esc(r.trim)}</small>` : ""}</h2>
        <p class="${r.checkDigit ? "badge-ok" : "note"}">${r.checkDigit ? "✓ " + t("checkOk") : t("checkNa")}</p>
        <dl class="kv" style="margin-top:10px">${row("body", [r.body, r.doors && r.doors + (lang === "ar" ? " أبواب" : " doors")].filter(Boolean).join(" · "))}${row("engine", r.engine)}${row("drive", r.drive)}${row("fuel", r.fuel)}${row("maker", r.manufacturer)}${row("plant", [r.plantCity, r.plantCountry].filter(Boolean).join(", "))}${row("airbagsL", r.airbags?.join(" · "))}${adas.length ? row("adasL", adas.join(" · ")) : ""}</dl>
        ${r.note ? `<p class="note" style="margin-top:8px">NHTSA: ${esc(r.note)}</p>` : ""}
        <div class="row-actions">${b ? `<button class="btn" data-cat-brand="${esc(b.slug)}" data-cat-model="${esc(r.model)}" data-cat-year="${esc(r.year)}">${t("openParts")}</button>` : ""}<a class="note" href="${esc(r.source.url)}" target="_blank" rel="noopener">NHTSA vPIC ↗</a></div>
      </div></div>` : ""}
    </section>`;
  }
  function brandGrid() {
    const q = norm(CAT.q);
    const list = REF.brands.filter((b) => (CAT.origin === "all" || ORIGIN[b.country] === CAT.origin) && (!q || [b.slug, b.en, b.ar].some((x) => norm(x).includes(q))));
    return `<section class="card"><h3>${t("brands")} <span class="num muted">${list.length}</span></h3>
      <div class="cat-tools"><input class="in" id="brandQ" value="${esc(CAT.q)}" placeholder="${t("brandSearch")}" />
        <div class="seg" id="originSeg">${["all", "oJP", "oKR", "oUS", "oEU", "oCN"].map((o) => `<button data-origin="${o}" class="${CAT.origin === o ? "on" : ""}">${t(o === "all" ? "oAll" : o)}</button>`).join("")}</div></div>
      <div class="brand-grid">${list.map((b) => `<button class="brand-tile ${CAT.brand === b.slug ? "on" : ""}" data-cat-brand="${esc(b.slug)}">${logo(b)}<b>${esc(lang === "ar" ? b.ar : b.en)}</b><small>${esc(lang === "ar" ? b.en : "")}</small></button>`).join("")}</div>
    </section>`;
  }
  function brandPanel(b) {
    const key = `${b.vpic}:${CAT.year}`, nh = CAT.nhtsa[key];
    if (b.vpic && !nh) fetchModels(b, CAT.year);
    const years = Array.from({ length: 16 }, (_, i) => new Date().getFullYear() + 1 - i);
    const chip = (m) => `<button class="chip ${CAT.model === m ? "on" : ""}" data-cat-model="${esc(m)}">${esc(m)}</button>`;
    return `<section class="card brand-panel"><div class="bp-head">${logo(b, "logo lg")}<div class="grow"><h2>${esc(brandName(b))}</h2><p class="note">${t(ORIGIN[b.country] || "oAll")}</p></div>
        <label class="note">${t("modelYear")} <select class="in num" id="catYear">${years.map((y) => `<option ${y === CAT.year ? "selected" : ""}>${y}</option>`).join("")}</select></label></div>
      <h3 style="margin-top:14px">${t("ksaModels")}</h3><p class="note">${t("ksaNote")}</p><div class="chips">${b.ksa.map(chip).join("")}</div>
      <h3 style="margin-top:16px">${t("nhtsaModels")} · <span class="num">${CAT.year}</span></h3>
      ${!b.vpic ? `<p class="note">${t("nhtsaNone")}</p>` : !nh ? `<p class="note">${t("nhtsaLoad")}</p>` : nh.error ? `<p class="badge-bad">${t("vinFail")}</p>`
        : `<div class="chips">${nh.models.map(chip).join("") || `<span class="note">—</span>`}</div><p class="note" style="margin-top:6px"><a href="${esc(nh.source.url)}" target="_blank" rel="noopener">NHTSA vPIC ↗</a></p>`}
    </section>`;
  }
  async function fetchModels(b, year) {
    const key = `${b.vpic}:${year}`; if (CAT.nhtsa[key]) return;
    CAT.nhtsa[key] = null;
    try { CAT.nhtsa[key] = await api(`/api/vehicles/models/${encodeURIComponent(b.vpic)}?year=${year}`); }
    catch { CAT.nhtsa[key] = { error: true }; }
    if (mode === "catalog" && CAT.brand === b.slug) renderCatalog();
  }
  function partsPanel(b) {
    const P = REF.parts, ops = P.about.ops, geo = Object.fromEntries(PARTS.filter((p) => p.g).map((p) => [p.id, p.g]));
    const list = P.parts.filter((p) => p.g === CAT.group);
    const title = b && CAT.model ? `${t("partsFor")} ${esc(b.en)} ${esc(CAT.model)}` : t("allParts");
    return `<section class="card parts-panel"><h3>${title}</h3><p class="note">${t("partsNote")}</p>
      <div class="seg wrap" id="groupSeg" style="margin-top:10px">${P.groups.map((g) => `<button data-group="${g.id}" class="${CAT.group === g.id ? "on" : ""}">${esc(lang === "ar" ? g.ar : g.en)} <span class="num">${P.parts.filter((p) => p.g === g.id).length}</span></button>`).join("")}</div>
      <div class="pp-layout"><svg class="carsvg mini" viewBox="0 0 240 450" role="img"><text x="120" y="12" text-anchor="middle">${t("front")} ▲</text>
          <rect x="30" y="16" width="180" height="420" rx="46" fill="#f3f6f5" stroke="#d5dfdb" />
          ${Object.entries(geo).map(([id, [x, y, w, h, r]]) => `<rect class="part ${list.some((p) => p.id === id) ? "grp" : ""} ${CAT.hover === id ? "sel" : ""}" data-hpart="${id}" x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" />`).join("")}
          <text x="120" y="447" text-anchor="middle">${t("rear")}</text></svg>
        <table class="parts-table"><thead><tr><th>${t("part")}</th><th>${t("ops")}</th><th></th></tr></thead><tbody>
        ${list.map((p) => `<tr data-hpart="${p.id}" class="${CAT.hover === p.id ? "sel" : ""}"><td><b>${esc(lang === "ar" ? p.ar : p.en)}</b><br><small class="muted">${esc(lang === "ar" ? p.en : p.ar)}</small></td>
          <td>${p.ops.map((o) => `<span class="tag op-${o}">${esc(L(ops[o]))}</span>`).join(" ")}</td>
          <td>${p.adas ? `<span class="tag adas" title="${esc(L(P.adas[p.adas]))}">⚠ ${t("calib")}</span><br><small class="muted">${esc(L(P.adas[p.adas]))}</small>` : geo[p.id] ? `<small class="muted">${t("inDiagram")}</small>` : ""}</td></tr>`).join("")}
        </tbody></table></div>
    </section>`;
  }
  function renderCatalog() {
    const el = $("#catalog");
    if (!REF.brands) { el.innerHTML = `<div class="card"><p class="note">${t("vinFail")}</p></div>`; return; }
    const b = REF.brands.find((x) => x.slug === CAT.brand);
    el.innerHTML = `<header class="cat-head"><h1>${t("catTitle")}</h1><p class="muted">${t("catSub")}</p></header>
      ${vinCard()}
      <div class="cat-grid">${brandGrid()}${b ? brandPanel(b) : ""}</div>
      ${partsPanel(b)}
      <footer class="card sources"><h3>${t("sources")}</h3><p class="note">${t("srcLogos")}</p><p class="note">${t("srcNhtsa")}</p><p class="note">${t("partsNote")}</p></footer>`;
  }
  async function decodeVin(vin) {
    CAT.vin = vin.toUpperCase().replace(/[^A-Z0-9]/g, ""); CAT.vinErr = ""; CAT.vinRes = null;
    if (!/^[A-HJ-NPR-Z0-9]{17}$/.test(CAT.vin)) { CAT.vinErr = t("vinBad"); return renderCatalog(); }
    CAT.busy = true; renderCatalog();
    try { CAT.vinRes = await api(`/api/vehicles/decode/${CAT.vin}`); } catch { CAT.vinErr = t("vinFail"); }
    CAT.busy = false; renderCatalog();
  }
  // Opens the catalogue on a brand, model and year (from a case or a decoded VIN).
  function openCatalogFor(slug, model, year) {
    CAT.brand = slug || null; CAT.model = model || null; if (Number(year)) CAT.year = Number(year);
    setMode("catalog"); $("#work").scrollTop = 0;
  }
  $("#catalog").addEventListener("submit", (e) => { if (e.target.id === "vinForm") { e.preventDefault(); decodeVin($("#vinIn").value); } });
  $("#catalog").addEventListener("input", (e) => {
    if (e.target.id === "brandQ") { CAT.q = e.target.value; const pos = e.target.selectionStart; renderCatalog(); const i = $("#brandQ"); i.focus(); i.setSelectionRange(pos, pos); }
  });
  $("#catalog").addEventListener("change", (e) => { if (e.target.id === "catYear") { CAT.year = Number(e.target.value); renderCatalog(); } });
  $("#catalog").addEventListener("click", (e) => {
    const br = e.target.closest("[data-cat-brand]");
    if (br) { const same = CAT.brand === br.dataset.catBrand; CAT.brand = br.dataset.catBrand; CAT.model = br.dataset.catModel || (same ? CAT.model : null); if (Number(br.dataset.catYear)) CAT.year = Number(br.dataset.catYear); renderCatalog(); return; }
    const md = e.target.closest("[data-cat-model]");
    if (md) { CAT.model = md.dataset.catModel; renderCatalog(); $(".parts-panel")?.scrollIntoView({ behavior: "smooth", block: "start" }); return; }
    const og = e.target.closest("[data-origin]"); if (og) { CAT.origin = og.dataset.origin; renderCatalog(); return; }
    const gp = e.target.closest("[data-group]"); if (gp) { CAT.group = gp.dataset.group; CAT.hover = null; renderCatalog(); return; }
    const hp = e.target.closest("[data-hpart]");
    if (hp) { const id = hp.dataset.hpart, part = REF.parts.parts.find((p) => p.id === id); if (part) CAT.group = part.g; CAT.hover = CAT.hover === id ? null : id; renderCatalog(); }
  });
  // From a case: check the VIN against the reported make, open the parts reference on the case's car.
  const VINCHK = {};
  async function caseVinCheck(c) {
    const vin = String(c.vehicle?.vin || "").toUpperCase();
    if (!/^[A-HJ-NPR-Z0-9]{17}$/.test(vin) || VINCHK[vin]) return;
    VINCHK[vin] = { busy: true };
    try { VINCHK[vin] = await api(`/api/vehicles/decode/${vin}`); } catch { VINCHK[vin] = { error: true }; }
    if (current?.id === c.id && tab === "overview") renderPane();
  }
  function caseVinLine(c) {
    const vin = String(c.vehicle?.vin || "").toUpperCase(), r = VINCHK[vin];
    if (!/^[A-HJ-NPR-Z0-9]{17}$/.test(vin)) return "";
    if (!r) return `<button class="btn small" data-vincheck="1">${t("vinCheck")}</button>`;
    if (r.busy) return `<span class="note">…</span>`;
    if (r.error) return `<span class="badge-bad">${t("vinFail")}</span>`;
    // The make must match; a model year the VIN gives must match the report's year too.
    // The model name is shown but not compared: names differ by market (Aurion / Camry, Sunny / Versa).
    const sameMake = !!brandOf(r.make) && brandOf(r.make) === brandOf(c.vehicle?.make);
    const yearOff = sameMake && r.year && c.vehicle?.year && String(r.year) !== String(c.vehicle.year);
    const cls = sameMake && !yearOff ? "badge-ok" : "badge-bad";
    const msg = !sameMake ? "⚠ " + t("vinMismatch") : yearOff ? "⚠ " + L(["سنة الصنع في الرقم تختلف عن البلاغ", "The model year in the VIN differs from the report"]) : "✓ " + t("vinMatch");
    return `<span class="${cls}">${msg}</span><br><small class="muted">NHTSA: ${esc([r.make, r.model, r.year].filter(Boolean).join(" "))}</small>`;
  }
  $("#case").addEventListener("click", (e) => {
    if (e.target.closest("[data-vincheck]")) { caseVinCheck(current); renderPane(); return; }
    const oc = e.target.closest("[data-opencat]");
    if (oc) { const b = brandOf(current.vehicle?.make); openCatalogFor(b?.slug, current.vehicle?.model, current.vehicle?.year); }
  });
  loadRef().then(() => { if (current && mode === "cases" && tab === "overview") renderPane(); });

  /* ---------- boot ---------- */
  async function boot() {
    try { cases = await api("/api/cases"); } catch { return; }
    $("#login").hidden = true; $("#app").hidden = false;
    applyLang();
    connect();
    const want = decodeURIComponent(location.hash.slice(1));
    if (want && cases.some((c) => c.id === want)) openCase(want);
  }
  applyLang();
  boot();
})();
