// Tammat · Najm officer screen. A demo stand-in for Najm's own system: the officer at the scene
// fills in the accident, adds photos and the liability decision, and issues it. Issuing creates a
// Tammat case for every party; each driver's app finds it by plate number. Server: najm.js.
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  let lang = localStorage.getItem("tm.najm.lang") || "ar";

  const T = {
    ar: {
      brand: "ضابط الحوادث", tag: "تسجيل الحادث في الموقع وإصداره للأطراف", signinTitle: "دخول ضابط الحوادث", signin: "دخول", signout: "خروج",
      proto: "نسخة تجريبية تمثّل نظام نجم داخل منصة تمّت للعرض. لا ترتبط رسمياً بنجم.", namePh: "اسم الضابط", badgePh: "الرقم الوظيفي", codePh: "رمز الدخول",
      wrongCode: "الرمز غير صحيح.", tooMany: "محاولات كثيرة، انتظر 15 دقيقة.", newReport: "+ بلاغ حادث جديد", reports: "البلاغات",
      draft: "مسودة", issued: "صادر", demo: "تجريبي", noReports: "لا توجد بلاغات بعد.",
      emptyT: "سجّل الحادث من الموقع", emptyB: "أدخل بيانات الأطراف واللوحات والصور ونسب المسؤولية، ثم أصدر البلاغ. يصل لكل سائق إشعار في تطبيق تمّت تلقائياً حسب لوحة سيارته.",
      s1: "بيانات الحادث", s2: "الأطراف والمركبات", s3: "الصور والأدلة", s4: "الإصدار",
      najmRef: "رقم بلاغ نجم", when: "وقت الحادث", road: "نوع الطريق", address: "الموقع", city: "المدينة", narrative: "وصف الضابط للحادث", narrativePh: "مثال: المركبة (ب) لم تلتزم بالإشارة الضوئية واصطدمت بالجانب الأيمن للمركبة (أ).",
      officer: "الضابط", badge: "الرقم الوظيفي", myLoc: "موقعي الحالي", mapHint: "اضغط على الخريطة لتحديد موقع الحادث.",
      city_road: "شارع داخل المدينة", highway: "طريق سريع", parking: "موقف", roundabout: "دوّار", intersection: "تقاطع",
      party: "الطرف", addParty: "+ إضافة طرف", remove: "حذف", driverName: "اسم السائق", mobile: "الجوال", nid: "رقم الهوية / الإقامة",
      plate: "اللوحة", plateL: "الحروف", plateD: "الأرقام", make: "الصنع", model: "الطراز", year: "السنة", color: "اللون", vin: "رقم الهيكل (من الاستمارة)",
      insurer: "شركة التأمين", policy: "رقم الوثيقة", liability: "نسبة المسؤولية", injuries: "الإصابات", damage: "وصف الضرر",
      inj_none: "لا يوجد", inj_minor: "بسيطة", inj_serious: "بليغة", sumOk: "مجموع النسب 100%", sumBad: "مجموع النسب {n}% ويجب أن يكون 100%",
      cat: "التصنيف", forParty: "تخص", anyParty: "المشهد / عام", label: "وصف قصير", addPhotos: "إضافة صور", sample: "صور توضيحية للعرض",
      cat_scene: "المشهد", cat_vehicle: "المركبة", cat_damage: "الضرر", cat_plate: "اللوحة", cat_document: "مستند", cat_other: "أخرى",
      ready: "جاهزية الإصدار", issue: "إصدار البلاغ للأطراف", issueQ: "إصدار البلاغ؟", issueB: "بعد الإصدار لا يمكن تعديل البلاغ. سيصل لكل طرف إشعار في تطبيق تمّت حسب لوحة سيارته، وتُفتح له حالة لدى شركة التأمين.", cancel: "رجوع", confirm: "إصدار",
      saved: "محفوظ", saving: "جارٍ الحفظ…", fill: "تعبئة بيانات تجريبية", issuedT: "صدر البلاغ", issuedB: "وصل لكل طرف إشعار في تطبيق تمّت، وفُتحت حالته لدى شركة التأمين ومركز التقييم.",
      caseFor: "حالة تمّت", notified: "يصله إشعار في التطبيق حسب اللوحة", photosN: "صور", partiesN: "أطراف",
      chk_parties: "طرف واحد على الأقل", chk_plates: "لوحة واسم كل طرف", chk_vin: "رقم الهيكل لكل طرف (17 خانة من الاستمارة)", chk_liab: "نسبة مسؤولية لكل طرف ومجموعها 100%", chk_photos: "صورة واحدة على الأقل", chk_loc: "موقع الحادث",
      uploadFail: "تعذّر رفع صورة.", issuedOk: "صدر البلاغ ووصل للأطراف.", liabNote: "نجم يصدر قرار المسؤولية. تمّت تعرضه كما هو ولا تحسبه.",
      colors: { white: "أبيض", black: "أسود", silver: "فضي", grey: "رمادي", navy: "كحلي", blue: "أزرق", red: "أحمر", beige: "بيج", green: "أخضر", brown: "بني" },
    },
    en: {
      brand: "Accident officer", tag: "Record the accident at the scene and issue it to the parties", signinTitle: "Accident officer sign-in", signin: "Sign in", signout: "Sign out",
      proto: "Demo stand-in for Najm's system inside the Tammat platform. Not affiliated with Najm.", namePh: "Officer name", badgePh: "Badge number", codePh: "Access code",
      wrongCode: "Wrong code.", tooMany: "Too many attempts, wait 15 minutes.", newReport: "+ New accident report", reports: "Reports",
      draft: "Draft", issued: "Issued", demo: "Demo", noReports: "No reports yet.",
      emptyT: "Record the accident from the scene", emptyB: "Enter the parties, plates, photos and liability, then issue the report. Each driver gets a Tammat notification, matched by their car's plate.",
      s1: "Accident details", s2: "Parties and vehicles", s3: "Photos and evidence", s4: "Issue",
      najmRef: "Najm report number", when: "Time of accident", road: "Road type", address: "Location", city: "City", narrative: "Officer's description", narrativePh: "e.g. Vehicle (B) ran the red light and hit the right side of vehicle (A).",
      officer: "Officer", badge: "Badge", myLoc: "My location", mapHint: "Tap the map to set where the accident happened.",
      city_road: "City street", highway: "Highway", parking: "Parking", roundabout: "Roundabout", intersection: "Intersection",
      party: "Party", addParty: "+ Add party", remove: "Remove", driverName: "Driver name", mobile: "Mobile", nid: "National ID / Iqama",
      plate: "Plate", plateL: "Letters", plateD: "Digits", make: "Make", model: "Model", year: "Year", color: "Colour", vin: "VIN (from the registration)",
      insurer: "Insurer", policy: "Policy number", liability: "Liability", injuries: "Injuries", damage: "Damage description",
      inj_none: "None", inj_minor: "Minor", inj_serious: "Serious", sumOk: "Liability adds up to 100%", sumBad: "Liability adds up to {n}%, it must be 100%",
      cat: "Category", forParty: "Belongs to", anyParty: "Scene / general", label: "Short label", addPhotos: "Add photos", sample: "Sample images for the demo",
      cat_scene: "Scene", cat_vehicle: "Vehicle", cat_damage: "Damage", cat_plate: "Plate", cat_document: "Document", cat_other: "Other",
      ready: "Ready to issue", issue: "Issue report to the parties", issueQ: "Issue the report?", issueB: "Once issued the report can't be changed. Each party gets a Tammat notification matched by their car's plate, and a case opens with their insurer.", cancel: "Back", confirm: "Issue",
      saved: "Saved", saving: "Saving…", fill: "Fill demo data", issuedT: "Report issued", issuedB: "Every party got a Tammat notification, and their case opened with the insurer and the evaluation centre.",
      caseFor: "Tammat case", notified: "Notified in the app by plate", photosN: "photos", partiesN: "parties",
      chk_parties: "At least one party", chk_plates: "Plate and name for every party", chk_vin: "VIN for every party (17 characters, from the registration)", chk_liab: "Liability for every party, adding up to 100%", chk_photos: "At least one photo", chk_loc: "Accident location",
      uploadFail: "A photo could not be uploaded.", issuedOk: "Report issued to the parties.", liabNote: "Najm issues the liability decision. Tammat shows it as issued and never computes it.",
      colors: { white: "White", black: "Black", silver: "Silver", grey: "Grey", navy: "Navy", blue: "Blue", red: "Red", beige: "Beige", green: "Green", brown: "Brown" },
    },
  };
  const t = (k) => T[lang][k] ?? T.en[k] ?? k;
  const INSURERS = [["tawuniya", "التعاونية", "Tawuniya"], ["bupa", "بوبا العربية", "Bupa Arabia"], ["medgulf", "ميدغلف", "Medgulf"], ["rajhi", "الراجحي تكافل", "Al Rajhi Takaful"], ["walaa", "ولاء", "Walaa"], ["malath", "ملاذ", "Malath"], ["saico", "سايكو", "SAICO"], ["allianz", "أليانز السعودي الفرنسي", "Allianz Saudi Fransi"], ["axa", "أكسا التعاونية", "AXA Cooperative"], ["gig", "مجموعة الخليج للتأمين", "Gulf Insurance Group"], ["arabian_shield", "الدرع العربي", "Arabian Shield"], ["salama", "سلامة", "Salama"], ["buruj", "بروج", "Buruj"], ["amana", "أمانة", "Amana"], ["enaya", "عناية السعودية", "Saudi Enaya"], ["uca", "المتحدة للتأمين التعاوني", "United Cooperative Assurance"]];
  const insName = (id) => { const i = INSURERS.find((x) => x[0] === id); return i ? (lang === "ar" ? i[1] : i[2]) : id || "—"; };
  const ROADS = ["city", "highway", "parking", "roundabout", "intersection"];
  const CATS = ["scene", "vehicle", "damage", "plate", "document", "other"];
  const LETTER = String.fromCharCode(65); // party letters A, B, C… (أ، ب، ج… in Arabic)
  const partyLetter = (i) => (lang === "ar" ? ["أ", "ب", "ج", "د", "هـ", "و"][i] : String.fromCharCode(LETTER.charCodeAt(0) + i));

  let list = [], cur = null, map = null, marker = null, saveTimer = null, brands = [];
  const uploading = new Set();

  async function api(path, opts = {}) {
    const r = await fetch(path, { credentials: "same-origin", ...opts, headers: { ...(opts.body && !(opts.body instanceof Blob) ? { "Content-Type": "application/json" } : {}), ...(opts.headers || {}) } });
    if (r.status === 401) { showLogin(); throw new Error("signed out"); }
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw Object.assign(new Error(j.error || "http " + r.status), { status: r.status });
    return j;
  }
  let toastT;
  function toast(msg) { const el = $("#toast"); el.textContent = msg; el.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => (el.hidden = true), 4200); }

  /* ---------- language ---------- */
  function applyLang() {
    document.documentElement.lang = lang; document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => (el.textContent = t(el.dataset.t)));
    $("#offName").placeholder = t("namePh"); $("#offBadge").placeholder = t("badgePh"); $("#code").placeholder = t("codePh");
    $("#langBtn").textContent = lang === "ar" ? "EN" : "عربي";
    document.title = `${lang === "ar" ? "تمّت" : "Tammat"} · ${t("brand")}`;
    const o = officer(); $("#who").textContent = [o.name, o.badge].filter(Boolean).join(" · ");
  }
  $("#langBtn").onclick = () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.najm.lang", lang); applyLang(); renderList(); render(); };

  /* ---------- sign in ---------- */
  const officer = () => { try { return JSON.parse(localStorage.getItem("tm.najm.officer")) || {}; } catch { return {}; } };
  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; const o = officer(); $("#offName").value = o.name || ""; $("#offBadge").value = o.badge || ""; }
  $("#loginForm").onsubmit = async (e) => {
    e.preventDefault(); $("#loginErr").hidden = true;
    localStorage.setItem("tm.najm.officer", JSON.stringify({ name: $("#offName").value.trim(), badge: $("#offBadge").value.trim() }));
    const r = await fetch("/api/session", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ role: "najm", code: $("#code").value.trim() }) });
    if (!r.ok) { $("#loginErr").textContent = t(r.status === 429 ? "tooMany" : "wrongCode"); $("#loginErr").hidden = false; return; }
    $("#code").value = ""; boot();
  };
  $("#outBtn").onclick = async () => { await fetch("/api/session?role=najm", { method: "DELETE" }); location.reload(); };

  /* ---------- list ---------- */
  async function loadList() { list = await api("/api/accidents"); renderList(); }
  function renderList() {
    $("#list").innerHTML = list.length ? list.map((a) => `<li class="${cur?.id === a.id ? "on" : ""}" data-id="${esc(a.id)}">
      <div class="r1"><span class="num">${esc(a.najmRef)}</span><span class="tag ${a.status}">${t(a.status)}</span></div>
      <div class="r2">${esc(a.parties.map((p) => [p.plate.letters, p.plate.digits].filter(Boolean).join(" ") || "—").join(" · "))}</div>
      <div class="r2">${esc(a.address || "")} · ${fmt(a.when)}</div></li>`).join("") : `<li class="muted" style="cursor:default">${t("noReports")}</li>`;
  }
  $("#list").onclick = (e) => { const li = e.target.closest("li[data-id]"); if (li) open(li.dataset.id); };
  const fmt = (iso) => { try { return new Date(iso).toLocaleString(lang === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { dateStyle: "medium", timeStyle: "short" }); } catch { return ""; } };

  /* ---------- open / new ---------- */
  const blankParty = () => ({ driver: { name: "", mobile: "", nationalId: "" }, plate: { letters: "", digits: "" }, vehicle: { make: "", model: "", year: "", color: "white", vin: "" }, insurer: "", policyNo: "", liabilityPct: null, injuries: "none", damage: "" });
  $("#newBtn").onclick = async () => {
    const o = officer();
    cur = await api("/api/accidents", { method: "POST", body: JSON.stringify({ officer: o, when: new Date().toISOString(), roadType: "city", where: { address: "", city: "الرياض" }, parties: [blankParty(), blankParty()] }) });
    await loadList(); render();
  };
  async function open(id) { cur = await api(`/api/accidents/${id}`); renderList(); render(); $(".main").scrollTop = 0; }

  /* ---------- form ---------- */
  const localInput = (iso) => { const d = new Date(iso || Date.now()); const p = (n) => String(n).padStart(2, "0"); return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`; };
  const field = (k, label, val, attrs = "", cls = "") => `<label class="f ${cls}"><span>${label}</span><input class="in" data-k="${k}" value="${esc(val)}" ${attrs} /></label>`;
  const sel = (k, label, val, opts, cls = "") => `<label class="f ${cls}"><span>${label}</span><select class="in" data-k="${k}">${opts.map(([v, l]) => `<option value="${esc(v)}" ${String(val) === String(v) ? "selected" : ""}>${esc(l)}</option>`).join("")}</select></label>`;

  function render() {
    if (map) { map.remove(); map = null; marker = null; }
    if (!cur) {
      $("#main").innerHTML = `<div class="empty"><span class="seal"><svg viewBox="0 0 24 24"><path d="M12 2 4 5v6c0 5 3.4 9.4 8 11 4.6-1.6 8-6 8-11V5l-8-3Z"/><path d="m9 12 2 2 4-4"/></svg></span><h1>${t("emptyT")}</h1><p style="max-width:460px">${t("emptyB")}</p></div>`;
      return;
    }
    if (cur.status === "issued") return renderIssued();
    const a = cur;
    $("#main").innerHTML = `<div class="wrap">
      <div class="head"><div><h1 class="num">${esc(a.najmRef)}</h1><p class="muted">${t("officer")}: ${esc(a.officer?.name || "—")} · ${esc(a.officer?.badge || "")}</p></div>
        <div class="actions"><span class="saving" id="saveState">${t("saved")}</span><button class="btn sm" id="fillBtn">${t("fill")}</button></div></div>
      <section class="card"><h2><span><span class="n">1</span>${t("s1")}</span></h2>
        <div class="grid">
          ${field("najmRef", t("najmRef"), a.najmRef, 'dir="ltr"')}
          ${field("when", t("when"), localInput(a.when), 'type="datetime-local"')}
          ${sel("roadType", t("road"), a.roadType, ROADS.map((r) => [r, t(r === "city" ? "city_road" : r)]))}
          ${field("where.city", t("city"), a.where?.city || "")}
          ${field("where.address", t("address"), a.where?.address || "", "", "full")}
          <label class="f full"><span>${t("narrative")}</span><textarea class="in" data-k="narrative" placeholder="${esc(t("narrativePh"))}">${esc(a.narrative)}</textarea></label>
        </div>
        <div class="row gap8" style="margin-top:10px;justify-content:space-between;flex-wrap:wrap"><span class="muted" style="font-size:12px">${t("mapHint")}</span><button class="btn sm" id="locBtn">${t("myLoc")}</button></div>
        <div id="map"></div>
      </section>
      <section class="card"><h2><span><span class="n">2</span>${t("s2")}</span><button class="btn sm" id="addParty" ${a.parties.length >= 6 ? "disabled" : ""}>${t("addParty")}</button></h2>
        ${a.parties.map(partyHTML).join("")}
        <p class="sum" id="sum" style="margin-top:10px"></p><p class="muted" style="font-size:12px;margin-top:4px">${t("liabNote")}</p>
      </section>
      <section class="card"><h2><span><span class="n">3</span>${t("s3")}</span><button class="btn sm" id="sampleBtn">${t("sample")}</button></h2>
        <div class="upl">
          ${sel("_cat", t("cat"), $("[data-k=_cat]")?.value || "damage", CATS.map((c) => [c, t("cat_" + c)]))}
          ${sel("_party", t("forParty"), $("[data-k=_party]")?.value ?? "0", [["", t("anyParty")], ...a.parties.map((p, i) => [String(i), `${t("party")} ${partyLetter(i)}`])])}
          <label class="f" style="flex:1"><span>${t("label")}</span><input class="in" id="phLabel" maxlength="80" /></label>
          <label class="btn navy"><input type="file" id="files" accept="image/*" capture="environment" multiple hidden />${t("addPhotos")}</label>
        </div>
        <div class="photos" id="photos">${photosHTML()}</div>
      </section>
      <section class="card"><h2><span><span class="n">4</span>${t("s4")}</span></h2>
        <ul class="checks" id="checks"></ul>
        <div class="actions" style="margin-top:14px"><button class="btn gold" id="issueBtn">${t("issue")}</button></div>
      </section>
    </div>`;
    mountMap(); refreshChecks();
  }
  function partyHTML(p, i) {
    const k = (s) => `parties.${i}.${s}`;
    return `<div class="party">
      <div class="party-h"><b><span class="pill">${partyLetter(i)}</span>${t("party")} ${partyLetter(i)}</b>${cur.parties.length > 1 ? `<button class="btn sm danger" data-rm="${i}">${t("remove")}</button>` : ""}</div>
      <div class="grid">
        ${field(k("driver.name"), t("driverName"), p.driver.name)}
        ${field(k("driver.mobile"), t("mobile"), p.driver.mobile, 'inputmode="tel" dir="ltr"')}
        ${field(k("driver.nationalId"), t("nid"), p.driver.nationalId, 'inputmode="numeric" dir="ltr" maxlength="10"')}
        <label class="f"><span>${t("plate")}</span><span class="plate"><input class="in" data-k="${k("plate.letters")}" value="${esc(p.plate.letters)}" placeholder="أ ب ح" maxlength="8" /><input class="in" data-k="${k("plate.digits")}" value="${esc(p.plate.digits)}" placeholder="1234" inputmode="numeric" dir="ltr" maxlength="4" /></span></label>
        ${field(k("vehicle.make"), t("make"), p.vehicle.make, 'list="makes"')}
        ${field(k("vehicle.model"), t("model"), p.vehicle.model)}
        ${field(k("vehicle.year"), t("year"), p.vehicle.year || "", 'inputmode="numeric" dir="ltr" maxlength="4"')}
        ${sel(k("vehicle.color"), t("color"), p.vehicle.color, Object.entries(t("colors")))}
        ${field(k("vehicle.vin"), t("vin"), p.vehicle.vin, 'dir="ltr" maxlength="17"')}
        ${sel(k("insurer"), t("insurer"), p.insurer, [["", "—"], ...INSURERS.map((x) => [x[0], lang === "ar" ? x[1] : x[2]])])}
        ${field(k("policyNo"), t("policy"), p.policyNo, 'dir="ltr"')}
        ${sel(k("injuries"), t("injuries"), p.injuries, ["none", "minor", "serious"].map((x) => [x, t("inj_" + x)]))}
        <label class="f full"><span>${t("liability")}</span><span class="liab">${[0, 25, 50, 75, 100].map((v) => `<button type="button" class="${p.liabilityPct === v ? "on" : ""}" data-liab="${i}" data-v="${v}"><span class="num">${v}%</span></button>`).join("")}</span></label>
        ${field(k("damage"), t("damage"), p.damage, "", "full")}
      </div>
      <datalist id="makes">${brands.map((b) => `<option value="${esc(b)}">`).join("")}</datalist>
    </div>`;
  }
  function photosHTML() {
    return cur.photos.map((ph) => `<figure class="ph"><img src="/api/accidents/${cur.id}/photos/${ph.id}" alt="" loading="lazy" />
      <figcaption class="cap">${t("cat_" + ph.cat)}${ph.party != null ? ` · ${partyLetter(ph.party)}` : ""}${ph.label ? " · " + esc(ph.label) : ""}</figcaption>
      ${cur.status === "draft" ? `<button class="x" data-delph="${ph.id}" aria-label="${t("remove")}">×</button>` : ""}</figure>`).join("")
      + [...uploading].map(() => `<figure class="ph up"></figure>`).join("");
  }

  // Path helpers: "parties.0.driver.name" into the accident object.
  function setPath(o, path, v) { const ks = path.split("."); let x = o; for (const k of ks.slice(0, -1)) x = x[k] ??= {}; x[ks.at(-1)] = v; }
  $("#main").addEventListener("input", (e) => {
    const k = e.target.dataset.k; if (!k || k.startsWith("_") || !cur || cur.status !== "draft") return;
    let v = e.target.value;
    if (k === "when") { const d = new Date(v); if (isNaN(d)) return; v = d.toISOString(); }
    setPath(cur, k, v); scheduleSave(); refreshChecks();
  });
  $("#main").addEventListener("click", async (e) => {
    const lb = e.target.closest("[data-liab]");
    if (lb) { cur.parties[+lb.dataset.liab].liabilityPct = +lb.dataset.v; $$(`[data-liab="${lb.dataset.liab}"]`).forEach((b) => b.classList.toggle("on", b === lb)); scheduleSave(); refreshChecks(); return; }
    const rm = e.target.closest("[data-rm]");
    if (rm) { cur.parties.splice(+rm.dataset.rm, 1); await saveNow(); render(); return; }
    if (e.target.id === "addParty") { cur.parties.push(blankParty()); await saveNow(); render(); return; }
    const del = e.target.closest("[data-delph]");
    if (del) { cur = await api(`/api/accidents/${cur.id}/photos/${del.dataset.delph}`, { method: "DELETE" }); $("#photos").innerHTML = photosHTML(); refreshChecks(); return; }
    if (e.target.id === "issueBtn") return confirmIssue();
    if (e.target.id === "fillBtn") return fillDemo();
    if (e.target.id === "sampleBtn") return samplePhotos();
    if (e.target.id === "locBtn") return myLocation();
  });
  $("#main").addEventListener("change", async (e) => { if (e.target.id === "files") { await uploadFiles([...e.target.files]); e.target.value = ""; } });

  function scheduleSave() { clearTimeout(saveTimer); const s = $("#saveState"); if (s) s.textContent = t("saving"); saveTimer = setTimeout(saveNow, 700); }
  // Each party carries a stable id, so a photo stays with its person when parties are removed or reordered.
  const uid = () => [...crypto.getRandomValues(new Uint8Array(8))].map((b) => b.toString(16).padStart(2, "0")).join("");
  const giveIds = () => cur?.parties?.forEach((p) => { if (!/^[0-9a-f]{16}$/.test(p.uid || "")) p.uid = uid(); });
  async function saveNow() {
    clearTimeout(saveTimer); if (!cur || cur.status !== "draft") return;
    giveIds();
    // Keep the local copy: fields typed while the save was in flight must not be overwritten.
    try { const r = await api(`/api/accidents/${cur.id}`, { method: "PUT", body: JSON.stringify(cur) }); cur.photos = r.photos; cur.najmRef = r.najmRef; cur.updatedAt = r.updatedAt; const s = $("#saveState"); if (s) s.textContent = t("saved"); await loadList(); }
    catch (err) { toast(err.message); }
  }

  /* ---------- checks (the server checks again before issuing) ---------- */
  function problems() {
    const a = cur, ps = a.parties, sum = ps.reduce((s, p) => s + (p.liabilityPct || 0), 0);
    return {
      chk_parties: ps.length > 0,
      chk_plates: ps.every((p) => p.driver.name.trim() && /\d/.test(p.plate.digits) && p.plate.letters.trim()),
      chk_vin: ps.every((p) => String(p.vehicle.vin || "").replace(/[^A-Za-z0-9]/g, "").length === 17),
      chk_liab: ps.every((p) => p.liabilityPct != null) && (ps.length === 1 || sum === 100),
      chk_photos: a.photos.length > 0,
      chk_loc: !!(a.where?.address?.trim() || a.where?.lat != null),
    };
  }
  function refreshChecks() {
    const pr = problems(), el = $("#checks"); if (!el) return;
    el.innerHTML = Object.entries(pr).map(([k, okk]) => `<li class="${okk ? "" : "no"}">${t(k)}</li>`).join("");
    $("#issueBtn").disabled = !Object.values(pr).every(Boolean);
    const sum = cur.parties.reduce((s, p) => s + (p.liabilityPct || 0), 0), s = $("#sum");
    if (s && cur.parties.length > 1) { s.textContent = sum === 100 ? t("sumOk") : t("sumBad").replace("{n}", sum); s.className = "sum " + (sum === 100 ? "ok" : "bad"); }
  }
  function confirmIssue() {
    const bg = document.createElement("div"); bg.className = "modal-bg";
    bg.innerHTML = `<div class="modal"><h2>${t("issueQ")}</h2><p class="muted">${t("issueB")}</p>
      <dl class="kv">${cur.parties.map((p, i) => `<dt>${t("party")} ${partyLetter(i)}</dt><dd>${esc(p.driver.name)} · <span class="num">${esc([p.plate.letters, p.plate.digits].join(" "))}</span> · <span class="num">${p.liabilityPct}%</span></dd>`).join("")}</dl>
      <div class="actions"><button class="btn" data-x>${t("cancel")}</button><button class="btn gold" data-go>${t("confirm")}</button></div></div>`;
    document.body.append(bg);
    bg.onclick = async (e) => {
      if (e.target === bg || e.target.closest("[data-x]")) return bg.remove();
      if (!e.target.closest("[data-go]")) return;
      e.target.disabled = true;
      try { await saveNow(); cur = await api(`/api/accidents/${cur.id}/issue`, { method: "POST", body: JSON.stringify({ by: officer().name || "" }) }); bg.remove(); toast(t("issuedOk")); await loadList(); render(); }
      catch (err) { bg.remove(); toast(err.message); }
    };
  }

  /* ---------- issued ---------- */
  function renderIssued() {
    const a = cur;
    $("#main").innerHTML = `<div class="wrap">
      <div class="head"><div><h1 class="num">${esc(a.najmRef)}</h1><p class="muted">${t("officer")}: ${esc(a.officer?.name || "—")} · ${fmt(a.issuedAt)}</p></div><span class="tag issued">${t("issued")}</span></div>
      <section class="card issued-box"><h2>${t("issuedT")}</h2><p>${t("issuedB")}</p>
        <div class="sent">${a.parties.map((p, i) => `<div><span><b>${t("party")} ${partyLetter(i)}</b> · ${esc(p.driver.name)} · <span class="num">${esc([p.plate.letters, p.plate.digits].join(" "))}</span> · ${esc(insName(p.insurer))}</span>
          <span class="muted">${t("liability")} <b class="num">${p.liabilityPct}%</b> · ${t("caseFor")} <span class="num">${esc(p.caseId || "—")}</span></span></div>`).join("")}</div></section>
      <section class="card"><h2>${t("s1")}</h2><dl class="kv">
        <dt>${t("when")}</dt><dd>${fmt(a.when)}</dd><dt>${t("address")}</dt><dd>${esc([a.where?.address, a.where?.city].filter(Boolean).join("، "))}</dd>
        <dt>${t("road")}</dt><dd>${t(a.roadType === "city" ? "city_road" : a.roadType)}</dd><dt>${t("narrative")}</dt><dd>${esc(a.narrative || "—")}</dd></dl>
        <div id="map"></div></section>
      <section class="card"><h2>${t("s3")} <span class="muted num">${a.photos.length}</span></h2><div class="photos">${photosHTML()}</div></section>
    </div>`;
    mountMap(true);
  }

  /* ---------- map ---------- */
  function mountMap(readOnly) {
    if (!window.L || !$("#map")) return;
    const w = cur.where || {}, at = w.lat != null ? [w.lat, w.lng] : [24.7136, 46.6753];
    map = L.map("map", { zoomControl: true, attributionControl: true }).setView(at, w.lat != null ? 15 : 11);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19, attribution: "© OpenStreetMap" }).addTo(map);
    if (w.lat != null) marker = L.marker(at).addTo(map);
    if (!readOnly) map.on("click", (e) => setPin(e.latlng.lat, e.latlng.lng));
  }
  async function setPin(lat, lng) {
    cur.where = { ...(cur.where || {}), lat, lng };
    if (marker) marker.setLatLng([lat, lng]); else marker = L.marker([lat, lng]).addTo(map);
    // Fill the address from OpenStreetMap when the officer hasn't typed one.
    if (!cur.where.address) {
      try {
        const r = await fetch(`https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=17&lat=${lat}&lon=${lng}&accept-language=${lang}`);
        const j = await r.json(); const ad = j.address || {};
        cur.where.address = [ad.road, ad.suburb || ad.neighbourhood].filter(Boolean).join("، ") || j.display_name?.split(",").slice(0, 2).join("،") || "";
        cur.where.city = ad.city || ad.town || cur.where.city || "";
        const i = $('[data-k="where.address"]'); if (i) i.value = cur.where.address;
        const c = $('[data-k="where.city"]'); if (c) c.value = cur.where.city;
      } catch {}
    }
    scheduleSave(); refreshChecks();
  }
  function myLocation() {
    navigator.geolocation?.getCurrentPosition((p) => { map.setView([p.coords.latitude, p.coords.longitude], 16); setPin(p.coords.latitude, p.coords.longitude); }, () => toast("GPS"), { enableHighAccuracy: true, timeout: 8000 });
  }

  /* ---------- photos ---------- */
  // Photos are resized on the device to at most 1600 px before upload (scene photos stay readable, uploads stay quick).
  function toJpeg(file) {
    return new Promise((resolve, reject) => {
      const img = new Image(), url = URL.createObjectURL(file);
      img.onload = () => { const s = Math.min(1, 1600 / Math.max(img.width, img.height)); const c = document.createElement("canvas"); c.width = Math.round(img.width * s); c.height = Math.round(img.height * s); c.getContext("2d").drawImage(img, 0, 0, c.width, c.height); URL.revokeObjectURL(url); c.toBlob((b) => (b ? resolve(b) : reject(new Error("encode"))), "image/jpeg", 0.85); };
      img.onerror = () => { URL.revokeObjectURL(url); reject(new Error("image")); };
      img.src = url;
    });
  }
  const pid = () => "p" + [...crypto.getRandomValues(new Uint8Array(6))].map((b) => b.toString(16).padStart(2, "0")).join("");
  // The party a photo belongs to is fixed as a uid when the officer picks the files, before anything is
  // awaited, so removing or reordering parties while photos upload can't move them to someone else.
  // A party added since the last save gets its uid now, and is saved before any photo names it.
  async function ensureIds() {
    if (cur.parties.some((p) => !/^[0-9a-f]{16}$/.test(p.uid || ""))) { giveIds(); await saveNow(); }
  }
  async function ownerUid(party) {
    if (party === "" || party == null) return "";
    giveIds();
    const u = cur.parties[+party]?.uid || ""; // fixed here, before anything is awaited
    await ensureIds(); await saveNow();
    return u;
  }
  // accId is the report the officer started the upload on. If they open another report meanwhile, the
  // photos still go to the first one, and the screen they now look at is left alone.
  async function uploadBlob(accId, blob, cat, partyUid, label) {
    const id = pid(), here = () => cur?.id === accId;
    uploading.add(id); if (here()) $("#photos").innerHTML = photosHTML();
    try {
      const r = await api(`/api/accidents/${accId}/photos/${id}?cat=${encodeURIComponent(cat)}&partyUid=${encodeURIComponent(partyUid)}&label=${encodeURIComponent(label)}`, { method: "PUT", body: blob, headers: { "Content-Type": "image/jpeg" } });
      if (here()) cur = r;
    } catch { toast(t("uploadFail")); }
    finally { uploading.delete(id); const el = $("#photos"); if (el && here()) el.innerHTML = photosHTML(); if (here()) refreshChecks(); }
  }
  async function uploadFiles(files) {
    const cat = $("[data-k=_cat]").value, party = $("[data-k=_party]").value, label = $("#phLabel").value.trim();
    const accId = cur.id, partyUid = await ownerUid(party);
    if (cur?.id !== accId) return; // the officer moved to another report before the upload began
    for (const f of files.slice(0, 20)) { try { await uploadBlob(accId, await toJpeg(f), cat, partyUid, label); } catch { toast(t("uploadFail")); } }
  }
  // Clearly marked illustrations, so the demo can run without real accident photos.
  async function samplePhotos() {
    const items = [["scene", "", lang === "ar" ? "مشهد التقاطع" : "Junction scene"], ...cur.parties.slice(0, 3).map((p, i) => ["damage", String(i), `${t("party")} ${partyLetter(i)}`])];
    const accId = cur.id;
    await ensureIds();
    if (cur?.id !== accId) return;
    const uids = items.map(([, p]) => (p === "" ? "" : cur.parties[+p]?.uid || ""));
    for (const [n, [cat, party, label]] of items.entries()) {
      const c = document.createElement("canvas"); c.width = 1200; c.height = 900; const g = c.getContext("2d");
      const grd = g.createLinearGradient(0, 0, 0, 900); grd.addColorStop(0, "#c9d6e3"); grd.addColorStop(1, "#7d8b99"); g.fillStyle = grd; g.fillRect(0, 0, 1200, 900);
      g.fillStyle = "#3b3f45"; g.fillRect(0, 560, 1200, 340); g.strokeStyle = "#e8e2c8"; g.lineWidth = 10; g.setLineDash([60, 40]); g.beginPath(); g.moveTo(0, 730); g.lineTo(1200, 730); g.stroke(); g.setLineDash([]);
      const car = (x, col) => { g.fillStyle = col; g.beginPath(); g.roundRect(x, 470, 380, 150, 40); g.fill(); g.beginPath(); g.roundRect(x + 70, 400, 230, 100, 36); g.fill(); g.fillStyle = "#222"; [x + 80, x + 300].forEach((cx) => { g.beginPath(); g.arc(cx, 625, 46, 0, 7); g.fill(); }); };
      if (cat === "scene") { car(170, "#1c1c1c"); car(640, "#f2f2f2"); } else car(410, party === "0" ? "#1c1c1c" : "#f2f2f2");
      if (cat === "damage") { g.strokeStyle = "#d62828"; g.lineWidth = 12; g.beginPath(); g.arc(party === "0" ? 760 : 450, 520, 90, 0, 7); g.stroke(); }
      g.fillStyle = "rgba(15,31,56,.85)"; g.fillRect(0, 0, 1200, 110); g.fillStyle = "#c9a24b"; g.font = "bold 46px 'IBM Plex Sans Arabic', sans-serif"; g.textAlign = "center";
      g.fillText(lang === "ar" ? "صورة توضيحية للعرض — ليست صورة حقيقية" : "Demo illustration — not a real photo", 600, 72);
      g.fillStyle = "#fff"; g.font = "bold 40px 'IBM Plex Sans Arabic', sans-serif"; g.fillText(label, 600, 860);
      const blob = await new Promise((r) => c.toBlob(r, "image/jpeg", 0.85));
      await uploadBlob(accId, blob, cat, uids[n], label);
    }
  }
  // A realistic two-car junction accident. Party A is the demo driver's car in the Tammat app.
  async function fillDemo() {
    const ar = lang === "ar";
    Object.assign(cur, {
      roadType: "intersection", demo: true,
      where: { address: ar ? "تقاطع طريق العليا مع شارع التحلية" : "Olaya Rd × Tahlia St junction", city: ar ? "الرياض" : "Riyadh", lat: 24.6907, lng: 46.6853 },
      narrative: ar ? "المركبة (ب) لم تلتزم بالإشارة الضوئية واصطدمت بالجانب الأمامي الأيمن للمركبة (أ) أثناء عبورها التقاطع. لا إصابات. المركبتان قابلتان للتحريك وأُبعدتا عن الطريق." : "Vehicle (B) ran the red light and hit the front-right side of vehicle (A) as it crossed the junction. No injuries. Both cars can move and were cleared from the road.",
      parties: [
        { driver: { name: ar ? "عبدالله العتيبي" : "Abdullah Alotaibi", mobile: "0504821930", nationalId: "1012345678" }, plate: { letters: "أبح", digits: "1234" }, vehicle: { make: "Toyota", model: "Camry", year: 2024, color: "black", vin: "4T1BZ1HK7RU104928" }, insurer: "tawuniya", policyNo: "TW-2026-884210", liabilityPct: 0, injuries: "none", damage: ar ? "الصدام الأمامي والرفرف الأمامي الأيمن" : "Front bumper and front-right fender" },
        { driver: { name: ar ? "فهد المطيري" : "Fahad Almutairi", mobile: "0551112233", nationalId: "1098765432" }, plate: { letters: "سنر", digits: "4471" }, vehicle: { make: "Hyundai", model: "Elantra", year: 2022, color: "white", vin: "5NPLM4AG2NH067391" }, insurer: "walaa", policyNo: "WL-2026-55120", liabilityPct: 100, injuries: "none", damage: ar ? "الصدام الأمامي والشبك" : "Front bumper and grille" },
      ],
    });
    await saveNow(); render();
  }

  /* ---------- boot ---------- */
  async function boot() {
    applyLang();
    const s = await fetch("/api/session").then((r) => r.json()).catch(() => ({}));
    if (!s.najm) return showLogin();
    $("#login").hidden = true; $("#app").hidden = false;
    fetch("/brands.json").then((r) => r.json()).then((j) => { brands = j.brands.map((b) => b.en); }).catch(() => {});
    await loadList(); render();
  }
  boot();
})();
