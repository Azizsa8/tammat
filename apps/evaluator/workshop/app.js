// Tammat · workshop portal. The certified workshop the insurer sent the car to lists the damaged
// parts, asks parts suppliers for prices, picks one per part, adds its labour and paint, and sends
// the quote to the insurer for approval. Server: repair.js (/api/repairs).
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  let lang = localStorage.getItem("tm.ws.lang") || "ar";

  const T = {
    ar: {
      brand: "بوابة الورشة", tag: "تسعير الإصلاح وطلب أسعار القطع", signinTitle: "دخول الورشة", signin: "دخول", signout: "خروج", codePh: "رمز دخول الورشة",
      proto: "نموذج أولي من تمّت. لا يرتبط رسمياً بأي شركة تأمين.", wrongCode: "الرمز غير صحيح.", tooMany: "محاولات كثيرة، انتظر 15 دقيقة.",
      cases: "السيارات المحوّلة لورشتك", noCases: "لا توجد سيارات بعد. تصلك هنا حين تحوّل شركة التأمين سيارة لورشتك.",
      emptyT: "اختر سيارة من القائمة", emptyB: "أضف القطع المتضررة، اطلب أسعارها من الموردين، ثم أرسل عرضك لشركة التأمين.",
      assigned: "جديدة", estimating: "قيد التسعير", rfq: "بانتظار الموردين", submitted: "عند شركة التأمين", approved: "معتمدة", declined: "مرفوضة", demo: "تجريبي",
      plate: "اللوحة", vin: "رقم الهيكل", when: "وقت الحادث", where: "المكان", offersN: "عروض",
      s1: "صور الحادث", noPhotos: "لا توجد صور لهذه الحالة.", damage: "ضرر",
      s2: "القطع المتضررة", part: "القطعة", action: "الإجراء", qty: "الكمية", hours: "ساعات العمل", paintQ: "دهان", ownPrice: "سعر القطعة من عندك", remove: "حذف",
      replace: "استبدال", repair: "إصلاح", paint: "دهان فقط", addPart: "+ إضافة قطعة", partPh: "اكتب أو اختر القطعة", laborRate: "أجر الساعة (ر.س)", paintRate: "دهان القطعة (ر.س)",
      ownPriceHint: "سعر القطعة من عندك يُستخدم فقط إذا لم تختر سعر مورد.",
      s3: "أسعار القطع من الموردين", noReplace: "لا توجد قطع للاستبدال. اختر «استبدال» لقطعة لتطلب سعرها.", askFor: "اطلب أسعار القطع المحددة",
      requested: "طُلب سعرها", notRequested: "لم يُطلب سعرها", waiting: "بانتظار ردود الموردين", noOffers: "لم يصل عرض بعد.", useOwn: "سعري الخاص",
      oem: "وكالة", aftermarket: "تجاري", used: "مستعمل", days: "يوم", deliver: "التوريد", best: "الأرخص",
      rfqSent: "وصل طلب السعر للموردين.", s4: "العرض لشركة التأمين", partsT: "القطع", laborT: "الأجور", paintT: "الدهان", subtotal: "قبل الضريبة", vat: "ضريبة 15%", total: "الإجمالي", sar: "ر.س",
      note: "ملاحظة لشركة التأمين", send: "إرسال العرض لشركة التأمين", resend: "إرسال عرض معدّل", sendQ: "إرسال العرض؟", sendB: "يصل العرض لشركة التأمين لتعتمده أو ترفضه. لا يمكن تعديله حتى يصدر قرارها، وتُغلق طلبات الأسعار المفتوحة.", cancel: "رجوع", confirm: "إرسال",
      sentOk: "وصل العرض لشركة التأمين.", history: "نسخ العرض", v: "نسخة", superseded: "استُبدل",
      bSubmitted: "العرض عند شركة التأمين", bSubmittedB: "ستصلك موافقتها أو رفضها هنا مباشرة.", bApproved: "اعتمدت شركة التأمين الإصلاح", bApprovedB: "ابدأ الإصلاح بالقيمة المعتمدة.", bDeclined: "رفضت شركة التأمين العرض", bDeclinedB: "عدّل البنود ثم أرسل عرضاً معدّلاً.",
      insurerNote: "ملاحظة شركة التأمين", saved: "محفوظ", saving: "جارٍ الحفظ…", failed: "تعذّر الحفظ. بياناتك ما زالت في الصفحة، حاول مرة أخرى.",
      needPrice: "سعر مفقود", live: "تحديث مباشر",
    },
    en: {
      brand: "Workshop portal", tag: "Price the repair and source the parts", signinTitle: "Workshop sign-in", signin: "Sign in", signout: "Sign out", codePh: "Workshop access code",
      proto: "Tammat prototype. Not affiliated with any insurer.", wrongCode: "Wrong code.", tooMany: "Too many attempts, wait 15 minutes.",
      cases: "Cars sent to your workshop", noCases: "No cars yet. They show up here when an insurer sends a car to your workshop.",
      emptyT: "Pick a car from the list", emptyB: "Add the damaged parts, ask suppliers for prices, then send your quote to the insurer.",
      assigned: "New", estimating: "Pricing", rfq: "Waiting for suppliers", submitted: "With the insurer", approved: "Approved", declined: "Declined", demo: "Demo",
      plate: "Plate", vin: "VIN", when: "Time of accident", where: "Location", offersN: "offers",
      s1: "Accident photos", noPhotos: "No photos for this case.", damage: "Damage",
      s2: "Damaged parts", part: "Part", action: "Action", qty: "Qty", hours: "Labour hours", paintQ: "Paint", ownPrice: "Your parts price", remove: "Remove",
      replace: "Replace", repair: "Repair", paint: "Paint only", addPart: "+ Add part", partPh: "Type or pick a part", laborRate: "Hourly rate (SAR)", paintRate: "Paint per part (SAR)",
      ownPriceHint: "Your own parts price is used only when you don't pick a supplier price.",
      s3: "Parts prices from suppliers", noReplace: "No parts to replace. Set a part to Replace to ask for its price.", askFor: "Ask for prices on the selected parts",
      requested: "Price asked", notRequested: "Not asked yet", waiting: "Waiting for suppliers", noOffers: "No offer yet.", useOwn: "My own price",
      oem: "Dealer (OEM)", aftermarket: "Aftermarket", used: "Used", days: "days", deliver: "Delivery", best: "Lowest",
      rfqSent: "The price request reached the suppliers.", s4: "Quote to the insurer", partsT: "Parts", laborT: "Labour", paintT: "Paint", subtotal: "Before VAT", vat: "VAT 15%", total: "Total", sar: "SAR",
      note: "Note to the insurer", send: "Send quote to the insurer", resend: "Send revised quote", sendQ: "Send the quote?", sendB: "The insurer gets it to approve or decline. You can't change it until they decide, and open price requests close.", cancel: "Back", confirm: "Send",
      sentOk: "The quote reached the insurer.", history: "Quote versions", v: "Version", superseded: "Replaced",
      bSubmitted: "The quote is with the insurer", bSubmittedB: "Their approval or decline shows up here as soon as they decide.", bApproved: "The insurer approved the repair", bApprovedB: "Start the repair at the approved amount.", bDeclined: "The insurer declined the quote", bDeclinedB: "Change the lines, then send a revised quote.",
      insurerNote: "Insurer's note", saved: "Saved", saving: "Saving…", failed: "Couldn't save. Your entries are still on the page; try again.",
      needPrice: "Price missing", live: "Live",
    },
  };
  const t = (k) => T[lang][k] ?? T.en[k] ?? k;
  const PARTS = [
    ["الصدام الأمامي", "Front bumper"], ["الصدام الخلفي", "Rear bumper"], ["الكبوت", "Hood"], ["الشنطة", "Trunk lid"], ["السقف", "Roof"],
    ["الشمعة الأمامية اليسار", "Left headlight"], ["الشمعة الأمامية اليمين", "Right headlight"], ["الشمعة الخلفية اليسار", "Left taillight"], ["الشمعة الخلفية اليمين", "Right taillight"],
    ["الرفرف الأمامي اليسار", "Front-left fender"], ["الرفرف الأمامي اليمين", "Front-right fender"], ["الرفرف الخلفي اليسار", "Rear-left quarter panel"], ["الرفرف الخلفي اليمين", "Rear-right quarter panel"],
    ["الباب الأمامي اليسار", "Front-left door"], ["الباب الأمامي اليمين", "Front-right door"], ["الباب الخلفي اليسار", "Rear-left door"], ["الباب الخلفي اليمين", "Rear-right door"],
    ["المرآة اليسار", "Left mirror"], ["المرآة اليمين", "Right mirror"], ["الزجاج الأمامي", "Windshield"], ["الزجاج الخلفي", "Rear glass"],
    ["الرديتر", "Radiator"], ["شبك الواجهة", "Front grille"], ["الوسائد الهوائية", "Airbags"], ["نظام التعليق", "Suspension"], ["الجنط والكفر", "Wheel and tyre"],
  ];
  const VAT = 0.15;
  const round2 = (n) => Math.round(n * 100) / 100;
  const money = (n) => (Number(n) || 0).toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const fmt = (iso) => { try { return iso ? new Date(iso).toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { dateStyle: "medium", timeStyle: "short" }) : "—"; } catch { return "—"; } };
  const carName = (v) => [v?.make, v?.model, v?.year].filter(Boolean).join(" ") || "—";

  let list = [], cur = null, saveTimer = null, saving = Promise.resolve(), saveOk = true, orgName = "";

  async function api(path, opts = {}) {
    const r = await fetch(path, { credentials: "same-origin", ...opts, headers: { ...(opts.body ? { "Content-Type": "application/json" } : {}), ...(opts.headers || {}) } });
    if (r.status === 401) { showLogin(); throw new Error("signed out"); }
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw Object.assign(new Error(j.error || "http " + r.status), { status: r.status });
    return j;
  }
  let toastT;
  function toast(msg) { const el = $("#toast"); el.textContent = msg; el.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => (el.hidden = true), 4500); }

  /* ---------- language ---------- */
  function applyLang() {
    document.documentElement.lang = lang; document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => (el.textContent = t(el.dataset.t)));
    $("#langBtn").textContent = lang === "ar" ? "EN" : "عربي";
    $("#langBtn").setAttribute("aria-label", lang === "ar" ? "English" : "العربية");
    $("#who").textContent = orgName;
    document.title = `${lang === "ar" ? "تمّت" : "Tammat"} · ${t("brand")}`;
  }
  $("#langBtn").onclick = () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.ws.lang", lang); applyLang(); renderList(); render(); };

  /* ---------- sign in ---------- */
  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; setTimeout(() => $("#code").focus(), 0); }
  $("#loginForm").onsubmit = async (e) => {
    e.preventDefault(); $("#loginErr").hidden = true;
    const r = await fetch("/api/session", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ role: "workshop", code: $("#code").value.trim() }) });
    if (!r.ok) { $("#loginErr").textContent = t(r.status === 429 ? "tooMany" : "wrongCode"); $("#loginErr").hidden = false; return; }
    $("#code").value = ""; boot();
  };
  $("#outBtn").onclick = async () => { await fetch("/api/session?role=workshop", { method: "DELETE" }); location.reload(); };

  /* ---------- list ---------- */
  async function loadList() { list = await api("/api/repairs"); renderList(); }
  function renderList() {
    $("#list").innerHTML = list.length ? list.map((c) => `<li class="${cur?.id === c.id ? "on" : ""}" data-id="${esc(c.id)}" tabindex="0" role="button">
      <div class="r1"><span class="num">${esc(c.reference || c.id.slice(0, 8))}</span><span class="tag ${c.status}">${t(c.status)}</span></div>
      <div class="r2">${esc(carName(c.vehicle))}${c.vehicle.plate ? ` · <span class="num">${esc(c.vehicle.plate)}</span>` : ""}</div>
      <div class="r2">${fmt(c.assignedAt)}${c.offers ? ` · <span class="num">${c.offers}</span> ${t("offersN")}` : ""}${c.demo ? ` · ${t("demo")}` : ""}</div></li>`).join("")
      : `<li class="muted" style="cursor:default">${t("noCases")}</li>`;
  }
  $("#list").onclick = (e) => { const li = e.target.closest("li[data-id]"); if (li) open(li.dataset.id); };
  $("#list").onkeydown = (e) => { if (e.key === "Enter") { const li = e.target.closest("li[data-id]"); if (li) open(li.dataset.id); } };
  async function open(id) { await flush(); cur = await api(`/api/repairs/${id}`); renderList(); render(); $(".main").scrollTop = 0; }

  /* ---------- computing ---------- */
  const r = () => cur.repair;
  const locked = () => ["submitted", "approved"].includes(cur.status);
  const offersFor = (lineId) => r().rfqs.flatMap((x) => x.offers.flatMap((o) => o.lines.filter((l) => l.lineId === lineId && l.price > 0).map((l) => ({ ...l, offerId: o.id, supplierName: o.supplierName }))));
  const chosenFor = (lineId) => { const ch = r().choices[lineId]; return ch ? offersFor(lineId).find((o) => o.offerId === ch.offerId) || null : null; };
  function totals() {
    let parts = 0, labor = 0, paint = 0; const missing = [];
    for (const l of r().lines) {
      const unit = l.action === "replace" ? (chosenFor(l.id)?.price ?? l.price) : 0;
      if (l.action === "replace" && !(unit > 0)) missing.push(l.part);
      parts += unit * l.qty; labor += l.hours * r().laborRate; paint += l.paint ? r().paintRate : 0;
    }
    parts = round2(parts); labor = round2(labor); paint = round2(paint);
    const subtotal = round2(parts + labor + paint), vat = round2(subtotal * VAT);
    return { parts, labor, paint, subtotal, vat, total: round2(subtotal + vat), missing };
  }

  /* ---------- render ---------- */
  function render() {
    if (!cur) {
      $("#main").innerHTML = `<div class="empty"><span class="seal"><svg viewBox="0 0 24 24"><path d="M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.6 2.6-2.4-.6-.6-2.4 2.6-2.6Z"/></svg></span><h1>${t("emptyT")}</h1><p style="max-width:460px">${t("emptyB")}</p></div>`;
      return;
    }
    const v = cur.vehicle;
    $("#main").innerHTML = `<div class="wrap">
      <div class="head"><div><h1>${esc(carName(v))}</h1>
        <p class="muted"><span class="num">${esc(cur.reference || "")}</span>${v.plate ? ` · ${t("plate")}: <span class="num">${esc(v.plate)}</span>` : ""}${v.vin ? ` · ${t("vin")}: <span class="num">${esc(v.vin)}</span>` : ""}</p>
        <p class="muted">${t("when")}: ${fmt(cur.accident.when)}${cur.accident.address ? ` · ${esc(cur.accident.address)}` : ""}</p></div>
        <div class="actions"><span class="tag ${cur.status}">${t(cur.status)}</span><span class="saving" id="saveState" aria-live="polite"></span></div></div>
      <div id="banner"></div>
      <section class="card"><h2><span><span class="n">1</span>${t("s1")}</span></h2>${photosHtml()}</section>
      <section class="card"><h2><span><span class="n">2</span>${t("s2")}</span></h2><div id="lines"></div></section>
      <section class="card"><h2><span><span class="n">3</span>${t("s3")}</span></h2><div id="sourcing"></div></section>
      <section class="card"><h2><span><span class="n">4</span>${t("s4")}</span></h2><div id="quote"></div></section>
    </div>`;
    renderBanner(); renderLines(); renderSourcing(); renderQuote();
  }
  function photosHtml() {
    if (!cur.shots.length) return `<p class="muted">${t("noPhotos")}</p>`;
    return `<div class="photos">${cur.shots.map((s) => `<button class="ph" data-ph="${esc(s.id)}" aria-label="${esc(s.id)}"><img loading="lazy" alt="" src="/api/repairs/${esc(cur.id)}/photos/${esc(s.id)}" />${s.damage ? `<span class="dmg">${t("damage")}</span>` : ""}</button>`).join("")}</div>`;
  }
  function renderBanner() {
    const q = r().quotes.at(-1), st = cur.status, el = $("#banner");
    if (!["submitted", "approved", "declined"].includes(st)) { el.innerHTML = ""; return; }
    const key = { submitted: "bSubmitted", approved: "bApproved", declined: "bDeclined" }[st];
    el.innerHTML = `<div class="banner ${st}" role="status"><b>${t(key)}${st === "approved" ? ` · <span class="num">${money(q.totals.total)}</span> ${t("sar")}` : ""}</b><span>${t(key + "B")}</span>
      ${q.insurerNote ? `<span><b>${t("insurerNote")}:</b> ${esc(q.insurerNote)}</span>` : ""}</div>`;
  }
  function renderLines() {
    const dis = locked() ? "disabled" : "";
    const rows = r().lines.map((l, i) => `<tr data-i="${i}">
      <td><input class="in" list="partsList" data-f="part" value="${esc(l.part)}" placeholder="${t("partPh")}" aria-label="${t("part")}" ${dis} /></td>
      <td><select class="in" data-f="action" aria-label="${t("action")}" ${dis}>${["replace", "repair", "paint"].map((a) => `<option value="${a}" ${l.action === a ? "selected" : ""}>${t(a)}</option>`).join("")}</select></td>
      <td><input class="in num num-in" type="number" min="1" max="20" data-f="qty" value="${l.qty}" aria-label="${t("qty")}" ${dis} /></td>
      <td><input class="in num num-in" type="number" min="0" step="0.5" data-f="hours" value="${l.hours}" aria-label="${t("hours")}" ${dis} /></td>
      <td style="text-align:center"><input type="checkbox" data-f="paint" ${l.paint ? "checked" : ""} aria-label="${t("paintQ")}" ${dis} /></td>
      <td>${l.action === "replace" ? `<input class="in num num-in" type="number" min="0" data-f="price" value="${l.price || ""}" aria-label="${t("ownPrice")}" ${dis} />` : "—"}</td>
      <td>${locked() ? "" : `<button class="btn sm danger" data-del="${i}" aria-label="${t("remove")}">×</button>`}</td></tr>`).join("");
    $("#lines").innerHTML = `<datalist id="partsList">${PARTS.map((p) => `<option value="${esc(p[lang === "ar" ? 0 : 1])}">`).join("")}</datalist>
      <table class="tbl"><thead><tr><th>${t("part")}</th><th>${t("action")}</th><th>${t("qty")}</th><th>${t("hours")}</th><th>${t("paintQ")}</th><th>${t("ownPrice")}</th><th></th></tr></thead><tbody>${rows}</tbody></table>
      ${locked() ? "" : `<button class="btn sm" id="addLine" style="margin-top:10px">${t("addPart")}</button>`}
      <div class="grid" style="margin-top:14px">
        <label class="f"><span>${t("laborRate")}</span><input class="in num" type="number" min="0" id="laborRate" value="${r().laborRate}" ${dis} /></label>
        <label class="f"><span>${t("paintRate")}</span><input class="in num" type="number" min="0" id="paintRate" value="${r().paintRate}" ${dis} /></label>
      </div><p class="muted" style="font-size:12px;margin-top:8px">${t("ownPriceHint")}</p>`;
  }
  function renderSourcing() {
    const reps = r().lines.filter((l) => l.action === "replace" && l.part);
    if (!reps.length) { $("#sourcing").innerHTML = `<p class="muted">${t("noReplace")}</p>`; return; }
    const askedIds = new Set(r().rfqs.flatMap((x) => x.lines.map((l) => l.lineId)));
    const openIds = new Set(r().rfqs.filter((x) => x.status === "open").flatMap((x) => x.lines.map((l) => l.lineId)));
    const blocks = reps.map((l) => {
      const offers = offersFor(l.id), ch = r().choices[l.id];
      const min = offers.length ? Math.min(...offers.map((o) => o.price)) : null;
      return `<div class="line-block"><h3><span>${!locked() && !openIds.has(l.id) ? `<input type="checkbox" data-ask="${esc(l.id)}" ${askedIds.has(l.id) ? "" : "checked"} aria-label="${t("askFor")}" /> ` : ""}${esc(l.part)} <span class="muted num">× ${l.qty}</span></span>
        <span class="tag ${openIds.has(l.id) ? "rfq" : askedIds.has(l.id) ? "estimating" : "assigned"}">${openIds.has(l.id) ? t("waiting") : askedIds.has(l.id) ? t("requested") : t("notRequested")}</span></h3>
        ${offers.length ? offers.map((o) => `<label class="offer ${ch?.offerId === o.offerId ? "on" : ""} ${o.price === min ? "best" : ""}">
            <input type="radio" name="ch-${esc(l.id)}" data-line="${esc(l.id)}" data-offer="${esc(o.offerId)}" ${ch?.offerId === o.offerId ? "checked" : ""} ${locked() ? "disabled" : ""} />
            <span><b>${esc(o.supplierName)}</b>${o.note ? ` <span class="muted">· ${esc(o.note)}</span>` : ""}</span>
            <span class="tag">${t(o.kind)}</span><span class="muted">${t("deliver")}: <span class="num">${o.days}</span> ${t("days")}</span>
            <b class="num price">${money(o.price)}</b></label>`).join("")
          + `<label class="offer ${!ch ? "on" : ""}"><input type="radio" name="ch-${esc(l.id)}" data-line="${esc(l.id)}" data-offer="" ${!ch ? "checked" : ""} ${locked() ? "disabled" : ""} /><span>${t("useOwn")}</span><span></span><span></span><b class="num">${l.price ? money(l.price) : "—"}</b></label>`
          : `<p class="muted">${askedIds.has(l.id) ? t("noOffers") : ""}</p>`}
      </div>`;
    }).join("");
    const askable = reps.some((l) => !openIds.has(l.id));
    $("#sourcing").innerHTML = blocks + (locked() || !askable ? "" : `<button class="btn navy" id="askBtn" style="margin-top:12px">${t("askFor")}</button>`);
  }
  function renderQuote() {
    const tt = totals(), q = r().quotes.at(-1);
    const hist = r().quotes.slice().reverse().map((x) => `<li><div class="row gap8" style="justify-content:space-between;flex-wrap:wrap"><b>${t("v")} <span class="num">${x.version}</span></b>
      <span class="tag ${x.status}">${t(x.status)}</span><span class="num">${money(x.totals.total)} ${t("sar")}</span><span class="muted">${fmt(x.submittedAt)}</span></div>
      ${x.insurerNote ? `<p class="muted" style="margin-top:4px">${t("insurerNote")}: ${esc(x.insurerNote)}</p>` : ""}</li>`).join("");
    $("#quote").innerHTML = `<div class="totals">
        <span>${t("partsT")}</span><b class="num">${money(tt.parts)}</b><span>${t("laborT")}</span><b class="num">${money(tt.labor)}</b>
        <span>${t("paintT")}</span><b class="num">${money(tt.paint)}</b><span>${t("subtotal")}</span><b class="num">${money(tt.subtotal)}</b>
        <span>${t("vat")}</span><b class="num">${money(tt.vat)}</b><span class="big">${t("total")}</span><span class="big num">${money(tt.total)} ${t("sar")}</span></div>
      ${tt.missing.length ? `<p class="err" style="margin-top:10px">${t("needPrice")}: ${esc(tt.missing.join("، "))}</p>` : ""}
      ${locked() ? "" : `<label class="f" style="margin-top:12px"><span>${t("note")}</span><textarea class="in" id="qNote" maxlength="1000"></textarea></label>
        <div class="actions" style="margin-top:12px"><button class="btn gold" id="sendBtn" ${!r().lines.length || tt.missing.length ? "disabled" : ""}>${q ? t("resend") : t("send")}</button></div>`}
      ${hist ? `<h3 class="side-h">${t("history")}</h3><ul class="hist">${hist}</ul>` : ""}`;
  }

  /* ---------- editing ---------- */
  const rid = () => Array.from(crypto.getRandomValues(new Uint8Array(5)), (b) => b.toString(16).padStart(2, "0")).join("");
  function readLine(tr) {
    const l = r().lines[Number(tr.dataset.i)];
    for (const el of $$("[data-f]", tr)) {
      const f = el.dataset.f;
      l[f] = f === "paint" ? el.checked : ["qty", "hours", "price"].includes(f) ? Number(el.value) || 0 : el.value;
    }
    if (l.qty < 1) l.qty = 1;
  }
  $("#main").addEventListener("input", (e) => {
    const tr = e.target.closest("#lines tr[data-i]");
    if (tr) readLine(tr);
    else if (e.target.id === "laborRate") r().laborRate = Number(e.target.value) || 0;
    else if (e.target.id === "paintRate") r().paintRate = Number(e.target.value) || 0;
    else return;
    renderQuote(); scheduleSave();
  });
  $("#main").addEventListener("change", (e) => {
    if (e.target.matches("#lines [data-f=action]")) { readLine(e.target.closest("tr")); renderLines(); renderSourcing(); renderQuote(); scheduleSave(); }
    else if (e.target.matches("#lines input")) { renderSourcing(); }
    if (e.target.matches("input[data-offer]")) choose(e.target.dataset.line, e.target.dataset.offer || null);
  });
  $("#main").addEventListener("click", async (e) => {
    const ph = e.target.closest("[data-ph]");
    if (ph) { const lb = document.createElement("div"); lb.className = "lightbox"; lb.innerHTML = `<img alt="" src="/api/repairs/${esc(cur.id)}/photos/${esc(ph.dataset.ph)}" />`; lb.onclick = () => lb.remove(); document.body.append(lb); return; }
    if (e.target.id === "addLine") { r().lines.push({ id: rid(), part: "", action: "replace", qty: 1, hours: 1, paint: false, price: 0, note: "" }); renderLines(); $$("#lines [data-f=part]").at(-1)?.focus(); return; }
    const del = e.target.closest("[data-del]");
    if (del) { r().lines.splice(Number(del.dataset.del), 1); renderLines(); renderSourcing(); renderQuote(); scheduleSave(); return; }
    if (e.target.id === "askBtn") return ask();
    if (e.target.id === "sendBtn") return confirmSend();
  });

  function scheduleSave() { clearTimeout(saveTimer); $("#saveState").textContent = t("saving"); saveTimer = setTimeout(flush, 700); }
  function flush() {
    if (!saveTimer || !cur) return saving.then(() => saveOk);
    clearTimeout(saveTimer); saveTimer = null;
    const id = cur.id, body = JSON.stringify({ lines: r().lines.filter((l) => l.part.trim()), laborRate: r().laborRate, paintRate: r().paintRate });
    saving = saving.then(async () => {
      try {
        const next = await api(`/api/repairs/${id}`, { method: "PUT", body });
        if (cur?.id === id) { cur.status = next.status; cur.repair.choices = next.repair.choices; cur.repair.rfqs = next.repair.rfqs; const st = $("#saveState"); if (st) st.textContent = t("saved"); }
        const li = list.find((x) => x.id === id); if (li) li.status = next.status;
        saveOk = true;
      } catch (err) { saveOk = false; if (err.message !== "signed out") toast(err.status === 409 ? err.message : t("failed")); const st = $("#saveState"); if (st) st.textContent = ""; }
    });
    return saving.then(() => saveOk);
  }
  async function act(path, body, okMsg) {
    if (!(await flush())) return; // never act on lines the server didn't save
    try { cur = await api(`/api/repairs/${cur.id}/${path}`, { method: "POST", body: JSON.stringify(body) }); render(); if (okMsg) toast(okMsg); loadList(); }
    catch (err) { if (err.message !== "signed out") toast(err.message); }
  }
  function ask() {
    const ids = $$("[data-ask]:checked").map((x) => x.dataset.ask);
    if (!ids.length) return toast(t("noReplace"));
    return act("rfq", { lineIds: ids }, t("rfqSent"));
  }
  const choose = (lineId, offerId) => act("choose", { lineId, offerId });
  function confirmSend() {
    const note = $("#qNote")?.value || "";
    const bg = document.createElement("div"); bg.className = "modal-bg";
    bg.innerHTML = `<div class="modal" role="dialog" aria-modal="true" aria-labelledby="mq"><h2 id="mq">${t("sendQ")}</h2><p class="muted">${t("sendB")}</p>
      <p><b>${t("total")}: <span class="num">${money(totals().total)}</span> ${t("sar")}</b></p>
      <div class="actions"><button class="btn" data-x>${t("cancel")}</button><button class="btn gold" data-ok>${t("confirm")}</button></div></div>`;
    document.body.append(bg);
    bg.querySelector("[data-ok]").focus();
    bg.onclick = async (e) => {
      if (e.target === bg || e.target.matches("[data-x]")) return bg.remove();
      if (e.target.matches("[data-ok]")) { bg.remove(); await act("quote", { note, expectedTotal: totals().total }, t("sentOk")); }
    };
  }

  /* ---------- live ---------- */
  function live() {
    const es = new EventSource("/api/stream?as=workshop");
    es.addEventListener("repair", async (e) => {
      const { id } = JSON.parse(e.data);
      await loadList().catch(() => {});
      if (cur?.id !== id) return;
      if (!list.some((x) => x.id === id)) { cur = null; render(); return; }
      const next = await api(`/api/repairs/${id}`).catch(() => null); if (!next) return;
      const editing = document.activeElement?.closest?.("#lines");
      cur.status = next.status; cur.repair.rfqs = next.repair.rfqs; cur.repair.choices = next.repair.choices; cur.repair.quotes = next.repair.quotes;
      if (!editing && !saveTimer) cur.repair = next.repair;
      if (editing) { renderBanner(); renderSourcing(); renderQuote(); } else render();
    });
  }

  async function boot() {
    const s = await fetch("/api/session").then((x) => x.json()).catch(() => ({}));
    if (!s.workshop) { applyLang(); return showLogin(); }
    orgName = s.workshopName || "";
    $("#login").hidden = true; $("#app").hidden = false; applyLang();
    await loadList(); render(); live();
  }
  applyLang(); boot();
})();
