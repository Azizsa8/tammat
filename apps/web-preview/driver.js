/* Tammat — Driver app (civilian user). Plain script, no build step. */
(() => {
"use strict";
const { L, esc, icon, pick } = TM;
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
TM.load();

/* ================= state ================= */
const V = { tab: "home", ov: null, caseTab: "timeline", casesFilter: "all", covFilter: "all" };
const BLOBS = {}; // evidence id -> object URL of the full-resolution photo (this session only)
let D = loadDraft();
function newDraft() {
  return {
    id: "case-" + Math.random().toString(36).slice(2, 8), startedAt: TM.nowISO(), step: "triage", triage: {}, shots: {}, confirmed: false, detailStep: 0,
    det: {
      when: "", lat: null, lng: null, address: "", road: "city",
      other: { involved: null, letters: "", digits: "", make: "", model: "", color: "white", count: 2, hitAndRun: false },
      od: { name: "", mobile: "", nid: "", insurer: "", policy: "", invited: false, verified: false },
      sketch: { own: { x: 0.36, y: 0.64, r: 0 }, oth: { x: 0.64, y: 0.34, r: 180 }, impact: null },
      statement: "", suggestion: null,
      people: { own: 1, oth: 1, witnesses: [], authorities: null, najm: "" },
    },
  };
}
function loadDraft() { try { return JSON.parse(TM.ls.get("tm.draft", "null")); } catch (e) { return null; } }
let saveT; function saveDraft() { clearTimeout(saveT); saveT = setTimeout(() => { if (D) TM.ls.set("tm.draft", JSON.stringify(D)); else TM.ls.del("tm.draft"); }, 150); }
const draftStarted = () => D && (Object.keys(D.shots).length > 0 || D.step !== "triage");

const me = () => TM.db.driver;
const myCases = () => TM.db.cases.filter((c) => c.driverId === me().id).sort((a, b) => (a.updatedAt < b.updatedAt ? 1 : -1));
const activeCase = () => myCases().find((c) => !["closed", "withdrawn"].includes(c.state));
const selVehicle = () => TM.db.vehicles.find((v) => v.selected) || TM.db.vehicles[0];
const unread = () => TM.db.notifications.filter((n) => n.unread).length;
const vehName = (v) => `${pick(v.make)} ${pick(v.model)} ${v.year}`;

/* ================= shell ================= */
// Product owner, 2026-12-23: drivers don't report accidents. The Najm officer at the scene files the
// report; each party's app is notified and shows it (see "Najm-issued accidents" below). The driver's
// own report flow stays in the code behind this switch.
const SELF_REPORT = false;
const TABS = [["home", ["الرئيسية", "Home"], "home"], ["cases", ["الحالات", "Cases"], "shield"], ...(SELF_REPORT ? [["capture", ["التوثيق", "Capture"], "camera"]] : []), ["settings", ["الإعدادات", "Settings"], "gear"]];
function tabsHTML() {
  return TABS.map(([k, l, i]) => `<button class="tab press ${V.tab === k ? "on" : ""}" data-a="tab" data-v="${k}" aria-current="${V.tab === k ? "page" : "false"}">${icon(i, "i24", V.tab === k ? 2.2 : 1.8)}<span>${pick(l)}</span>${k === "cases" && myCases().some(TM.needsDriver) ? '<em class="nd"></em>' : ""}</button>`).join("");
}
function render(keepScroll = false) {
  TM.applyLang(); document.title = L("تمت", "Tammat");
  const scr = $("#scr"); const top = keepScroll && scr ? scr.scrollTop : 0;
  const focus = document.activeElement?.id; const fv = focus ? document.activeElement.value : null;
  const views = { home, cases, capture: coverage, settings };
  $("#app").innerHTML = `<nav class="rail" aria-label="${L("التنقل", "Navigation")}"><div class="logo">${L("تمت", "Tammat")}</div>${tabsHTML()}</nav>
   <div class="main"><main class="screen" id="scr"><div class="wrap ${keepScroll ? "" : "stagger"}">${views[V.tab]()}</div></main>
   ${V.tab === "home" && SELF_REPORT ? `<div class="sticky-cta"><button class="btn press" data-a="report">${icon("camera")}${L("الإبلاغ عن حادث", "Report an accident")}</button></div>` : ""}
   <nav class="tabbar" aria-label="${L("التنقل", "Navigation")}">${tabsHTML()}</nav></div>`;
  if (keepScroll) $("#scr").scrollTop = top;
  bindTilt();
  if (V.ov) renderOv(true);
  if (focus && $("#" + focus)) { const el = $("#" + focus); if (fv != null && "value" in el) el.value = fv; el.focus({ preventScroll: true }); }
}

/* ================= tab: home ================= */
function home() {
  const v = selVehicle(), act = activeCase(), n = unread();
  const needs = act && TM.needsDriver(act);
  return `<header class="topbar"><button class="cbtn flat press" data-a="menu" aria-label="${L("القائمة", "Menu")}">${icon("menu")}</button>
    <button class="t press" data-a="vehicles"><h1 class="h-title">${esc(pick(v.model))} ${v.year}</h1><span class="cap row gap6 center">${TM.plateLatin(v.letters, v.digits)} ${icon("chevD", "i16")}</span></button>
    <button class="cbtn flat press" data-a="notifs" aria-label="${L("الإشعارات", "Notifications")}">${icon("bell")}${n ? '<span class="badge"></span>' : ""}</button></header>
  <div class="home">
    ${najmFresh()}
    ${SELF_REPORT && draftStarted() ? `<button class="card tap span row gap12 resume" data-a="resume" style="text-align:start"><span class="ic i24" style="color:var(--warning)">${icon("clock", "i24")}</span><span class="col grow"><b>${L("لديك بلاغ لم يكتمل", "You have an unfinished report")}</b><span class="cap">${L(`بدأ ${TM.ago(D.startedAt)} · ${countCaptured()} صور محفوظة`, `Started ${TM.ago(D.startedAt)} · ${countCaptured()} photos saved`)}</span></span>${icon(TM.fwd(), "i20")}</button>` : ""}
    <section class="hero span"><div class="tilt" id="tilt"><div class="idle stage">${TM.carSide(v.color)}</div></div><p class="cap" style="text-align:center">${L("اسحب لتدوير السيارة", "Drag to rotate the car")}</p></section>
    ${needs ? needsCard(act) : ""}
    ${quotePeek()}
    <div class="grid2 span" style="grid-template-columns:1.4fr 1fr">
      ${act ? `<button class="card tap col gap12" data-a="openCase" data-v="${act.id}" style="text-align:start">
        <div class="row between"><h2 class="h-head">${L("الحالة الحالية", "Current case")}</h2>${icon(TM.fwd(), "i18")}</div>
        <div>${TM.stateTag(act.state)}</div><p class="cap">${L("آخر تحديث", "Updated")} ${TM.ago(act.updatedAt)}</p>
        <div class="steps">${Array.from({ length: 9 }, (_, i) => { const s = TM.STATES[act.state].step; return `<b class="${i < s - 1 ? "on" : i === s - 1 ? "half" : ""}"></b>`; }).join("")}</div>
        <div class="row between" style="align-items:flex-end"><div class="num"><span style="font-size:46px;font-weight:300;line-height:1">${TM.STATES[act.state].step}</span><span style="font-size:20px;color:var(--ink3);font-weight:300"> /9</span></div><span class="cap mono">${act.ref}</span></div></button>`
      : SELF_REPORT ? `<div class="card col gap12"><h2 class="h-head">${L("لا توجد حالة نشطة", "No active case")}</h2><p class="small">${L("عند وقوع حادث، ابدأ البلاغ من الزر بالأسفل. كل خطوة محفوظة على جوالك.", "If an accident happens, start a report from the button below. Every step is saved on your phone.")}</p></div>`
      : `<button class="card tap col gap12" data-a="howItWorks" style="text-align:start"><h2 class="h-head">${L("لا توجد حالة نشطة", "No active case")}</h2><p class="small">${L("عند وقوع حادث اتصل بنجم. بعد ما يسجّل ضابط نجم الحادث، يوصلك إشعار هنا وتلقى كل التفاصيل والصور جاهزة.", "If you have an accident, call Najm. Once the Najm officer records it, you get a notification here with every detail and photo ready.")}</p><span class="cap row gap6">${L("كيف يعمل؟", "How does it work?")} ${icon(TM.fwd(), "i16")}</span></button>`}
      <div class="card col between"><div class="col gap8"><h2 class="h-head">${L("التأمين", "Insurance")}</h2><div><span class="tag ok"><span class="dot"></span>${L("سارية", "Valid")}</span></div><p class="cap">${esc(TM.insurerName(me().insurer))} · ${pick(me().policyType)}</p></div>
        <div class="row between" style="margin-top:18px"><span class="cap num">${L("حتى", "Until")} ${me().validUntil}</span><span class="ic" style="width:28px;height:28px;border-radius:50%;background:var(--success-soft);color:var(--success);padding:6px">${icon("check", "", 2.6)}</span></div></div>
    </div>
    <div class="qa span">${[["phone", ["نجم", "Najm"], "najm"], ["truck", ["سطحة", "Tow"], "tow"], ["doc", ["المستندات", "Documents"], "docs"], ["siren", ["الطوارئ", "Emergency"], "emergency"]].map(([i, l, a]) => `<button class="press" data-a="${a}"><div class="ring"><div class="disc" ${a === "emergency" ? 'style="color:var(--danger)"' : ""}>${icon(i, "i24")}</div></div><span>${pick(l)}</span></button>`).join("")}</div>
    ${wsPeek()}
    ${act ? `<div class="card col gap8"><h2 class="h-head">${L("الخطوة التالية", "Next step")}</h2><p class="body">${pick(TM.nextStepText(act))}</p></div>
    <div class="card col gap8"><div class="row between"><h2 class="h-head">${L("موقع الحادث", "Accident location")}</h2>${icon("pin", "i20")}</div><p class="body">${esc(pick(act.location))}</p><p class="cap">${TM.dt(act.details?.when || act.createdAt)}</p></div>` : ""}
  </div>`;
}
function needsCard(c) {
  const m = {
    infoRequested: [["المقيّم يحتاج صورًا إضافية", "The assessor needs more photos"], ["افتح الكاميرا لالتقاط اللقطات المطلوبة", "Open the camera for the requested shots"], "camera"],
    decided: [["صدر قرار التأمين", "The insurance decision is ready"], ["اختر ورشة معتمدة لبدء الإصلاح", "Choose an approved workshop to start repair"], "wrench"],
    awaitingApproval: [["سيارتك جاهزة للمعاينة", "Your car is ready to inspect"], ["قارن قبل وبعد ثم وافق على الاستلام", "Compare before and after, then approve collection"], "eye"],
  }[c.state];
  return `<button class="card tap span row gap16 needs" data-a="openCase" data-v="${c.id}" style="text-align:start"><span class="nicon">${icon(m[2], "i22")}</span><span class="col grow gap4"><span class="cap" style="color:var(--danger)">${L("مطلوب منك", "Needs you")} · <span class="mono">${c.ref}</span></span><b class="h-head">${pick(m[0])}</b><span class="small">${pick(m[1])}</span></span>${icon(TM.fwd(), "i20")}</button>`;
}

/* ================= tab: cases ================= */
function cases() {
  const all = myCases();
  const F = { all: () => true, active: (c) => !["closed", "withdrawn"].includes(c.state), needs: TM.needsDriver, closed: (c) => ["closed", "withdrawn"].includes(c.state) };
  const list = all.filter(F[V.casesFilter]);
  const chip = (k, l) => `<button class="chip press ${V.casesFilter === k ? "on" : ""}" data-a="casesFilter" data-v="${k}">${pick(l)} <span class="n num">${all.filter(F[k]).length}</span></button>`;
  return `<header class="topbar"><span></span><div class="t"><h1 class="h-title">${L("الحالات", "Cases")}</h1><p class="cap">${L("البلاغات وسجلات المطالبات", "Reports and claim records")}</p></div><span></span></header>
  <div class="col gap16 narrow">
    <div class="chips scroll">${chip("all", ["الكل", "All"])}${chip("needs", ["مطلوب منك", "Needs you"])}${chip("active", ["نشطة", "Active"])}${chip("closed", ["مغلقة", "Closed"])}</div>
    ${list.length ? list.map(caseCard).join("") : `<div class="card empty"><div class="halo-s">${icon("inbox")}</div><h2 class="h-head">${L("لا توجد حالات مطابقة", "No matching cases")}</h2><p class="small">${L("تظهر البلاغات الجديدة هنا مع سجل أحداثها كاملًا.", "New reports appear here with their full event history.")}</p></div>`}
  </div>`;
}
function caseCard(c) {
  const v = TM.vehicle(c), s = TM.STATES[c.state];
  return `<button class="card tap col gap12" data-a="openCase" data-v="${c.id}" style="text-align:start">
    <div class="row between"><span class="mono cap">${c.ref}</span>${TM.stateTag(c.state)}</div>
    <div class="row gap16"><div style="width:84px;flex:none">${TM.carSide(v.color, "car-mini")}</div><div class="col grow gap4"><b>${esc(pick(c.title))}</b><span class="cap">${TM.date(c.details?.when || c.createdAt)} · ${L("تحديث", "updated")} ${TM.ago(c.updatedAt)}</span></div></div>
    <div class="steps">${Array.from({ length: 9 }, (_, i) => `<b class="${i < s.step ? "on" : ""}"></b>`).join("")}</div>
    ${TM.needsDriver(c) ? `<div class="row gap8 small" style="color:var(--danger);font-weight:600">${icon("alert", "i16", 2.2)}${L("هذه الحالة تنتظرك", "This case is waiting on you")}</div>` : ""}
  </button>`;
}

/* ================= tab: capture / coverage ================= */
function coverage() {
  let states = {}, done = 0, total = 9, source;
  const zones = Object.keys(TM.ZONES);
  if (draftStarted()) {
    source = "draft";
    zones.forEach((z) => { const s = D.shots[z]; states[z] = !s ? "rem" : s.s === "skipped" ? "skip" : s.damage ? "bad" : "ok"; });
  } else {
    const c = myCases()[0]; source = c ? "case" : "none";
    if (c) { const ev = TM.caseEvidence(c.id); zones.forEach((z) => { const e = ev.find((x) => x.shot === z); states[z] = e ? (e.damage ? "bad" : "ok") : "rem"; }); }
  }
  done = zones.filter((z) => states[z] && states[z] !== "rem").length;
  const filt = V.covFilter; const shown = Object.fromEntries(Object.entries(states).filter(([, s]) => filt === "all" || (filt === "damage" ? s === "bad" : s === "rem")));
  const chip = (k, l) => `<button class="chip press ${filt === k ? "on" : ""}" data-a="covFilter" data-v="${k}">${pick(l)}</button>`;
  return `<header class="topbar"><span></span><div class="t"><h1 class="h-title">${L("توثيق الأضرار", "Damage documentation")}</h1><p class="cap">${source === "draft" ? L("البلاغ الحالي", "Current report") : source === "case" ? esc(myCases()[0].ref) : L("لا يوجد توثيق بعد", "Nothing documented yet")}</p></div><span></span></header>
  <div class="cov-layout">
    <div class="col gap16"><div class="chips center">${chip("all", ["الكل", "All"])}${chip("damage", ["الأضرار", "Damage"])}${chip("rem", ["المتبقي", "Remaining"])}</div>
    <div class="tilt" id="tilt"><div class="topcar" style="width:min(230px,56vw);margin:18px auto">${TM.carTop(selVehicle().color)}${TM.pins(shown)}</div></div></div>
    <div class="card col gap16">
      <div class="row gap8" style="align-items:baseline"><span class="num" style="font-size:44px;font-weight:300;line-height:1">${done}</span><span class="cap">${L(`من ${total} زوايا`, `of ${total} angles`)}</span></div>
      <p class="body">${done < total ? L("صوّر الزوايا المتبقية حتى يكتمل الملف.", "Photograph the remaining angles to complete the file.") : L("كل الزوايا موثقة.", "Every angle is documented.")}</p>
      <div class="steps">${Array.from({ length: total }, (_, i) => `<b class="${i < done ? "on" : ""}"></b>`).join("")}</div>
      <div class="row gap16 cap wrap-row"><span class="row gap6"><i class="lg ok"></i>${L("تم", "Captured")}</span><span class="row gap6"><i class="lg bad"></i>${L("ضرر", "Damage")}</span><span class="row gap6"><i class="lg skip"></i>${L("متخطاة", "Skipped")}</span><span class="row gap6"><i class="lg"></i>${L("متبقية", "Remaining")}</span></div>
      <button class="btn press" data-a="${source === "draft" ? "resume" : "report"}">${icon("camera")}${source === "draft" ? L("أكمل التوثيق", "Continue documenting") : L("الإبلاغ عن حادث", "Report an accident")}</button>
      <p class="cap row gap6 center">${icon("lock", "i16", 2)}${L("كل صورة محفوظة على جوالك مع بصمتها الرقمية", "Every photo is saved on your phone with its fingerprint")}</p>
    </div>
  </div>`;
}

/* ================= tab: settings ================= */
function settings() {
  const seg = (a, opts, cur) => `<div class="seg" role="group">${opts.map(([v, l]) => `<button class="press ${cur === v ? "on" : ""}" data-a="${a}" data-v="${v}" aria-pressed="${cur === v}">${l}</button>`).join("")}</div>`;
  const d = me(), v = selVehicle();
  return `<header class="topbar"><span></span><div class="t"><h1 class="h-title">${L("الإعدادات", "Settings")}</h1></div><span></span></header>
  <div class="col gap16 narrow">
    <div class="card row gap16"><div class="avatar lg">${esc(TM.initials(pick(d.name)))}</div><div class="col grow"><b class="h-head">${esc(pick(d.name))}</b><span class="cap num">${esc(TM.normalizeMobile(d.phone) || d.phone)}</span></div>${TM.truthTag("verified")}</div>
    <div class="card flush list">
      <div class="li">${icon("shield")}<div class="col grow"><b>${esc(TM.insurerName(d.insurer))}</b><span class="cap num">${d.policy} · ${L("حتى", "until")} ${d.validUntil}</span></div></div>
      <button class="li press" data-a="vehicles">${icon("car")}<div class="col grow"><b>${L("المركبات", "Vehicles")}</b><span class="cap">${esc(vehName(v))} · ${TM.plateLatin(v.letters, v.digits)}</span></div>${icon(TM.fwd(), "i18")}</button>
      <button class="li press" data-a="notifs">${icon("bell")}<b class="grow">${L("الإشعارات", "Notifications")}</b>${unread() ? `<span class="tag bad num">${unread()}</span>` : ""}${icon(TM.fwd(), "i18")}</button>
    </div>
    <div class="card flush list">
      <div class="li">${icon("globe")}<b class="grow">${L("اللغة", "Language")}</b>${seg("lang", [["ar", "العربية"], ["en", "English"]], TM.lang)}</div>
      <div class="li wrap-row">${icon("moon")}<b class="grow">${L("المظهر", "Appearance")}</b>${seg("theme", [["system", L("تلقائي", "System")], ["light", L("فاتح", "Light")], ["dark", L("داكن", "Dark")]], TM.theme)}</div>
      <button class="li press" data-a="install">${icon("upload")}<div class="col grow"><b>${L("أضِف التطبيق للشاشة الرئيسية", "Add to Home Screen")}</b><span class="cap">${L("يعمل كتطبيق على الآيفون والأندرويد", "Runs as an app on iPhone and Android")}</span></div>${icon(TM.fwd(), "i18")}</button>
    </div>
    <div class="card flush list">
      <a class="li press" href="admin.html" style="text-decoration:none">${icon("building")}<div class="col grow"><b>${L("بوابة الإدارة", "Administration portal")}</b><span class="cap">${L("العمليات والمقيّمون وشركات التأمين والورش", "Operations, assessors, insurers and workshops")}</span></div>${icon(TM.fwd(), "i18")}</a>
      <div class="li">${icon("lock")}<div class="col grow"><b>${L("الخصوصية", "Privacy")}</b><span class="cap">${L("بياناتك تبقى في المملكة. نجم يصدر قرار المسؤولية؛ التطبيق لا يقرره أبدًا.", "Your data stays in Saudi Arabia. Najm issues the liability decision; the app never decides it.")}</span></div></div>
      <button class="li press" data-a="resetDemo">${icon("refresh")}<div class="col grow"><b>${L("إعادة بيانات التجربة", "Reset demo data")}</b><span class="cap">${L("يعيد الحالات والسجلات الأولية", "Restores the initial cases and logs")}</span></div></button>
    </div>
    <p class="cap" style="text-align:center">${L("تمت · نسخة تجريبية", "Tammat · prototype")} · v0.4</p>
  </div>`;
}

/* tilt on drag */
function bindTilt() {
  const el = $("#tilt"); if (!el) return; let sx = 0, sy = 0, on = false;
  el.onpointerdown = (e) => { on = true; sx = e.clientX; sy = e.clientY; el.classList.add("drag"); el.setPointerCapture(e.pointerId); el.firstElementChild.classList.remove("idle"); };
  el.onpointermove = (e) => { if (!on) return; const dx = Math.max(-22, Math.min(22, (e.clientX - sx) / 5)), dy = Math.max(-10, Math.min(10, (e.clientY - sy) / 10)); el.style.transform = `perspective(900px) rotateY(${dx}deg) rotateX(${-dy}deg)`; };
  el.onpointerup = el.onpointercancel = () => { on = false; el.classList.remove("drag"); el.style.transform = ""; };
}

/* ================= overlays ================= */
function openOv(name, p = {}) { V.ov = { name, ...p }; renderOv(); }
function closeOv() { V.ov = null; $("#ov").innerHTML = ""; $("#ov").hidden = true; render(true); }
function renderOv(quiet) {
  const o = V.ov; if (!o) return; const host = $("#ov"); host.hidden = false;
  if (o.name === "camera") return; // camera manages its own DOM
  const sc = host.querySelector(".scroll"); const top = quiet && sc ? sc.scrollTop : 0;
  const views = { report: flowView, case: caseView, notifs: notifsView, vehicles: vehiclesView, workshops: workshopsView };
  host.innerHTML = `<div class="flow"><div class="inner ${quiet ? "" : "slide-in"}">${views[o.name]()}</div></div>`;
  if (quiet && host.querySelector(".scroll")) host.querySelector(".scroll").scrollTop = top;
  afterOv();
}
function afterOv() { bindSketch(); bindCompare(); towMapMount(); const chat = $("#chatEnd"); chat?.scrollIntoView({ block: "end" }); }
const backBtn = (a = "closeOv", label = L("رجوع", "Back")) => `<button class="cbtn flat press" data-a="${a}" aria-label="${label}">${icon(TM.back())}</button>`;
const closeBtn = (a = "closeOv") => `<button class="cbtn flat press" data-a="${a}" aria-label="${L("إغلاق", "Close")}">${icon("x")}</button>`;

/* ---------- notifications ---------- */
function notifsView() {
  const list = TM.db.notifications;
  return `<div class="row between">${backBtn()}<h1 class="h-title">${L("الإشعارات", "Notifications")}</h1><button class="txt press" data-a="markRead" ${unread() ? "" : "disabled"}>${L("قراءة الكل", "Mark all read")}</button></div>
  <p class="cap" style="text-align:center;margin:4px 0 12px">${L("مراحل الحالة وتنبيهات المستندات الرسمية", "Case milestones and official document alerts")}</p>
  <div class="scroll"><div class="col gap12 stagger" style="padding-bottom:24px">${list.length ? list.map((n) => `<button class="card tap row gap12" data-a="openNotif" data-v="${n.id}" style="text-align:start;align-items:flex-start">
    <span class="ic" style="width:40px;height:40px;border-radius:50%;background:var(--sunken);padding:10px;position:relative">${icon(n.caseId ? "shield" : "doc", "")}${n.unread ? '<i style="position:absolute;top:0;inset-inline-end:0;width:10px;height:10px;border-radius:50%;background:var(--danger);border:2px solid var(--surface)"></i>' : ""}</span>
    <span class="col grow gap4"><b style="font-weight:${n.unread ? 700 : 500}">${esc(pick(n.title))}</b><span class="small">${esc(pick(n.body))}</span><span class="cap">${TM.ago(n.at)}</span></span></button>`).join("") : `<div class="empty"><div class="halo-s">${icon("bell")}</div><p class="small">${L("لا توجد إشعارات.", "No notifications.")}</p></div>`}</div></div>`;
}

/* ---------- vehicles ---------- */
function vehiclesView() {
  return `<div class="row between">${backBtn()}<h1 class="h-title">${L("المركبات", "Vehicles")}</h1><span style="width:44px"></span></div>
  <div class="scroll"><div class="col gap12 stagger" style="padding:16px 0 24px">${TM.db.vehicles.map((v) => `<div class="card col gap12">
    <div style="padding:0 18px">${TM.carSide(v.color)}</div>
    <div class="row between"><div class="col"><b class="h-head">${esc(vehName(v))}</b><span class="cap">${TM.colorName(v.color)}${v.vin ? ` · VIN <span class="mono">${esc(v.vin.slice(-6))}</span>` : ""}</span></div>${TM.plateBadge(v.letters, v.digits)}</div>
    <div class="row between"><span class="cap">${L("الحروف اللاتينية الرسمية", "Official Latin")}: <b class="num ink">${TM.plateLatin(v.letters, v.digits)}</b></span>${v.selected ? `<span class="tag ok"><span class="dot"></span>${L("المختارة", "Selected")}</span>` : `<button class="btn ghost sm press" data-a="selectVeh" data-v="${v.id}">${L("اعرضها في الرئيسية", "Show on Home")}</button>`}</div>
  </div>`).join("")}</div></div>
  <button class="btn press" data-a="addVeh">${icon("plus")}${L("إضافة مركبة", "Add vehicle")}</button>`;
}
function addVehicleSheet() {
  const f = { make: "", model: "", year: "2024", color: "white", letters: "", digits: "", vin: "" };
  const draw = (s) => {
    s.innerHTML = `<div class="grab"></div><h2 class="h-title" style="margin-bottom:16px">${L("إضافة مركبة", "Add vehicle")}</h2>
    <div class="col gap16">
      <div class="grid2"><div class="field"><label for="vMake">${L("الشركة", "Make")}</label><input id="vMake" class="input" value="${esc(f.make)}" placeholder="${L("مثال: تويوتا", "e.g. Toyota")}"></div><div class="field"><label for="vModel">${L("الطراز", "Model")}</label><input id="vModel" class="input" value="${esc(f.model)}" placeholder="${L("مثال: كامري", "e.g. Camry")}"></div></div>
      <div class="field"><label for="vYear">${L("سنة الصنع", "Year")}</label><input id="vYear" class="input num" inputmode="numeric" maxlength="4" value="${esc(f.year)}"></div>
      <div class="field"><span class="flabel">${L("اللون", "Colour")}</span><div class="chips">${TM.COLORS.map(([k, ar, en, hex]) => `<button class="chip press ${f.color === k ? "on" : ""}" data-col="${k}"><i style="width:14px;height:14px;border-radius:50%;background:${hex};border:1px solid var(--line)"></i>${L(ar, en)}</button>`).join("")}</div></div>
      ${plateInput(f.letters, f.digits, "v")}
      <div class="field"><label for="vVin">${L("رقم الهيكل (من الاستمارة) — يلزم لتصلك تقارير نجم", "VIN (from the registration) — needed to receive Najm reports")}</label><input id="vVin" class="input mono" dir="ltr" maxlength="17" value="${esc(f.vin)}" placeholder="4T1..."></div>
      <p class="hint" id="vHint">${L("أدخل الشركة والطراز و3 حروف وأرقام اللوحة.", "Enter make, model, 3 letters and the plate digits.")}</p>
      <button class="btn press" id="vSave">${L("حفظ المركبة", "Save vehicle")}</button>
    </div>`;
    const sync = () => { f.make = $("#vMake", s).value; f.model = $("#vModel", s).value; f.year = $("#vYear", s).value; f.digits = $("#vDigits", s).value; f.vin = $("#vVin", s).value; };
    s.querySelectorAll("[data-col]").forEach((b) => (b.onclick = () => { sync(); f.color = b.dataset.col; draw(s); }));
    s.querySelectorAll("[data-letter]").forEach((b) => (b.onclick = () => { sync(); if (f.letters.length < 3) f.letters += b.dataset.letter; draw(s); }));
    $("[data-plate-del]", s).onclick = () => { sync(); f.letters = [...f.letters].slice(0, -1).join(""); draw(s); };
    $("#vDigits", s).oninput = (e) => { e.target.value = TM.westernDigits(e.target.value).slice(0, 4); f.digits = e.target.value; $("#vLatin", s).textContent = TM.plateLatin(f.letters, f.digits) || "—"; };
    $("#vSave", s).onclick = () => {
      sync(); const ok = f.make.trim() && f.model.trim() && [...f.letters].length === 3 && f.digits.length >= 1;
      if (!ok) { $("#vHint", s).classList.add("err"); TM.vib(30); return; }
      TM.db.vehicles.forEach((v) => (v.selected = false));
      TM.db.vehicles.push({ id: TM.uid("veh"), make: [f.make.trim(), f.make.trim()], model: [f.model.trim(), f.model.trim()], year: +TM.westernDigits(f.year) || 2024, color: f.color, letters: f.letters, digits: f.digits, vin: f.vin.trim(), selected: true });
      TM.save(); document.querySelector(".sheet-bg")?.remove(); TM.toast(L("حُفظت المركبة واختيرت", "Vehicle saved and selected")); renderOv(true);
    };
  };
  TM.sheet("", (s) => draw(s));
}
function plateInput(letters, digits, p) {
  return `<div class="field"><span class="flabel">${L("لوحة المركبة", "Number plate")}</span>
    <div class="well col gap12"><div class="row between">${TM.plateBadge(letters, digits)}<span class="cap">${L("اللاتينية", "Latin")}: <b class="num ink" id="${p}Latin">${TM.plateLatin(letters, digits) || "—"}</b></span></div>
    <div class="chips" style="gap:6px">${TM.PLATE_LETTERS.map((c) => `<button class="chip press" data-letter="${c}" style="width:40px;padding:0;justify-content:center;height:40px;font-weight:600" ${[...letters].length >= 3 ? "disabled" : ""}>${c}</button>`).join("")}<button class="chip press" data-plate-del style="height:40px" aria-label="${L("حذف حرف", "Delete letter")}">${icon(TM.back(), "i16")}</button></div>
    <input id="${p}Digits" class="input num" dir="ltr" inputmode="numeric" maxlength="4" placeholder="${L("أرقام اللوحة (حتى 4)", "Plate digits (up to 4)")}" value="${esc(digits)}"></div>
    <span class="hint">${L("الأرقام تُكتب 0-9 باللغتين.", "Digits use 0-9 in both languages.")}</span></div>`;
}

/* ================= report flow ================= */
function startReport() { if (!D) { D = newDraft(); saveDraft(); } openOv("report"); }
function flowView() {
  const s = D.step;
  if (s === "triage") return TM.nextQuestion(D.triage) ? triageQ() : triageOutcome();
  if (s === "details") return detailsView();
  if (s === "review") return reviewView();
  if (s === "sending") return sendingView();
  if (s === "submitted") return submittedView();
  return "";
}
const QC = { injury: [["هل أُصيب أحد، ولو إصابة بسيطة؟", "Is anyone hurt, even slightly?"], ["يشمل ذلك الركاب والمارّة وأنت.", "This includes passengers, people nearby and you."], "aid", "var(--danger)"], fire: [["هل ترى دخانًا أو نارًا أو تسرّب وقود؟", "Do you see smoke, fire or leaking fuel?"], ["انظر تحت السيارتين وحول المحرك.", "Look under both cars and around the engine."], "flame", "var(--danger)"], inTraffic: [["هل أنت أو السيارات في طريق السير؟", "Are you or the cars in moving traffic?"], ["حارات تمر فيها سيارات الآن.", "Lanes where cars are passing right now."], "road", "var(--warning)"], carsMovable: [["هل يمكن قيادة السيارتين؟", "Can both cars be driven?"], ["إن لم تكن متأكدًا فاختر «لا».", "If you're not sure, choose No."], "car", "var(--ink)"] };
function triageQ() {
  const q = TM.nextQuestion(D.triage), [t, h, ic, tint] = QC[q], idx = TM.TRIAGE_ORDER.indexOf(q);
  return `<div class="row between">${closeBtn()}<div class="dots" aria-label="${idx + 1}/4">${TM.TRIAGE_ORDER.map((_, i) => `<b class="${i <= idx ? "on" : ""} ${i === idx ? "cur" : ""}"></b>`).join("")}</div><span style="width:44px"></span></div>
   <div class="col center grow gap32" style="text-align:center;justify-content:center;min-height:0">
     <div class="halo" style="--tint:${tint}"><div>${icon(ic, "", 1.6)}</div></div>
     <div class="col gap12" style="padding:0 8px"><h1 class="h-display" style="font-size:28px">${pick(t)}</h1><p class="body">${pick(h)}</p></div></div>
   <div class="row gap12"><button class="answer press" data-a="answer" data-v="yes"><span>${icon("check", "i20", 2)}</span>${L("نعم", "Yes")}</button><button class="answer press" data-a="answer" data-v="no"><span>${icon("x", "i20", 2)}</span>${L("لا", "No")}</button></div>
   <button class="txt press" data-a="answer" data-v="unsure" style="width:100%;margin-top:4px">${L("لست متأكدًا", "I'm not sure")}</button>
   <div class="strip">${icon("alert", "i18", 2)}<span>${L("في خطر الآن؟", "In danger now?")}</span><a href="tel:911">${icon("phone", "i16", 2)}${L("اتصل 911", "Call 911")}</a></div>`;
}
const ACT = { call: ["اتصل بالطوارئ 911 وشارك موقعك", "Call 911 and share your location"], leave: ["أخرج الجميع وابتعدوا عن السيارة", "Get everyone out and away from the car"], hazard: ["شغّل إشارات التحذير وضع المثلث خلف السيارة", "Turn on hazard lights and place the triangle behind the car"], shoulder: ["انقل السيارتين إلى جانب الطريق", "Move both cars to the side of the road"], away: ["قف خلف الحاجز، لا بين السيارتين", "Stand behind the barrier, not between the cars"] };
function triageOutcome() {
  const o = TM.triageOutcome(D.triage); const others = o.svc.filter((s) => s !== "911");
  return `<div class="row">${closeBtn()}</div>
   <div class="scroll"><div class="col gap24" style="text-align:center;padding:20px 0 24px">
    <div class="halo" style="--tint:${o.em ? "var(--danger)" : "var(--success)"};width:96px;height:96px">${`<div>${icon(o.em ? "phone" : "shieldCheck", "", 1.6)}</div>`}</div>
    <div class="col gap8"><h1 class="h-display" style="font-size:28px">${o.em ? L("اتصل بالطوارئ الآن", "Call emergency services now") : L("قبل التصوير", "Before you take photos")}</h1><p class="body">${o.em ? L("التوثيق ينتظر. بلاغك محفوظ ويمكنك إكماله لاحقًا.", "The photos can wait. Your report is saved and you can finish it later.") : L("نفّذ هذه الخطوات أولًا، ثم ابدأ التوثيق.", "Do these first, then start documenting.")}</p></div>
    <div class="card flush acts" style="text-align:start">${o.acts.map((a, i) => `<div class="a"><span class="n num ${a === "call" || a === "leave" ? "u" : ""}">${i + 1}</span>${pick(ACT[a])}</div>`).join("")}</div>
    ${others.length ? `<div class="row gap8 center wrap-row">${others.map((s) => `<a class="svc press" href="tel:${s}">${icon("phone", "i16")}${pick(TM.EMERGENCY.find((e) => e[0] === s).slice(1))}</a>`).join("")}</div>` : ""}
   </div></div>
   ${o.em ? `<a class="btn danger press" href="tel:911">${icon("phone", "i20", 2)}${L("اتصل 911", "Call 911")}</a><button class="txt press" data-a="toCamera" style="width:100%">${L("أنا بأمان الآن، أكمل التوثيق", "I'm safe now, continue documenting")}</button>`
         : `<button class="btn press" data-a="toCamera">${icon("camera")}${L("أنا في مكان آمن، ابدأ التوثيق", "I'm safe, start documenting")}</button>`}`;
}

/* ---------- camera (report plan or assessor-requested shots) ---------- */
const CAM = { stream: null, timer: null, q: null, sim: false, torch: false, dmg: false, plan: [], state: {}, mode: "report", caseId: null };
const camNext = () => (CAM.focus && !CAM.state[CAM.focus] ? CAM.focus : CAM.plan.find((p) => !CAM.state[p] || CAM.state[p].s === "pending"));
const camComplete = () => CAM.plan.every((p) => (CAM.mode === "report" && TM.OPTIONAL.has(p)) || (CAM.state[p] && CAM.state[p].s !== "pending"));
const countCaptured = () => (D ? Object.values(D.shots).filter((s) => s.s === "captured").length : 0);
async function openCamera(mode = "report", caseId = null, focusShot = null) {
  CAM.mode = mode; CAM.caseId = caseId; CAM.focus = focusShot;
  if (mode === "report") { CAM.plan = TM.PLAN; CAM.state = D.shots; if (focusShot) delete D.shots[focusShot]; D.step = "camera"; saveDraft(); }
  else { const c = TM.case(caseId); CAM.plan = c.infoRequest?.shots || []; CAM.state = {}; }
  V.ov = { name: "camera" }; const host = $("#ov"); host.hidden = false;
  host.innerHTML = `<div class="cam"><video playsinline muted autoplay></video><div class="scrim-t"></div><div class="scrim-b"></div><div class="ui" id="camui"></div><div class="flash" id="flash"></div><canvas id="qc" width="64" height="64" hidden></canvas></div>`;
  CAM.sim = false; CAM.dmg = false;
  try {
    if (!navigator.mediaDevices?.getUserMedia) throw 0;
    CAM.stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: { ideal: "environment" }, width: { ideal: 2560 }, height: { ideal: 1440 } }, audio: false });
    const v = $(".cam video"); v.srcObject = CAM.stream; await v.play().catch(() => {});
    CAM.timer = setInterval(sampleQuality, 220);
  } catch (e) {
    CAM.sim = true; $(".cam video")?.remove(); const s = document.createElement("div"); s.className = "sim"; s.innerHTML = TM.carSide(selVehicle().color); $(".cam").prepend(s); CAM.q = { light: "ok", sharp: true, ok: true };
  }
  drawCam();
  eyeStart();
}
function closeCamera() { clearInterval(CAM.timer); eyeStop(); CAM.stream?.getTracks().forEach((t) => t.stop()); CAM.stream = null; CAM.q = null; }

/* ---------- camera assistant: a vision model looks at the live frame and the guide speaks ---------- */
// The server (tammat-evaluator, /api/assist) holds the NVIDIA and ElevenLabs keys. Without them it
// answers 503 and the camera keeps its built-in sharpness and light checks only.
const EYE = { on: TM.ls.get("tm.eye", "1") !== "0", status: null, busy: false, timer: null, first: null, said: "", audio: null, speaking: false, last: null };
async function eyeAvailable() {
  if (EYE.status) return EYE.status;
  try { EYE.status = await (await fetch(`${CENTRE}/api/assist/status`)).json(); } catch { EYE.status = { vision: false, voice: false }; }
  return EYE.status;
}
function eyeStart() {
  eyeStop(); EYE.last = null;
  if (CAM.sim) return;
  EYE.first = setTimeout(eyeLook, 1200); EYE.timer = setInterval(eyeLook, 3800);
}
function eyeStop() { clearTimeout(EYE.first); clearInterval(EYE.timer); EYE.audio?.pause(); speechSynthesis?.cancel?.(); EYE.speaking = false; }
function eyeFrame() {
  const v = $(".cam video"); if (!v || !v.videoWidth) return null;
  const k = Math.min(1, 640 / Math.max(v.videoWidth, v.videoHeight)), c = document.createElement("canvas");
  c.width = Math.round(v.videoWidth * k); c.height = Math.round(v.videoHeight * k);
  c.getContext("2d").drawImage(v, 0, 0, c.width, c.height);
  return c.toDataURL("image/jpeg", 0.6);
}
async function eyeLook() {
  if (!EYE.on || EYE.busy || EYE.speaking || V.ov?.name !== "camera" || document.hidden) return;
  const n = camNext(); if (!n) return;
  if (!(await eyeAvailable()).vision) return;
  const image = eyeFrame(); if (!image) return;
  EYE.busy = true;
  try {
    const r = await fetch(`${CENTRE}/api/assist/look`, { method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ shot: CENTRE_SHOT[n] || n, shotName: TM.shotName(n), lang: TM.lang === "en" ? "en" : "ar", image }) });
    if (!r.ok) return;
    const a = await r.json();
    if (camNext() !== n || V.ov?.name !== "camera") return;
    EYE.last = { ...a, shot: n }; drawCam();
    if (a.say && a.say !== EYE.said) { EYE.said = a.say; eyeSpeak(a.say); }
  } catch {} finally { EYE.busy = false; }
}
async function eyeSpeak(text) {
  EYE.speaking = true;
  const done = () => { EYE.speaking = false; };
  try {
    if (EYE.status?.voice) {
      const r = await fetch(`${CENTRE}/api/assist/say`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ text, lang: TM.lang === "en" ? "en" : "ar" }) });
      if (r.ok) { EYE.audio = new Audio(URL.createObjectURL(await r.blob())); EYE.audio.onended = done; EYE.audio.onerror = done; await EYE.audio.play(); return; }
    }
    // No ElevenLabs on the server: the phone's own voice.
    const u = new SpeechSynthesisUtterance(text); u.lang = TM.lang === "en" ? "en-US" : "ar-SA"; u.onend = done; u.onerror = done; speechSynthesis.speak(u);
  } catch { done(); }
}
function sampleQuality() {
  const v = $(".cam video"); if (!v || !v.videoWidth) return;
  const x = $("#qc").getContext("2d", { willReadFrequently: true }); const w = v.videoWidth, h = v.videoHeight;
  x.drawImage(v, w * 0.1, h * 0.1, w * 0.8, h * 0.8, 0, 0, 64, 64); const d = x.getImageData(0, 0, 64, 64).data; const l = new Array(4096);
  for (let i = 0; i < 4096; i++) l[i] = 0.299 * d[i * 4] + 0.587 * d[i * 4 + 1] + 0.114 * d[i * 4 + 2];
  const q = TM.assessFrame(l, 64); const p = CAM.q; CAM.q = q; if (!p || p.ok !== q.ok || p.light !== q.light || p.sharp !== q.sharp) drawCam();
}
function drawCam() {
  const ui = $("#camui"); if (!ui) return; const n = camNext(), q = CAM.q || { light: "ok", sharp: false, ok: false }, done = camComplete();
  const shotsDone = CAM.plan.filter((p) => CAM.state[p] && CAM.state[p].s !== "pending").length;
  if (n === "damage" && !CAM.dmgTouched) CAM.dmg = true;
  const chip = (ok, txt, ic) => `<span class="qchip ${ok ? "ok" : "no"}">${icon(ic, "i16", 2.4)}${txt}</span>`;
  const mini = CAM.mode === "report" ? `<div class="mini">${TM.carTop(selVehicle().color)}${Object.entries(TM.ZONES).map(([z, [x, y]]) => { const s = CAM.state[z]; const cls = z === n ? "cur" : s?.s === "captured" ? (s.damage ? "bad" : "ok") : s?.s === "skipped" ? "skip" : ""; return `<b class="${cls}" style="left:${x * 100}%;top:${y * 100}%"></b>`; }).join("")}</div>`
    : `<span class="pill" style="font-size:13px">${icon("flag", "i16")}${L("طلب المقيّم", "Requested by assessor")}</span>`;
  ui.innerHTML = `<div class="row between"><button class="glass press" data-a="camClose" aria-label="${L("إغلاق", "Close")}">${icon("x", "i18", 2)}</button>
     ${n ? `<span class="pill"><span class="num" style="opacity:.65;font-size:13px">${shotsDone + 1}/${CAM.plan.length}</span>${esc(TM.shotName(n))}${CAM.mode === "report" && TM.OPTIONAL.has(n) ? `<em class="opt">${L("اختيارية", "Optional")}</em>` : ""}</span>` : `<span class="pill">${icon("check", "i16", 2.4)}${L("اكتمل التوثيق", "Documentation complete")}</span>`}
     <div class="row gap8"><button class="glass press ${EYE.on ? "eye-on" : ""}" data-a="eyeToggle" aria-label="${L("مساعد الكاميرا", "Camera assistant")}" aria-pressed="${EYE.on}">${icon("sparkle", "i18", 2)}</button>
     <button class="glass press" data-a="torch" aria-label="${L("الفلاش", "Flash")}" aria-pressed="${CAM.torch}">${icon(CAM.torch ? "bolt" : "boltOff", "i18", 2)}</button></div></div>
   <div class="row gap8 center" style="margin-top:14px">${chip(q.sharp, q.sharp ? L("واضحة", "Sharp") : L("ثبّت الجوال", "Hold steady"), q.sharp ? "check" : "hand")}${chip(q.light === "ok", q.light === "ok" ? L("الإضاءة جيدة", "Good light") : q.light === "dark" ? L("مظلمة، شغّل الفلاش", "Too dark, use flash") : L("ساطعة جدًا", "Too bright"), q.light === "ok" ? "sun" : "alert")}</div>
   ${CAM.sim ? `<p class="cap" style="text-align:center;color:rgba(255,255,255,.75);margin-top:10px;padding:0 20px">${L("لا توجد كاميرا متاحة هنا. التقط صورة تجريبية أو ارفع صورة من جهازك.", "No camera is available here. Take a demo shot or upload a photo from your device.")}</p>` : ""}
   <div class="guide ${q.ok ? "ok" : ""}"><i></i><i></i><i></i><i></i></div>
   ${(() => { const e = EYE.on && EYE.last?.shot === n ? EYE.last : null;
     return e ? `<span class="hint-pill eye ${e.ok ? "ok" : ""}">${icon("sparkle", "i16", 2)}<span>${esc(e.say || e.sees)}</span>${e.damage ? `<em>${L("ضرر ظاهر", "Damage seen")}</em>` : ""}</span>`
       : `<span class="hint-pill">${L("ابتعد خطوتين حتى تظهر الزاوية كاملة", "Step back two paces so the whole corner fits")}</span>`; })()}
   ${n ? `<div class="row center" style="margin-bottom:12px"><button class="pill press dmgt ${CAM.dmg ? "on" : ""}" data-a="dmgToggle" aria-pressed="${CAM.dmg}">${icon("alert", "i16", 2.2)}${L("يظهر فيها ضرر", "Shows damage")}</button></div>` : ""}
   <div class="row between" style="align-items:center">
     <div style="flex:1;display:flex">${mini}</div>
     <button class="shutter press" data-a="shutter" ${q.ok && n ? "" : "disabled"} aria-label="${L("التقط صورة", "Capture photo")}"><b></b></button>
     <div style="flex:1;display:flex;justify-content:flex-end;gap:8px;align-items:center">
      <label class="glass press" aria-label="${L("رفع صورة", "Upload photo")}" style="cursor:pointer">${icon("upload", "i18", 2)}<input type="file" accept="image/*" hidden id="camUp"></label>
      ${done ? `<button class="pill press" data-a="camDone" style="background:#fff;color:#000">${CAM.mode === "report" ? L("التفاصيل", "Details") : L("إرسال", "Send")} ${icon(TM.fwd(), "i16", 2.4)}</button>`
            : CAM.mode === "report" ? `<button class="pill press" data-a="camSkip" ${n ? "" : "disabled"} style="font-weight:500">${L("تخطي", "Skip")}</button>` : ""}
     </div></div>`;
  $("#camUp").onchange = async (e) => { const f = e.target.files[0]; if (f) await savePhoto(f); };
}
async function takePhoto() {
  const n = camNext(); if (!n) return; const fl = $("#flash"); fl.classList.remove("go"); void fl.offsetWidth; fl.classList.add("go"); TM.vib();
  const v = $(".cam video"); const c = document.createElement("canvas");
  if (v && v.videoWidth) { const s = Math.min(1, 2560 / Math.max(v.videoWidth, v.videoHeight)); c.width = v.videoWidth * s; c.height = v.videoHeight * s; c.getContext("2d").drawImage(v, 0, 0, c.width, c.height); }
  else await demoFrame(c, n);
  const blob = await new Promise((r) => c.toBlob(r, "image/jpeg", 0.86)); await savePhoto(blob);
}
async function demoFrame(c, n) {
  c.width = 1280; c.height = 960; const x = c.getContext("2d"); const g = x.createLinearGradient(0, 0, 0, 960); g.addColorStop(0, "#9aa3ad"); g.addColorStop(0.55, "#5b636c"); g.addColorStop(1, "#2a2e33"); x.fillStyle = g; x.fillRect(0, 0, 1280, 960);
  x.fillStyle = "rgba(255,255,255,.08)"; for (let i = 0; i < 9; i++) x.fillRect(0, 640 + i * 36, 1280, 2);
  // An SVG drawn into a canvas can't see page CSS variables, so resolve them first (paint follows the vehicle colour).
  const css = getComputedStyle(document.documentElement); const paint = TM.PAINTS[selVehicle().color];
  const val = (k) => (paint && k === "paint-hi" ? paint[0] : paint && k === "paint-mid" ? paint[1] : paint && k === "paint-lo" ? paint[2] : css.getPropertyValue("--" + k).trim() || "#333");
  const svg = TM.carSide("black").replace(/style="[^"]*"/, "").replace(/var\(--([a-z-]+)\)/g, (m, k) => val(k)).replace(/class="car-side"/, 'xmlns="http://www.w3.org/2000/svg" width="1150" height="490"');
  const img = new Image(); img.src = "data:image/svg+xml;charset=utf-8," + encodeURIComponent(svg);
  const ok = await new Promise((r) => { img.onload = () => r(true); img.onerror = () => r(false); });
  if (ok) x.drawImage(img, 65, 330, 1150, 490);
  if (CAM.dmg) { const rg = x.createRadialGradient(980, 560, 10, 980, 560, 150); rg.addColorStop(0, "rgba(238,63,44,.55)"); rg.addColorStop(1, "rgba(238,63,44,0)"); x.fillStyle = rg; x.fillRect(800, 400, 360, 330); }
  x.fillStyle = "rgba(255,255,255,.85)"; x.font = "600 30px Inter, sans-serif"; x.fillText(TM.shotName(n) + "  ·  " + new Date().toLocaleString("en-GB"), 40, 64);
}
// The evaluation centre takes JPEG only, and checks each photo against the fingerprint taken
// here, so an uploaded PNG or HEIC is turned into the JPEG that will be sent before hashing.
async function asJpeg(blob) {
  if (blob.type === "image/jpeg") return blob;
  try {
    const bmp = await createImageBitmap(blob); const cv = document.createElement("canvas");
    cv.width = bmp.width; cv.height = bmp.height; cv.getContext("2d").drawImage(bmp, 0, 0);
    return (await new Promise((r) => cv.toBlob(r, "image/jpeg", 0.88))) || blob;
  } catch { return blob; }
}
async function savePhoto(blob) {
  const n = camNext(); if (!n) return;
  blob = await asJpeg(blob);
  const buf = await blob.arrayBuffer(); const sha = await TM.sha256(buf); const thumb = await TM.thumb(blob); if (!thumb) { TM.toast(L("تعذر قراءة الصورة. اختر صورة أخرى.", "Couldn't read that photo. Choose another."), "alert"); return; }
  const id = `${n}-${sha.slice(0, 8)}`; BLOBS[id] = URL.createObjectURL(blob);
  CAM.state[n] = { s: "captured", id, sha, tsha: await TM.sha256(thumb), bytes: buf.byteLength, thumb, damage: CAM.dmg, at: TM.nowISO() };
  CAM.dmg = false; CAM.dmgTouched = false;
  if (CAM.mode === "report") { if (!D.det.when) D.det.when = toLocalInput(new Date()); saveDraft(); }
  TM.toast(L("حُفظت الصورة مع بصمتها الرقمية", "Photo saved with its SHA-256 fingerprint"), "lock"); drawCam();
}
function skipSheet() {
  TM.sheet(`<h2 class="h-head" style="text-align:center">${L("لماذا تتخطى هذه الصورة؟", "Why are you skipping this photo?")}</h2>${Object.entries(TM.SKIP).map(([k, l]) => `<button class="opt press" data-skip="${k}">${pick(l)}</button>`).join("")}<p class="cap" style="text-align:center;margin-top:12px">${L("يرى المقيّم السبب بجانب الصورة.", "The assessor sees the reason next to the photo.")}</p>`,
    (s, close) => s.querySelectorAll("[data-skip]").forEach((b) => (b.onclick = () => { const n = camNext(); if (n) CAM.state[n] = { s: "skipped", reason: b.dataset.skip }; saveDraft(); close(); drawCam(); })));
}
async function camDone() {
  closeCamera();
  if (CAM.mode === "report") { D.step = "details"; saveDraft(); V.ov = { name: "report" }; renderOv(); return; }
  // requested shots → evidence on the case + provideInfo
  const c = TM.case(CAM.caseId);
  for (const [shot, s] of Object.entries(CAM.state)) if (s.s === "captured") TM.db.evidence.push({ id: s.id, caseId: c.id, kind: "photo", shot, sha: s.sha, tsha: s.tsha, bytes: s.bytes, at: s.at, truth: "reported", damage: s.damage, thumb: s.thumb, requested: true });
  c.manifestRoot = await TM.manifestRoot(c.id, TM.caseEvidence(c.id));
  TM.act(c.id, "provideInfo", "driver", { patch: { infoRequest: null } });
  TM.toast(L("أُرسلت الصور المطلوبة للمقيّم", "Requested photos sent to the assessor")); V.ov = { name: "case", id: c.id }; V.caseTab = "evidence"; renderOv();
}

/* ---------- details stepper ---------- */
const DSTEPS = [["متى وأين", "When and where", "pin"], ["المركبة الأخرى", "Other vehicle", "car"], ["السائق الآخر", "Other driver", "user"], ["ماذا حدث", "What happened", "edit"], ["الأشخاص", "People", "users"]];
function toLocalInput(d) { const p = (n) => String(n).padStart(2, "0"); return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`; }
function detailsView() {
  const st = D.detailStep, d = D.det;
  const bodies = [stepWhere, stepOther, stepDriver, stepHappened, stepPeople];
  return `<div class="row between">${backBtn("detBack")}<div class="col" style="align-items:center"><span class="cap">${L(`الخطوة ${st + 1} من 5`, `Step ${st + 1} of 5`)}</span><b>${pick(DSTEPS[st])}</b></div><span style="width:44px"></span></div>
   <div class="dstep">${DSTEPS.map((s, i) => `<button class="press ${i < st ? "done" : i === st ? "cur" : ""}" data-a="detGo" data-v="${i}" aria-label="${pick(s)}">${i < st ? icon("check", "i16", 2.6) : icon(s[2], "i16")}</button>`).join("<i></i>")}</div>
   <div class="scroll"><div class="col gap20 slide-in" style="padding:8px 0 24px">${bodies[st](d)}
     <p class="cap row gap6">${icon("lock", "i16", 2)}${L("كل حقل يُحفظ على جوالك كمعلومة «مُبلَّغ».", "Every field saves on your phone as a Reported fact.")}</p></div></div>
   <button class="btn press" data-a="detNext">${st < 4 ? L("حفظ ومتابعة", "Save and continue") : L("راجع البلاغ", "Review the report")} ${icon(TM.fwd(), "i18", 2.2)}</button>
   <button class="txt press" data-a="detSkip" style="width:100%">${L("سأضيفها لاحقًا", "I'll add this later")}</button>`;
}
const field = (id, path, label, val, attrs = "", hint = "", cls = "") => `<div class="field"><label for="${id}">${label}</label><input id="${id}" class="input ${cls}" data-f="${path}" value="${esc(val)}" ${attrs}>${hint}</div>`;
function stepWhere(d) {
  const hasLoc = d.lat != null;
  return `${field("fWhen", "when", L("التاريخ والوقت", "Date and time"), d.when, 'type="datetime-local" dir="ltr"', `<span class="hint">${L("مأخوذ من وقت أول صورة ويمكن تعديله.", "Prefilled from the first photo's time. You can edit it.")}</span>`)}
   <div class="mapcard ${hasLoc ? "has" : ""}"><div class="grid-bg"></div>${hasLoc ? `<span class="mpin">${icon("pin", "i24", 2)}</span><span class="coords num" dir="ltr">${d.lat.toFixed(4)}, ${d.lng.toFixed(4)}</span>` : ""}
     <button class="btn ghost sm press" data-a="locate" style="position:absolute;bottom:12px;inset-inline-start:12px">${icon("target", "i18")}${L("استخدم موقعي", "Use my location")}</button></div>
   ${field("fAddr", "address", L("وصف العنوان", "Address"), d.address, `placeholder="${L("طريق الملك فهد، الرياض", "King Fahd Road, Riyadh")}"`)}
   <div class="field"><span class="flabel">${L("نوع الطريق", "Road type")}</span><div class="chips">${TM.ROADS.map(([k, ar, en]) => `<button class="chip press ${d.road === k ? "on" : ""}" data-a="setDet" data-k="road" data-v="${k}">${L(ar, en)}</button>`).join("")}</div></div>`;
}
function stepOther(d) {
  const o = d.other;
  const yn = (k, cur) => `<div class="seg full"><button class="${cur === true ? "on" : ""}" data-a="setOther" data-k="${k}" data-v="1">${L("نعم", "Yes")}</button><button class="${cur === false ? "on" : ""}" data-a="setOther" data-k="${k}" data-v="0">${L("لا", "No")}</button></div>`;
  return `<div class="field"><span class="flabel">${L("هل كانت هناك مركبة أخرى؟", "Was another vehicle involved?")}</span>${yn("involved", o.involved)}</div>
   ${o.involved ? `
   <button class="card row gap12 press" data-a="setOther" data-k="hitAndRun" data-v="${o.hitAndRun ? 0 : 1}" style="text-align:start"><span class="col grow gap4"><b>${L("السائق الآخر غادر المكان", "The other driver left the scene")}</b><span class="cap">${L("يخفي حقول السائق الآخر ويضيف ملاحظة لنجم.", "Hides the other-driver fields and adds a note for Najm.")}</span></span><span class="switch ${o.hitAndRun ? "on" : ""}"></span></button>
   <div id="plateHost">${plateInput(o.letters, o.digits, "o")}</div>
   ${D.shots.otherPlate?.s === "captured" ? `<div class="row gap12 well"><img src="${D.shots.otherPlate.thumb}" alt="" style="width:64px;height:48px;object-fit:cover;border-radius:10px"><span class="small grow">${L("صورة اللوحة محفوظة. أدخل الحروف كما تظهر فيها.", "Plate photo saved. Enter the letters as they appear in it.")}</span></div>` : `<p class="hint">${L("صوّر لوحة السيارة الأخرى من الكاميرا لتُرفق كدليل.", "Photograph the other car's plate in the camera so it's attached as evidence.")}</p>`}
   <div class="grid2">${field("fOMake", "other.make", L("الشركة", "Make"), o.make)}${field("fOModel", "other.model", L("الطراز", "Model"), o.model)}</div>
   <div class="field"><span class="flabel">${L("اللون", "Colour")}</span><div class="chips">${TM.COLORS.map(([k, ar, en, hex]) => `<button class="chip press ${o.color === k ? "on" : ""}" data-a="setOther" data-k="color" data-v="${k}"><i style="width:14px;height:14px;border-radius:50%;background:${hex};border:1px solid var(--line)"></i>${L(ar, en)}</button>`).join("")}</div></div>
   <div class="row between"><span class="flabel">${L("عدد المركبات المتضررة", "Vehicles involved")}</span><div class="stepper"><button data-a="otherCount" data-v="-1" aria-label="-">${icon("minus")}</button><span class="num">${o.count}</span><button data-a="otherCount" data-v="1" aria-label="+">${icon("plus")}</button></div></div>` : ""}`;
}
function stepDriver(d) {
  const o = d.other, p = d.od;
  if (o.involved === false) return `<div class="empty card"><div class="halo-s">${icon("user")}</div><p class="small">${L("لا توجد مركبة أخرى، فلا حاجة لبيانات سائق آخر.", "No other vehicle, so no other-driver details are needed.")}</p></div>`;
  if (o.hitAndRun) return `<div class="card col gap8" style="background:var(--warning-soft);border-color:transparent"><b>${L("ملاحظة لنجم", "Note for Najm")}</b><p class="small">${L("يذكر السائق المُبلِّغ أن الطرف الآخر غادر المكان. نجم يصدر قرار المسؤولية.", "The reporting driver states the other party left the scene. Najm will issue the liability decision.")}</p></div>`;
  const mErr = !TM.validMobile(p.mobile), iErr = !TM.validId(p.nid);
  return `${field("fOName", "od.name", L("اسم السائق الآخر", "Other driver's name"), p.name, `autocomplete="off" placeholder="${L("الاسم الكامل", "Full name")}"`)}
   ${field("fOMobile", "od.mobile", L("رقم الجوال", "Mobile number"), p.mobile, `dir="ltr" inputmode="tel" placeholder="05X XXX XXXX"`, `<span class="hint ${mErr ? "err" : ""}" id="hMobile">${mErr ? L("أدخل رقمًا سعوديًا يبدأ بـ 05 أو ‎+966 5", "Enter a Saudi number starting with 05 or +966 5") : p.mobile ? `<span dir="ltr" class="num">${TM.normalizeMobile(p.mobile)}</span>` : ""}</span>`, `num ${mErr ? "err" : ""}`)}
   ${field("fONid", "od.nid", L("رقم الهوية / الإقامة", "National ID / Iqama"), p.nid ? TM.maskId(p.nid) : "", `dir="ltr" inputmode="numeric" maxlength="10" placeholder="${L("10 أرقام", "10 digits")}" data-mask="1"`, `<span class="hint ${iErr ? "err" : ""}" id="hNid">${iErr ? L("أدخل 10 أرقام تبدأ بـ 1 أو 2", "Enter 10 digits starting with 1 or 2") : L("تُخفى الأرقام الأولى بعد مغادرة الحقل.", "Earlier digits are masked after you leave the field.")}</span>`, `num ${iErr ? "err" : ""}`)}
   <div class="field"><label for="fIns">${L("شركة التأمين", "Insurer")}</label><select id="fIns" class="select input" data-f="od.insurer"><option value="">${L("اختر شركة التأمين", "Choose the insurer")}</option>${TM.INSURERS.map(([k, ar, en]) => `<option value="${k}" ${p.insurer === k ? "selected" : ""}>${L(ar, en)}</option>`).join("")}</select></div>
   ${field("fOPol", "od.policy", L("رقم الوثيقة", "Policy number"), p.policy, 'dir="ltr"')}
   <div class="card col gap12"><div class="row gap12"><span class="ic i24">${icon("link", "i24")}</span><div class="col grow"><b>${L("ادعُ السائق الآخر لتأكيد بياناته", "Invite the other driver to confirm their details")}</b><span class="cap">${L("يؤكدها من جواله فتصبح «مؤكدة من الطرف».", "They confirm on their phone and the details become Verified-by-party.")}</span></div></div>
     ${p.verified ? `<span class="tag ok" style="align-self:flex-start">${icon("check", "i16", 2.4)}${L("مؤكدة من الطرف الآخر", "Verified by the other party")}</span>` : `<button class="btn ghost sm press" data-a="invite" style="align-self:flex-start">${icon("link", "i18")}${p.invited ? L("نسخ الرابط مجددًا", "Copy link again") : L("أنشئ رابط الدعوة", "Create invite link")}</button>`}</div>`;
}
function stepHappened(d) {
  const sk = d.sketch;
  const car = (k, label, color) => `<div class="scar" data-car="${k}" style="left:${sk[k].x * 100}%;top:${sk[k].y * 100}%;--r:${sk[k].r}deg"><span class="tagx">${label}</span>${TM.carTop(color)}</div>`;
  return `<div class="field"><div class="row between"><span class="flabel">${L("رسم توضيحي من الأعلى", "Top-down sketch")}</span><div class="seg"><button class="${!V.impactMode ? "on" : ""}" data-a="sketchMode" data-v="move">${L("تحريك", "Move")}</button><button class="${V.impactMode ? "on" : ""}" data-a="sketchMode" data-v="impact">${L("نقطة الاصطدام", "Impact")}</button></div></div>
     <div class="sketch" id="sketch">${car("own", L("سيارتك", "Yours"), selVehicle().color)}${d.other.involved !== false ? car("oth", L("الأخرى", "Other"), d.other.color || "white") : ""}${sk.impact ? `<span class="impact" style="left:${sk.impact.x * 100}%;top:${sk.impact.y * 100}%">${icon("bolt", "", 2.4)}</span>` : ""}</div>
     <span class="hint">${V.impactMode ? L("اضغط على موضع الاصطدام.", "Tap where the cars made contact.") : L("اسحب السيارتين لموضعهما، واضبط الاتجاه بالمنزلق.", "Drag both cars into place and set their direction with the sliders.")}</span>
     <div class="grid2"><label class="col gap4 cap">${L("اتجاه سيارتك", "Your car angle")}<input type="range" min="0" max="355" step="5" value="${sk.own.r}" data-rot="own"></label>${d.other.involved !== false ? `<label class="col gap4 cap">${L("اتجاه الأخرى", "Other car angle")}<input type="range" min="0" max="355" step="5" value="${sk.oth.r}" data-rot="oth"></label>` : ""}</div>
     <button class="txt press" data-a="sketchReset" style="align-self:flex-start">${icon("refresh", "i16")} ${L("إعادة الرسم", "Reset")}</button></div>
   <div class="field"><label for="fStmt">${L("إفادتك", "Your statement")}</label><textarea id="fStmt" class="textarea" data-f="statement" placeholder="${L("صف ما حدث كما هو، بدون استنتاجات.", "Describe what happened, facts only.")}">${esc(d.statement)}</textarea></div>
   ${d.suggestion ? `<div class="card col gap12" style="border-color:var(--info)"><div class="row between"><b>${L("ملخص مقترح", "Suggested summary")}</b>${TM.truthTag("suggested")}</div><p class="small ink">${esc(d.suggestion)}</p><p class="cap">${L("مسودة مولّدة من إجاباتك وتحمل وسم «مقترح». عدّلها أو اعتمدها. نجم يصدر قرار المسؤولية.", "Generated from your answers and labelled Suggested. Edit or accept it. Najm issues the liability decision.")}</p>
     <div class="row gap8"><button class="btn sm press" data-a="sugAccept">${L("أضفه لإفادتي", "Add to my statement")}</button><button class="txt press" data-a="sugDiscard">${L("تجاهل", "Discard")}</button></div></div>`
   : `<button class="btn ghost press" data-a="suggest">${icon("sparkle", "i18")}${L("اقترح ملخصًا من إجاباتي", "Suggest a summary from my answers")}</button>`}`;
}
function stepPeople(d) {
  const p = d.people;
  const stepper = (k, v) => `<div class="stepper"><button data-a="pplCount" data-k="${k}" data-v="-1" aria-label="-">${icon("minus")}</button><span class="num">${v}</span><button data-a="pplCount" data-k="${k}" data-v="1" aria-label="+">${icon("plus")}</button></div>`;
  return `<div class="card flush list"><div class="li"><b class="grow">${L("الأشخاص في سيارتك", "People in your car")}</b>${stepper("own", p.own)}</div>${d.other.involved && !d.other.hitAndRun ? `<div class="li"><b class="grow">${L("الأشخاص في السيارة الأخرى", "People in the other car")}</b>${stepper("oth", p.oth)}</div>` : ""}</div>
   <div class="field"><div class="row between"><span class="flabel">${L("الشهود (اختياري)", "Witnesses (optional)")}</span><button class="btn ghost sm press" data-a="addWitness">${icon("plus", "i16")}${L("إضافة", "Add")}</button></div>
     ${p.witnesses.map((w, i) => `<div class="card col gap8"><div class="row between"><b class="cap">${L("شاهد", "Witness")} ${i + 1}</b><button class="cbtn flat press" data-a="rmWitness" data-v="${i}" aria-label="${L("حذف", "Remove")}" style="width:36px;height:36px">${icon("trash", "i16")}</button></div><input class="input" data-f="people.witnesses.${i}.name" id="w${i}n" value="${esc(w.name)}" placeholder="${L("اسم الشاهد", "Witness name")}"><input class="input num" dir="ltr" inputmode="tel" data-f="people.witnesses.${i}.mobile" id="w${i}m" value="${esc(w.mobile)}" placeholder="05X XXX XXXX"></div>`).join("")}</div>
   <div class="field"><span class="flabel">${L("هل حضر المرور أو نجم؟", "Did the police or Najm attend?")}</span><div class="seg full"><button class="${p.authorities === true ? "on" : ""}" data-a="setAuth" data-v="1">${L("نعم", "Yes")}</button><button class="${p.authorities === false ? "on" : ""}" data-a="setAuth" data-v="0">${L("لا", "No")}</button></div></div>
   ${p.authorities ? field("fNajm", "people.najm", L("رقم تقرير نجم", "Najm report number"), p.najm, 'dir="ltr" placeholder="NJM-2026-88412"') : ""}`;
}
function setPath(obj, path, val) { const ks = path.split("."); let o = obj; ks.slice(0, -1).forEach((k) => (o = o[k])); o[ks.at(-1)] = val; }
function suggestSummary() {
  const d = D.det, o = d.other, road = TM.ROADS.find((r) => r[0] === d.road);
  const when = d.when ? TM.dt(new Date(d.when).toISOString()) : L("وقت غير محدد", "an unspecified time");
  const where = d.address || L("موقع غير محدد", "an unspecified location");
  const ar = [`وقع الحادث بتاريخ ${when} في ${where} على ${road ? road[1] : "طريق"}.`, o.involved ? (o.hitAndRun ? "كانت هناك مركبة أخرى غادر سائقها المكان." : `شاركت مركبة أخرى${o.make ? ` (${o.make} ${o.model})` : ""} وعدد المركبات ${o.count}.`) : "لم تشارك مركبة أخرى.", `كان في سيارة المُبلِّغ ${d.people.own} شخص${d.sketch.impact ? "، وحُددت نقطة الاصطدام على الرسم" : ""}.`];
  const en = [`The accident happened on ${when} at ${where} on a ${road ? road[2].toLowerCase() : "road"}.`, o.involved ? (o.hitAndRun ? "Another vehicle was involved and its driver left the scene." : `Another vehicle${o.make ? ` (${o.make} ${o.model})` : ""} was involved, ${o.count} vehicles in total.`) : "No other vehicle was involved.", `There ${d.people.own === 1 ? "was 1 person" : `were ${d.people.own} people`} in the reporting driver's car${d.sketch.impact ? ", and the point of impact is marked on the sketch" : ""}.`];
  return L(ar.join(" "), en.join(" "));
}

/* sketch interactions */
function bindSketch() {
  const sk = $("#sketch"); if (!sk) return;
  sk.onclick = (e) => { if (!V.impactMode) return; const r = sk.getBoundingClientRect(); D.det.sketch.impact = { x: (e.clientX - r.left) / r.width, y: (e.clientY - r.top) / r.height }; saveDraft(); renderOv(true); };
  sk.querySelectorAll("[data-car]").forEach((el) => {
    el.onpointerdown = (e) => { if (V.impactMode) return; e.preventDefault(); el.setPointerCapture(e.pointerId); el.style.cursor = "grabbing"; const r = sk.getBoundingClientRect(); const k = el.dataset.car;
      el.onpointermove = (m) => { const x = Math.min(0.95, Math.max(0.05, (m.clientX - r.left) / r.width)), y = Math.min(0.92, Math.max(0.08, (m.clientY - r.top) / r.height)); D.det.sketch[k].x = x; D.det.sketch[k].y = y; el.style.left = x * 100 + "%"; el.style.top = y * 100 + "%"; };
      el.onpointerup = () => { el.onpointermove = null; el.style.cursor = ""; saveDraft(); }; };
  });
  $$("[data-rot]").forEach((r) => (r.oninput = () => { const k = r.dataset.rot; D.det.sketch[k].r = +r.value; $(`[data-car="${k}"]`).style.setProperty("--r", r.value + "deg"); saveDraft(); }));
}

/* ---------- review ---------- */
function blockers() {
  const pend = TM.PLAN.filter((p) => !TM.OPTIONAL.has(p) && !D.shots[p]);
  const b = []; if (pend.length) b.push(["pending", pend]); if (!countCaptured()) b.push(["noPhotos"]); if (!D.det.when || !D.det.address.trim()) b.push(["details"]); if (!D.confirmed) b.push(["confirm"]);
  return b;
}
function reviewView() {
  const cap = TM.PLAN.filter((p) => D.shots[p]?.s === "captured"), sk = TM.PLAN.filter((p) => D.shots[p]?.s === "skipped"), pend = TM.PLAN.filter((p) => !TM.OPTIONAL.has(p) && !D.shots[p]);
  const bl = blockers(); const st = Object.fromEntries(Object.keys(TM.ZONES).map((z) => { const s = D.shots[z]; return [z, !s ? "rem" : s.s === "skipped" ? "skip" : s.damage ? "bad" : "ok"]; }));
  const d = D.det, o = d.other, od = d.od;
  const row = (l, v, step) => `<div class="li"><span class="cap" style="width:34%;flex:none">${l}</span><span class="grow small ink">${v || `<span class="cap">${L("لم يُدخل", "Not added")}</span>`}</span><button class="cbtn flat press" data-a="editStep" data-v="${step}" aria-label="${L("تعديل", "Edit")}" style="width:36px;height:36px">${icon("edit", "i16")}</button></div>`;
  return `<div class="col gap8" style="padding-bottom:8px">${backBtn("revBack")}<h1 class="h-display" style="margin-top:6px">${L("راجع بلاغك", "Review your report")}</h1><p class="body">${L("لن يُرسل شيء حتى تضغط إرسال.", "Nothing is sent until you tap Submit.")}</p></div>
   <div class="scroll"><div class="col gap24" style="padding:8px 0 24px">
    <div class="card row gap24"><div class="topcar" style="width:92px;margin:8px 22px;flex:none">${TM.carTop(selVehicle().color)}${TM.pins(st, true)}</div>
      <div class="col gap8 grow"><div class="num"><span style="font-size:52px;font-weight:300;line-height:1">${cap.length}</span><span style="font-size:20px;color:var(--ink3);font-weight:300">/${TM.PLAN.length}</span></div><p class="cap">${L("صورة", "photos")}</p>
      <div class="steps">${TM.PLAN.map((p, i) => `<b class="${i < cap.length + sk.length ? "on" : ""}"></b>`).join("")}</div>${sk.length ? `<p class="cap"><span class="num">${sk.length}</span> ${L("متخطاة", "skipped")}</p>` : ""}</div></div>
    ${pend.length ? `<div class="row gap12 warnbox">${icon("alert", "i20", 2)}<div class="col gap4"><b><span class="num">${pend.length}</span> ${L("صور مطلوبة لم تُلتقط بعد", "required photos not taken yet")}</b><button class="link press small" data-a="toCamera" style="text-align:start">${L("أكمل التصوير", "Continue taking photos")}</button></div></div>` : ""}
    ${cap.length ? `<div class="col gap12"><h2 class="h-head">${L("الصور", "Photos")}</h2><div class="thumbs">${cap.map((p) => { const s = D.shots[p]; return `<div class="th"><img src="${BLOBS[s.id] || s.thumb}" alt="${esc(TM.shotName(p))}">${s.damage ? '<span class="dmg"></span>' : ""}<button class="rt press" data-a="retake" data-v="${p}" aria-label="${L("إعادة التصوير", "Retake")}">${icon("redo", "", 2.4)}</button><span class="lbl">${esc(TM.shotName(p))}</span></div>`; }).join("")}</div></div>` : ""}
    ${sk.length ? `<div class="col gap12"><h2 class="h-head">${L("صور متخطاة", "Skipped photos")}</h2><div class="card flush list">${sk.map((p) => `<div class="li"><span class="grow">${esc(TM.shotName(p))}</span><span class="tag">${pick(TM.SKIP[D.shots[p].reason])}</span></div>`).join("")}</div><p class="cap">${L("يرى المقيّم السبب بجانب كل صورة.", "The assessor sees the reason next to each one.")}</p></div>` : ""}
    <div class="col gap12"><h2 class="h-head">${L("ملخص التفاصيل", "Details summary")}</h2><div class="card flush list">
      ${row(L("الوقت", "When"), d.when ? TM.dt(new Date(d.when).toISOString()) : "", 0)}${row(L("الموقع", "Where"), esc(d.address), 0)}
      ${row(L("المركبة الأخرى", "Other vehicle"), o.involved === false ? L("لا توجد", "None") : o.involved ? `${o.hitAndRun ? L("غادر المكان", "Left the scene") + " · " : ""}${TM.plateLatin(o.letters, o.digits) || ""} ${esc(o.make)} ${esc(o.model)}` : "", 1)}
      ${o.involved && !o.hitAndRun ? row(L("السائق الآخر", "Other driver"), [esc(od.name), od.mobile && TM.normalizeMobile(od.mobile), od.nid && TM.maskId(od.nid), TM.insurerName(od.insurer)].filter(Boolean).join(" · "), 2) : ""}
      ${row(L("الإفادة", "Statement"), esc(d.statement.slice(0, 90)) + (d.statement.length > 90 ? "…" : ""), 3)}
      ${row(L("الأشخاص", "People"), L(`${d.people.own} في سيارتك · ${d.people.witnesses.length} شهود`, `${d.people.own} in your car · ${d.people.witnesses.length} witnesses`), 4)}
    </div>${!d.when || !d.address.trim() ? `<p class="hint err">${L("أكمل التاريخ والعنوان في «متى وأين».", "Complete the date and address under When and where.")}</p>` : ""}</div>
    <div class="row gap12" style="align-items:flex-start"><span class="ic" style="width:34px;height:34px;border-radius:50%;background:var(--success-soft);color:var(--success);padding:8px">${icon("fingerprint", "", 2)}</span>
      <div class="col gap4"><b style="font-weight:600">${L("البصمة الرقمية للأدلة", "Evidence fingerprint")}</b><span class="mono ink2" dir="ltr" id="fp">···· ···· ···· ····</span><p class="cap">${L("أي تعديل على صورة بعد الإرسال يغيّر هذه البصمة.", "Changing any photo after submitting changes this fingerprint.")}</p></div></div>
    <button class="card check press" data-a="confirm" role="checkbox" aria-checked="${D.confirmed}"><span class="box ${D.confirmed ? "on" : ""}">${D.confirmed ? icon("check", "", 3) : ""}</span><span class="col gap4"><b style="font-weight:600">${L("أؤكد أن هذه الصور من هذا الحادث، كما هو الآن.", "I confirm these photos show this accident as it is now.")}</b><span class="cap">${L("تُسجّل الصور كما أبلغت عنها حتى يراجعها مقيّم مرخّص.", "Your photos are recorded as reported until a licensed assessor reviews them.")}</span></span></button>
   </div></div>
   <button class="btn press" data-a="submit" ${bl.length ? "disabled" : ""}>${icon("send")}${L("إرسال البلاغ", "Submit report")}</button>
   ${bl.length && !pend.length && countCaptured() ? `<p class="cap" style="text-align:center;margin-top:8px">${!D.confirmed ? L("أكّد الإفادة أعلاه لتفعيل الإرسال.", "Confirm the statement above to enable Submit.") : ""}</p>` : ""}`;
}
async function updateFingerprint() { const el = $("#fp"); if (!el) return; const items = Object.values(D.shots).filter((s) => s.s === "captured").map((s) => ({ id: s.id, kind: "photo", sha: s.sha, bytes: s.bytes })); el.textContent = TM.fp(await TM.manifestRoot(D.id, items)); }
function sendingView() {
  const n = countCaptured();
  return `<div class="col center grow gap24" style="justify-content:center;text-align:center">
    <div class="halo" style="--tint:var(--ink)"><div>${icon("upload", "", 1.6)}</div></div>
    <div class="col gap8"><h1 class="h-title" id="sendT">${L(`جارٍ إرسال 0 من ${n} صور`, `Sending 0 of ${n} photos`)}</h1><p class="body">${L("يمكنك قفل الجوال، سنكمل الإرسال.", "You can lock your phone; we'll keep going.")}</p></div>
    <div class="bar" style="width:min(320px,80%)"><i id="sendBar" style="width:0%"></i></div></div>`;
}
/* ================= evaluation centre ================= */
// Same contract as the Android app (apps/android/.../data/EvaluatorSync.kt): the report goes
// first so the case shows up at once, then each photo on its own request.
const CENTRE = localStorage.getItem("tm.centreUrl") || "https://tammat-evaluator.wasm.ink"; // override only for local testing
const CENTRE_SHOT = { front: "front", frontRight: "frontRightCorner", right: "rightSide", rearRight: "rearRightCorner", rear: "rear", rearLeft: "rearLeftCorner",
  left: "leftSide", frontLeft: "frontLeftCorner", roof: "roof", damage: "damageCloseUp", plate: "ownPlate", otherPlate: "otherPlate", scene: "wholeScene" };
const hex = (n) => [...crypto.getRandomValues(new Uint8Array(n))].map((b) => b.toString(16).padStart(2, "0")).join("");
// Per report, kept on this device: an unguessable id at the centre and the secret that lets
// only this browser add to it. Resending the same report reuses both.
function centreIdentity(caseId) {
  const k = "tm.centre." + caseId; let x = null;
  try { x = JSON.parse(localStorage.getItem(k)); } catch {}
  if (!x?.id || !x?.token) { x = { id: `${caseId.replace(/[^A-Za-z0-9_-]/g, "").slice(0, 40)}-${hex(16)}`, token: hex(32) }; localStorage.setItem(k, JSON.stringify(x)); }
  return x;
}
async function sendToCentre({ ref, root, now, caps, v, progress }) {
  const c = D.det, o = c.other, od = c.od, p = c.people, drv = me();
  const shots = TM.PLAN.map((k, i) => { const s = D.shots[k] || {}; const id = CENTRE_SHOT[k] || k;
    if (s.s === "captured") return { id, index: i, status: "captured", damage: !!s.damage, sha256: s.sha };
    if (s.s === "skipped") return { id, index: i, status: "skipped", skipReason: s.reason || "" };
    return { id, index: i, status: "pending" }; });
  const body = {
    reference: ref, manifestRoot: root, submittedAt: now, language: TM.lang === "en" ? "en" : "ar", demo: true, localCaseId: D.id,
    driver: { name: TM.pick(drv.name), phone: drv.phone || "" },
    vehicle: { make: TM.pick(v.make), model: TM.pick(v.model), year: v.year || null, color: v.color || "", plate: TM.plateAr(v.letters, v.digits), vin: v.vin || "" },
    details: {
      whenWhere: { dateTime: c.when ? new Date(c.when).toISOString() : now, latitude: c.lat, longitude: c.lng, address: c.address || "", roadType: c.road || "" },
      otherVehicle: { involved: o.involved ?? null, plateLettersAr: o.letters || "", plateDigits: o.digits || "", make: o.make || "", model: o.model || "", colorKey: o.color || "", vehicleCount: o.count || 0, hitAndRun: !!o.hitAndRun },
      otherDriver: { name: od.name || "", mobile: od.mobile || "", nationalId: od.nid ? TM.maskId(od.nid) : "", insurerId: od.insurer || "", policyNumber: od.policy || "" },
      happened: { statementText: c.statement || "" },
      people: { ownPassengers: p.own, otherPassengers: p.oth, witnesses: p.witnesses.filter((w) => w.name), authoritiesAttended: p.authorities ?? null, najmReportNumber: p.najm || "" },
    },
    shots,
  };
  const { id, token } = centreIdentity(D.id); body.id = id;
  const call = async (url, init) => { for (let wait = 1200, a = 0; a < 3; a++, wait *= 2) {
    try { const r = await fetch(url, { ...init, headers: { ...init.headers, "X-Upload-Token": token } }); if (r.ok || r.status === 409) return true; if (r.status < 500) return false; } catch {}
    await new Promise((r) => setTimeout(r, wait)); } return false; };
  progress(0);
  if (!(await call(`${CENTRE}/api/cases`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }))) return false;
  let ok = true, i = 0;
  for (const k of caps) {
    const url = BLOBS[D.shots[k].id]; let sent = false;
    // After a page reload only the thumbnail survives; the centre then shows that photo as missing.
    if (url) { const blob = await (await fetch(url)).blob(); sent = await call(`${CENTRE}/api/cases/${id}/photos/${CENTRE_SHOT[k] || k}`, { method: "PUT", headers: { "Content-Type": "image/jpeg" }, body: blob }); }
    ok = ok && sent; progress(++i);
  }
  return ok;
}

async function submit() {
  D.step = "sending"; renderOv();
  const caps = TM.PLAN.filter((p) => D.shots[p]?.s === "captured"); const n = caps.length;
  const progress = (i) => { const t = $("#sendT"); if (t) t.textContent = L(`جارٍ إرسال ${i} من ${n} صور`, `Sending ${i} of ${n} photos`); const b = $("#sendBar"); if (b) b.style.width = (n ? (i / n) * 100 : 100) + "%"; };
  const c = D.det, v = selVehicle(), now = TM.nowISO();
  const ev = caps.map((p) => { const s = D.shots[p]; return { id: s.id, caseId: D.id, kind: "photo", shot: p, sha: s.sha, tsha: s.tsha, bytes: s.bytes, at: s.at, truth: "reported", damage: s.damage, thumb: s.thumb }; });
  if (c.statement.trim()) { const sha = await TM.sha256(c.statement); ev.push({ id: "stmt-" + sha.slice(0, 8), caseId: D.id, kind: "statement", label: ["إفادة السائق المكتوبة", "Driver written statement"], sha, tsha: sha, seedStr: c.statement, bytes: new TextEncoder().encode(c.statement).length, at: now, truth: "reported" }); }
  const root = await TM.manifestRoot(D.id, ev);
  const ref = "TM-" + root.slice(0, 8).toUpperCase();
  const reached = await sendToCentre({ ref, root, now, caps, v, progress });
  TM.toast(reached ? L("وصل بلاغك لمركز التقييم. الخطوة الجاية: السيارة تروح للمركز بالسطحة أو تسوقها انت.", "Your report reached the evaluation centre. Next: the car goes there on a tow truck or you drive it.")
    : L("البلاغ محفوظ هنا، بس ما وصل لمركز التقييم. تأكد من الإنترنت وأرسله مرة ثانية.", "The report is saved here but didn't reach the evaluation centre. Check your connection and send it again."), reached ? "lock" : "alert");
  const caseObj = { id: D.id, ref, driverId: me().id, vehicleId: v.id, state: "draft", createdAt: D.startedAt, updatedAt: now, priority: TM.triageOutcome(D.triage).em ? "high" : "normal", manifestRoot: root,
    title: { ar: `حادث — ${c.address || "موقع غير محدد"}`, en: `Incident — ${c.address || "unspecified location"}` }, location: { ar: c.address, en: c.address },
    skipped: TM.PLAN.filter((p) => D.shots[p]?.s === "skipped").map((p) => [p, D.shots[p].reason]),
    details: { when: c.when ? new Date(c.when).toISOString() : now, road: c.road, lat: c.lat, lng: c.lng, other: { ...c.other, name: c.od.name, mobile: c.od.mobile, nidMasked: c.od.nid ? TM.maskId(c.od.nid) : "", insurer: c.od.insurer, policy: c.od.policy, verified: c.od.verified }, statement: c.statement, sketch: c.sketch, passengers: c.people.own, otherPassengers: c.people.oth, witnesses: c.people.witnesses.filter((w) => w.name), najm: c.people.najm, triage: D.triage } };
  TM.db.cases.push(caseObj); TM.db.evidence.push(...ev);
  TM.act(D.id, "submit", "driver");
  TM.notify(D.id, ["أُرسل بلاغك", "Your report was sent"], [`المرجع ${caseObj.ref}. سيصلك إشعار عند كل خطوة.`, `Reference ${caseObj.ref}. You'll be notified at each step.`]); TM.save();
  D.step = "submitted"; D.ref = caseObj.ref; saveDraft(); renderOv();
}
function submittedView() {
  const step = (l, st, d) => `<div class="ev"><div class="dot ${st}">${st === "done" ? icon("check", "", 2.6) : ""}</div><div class="row between" style="padding-top:3px"><span style="font-weight:${st ? 600 : 400};color:${st ? "var(--ink)" : "var(--ink3)"}">${pick(l)}</span>${d ? `<span class="cap">${d}</span>` : ""}</div></div>`;
  return `<div class="scroll"><div class="col gap24" style="text-align:center;padding:36px 0 24px">
    <div class="halo pop" style="--tint:var(--success);width:96px;height:96px"><div>${icon("check", "", 2)}</div></div>
    <div class="col gap8"><h1 class="h-display">${L("أُرسل بلاغك", "Report sent")}</h1><p class="body">${L("سيصلك إشعار عند كل خطوة. لا يلزمك شيء الآن.", "You'll get a notification at each step. Nothing needed from you now.")}</p></div>
    <button class="card col gap8 press" data-a="copyRef" style="width:100%;align-items:center"><span class="cap">${L("رقم المرجع", "Reference number")}</span><span class="mono" dir="ltr" style="font-size:28px;font-weight:600">${D.ref}</span><span class="cap row gap6">${icon("copy", "i16")}${L("اذكره عند التواصل مع نجم أو شركة التأمين.", "Quote it when you contact Najm or your insurer.")}</span></button>
    <div class="card tl" style="text-align:start">${step(["أُرسل البلاغ", "Report sent"], "done", L("الآن", "Now"))}${step(["تعيين مقيّم", "Assessor assigned"], "cur")}${step(["مراجعة الأضرار", "Damage review"], "")}${step(["قرار التأمين", "Insurance decision"], "")}</div>
   </div></div><button class="btn press" data-a="doneSubmitted">${L("تم", "Done")}</button>`;
}

/* ================= case detail ================= */
function caseView() {
  const c = TM.case(V.ov.id); if (!c) return "";
  const v = TM.vehicle(c), s = TM.STATES[c.state];
  const tabs = [["timeline", ["السجل", "Timeline"]], ["evidence", ["الأدلة", "Evidence"]], ["documents", ["المستندات", "Documents"]], ["messages", ["الرسائل", "Messages"]]];
  const unreadMsgs = TM.db.messages.filter((m) => m.caseId === c.id && m.from !== "driver" && !m.read).length;
  return `<div class="row between">${backBtn()}<div class="col" style="align-items:center"><span class="mono cap">${c.ref}</span><b>${L("تفاصيل الحالة", "Case details")}</b></div><button class="cbtn flat press" data-a="caseMore" aria-label="${L("المزيد", "More")}">${icon("dots")}</button></div>
  <div class="scroll"><div class="col gap20" style="padding:12px 0 24px">
    <div class="card col gap16">
      <div class="row gap16"><div style="width:96px;flex:none">${TM.carSide(v.color, "car-mini")}</div><div class="col grow gap4"><b class="h-head">${esc(pick(c.title))}</b><span class="cap">${esc(pick(c.location))}</span><span class="cap">${TM.dt(c.details?.when || c.createdAt)}</span></div></div>
      <div class="row between">${TM.stateTag(c.state)}<span class="cap num">${L("المرحلة", "Stage")} ${s.step}/9</span></div>
      <div class="steps">${Array.from({ length: 9 }, (_, i) => `<b class="${i < s.step ? "on" : ""}"></b>`).join("")}</div>
      <p class="small">${pick(TM.nextStepText(c))}</p>
    </div>
    ${najmPanel(c)}
    ${towPanel(c)}
    ${claimPanel(c)}
    ${casePanel(c)}
    <div class="seg full" role="tablist">${tabs.map(([k, l]) => `<button role="tab" class="${V.caseTab === k ? "on" : ""}" data-a="caseTab" data-v="${k}" aria-selected="${V.caseTab === k}">${pick(l)}${k === "messages" && unreadMsgs ? ` <span class="tag bad num" style="height:18px;padding:0 6px">${unreadMsgs}</span>` : ""}</button>`).join("")}</div>
    <div class="fade-in">${({ timeline: caseTimeline, evidence: caseEvidence, documents: caseDocs, messages: caseMessages })[V.caseTab](c)}</div>
  </div></div>`;
}
function casePanel(c) {
  if (c.state === "infoRequested" && c.infoRequest) {
    const as = TM.person(c.assessorId);
    return `<div class="card col gap12 needs-panel"><div class="row gap12">${icon("camera", "i24")}<div class="col grow"><span class="cap" style="color:var(--danger)">${L("مطلوب منك", "Needs you")}</span><b class="h-head">${L(`المقيّم يحتاج ${c.infoRequest.shots.length} صور إضافية`, `The assessor needs ${c.infoRequest.shots.length} more photos`)}</b></div></div>
      ${c.infoRequest.note ? `<div class="bub" style="max-width:100%"><b class="cap">${esc(pick(as?.name))}</b><br>${esc(c.infoRequest.note)}</div>` : ""}
      <div class="chips">${c.infoRequest.shots.map((k) => `<span class="tag">${icon("camera", "i16")}${esc(TM.shotName(k))}</span>`).join("")}</div>
      <button class="btn press" data-a="requestedCam" data-v="${c.id}">${icon("camera")}${L("افتح الكاميرا للقطات المطلوبة", "Open camera for the requested shots")}</button></div>`;
  }
  if (c.decision && ["decided", "inRepair", "awaitingApproval", "handedOver", "closed"].includes(c.state)) {
    const dec = c.decision;
    const assess = `<div class="card col gap12"><div class="row between"><h2 class="h-head">${L("نتيجة التقييم", "Assessment result")}</h2>${TM.truthTag("official")}</div>
      <div class="row between"><span class="small">${dec.repair ? L("إصلاح المركبة", "Repair the vehicle") : L("خسارة كلية", "Total loss")}</span><b class="num" style="font-size:22px">${TM.sar(dec.amount)}</b></div>
      <div class="col gap6"><span class="cap">${L("القطع المتضررة (مُراجَعة)", "Damaged parts (Reviewed)")}</span><div class="chips">${(dec.parts || []).map((p) => `<span class="tag">${esc(pick(p))}</span>`).join("")}</div></div>
      <p class="cap">${L("نجم يصدر قرار المسؤولية. التطبيق لا يحسب النسب.", "Najm issues the liability decision. The app doesn't compute percentages.")}</p></div>`;
    if (c.state === "decided") {
      if (c.workshopId) return assess + `<div class="card row gap12">${icon("hourglass", "i24")}<div class="col grow"><b>${esc(pick(TM.shop(c.workshopId).name))}</b><span class="cap">${L("بانتظار استلام الورشة لسيارتك", "Waiting for the workshop to receive your car")}</span></div></div>`;
      return assess + wsPeek(c.id);
    }
    if (c.state === "inRepair") return assess + repairProgress(c);
    if (c.state === "awaitingApproval") {
      const before = TM.caseEvidence(c.id).find((e) => e.damage && e.thumb);
      return repairProgress(c) + `<div class="card col gap16"><div class="col gap4"><h2 class="h-head">${L("وافق على الإصلاح قبل الاستلام", "Approve the repair before collection")}</h2><p class="small">${L("اسحب الفاصل للمقارنة بين قبل وبعد الإصلاح.", "Drag the divider to compare before and after the repair.")}</p></div>
        <div class="compare" id="cmp"><div class="layer before">${before ? `<img src="${before.thumb}" alt="" style="width:100%;height:100%;object-fit:cover">` : `<div style="width:88%;filter:saturate(.6)">${TM.carSide(TM.vehicle(c).color)}<span class="dmg-glow"></span></div>`}</div><div class="layer after" style="background:linear-gradient(#f4f5f7,#dfe2e6)"><div style="width:88%">${TM.carSide(TM.vehicle(c).color)}</div></div><span class="lab" style="inset-inline-start:12px">${L("قبل", "Before")}</span><span class="lab" style="inset-inline-end:12px">${L("بعد", "After")}</span><div class="handle"><b>${icon("swap", "i18", 2)}</b></div></div>
        <button class="btn press" data-a="approveRepair" data-v="${c.id}">${icon("check")}${L("موافقة واستلام", "Approve and collect")}</button>
        <button class="txt press" data-a="rejectRepair" data-v="${c.id}" style="width:100%">${L("هناك ما يحتاج مراجعة", "Something isn't right")}</button></div>`;
    }
    return assess;
  }
  return "";
}
function repairProgress(c) {
  const cur = c.state === "awaitingApproval" || c.state === "handedOver" || c.state === "closed" ? 6 : c.repairStage || 0;
  return `<div class="card col gap16"><div class="row between"><h2 class="h-head">${L("مراحل الإصلاح", "Repair progress")}</h2><span class="cap">${esc(pick(TM.shop(c.workshopId)?.name))}</span></div>
    <div class="rstages">${TM.REPAIR_STAGES.map(([ar, en, ic], i) => `<div class="rs ${i < cur ? "done" : i === cur ? "cur" : ""}"><span>${i < cur ? icon("check", "i16", 2.6) : icon(ic, "i16")}</span><em>${L(ar, en)}</em></div>`).join("")}</div></div>`;
}
function caseTimeline(c) {
  const evs = TM.caseEvents(c.id);
  return `<div class="card tl">${evs.map((e, i) => `<div class="ev"><div class="dot ${i === evs.length - 1 && !["closed", "withdrawn"].includes(c.state) ? "cur" : "done"}">${i === evs.length - 1 && !["closed", "withdrawn"].includes(c.state) ? "" : icon("check", "", 2.6)}</div>
    <div class="col gap4" style="padding-top:3px"><div class="row between"><b style="font-weight:600">${pick(TM.EVENT_LABEL[e.ev])}</b><span class="cap num">${TM.time(e.at)}</span></div>
    <div class="row gap8 wrap-row"><span class="cap">${pick(TM.ROLES[e.role])} · ${TM.date(e.at)}</span>${TM.truthTag(e.truth)}</div></div></div>`).join("")}</div>`;
}
function caseEvidence(c) {
  const ev = TM.caseEvidence(c.id); const photos = ev.filter((e) => e.kind === "photo"), other = ev.filter((e) => e.kind !== "photo");
  return `<div class="col gap16">
    <div class="card col gap12"><div class="row between"><b>${L("جذر بيان الأدلة", "Evidence manifest root")}</b>${TM.truthTag("verified")}</div><span class="mono small ink" dir="ltr" style="word-break:break-all">${c.manifestRoot || "…"}</span>
      <div class="row between wrap-row gap8"><span class="cap">${L(`${ev.length} عناصر أدلة محفوظة`, `${ev.length} evidence items stored`)}</span><button class="btn ghost sm press" data-a="verify" data-v="${c.id}" id="verifyBtn">${icon("shieldCheck", "i18")}${L("تحقق من السلامة", "Verify integrity")}</button></div><div id="verifyOut"></div></div>
    ${photos.length ? `<div class="thumbs">${photos.map((e) => { const lbl = e.label ? pick(e.label) : TM.shotName(e.shot); return `<div class="th" ${e.najmPhoto ? `data-a="najmPhoto" data-v="${e.id}"` : `data-ev="${e.id}"`}>${e.thumb ? `<img src="${BLOBS[e.id] || e.thumb}" alt="${esc(lbl)}">` : `<div style="width:70%">${TM.carSide(TM.vehicle(c).color)}</div>`}${e.damage ? '<span class="dmg"></span>' : ""}<span class="lbl">${esc(lbl)}</span></div>`; }).join("")}</div>` : ""}
    ${other.length ? `<div class="card flush list">${other.map((e) => `<div class="li">${icon(e.kind === "statement" ? "edit" : "doc")}<div class="col grow"><b>${esc(pick(e.label))}</b><span class="mono cap" dir="ltr">${e.sha.slice(0, 16)}…</span></div>${TM.truthTag(e.truth)}</div>`).join("")}</div>` : ""}
    ${(c.skipped || []).length ? `<div class="card flush list">${c.skipped.map(([p, r]) => `<div class="li"><span class="grow small">${esc(TM.shotName(p))}</span><span class="tag">${pick(TM.SKIP[r])}</span></div>`).join("")}</div>` : ""}
  </div>`;
}
function caseDocs(c) {
  const d = me(); const docs = [["shield", ["وثيقة التأمين", "Insurance policy"], `${TM.insurerName(d.insurer)} · ${d.policy}`, "official"], ["fingerprint", ["إثبات بيان الأدلة", "Evidence manifest proof"], (c.manifestRoot || "").slice(0, 16) + "…", "verified"]];
  if (c.decision) docs.push(["receipt", ["خطاب قرار شركة التأمين", "Insurer decision letter"], TM.sar(c.decision.amount), "official"]);
  if (["decided", "inRepair", "awaitingApproval", "handedOver", "closed"].includes(c.state)) docs.push(["flag", ["قرار نجم للمسؤولية", "Najm liability decision"], c.details?.najm || "NJM-2026", "official"]);
  return `<div class="card flush list">${docs.map(([i, t, s, tr]) => `<button class="li press" data-a="docPreview" data-v="${pick(t)}">${icon(i)}<div class="col grow"><b>${pick(t)}</b><span class="cap mono" dir="ltr">${esc(s)}</span></div>${TM.truthTag(tr)}</button>`).join("")}</div><p class="cap" style="margin-top:8px">${L("معاينة المستند الرسمي — بصمته مسجلة.", "Official document preview — its hash is recorded.")}</p>`;
}
function caseMessages(c) {
  const msgs = TM.db.messages.filter((m) => m.caseId === c.id); const as = TM.person(c.assessorId);
  msgs.forEach((m) => { if (m.from !== "driver") m.read = true; });
  return `<div class="card col gap16">${as ? `<div class="row gap12"><div class="avatar">${esc(TM.initials(pick(as.name)))}</div><div class="col grow"><b>${esc(pick(as.name))}</b><span class="cap">${L("مقيّم مرخّص", "Licensed assessor")} · <span class="mono">${as.lic}</span></span></div></div><hr class="sep">` : ""}
    <div class="chat">${msgs.length ? msgs.map((m) => `<div class="bub ${m.from === "driver" ? "me" : ""}">${esc(m.body)}<span class="meta num">${TM.time(m.at)}${m.from === "driver" ? " · " + L("مقروءة", "Read") : ""}</span></div>`).join("") : `<p class="cap" style="text-align:center">${L("لا توجد رسائل بعد. يمكنك مراسلة المقيّم هنا في أي وقت.", "No messages yet. Reach your assessor here anytime.")}</p>`}<span id="chatEnd"></span></div>
    <form class="composer" data-form="msg" data-v="${c.id}"><input id="msgIn" class="input" placeholder="${L("اكتب رسالة للمقيّم…", "Message the assessor…")}" autocomplete="off"><button class="cbtn press" type="submit" aria-label="${L("إرسال", "Send")}" style="background:var(--ink);color:var(--on-action);border:0">${icon("send", "i18")}</button></form></div>`;
}
function bindCompare() {
  const el = $("#cmp"); if (!el) return; let on = false;
  const set = (x) => { const r = el.getBoundingClientRect(); let p = ((x - r.left) / r.width) * 100; if (TM.lang === "ar") p = 100 - p; el.style.setProperty("--cut", Math.max(4, Math.min(96, p)) + "%"); };
  el.onpointerdown = (e) => { on = true; el.setPointerCapture(e.pointerId); set(e.clientX); }; el.onpointermove = (e) => on && set(e.clientX); el.onpointerup = () => (on = false);
}

/* ================= actions ================= */
/* ================= certified workshops ================= */
/* The MCC certified list, filtered by the insurer networks each insurer publishes. Distances are to the
   district or city centre, not the shop, so they are shown as approximate. Same rules as the Android app. */
const WSV = { net: undefined, q: "", city: "", svc: "", sort: "best", origin: null, note: "", caseId: null };
const RIYADH = [24.7136, 46.6753];
const MONO = ["#3E5C76", "#5B6C5D", "#7A5C61", "#5F5A86", "#4F6D7A", "#8C6A4F", "#55707A", "#6E6658"];
const GENERIC = new Set(["شركة", "شركه", "مؤسسة", "مؤسسه", "موسسه", "ورشة", "ورشه", "مركز", "فرع", "مجمع", "مجموعة", "الشركة", "مصنع"]);
const wsNetOf = () => (TM.WS.ins[me().insurer] ? me().insurer : null);
const wsNet = () => (WSV.net === undefined ? wsNetOf() : WSV.net);
const wsInsName = (id) => TM.insurerName(id) || pick([TM.WS.ins[id]?.ar, TM.WS.ins[id]?.en]) || id;
const wsCollision = (w) => w.services.includes("body") && w.services.includes("paint");
const wsAccepted = (w, net) => !net || w.acceptedBy.some((a) => a.insurer === net);
const wsPlace = (w) => [w.district ? pick([w.district.ar, w.district.en]) : "", pick([w.city.ar, w.city.en])].filter(Boolean).join(L("، ", ", "));
const wsSvc = (k) => pick([TM.WS.svc[k]?.ar || k, TM.WS.svc[k]?.en || k]);
function wsKm(o, w) {
  if (w.lat == null) return null;
  const r = (x) => (x * Math.PI) / 180, dLat = r(w.lat - o[0]), dLng = r(w.lng - o[1]);
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(r(o[0])) * Math.cos(r(w.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * 6371 * Math.asin(Math.sqrt(a));
}
/* "Best match": nearness and collision capability (body + paint) first, breadth of services after. */
function wsScore(w, km) {
  const near = km == null ? 0 : 40 / (1 + km / 10);
  return near + (wsCollision(w) ? 30 : 0) + Math.min(w.services.length, 13) * 1.5 + (w.geoPrecision === "district" ? 3 : 0);
}
function wsCityCentre(text) {
  const t = (text || "").toLowerCase();
  const w = (TM.WS.list || []).find((x) => x.lat != null && x.geoPrecision === "city" && ((x.city.en && t.includes(x.city.en.toLowerCase())) || (x.city.ar && t.includes(x.city.ar))));
  return w ? { at: [w.lat, w.lng], label: pick([w.city.ar, w.city.en]) } : null;
}
function wsOrigin() {
  if (WSV.origin) return { at: WSV.origin, mine: true };
  const c = WSV.caseId ? TM.case(WSV.caseId) : activeCase();
  const loc = c?.location, txt = !loc ? "" : typeof loc === "string" ? loc : Object.values(loc).join(" ");
  const hit = c ? wsCityCentre(txt) : null;
  return hit ? { at: hit.at, label: hit.label } : { at: RIYADH, label: L("الرياض", "Riyadh") };
}
function wsSearch(o, opt = {}) {
  const net = opt.net !== undefined ? opt.net : wsNet(), q = (opt.q ?? WSV.q).trim().toLowerCase();
  const city = opt.city ?? WSV.city, svc = opt.svc ?? WSV.svc, sort = opt.sort || WSV.sort;
  const out = (TM.WS.list || []).filter((w) => wsAccepted(w, net) && (!city || w.city.en === city) && (!svc || w.services.includes(svc)) &&
    (!q || w.name.toLowerCase().includes(q) || w.city.ar.includes(q) || w.city.en.toLowerCase().includes(q) || (w.district && (w.district.ar.includes(q) || w.district.en.toLowerCase().includes(q)))))
    .map((w) => ({ w, km: wsKm(o, w) }));
  const byKm = (a, b) => (a.km ?? 1e9) - (b.km ?? 1e9);
  if (sort === "near") out.sort(byKm);
  else if (sort === "svc") out.sort((a, b) => b.w.services.length - a.w.services.length || byKm(a, b));
  else if (sort === "name") out.sort((a, b) => a.w.name.localeCompare(b.w.name, "ar"));
  else out.sort((a, b) => wsScore(b.w, b.km) - wsScore(a.w, a.km));
  return out;
}
function wsMono(w, size = 48) {
  let h = 0; for (const ch of w.id) h = (h * 31 + ch.charCodeAt(0)) | 0;
  const tone = MONO[Math.abs(h) % MONO.length];
  const word = w.name.split(/[\s\-()]+/).find((x) => x.length > 1 && !GENERIC.has(x)) || w.name;
  const letter = (word.replace(/^[ال]+/, "") || word)[0];
  return `<span class="wsmono" style="--s:${size}px;--tone:${tone}" aria-hidden="true"><b>${esc(letter)}</b>${w.acceptedBy.length ? `<i>${icon("check", "", 3)}</i>` : ""}</span>`;
}
const wsKmTag = (km) => `<span class="wskm num">${km == null ? L("بدون موقع", "No location") : km < 0.5 ? L("نفس المنطقة", "Same area") : `≈ ${km < 10 ? km.toFixed(1) : Math.round(km)} ${L("كم", "km")}`}</span>`;
function wsRow({ w, km }, netName) {
  const extra = w.services.filter((k) => !(wsCollision(w) && (k === "body" || k === "paint")));
  const rest = extra.length - 2;
  return `<button class="card tap wsrow" data-a="wsOpen" data-v="${w.id}">${wsMono(w)}
    <span class="col grow gap4" style="min-width:0"><b class="wsname">${esc(w.name)}</b><span class="cap row gap4">${icon("pin", "i14")}${esc(wsPlace(w))}</span>
      <span class="chips">${netName && w.acceptedBy.length ? `<span class="tag ok">${L(`ضمن شبكة ${netName}`, `In ${netName} network`)}</span>` : ""}${wsCollision(w) ? `<span class="tag ink">${icon("wrench", "i14")}${L("سمكرة ودهان", "Body & paint")}</span>` : ""}${extra.slice(0, 2).map((k) => `<span class="tag">${esc(wsSvc(k))}</span>`).join("")}${rest > 0 ? `<span class="tag">+${rest}</span>` : ""}</span></span>
    ${wsKmTag(km)}</button>`;
}
/* Home and case: the insurer network's three best matches, and the way into the finder. */
function wsPeek(caseId = "") {
  if (!TM.WS.list) return "";
  const net = wsNetOf(), name = net ? wsInsName(net) : "";
  const top = wsSearch(wsOrigin().at, { net, q: "", city: "", svc: "", sort: "best" }).slice(0, 3);
  const count = (TM.WS.list || []).filter((w) => wsAccepted(w, net)).length;
  return `<div class="card col gap12 span wspeek"><div class="row gap8">${icon("shieldCheck", "i20")}<h2 class="h-head">${net ? L(`ورش شبكة ${name}`, `${name} network workshops`) : L("ورش معتمدة", "Certified workshops")}</h2></div>
    <p class="small">${L("الأنسب لإصلاح الحادث، من الورش المعتمدة اللي تقبلها شركة تأمينك.", "Best suited for accident repair, from certified workshops your insurer accepts.")}</p>
    <div class="col gap12">${top.map(({ w, km }) => `<button class="row gap12 press wsmini" data-a="workshops" data-v="${caseId}" data-open="${w.id}">${wsMono(w, 40)}<span class="col grow" style="min-width:0"><b class="small ink wsname">${esc(w.name)}</b><span class="cap">${esc(wsPlace(w))}</span></span>${wsKmTag(km)}</button>`).join("")}</div>
    <button class="btn ghost press" data-a="workshops" data-v="${caseId}">${icon("search")}${L(`اعرض الكل (${count})`, `See all (${count})`)}</button></div>`;
}
function workshopsView() {
  if (!TM.WS.list) return `<div class="row between">${backBtn("wsBack")}<h1 class="h-title">${L("ورش معتمدة", "Certified workshops")}</h1><span style="width:44px"></span></div><div class="empty"><span class="spin"></span></div>`;
  const net = wsNet(), netName = net ? wsInsName(net) : null, o = wsOrigin(), list = wsSearch(o.at);
  const total = TM.WS.list.length, inNet = TM.WS.list.filter((w) => wsAccepted(w, net)).length;
  const policy = wsNetOf(), cities = {};
  TM.WS.list.filter((w) => wsAccepted(w, net)).forEach((w) => { cities[w.city.en] = cities[w.city.en] || { n: 0, ar: w.city.ar }; cities[w.city.en].n++; });
  const chip = (a, v, on, label) => `<button class="chip press ${on ? "on" : ""}" data-a="${a}" data-v="${esc(v)}">${label}</button>`;
  const nets = [...(policy ? [policy] : []), ...Object.keys(TM.WS.ins).filter((k) => k !== policy)];
  return `<div class="row between">${backBtn("wsBack")}<div class="t" style="text-align:center"><h1 class="h-title">${L("ورش معتمدة", "Certified workshops")}</h1><p class="cap">${netName ? L(`${inNet} ورشة ضمن شبكة ${netName}`, `${inNet} workshops in the ${netName} network`) : L(`${total} ورشة معتمدة في المملكة`, `${total} certified workshops across the Kingdom`)}</p></div><span style="width:44px"></span></div>
  <div class="scroll"><div class="col gap12" style="padding-bottom:28px">
    <div class="wshero"><span class="row gap8 cap">${icon("shieldCheck", "i18")}${netName ? L(`شبكة ${netName}`, `${netName} network`) : L("كل الورش المعتمدة", "All certified")}</span>
      <div class="row gap8" style="align-items:baseline"><span class="num wsbig">${inNet}</span><span>${L("ورشة معتمدة", "certified workshops")}</span></div>
      <div class="row gap24"><span class="col"><b class="num">${Object.keys(cities).length}</b><span class="cap">${L("مدينة", "cities")}</span></span><span class="col"><b class="num">${total}</b><span class="cap">${L("في قائمة الاعتماد", "on the certified list")}</span></span></div></div>
    <div class="field"><label for="wsQ">${L("بحث", "Search")}</label><input id="wsQ" type="search" value="${esc(WSV.q)}" placeholder="${L("اسم الورشة أو الحي أو المدينة", "Workshop, district or city")}" autocomplete="off"></div>
    <div class="chips scroll">${nets.map((k) => chip("wsNet", k, net === k, L(`شبكة ${wsInsName(k)}`, `${wsInsName(k)} network`))).join("")}${chip("wsNet", "", net === null, L("كل الورش المعتمدة", "All certified"))}</div>
    <div class="chips scroll">${[["best", ["الأنسب", "Best match"]], ["near", ["الأقرب", "Nearest"]], ["svc", ["أكثر خدمات", "Most services"]], ["name", ["حسب الاسم", "A to Z"]]].map(([k, l]) => chip("wsSort", k, WSV.sort === k, pick(l))).join("")}</div>
    <div class="chips scroll">${chip("wsCity", "", !WSV.city, L("كل المدن", "All cities"))}${Object.entries(cities).sort((a, b) => b[1].n - a[1].n).map(([en, c]) => chip("wsCity", en, WSV.city === en, `${esc(pick([c.ar, en]))} <span class="n num">${c.n}</span>`)).join("")}</div>
    <div class="chips scroll">${chip("wsSvc", "", !WSV.svc, L("كل الخدمات", "Any service"))}${Object.keys(TM.WS.svc).map((k) => chip("wsSvc", k, WSV.svc === k, esc(wsSvc(k)))).join("")}</div>
    <div class="row gap8 between"><span class="row gap6 small ink">${icon(o.mine ? "target" : "pin", "i18")}${o.mine ? L("المسافة من موقعك", "Distance from you") : L(`المسافة من وسط ${o.label}`, `Distance from central ${o.label}`)}</span>${o.mine ? "" : `<button class="chip press" data-a="wsLocate">${icon("target", "i16")}${L("استخدم موقعي", "Use my location")}</button>`}</div>
    ${WSV.note ? `<p class="cap" style="color:var(--warning)">${WSV.note}</p>` : ""}
    <p class="cap">${L("المسافات تقريبية: نحسبها من وسط الحي أو المدينة، مو من باب الورشة. الاتجاهات تفتح الخريطة على اسم الورشة.", "Distances are approximate: measured to the district or city centre, not the workshop door. Directions open the map on the workshop name.")}</p>
    <p class="cap" id="wsCount">${L(`${list.length} نتيجة`, `${list.length} results`)}</p>
    <div class="col gap12" id="wsList">${wsListHTML(list, netName)}</div>
  </div></div>`;
}
function wsListHTML(list, netName) {
  if (!list.length) return `<div class="card empty"><div class="halo-s">${icon("search")}</div><h2 class="h-head">${L("ما فيه ورش تطابق البحث", "No workshops match")}</h2><p class="small">${L("جرّب مدينة ثانية، أو اعرض كل الورش المعتمدة.", "Try another city, or show every certified workshop.")}</p><button class="btn ghost press" data-a="wsReset">${L("كل الورش المعتمدة", "All certified")}</button></div>`;
  return list.slice(0, 80).map((r) => wsRow(r, netName)).join("") + (list.length > 80 ? `<p class="cap" style="text-align:center">${L(`أول 80 من ${list.length}. ضيّق البحث بالمدينة أو الخدمة.`, `First 80 of ${list.length}. Narrow by city or service.`)}</p>` : "");
}
function wsDetail(id) {
  const w = TM.WS.byId[id]; if (!w) return;
  const km = wsKm(wsOrigin().at, w), c = WSV.caseId ? TM.case(WSV.caseId) : null;
  const canChoose = c && c.state === "decided" && !c.workshopId;
  const q = encodeURIComponent([w.name, w.district?.ar, w.city.ar].filter(Boolean).join(" "));
  TM.sheet(`<div class="row gap12" style="align-items:center">${wsMono(w, 60)}<div class="col grow gap6"><h2 class="h-head">${esc(w.name)}</h2><span class="cap">${esc(wsPlace(w))}</span><span class="row gap8"><span class="tag ok">${icon("check", "i14", 2.6)}${L("معتمدة", "Certified")}</span>${wsKmTag(km)}</span></div></div>
    <div class="col gap8" style="margin-top:16px"><b class="small ink">${L("الخدمات", "Services")}</b><div class="chips">${w.services.map((k) => `<span class="tag">${esc(wsSvc(k))}</span>`).join("")}</div></div>
    <div class="col gap8" style="margin-top:16px"><b class="small ink">${L("ليش تظهر هنا", "Why it is listed")}</b><p class="small">${L("مدرجة في قائمة الورش المعتمدة على vsafety.sa.", "Listed on the certified workshops register at vsafety.sa.")}</p>
      ${w.acceptedBy.map((a) => { const n = wsInsName(a.insurer), src = TM.WS.ins[a.insurer]?.source || ""; return `<p class="small">${L(`قائمة ${n} المنشورة (${esc(src)}) فيها «${esc(a.source)}»، وهذي من نفس الجهة. تأكد مع ${n} قبل ما تودّي السيارة.`, `${n}'s published list (${esc(src)}) includes "${esc(a.source)}", and this branch belongs to the same business. Confirm with ${n} before taking the car in.`)}</p>`; }).join("")}</div>
    <div class="col gap12" style="margin-top:18px"><a class="btn ghost press" href="https://www.google.com/maps/search/?api=1&query=${q}" target="_blank" rel="noopener" style="text-decoration:none">${icon("road")}${L("الاتجاهات", "Directions")}</a>
      ${canChoose ? `<button class="btn press" data-a="wsChoose" data-v="${w.id}" data-close>${icon("wrench")}${L("اختر هذه الورشة", "Choose this workshop")}</button>` : c && c.state !== "decided" && !c.workshopId ? `<p class="cap">${L("تقدر تختار الورشة بعد ما يصدر قرار التقييم.", "You can choose a workshop once the assessment decision is out.")}</p>` : ""}</div>`);
}
const WSA = {
  workshops: (v, el) => {
    WSV.caseId = v || null; WSV.origin = WSV.origin || null; openOv("workshops");
    const open = el?.dataset?.open;
    TM.loadWorkshops().then(() => { if (V.ov?.name === "workshops") { renderOv(true); if (open) wsDetail(open); } });
  },
  wsBack: () => { if (WSV.caseId) openOv("case", { id: WSV.caseId }); else closeOv(); },
  wsOpen: (v) => wsDetail(v),
  wsNet: (v) => { WSV.net = v || null; WSV.city = ""; renderOv(true); },
  wsSort: (v) => { WSV.sort = v; renderOv(true); },
  wsCity: (v) => { WSV.city = v; renderOv(true); },
  wsSvc: (v) => { WSV.svc = v; renderOv(true); },
  wsReset: () => { WSV.net = null; WSV.city = ""; WSV.svc = ""; WSV.q = ""; renderOv(true); },
  wsLocate: (v, el) => {
    el.innerHTML = `<span class="spin"></span>${L("جارٍ تحديد الموقع", "Locating")}`;
    const fail = () => { WSV.note = L("ما قدرنا نحدد موقعك، نحسب من وسط المدينة.", "Could not get your location, measuring from the city centre."); renderOv(true); };
    if (!navigator.geolocation) return fail();
    navigator.geolocation.getCurrentPosition((p) => { WSV.origin = [p.coords.latitude, p.coords.longitude]; WSV.note = ""; WSV.sort = "near"; renderOv(true); }, fail, { timeout: 8000, maximumAge: 120000 });
  },
  wsChoose: (v) => {
    const c = TM.case(WSV.caseId), w = TM.WS.byId[v]; if (!c || !w) return;
    TM.rememberShop(w); c.workshopId = w.id; c.updatedAt = TM.nowISO();
    TM.db.events.push({ id: TM.uid("ev"), caseId: c.id, ev: "workshopChosen", role: "driver", at: c.updatedAt, truth: "reported", note: w.id });
    TM.save(); TM.toast(L("اختيرت الورشة", "Workshop chosen"), "wrench"); openOv("case", { id: c.id });
  },
};
document.addEventListener("input", (e) => {
  if (e.target.id !== "wsQ") return;
  WSV.q = e.target.value; const net = wsNet(), list = wsSearch(wsOrigin().at);
  $("#wsList").innerHTML = wsListHTML(list, net ? wsInsName(net) : null);
  $("#wsCount").textContent = L(`${list.length} نتيجة`, `${list.length} results`);
});

const A = {
  tab: (v) => { V.tab = v; render(); $("#scr").scrollTop = 0; },
  report: () => (SELF_REPORT ? startReport() : A.howItWorks()), resume: () => { if (D.step === "camera") openCamera("report"); else openOv("report"); },
  closeOv: () => { if (V.ov?.name === "report" && D?.step === "submitted") return A.doneSubmitted(); closeOv(); },
  menu: () => TM.sheet(`<h2 class="h-head" style="text-align:center;margin-bottom:6px">${L("القائمة", "Menu")}</h2>
    <button class="opt press" data-close data-a="vehicles">${icon("car")}${L("المركبات", "Vehicles")}</button><button class="opt press" data-close data-a="tab" data-v="cases">${icon("shield")}${L("الحالات", "Cases")}</button><button class="opt press" data-close data-a="notifs">${icon("bell")}${L("الإشعارات", "Notifications")}</button>
    <button class="opt press" data-close data-a="langToggle">${icon("globe")}${L("Switch language to English", "التبديل إلى العربية")}</button><a class="opt press" href="admin.html">${icon("building")}${L("بوابة الإدارة", "Administration portal")}</a>`),
  langToggle: () => A.lang(TM.lang === "ar" ? "en" : "ar"),
  notifs: () => openOv("notifs"), vehicles: () => openOv("vehicles"), addVeh: () => addVehicleSheet(),
  selectVeh: (v) => { TM.db.vehicles.forEach((x) => (x.selected = x.id === v)); TM.save(); TM.toast(L("ستظهر في الرئيسية", "Now shown on Home")); },
  markRead: () => { TM.db.notifications.forEach((n) => (n.unread = false)); TM.save(); },
  openNotif: (v) => { const n = TM.db.notifications.find((x) => x.id === v); n.unread = false; TM.save(); if (n.caseId && TM.case(n.caseId)) { V.caseTab = "timeline"; openOv("case", { id: n.caseId }); } },
  casesFilter: (v) => { V.casesFilter = v; render(true); }, covFilter: (v) => { V.covFilter = v; render(true); },
  lang: (v) => { TM.setLang(v); render(true); }, theme: (v) => { TM.setTheme(v); render(true); },
  install: () => TM.sheet(`<h2 class="h-title" style="margin-bottom:12px">${L("أضِف تمت للشاشة الرئيسية", "Add Tammat to your Home Screen")}</h2><div class="col gap12">
    <div class="well row gap12"><b class="num">1</b><span class="small ink">${L("على الآيفون: افتح الرابط في Safari واضغط زر المشاركة", "On iPhone: open the link in Safari and tap the Share button")} ${icon("upload", "i16")}</span></div>
    <div class="well row gap12"><b class="num">2</b><span class="small ink">${L("اختر «إضافة إلى الشاشة الرئيسية» ثم «إضافة».", "Choose “Add to Home Screen”, then “Add”.")}</span></div>
    <div class="well row gap12"><b class="num">3</b><span class="small ink">${L("على أندرويد: من قائمة Chrome اختر «تثبيت التطبيق».", "On Android: in the Chrome menu choose “Install app”.")}</span></div></div><button class="btn press" data-close style="margin-top:16px">${L("تم", "Done")}</button>`),
  resetDemo: () => TM.sheet(`<h2 class="h-head" style="text-align:center">${L("إعادة بيانات التجربة؟", "Reset demo data?")}</h2><p class="small" style="text-align:center;margin:8px 0 16px">${L("تُحذف البلاغات والصور التي أضفتها، وتعود الحالات الأولية.", "Reports and photos you added are removed and the initial cases return.")}</p><button class="btn danger press" data-a="doReset" data-close>${L("إعادة البيانات", "Reset data")}</button><button class="txt press" data-close style="width:100%;margin-top:6px">${L("إلغاء", "Cancel")}</button>`),
  doReset: async () => { D = null; saveDraft(); await TM.reset(); V.tab = "home"; render(); TM.toast(L("أُعيدت البيانات الأولية", "Demo data restored")); },
  najm: () => TM.sheet(`<h2 class="h-head" style="text-align:center">${L("الاتصال بنجم", "Call Najm")}</h2><a class="opt press" href="tel:920000560">${icon("phone")}<span class="num">920000560</span></a><p class="cap" style="text-align:center;margin-top:10px">${L("إن لم يبدأ الاتصال، اطلب الرقم يدويًا.", "If the call doesn't start, dial the number manually.")}</p>`),
  tow: () => { const rc = myCases().find((c) => centreOf(c.id)); if (rc) { A.openCase(rc.id); return towLive(towOf(rc)) ? null : setTimeout(() => A.towAsk(rc.id), 350); } return A.towPlaceholder(); },
  towPlaceholder: () => TM.sheet(`<h2 class="h-title">${L("طلب سطحة", "Tow request")}</h2><p class="small" style="margin:8px 0 16px">${L("نجهّز طلب نقل للمركبة المختارة إلى أقرب مركز معتمد.", "We prepare a recovery request for the selected vehicle to the nearest approved centre.")}</p><div class="well row gap12" style="margin-bottom:16px"><div style="width:84px">${TM.carSide(selVehicle().color, "car-mini")}</div><div class="col"><b>${esc(vehName(selVehicle()))}</b><span class="cap num">${TM.plateLatin(selVehicle().letters, selVehicle().digits)}</span></div></div><button class="btn press" data-a="towConfirm" data-close>${icon("truck")}${L("تأكيد طلب السطحة", "Confirm tow request")}</button>`),
  towConfirm: () => TM.toast(L("حُفظ طلب السطحة. سيتواصل معك المزوّد.", "Tow request saved. The provider will contact you.")),
  docs: () => TM.sheet(`<h2 class="h-title" style="margin-bottom:8px">${L("المستندات المحفوظة", "Saved documents")}</h2>${[["shield", ["وثيقة التأمين الشامل", "Comprehensive insurance policy"]], ["doc", ["استمارة المركبة", "Vehicle registration"]], ["fingerprint", ["بيان أدلة الحالة النشطة", "Active case evidence manifest"]]].map(([i, l]) => `<div class="opt">${icon(i)}<span class="grow">${pick(l)}</span>${TM.truthTag("official")}</div>`).join("")}`),
  emergency: () => TM.sheet(`<h2 class="h-head" style="text-align:center">${L("أرقام الطوارئ", "Emergency numbers")}</h2><p class="cap" style="text-align:center;margin-bottom:4px">${L("اضغط للاتصال بالجهة المناسبة", "Tap to call the right service")}</p>${TM.EMERGENCY.map(([n, ar, en]) => `<a class="opt press" href="tel:${n}"><span style="color:var(--danger)">${icon("phone")}</span>${L(ar, en)}</a>`).join("")}`),
  answer: (v) => { const q = TM.nextQuestion(D.triage); if (!q) return; D.triage[q] = v; TM.vib(); saveDraft(); renderOv(); },
  toCamera: () => openCamera("report"),
  camClose: () => { closeCamera(); if (CAM.mode === "report") { saveDraft(); closeOv(); TM.toast(L("بلاغك محفوظ. أكمله متى شئت.", "Your report is saved. Finish it anytime."), "lock"); } else { V.ov = { name: "case", id: CAM.caseId }; renderOv(); } },
  torch: async () => { const t = CAM.stream?.getVideoTracks()[0]; CAM.torch = !CAM.torch; try { await t?.applyConstraints({ advanced: [{ torch: CAM.torch }] }); } catch (e) {} drawCam(); },
  dmgToggle: () => { CAM.dmg = !CAM.dmg; CAM.dmgTouched = true; drawCam(); },
  shutter: () => takePhoto(), camSkip: () => skipSheet(), camDone: () => camDone(),
  detBack: () => { if (D.detailStep > 0) { D.detailStep--; saveDraft(); renderOv(); } else openCamera("report"); },
  detGo: (v) => { D.detailStep = +v; saveDraft(); renderOv(); },
  detNext: () => { if (D.detailStep < 4) { D.detailStep++; saveDraft(); renderOv(); $("#ov .scroll")?.scrollTo(0, 0); } else { D.step = "review"; saveDraft(); renderOv(); updateFingerprint(); } },
  detSkip: () => { D.step = "review"; saveDraft(); renderOv(); updateFingerprint(); },
  setDet: (v, el) => { D.det[el.dataset.k] = v; saveDraft(); renderOv(true); },
  setOther: (v, el) => { const k = el.dataset.k; D.det.other[k] = k === "color" ? v : v === "1"; saveDraft(); renderOv(true); },
  otherCount: (v) => { D.det.other.count = Math.max(2, Math.min(8, D.det.other.count + +v)); saveDraft(); renderOv(true); },
  pplCount: (v, el) => { const k = el.dataset.k; D.det.people[k] = Math.max(k === "own" ? 1 : 0, Math.min(9, D.det.people[k] + +v)); saveDraft(); renderOv(true); },
  addWitness: () => { D.det.people.witnesses.push({ name: "", mobile: "" }); saveDraft(); renderOv(true); },
  rmWitness: (v) => { D.det.people.witnesses.splice(+v, 1); saveDraft(); renderOv(true); },
  setAuth: (v) => { D.det.people.authorities = v === "1"; saveDraft(); renderOv(true); },
  locate: (v, el) => {
    el.innerHTML = `<span class="spin"></span>${L("جارٍ تحديد الموقع", "Locating")}`;
    const done = (lat, lng, real) => { D.det.lat = lat; D.det.lng = lng; if (!D.det.address) D.det.address = L(`طريق الملك فهد، الرياض`, `King Fahd Road, Riyadh`); saveDraft(); renderOv(true); TM.toast(real ? L("حُدد موقعك", "Location found") : L("تعذر الوصول للموقع، استخدمنا موقعًا تقريبيًا. عدّل العنوان.", "Location unavailable, an approximate spot was used. Edit the address."), real ? "pin" : "info"); };
    if (!navigator.geolocation) return done(24.7136, 46.6753, false);
    navigator.geolocation.getCurrentPosition((p) => done(p.coords.latitude, p.coords.longitude, true), () => done(24.7136, 46.6753, false), { timeout: 6000, maximumAge: 60000 });
  },
  invite: async () => {
    D.det.od.invited = true; saveDraft(); const link = `https://tammat.sa/i/${D.id.slice(-6)}`;
    try { await navigator.clipboard.writeText(link); } catch (e) {}
    TM.sheet(`<h2 class="h-title">${L("رابط الدعوة", "Invite link")}</h2><p class="small" style="margin:8px 0 16px">${L("يفتحه السائق الآخر ويؤكد بياناته من جواله.", "The other driver opens it and confirms their details on their phone.")}</p>
      <div class="well row between gap12"><span class="mono small ink" dir="ltr">${link}</span>${icon("copy", "i18")}</div>
      <div class="qr" aria-hidden="true">${Array.from({ length: 121 }, (_, i) => `<i style="opacity:${(i * 7 + (i % 11) * 3) % 5 > 1 ? 1 : 0}"></i>`).join("")}</div>
      <button class="btn ghost press" data-a="simConfirm" data-close>${L("محاكاة تأكيد السائق الآخر", "Simulate the other driver confirming")}</button>`);
    TM.toast(L("نُسخ رابط الدعوة", "Invite link copied"), "copy");
  },
  simConfirm: () => { const od = D.det.od; if (!od.name) od.name = L("فهد المطيري", "Fahad Almutairi"); if (!od.mobile) od.mobile = "0559917342"; if (!od.insurer) od.insurer = "walaa"; od.verified = true; saveDraft(); renderOv(true); TM.toast(L("أكّد السائق الآخر بياناته", "The other driver confirmed their details")); },
  sketchMode: (v) => { V.impactMode = v === "impact"; renderOv(true); },
  sketchReset: () => { D.det.sketch = newDraft().det.sketch; saveDraft(); renderOv(true); },
  suggest: (v, el) => { el.innerHTML = `<span class="spin"></span>${L("جارٍ صياغة الملخص…", "Drafting a summary…")}`; setTimeout(() => { D.det.suggestion = suggestSummary(); saveDraft(); renderOv(true); }, 700); },
  sugAccept: () => { D.det.statement = (D.det.statement ? D.det.statement + "\n" : "") + D.det.suggestion; D.det.suggestion = null; saveDraft(); renderOv(true); },
  sugDiscard: () => { D.det.suggestion = null; saveDraft(); renderOv(true); },
  revBack: () => { D.step = "details"; saveDraft(); renderOv(); },
  editStep: (v) => { D.step = "details"; D.detailStep = +v; saveDraft(); renderOv(); },
  retake: (v) => { D.confirmed = false; openCamera("report", null, v); },
  confirm: () => { D.confirmed = !D.confirmed; saveDraft(); renderOv(true); updateFingerprint(); },
  submit: () => submit(),
  copyRef: async () => { try { await navigator.clipboard.writeText(D.ref); } catch (e) {} TM.toast(L("نُسخ رقم المرجع", "Reference copied"), "copy"); },
  doneSubmitted: () => { const id = D.id; D = null; saveDraft(); V.ov = null; $("#ov").innerHTML = ""; $("#ov").hidden = true; V.tab = "cases"; V.casesFilter = "all"; render(); },
  openCase: (v) => { V.caseTab = "timeline"; V.pickShop = null; openOv("case", { id: v }); },
  caseTab: (v) => { V.caseTab = v; renderOv(true); if (v === "messages") TM.save(); },
  requestedCam: (v) => openCamera("requested", v),
  pickShop: (v) => { V.pickShop = v; renderOv(true); },
  chooseShop: (v) => { const c = TM.case(v); c.workshopId = V.pickShop; c.updatedAt = TM.nowISO(); TM.db.events.push({ id: TM.uid("ev"), caseId: c.id, ev: "workshopChosen", role: "driver", at: c.updatedAt, truth: "reported", note: V.pickShop }); TM.save(); TM.toast(L("اختيرت الورشة. ستستلم سيارتك قريبًا.", "Workshop chosen. They'll receive your car shortly.")); },
  approveRepair: (v) => { TM.act(v, "approveRepair", "driver"); TM.toast(L("سُجلت الموافقة والاستلام", "Approval and handover recorded")); },
  rejectRepair: (v) => TM.sheet(`<h2 class="h-title">${L("ملاحظة على الإصلاح", "Report a repair issue")}</h2><div class="field" style="margin:14px 0"><label for="rjNote">${L("صف ما يحتاج انتباهًا", "Describe what needs attention")}</label><textarea id="rjNote" class="textarea" placeholder="${L("اذكر القطعة أو الدهان أو التركيب…", "Note the panel, paint or fit issue…")}"></textarea></div><button class="btn press" id="rjSend">${icon("send")}${L("إرسال الملاحظة للورشة", "Send note to the workshop")}</button>`,
    (s, close) => ($("#rjSend", s).onclick = () => { const n = $("#rjNote", s).value.trim(); if (!n) { $("#rjNote", s).classList.add("err"); return; } TM.act(v, "rejectRepair", "driver", { note: n }); TM.db.messages.push({ id: TM.uid("m"), caseId: v, from: "driver", body: n, at: TM.nowISO() }); TM.save(); close(); TM.toast(L("أُرسلت الملاحظة للورشة لإعادة الفحص", "Note sent to the workshop for a re-check")); })),
  verify: async (v, el) => {
    el.innerHTML = `<span class="spin"></span>${L("إعادة حساب SHA-256…", "Recomputing SHA-256…")}`; const out = $("#verifyOut");
    const ev = TM.caseEvidence(v); let ok = true; const rows = [];
    for (const e of ev) { const data = e.thumb || e.seedStr || ""; const h = await TM.sha256(data); const match = h === e.tsha; ok = ok && match; rows.push(`<div class="row between small"><span>${esc(e.shot ? TM.shotName(e.shot) : pick(e.label))}</span><span class="${match ? "ok-c" : "bad-c"} row gap4">${icon(match ? "check" : "x", "i16", 2.6)}${match ? L("مطابقة", "Match") : L("غير مطابقة", "Mismatch")}</span></div>`); await new Promise((r) => setTimeout(r, 60)); }
    const root = await TM.manifestRoot(v, ev); ok = ok && root === TM.case(v).manifestRoot;
    el.innerHTML = `${icon("shieldCheck", "i18")}${L("تحقق مجددًا", "Verify again")}`;
    out.innerHTML = `<div class="col gap8 fade-in" style="margin-top:4px"><div class="row gap8 ${ok ? "ok-c" : "bad-c"}" style="font-weight:600">${icon(ok ? "shieldCheck" : "alert", "i20", 2)}${ok ? L("تم التحقق: كل البصمات مطابقة.", "Verified: every file hash matches.") : L("اكتُشف عدم تطابق في ملف أو أكثر.", "Hash mismatch detected on one or more files.")}</div>${rows.join("")}</div>`;
  },
  docPreview: (v) => TM.sheet(`<h2 class="h-title">${esc(v)}</h2><div class="docprev"><div class="skel" style="height:14px;width:60%"></div><div class="skel" style="height:10px;width:90%"></div><div class="skel" style="height:10px;width:84%"></div><div class="skel" style="height:10px;width:70%"></div><div class="row between" style="margin-top:auto"><span class="cap">${L("ختم رسمي", "Official stamp")}</span>${TM.truthTag("official")}</div></div><p class="cap" style="text-align:center">${L("معاينة — بصمة المستند مسجلة في بيان الأدلة.", "Preview — the document hash is recorded in the evidence manifest.")}</p>`),
  caseMore: () => { const c = TM.case(V.ov.id); TM.sheet(`<h2 class="h-head" style="text-align:center">${c.ref}</h2><button class="opt press" data-close data-a="copyCaseRef" data-v="${c.ref}">${icon("copy")}${L("نسخ رقم المرجع", "Copy reference")}</button>${c.source !== "najm" && TM.canAct(c.state, "withdraw", "driver") ? `<button class="opt press" data-close data-a="withdraw" data-v="${c.id}" style="color:var(--danger)">${icon("x")}${L("سحب البلاغ", "Withdraw report")}</button>` : ""}`); },
  copyCaseRef: async (v) => { try { await navigator.clipboard.writeText(v); } catch (e) {} TM.toast(L("نُسخ رقم المرجع", "Reference copied"), "copy"); },
  withdraw: (v) => { TM.act(v, "withdraw", "driver"); TM.toast(L("سُحب البلاغ", "Report withdrawn")); },
};
/* ================= insurer: quotations and messages from the claims desk ================= */
// The claims desk (tammat-evaluator.wasm.ink/insurer/) prices the case this browser reported.
// The browser reads the claim with the same upload secret it used to send the report, so only
// the phone that reported can see or answer the quotation.
const CLAIMS = (() => { try { return JSON.parse(localStorage.getItem("tm.claims") || "{}"); } catch { return {}; } })();
const saveClaims = () => localStorage.setItem("tm.claims", JSON.stringify(CLAIMS));
function centreOf(caseId) { try { const x = JSON.parse(localStorage.getItem("tm.centre." + caseId)); return x?.id && x?.token ? x : null; } catch { return null; } }
function liveQuote(c) { const q = CLAIMS[c.id]?.quotes?.at(-1); return q && q.status === "sent" ? q : null; }
async function centreCall(caseId, path, body) {
  const who = centreOf(caseId); if (!who) return null;
  const init = body ? { method: "POST", headers: { "Content-Type": "application/json", "X-Upload-Token": who.token }, body: JSON.stringify(body) } : { headers: { "X-Upload-Token": who.token } };
  const r = await fetch(`${CENTRE}/api/cases/${encodeURIComponent(who.id)}/${path}`, init);
  if (!r.ok) throw Object.assign(new Error("http " + r.status), { status: r.status });
  return r.json();
}
function takeClaim(caseId, view) {
  const prev = CLAIMS[caseId]; CLAIMS[caseId] = view; saveClaims();
  const c = TM.case(caseId), pq = prev?.quotes?.at(-1), q = view.quotes?.at(-1);
  if (q && q.status === "sent" && q.id !== pq?.id) {
    const title = q.version > 1 ? ["وصلك عرض سعر معدّل من التأمين", "A revised quote from your insurer"] : ["وصلك عرض سعر من التأمين", "A quote from your insurer"];
    const body = `${TM.sar(q.totals.total)} · ${c?.ref || ""}`;
    TM.notify(caseId, title, [body, body]); TM.save(); TM.toast(pick(title), "bell"); TM.vib(30);
  }
  const pt = prev?.tow, nt = view.tow;
  if (nt && nt.status !== pt?.status && nt.status !== "requested" && nt.status !== "cancelled") {
    const txt = TOW_TEXT[nt.status], who = nt.operator ? `${nt.operator.name}${nt.operator.plate ? " · " + nt.operator.plate : ""}` : (c?.ref || "");
    TM.notify(caseId, txt, [who, who]); TM.save(); TM.toast(pick(txt), "truck"); TM.vib(30);
  }
  const fresh = (view.messages || []).filter((m) => m.from === "insurer" && !(prev?.messages || []).some((p) => p.id === m.id));
  if (prev && fresh.length) { const m = fresh.at(-1).text; TM.notify(caseId, ["رسالة من شركة التأمين", "Message from your insurer"], [m, m]); TM.save(); TM.toast(L("رسالة من شركة التأمين", "Message from your insurer"), "bell"); }
}
let claimPolling = false;
async function pollClaims() {
  if (claimPolling || document.hidden) return; claimPolling = true;
  let changed = false;
  try {
    for (const c of myCases()) {
      if (!centreOf(c.id)) continue;
      try {
        const v = await centreCall(c.id, "driver"); if (!v || JSON.stringify(v) === JSON.stringify(CLAIMS[c.id])) continue;
        // Only the truck moved: move it on the open map, no repaint.
        const strip = (x) => JSON.stringify({ ...x, tow: x?.tow ? { ...x.tow, truck: null, eta: null, updatedAt: null } : null });
        const onlyMoved = CLAIMS[c.id] && strip(v) === strip(CLAIMS[c.id]);
        takeClaim(c.id, v);
        if (!(onlyMoved && towNudge(c.id, v.tow))) changed = true;
      } catch {}
    }
  } finally { claimPolling = false; }
  // Never repaint under an open sheet, the camera or the report flow.
  if (!changed || document.querySelector(".sheet-bg") || ["camera", "report"].includes(V.ov?.name)) return;
  if (V.ov) renderOv(true); else render(true);
}
const QACT = { replace: ["استبدال", "Replace"], repair: ["إصلاح", "Repair"], paint: ["دهان", "Paint"], check: ["فحص", "Inspect"] };
function quotePeek() {
  const c = myCases().find(liveQuote); if (!c) return "";
  const q = liveQuote(c);
  return `<button class="card tap span row gap16 needs" data-a="openCase" data-v="${c.id}" style="text-align:start"><span class="nicon">${icon("doc", "i22")}</span>
    <span class="col grow gap4"><span class="cap" style="color:var(--danger)">${L("مطلوب منك", "Needs you")}</span><b>${L("عرض سعر من التأمين بانتظار ردك", "A quote from your insurer needs your answer")}</b>
    <span class="small num">${TM.sar(q.totals.total)} · ${L("حصتك", "Your share")} ${TM.sar(q.totals.customerPays)}</span></span>${icon(TM.fwd(), "i18")}</button>`;
}
function claimPanel(c) {
  const cl = CLAIMS[c.id]; if (!cl) return "";
  const q = cl.quotes?.at(-1), msgs = cl.messages || [], out = [];
  if (q) {
    const until = new Date(new Date(q.sentAt).getTime() + q.validDays * 864e5).toISOString();
    const st = { sent: [L("بانتظار ردك", "Waiting for you"), "warn"], approved: [L("وافقت على العرض", "You approved"), "ok"], declined: [L("رفضت العرض", "You declined"), "bad"] }[q.status] || [q.status, "info"];
    const row = (l, v, big) => `<div class="row between ${big ? "" : "small"}"><span>${l}</span><b class="num" style="${big ? "font-size:22px" : "font-weight:600"}">${v}</b></div>`;
    out.push(`<div class="card col gap12 ${q.status === "sent" ? "needs-panel" : ""}">
      <div class="row between"><h2 class="h-head">${L("عرض السعر من التأمين", "Quote from your insurer")}</h2><span class="tag ${st[1]}"><span class="dot"></span>${st[0]}</span></div>
      <div class="col gap8">${q.items.map((i) => `<div class="row between small"><span>${esc(i.part)} <span class="cap">· ${pick(QACT[i.action] || [i.action, i.action])}${i.qty > 1 ? ` ×${i.qty}` : ""}</span></span>
        <span class="num">${TM.sar((i.qty * i.price) + (i.hours * q.laborRate))}</span></div>`).join("")}</div>
      <div class="col gap6" style="border-top:1px solid var(--line);padding-top:10px">${row(L("القطع", "Parts"), TM.sar(q.totals.parts))}${row(L("الأجور", "Labour"), TM.sar(q.totals.labor))}${row(L("ضريبة القيمة المضافة", "VAT"), TM.sar(q.totals.vat))}${row(L("الإجمالي", "Total"), TM.sar(q.totals.total), true)}</div>
      <div class="grid2"><div class="card col gap4" style="padding:12px"><span class="cap">${L("تدفعه شركة التأمين", "Your insurer pays")}</span><b class="num">${TM.sar(q.totals.insurerPays)}</b></div>
        <div class="card col gap4" style="padding:12px"><span class="cap">${L("حصتك (التحمّل)", "Your share (deductible)")}</span><b class="num">${TM.sar(q.totals.customerPays)}</b></div></div>
      ${q.workshop?.name ? `<div class="row gap12 small">${icon("wrench", "i20")}<span class="col"><b>${esc(q.workshop.name)}</b>${q.workshop.city ? `<span class="cap">${esc(q.workshop.city)}</span>` : ""}</span></div>` : ""}
      ${q.note ? `<div class="bub" style="max-width:100%">${esc(q.note)}</div>` : ""}
      <p class="cap num">${L("النسخة", "Version")} ${q.version} · ${L("صالح حتى", "Valid until")} ${TM.date(until)}</p>
      ${q.status === "sent" ? `<div class="row gap8"><button class="btn press" style="flex:1" data-a="quoteApprove" data-v="${c.id}">${icon("check")}${L("موافق على العرض", "Approve the quote")}</button>
        <button class="btn ghost press" data-a="quoteDecline" data-v="${c.id}">${L("رفض", "Decline")}</button></div>` : ""}
      <p class="cap">${L("العرض من شركة التأمين. قرار المسؤولية يصدر من نجم.", "This quote is from your insurer. Najm issues the liability decision.")}</p></div>`);
  }
  if (msgs.length || q) out.push(`<div class="card col gap12"><div class="row between"><h2 class="h-head">${L("محادثة شركة التأمين", "Chat with your insurer")}</h2>${icon("msg", "i20")}</div>
    ${msgs.length ? `<div class="col gap8">${msgs.slice(-4).map((m) => `<div class="bub${m.from === "driver" ? " me" : ""}" style="max-width:90%;${m.from === "driver" ? "align-self:flex-end" : ""}">${esc(m.text)}<br><span class="cap">${TM.ago(m.at)}</span></div>`).join("")}</div>` : ""}
    <button class="btn ghost press" data-a="claimReply" data-v="${c.id}">${L("اكتب لشركة التأمين", "Write to your insurer")}</button></div>`);
  return out.join("");
}
async function decideQuote(id, decision, note, close) {
  const q = liveQuote(TM.case(id)); if (!q) return close();
  try {
    const v = await centreCall(id, "decision", { quoteId: q.id, decision, note });
    takeClaim(id, v); close(); TM.vib(20);
    TM.toast(decision === "approve" ? L("وصلت موافقتك لشركة التأمين", "Your approval reached your insurer") : L("وصل ردك لشركة التأمين", "Your answer reached your insurer"));
    renderOv(true);
  } catch (e) {
    TM.toast(e.status === 409 ? L("العرض تغيّر. حدّثنا الشاشة", "The quote changed. The screen is updated") : L("تعذّر الإرسال. تحقق من الإنترنت", "Couldn't send. Check your connection"), "alert");
    close(); pollClaims();
  }
}
const QA = {
  eyeToggle: () => { EYE.on = !EYE.on; TM.ls.set("tm.eye", EYE.on ? "1" : "0"); if (!EYE.on) { EYE.audio?.pause(); speechSynthesis?.cancel?.(); EYE.speaking = false; EYE.last = null; } drawCam(); },
  quoteApprove: (id) => {
    const q = liveQuote(TM.case(id)); if (!q) return;
    TM.sheet(`<h2 class="h-title">${L("الموافقة على عرض السعر", "Approve the quote")}</h2>
      <p class="body">${L(`إجمالي الإصلاح ${TM.sar(q.totals.total)}، وحصتك ${TM.sar(q.totals.customerPays)}. بعد موافقتك تعتمد شركة التأمين الإصلاح${q.workshop?.name ? " في " + esc(q.workshop.name) : ""}.`,
        `Repair total ${TM.sar(q.totals.total)}, your share ${TM.sar(q.totals.customerPays)}. Once you approve, your insurer authorizes the repair${q.workshop?.name ? " at " + esc(q.workshop.name) : ""}.`)}</p>
      <div class="col gap8" style="margin-top:16px"><button class="btn press" id="qaGo">${icon("check")}${L("أوافق", "I approve")}</button><button class="btn ghost press" data-close>${L("رجوع", "Back")}</button></div>`,
      (el, close) => { el.querySelector("#qaGo").onclick = (e) => { e.currentTarget.disabled = true; decideQuote(id, "approve", "", close); }; });
  },
  quoteDecline: (id) => {
    TM.sheet(`<h2 class="h-title">${L("رفض عرض السعر", "Decline the quote")}</h2><p class="small">${L("اكتب السبب لتعدّل شركة التأمين العرض.", "Say why, so your insurer can revise the quote.")}</p>
      <textarea id="qaNote" rows="3" maxlength="1000" style="width:100%;margin-top:12px" placeholder="${L("مثال: أفضّل ورشة أقرب", "For example: I'd prefer a closer workshop")}"></textarea>
      <div class="col gap8" style="margin-top:16px"><button class="btn danger press" id="qaGo">${L("إرسال الرفض", "Send my answer")}</button><button class="btn ghost press" data-close>${L("رجوع", "Back")}</button></div>`,
      (el, close) => { el.querySelector("#qaGo").onclick = (e) => { e.currentTarget.disabled = true; decideQuote(id, "decline", el.querySelector("#qaNote").value.trim(), close); }; });
  },
  claimReply: (id) => {
    TM.sheet(`<h2 class="h-title">${L("رسالة لشركة التأمين", "Message your insurer")}</h2>
      <textarea id="crText" rows="3" maxlength="2000" style="width:100%;margin-top:12px"></textarea>
      <div class="col gap8" style="margin-top:16px"><button class="btn press" id="crGo">${icon("send")}${L("إرسال", "Send")}</button><button class="btn ghost press" data-close>${L("رجوع", "Back")}</button></div>`,
      (el, close) => { el.querySelector("#crGo").onclick = async (e) => {
        const text = el.querySelector("#crText").value.trim(); if (!text) return; e.currentTarget.disabled = true;
        try { takeClaim(id, await centreCall(id, "driver-messages", { text })); close(); TM.toast(L("وصلت رسالتك", "Message sent")); renderOv(true); }
        catch { e.currentTarget.disabled = false; TM.toast(L("تعذّر الإرسال. تحقق من الإنترنت", "Couldn't send. Check your connection"), "alert"); } }; });
  },
};
/* ================= tow: request a truck, follow it live ================= */
// The tow operator's app (tammat-evaluator.wasm.ink/tow/) sees the request at once, accepts it
// and sends the truck's position. This browser reads it with the case's upload secret.
const TOW_STEPS = ["requested", "accepted", "en_route", "at_pickup", "loaded", "delivering", "delivered"];
const TOW_TEXT = {
  requested: ["وصل طلبك للسطحات القريبة", "Your request reached nearby tow trucks"],
  accepted: ["سطحة قبلت طلبك", "A tow truck accepted your request"],
  en_route: ["السطحة في الطريق لك", "The tow truck is on its way to you"],
  at_pickup: ["السطحة وصلت عندك", "The tow truck has arrived"],
  loaded: ["سيارتك على السطحة", "Your car is on the truck"],
  delivering: ["سيارتك في الطريق", "Your car is on its way"],
  delivered: ["وصلت سيارتك", "Your car has arrived"],
  cancelled: ["ألغيت طلب السطحة", "You cancelled the tow"],
};
const towOf = (c) => CLAIMS[c.id]?.tow || null;
const towLive = (t) => t && !["delivered", "cancelled"].includes(t.status);
const towDrop = (t) => t?.dropoff?.kind === "workshop" ? t.dropoff.name : L("مركز تمّت للتقييم", "Tammat evaluation centre");
function towPanel(c) {
  if (!centreOf(c.id)) return "";
  const t = towOf(c);
  if (!t || t.status === "cancelled") return `<div class="card row gap16"><span class="nicon">${icon("truck", "i22")}</span><span class="col grow gap4"><b>${L("تحتاج سطحة؟", "Need a tow truck?")}</b>
    <span class="small">${L("نرسل طلبك لسطحات قريبة وتتابع وصولها على الخريطة.", "We send your request to nearby trucks and you follow it on the map.")}</span></span>
    <button class="btn sm press" data-a="towAsk" data-v="${c.id}">${L("اطلب", "Request")}</button></div>`;
  const i = TOW_STEPS.indexOf(t.status), op = t.operator;
  return `<div class="card col gap12 ${t.status === "requested" ? "needs-panel" : ""}">
    <div class="row between"><h2 class="h-head">${L("السطحة", "Tow truck")}</h2><span class="tag ${t.status === "delivered" ? "ok" : "info"}"><span class="dot"></span>${pick(TOW_TEXT[t.status])}</span></div>
    <div class="steps">${TOW_STEPS.slice(1).map((s, k) => `<b class="${k < i ? "on" : ""}"></b>`).join("")}</div>
    ${towLive(t) && t.status !== "requested" ? `<div id="towMap" data-case="${c.id}" style="height:190px;border-radius:16px;overflow:hidden;background:var(--bg2)"></div>` : ""}
    ${t.status === "requested" ? `<p class="small">${L("أول سطحة تقبل الطلب تظهر هنا مع موقعها.", "The first truck to accept shows here with its position.")}</p>` : ""}
    ${op ? `<div class="row gap12">${icon("truck", "i22")}<span class="col grow"><b>${esc(op.name)}</b><span class="cap num">${esc(op.plate || "")}</span></span>
      ${t.eta != null && towLive(t) ? `<span class="col" style="align-items:center"><b class="num" id="towEta" style="font-size:22px">${t.eta}</b><span class="cap">${L("دقيقة", "min")}</span></span>` : ""}
      ${op.phone && towLive(t) ? `<a class="btn sm ghost press" href="tel:${esc(op.phone)}">${L("اتصال", "Call")}</a>` : ""}</div>` : ""}
    <div class="row gap8 small">${icon("pin", "i18")}<span>${L("التسليم", "Drop-off")}: <b>${esc(towDrop(t))}</b></span></div>
    ${["requested", "accepted", "en_route", "at_pickup"].includes(t.status) ? `<button class="btn ghost sm press" data-a="towCancel" data-v="${c.id}">${L("إلغاء الطلب", "Cancel the request")}</button>` : ""}
  </div>`;
}
// Leaflet is loaded only when a truck is on the way (OpenStreetMap tiles).
let leafletP = null;
function loadLeaflet() {
  if (window.L?.map) return Promise.resolve(window.L);
  return leafletP || (leafletP = new Promise((ok, no) => {
    const css = document.createElement("link"); css.rel = "stylesheet"; css.href = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css";
    css.integrity = "sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY="; css.crossOrigin = ""; document.head.append(css);
    const s = document.createElement("script"); s.src = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js";
    s.integrity = "sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo="; s.crossOrigin = ""; s.onload = () => ok(window.L); s.onerror = () => { leafletP = null; no(); };
    document.head.append(s);
  }));
}
const TOWMAP = { map: null, el: null, truck: null };
async function towMapMount() {
  const el = document.getElementById("towMap"); if (!el) { TOWMAP.map = null; TOWMAP.el = null; return; }
  const t = towOf(TM.case(el.dataset.case)); if (!t) return;
  let Lf; try { Lf = await loadLeaflet(); } catch { el.innerHTML = `<p class="small" style="padding:12px">${L("الخريطة غير متاحة الآن.", "The map is not available right now.")}</p>`; return; }
  if (!el.isConnected) return;
  const dot = (bg, size) => Lf.divIcon({ className: "", html: `<div style="width:${size}px;height:${size}px;border-radius:50%;background:${bg};border:3px solid #fff;box-shadow:0 3px 10px rgba(0,0,0,.35)"></div>`, iconSize: [size, size], iconAnchor: [size / 2, size / 2] });
  const m = Lf.map(el, { zoomControl: false, attributionControl: true });
  Lf.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19, attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>' }).addTo(m);
  const pts = [[t.pickup.lat, t.pickup.lng]];
  Lf.marker(pts[0], { icon: dot("#0a7c4a", 18) }).addTo(m);
  if (["loaded", "delivering"].includes(t.status)) { pts.push([t.dropoff.lat, t.dropoff.lng]); Lf.marker(pts[1], { icon: dot("#2b6fd6", 18) }).addTo(m); }
  TOWMAP.truck = t.truck ? Lf.marker([t.truck.lat, t.truck.lng], { icon: dot("#ffb300", 24), zIndexOffset: 1000 }).addTo(m) : null;
  if (t.truck) pts.push([t.truck.lat, t.truck.lng]);
  if (pts.length > 1) m.fitBounds(pts, { padding: [28, 28], maxZoom: 15 }); else m.setView(pts[0], 14);
  TOWMAP.map = m; TOWMAP.el = el; TOWMAP.L = Lf;
}
// A position-only change moves the truck on the open map instead of repainting the screen.
function towNudge(caseId, t) {
  if (!TOWMAP.map || !TOWMAP.el?.isConnected || TOWMAP.el.dataset.case !== caseId || !t?.truck) return false;
  const ll = [t.truck.lat, t.truck.lng];
  if (TOWMAP.truck) TOWMAP.truck.setLatLng(ll); else return false;
  const e = document.getElementById("towEta"); if (e && t.eta != null) e.textContent = t.eta;
  if (!TOWMAP.map.getBounds().pad(-0.1).contains(ll)) TOWMAP.map.panTo(ll);
  return true;
}
function towHere() {
  return new Promise((ok) => {
    if (!navigator.geolocation) return ok(null);
    navigator.geolocation.getCurrentPosition((p) => ok({ lat: p.coords.latitude, lng: p.coords.longitude }), () => ok(null), { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 });
  });
}
const TOWA = {
  towAsk: async (id) => {
    const c = TM.case(id); if (!c) return;
    const q = CLAIMS[id]?.quotes?.at(-1);
    await TM.loadWorkshops();
    const shop = q?.status === "approved" && q.workshop?.id ? TM.WS.byId?.[q.workshop.id] : null;
    TM.sheet(`<h2 class="h-title">${L("طلب سطحة", "Request a tow truck")}</h2>
      <p class="small" style="margin:8px 0 14px">${L("نستخدم موقعك الحالي للاستلام. لا تقف في مسار السيارات وأنت تنتظر.", "We use your current location for pickup. Wait away from moving traffic.")}</p>
      <div class="well row gap12" style="margin-bottom:12px"><div style="width:84px">${TM.carSide(TM.vehicle(c).color, "car-mini")}</div><div class="col"><b>${esc(vehName(TM.vehicle(c)))}</b><span class="cap">${c.ref}</span></div></div>
      <span class="cap">${L("وين تروح السيارة؟", "Where should the car go?")}</span>
      <label class="opt"><input type="radio" name="towTo" value="centre" checked><span class="grow">${L("مركز تمّت للتقييم", "Tammat evaluation centre")}</span></label>
      ${shop ? `<label class="opt"><input type="radio" name="towTo" value="workshop"><span class="grow">${esc(shop.name)} <span class="cap">${L("الورشة المعتمدة في العرض", "Workshop in your approved quote")}</span></span></label>` : ""}
      <div class="col gap8" style="margin-top:16px"><button class="btn press" id="towGo">${icon("truck")}${L("أرسل الطلب", "Send the request")}</button><button class="btn ghost press" data-close>${L("رجوع", "Back")}</button></div>`,
      (el, close) => { el.querySelector("#towGo").onclick = async (e) => {
        const b = e.currentTarget; b.disabled = true; b.textContent = L("نحدد موقعك…", "Finding your location…");
        const here = await towHere();
        // No location permission: the case's accident location, or a demo point in Riyadh.
        const pickup = here || (c.lat != null ? { lat: c.lat, lng: c.lng } : { lat: 24.7136, lng: 46.6753 });
        const to = el.querySelector("input[name=towTo]:checked")?.value;
        const body = { pickup: { ...pickup, address: c.address || pick(c.location) || "" } };
        if (to === "workshop" && shop) body.dropoff = { workshopId: shop.id };
        try { takeClaim(id, await centreCall(id, "tow", body)); close(); TM.vib(20); TM.toast(L("وصل طلبك للسطحات القريبة", "Your request reached nearby tow trucks"), "truck"); renderOv(true); }
        catch (err) { b.disabled = false; b.textContent = L("أرسل الطلب", "Send the request"); TM.toast(err.status === 409 ? L("فيه سطحة في الطريق لك", "A tow truck is already on its way") : L("تعذّر الإرسال. تحقق من الإنترنت", "Couldn't send. Check your connection"), "alert"); }
      }; });
  },
  towCancel: (id) => TM.sheet(`<h2 class="h-title">${L("إلغاء طلب السطحة؟", "Cancel the tow request?")}</h2>
      <div class="col gap8" style="margin-top:16px"><button class="btn danger press" id="tcGo">${L("نعم، ألغِ الطلب", "Yes, cancel it")}</button><button class="btn ghost press" data-close>${L("رجوع", "Back")}</button></div>`,
      (el, close) => { el.querySelector("#tcGo").onclick = async (e) => { e.currentTarget.disabled = true;
        try { takeClaim(id, await centreCall(id, "tow", { cancel: true })); TM.toast(L("ألغيت الطلب", "Request cancelled")); } catch { TM.toast(L("ما قدرنا نلغي الطلب، السيارة محمّلة", "Couldn't cancel: the car is already loaded"), "alert"); }
        close(); renderOv(true); }; }),
};
/* ================= Najm-issued accidents ================= */
// The Najm officer at the scene records the accident and issues it (server: apps/evaluator/najm.js).
// This phone asks, for each car it holds, whether Najm issued anything for that plate (plus the VIN
// tail, when Najm recorded the VIN). A new one is opened at once: the phone's device key is linked to
// the party's case, and from then on the case works like any other: claims desk, tow, evaluation centre.
const DEV_KEY = (() => { let k = localStorage.getItem("tm.dev.key"); if (!/^[a-f0-9]{64}$/.test(k || "")) { k = hex(32); localStorage.setItem("tm.dev.key", k); } return k; })();
const NAJM = (() => { try { return JSON.parse(localStorage.getItem("tm.najm") || "{}"); } catch { return {}; } })(); // accidentId -> local case id
const saveNajm = () => localStorage.setItem("tm.najm", JSON.stringify(NAJM));
const NJ_CAT = { scene: ["المشهد", "Scene"], vehicle: ["المركبة", "Vehicle"], damage: ["الضرر", "Damage"], plate: ["اللوحة", "Plate"], document: ["مستند", "Document"], other: ["صورة", "Photo"] };
const NJ_LETTER = (i) => L(["أ", "ب", "ج", "د", "هـ", "و"][i] || String(i + 1), String.fromCharCode(65 + i));
TM.EVENT_LABEL.najmIssued = ["أصدر نجم تقرير الحادث", "Najm issued the accident report"];
TM.ROLES.najm = ["نجم", "Najm"];
const carsForNajm = () => TM.db.vehicles.map((v) => ({ id: v.id, plate: { letters: v.letters, digits: v.digits }, vin: v.vin || "" }));
async function najmPost(path, body) {
  const r = await fetch(`${CENTRE}/api/najm/${path}`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ deviceKey: DEV_KEY, ...body }) });
  if (!r.ok) throw Object.assign(new Error("http " + r.status), { status: r.status });
  return r.json();
}
// Downloads one Najm photo with this phone's key (the server never serves it without one).
async function najmBlob(c, photoId) {
  const who = centreOf(c.id); if (!who) throw new Error("not linked");
  const r = await fetch(`${CENTRE}/api/cases/${encodeURIComponent(who.id)}/najm/photos/${photoId}`, { headers: { "X-Upload-Token": who.token } });
  if (!r.ok) throw new Error("http " + r.status); return r.blob();
}
// The Najm report becomes a case on this phone, with the same shape as the cases the app already shows.
async function takeNajm(hit, car, res) {
  const rep = res.report, me1 = rep.parties.find((p) => p.you), other = rep.parties.find((p) => !p.you);
  const id = "case-nj" + hex(4), at = rep.issuedAt || TM.nowISO();
  localStorage.setItem("tm.centre." + id, JSON.stringify({ id: res.caseId, token: DEV_KEY }));
  const caseObj = {
    id, ref: res.reference, driverId: me().id, vehicleId: car.id, state: "submitted", createdAt: at, updatedAt: at, priority: "normal", source: "najm", najm: rep,
    title: { ar: `حادث — ${rep.where?.address || "موقع غير محدد"}`, en: `Accident — ${rep.where?.address || "unspecified location"}` }, location: { ar: rep.where?.address || "", en: rep.where?.address || "" },
    details: { when: rep.when, road: rep.roadType, lat: rep.where?.lat ?? null, lng: rep.where?.lng ?? null, statement: rep.narrative, najm: rep.najmRef, passengers: 1,
      other: other ? { involved: true, letters: other.plate.letters, digits: other.plate.digits, make: other.vehicle.make, model: other.vehicle.model, color: other.vehicle.color, insurer: other.insurer, name: other.driverName, nidMasked: other.nationalId, hitAndRun: false } : { involved: false } },
  };
  const ev = rep.photos.map((p) => ({ id: `evd-${id}-${p.id}`, caseId: id, kind: "photo", najmPhoto: p.id, label: [`${NJ_CAT[p.cat]?.[0] || "صورة"}${p.label ? " · " + p.label : ""}`, `${NJ_CAT[p.cat]?.[1] || "Photo"}${p.label ? " · " + p.label : ""}`],
    sha: p.sha256, tsha: p.sha256, bytes: 0, at: p.at || at, truth: "official", damage: me1 && p.party === me1.idx, thumb: null }));
  ev.push({ id: `evd-${id}-report`, caseId: id, kind: "document", label: ["تقرير نجم للحادث", "Najm accident report"], sha: await TM.sha256(JSON.stringify(rep)), tsha: "", bytes: 0, at, truth: "official" });
  caseObj.manifestRoot = await TM.manifestRoot(id, ev);
  TM.db.cases.push(caseObj); TM.db.evidence.push(...ev);
  TM.db.events.push({ id: TM.uid("ev"), caseId: id, ev: "najmIssued", role: "najm", at, truth: "official", actor: rep.officer?.name || null, note: rep.najmRef });
  NAJM[hit.accidentId] = id; saveNajm();
  const title = ["وصلك تقرير نجم عن حادثك", "Najm's report on your accident is here"];
  const body = [`${rep.najmRef} · ${rep.where?.address || ""} · نسبتك ${me1?.liabilityPct ?? "—"}%`, `${rep.najmRef} · ${rep.where?.address || ""} · your share ${me1?.liabilityPct ?? "—"}%`];
  TM.notify(id, title, body); TM.save();
  TM.toast(pick(title), "bell"); TM.vib(40);
  try { if ("Notification" in window && Notification.permission === "granted") new Notification(pick(title), { body: pick(body), tag: hit.accidentId }); } catch {}
  // Thumbnails after the case is in place, so a slow network never holds up the notification.
  for (const e of ev.filter((x) => x.najmPhoto)) { try { e.thumb = await TM.thumb(await najmBlob(caseObj, e.najmPhoto), 360); TM.save(); } catch {} }
  return caseObj;
}
let najmPolling = false;
async function pollNajm() {
  if (najmPolling || document.hidden) return; najmPolling = true;
  let fresh = false;
  try {
    const cars = carsForNajm(); if (!cars.length) return;
    const { accidents } = await najmPost("inbox", { vehicles: cars.map(({ plate, vin }) => ({ plate, vin })) });
    for (const hit of accidents) {
      if (NAJM[hit.accidentId] && TM.case(NAJM[hit.accidentId])) continue;
      const car = cars.find((c) => TM.plateLatin(c.plate.letters, c.plate.digits) === TM.plateLatin(hit.plate.letters, hit.plate.digits)) || cars[0];
      try { await takeNajm(hit, car, await najmPost("open", { accidentId: hit.accidentId, plate: car.plate, vin: car.vin })); fresh = true; } catch {}
    }
  } catch {} finally { najmPolling = false; }
  if (fresh && !document.querySelector(".sheet-bg") && !["camera", "report"].includes(V.ov?.name)) { if (V.ov) renderOv(true); else render(true); pollClaims(); }
}
// Home: a Najm report this phone hasn't opened yet.
function najmFresh() {
  const c = myCases().find((x) => x.source === "najm" && TM.db.notifications.some((n) => n.caseId === x.id && n.unread)); if (!c) return "";
  const me1 = c.najm?.parties?.find((p) => p.you);
  return `<button class="card tap span row gap16 needs" data-a="openNajm" data-v="${c.id}" style="text-align:start"><span class="nicon">${icon("flag", "i22")}</span>
    <span class="col grow gap4"><span class="cap" style="color:var(--danger)">${L("جديد من نجم", "New from Najm")} · <span class="mono">${esc(c.najm?.najmRef || "")}</span></span><b class="h-head">${L("وصلك تقرير الحادث كاملاً", "Your full accident report is here")}</b>
    <span class="small">${esc(pick(c.location))} · ${L("نسبة مسؤوليتك", "Your liability")} <b class="num">${me1?.liabilityPct ?? "—"}%</b></span></span>${icon(TM.fwd(), "i20")}</button>`;
}
// Case: the Najm report as Najm issued it. Tammat shows the liability decision; it never computes it.
function najmPanel(c) {
  const r = c.najm; if (!r) return "";
  const photos = TM.caseEvidence(c.id).filter((e) => e.najmPhoto);
  const inj = { none: ["لا يوجد", "None"], minor: ["بسيطة", "Minor"], serious: ["بليغة", "Serious"] };
  const party = (p) => `<div class="well col gap8" style="${p.you ? "border:1.5px solid var(--ink)" : ""}">
      <div class="row between"><b>${L("الطرف", "Party")} ${NJ_LETTER(p.idx)}${p.you ? ` · ${L("أنت", "You")}` : ""}</b><span class="num" style="font-size:20px;font-weight:600">${p.liabilityPct ?? "—"}%</span></div>
      <div class="bar"><i style="width:${p.liabilityPct || 0}%"></i></div>
      <div class="row gap8 wrap-row">${TM.plateBadge(p.plate.letters, p.plate.digits)}<span class="small">${esc([p.vehicle.make, p.vehicle.model, p.vehicle.year].filter(Boolean).join(" "))} · ${esc(TM.colorName(p.vehicle.color))}</span></div>
      <span class="cap">${esc(p.driverName)} · ${esc(TM.insurerName(p.insurer) || p.insurer || "—")}${p.you && p.policyNo ? ` · <span class="mono">${esc(p.policyNo)}</span>` : ""}${!p.you && p.nationalId ? ` · <span class="mono" dir="ltr">${esc(p.nationalId)}</span>` : ""}</span>
      ${p.damage ? `<span class="small">${L("الضرر", "Damage")}: ${esc(p.damage)}</span>` : ""}<span class="cap">${L("الإصابات", "Injuries")}: ${pick(inj[p.injuries] || inj.none)}</span></div>`;
  return `<div class="card col gap16">
    <div class="row between"><div class="col"><span class="cap">${L("تقرير نجم", "Najm report")} · <span class="mono">${esc(r.najmRef)}</span></span><h2 class="h-head">${L("سجّل ضابط نجم الحادث", "A Najm officer recorded the accident")}</h2></div>${TM.truthTag("official")}</div>
    <div class="col gap4"><span class="small">${esc(r.officer?.name || "")}${r.officer?.badge ? ` · <span class="mono">${esc(r.officer.badge)}</span>` : ""} · ${TM.dt(r.issuedAt)}</span><span class="small">${icon("pin", "i16")} ${esc(r.where?.address || "")}${r.where?.city ? "، " + esc(r.where.city) : ""}</span></div>
    ${r.narrative ? `<div class="bub" style="max-width:100%"><b class="cap">${L("وصف الضابط", "Officer's description")}</b><br>${esc(r.narrative)}</div>` : ""}
    <div class="col gap8"><b>${L("قرار المسؤولية من نجم", "Najm's liability decision")}</b>${r.parties.map(party).join("")}</div>
    ${photos.length ? `<div class="col gap8"><b>${L(`صور الحادث (${photos.length})`, `Accident photos (${photos.length})`)}</b><div class="thumbs">${photos.map((e) => `<div class="th" data-a="najmPhoto" data-v="${e.id}">${e.thumb ? `<img src="${e.thumb}" alt="">` : `<div style="width:70%">${TM.carSide(TM.vehicle(c).color)}</div>`}${e.damage ? '<span class="dmg"></span>' : ""}<span class="lbl">${esc(pick(e.label))}</span></div>`).join("")}</div></div>` : ""}
    <p class="cap">${L("نجم يصدر قرار المسؤولية. تمّت تعرضه كما صدر ولا تحسبه. للاعتراض تواصل مع نجم.", "Najm issues the liability decision. Tammat shows it as issued and never computes it. To object, contact Najm.")}</p>
  </div>`;
}
const NAJMA = {
  howItWorks: () => TM.sheet(`<h2 class="h-title" style="margin-bottom:12px">${L("كيف يعمل تمّت بعد الحادث", "How Tammat works after an accident")}</h2><div class="col gap12">
    ${[["phone", ["اتصل بنجم", "Call Najm"], ["يحضر ضابط نجم للموقع ويسجّل الحادث والصور ونسب المسؤولية.", "A Najm officer comes to the scene and records the accident, photos and liability."]],
       ["bell", ["يوصلك إشعار", "You get a notification"], ["يربط تمّت التقرير بسيارتك حسب اللوحة، ويوصلك إشعار فوراً.", "Tammat links the report to your car by its plate and notifies you at once."]],
       ["shield", ["تابع مطالبتك", "Follow your claim"], ["تشوف التفاصيل والصور، وتطلب سطحة، وتوافق على عرض شركة التأمين من هنا.", "See the details and photos, ask for a tow, and approve your insurer's quote from here."]]]
      .map(([i, t1, b]) => `<div class="well row gap12" style="align-items:flex-start">${icon(i, "i24")}<div class="col gap4"><b>${pick(t1)}</b><span class="small ink">${pick(b)}</span></div></div>`).join("")}</div>
    <a class="btn press" href="tel:920000560" style="margin-top:16px">${icon("phone")}${L("اتصل بنجم 920000560", "Call Najm 920000560")}</a>
    ${"Notification" in window && Notification.permission === "default" ? `<button class="btn ghost press" data-a="najmNotify" data-close style="margin-top:8px">${icon("bell")}${L("فعّل إشعارات الجوال", "Turn on phone notifications")}</button>` : ""}`),
  najmNotify: () => { try { Notification.requestPermission(); } catch {} },
  openNajm: (id) => { const n = TM.db.notifications.find((x) => x.caseId === id && x.unread); if (n) { n.unread = false; TM.save(); } V.caseTab = "timeline"; openOv("case", { id }); },
  najmPhoto: async (evId) => {
    const e = TM.db.evidence.find((x) => x.id === evId), c = e && TM.case(e.caseId); if (!c) return;
    TM.sheet(`<h2 class="h-title" style="margin-bottom:10px">${esc(pick(e.label))}</h2><div id="njImg" style="min-height:200px;display:grid;place-items:center">${e.thumb ? `<img src="${e.thumb}" style="width:100%;border-radius:12px;filter:blur(2px)">` : '<span class="spin"></span>'}</div>
      <div class="row between" style="margin-top:10px"><span class="cap">${L("مصدرها نجم", "Source: Najm")}</span><span class="mono cap" dir="ltr">${esc(TM.fp(e.sha))}</span></div>`);
    try { const url = URL.createObjectURL(await najmBlob(c, e.najmPhoto)); const box = document.getElementById("njImg"); if (box) box.innerHTML = `<img src="${url}" alt="" style="width:100%;border-radius:12px">`; } catch {}
  },
};
Object.assign(A, WSA, QA, TOWA, NAJMA);
document.addEventListener("click", (e) => {
  const el = e.target.closest("[data-a]"); if (!el || el.disabled) return;
  const f = A[el.dataset.a]; if (!f) return; if (el.tagName === "A" && !el.getAttribute("href")) e.preventDefault(); f(el.dataset.v, el, e);
});
document.addEventListener("input", (e) => {
  const el = e.target; const p = el.dataset?.f; if (!p || !D) return;
  let v = el.value; if (el.inputMode === "numeric" && p !== "when") { v = TM.westernDigits(v); el.value = v; }
  setPath(D.det, p, v); saveDraft();
  if (p === "od.mobile") { const bad = !TM.validMobile(v); el.classList.toggle("err", bad); const h = $("#hMobile"); if (h) { h.className = "hint" + (bad ? " err" : ""); h.innerHTML = bad ? L("أدخل رقمًا سعوديًا يبدأ بـ 05 أو ‎+966 5", "Enter a Saudi number starting with 05 or +966 5") : v ? `<span dir="ltr" class="num">${TM.normalizeMobile(v)}</span>` : ""; } }
  if (p === "od.nid") { const bad = !TM.validId(v); el.classList.toggle("err", bad); }
});
document.addEventListener("change", (e) => { const el = e.target; if (el.tagName === "SELECT" && el.dataset.f && D) { setPath(D.det, el.dataset.f, el.value); saveDraft(); } });
document.addEventListener("focusout", (e) => { const el = e.target; if (el.dataset?.mask && el.value) el.value = TM.maskId(el.value); }, true);
document.addEventListener("focusin", (e) => { const el = e.target; if (el.dataset?.mask && D) el.value = D.det.od.nid; }, true);
document.addEventListener("submit", (e) => {
  const f = e.target.closest("[data-form=msg]"); if (!f) return; e.preventDefault(); const inp = $("#msgIn"); const body = inp.value.trim(); if (!body) return;
  TM.db.messages.push({ id: TM.uid("m"), caseId: f.dataset.v, from: "driver", body, at: TM.nowISO() }); inp.value = ""; TM.save();
});
/* plate letter pickers inside the details step */
document.addEventListener("click", (e) => {
  if (!D || V.ov?.name !== "report" || D.step !== "details") return;
  const b = e.target.closest("[data-letter],[data-plate-del]"); if (!b || b.closest(".sheet")) return;
  const o = D.det.other; if (b.dataset.letter != null) { if ([...o.letters].length < 3) o.letters += b.dataset.letter; } else o.letters = [...o.letters].slice(0, -1).join("");
  saveDraft(); renderOv(true);
});
document.addEventListener("input", (e) => { if (e.target.id === "oDigits" && D) { e.target.value = TM.westernDigits(e.target.value).slice(0, 4); D.det.other.digits = e.target.value; const l = $("#oLatin"); if (l) l.textContent = TM.plateLatin(D.det.other.letters, D.det.other.digits) || "—"; saveDraft(); } });

/* live updates from the administration portal (other tab) and from local saves */
TM.on((src) => {
  if (V.ov?.name === "camera") return;
  if (src === "remote") { const before = V._lastStates || {}; myCases().forEach((c) => { if (before[c.id] && before[c.id] !== c.state) TM.toast(`${c.ref} · ${TM.stateLabel(c.state)}`, "bell"); }); }
  V._lastStates = Object.fromEntries(myCases().map((c) => [c.id, c.state]));
  render(true);
});

/* ================= boot ================= */
const hide = TM.splash(SELF_REPORT ? TM.L("بلاغ الحادث في دقائق", "Accident reports in minutes") : TM.L("تقرير حادثك يوصلك جاهز من نجم", "Your accident report arrives ready from Najm"));
TM.pwa();
TM.loadWorkshops().then(() => { if (!V.ov) render(true); });
TM.ready.then(() => { V._lastStates = Object.fromEntries(myCases().map((c) => [c.id, c.state])); render(); setTimeout(() => hide?.(), 1300); });
setInterval(() => { if (!V.ov && !document.hidden) render(true); }, 60000);
TM.ready.then(pollClaims);
// Najm reports: on start, every 10 s, and whenever the app comes back to the front.
TM.ready.then(pollNajm); setInterval(pollNajm, 10000); document.addEventListener("visibilitychange", pollNajm);
// Every 5 s, or every 2 s while a tow truck is on the way, so the truck moves smoothly.
let lastPoll = 0; setInterval(() => { const live = myCases().some((c) => towLive(towOf(c)) && towOf(c).status !== "requested"); if (live || Date.now() - lastPoll > 4900) { lastPoll = Date.now(); pollClaims(); } }, 2000); document.addEventListener("visibilitychange", pollClaims); // keep relative times fresh
})();
