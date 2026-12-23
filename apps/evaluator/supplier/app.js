// Tammat · parts supplier portal. Workshops ask for parts prices here; the supplier answers each
// part with a price, the part type and the delivery time. A supplier sees the car and the parts,
// never the driver, the plate, the photos or another supplier's prices. Server: repair.js (/api/rfqs).
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  let lang = localStorage.getItem("tm.sup.lang") || "ar";

  const T = {
    ar: {
      brand: "بوابة مورد القطع", tag: "طلبات أسعار القطع من الورش", signinTitle: "دخول المورد", signin: "دخول", signout: "خروج", codePh: "رمز دخول المورد",
      proto: "نموذج أولي من تمّت. لا يرتبط رسمياً بأي شركة تأمين.", wrongCode: "الرمز غير صحيح.", tooMany: "محاولات كثيرة، انتظر 15 دقيقة.",
      requests: "طلبات الأسعار", requestsSub: "كل طلب ترسله ورشة معتمدة يصل هنا مباشرة. سعّر القطع التي تتوفر عندك.", tOpen: "مفتوحة", tMine: "عروضي",
      noOpen: "لا توجد طلبات مفتوحة الآن. يصلك الطلب هنا حين تطلب ورشة سعر قطعة.", noMine: "لم ترسل عرضاً بعد.",
      vin: "رقم الهيكل", from: "من", part: "القطعة", qty: "الكمية", price: "سعر الحبة (ر.س)", kind: "النوع", days: "التوريد (يوم)", pnote: "ملاحظة",
      oem: "وكالة", aftermarket: "تجاري", used: "مستعمل", note: "ملاحظة للورشة", sendOffer: "إرسال العرض", updateOffer: "تحديث العرض",
      open: "مفتوح", closed: "مغلق", won: "اختير عرضك", lost: "لم يُختر", sentAt: "أُرسل", yourOffer: "عرضك", wonLines: "القطع التي اختيرت من عرضك",
      offerOk: "وصل عرضك للورشة.", needPrice: "سعّر قطعة واحدة على الأقل.", others: "عروض أخرى", sar: "ر.س", failed: "تعذّر الإرسال. أسعارك ما زالت في الصفحة، حاول مرة أخرى.",
    },
    en: {
      brand: "Parts supplier portal", tag: "Parts price requests from workshops", signinTitle: "Supplier sign-in", signin: "Sign in", signout: "Sign out", codePh: "Supplier access code",
      proto: "Tammat prototype. Not affiliated with any insurer.", wrongCode: "Wrong code.", tooMany: "Too many attempts, wait 15 minutes.",
      requests: "Price requests", requestsSub: "Every request a certified workshop sends arrives here, live. Price the parts you have.", tOpen: "Open", tMine: "My offers",
      noOpen: "No open requests right now. A request shows up here when a workshop asks for a part price.", noMine: "You haven't sent an offer yet.",
      vin: "VIN", from: "From", part: "Part", qty: "Qty", price: "Unit price (SAR)", kind: "Type", days: "Delivery (days)", pnote: "Note",
      oem: "Dealer (OEM)", aftermarket: "Aftermarket", used: "Used", note: "Note to the workshop", sendOffer: "Send offer", updateOffer: "Update offer",
      open: "Open", closed: "Closed", won: "Your offer was chosen", lost: "Not chosen", sentAt: "Sent", yourOffer: "Your offer", wonLines: "Parts chosen from your offer",
      offerOk: "Your offer reached the workshop.", needPrice: "Price at least one part.", others: "other offers", sar: "SAR", failed: "Couldn't send. Your prices are still on the page; try again.",
    },
  };
  const t = (k) => T[lang][k] ?? T.en[k] ?? k;
  const money = (n) => (Number(n) || 0).toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const fmt = (iso) => { try { return new Date(iso).toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { dateStyle: "medium", timeStyle: "short" }); } catch { return ""; } };
  const COLORS = { white: ["أبيض", "White"], black: ["أسود", "Black"], silver: ["فضي", "Silver"], grey: ["رمادي", "Grey"], navy: ["كحلي", "Navy"], blue: ["أزرق", "Blue"], red: ["أحمر", "Red"], beige: ["بيج", "Beige"], green: ["أخضر", "Green"], brown: ["بني", "Brown"] };
  const colorName = (c) => (COLORS[c] ? COLORS[c][lang === "ar" ? 0 : 1] : c || "");
  const carName = (v) => [v?.make, v?.model, v?.year].filter(Boolean).join(" ") || "—";

  let reqs = [], tab = "open", orgName = "";
  const drafts = new Map(); // unsent prices survive a live refresh

  async function api(path, opts = {}) {
    const r = await fetch(path, { credentials: "same-origin", ...opts, headers: { ...(opts.body ? { "Content-Type": "application/json" } : {}) } });
    if (r.status === 401) { showLogin(); throw new Error("signed out"); }
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw Object.assign(new Error(j.error || "http " + r.status), { status: r.status });
    return j;
  }
  let toastT;
  function toast(msg) { const el = $("#toast"); el.textContent = msg; el.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => (el.hidden = true), 4500); }

  function applyLang() {
    document.documentElement.lang = lang; document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => (el.textContent = t(el.dataset.t)));
    $("#langBtn").textContent = lang === "ar" ? "EN" : "عربي";
    $("#langBtn").setAttribute("aria-label", lang === "ar" ? "English" : "العربية");
    $("#who").textContent = orgName;
    document.title = `${lang === "ar" ? "تمّت" : "Tammat"} · ${t("brand")}`;
  }
  $("#langBtn").onclick = () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.sup.lang", lang); applyLang(); render(); };

  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; setTimeout(() => $("#code").focus(), 0); }
  $("#loginForm").onsubmit = async (e) => {
    e.preventDefault(); $("#loginErr").hidden = true;
    const r = await fetch("/api/session", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ role: "supplier", code: $("#code").value.trim() }) });
    if (!r.ok) { $("#loginErr").textContent = t(r.status === 429 ? "tooMany" : "wrongCode"); $("#loginErr").hidden = false; return; }
    $("#code").value = ""; boot();
  };
  $("#outBtn").onclick = async () => { await fetch("/api/session?role=supplier", { method: "DELETE" }); location.reload(); };

  $$("[data-tab]").forEach((b) => (b.onclick = () => { tab = b.dataset.tab; render(); }));
  async function load() { reqs = await api("/api/rfqs"); render(); }

  function captureDrafts() {
    for (const card of $$(".req[data-id]")) {
      const vals = $$("tr[data-line]", card).map((tr) => ({ lineId: tr.dataset.line, price: $("[data-f=price]", tr)?.value, kind: $("[data-f=kind]", tr)?.value, days: $("[data-f=days]", tr)?.value, note: $("[data-f=note]", tr)?.value }));
      if (vals.length) drafts.set(card.dataset.id, { lines: vals, note: $("[data-f=onote]", card)?.value || "" });
    }
  }
  function render() {
    captureDrafts();
    $$("[data-tab]").forEach((b) => { b.classList.toggle("on", b.dataset.tab === tab); b.setAttribute("aria-selected", b.dataset.tab === tab); });
    const shown = reqs.filter((q) => (tab === "open" ? q.status === "open" : !!q.mine));
    $("#reqs").innerHTML = shown.length ? shown.map(card).join("") : `<div class="card empty"><p>${t(tab === "open" ? "noOpen" : "noMine")}</p></div>`;
  }
  function card(q) {
    const dr = drafts.get(q.id), editable = q.status === "open";
    const val = (lineId, f, d) => { const x = dr?.lines.find((l) => l.lineId === lineId); if (x && x[f] != null && x[f] !== "") return x[f]; const m = q.mine?.lines.find((l) => l.lineId === lineId); return m ? m[f] : d; };
    const rows = q.lines.map((l) => `<tr data-line="${esc(l.lineId)}">
      <td><b>${esc(l.part)}</b>${l.note ? `<div class="muted" style="font-size:12px">${esc(l.note)}</div>` : ""}${q.won.includes(l.lineId) ? ` <span class="tag won">${t("won")}</span>` : ""}</td>
      <td class="num">${l.qty}</td>
      ${editable ? `<td><input class="in num num-in" type="number" min="0" data-f="price" value="${esc(val(l.lineId, "price", ""))}" aria-label="${t("price")}: ${esc(l.part)}" /></td>
      <td><select class="in" data-f="kind" aria-label="${t("kind")}">${["oem", "aftermarket", "used"].map((k) => `<option value="${k}" ${val(l.lineId, "kind", "oem") === k ? "selected" : ""}>${t(k)}</option>`).join("")}</select></td>
      <td><input class="in num num-in" type="number" min="0" max="90" data-f="days" value="${esc(val(l.lineId, "days", "1"))}" aria-label="${t("days")}" /></td>
      <td><input class="in" data-f="note" maxlength="200" value="${esc(val(l.lineId, "note", ""))}" aria-label="${t("pnote")}" /></td>`
      : (() => { const m = q.mine?.lines.find((x) => x.lineId === l.lineId); return m ? `<td class="num">${money(m.price)}</td><td>${t(m.kind)}</td><td class="num">${m.days}</td><td>${esc(m.note || "")}</td>` : `<td>—</td><td></td><td></td><td></td>`; })()}
    </tr>`).join("");
    return `<article class="req" data-id="${esc(q.id)}">
      <div class="req-h"><div><h2>${esc(carName(q.vehicle))}${q.vehicle.color ? ` <span class="muted" style="font-weight:500">· ${esc(colorName(q.vehicle.color))}</span>` : ""}</h2>
        <p class="muted">${q.vehicle.vin ? `${t("vin")}: <span class="num">${esc(q.vehicle.vin)}</span> · ` : ""}${t("from")}: ${esc(q.workshop.name)}${q.workshop.city ? `، ${esc(q.workshop.city)}` : ""} · ${fmt(q.at)}</p></div>
        <div class="row gap8"><span class="tag ${q.outcome}">${t(q.outcome)}</span>${q.offers > (q.mine ? 1 : 0) ? `<span class="muted"><span class="num">${q.offers - (q.mine ? 1 : 0)}</span> ${t("others")}</span>` : ""}</div></div>
      <table class="tbl"><thead><tr><th>${t("part")}</th><th>${t("qty")}</th><th>${t("price")}</th><th>${t("kind")}</th><th>${t("days")}</th><th>${t("pnote")}</th></tr></thead><tbody>${rows}</tbody></table>
      ${editable ? `<label class="f"><span>${t("note")}</span><input class="in" data-f="onote" maxlength="500" value="${esc(dr?.note ?? q.mine?.note ?? "")}" /></label>
        <div class="actions">${q.mine ? `<span class="muted">${t("yourOffer")}: ${fmt(q.mine.at)}</span>` : ""}<button class="btn gold" data-send="${esc(q.id)}">${q.mine ? t("updateOffer") : t("sendOffer")}</button></div>` : ""}
    </article>`;
  }
  $("#reqs").addEventListener("click", async (e) => {
    const b = e.target.closest("[data-send]"); if (!b) return;
    const cardEl = b.closest(".req");
    const lines = $$("tr[data-line]", cardEl).map((tr) => ({ lineId: tr.dataset.line, price: Number($("[data-f=price]", tr).value) || 0, kind: $("[data-f=kind]", tr).value, days: Number($("[data-f=days]", tr).value) || 0, note: $("[data-f=note]", tr).value }));
    if (!lines.some((l) => l.price > 0)) return toast(t("needPrice"));
    b.disabled = true;
    try {
      const next = await api(`/api/rfqs/${b.dataset.send}/offer`, { method: "POST", body: JSON.stringify({ lines, note: $("[data-f=onote]", cardEl).value }) });
      drafts.delete(next.id); reqs = reqs.map((x) => (x.id === next.id ? next : x)); render(); toast(t("offerOk"));
    } catch (err) { b.disabled = false; if (err.message !== "signed out") toast(err.status === 409 || err.status === 400 ? err.message : t("failed")); }
  });

  function live() { const es = new EventSource("/api/stream?as=supplier"); es.addEventListener("rfq", () => load().catch(() => {})); }
  async function boot() {
    const s = await fetch("/api/session").then((x) => x.json()).catch(() => ({}));
    if (!s.supplier) { applyLang(); return showLogin(); }
    orgName = s.supplierName || "";
    $("#login").hidden = true; $("#app").hidden = false; applyLang();
    await load(); live();
  }
  applyLang(); boot();
})();
