/*
 * Tammat landing — shell runtime (window.TL).
 *
 * Section contract: each <section class="eco" id="X" data-module="sections/X.js"> is filled by
 * a module that exports `mount(section, TL)`. The module injects its own markup and a <style>
 * scoped to `#X`. A module that is missing or throws hides its section, so sections are
 * independent of one another.
 *
 * TL API
 *   TL.reduced              true when the visitor prefers reduced motion
 *   TL.lang()               "ar" | "en"
 *   TL.t(ar, en)            pick a string for the current language
 *   TL.onLang(cb)           cb(lang) after the language toggle (TL.i18n already re-ran)
 *   TL.i18n(root)           fills every [data-ar][data-en] element with the current language
 *   TL.reveal(root)         [data-reveal] elements get .in when they scroll into view
 *   TL.progress(el, cb)     cb(p) with p in 0..1 while `el` scrolls past; for a .pin section
 *                           p=0 when its top reaches the viewport top, p=1 when its bottom
 *                           reaches the viewport bottom. Fires on scroll/resize via rAF.
 *   TL.inView(el, cb)       cb(true|false) when el enters/leaves the viewport
 *   TL.clamp, TL.lerp, TL.seg(p, a, b) -> 0..1 of p across [a,b]
 *   TL.APK_URL              the download link
 */
const APK_URL = "https://github.com/Azizsa8/tammat/releases/download/android-latest/tammat.apk";

const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const lerp = (a, b, t) => a + (b - a) * t;
const seg = (p, a, b) => clamp((p - a) / (b - a));

const langCbs = [];
const progressItems = [];
let ticking = false;

const TL = {
  APK_URL,
  reduced: matchMedia("(prefers-reduced-motion: reduce)").matches,
  clamp, lerp, seg,
  lang: () => (document.documentElement.lang === "en" ? "en" : "ar"),
  t: (ar, en) => (TL.lang() === "ar" ? ar : en),
  onLang(cb) { langCbs.push(cb); },
  i18n(root = document) {
    const l = TL.lang();
    root.querySelectorAll("[data-ar][data-en]").forEach((el) => {
      const v = el.getAttribute(l === "ar" ? "data-ar" : "data-en");
      if (el.hasAttribute("data-html")) el.innerHTML = v; else el.textContent = v;
    });
  },
  reveal(root = document) {
    const els = root.querySelectorAll("[data-reveal]:not(.in)");
    if (TL.reduced || !("IntersectionObserver" in window)) { els.forEach((e) => e.classList.add("in")); return; }
    const io = new IntersectionObserver((entries) => {
      entries.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } });
    }, { threshold: 0.15, rootMargin: "0px 0px -8% 0px" });
    els.forEach((e) => io.observe(e));
  },
  progress(el, cb) { progressItems.push({ el, cb, last: -1 }); requestTick(); },
  inView(el, cb) {
    const io = new IntersectionObserver((entries) => entries.forEach((e) => cb(e.isIntersecting)), { threshold: 0.05 });
    io.observe(el);
  },
};
window.TL = TL;

function computeProgress() {
  ticking = false;
  const vh = innerHeight;
  for (const it of progressItems) {
    const r = it.el.getBoundingClientRect();
    if (r.bottom < -vh || r.top > 2 * vh) continue;
    const span = r.height - vh;
    const p = span > 0 ? clamp(-r.top / span) : clamp((vh - r.top) / (vh + r.height));
    if (Math.abs(p - it.last) > 0.0005) { it.last = p; try { it.cb(p); } catch (e) { console.error(e); } }
  }
  const doc = document.documentElement;
  const read = clamp(scrollY / (doc.scrollHeight - vh || 1));
  const bar = document.getElementById("readbar");
  if (bar) bar.style.transform = `scaleX(${read})`;
}
function requestTick() { if (!ticking) { ticking = true; requestAnimationFrame(computeProgress); } }
addEventListener("scroll", requestTick, { passive: true });
addEventListener("resize", requestTick);

/* ---------- language toggle ---------- */
function setLang(l) {
  const html = document.documentElement;
  html.lang = l;
  html.dir = l === "ar" ? "rtl" : "ltr";
  localStorage.setItem("tl.lang", l);
  TL.i18n(document);
  const b = document.getElementById("langBtn");
  if (b) b.textContent = l === "ar" ? "EN" : "ع";
  langCbs.forEach((cb) => { try { cb(l); } catch (e) { console.error(e); } });
  requestTick();
}

/* ---------- QR code for the APK link ---------- */
function drawQR() {
  const box = document.getElementById("qr");
  if (!box || typeof window.qrcode !== "function") { box?.closest(".qr-card")?.remove(); return; }
  const qr = window.qrcode(0, "M");
  qr.addData(APK_URL);
  qr.make();
  box.innerHTML = qr.createSvgTag({ cellSize: 3, margin: 0, scalable: true });
}

/* ---------- section modules ---------- */
async function mountSections() {
  const sections = [...document.querySelectorAll("section.eco[data-module]")];
  await Promise.all(sections.map(async (s) => {
    try {
      const mod = await import(`./${s.dataset.module}`);
      await mod.mount(s, TL);
      TL.i18n(s);
      TL.reveal(s);
      s.classList.add("mounted");
      document.querySelector(`.topbar nav a[href="#${s.id}"]`)?.removeAttribute("hidden");
    } catch (e) {
      console.warn(`[landing] section "${s.id}" not mounted:`, e.message);
      s.hidden = true;
    }
  }));
  // Honour a #hash after sections have their height.
  if (location.hash) document.querySelector(location.hash)?.scrollIntoView();
  requestTick();
}

/* ---------- active nav link ---------- */
function trackNav() {
  const links = [...document.querySelectorAll(".topbar nav a")];
  links.forEach((a) => {
    const target = document.querySelector(a.getAttribute("href"));
    if (target) TL.inView(target, (vis) => { if (vis) { links.forEach((x) => x.classList.remove("on")); a.classList.add("on"); } });
  });
}

document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("a[data-apk]").forEach((a) => (a.href = APK_URL));
  document.getElementById("langBtn")?.addEventListener("click", () => setLang(TL.lang() === "ar" ? "en" : "ar"));
  setLang(localStorage.getItem("tl.lang") || "ar");
  drawQR();
  TL.reveal(document);
  mountSections().then(trackNav);
});
