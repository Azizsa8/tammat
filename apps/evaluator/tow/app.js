// Tammat Tow: the tow operator's app. Same server as the evaluation centre and the claims
// desk (server.js, /api/tow). Map: Leaflet with OpenStreetMap tiles; routes: OSRM.
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const clientId = Math.random().toString(36).slice(2, 10);
  let lang = localStorage.getItem("tm.tow.lang") || "ar";

  const T = {
    ar: {
      brand: "تمّت سطحة", tag: "طلبات السحب من موقع الحادث", signinTitle: "دخول سائق السطحة", signin: "دخول", signout: "خروج", live: "مباشر",
      proto: "نموذج أولي. لا يرتبط رسمياً بنجم أو بأي شركة.", namePh: "اسمك", platePh: "لوحة السطحة", phonePh: "جوالك", codePh: "رمز الدخول",
      wrongCode: "الرمز غير صحيح.", tooMany: "محاولات كثيرة، انتظر 15 دقيقة.",
      onDuty: "متاح للطلبات", offDuty: "غير متاح", requests: "طلبات قريبة", noRequests: "لا توجد طلبات الآن", noRequestsBody: "أي سائق يطلب سطحة من تطبيق تمّت يظهر هنا فوراً.",
      offBody: "فعّل «متاح للطلبات» لتصلك طلبات السحب.", km: "كم", away: "عنك", min: "د", accept: "قبول الطلب", release: "إلغاء القبول",
      pickup: "الاستلام", dropoff: "التسليم", centre: "مركز التقييم", workshop: "ورشة", vehicle: "السيارة",
      requested: "طلب جديد", accepted: "قبلت الطلب", en_route: "في الطريق للعميل", at_pickup: "عند العميل", loaded: "السيارة محمّلة", delivering: "في الطريق للتسليم", delivered: "تم التسليم", cancelled: "ألغى العميل",
      go_en_route: "انطلقت للعميل", go_at_pickup: "وصلت لموقع الحادث", go_loaded: "تم تحميل السيارة", go_delivering: "انطلقت للتسليم", go_delivered: "تم التسليم",
      eta: "الوصول خلال", navigate: "الملاحة", call: "اتصال", simulate: "محاكاة القيادة", simulating: "المحاكاة تعمل", done: "تم تسليم السيارة", doneBody: "وصل التسليم لمركز التقييم وتطبيق العميل.", backToList: "الطلبات",
      newRequest: "طلب سحب جديد", cancelledByDriver: "ألغى العميل الطلب", gpsOff: "الموقع غير متاح. استخدم المحاكاة للعرض.", demo: "تجريبي", customer: "العميل", taken: "الطلب أخذه سائق آخر",
    },
    en: {
      brand: "Tammat Tow", tag: "Tow requests from accident scenes", signinTitle: "Tow driver sign-in", signin: "Sign in", signout: "Sign out", live: "Live",
      proto: "Prototype. Not affiliated with Najm or any company.", namePh: "Your name", platePh: "Truck plate", phonePh: "Your mobile", codePh: "Access code",
      wrongCode: "Wrong code.", tooMany: "Too many attempts, wait 15 minutes.",
      onDuty: "Taking jobs", offDuty: "Off duty", requests: "Nearby requests", noRequests: "No requests right now", noRequestsBody: "Any driver who asks for a tow in the Tammat app appears here at once.",
      offBody: "Turn on “Taking jobs” to receive tow requests.", km: "km", away: "away", min: "min", accept: "Accept job", release: "Release job",
      pickup: "Pickup", dropoff: "Drop-off", centre: "Evaluation centre", workshop: "Workshop", vehicle: "Vehicle",
      requested: "New request", accepted: "Accepted", en_route: "On the way to the driver", at_pickup: "At the driver", loaded: "Car loaded", delivering: "On the way to drop-off", delivered: "Delivered", cancelled: "Cancelled by the driver",
      go_en_route: "I'm on my way", go_at_pickup: "I've arrived at the scene", go_loaded: "Car is loaded", go_delivering: "Heading to drop-off", go_delivered: "Delivered",
      eta: "Arriving in", navigate: "Navigate", call: "Call", simulate: "Simulate drive", simulating: "Simulating", done: "Car delivered", doneBody: "The drop-off reached the evaluation centre and the driver's app.", backToList: "Requests",
      newRequest: "New tow request", cancelledByDriver: "The driver cancelled the request", gpsOff: "Location is unavailable. Use the simulation for the demo.", demo: "Demo", customer: "Driver", taken: "Another truck took this job",
    },
  };
  const t = (k) => T[lang][k] ?? T.en[k] ?? k;
  const STEPS = ["accepted", "en_route", "at_pickup", "loaded", "delivering", "delivered"];
  const NEXT = { accepted: "en_route", en_route: "at_pickup", at_pickup: "loaded", loaded: "delivering", delivering: "delivered" };
  const SPEED_KMH = 40;      // planning speed in the city, for ETAs
  const SIM_SPEEDUP = 8;     // the simulated truck moves 8x faster than the ETA it reports

  const me = JSON.parse(localStorage.getItem("tm.tow.me") || "{}");
  const state = { jobs: new Map(), active: localStorage.getItem("tm.tow.active") || null, duty: localStorage.getItem("tm.tow.duty") !== "0", pos: null, gps: null, sim: null, fresh: new Set() };

  /* ---------- geo ---------- */
  const R = 6371;
  const rad = (d) => (d * Math.PI) / 180;
  function km(a, b) { if (!a || !b) return null; const dl = rad(b.lat - a.lat), dg = rad(b.lng - a.lng); const x = Math.sin(dl / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dg / 2) ** 2; return 2 * R * Math.asin(Math.sqrt(x)); }
  const etaMin = (k) => (k == null ? null : Math.max(1, Math.round((k / SPEED_KMH) * 60)));
  const fmtKm = (k) => (k == null ? "—" : k < 1 ? k.toFixed(2) : k < 10 ? k.toFixed(1) : Math.round(k));
  function bearing(a, b) { const y = Math.sin(rad(b.lng - a.lng)) * Math.cos(rad(b.lat)); const x = Math.cos(rad(a.lat)) * Math.sin(rad(b.lat)) - Math.sin(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.cos(rad(b.lng - a.lng)); return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360; }
  // Road route from OSRM (open-source routing on OpenStreetMap). Falls back to a straight line.
  async function route(a, b) {
    try {
      const r = await fetch(`https://router.project-osrm.org/route/v1/driving/${a.lng},${a.lat};${b.lng},${b.lat}?overview=full&geometries=geojson`, { signal: AbortSignal.timeout(6000) });
      const j = await r.json(); const rt = j.routes?.[0];
      if (rt) return { pts: rt.geometry.coordinates.map(([lng, lat]) => ({ lat, lng })), km: rt.distance / 1000, min: Math.max(1, Math.round(rt.duration / 60)) };
    } catch {}
    const k = km(a, b); return { pts: [a, b], km: k, min: etaMin(k) };
  }

  /* ---------- api ---------- */
  async function api(path, opts = {}) {
    const r = await fetch(path, { method: opts.method || "GET", credentials: "same-origin", headers: opts.body ? { "Content-Type": "application/json" } : {}, body: opts.body ? JSON.stringify(opts.body) : undefined });
    if (r.status === 401) { showLogin(); throw new Error("signin"); }
    const d = await r.json().catch(() => ({}));
    if (!r.ok) throw Object.assign(new Error(d.error || "error"), { status: r.status });
    return d;
  }
  function toast(text) { const el = $("#toast"); el.textContent = text; el.hidden = false; clearTimeout(toast.tm); toast.tm = setTimeout(() => { el.hidden = true; }, 5000); }
  function chime() { try { const a = new AudioContext(); [0, 0.18].forEach((d, i) => { const o = a.createOscillator(), g = a.createGain(); o.connect(g); g.connect(a.destination); o.frequency.value = i ? 1180 : 880; g.gain.setValueAtTime(0.0001, a.currentTime + d); g.gain.exponentialRampToValueAtTime(0.15, a.currentTime + d + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, a.currentTime + d + 0.3); o.start(a.currentTime + d); o.stop(a.currentTime + d + 0.32); }); } catch {} }

  // A random key that stays on this device: signing in again here resumes the same jobs.
  function deviceKey() {
    let k = localStorage.getItem("tm.tow.key");
    if (!/^[a-f0-9]{64}$/.test(k || "")) { k = [...crypto.getRandomValues(new Uint8Array(32))].map((b) => b.toString(16).padStart(2, "0")).join(""); localStorage.setItem("tm.tow.key", k); }
    return k;
  }
  /* ---------- language, login ---------- */
  function applyLang() {
    document.documentElement.lang = lang; document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
    $$("[data-t]").forEach((el) => { el.textContent = t(el.dataset.t); });
    $("#opName").placeholder = t("namePh"); $("#opPlate").placeholder = t("platePh"); $("#opPhone").placeholder = t("phonePh"); $("#code").placeholder = t("codePh");
    $("#langBtn").textContent = lang === "ar" ? "EN" : "ع"; document.title = t("brand");
  }
  function showLogin() { $("#app").hidden = true; $("#login").hidden = false; $("#opName").value = me.name || ""; $("#opPlate").value = me.plate || ""; $("#opPhone").value = me.phone || ""; }
  $("#loginForm").addEventListener("submit", async (e) => {
    e.preventDefault(); const err = $("#loginErr"); err.hidden = true;
    Object.assign(me, { name: $("#opName").value.trim().slice(0, 60), plate: $("#opPlate").value.trim().slice(0, 20), phone: $("#opPhone").value.trim().slice(0, 20) });
    localStorage.setItem("tm.tow.me", JSON.stringify(me));
    const r = await fetch("/api/session", { method: "POST", credentials: "same-origin", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ code: $("#code").value, role: "tow", opKey: deviceKey() }) });
    if (!r.ok) { err.textContent = r.status === 429 ? t("tooMany") : t("wrongCode"); err.hidden = false; return; }
    $("#code").value = ""; enter();
  });
  $("#outBtn").addEventListener("click", async () => { await fetch("/api/session?role=tow", { method: "DELETE", credentials: "same-origin" }); es?.close(); showLogin(); });
  $("#langBtn").addEventListener("click", () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.tow.lang", lang); applyLang(); render(); });
  $("#duty").addEventListener("click", () => { state.duty = !state.duty; localStorage.setItem("tm.tow.duty", state.duty ? "1" : "0"); render(); });
  $("#recenter").addEventListener("click", () => fit(true));

  /* ---------- map ---------- */
  let map, layer, truckMk = null, routeLine = null;
  const icon = (cls, svg) => L.divIcon({ className: "", html: `<div class="mk ${cls}">${svg}</div>`, iconSize: [40, 40], iconAnchor: [20, 20] });
  const SVG = {
    car: '<svg viewBox="0 0 24 24"><path d="M5 17h14M6 17l1.5-5h9L18 17M7 12l1.5-4h7L17 12"/><circle cx="7.5" cy="17.5" r="1.5"/><circle cx="16.5" cy="17.5" r="1.5"/></svg>',
    flag: '<svg viewBox="0 0 24 24"><path d="M5 21V4h11l-2 4 2 4H5"/></svg>',
    truck: '<svg viewBox="0 0 24 24"><path d="M2 16V9h9l3 4h5l3 3v2h-2M2 16h2m4 0h8"/><circle cx="6" cy="17" r="2"/><circle cx="18" cy="17" r="2"/></svg>',
  };
  function initMap() {
    if (map) return;
    map = L.map("map", { zoomControl: false, attributionControl: true }).setView([24.7136, 46.6753], 11);
    // Standard OpenStreetMap tiles, darkened in CSS for night driving (.leaflet-tile-pane).
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19, attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> · <a href="https://project-osrm.org">OSRM</a>' }).addTo(map);
    layer = L.layerGroup().addTo(map);
  }
  function drawMap() {
    layer.clearLayers(); truckMk = null;
    const a = activeJob();
    if (a) {
      layer.addLayer(L.marker([a.pickup.lat, a.pickup.lng], { icon: icon("pick", SVG.car) }));
      layer.addLayer(L.marker([a.dropoff.lat, a.dropoff.lng], { icon: icon("drop", SVG.flag) }));
      if (routeLine) layer.addLayer(routeLine);
    } else if (state.duty) {
      for (const j of openJobs()) layer.addLayer(L.marker([j.pickup.lat, j.pickup.lng], { icon: icon("req", SVG.car) }).on("click", () => { document.getElementById("job-" + j.id)?.scrollIntoView({ behavior: "smooth", block: "center" }); }));
    }
    if (state.pos) { truckMk = L.marker([state.pos.lat, state.pos.lng], { icon: icon("truck", SVG.truck), zIndexOffset: 1000 }); layer.addLayer(truckMk); }
  }
  function fit(force) {
    const a = activeJob(), pts = [];
    if (state.pos) pts.push([state.pos.lat, state.pos.lng]);
    if (a) { pts.push([a.pickup.lat, a.pickup.lng]); if (["loaded", "delivering", "at_pickup"].includes(a.status)) pts.push([a.dropoff.lat, a.dropoff.lng]); }
    else openJobs().slice(0, 6).forEach((j) => pts.push([j.pickup.lat, j.pickup.lng]));
    if (!pts.length) return;
    if (pts.length === 1) map.setView(pts[0], 14, { animate: force });
    else map.fitBounds(pts, { paddingTopLeft: [40, 90], paddingBottomRight: [40, window.innerWidth >= 900 ? 40 : window.innerHeight * 0.48], maxZoom: 15, animate: force });
  }

  /* ---------- jobs ---------- */
  const activeJob = () => { const j = state.jobs.get(state.active); return j && !["cancelled"].includes(j.status) ? j : null; };
  const openJobs = () => [...state.jobs.values()].filter((j) => j.status === "requested").sort((a, b) => (km(state.pos, a.pickup) ?? 0) - (km(state.pos, b.pickup) ?? 0));
  const target = (j) => (["loaded", "delivering"].includes(j.status) ? j.dropoff : j.pickup);

  function render() {
    $("#duty").textContent = state.duty ? t("onDuty") : t("offDuty"); $("#duty").classList.toggle("on", state.duty);
    const a = activeJob();
    $("#sheet").innerHTML = a ? activeHTML(a) : listHTML();
    bindSheet(); drawMap(); state.fresh.clear();
  }
  function legHTML(j) {
    const drop = j.dropoff?.kind === "workshop" ? `${t("workshop")} · ${esc(j.dropoff.name)}` : `${t("centre")}${j.dropoff?.name ? ` · ${esc(lang === "ar" ? j.dropoff.name : j.dropoff.nameEn || j.dropoff.name)}` : ""}`;
    return `<div class="leg"><i class="a"></i><span><b>${t("pickup")}</b> · ${esc(j.pickup?.address || `${j.pickup.lat.toFixed(4)}, ${j.pickup.lng.toFixed(4)}`)}</span><i class="b"></i><span><b>${t("dropoff")}</b> · ${drop}</span></div>`;
  }
  const veh = (v) => [v?.make, v?.model, v?.year].filter(Boolean).join(" ");
  function listHTML() {
    if (!state.duty) return `<div class="empty"><h2>${t("offDuty")}</h2><p>${t("offBody")}</p></div>`;
    const list = openJobs();
    if (!list.length) return `<div class="empty"><div class="pulse"></div><h2>${t("noRequests")}</h2><p class="sub">${t("noRequestsBody")}</p></div>`;
    return `<h2>${t("requests")} <span class="tag num">${list.length}</span></h2>${list.map((j) => { const k = km(state.pos, j.pickup);
      return `<article class="job ${state.fresh.has(j.id) ? "new" : ""}" id="job-${esc(j.id)}">
        <div class="row between"><span class="ref">${esc(j.reference || "")}</span>${j.demo ? `<span class="tag">${t("demo")}</span>` : ""}</div>
        <div class="row between"><div class="col"><b>${esc(veh(j.vehicle) || "—")}</b><span class="sub num">${esc(j.vehicle?.plate || "")}</span></div>
          ${k != null ? `<div class="dist num">${fmtKm(k)} <small>${t("km")} · ≈${etaMin(k)} ${t("min")}</small></div>` : ""}</div>
        ${legHTML(j)}
        <button class="btn amber" data-accept="${esc(j.id)}">${t("accept")}</button></article>`; }).join("")}`;
  }
  function activeHTML(j) {
    const idx = STEPS.indexOf(j.status), next = NEXT[j.status];
    if (j.status === "delivered") return `<div class="empty"><h2>${t("done")}</h2><p class="sub">${t("doneBody")}</p><button class="btn dark" id="finish" style="margin-top:10px;width:100%">${t("backToList")}</button></div>`;
    const tg = target(j), k = km(state.pos, tg), eta = j.eta ?? etaMin(k);
    return `<div class="col gap12">
      <div class="row between"><span class="ref" style="color:var(--amber);font-weight:700">${esc(j.reference || "")}</span><span class="tag">${t(j.status)}</span></div>
      <div class="steps">${STEPS.map((s, i) => `<i class="${i < idx ? "done" : i === idx ? "now" : ""}"></i>`).join("")}</div>
      <div class="row between"><div class="col"><b>${esc(veh(j.vehicle) || "—")}</b><span class="sub">${t("customer")}: ${esc(j.driverName || "—")}</span></div>
        ${eta != null ? `<div class="eta"><span class="sub">${t("eta")}</span><b class="num">${eta}</b><span class="sub">${t("min")}</span></div>` : ""}</div>
      ${legHTML(j)}
      <div class="actions">
        <a href="https://www.google.com/maps/dir/?api=1&destination=${tg.lat},${tg.lng}" target="_blank" rel="noopener">${SVG.flag}${t("navigate")}</a>
        ${j.driverPhone ? `<a href="tel:${esc(j.driverPhone)}">${'<svg viewBox="0 0 24 24"><path d="M5 4h4l2 5-3 2a11 11 0 0 0 5 5l2-3 5 2v4a2 2 0 0 1-2 2A17 17 0 0 1 3 6a2 2 0 0 1 2-2"/></svg>'}${t("call")}</a>` : `<span></span>`}
        <button id="simBtn" class="${state.sim ? "on" : ""}">${SVG.truck}${state.sim ? t("simulating") : t("simulate")}</button>
      </div>
      ${next ? `<button class="btn amber" data-step="${next}">${t("go_" + next)}</button>` : ""}
      ${j.status === "accepted" ? `<button class="btn ghost sm" id="releaseBtn">${t("release")}</button>` : ""}
    </div>`;
  }
  function bindSheet() {
    $$("[data-accept]").forEach((b) => b.addEventListener("click", () => accept(b.dataset.accept, b)));
    $$("[data-step]").forEach((b) => b.addEventListener("click", () => step(b.dataset.step, b)));
    $("#simBtn")?.addEventListener("click", () => (state.sim ? stopSim() : startSim()));
    $("#releaseBtn")?.addEventListener("click", async () => { try { const j = await api(`/api/tow/${encodeURIComponent(state.active)}`, { method: "POST", body: { action: "release", clientId } }); state.jobs.set(j.id, j); } catch {} setActive(null); });
    $("#finish")?.addEventListener("click", () => setActive(null));
  }
  function setActive(id) { stopSim(); routeLine = null; state.active = id; id ? localStorage.setItem("tm.tow.active", id) : localStorage.removeItem("tm.tow.active"); render(); fit(true); }

  async function accept(id, btn) {
    btn.disabled = true;
    const j0 = state.jobs.get(id), k = km(state.pos, j0?.pickup);
    try {
      const j = await api(`/api/tow/${encodeURIComponent(id)}`, { method: "POST", body: { action: "accepted", operator: { name: me.name, plate: me.plate, phone: me.phone }, eta: etaMin(k), clientId } });
      state.jobs.set(j.id, j); setActive(j.id); planRoute();
    } catch (e) { toast(e.status === 409 ? t("taken") : e.message); btn.disabled = false; }
  }
  async function step(action, btn) {
    btn.disabled = true;
    const j0 = activeJob(), tg = ["loaded", "delivering"].includes(action) ? j0.dropoff : j0.pickup;
    try {
      const j = await api(`/api/tow/${encodeURIComponent(j0.id)}`, { method: "POST", body: { action, eta: action === "at_pickup" || action === "delivered" ? 0 : etaMin(km(state.pos, tg)), clientId } });
      state.jobs.set(j.id, j);
      if (["at_pickup", "delivered", "loaded"].includes(action)) stopSim();
      routeLine = null; render(); fit(true); planRoute();
      if (action === "en_route" || action === "delivering") startSim(true);
    } catch (e) { toast(e.message); btn.disabled = false; }
  }
  async function planRoute() {
    const j = activeJob(); if (!j || !state.pos || j.status === "delivered") return null;
    const r = await route(state.pos, target(j));
    routeLine = L.polyline(r.pts.map((p) => [p.lat, p.lng]), { color: "#ffb300", weight: 5, opacity: 0.9 });
    drawMap(); return r;
  }

  /* ---------- position: real GPS, or a simulated drive along the road route ---------- */
  function startGps() {
    if (!navigator.geolocation) return;
    state.gps = navigator.geolocation.watchPosition((p) => {
      if (state.sim) return;
      const first = !state.pos; state.pos = { lat: p.coords.latitude, lng: p.coords.longitude };
      if (truckMk) truckMk.setLatLng([state.pos.lat, state.pos.lng]); else drawMap();
      if (first) { render(); fit(false); }
      sendPos(p.coords.heading);
    }, () => {}, { enableHighAccuracy: true, maximumAge: 5000 });
  }
  let lastSent = 0;
  async function sendPos(heading, eta) {
    const j = activeJob(); if (!j || !state.pos || !["accepted", "en_route", "at_pickup", "loaded", "delivering"].includes(j.status)) return;
    if (Date.now() - lastSent < 1500) return; lastSent = Date.now();
    try { await api(`/api/tow/${encodeURIComponent(j.id)}/position`, { method: "POST", body: { ...state.pos, heading, eta: eta ?? etaMin(km(state.pos, target(j))), clientId } }); } catch {}
  }
  async function startSim(auto) {
    const j = activeJob(); if (!j) return;
    // No GPS fix (a laptop at the meeting): start the truck a few km from the pickup.
    if (!state.pos) state.pos = { lat: j.pickup.lat + 0.022, lng: j.pickup.lng + 0.018 };
    stopSim();
    const r = await planRoute(); if (!r || r.pts.length < 2) return;
    const pts = r.pts, seg = []; let total = 0;
    for (let i = 1; i < pts.length; i++) { const d = km(pts[i - 1], pts[i]); seg.push(d); total += d; }
    let i = 0, into = 0, left = total;
    const perTick = (SPEED_KMH * SIM_SPEEDUP) / 3600; // km per second of simulation
    state.sim = setInterval(() => {
      let step = perTick;
      while (step > 0 && i < seg.length) { const room = seg[i] - into; if (step < room) { into += step; left -= step; step = 0; } else { step -= room; left -= room; i++; into = 0; } }
      if (i >= seg.length) { state.pos = { ...pts[pts.length - 1] }; stopSim(); render(); sendPos(null, 0); return; }
      const a = pts[i], b = pts[i + 1], f = seg[i] ? into / seg[i] : 0;
      state.pos = { lat: a.lat + (b.lat - a.lat) * f, lng: a.lng + (b.lng - a.lng) * f };
      truckMk?.setLatLng([state.pos.lat, state.pos.lng]);
      const eta = Math.max(1, Math.round((left / SPEED_KMH) * 60)); const etaEl = $(".eta b"); if (etaEl) etaEl.textContent = eta;
      sendPos(Math.round(bearing(a, b)), eta);
    }, 1000);
    if (!auto) render(); else { const b = $("#simBtn"); if (b) { b.classList.add("on"); b.lastChild.textContent = t("simulating"); } }
  }
  function stopSim() { if (state.sim) { clearInterval(state.sim); state.sim = null; } }

  /* ---------- live ---------- */
  let es = null;
  function connect() {
    es?.close(); es = new EventSource("/api/stream?as=tow");
    es.onopen = () => $("#live").classList.add("on");
    es.onerror = () => { $("#live").classList.remove("on"); fetch("/api/session", { credentials: "same-origin" }).then((r) => r.json()).then((x) => { if (!x.tow) { es.close(); showLogin(); } }).catch(() => {}); };
    es.addEventListener("tow", (ev) => {
      const { id, tow, by } = JSON.parse(ev.data);
      const prev = state.jobs.get(id);
      if (tow.status === "taken" || tow.status === "cancelled") {
        state.jobs.delete(id);
        if (id === state.active) { toast(tow.status === "taken" ? t("taken") : t("cancelledByDriver")); setActive(null); } else if (!state.sim) render();
        return;
      }
      state.jobs.set(id, tow);
      if (by === clientId) return;
      if (tow.status === "requested" && prev?.status !== "requested" && state.duty) { state.fresh.add(id); chime(); toast(`${t("newRequest")} · ${veh(tow.vehicle) || tow.reference}`); }
      if (id === state.active && prev?.status === tow.status) return; // our own position echo
      if (!state.sim) { render(); if (!state.active) fit(false); }
    });
  }

  async function enter() {
    $("#login").hidden = true; $("#app").hidden = false;
    initMap(); setTimeout(() => map.invalidateSize(), 50);
    const list = await api("/api/tow");
    state.jobs = new Map(list.map((j) => [j.id, j]));
    if (state.active && !activeJob()) setActive(null);
    connect(); startGps(); render(); fit(false);
    if (activeJob()) planRoute();
  }
  async function boot() {
    applyLang();
    const s = await fetch("/api/session", { credentials: "same-origin" }).then((r) => r.json()).catch(() => ({}));
    if (!s.tow) return showLogin();
    enter();
  }
  boot();
})();
