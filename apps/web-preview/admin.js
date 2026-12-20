/* Tammat — Administration portal (operations, assessors, insurer adjusters, workshops). Plain script, no build step. */
(() => {
"use strict";
const { L, esc, icon, pick } = TM;
const $ = (s, r = document) => r.querySelector(s);
TM.load();

const ROLES = ["operations", "assessor", "adjuster", "workshop"];
const ROLE_IC = { operations: "grid", assessor: "search", adjuster: "receipt", workshop: "wrench" };
const ACTOR = { operations: "op-1", assessor: "as-1", adjuster: "aj-1", workshop: "ws-2" };
const V = { view: "overview", role: TM.ls.get("tm.role", "operations"), sel: null, tab: "overview", filter: "queue", q: "", auditRole: "all", form: null };
const NAV = [["overview", ["نظرة عامة", "Overview"], "chart"], ["cases", ["الحالات", "Cases"], "inbox"], ["team", ["الفريق", "Team"], "users"], ["workshops", ["الورش", "Workshops"], "wrench"], ["audit", ["سجل التدقيق", "Audit log"], "list"], ["settings", ["الإعدادات", "Settings"], "gear"]];
const OPEN = (c) => !["closed", "withdrawn"].includes(c.state);
const QUEUE = {
  operations: (c) => c.state === "submitted" || c.state === "handedOver",
  assessor: (c) => c.state === "assigned",
  adjuster: (c) => c.state === "reviewed",
  workshop: (c) => (c.state === "decided" && c.workshopId) || c.state === "inRepair",
};
const GROUPS = [["queue", ["طابوري", "My queue"], (c) => QUEUE[V.role](c)], ["all", ["الكل", "All"], () => true], ["new", ["جديدة", "New"], (c) => c.state === "submitted"], ["review", ["قيد المراجعة", "In review"], (c) => ["assigned", "infoRequested", "reviewed"].includes(c.state)], ["repair", ["الإصلاح", "Repair"], (c) => ["decided", "inRepair", "awaitingApproval", "handedOver"].includes(c.state)], ["closed", ["مغلقة", "Closed"], (c) => !OPEN(c)]];
const cases = () => [...TM.db.cases].sort((a, b) => (a.priority === "high") - (b.priority === "high") || (a.updatedAt < b.updatedAt ? 1 : -1)).sort((a, b) => (b.priority === "high" && OPEN(b)) - (a.priority === "high" && OPEN(a)));
const mins = (iso) => (Date.now() - new Date(iso).getTime()) / 60000;
const sla = (c) => (c.state === "submitted" && mins(c.updatedAt) > 30 ? ["bad", L("تجاوز 30 دقيقة بلا تعيين", "Unassigned over 30 min")] : c.state === "infoRequested" && mins(c.updatedAt) > 1440 ? ["warn", L("بانتظار السائق أكثر من يوم", "Waiting on driver over a day")] : c.state === "reviewed" && mins(c.updatedAt) > 240 ? ["warn", L("بانتظار القرار أكثر من 4 ساعات", "Awaiting decision over 4 hours")] : null);
const ownerLabel = (c) => { const o = TM.STATES[c.state].owner; return o ? pick(TM.ROLES[o]) : "—"; };
const vtxt = (c) => { const v = TM.vehicle(c); return `${pick(v.make)} ${pick(v.model)}`; };

/* ================= shell ================= */
function render(keep = false) {
  TM.applyLang(); document.title = L("تمت · الإدارة", "Tammat · Administration");
  const sc = $("#content"); const top = keep && sc ? sc.scrollTop : 0;
  const ds = $("#detailScroll"); const dtop = keep && ds ? ds.scrollTop : 0;
  const focus = document.activeElement?.id; const fv = focus ? document.activeElement.value : null;
  const qn = TM.db.cases.filter(QUEUE[V.role]).length;
  const views = { overview, cases: casesView, team, workshops, audit, settings };
  $("#app").innerHTML = `
  <aside class="side"><div class="brand"><b>${L("تمت", "Tammat")}</b><span>${L("الإدارة", "Administration")}</span></div>
    <nav class="col gap4">${NAV.map(([k, l, i]) => `<button class="nav press ${V.view === k ? "on" : ""}" data-a="nav" data-v="${k}">${icon(i)}<span class="grow">${pick(l)}</span>${k === "cases" && qn ? `<em class="num">${qn}</em>` : ""}</button>`).join("")}</nav>
    <div class="grow"></div>
    <a class="nav press" href="index.html">${icon("phone")}<span>${L("تطبيق السائق", "Driver app")}</span></a>
    <div class="me row gap12"><div class="avatar">${esc(TM.initials(pick(TM.person(ACTOR[V.role])?.name || TM.shop(ACTOR[V.role])?.name)))}</div><div class="col"><b class="small ink">${esc(pick(TM.person(ACTOR[V.role])?.name || TM.shop(ACTOR[V.role])?.name))}</b><span class="cap">${pick(TM.ROLES[V.role])}</span></div></div>
  </aside>
  <div class="mainA">
    <header class="hdr"><div class="col"><h1 class="h-title">${pick(NAV.find((n) => n[0] === V.view)[1])}</h1><span class="cap">${L("تعمل بصفة", "Acting as")} ${pick(TM.ROLES[V.role])}</span></div>
      <div class="grow"></div>
      <div class="roles seg" role="group" aria-label="${L("الدور", "Role")}">${ROLES.map((r) => `<button class="press ${V.role === r ? "on" : ""}" data-a="role" data-v="${r}" aria-pressed="${V.role === r}">${icon(ROLE_IC[r], "i16")}<span>${pick(TM.ROLES[r])}</span></button>`).join("")}</div>
    </header>
    <main id="content" class="content">${views[V.view]()}</main>
    <nav class="mtab">${NAV.slice(0, 5).map(([k, l, i]) => `<button class="tab press ${V.view === k ? "on" : ""}" data-a="nav" data-v="${k}">${icon(i, "i22")}<span>${pick(l)}</span></button>`).join("")}</nav>
  </div>`;
  if (keep) { $("#content").scrollTop = top; if ($("#detailScroll")) $("#detailScroll").scrollTop = dtop; }
  if (focus && $("#" + focus)) { const el = $("#" + focus); if (fv != null && "value" in el) el.value = fv; el.focus({ preventScroll: true }); if (el.setSelectionRange && el.type === "text") el.setSelectionRange(fv.length, fv.length); }
  $("#chatEndA")?.scrollIntoView({ block: "end" });
}

/* ================= overview ================= */
function overview() {
  const all = TM.db.cases, open = all.filter(OPEN);
  const k = [[L("حالات مفتوحة", "Open cases"), open.length, "inbox", ""], [L("بانتظار التعيين", "Awaiting assignment"), all.filter((c) => c.state === "submitted").length, "hourglass", "bad"], [L("بانتظار السائق", "Waiting on driver"), all.filter(TM.needsDriver).length, "user", "warn"], [L("قيد الإصلاح", "In repair"), all.filter((c) => c.state === "inRepair").length, "wrench", ""]];
  const stages = ["submitted", "assigned", "infoRequested", "reviewed", "decided", "inRepair", "awaitingApproval", "handedOver", "closed"];
  const maxN = Math.max(1, ...stages.map((s) => all.filter((c) => c.state === s).length));
  const alerts = all.filter(sla);
  const evs = [...TM.db.events].sort((a, b) => (a.at < b.at ? 1 : -1)).slice(0, 8);
  const approved = all.filter((c) => c.decision).map((c) => c.decision.amount);
  const myQ = all.filter(QUEUE[V.role]);
  return `<div class="col gap20 stagger">
    <div class="kpis">${k.map(([l, v, i, t]) => `<div class="card kpi col gap12"><div class="row between"><span class="cap">${l}</span><span class="kic ${t}">${icon(i, "i18")}</span></div><span class="v">${v}</span></div>`).join("")}</div>
    <div class="ov-grid">
      <div class="card col gap16"><div class="row between"><h2 class="h-head">${L("مسار الحالات", "Case pipeline")}</h2><span class="cap">${L("حسب المرحلة", "By stage")}</span></div>
        <div class="col gap10">${stages.map((s) => { const n = all.filter((c) => c.state === s).length; return `<button class="pipe press" data-a="filterState" data-v="${s}"><span class="lbl">${TM.stateLabel(s)}</span><span class="bar grow"><i style="width:${(n / maxN) * 100}%;background:${n ? "var(--ink)" : "transparent"}"></i></span><b class="num">${n}</b></button>`; }).join("")}</div></div>
      <div class="col gap16">
        <div class="card col gap12"><div class="row between"><h2 class="h-head">${L("طابورك الآن", "Your queue now")}</h2><span class="tag ink num">${myQ.length}</span></div>
          ${myQ.length ? myQ.slice(0, 4).map((c) => `<button class="qrow press" data-a="open" data-v="${c.id}"><span class="mono small ink">${c.ref}</span><span class="grow small">${esc(pick(c.title))}</span>${TM.stateTag(c.state)}</button>`).join("") : `<p class="small">${L("لا يوجد ما ينتظرك. ", "Nothing is waiting on you. ")}<button class="link" data-a="nav" data-v="cases">${L("كل الحالات", "All cases")}</button></p>`}</div>
        <div class="card col gap12"><div class="row between"><h2 class="h-head">${L("تنبيهات مستوى الخدمة", "SLA alerts")}</h2>${alerts.length ? `<span class="tag bad num">${alerts.length}</span>` : `<span class="tag ok">${L("لا شيء", "None")}</span>`}</div>
          ${alerts.map((c) => { const s = sla(c); return `<button class="qrow press" data-a="open" data-v="${c.id}"><span class="ic i18 ${s[0] === "bad" ? "bad-c" : "warn-c"}">${icon("alert", "i18", 2)}</span><span class="col grow" style="text-align:start"><span class="mono small ink">${c.ref}</span><span class="cap">${s[1]} · ${TM.ago(c.updatedAt)}</span></span>${icon(TM.fwd(), "i16")}</button>`; }).join("") || `<p class="small">${L("كل الحالات ضمن الوقت المستهدف.", "Every case is within target time.")}</p>`}</div>
      </div>
    </div>
    <div class="ov-grid">
      <div class="card col gap12"><div class="row between"><h2 class="h-head">${L("آخر النشاطات", "Recent activity")}</h2><button class="link small" data-a="nav" data-v="audit">${L("سجل التدقيق", "Audit log")}</button></div>
        <div class="tl">${evs.map((e) => { const c = TM.case(e.caseId); return `<div class="ev"><div class="dot done">${icon("check", "", 2.6)}</div><div class="col gap4" style="padding-top:2px"><div class="row between gap8"><b class="small ink">${pick(TM.EVENT_LABEL[e.ev] || [e.ev, e.ev])}</b><span class="cap">${TM.ago(e.at)}</span></div><span class="cap"><span class="mono">${c?.ref || ""}</span> · ${pick(TM.ROLES[e.role])}</span></div></div>`; }).join("")}</div></div>
      <div class="col gap16">
        <div class="card col gap8"><span class="cap">${L("إجمالي المبالغ المعتمدة", "Total approved amounts")}</span><span class="kpi"><span class="v num">${TM.n(approved.reduce((a, b) => a + b, 0))}</span> <span class="cap">${L("ر.س", "SAR")}</span></span><span class="cap">${L(`${approved.length} مطالبات بقرار رسمي`, `${approved.length} claims with an official decision`)}</span></div>
        <div class="card col gap12"><h2 class="h-head">${L("حمل المقيّمين", "Assessor load")}</h2>${TM.TEAM.filter((p) => p.role === "assessor").map((p) => { const n = TM.db.cases.filter((c) => c.assessorId === p.id && OPEN(c)).length; return `<div class="row gap12"><div class="avatar">${esc(TM.initials(pick(p.name)))}</div><div class="col grow gap4"><div class="row between"><span class="small ink">${esc(pick(p.name))}</span><span class="cap num">${n}/6</span></div><div class="bar"><i style="width:${(n / 6) * 100}%;background:${n > 4 ? "var(--warning)" : "var(--success)"}"></i></div></div></div>`; }).join("")}</div>
      </div>
    </div>
  </div>`;
}

/* ================= cases ================= */
function casesView() {
  const g = GROUPS.find((x) => x[0] === V.filter) || GROUPS[0];
  const q = V.q.trim().toLowerCase();
  const list = cases().filter((c) => (V.filter.startsWith("state:") ? c.state === V.filter.slice(6) : g[2](c))).filter((c) => !q || [c.ref, pick(TM.driverOf(c).name), TM.plateLatin(TM.vehicle(c).letters, TM.vehicle(c).digits), pick(c.title), vtxt(c)].join(" ").toLowerCase().includes(q));
  const sel = V.sel && TM.case(V.sel);
  return `<div class="split ${sel ? "has" : ""}">
    <section class="listpane col gap12">
      <div class="row gap8 wrap-row"><label class="search grow">${icon("search", "i18")}<input id="q" class="input" placeholder="${L("ابحث بالمرجع أو الاسم أو اللوحة", "Search by reference, name or plate")}" value="${esc(V.q)}" data-in="q"></label></div>
      <div class="chips scroll">${GROUPS.map(([k, l, f]) => `<button class="chip press ${V.filter === k ? "on" : ""}" data-a="filter" data-v="${k}">${pick(l)} <span class="n num">${TM.db.cases.filter(f).length}</span></button>`).join("")}${V.filter.startsWith("state:") ? `<button class="chip on press" data-a="filter" data-v="all">${TM.stateLabel(V.filter.slice(6))} ${icon("x", "i16")}</button>` : ""}</div>
      <div class="card flush"><table class="table stack"><thead><tr><th>${L("المرجع", "Reference")}</th><th>${L("السائق", "Driver")}</th><th class="hide-m">${L("المركبة", "Vehicle")}</th><th>${L("الحالة", "State")}</th><th class="hide-m">${L("المسؤول التالي", "Next owner")}</th><th class="hide-m">${L("تحديث", "Updated")}</th></tr></thead>
      <tbody>${list.length ? list.map((c) => { const s = sla(c); return `<tr class="${V.sel === c.id ? "sel" : ""}" data-a="open" data-v="${c.id}" tabindex="0"><td><div class="col gap4"><span class="mono small ink">${c.ref}</span>${c.priority === "high" && OPEN(c) ? `<span class="tag bad" style="height:20px;font-size:11px">${L("أولوية عالية", "High priority")}</span>` : ""}</div></td><td><div class="row gap8"><div class="avatar" style="width:30px;height:30px;font-size:12px">${esc(TM.initials(pick(TM.driverOf(c).name)))}</div><span class="small ink">${esc(pick(TM.driverOf(c).name))}</span></div></td><td class="hide-s hide-m"><span class="small">${esc(vtxt(c))}</span><br><span class="cap num">${TM.plateLatin(TM.vehicle(c).letters, TM.vehicle(c).digits)}</span></td><td>${TM.stateTag(c.state)}${s ? `<div class="cap ${s[0] === "bad" ? "bad-c" : "warn-c"}" style="margin-top:4px">${s[1]}</div>` : ""}</td><td class="hide-s hide-m small">${ownerLabel(c)}</td><td class="hide-s hide-m cap">${TM.ago(c.updatedAt)}</td></tr>`; }).join("") : `<tr><td colspan="6"><div class="empty"><div class="halo-s">${icon("inbox")}</div><p class="small">${L("لا توجد حالات مطابقة.", "No matching cases.")}</p></div></td></tr>`}</tbody></table></div>
    </section>
    ${sel ? `<section class="detailpane" id="detailScroll">${detail(sel)}</section>` : `<section class="detailpane empty-pane"><div class="empty"><div class="halo-s">${icon("eye")}</div><h2 class="h-head">${L("اختر حالة", "Select a case")}</h2><p class="small">${L("تظهر التفاصيل والإجراءات المتاحة لدورك هنا.", "Details and the actions available to your role appear here.")}</p></div></section>`}
  </div>`;
}

/* ---------- case detail ---------- */
const LIFE = ["submitted", "assigned", "reviewed", "decided", "inRepair", "awaitingApproval", "handedOver", "closed"];
function detail(c) {
  const v = TM.vehicle(c), dr = TM.driverOf(c), idx = c.state === "infoRequested" ? 1 : LIFE.indexOf(c.state);
  const tabs = [["overview", ["التفاصيل", "Details"]], ["evidence", ["الأدلة", "Evidence"]], ["timeline", ["السجل", "Timeline"]], ["messages", ["الرسائل", "Messages"]]];
  return `<div class="col gap16 fade-in">
    <div class="row between"><button class="cbtn flat press only-m" data-a="closeSel" aria-label="${L("رجوع", "Back")}">${icon(TM.back())}</button><span class="mono cap">${c.ref}</span><button class="cbtn flat press" data-a="caseMenu" data-v="${c.id}" aria-label="${L("المزيد", "More")}">${icon("dots")}</button></div>
    <div class="card col gap16">
      <div class="row gap16"><div style="width:110px;flex:none">${TM.carSide(v.color, "car-mini")}</div><div class="col grow gap4"><b class="h-head">${esc(pick(c.title))}</b><span class="cap">${esc(pick(c.location))}</span><div class="row gap8 wrap-row">${TM.stateTag(c.state)}${c.priority === "high" && OPEN(c) ? `<span class="tag bad">${L("أولوية عالية", "High priority")}</span>` : ""}</div></div></div>
      <div class="life">${LIFE.map((s, i) => `<div class="lf ${i < idx || c.state === "closed" ? "done" : i === idx ? "cur" : ""}"><span></span><em>${TM.stateLabel(s)}</em></div>`).join("")}</div>
      <div class="grid2 facts"><div><span class="cap">${L("السائق", "Driver")}</span><b class="small ink">${esc(pick(dr.name))}</b><span class="cap num" dir="ltr">${esc(TM.normalizeMobile(dr.phone) || dr.phone)}</span></div>
        <div><span class="cap">${L("المركبة", "Vehicle")}</span><b class="small ink">${esc(vtxt(c))} ${v.year || ""}</b><span class="cap num">${TM.plateLatin(v.letters, v.digits)}</span></div>
        <div><span class="cap">${L("المقيّم", "Assessor")}</span><b class="small ink">${c.assessorId ? esc(pick(TM.person(c.assessorId).name)) : "—"}</b></div>
        <div><span class="cap">${L("الورشة", "Workshop")}</span><b class="small ink">${c.workshopId ? esc(pick(TM.shop(c.workshopId).name)) : "—"}</b></div></div>
    </div>
    ${actionPanel(c)}
    <div class="seg full" role="tablist">${tabs.map(([k, l]) => `<button role="tab" class="${V.tab === k ? "on" : ""}" data-a="tab" data-v="${k}" aria-selected="${V.tab === k}">${pick(l)}</button>`).join("")}</div>
    <div class="fade-in">${({ overview: dOverview, evidence: dEvidence, timeline: dTimeline, messages: dMessages })[V.tab](c)}</div>
  </div>`;
}
const waitCard = (text, sw) => `<div class="card row gap12 waitc">${icon("hourglass", "i24")}<div class="col grow gap4"><b>${text}</b>${sw ? `<span class="cap">${L("الخطوة التالية مسؤولية", "Next step belongs to")} ${pick(TM.ROLES[sw])}</span>` : ""}</div>${sw && sw !== "driver" && sw !== V.role ? `<button class="btn ghost sm press" data-a="role" data-v="${sw}">${icon("swap", "i16")}${L("بدّل الدور", "Switch role")}</button>` : ""}</div>`;
function actionPanel(c) {
  const r = V.role, s = c.state, f = V.form;
  const head = (t, ic) => `<div class="row gap12"><span class="aic">${icon(ic, "i20")}</span><div class="col grow"><span class="cap">${L("إجراء مطلوب منك", "Action for you")}</span><b class="h-head">${t}</b></div></div>`;
  if (s === "submitted" && r === "operations") {
    const as = TM.TEAM.filter((p) => p.role === "assessor"); const pickd = f?.assessor || as[0].id;
    return `<div class="card col gap16 act">${head(L("عيّن مقيّمًا مرخّصًا", "Assign a licensed assessor"), "users")}
      ${as.map((p) => { const n = TM.db.cases.filter((x) => x.assessorId === p.id && OPEN(x)).length; return `<button class="opt-card press ${pickd === p.id ? "on" : ""}" data-a="form" data-k="assessor" data-v="${p.id}"><span class="radio"></span><div class="avatar">${esc(TM.initials(pick(p.name)))}</div><span class="col grow"><b class="small ink">${esc(pick(p.name))}</b><span class="cap">${pick(p.region)} · <span class="mono">${p.lic}</span></span></span><span class="cap num">${L("الحمل", "Load")} ${n}/6</span></button>`; }).join("")}
      <button class="btn press" data-a="doAssign" data-v="${c.id}">${icon("check")}${L("تعيين المقيّم", "Assign assessor")}</button></div>`;
  }
  if (s === "assigned" && r === "assessor") {
    if (f?.mode === "request") return requestForm(c, "requestInfo");
    const parts = [["الصدام الأمامي", "Front bumper"], ["الشبك الأمامي", "Front grille"], ["المصباح الأمامي", "Headlight"], ["الرفرف الأمامي", "Front fender"], ["الباب الأمامي", "Front door"], ["المرآة الجانبية", "Side mirror"], ["الصدام الخلفي", "Rear bumper"], ["الإضاءة الخلفية", "Tail light"], ["غطاء المحرك", "Bonnet"], ["حساس الرادار", "Radar sensor"]];
    const sel = f?.parts || []; const amt = f?.amount ?? "";
    return `<div class="card col gap16 act">${head(L("قيّم الأضرار ووقّع الملف", "Assess damage and sign the dossier"), "search")}
      <div class="field"><span class="flabel">${L("القطع المتضررة", "Damaged parts")}</span><div class="chips">${parts.map((p, i) => `<button class="chip press ${sel.includes(i) ? "on" : ""}" data-a="togglePart" data-v="${i}">${pick(p)}</button>`).join("")}</div></div>
      <div class="field"><label for="amt">${L("تقدير تكلفة الإصلاح (ر.س)", "Repair cost estimate (SAR)")}</label><input id="amt" class="input num" inputmode="numeric" dir="ltr" value="${esc(amt)}" data-in="amount" placeholder="8500"></div>
      <div class="field"><label for="anote">${L("ملاحظة المقيّم", "Assessor note")}</label><textarea id="anote" class="textarea" data-in="note" style="min-height:84px" placeholder="${L("وصف محايد للضرر، بدون إسناد مسؤولية.", "Neutral damage description, no liability.")}">${esc(f?.note || "")}</textarea></div>
      <button class="btn press" data-a="doSign" data-v="${c.id}" ${sel.length && +TM.westernDigits(amt) > 0 ? "" : "disabled"}>${icon("edit")}${L("توقيع ملف التقييم", "Sign assessment dossier")}</button>
      <button class="txt press" data-a="form" data-k="mode" data-v="request" style="width:100%">${icon("camera", "i16")} ${L("أحتاج صورًا إضافية من السائق", "I need more photos from the driver")}</button></div>`;
  }
  if (s === "reviewed" && r === "adjuster") {
    if (f?.mode === "request") return requestForm(c, "decide");
    const d = c.dossier || {}; const amt = f?.amount ?? d.amount ?? ""; const repair = f?.repair ?? true;
    return `<div class="card col gap16 act">${head(L("أصدر قرار المطالبة", "Issue the claim decision"), "receipt")}
      <div class="well col gap8"><div class="row between"><span class="cap">${L("تقدير المقيّم", "Assessor estimate")}</span>${TM.truthTag("reviewed")}</div><b class="num" style="font-size:22px">${d.amount ? TM.sar(d.amount) : "—"}</b><div class="chips">${(d.parts || []).map((p) => `<span class="tag">${esc(pick(p))}</span>`).join("")}</div>${d.note ? `<p class="small">${esc(pick(d.note))}</p>` : ""}</div>
      <div class="seg full"><button class="${repair ? "on" : ""}" data-a="form" data-k="repair" data-v="1">${L("إصلاح المركبة", "Repair vehicle")}</button><button class="${!repair ? "on" : ""}" data-a="form" data-k="repair" data-v="0">${L("خسارة كلية", "Total loss")}</button></div>
      <div class="field"><label for="amt2">${L("المبلغ المعتمد (ر.س)", "Approved amount (SAR)")}</label><input id="amt2" class="input num" inputmode="numeric" dir="ltr" value="${esc(amt)}" data-in="amount"></div>
      <p class="cap">${L("نجم يصدر قرار المسؤولية. هذا القرار يخص التغطية والمبلغ فقط.", "Najm issues the liability decision. This decision covers coverage and amount only.")}</p>
      <button class="btn press" data-a="doDecide" data-v="${c.id}" ${+TM.westernDigits(amt) > 0 ? "" : "disabled"}>${icon("check")}${L("اعتماد القرار", "Approve decision")}</button>
      <button class="txt press" data-a="form" data-k="mode" data-v="request" style="width:100%">${L("إعادته لطلب معلومات من السائق", "Return it to request information from the driver")}</button></div>`;
  }
  if (s === "decided") {
    if (!c.workshopId) return waitCard(L("بانتظار اختيار السائق للورشة", "Waiting for the driver to choose a workshop"), "driver");
    if (r === "workshop") return `<div class="card col gap16 act">${head(L("استلم السيارة وابدأ الإصلاح", "Receive the car and start repair"), "wrench")}<div class="well row between"><span class="small">${L("المبلغ المعتمد", "Approved amount")}</span><b class="num">${TM.sar(c.decision.amount)}</b></div><button class="btn press" data-a="doStart" data-v="${c.id}">${icon("wrench")}${L("استلام السيارة", "Receive the car")}</button></div>`;
    return waitCard(L("بانتظار استلام الورشة للسيارة", "Waiting for the workshop to receive the car"), "workshop");
  }
  if (s === "inRepair") {
    const st = c.repairStage || 0;
    const stages = `<div class="rst">${TM.REPAIR_STAGES.map(([ar, en, ic], i) => `<div class="${i < st ? "done" : i === st ? "cur" : ""}"><span>${i < st ? icon("check", "i16", 2.6) : icon(ic, "i16")}</span><em>${L(ar, en)}</em></div>`).join("")}</div>`;
    if (r !== "workshop") return `<div class="card col gap12">${stages}</div>` + waitCard(L("الورشة تنفّذ الإصلاح", "The workshop is carrying out the repair"), "workshop");
    const last = st >= 5;
    return `<div class="card col gap16 act">${head(L("تحديث مرحلة الإصلاح", "Update the repair stage"), "wrench")}${stages}
      <button class="btn press" data-a="${last ? "doFinish" : "doStage"}" data-v="${c.id}">${last ? `${icon("check")}${L("إنهاء الإصلاح وطلب موافقة السائق", "Finish repair and ask the driver to approve")}` : `${icon("arrowF")}${L("الانتقال إلى", "Move to")} ${L(TM.REPAIR_STAGES[st + 1][0], TM.REPAIR_STAGES[st + 1][1])}`}</button></div>`;
  }
  if (s === "awaitingApproval") return waitCard(L("بانتظار موافقة السائق على الإصلاح", "Waiting for the driver to approve the repair"), "driver");
  if (s === "handedOver" && r === "operations") return `<div class="card col gap16 act">${head(L("أغلق الحالة المكتملة", "Close the completed case"), "flag")}<p class="small">${L("سلّمت السيارة ووافق السائق. الإغلاق يحفظ كل السجلات الرسمية.", "The car was handed over and approved. Closing stores every official record.")}</p><button class="btn press" data-a="doClose" data-v="${c.id}">${icon("check")}${L("إغلاق الحالة", "Close case")}</button></div>`;
  if (s === "infoRequested") return waitCard(L("بانتظار الصور الإضافية من السائق", "Waiting for the extra photos from the driver"), "driver");
  if (s === "closed" || s === "withdrawn") return `<div class="card row gap12">${icon("check", "i24")}<b class="grow">${s === "closed" ? L("الحالة مغلقة وكل السجلات محفوظة.", "Case closed with every record stored.") : L("سحب السائق البلاغ.", "The driver withdrew the report.")}</b></div>`;
  const owner = TM.STATES[s].owner;
  return waitCard(pick(TM.nextStepText(c)), owner);
}
function requestForm(c, ev) {
  const f = V.form; const sel = f.shots || []; const opts = [...TM.EXTRA_SHOTS.map((x) => x[0]), ...TM.PLAN];
  return `<div class="card col gap16 act"><div class="row gap12"><span class="aic">${icon("camera", "i20")}</span><div class="col grow"><span class="cap">${L("طلب معلومات", "Request information")}</span><b class="h-head">${L("اختر اللقطات المطلوبة من السائق", "Choose the shots you need from the driver")}</b></div></div>
    <div class="chips">${opts.map((k) => `<button class="chip press ${sel.includes(k) ? "on" : ""}" data-a="toggleShot" data-v="${k}">${esc(TM.shotName(k))}</button>`).join("")}</div>
    <div class="field"><label for="rnote">${L("رسالة للسائق", "Message to the driver")}</label><textarea id="rnote" class="textarea" data-in="note" style="min-height:84px" placeholder="${L("مثال: صوّر العجلة الأمامية اليسرى عن قرب.", "e.g. Photograph the front-left wheel up close.")}">${esc(f.note || "")}</textarea></div>
    <button class="btn press" data-a="doRequest" data-v="${c.id}" data-ev="${ev}" ${sel.length ? "" : "disabled"}>${icon("send")}${L(`إرسال الطلب (${sel.length})`, `Send request (${sel.length})`)}</button>
    <button class="txt press" data-a="form" data-k="mode" data-v="" style="width:100%">${L("إلغاء", "Cancel")}</button></div>`;
}
function dOverview(c) {
  const d = c.details || {}, o = d.other || {};
  const row = (l, v, t = "reported") => `<div class="li"><span class="cap" style="width:36%;flex:none">${l}</span><span class="grow small ink">${v || "—"}</span>${v ? TM.truthTag(t) : ""}</div>`;
  const road = TM.ROADS.find((r) => r[0] === d.road);
  const tri = d.triage ? Object.entries(d.triage).map(([k, a]) => `${({ injury: L("إصابات", "Injuries"), fire: L("دخان/نار", "Smoke/fire"), inTraffic: L("في طريق السير", "In traffic"), carsMovable: L("السيارات تتحرك", "Cars movable") })[k]}: ${({ yes: L("نعم", "Yes"), no: L("لا", "No"), unsure: L("غير متأكد", "Unsure") })[a]}`).join(" · ") : "";
  return `<div class="col gap16"><div class="card flush list">
    ${row(L("وقت الحادث", "When"), TM.dt(d.when || c.createdAt))}${row(L("الموقع", "Location"), esc(pick(c.location)))}${row(L("نوع الطريق", "Road type"), road ? L(road[1], road[2]) : "")}
    ${row(L("السلامة", "Safety triage"), tri)}
    ${row(L("المركبة الأخرى", "Other vehicle"), o.involved === false ? L("لا توجد", "None") : o.involved ? `${o.hitAndRun ? L("غادر المكان", "Left the scene") + " · " : ""}${TM.plateLatin(o.letters, o.digits)} ${esc(o.make || "")} ${esc(o.model || "")}` : "")}
    ${o.name ? row(L("السائق الآخر", "Other driver"), [esc(o.name), o.mobile && TM.normalizeMobile(o.mobile), o.nidMasked, TM.insurerName(o.insurer || "")].filter(Boolean).join(" · "), o.verified ? "verified" : "reported") : ""}
    ${row(L("الأشخاص", "People"), d.passengers ? L(`${d.passengers} في سيارة المُبلِّغ${d.witnesses?.length ? ` · ${d.witnesses.length} شهود` : ""}`, `${d.passengers} in reporter's car${d.witnesses?.length ? ` · ${d.witnesses.length} witnesses` : ""}`) : "")}
    ${row(L("تقرير نجم", "Najm report"), esc(d.najm || ""), "official")}
  </div>
  ${d.statement ? `<div class="card col gap8"><div class="row between"><b>${L("إفادة السائق", "Driver statement")}</b>${TM.truthTag("reported")}</div><p class="small ink">${esc(pick(d.statement))}</p></div>` : ""}
  ${d.sketch ? `<div class="card col gap8"><b>${L("الرسم التوضيحي", "Sketch")}</b><div class="sketch" style="pointer-events:none">${["own", "oth"].map((k) => `<div class="scar" style="left:${d.sketch[k].x * 100}%;top:${d.sketch[k].y * 100}%;--r:${d.sketch[k].r}deg"><span class="tagx">${k === "own" ? L("المُبلِّغ", "Reporter") : L("الأخرى", "Other")}</span>${TM.carTop(k === "own" ? TM.vehicle(c).color : o.color || "white")}</div>`).join("")}${d.sketch.impact ? `<span class="impact" style="left:${d.sketch.impact.x * 100}%;top:${d.sketch.impact.y * 100}%">${icon("bolt", "", 2.4)}</span>` : ""}</div></div>` : ""}
  ${c.dossier ? `<div class="card col gap8"><div class="row between"><b>${L("ملف التقييم", "Assessment dossier")}</b>${TM.truthTag("reviewed")}</div><b class="num">${TM.sar(c.dossier.amount)}</b><div class="chips">${c.dossier.parts.map((p) => `<span class="tag">${esc(pick(p))}</span>`).join("")}</div></div>` : ""}
  ${c.decision ? `<div class="card col gap8"><div class="row between"><b>${L("قرار التأمين", "Insurance decision")}</b>${TM.truthTag("official")}</div><span class="small">${c.decision.repair ? L("إصلاح المركبة", "Repair vehicle") : L("خسارة كلية", "Total loss")} · <b class="num ink">${TM.sar(c.decision.amount)}</b></span></div>` : ""}
  </div>`;
}
function dEvidence(c) {
  const ev = TM.caseEvidence(c.id); const ph = ev.filter((e) => e.kind === "photo"), ot = ev.filter((e) => e.kind !== "photo");
  return `<div class="col gap16"><div class="card col gap12"><div class="row between"><b>${L("جذر بيان الأدلة", "Evidence manifest root")}</b>${TM.truthTag("verified")}</div><span class="mono small ink" dir="ltr" style="word-break:break-all">${c.manifestRoot || "…"}</span>
    <div class="row between wrap-row gap8"><span class="cap">${L(`${ev.length} عناصر`, `${ev.length} items`)}</span><button class="btn ghost sm press" data-a="verify" data-v="${c.id}">${icon("shieldCheck", "i18")}${L("تحقق من السلامة", "Verify integrity")}</button></div><div id="verifyOutA"></div></div>
    ${ph.length ? `<div class="thumbs">${ph.map((e) => `<div class="th">${e.thumb ? `<img src="${e.thumb}" alt="${esc(TM.shotName(e.shot))}">` : `<div style="width:70%">${TM.carSide(TM.vehicle(c).color)}</div>`}${e.damage ? '<span class="dmg"></span>' : ""}${e.requested ? `<span class="ok-mark" title="${L("لقطة مطلوبة", "Requested shot")}">${icon("flag", "", 2.4)}</span>` : ""}<span class="lbl">${esc(TM.shotName(e.shot))}</span></div>`).join("")}</div>` : ""}
    <div class="card flush"><table class="table"><thead><tr><th>${L("العنصر", "Item")}</th><th>SHA-256</th><th class="hide-m">${L("الحجم", "Size")}</th><th>${L("المستوى", "Level")}</th></tr></thead><tbody>${ev.map((e) => `<tr style="cursor:default"><td class="small ink">${esc(e.shot ? TM.shotName(e.shot) : pick(e.label))}</td><td class="mono cap" dir="ltr">${(e.sha || "").slice(0, 12)}…</td><td class="cap num hide-m">${(e.bytes / 1e6).toFixed(1)} MB</td><td>${TM.truthTag(e.truth)}</td></tr>`).join("")}</tbody></table></div>
    ${(c.skipped || []).length ? `<div class="card flush list">${c.skipped.map(([p, r]) => `<div class="li"><span class="grow small">${esc(TM.shotName(p))}</span><span class="tag">${pick(TM.SKIP[r])}</span></div>`).join("")}</div>` : ""}
    ${ot.length ? "" : ""}</div>`;
}
function dTimeline(c) {
  return `<div class="card tl">${TM.caseEvents(c.id).map((e) => `<div class="ev"><div class="dot done">${icon("check", "", 2.6)}</div><div class="col gap4" style="padding-top:3px"><div class="row between gap8"><b class="small ink">${pick(TM.EVENT_LABEL[e.ev] || [e.ev, e.ev])}</b><span class="cap num">${TM.dt(e.at)}</span></div><div class="row gap8 wrap-row"><span class="cap">${pick(TM.ROLES[e.role])}${e.actor && TM.person(e.actor) ? " · " + esc(pick(TM.person(e.actor).name)) : ""}</span>${TM.truthTag(e.truth)}</div>${e.note && !TM.person(e.note) && !TM.shop(e.note) ? `<span class="small">${esc(e.note)}</span>` : ""}</div></div>`).join("")}</div>`;
}
function dMessages(c) {
  const msgs = TM.db.messages.filter((m) => m.caseId === c.id);
  const me = V.role === "assessor" ? "assessor" : "ops";
  return `<div class="card col gap16"><div class="chat">${msgs.length ? msgs.map((m) => `<div class="bub ${m.from !== "driver" ? "me" : ""}">${m.from !== "driver" ? `<b class="cap" style="color:inherit;opacity:.7">${m.from === "assessor" ? L("المقيّم", "Assessor") : L("العمليات", "Operations")}</b><br>` : ""}${esc(m.body)}<span class="meta num">${TM.time(m.at)}</span></div>`).join("") : `<p class="cap" style="text-align:center">${L("لا توجد رسائل.", "No messages.")}</p>`}<span id="chatEndA"></span></div>
    <form class="composer" data-form="msgA" data-v="${c.id}" data-from="${me}"><input id="msgA" class="input" placeholder="${L("رسالة للسائق…", "Message the driver…")}" autocomplete="off"><button class="cbtn press" type="submit" aria-label="${L("إرسال", "Send")}" style="background:var(--ink);color:var(--on-action);border:0">${icon("send", "i18")}</button></form></div>`;
}

/* ================= team / workshops / audit / settings ================= */
function team() {
  return `<div class="cards3 stagger">${TM.TEAM.map((p) => { const open = TM.db.cases.filter((c) => (c.assessorId === p.id || (p.role === "adjuster" && c.state === "reviewed") || (p.role === "operations" && c.state === "submitted")) && OPEN(c)).length; const done = TM.db.events.filter((e) => e.actor === p.id || (e.role === p.role && p.role !== "assessor")).length;
    return `<div class="card col gap16"><div class="row gap12"><div class="avatar lg">${esc(TM.initials(pick(p.name)))}</div><div class="col grow"><b class="h-head">${esc(pick(p.name))}</b><span class="cap">${pick(TM.ROLES[p.role])} · ${pick(p.region)}</span></div>${TM.truthTag("verified")}</div>
      <div class="grid2"><div class="well col"><span class="cap">${L("مفتوحة", "Open")}</span><b class="num" style="font-size:26px;font-weight:400">${open}</b></div><div class="well col"><span class="cap">${L("إجراءات مسجلة", "Logged actions")}</span><b class="num" style="font-size:26px;font-weight:400">${done}</b></div></div>
      <div class="row between"><span class="cap">${L("الترخيص", "Licence")}</span><span class="mono small ink">${p.lic}</span></div>
      ${p.role === "assessor" ? `<div class="col gap6"><div class="row between"><span class="cap">${L("السعة", "Capacity")}</span><span class="cap num">${open}/6</span></div><div class="bar"><i style="width:${(open / 6) * 100}%;background:${open > 4 ? "var(--warning)" : "var(--success)"}"></i></div></div>` : ""}</div>`; }).join("")}</div>`;
}
function workshops() {
  return `<div class="cards3 stagger">${TM.WORKSHOPS.map((w) => { const act = TM.db.cases.filter((c) => c.workshopId === w.id && OPEN(c)); return `<div class="card col gap16"><div class="row gap12"><span class="aic">${icon("wrench", "i20")}</span><div class="col grow"><b class="h-head">${esc(pick(w.name))}</b><span class="cap">${esc(pick(w.area))}</span></div></div>
    <div class="row gap8 wrap-row"><span class="tag ${w.tag === "agency" ? "info" : ""}">${w.tag === "agency" ? L("وكالة", "Agency") : L("مستقل", "Independent")}</span><span class="tag">★ <span class="num">${w.rating}</span></span><span class="tag num">${w.km} ${L("كم", "km")}</span><span class="tag">${L(`~${w.days} أيام`, `~${w.days} days`)}</span></div>
    <div class="col gap8"><span class="cap">${L("إصلاحات نشطة", "Active repairs")} · <b class="num ink">${act.length}</b></span>${act.map((c) => `<button class="qrow press" data-a="open" data-v="${c.id}"><span class="mono small ink">${c.ref}</span><span class="grow"></span>${TM.stateTag(c.state)}</button>`).join("")}</div></div>`; }).join("")}</div>`;
}
function audit() {
  const evs = [...TM.db.events].sort((a, b) => (a.at < b.at ? 1 : -1)).filter((e) => V.auditRole === "all" || e.role === V.auditRole);
  return `<div class="col gap16"><div class="row between wrap-row gap12"><div class="chips scroll">${["all", "driver", "operations", "assessor", "adjuster", "workshop", "system"].map((r) => `<button class="chip press ${V.auditRole === r ? "on" : ""}" data-a="auditRole" data-v="${r}">${r === "all" ? L("الكل", "All") : pick(TM.ROLES[r])}</button>`).join("")}</div><button class="btn ghost sm press" data-a="copyAudit">${icon("copy", "i16")}${L("نسخ السجل JSON", "Copy log as JSON")}</button></div>
    <p class="cap row gap6">${icon("lock", "i16", 2)}${L("سجل للإضافة فقط: لا يُعدّل ولا يُحذف أي حدث.", "Append-only: no event is ever edited or removed.")}</p>
    <div class="card flush scroll-x"><table class="table stack"><thead><tr><th>${L("الوقت", "Time")}</th><th>${L("الحالة", "Case")}</th><th>${L("الحدث", "Event")}</th><th>${L("الدور", "Role")}</th><th>${L("المستوى", "Level")}</th></tr></thead><tbody>${evs.map((e) => `<tr data-a="open" data-v="${e.caseId}"><td class="cap num">${TM.dt(e.at)}</td><td class="mono small ink">${TM.case(e.caseId)?.ref || ""}</td><td class="small ink">${pick(TM.EVENT_LABEL[e.ev] || [e.ev, e.ev])}</td><td class="small hide-s">${pick(TM.ROLES[e.role])}</td><td>${TM.truthTag(e.truth)}</td></tr>`).join("")}</tbody></table></div></div>`;
}
function settings() {
  const seg = (a, opts, cur) => `<div class="seg">${opts.map(([v, l]) => `<button class="press ${cur === v ? "on" : ""}" data-a="${a}" data-v="${v}">${l}</button>`).join("")}</div>`;
  return `<div class="col gap16" style="max-width:720px"><div class="card flush list">
    <div class="li">${icon("globe")}<b class="grow">${L("اللغة", "Language")}</b>${seg("lang", [["ar", "العربية"], ["en", "English"]], TM.lang)}</div>
    <div class="li wrap-row">${icon("moon")}<b class="grow">${L("المظهر", "Appearance")}</b>${seg("theme", [["system", L("تلقائي", "System")], ["light", L("فاتح", "Light")], ["dark", L("داكن", "Dark")]], TM.theme)}</div></div>
    <div class="card flush list"><div class="li">${icon("lock")}<div class="col grow"><b>${L("موقع البيانات", "Data residency")}</b><span class="cap">${L("كل السجلات والأدلة مخزنة داخل المملكة (نظام حماية البيانات الشخصية).", "All records and evidence are stored in Saudi Arabia (PDPL).")}</span></div></div>
    <div class="li">${icon("shield")}<div class="col grow"><b>${L("قرار المسؤولية", "Liability decisions")}</b><span class="cap">${L("نجم يصدر قرار المسؤولية؛ المنصة لا تقرره ولا تحسب النسب.", "Najm issues liability; the platform never decides it or computes percentages.")}</span></div></div>
    <a class="li press" href="index.html" style="text-decoration:none">${icon("phone")}<div class="col grow"><b>${L("فتح تطبيق السائق", "Open the driver app")}</b><span class="cap">${L("افتحه في تبويب آخر لترى التحديثات مباشرة بين الطرفين.", "Open it in another tab to watch updates flow both ways live.")}</span></div>${icon(TM.fwd(), "i18")}</a>
    <button class="li press" data-a="reset">${icon("refresh")}<div class="col grow" style="text-align:start"><b>${L("إعادة بيانات التجربة", "Reset demo data")}</b><span class="cap">${L("يعيد الحالات والسجلات الأولية في التطبيقين", "Restores the initial cases and logs in both apps")}</span></div></button></div></div>`;
}

/* ================= actions ================= */
const act = (id, ev, opts = {}) => { try { TM.act(id, ev, V.role, { actor: ACTOR[V.role], ...opts }); V.form = null; return true; } catch (e) { TM.toast(e.message, "alert"); return false; } };
const A = {
  nav: (v) => { V.view = v; if (v !== "cases") V.sel = null; render(); $("#content").scrollTop = 0; },
  role: (v) => { V.role = v; TM.ls.set("tm.role", v); V.form = null; render(true); TM.toast(L(`تعمل الآن بصفة ${pick(TM.ROLES[v])}`, `Now acting as ${pick(TM.ROLES[v])}`), "swap"); },
  open: (v) => { V.view = "cases"; V.sel = v; V.tab = "overview"; V.form = null; render(true); if (matchMedia("(max-width:1099px)").matches) $("#content").scrollTop = 0; },
  closeSel: () => { V.sel = null; render(true); },
  filter: (v) => { V.filter = v; render(true); }, filterState: (v) => { V.view = "cases"; V.filter = "state:" + v; V.sel = null; render(); },
  tab: (v) => { V.tab = v; render(true); },
  form: (v, el) => { V.form = { ...(V.form || {}), [el.dataset.k]: el.dataset.k === "repair" ? v === "1" : v }; if (el.dataset.k === "mode" && v === "request") V.form.shots = []; render(true); },
  togglePart: (v) => { const p = new Set(V.form?.parts || []); p.has(+v) ? p.delete(+v) : p.add(+v); V.form = { ...(V.form || {}), parts: [...p] }; render(true); },
  toggleShot: (v) => { const s = new Set(V.form?.shots || []); s.has(v) ? s.delete(v) : s.add(v); V.form = { ...V.form, shots: [...s] }; render(true); },
  doAssign: (v) => { const as = V.form?.assessor || TM.TEAM.find((p) => p.role === "assessor").id; if (act(v, "assign", { patch: { assessorId: as }, note: as })) { TM.db.messages.push({ id: TM.uid("m"), caseId: v, from: "assessor", body: L("مرحبًا، استلمت بلاغك وأراجع الصور الآن. سأراسلك هنا إن احتجت شيئًا.", "Hello, I've received your report and I'm reviewing the photos now. I'll message you here if I need anything."), at: TM.nowISO() }); TM.save(); TM.toast(L("عُيّن المقيّم وأُبلغ السائق", "Assessor assigned and the driver notified")); } },
  doSign: (v) => { const parts = [["الصدام الأمامي", "Front bumper"], ["الشبك الأمامي", "Front grille"], ["المصباح الأمامي", "Headlight"], ["الرفرف الأمامي", "Front fender"], ["الباب الأمامي", "Front door"], ["المرآة الجانبية", "Side mirror"], ["الصدام الخلفي", "Rear bumper"], ["الإضاءة الخلفية", "Tail light"], ["غطاء المحرك", "Bonnet"], ["حساس الرادار", "Radar sensor"]];
    const f = V.form; if (act(v, "signDossier", { patch: { dossier: { amount: +TM.westernDigits(f.amount), parts: f.parts.map((i) => parts[i]), note: f.note ? { ar: f.note, en: f.note } : null } } })) TM.toast(L("وُقّع ملف التقييم وأُحيل لشركة التأمين", "Dossier signed and sent to the insurer")); },
  doRequest: (v, el) => { const f = V.form; const ok = el.dataset.ev === "decide" ? act(v, "decide", { approved: false, patch: { infoRequest: { shots: f.shots, note: f.note || "" } } }) : act(v, "requestInfo", { patch: { infoRequest: { shots: f.shots, note: f.note || "" } } }); if (ok) { if (f.note) { TM.db.messages.push({ id: TM.uid("m"), caseId: v, from: "assessor", body: f.note, at: TM.nowISO() }); TM.save(); } TM.toast(L("أُرسل الطلب للسائق", "Request sent to the driver")); } },
  doDecide: (v) => { const c = TM.case(v); const f = V.form || {}; const amount = +TM.westernDigits(f.amount ?? c.dossier?.amount); if (act(v, "decide", { approved: true, patch: { decision: { repair: f.repair ?? true, amount, parts: c.dossier?.parts || [] } } })) TM.toast(L("صدر القرار وأُبلغ السائق", "Decision issued and the driver notified")); },
  doStart: (v) => { if (act(v, "startRepair", { patch: { repairStage: 0 } })) TM.toast(L("استُلمت السيارة", "Car received")); },
  doStage: (v) => { const c = TM.case(v); c.repairStage = (c.repairStage || 0) + 1; c.updatedAt = TM.nowISO(); TM.db.events.push({ id: TM.uid("ev"), caseId: v, ev: "stage", role: "workshop", at: c.updatedAt, truth: "verified", actor: ACTOR.workshop, note: L(TM.REPAIR_STAGES[c.repairStage][0], TM.REPAIR_STAGES[c.repairStage][1]) }); TM.save(); TM.toast(L("حُدّثت المرحلة", "Stage updated")); },
  doFinish: (v) => { if (act(v, "finishRepair", { patch: { repairStage: 6 } })) TM.toast(L("أُرسل طلب الموافقة للسائق", "Approval request sent to the driver")); },
  doClose: (v) => { if (act(v, "close")) TM.toast(L("أُغلقت الحالة", "Case closed")); },
  verify: async (v, el) => {
    el.innerHTML = `<span class="spin"></span>${L("إعادة حساب…", "Recomputing…")}`; const ev = TM.caseEvidence(v); let ok = true;
    for (const e of ev) { const h = await TM.sha256(e.thumb || e.seedStr || ""); ok = ok && h === e.tsha; }
    ok = ok && (await TM.manifestRoot(v, ev)) === TM.case(v).manifestRoot;
    el.innerHTML = `${icon("shieldCheck", "i18")}${L("تحقق مجددًا", "Verify again")}`;
    $("#verifyOutA").innerHTML = `<div class="row gap8 fade-in ${ok ? "ok-c" : "bad-c"}" style="font-weight:600">${icon(ok ? "shieldCheck" : "alert", "i20", 2)}${ok ? L(`تم التحقق: ${ev.length} بصمات مطابقة.`, `Verified: ${ev.length} hashes match.`) : L("اكتُشف عدم تطابق.", "Mismatch detected.")}</div>`;
  },
  caseMenu: (v) => { const c = TM.case(v); TM.sheet(`<h2 class="h-head" style="text-align:center">${c.ref}</h2><button class="opt press" data-close data-a="prio" data-v="${v}">${icon("flag")}${c.priority === "high" ? L("إلغاء الأولوية العالية", "Remove high priority") : L("وضع أولوية عالية", "Mark high priority")}</button><button class="opt press" data-close data-a="copyRef" data-v="${c.ref}">${icon("copy")}${L("نسخ المرجع", "Copy reference")}</button>`); },
  prio: (v) => { const c = TM.case(v); c.priority = c.priority === "high" ? "normal" : "high"; TM.db.events.push({ id: TM.uid("ev"), caseId: v, ev: "priority", role: V.role, at: TM.nowISO(), truth: "verified", actor: ACTOR[V.role], note: c.priority }); TM.save(); },
  copyRef: async (v) => { try { await navigator.clipboard.writeText(v); } catch (e) {} TM.toast(L("نُسخ", "Copied"), "copy"); },
  auditRole: (v) => { V.auditRole = v; render(true); },
  copyAudit: async () => { try { await navigator.clipboard.writeText(JSON.stringify(TM.db.events, null, 2)); TM.toast(L("نُسخ السجل", "Log copied"), "copy"); } catch (e) { TM.toast(L("تعذر النسخ", "Couldn't copy"), "alert"); } },
  lang: (v) => { TM.setLang(v); render(true); }, theme: (v) => { TM.setTheme(v); render(true); },
  reset: () => TM.sheet(`<h2 class="h-head" style="text-align:center">${L("إعادة بيانات التجربة؟", "Reset demo data?")}</h2><p class="small" style="text-align:center;margin:8px 0 16px">${L("تعود الحالات الأولية في التطبيقين.", "The initial cases return in both apps.")}</p><button class="btn danger press" data-close data-a="doReset">${L("إعادة البيانات", "Reset data")}</button>`),
  doReset: async () => { await TM.reset(); V.sel = null; render(); TM.toast(L("أُعيدت البيانات", "Data restored")); },
};
document.addEventListener("click", (e) => { const el = e.target.closest("[data-a]"); if (!el || el.disabled) return; const f = A[el.dataset.a]; if (f) f(el.dataset.v, el, e); });
document.addEventListener("keydown", (e) => { if (e.key === "Enter" && e.target.matches("tr[data-a]")) A.open(e.target.dataset.v); });
document.addEventListener("input", (e) => {
  const k = e.target.dataset?.in; if (!k) return;
  if (k === "q") { V.q = e.target.value; render(true); return; }
  let v = e.target.value; if (k === "amount") { v = TM.westernDigits(v); e.target.value = v; }
  V.form = { ...(V.form || {}), [k]: v };
  const btn = e.target.closest(".act")?.querySelector(".btn[data-a^=do]"); // keep the button state in step without re-rendering the field
  if (btn && k === "amount") btn.disabled = !(+v > 0) || (btn.dataset.a === "doSign" && !(V.form.parts || []).length);
});
document.addEventListener("submit", (e) => {
  const f = e.target.closest("[data-form=msgA]"); if (!f) return; e.preventDefault(); const inp = $("#msgA"); const body = inp.value.trim(); if (!body) return;
  TM.db.messages.push({ id: TM.uid("m"), caseId: f.dataset.v, from: f.dataset.from, body, at: TM.nowISO() }); inp.value = "";
  TM.notify(f.dataset.v, ["رسالة جديدة من المقيّم", "New message from your assessor"], [body.slice(0, 80), body.slice(0, 80)]); TM.save();
});
TM.on((src) => { if (src === "remote") { const n = TM.db.events.length; if (V._n && n > V._n) { const e = TM.db.events.at(-1); TM.toast(`${TM.case(e.caseId)?.ref || ""} · ${pick(TM.EVENT_LABEL[e.ev] || [e.ev, e.ev])}`, "bell"); } } V._n = TM.db.events.length; render(true); });

const hide = TM.splash(L("بوابة الإدارة", "Administration portal"));
TM.pwa();
TM.ready.then(() => { V._n = TM.db.events.length; render(); setTimeout(() => hide?.(), 1100); });
setInterval(() => !document.hidden && !document.activeElement?.matches("input,textarea") && render(true), 60000);
})();
