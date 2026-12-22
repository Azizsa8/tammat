/* Tammat shared core: i18n, icons, car renders, domain rules (ported from TammatCore + the AI Studio Android domain), local data store. */
(() => {
"use strict";
const TM = (window.TM = {});

/* ---------- storage (never throws) ---------- */
const ls = {
  get(k, d) { try { const v = localStorage.getItem(k); return v == null ? d : v; } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem(k, v); return true; } catch (e) { return false; } },
  del(k) { try { localStorage.removeItem(k); } catch (e) {} },
};
TM.ls = ls;

/* ---------- language, theme, formatting ---------- */
TM.lang = ls.get("tm.lang", "ar");
TM.L = (ar, en) => (TM.lang === "ar" ? ar : en);
TM.pick = (o) => (o == null ? "" : typeof o === "string" ? o : Array.isArray(o) ? (TM.lang === "ar" ? o[0] : o[1]) : (TM.lang === "ar" ? o.ar : o.en) ?? "");
TM.esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
TM.setLang = (l) => { TM.lang = l; ls.set("tm.lang", l); TM.applyLang(); };
TM.applyLang = () => { const h = document.documentElement; h.lang = TM.lang; h.dir = TM.lang === "ar" ? "rtl" : "ltr"; };
TM.theme = ls.get("tm.theme", "system");
TM.applyTheme = () => {
  const dark = TM.theme === "dark" || (TM.theme === "system" && matchMedia("(prefers-color-scheme: dark)").matches);
  document.documentElement.dataset.theme = dark ? "dark" : "light";
  const m = document.querySelector('meta[name=theme-color]'); if (m) m.content = dark ? "#0D0E10" : "#EEF0F3";
};
TM.setTheme = (t) => { TM.theme = t; ls.set("tm.theme", t); TM.applyTheme(); };
matchMedia("(prefers-color-scheme: dark)").addEventListener?.("change", () => TM.applyTheme());
const loc = () => (TM.lang === "ar" ? "ar-SA-u-ca-gregory-nu-latn" : "en-GB");
TM.n = (x) => new Intl.NumberFormat("en-US").format(x);
TM.sar = (x) => TM.L(`${TM.n(x)} ر.س`, `SAR ${TM.n(x)}`);
TM.date = (iso) => new Intl.DateTimeFormat(loc(), { day: "numeric", month: "short", year: "numeric" }).format(new Date(iso));
TM.time = (iso) => new Intl.DateTimeFormat("en-GB", { hour: "2-digit", minute: "2-digit" }).format(new Date(iso));
TM.dt = (iso) => `${TM.date(iso)} · ${TM.time(iso)}`;
TM.ago = (iso) => {
  const s = (Date.now() - new Date(iso).getTime()) / 1000;
  const rtf = new Intl.RelativeTimeFormat(TM.lang === "ar" ? "ar-u-nu-latn" : "en", { numeric: "auto" });
  if (s < 45) return TM.L("الآن", "just now");
  if (s < 3600) return rtf.format(-Math.round(s / 60), "minute");
  if (s < 86400) return rtf.format(-Math.round(s / 3600), "hour");
  return rtf.format(-Math.round(s / 86400), "day");
};
TM.nowISO = () => new Date().toISOString();
TM.uid = (p = "id") => p + "-" + Math.random().toString(36).slice(2, 9) + Date.now().toString(36).slice(-4);
TM.initials = (name) => (name || "?").trim().split(/\s+/).map((w) => w[0]).slice(0, 2).join("");

/* ---------- icons (lucide-style strokes) ---------- */
const P = {
  home: '<path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  shield: '<path d="M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z"/>',
  shieldCheck: '<path d="M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z"/><path d="m9 12 2 2 4-4"/>',
  camera: '<path d="M4 7h3l2-3h6l2 3h3a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1z"/><circle cx="12" cy="13" r="4"/>',
  gear: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
  menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
  bell: '<path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.9 1.9 0 0 0 3.4 0"/>',
  phone: '<path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/>',
  truck: '<path d="M3 6h11v10H3zM14 9h4l3 3v4h-7"/><circle cx="7" cy="17" r="2"/><circle cx="17" cy="17" r="2"/>',
  doc: '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5M9 13h6M9 17h6"/>',
  siren: '<path d="M7 18v-6a5 5 0 0 1 10 0v6"/><path d="M5 21h14M12 3v1M4.2 6.2l.7.7M19.8 6.2l-.7.7M2 12h1M21 12h1"/>',
  pin: '<path d="M12 21s7-6.2 7-12a7 7 0 1 0-14 0c0 5.8 7 12 7 12z"/><circle cx="12" cy="9" r="2.5"/>',
  x: '<path d="M6 6l12 12M18 6 6 18"/>', check: '<path d="M5 12.5 10 17 19 7"/>', plus: '<path d="M12 5v14M5 12h14"/>', minus: '<path d="M5 12h14"/>',
  aid: '<rect x="3" y="7" width="18" height="13" rx="2"/><path d="M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2M12 10v7M8.5 13.5h7"/>',
  flame: '<path d="M12 22c4 0 7-3 7-7 0-4-3-6-4-10-2 2-3 4-3 6-1-1-2-2-2-4-3 2-5 5-5 8 0 4 3 7 7 7z"/>',
  road: '<path d="M5 21 9 3M19 21 15 3M12 6v2M12 11v2M12 16v2"/>',
  car: '<path d="M3 16v-3l2-5a2 2 0 0 1 2-1.3h10A2 2 0 0 1 19 8l2 5v3a1 1 0 0 1-1 1h-1M3 16a1 1 0 0 0 1 1h1M7 17h10"/><circle cx="7" cy="17" r="2"/><circle cx="17" cy="17" r="2"/>',
  bolt: '<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>', boltOff: '<path d="M13 2 9 7.5M16.5 10H20l-4.5 6M11 14H4l3-4M10 22l1-8M3 3l18 18"/>',
  alert: '<path d="M12 3 2 20h20zM12 10v4M12 17h.01"/>',
  hand: '<path d="M18 11V6a2 2 0 0 0-4 0v5M14 10V4a2 2 0 0 0-4 0v6M10 10.5V6a2 2 0 0 0-4 0v8a8 8 0 0 0 16 0v-3a2 2 0 0 0-4 0"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  redo: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/>',
  lock: '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
  send: '<path d="m22 2-7 20-4-9-9-4z"/><path d="M22 2 11 13"/>',
  chevF: '<path d="m9 6 6 6-6 6"/>', chevB: '<path d="m15 6-6 6 6 6"/>', chevD: '<path d="m6 9 6 6 6-6"/>',
  globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/>',
  moon: '<path d="M21 12.8A9 9 0 1 1 11.2 3 7 7 0 0 0 21 12.8z"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
  upload: '<path d="M12 16V4M7 9l5-5 5 5M4 20h16"/>',
  dots: '<circle cx="5" cy="12" r="1.4"/><circle cx="12" cy="12" r="1.4"/><circle cx="19" cy="12" r="1.4"/>',
  users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.9M16 3.1a4 4 0 0 1 0 7.8"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21v-1a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v1"/>',
  wrench: '<path d="M14.7 6.3a4 4 0 0 0 5 5L21 13l-8 8-3-3 1.4-1.3-5.4-5.4L4.6 12.6 2 10l6.3-6.3 2.6 2.6-1.3 1.4 5.4 5.4"/>',
  chart: '<path d="M3 3v18h18"/><path d="M7 15l4-4 3 3 5-6"/>',
  grid: '<rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/>',
  list: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',
  inbox: '<path d="M22 12h-6l-2 3h-4l-2-3H2"/><path d="M5.5 5h13l3.5 7v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-6z"/>',
  msg: '<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  file: '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5"/>',
  image: '<rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="9" cy="9" r="2"/><path d="m21 15-5-5L5 21"/>',
  fingerprint: '<path d="M12 11v3a6 6 0 0 1-1 3.5M8 7.5A6 6 0 0 1 18 12v1M6 12a6 6 0 0 1 .7-2.8M16 17c.3-1 .5-2 .5-3M4 15.5c.2-1 .3-2.2.3-3.5M9.5 20.5c1-1.5 1.5-3.3 1.5-5.5v-3a1 1 0 0 1 2 0v1"/>',
  building: '<rect x="4" y="2" width="16" height="20" rx="2"/><path d="M9 22v-4h6v4M8 6h.01M16 6h.01M12 6h.01M12 10h.01M12 14h.01M16 10h.01M16 14h.01M8 10h.01M8 14h.01"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"/>',
  swap: '<path d="M7 16V4M3 8l4-4 4 4M17 8v12M21 16l-4 4-4-4"/>',
  flag: '<path d="M4 22V4M4 4h13l-2 4 2 4H4"/>',
  star: '<path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z"/>',
  eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
  trash: '<path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"/>',
  refresh: '<path d="M21 12a9 9 0 0 1-15.5 6.3L3 16M3 12A9 9 0 0 1 18.5 5.7L21 8"/><path d="M21 3v5h-5M3 21v-5h5"/>',
  edit: '<path d="M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',
  arrowF: '<path d="M5 12h14M13 6l6 6-6 6"/>',
  layers: '<path d="m12 2 10 5-10 5L2 7z"/><path d="m2 17 10 5 10-5M2 12l10 5 10-5"/>',
  target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/>',
  mic: '<rect x="9" y="2" width="6" height="12" rx="3"/><path d="M5 10a7 7 0 0 0 14 0M12 17v4"/>',
  sparkle: '<path d="M12 3v4M12 17v4M3 12h4M17 12h4M5.6 5.6l2.8 2.8M15.6 15.6l2.8 2.8M5.6 18.4l2.8-2.8M15.6 8.4l2.8-2.8"/>',
  copy: '<rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/>',
  link: '<path d="M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7"/><path d="M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7"/>',
  rotate: '<path d="M21 12a9 9 0 1 1-3-6.7L21 8"/><path d="M21 3v5h-5"/>',
  hourglass: '<path d="M6 2h12M6 22h12M7 2v4a5 5 0 0 0 10 0V2M7 22v-4a5 5 0 0 1 10 0v4"/>',
  receipt: '<path d="M5 2v20l3-2 2 2 2-2 2 2 2-2 3 2V2l-3 2-2-2-2 2-2-2-2 2z"/><path d="M9 8h6M9 12h6M9 16h4"/>',
  package: '<path d="m21 8-9-5-9 5 9 5 9-5zM3 8v8l9 5 9-5V8M12 13v8"/>',
  paint: '<path d="M18 3H5a2 2 0 0 0-2 2v3a2 2 0 0 0 2 2h13a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2zM12 10v4M10 14h4v7h-4z"/>',
  key: '<circle cx="7.5" cy="15.5" r="4.5"/><path d="m10.7 12.3 9.3-9.3M17 6l3 3M14 9l2 2"/>',
};
TM.icon = (n, cls = "i20", sw = 1.8) => `<span class="ic ${cls}" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${sw}" stroke-linecap="round" stroke-linejoin="round">${P[n] || P.info}</svg></span>`;
TM.fwd = () => (TM.lang === "ar" ? "chevB" : "chevF");
TM.back = () => (TM.lang === "ar" ? "chevF" : "chevB");

/* ---------- car renders (paint follows the vehicle colour) ---------- */
const PAINTS = {
  black: null,
  white: ["#FFFFFF", "#E7E9EC", "#AEB3BA"], silver: ["#E9ECEF", "#B9BEC5", "#6E747D"], grey: ["#8A9099", "#5C626B", "#2D3138"],
  navy: ["#41557E", "#1F2D4D", "#0B1224"], burgundy: ["#8E3442", "#5B1823", "#2A070D"], red: ["#E25543", "#B32718", "#5E0E06"],
};
TM.PAINTS = PAINTS;
TM.COLORS = [["black", "أسود", "Black", "#15171A"], ["white", "أبيض", "White", "#F4F5F7"], ["silver", "فضي", "Silver", "#C5CAD0"], ["grey", "رمادي", "Grey", "#6B717A"], ["navy", "كحلي", "Navy", "#22325A"], ["burgundy", "عنابي", "Burgundy", "#6A1F2B"], ["red", "أحمر", "Red", "#C8331F"]];
TM.colorName = (k) => { const c = TM.COLORS.find((x) => x[0] === k); return c ? TM.L(c[1], c[2]) : k; };
const paintStyle = (color) => { const p = PAINTS[color]; return p ? `--paint-hi:${p[0]};--paint-mid:${p[1]};--paint-lo:${p[2]}` : ""; };
let gid = 0;
TM.carSide = (color = "black", cls = "car-side") => {
  const g = "g" + ++gid;
  return `<svg class="${cls}" viewBox="-4 -2 108 46" dir="ltr" aria-hidden="true" style="${paintStyle(color)}">
  <defs>
   <linearGradient id="${g}p" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="var(--paint-hi)"/><stop offset=".45" stop-color="var(--paint-mid)"/><stop offset="1" stop-color="var(--paint-lo)"/></linearGradient>
   <linearGradient id="${g}g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="var(--glass-hi)"/><stop offset=".6" stop-color="var(--glass-lo)"/></linearGradient>
   <radialGradient id="${g}r"><stop offset="0" stop-color="var(--rim)"/><stop offset="1" stop-color="var(--rim-shade)"/></radialGradient>
   <radialGradient id="${g}s"><stop offset="0" stop-color="#000" stop-opacity=".32"/><stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>
   <linearGradient id="${g}h" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#fff" stop-opacity="0"/><stop offset=".5" stop-color="#fff" stop-opacity=".28"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>
  </defs>
  <ellipse cx="50" cy="38.6" rx="50" ry="3.2" fill="url(#${g}s)"/>
  <path d="M2 28.5 C2 24 3.5 22 8 21 L27 19.2 C33 13 39 10.3 47 10 L64 10.2 C71 10.6 76 13.5 82 18.4 L94 20.6 C98 21.5 99.5 23.8 99.5 27 L99.5 30.5 C99.5 32 98.6 33 97 33 L87.5 33 A9 9 0 0 0 69.5 33 L30.5 33 A9 9 0 0 0 12.5 33 L4.5 33 C3 33 2 32 2 30.5 Z" fill="url(#${g}p)" stroke="var(--rim-shade)" stroke-opacity=".35" stroke-width=".25"/>
  <path d="M6 21.8 L95 21.2 L95 22.4 L6 23 Z" fill="url(#${g}h)"/>
  <path d="M30 19.3 C35 14 40 11.6 47.5 11.3 L63.5 11.5 C69.5 12 73.5 14.5 78.5 18.8 Z" fill="url(#${g}g)"/>
  <path d="M47 11.4 L47.8 19.1" stroke="var(--paint-lo)" stroke-width="1.4"/>
  <path d="M33 17.2 C38 13.5 43 12.3 46 12.1" stroke="#fff" stroke-opacity=".35" stroke-width=".5" fill="none"/>
  <path d="M28 21.5 L28.5 31.5 M47.8 19.5 L48 31.6" stroke="var(--paint-lo)" stroke-opacity=".7" stroke-width=".35"/>
  <rect x="37" y="23.2" width="4" height=".9" rx=".45" fill="var(--rim-shade)"/><rect x="57" y="23.2" width="4" height=".9" rx=".45" fill="var(--rim-shade)"/>
  <path d="M74 18.2 l3 .2 .3 1.8 -3.3 .2z" fill="var(--paint-lo)"/>
  <path d="M30.5 31.6 L69.5 31.6" stroke="var(--paint-lo)" stroke-width="1"/>
  <path d="M92.5 22.6 L98.6 23.6" stroke="var(--led)" stroke-width="1.1" stroke-linecap="round"/>
  <path d="M2.4 23.2 L6.5 22.4" stroke="var(--tail)" stroke-width="1.2" stroke-linecap="round"/>
  ${[21.5, 78.5].map((x) => `<g transform="translate(${x} 33)"><circle r="7.6" fill="var(--tire)"/><circle r="5.2" fill="url(#${g}r)"/>${[0, 72, 144, 216, 288].map((a) => `<path d="M0 0 L0 -4.6" transform="rotate(${a})" stroke="var(--paint-mid)" stroke-width="1.4" stroke-linecap="round"/>`).join("")}<circle r="1.1" fill="var(--rim-shade)"/></g>`).join("")}
  </svg>`;
};
TM.carTop = (color = "black") => {
  const g = "t" + ++gid;
  return `<svg viewBox="0 0 46 100" width="100%" height="100%" dir="ltr" aria-hidden="true" style="${paintStyle(color)}">
  <defs>
   <linearGradient id="${g}p" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="var(--paint-lo)"/><stop offset=".5" stop-color="var(--paint-hi)"/><stop offset="1" stop-color="var(--paint-lo)"/></linearGradient>
   <linearGradient id="${g}g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="var(--glass-hi)"/><stop offset="1" stop-color="var(--glass-lo)"/></linearGradient>
  </defs>
  <ellipse cx="23" cy="50" rx="25" ry="51" fill="#000" opacity=".10"/>
  ${[[2, 19], [40, 19], [2, 72], [40, 72]].map(([x, y]) => `<rect x="${x}" y="${y}" width="4" height="11" rx="1.5" fill="var(--tire)"/>`).join("")}
  <rect x="0" y="33" width="4" height="3" rx="1.2" fill="var(--paint-lo)"/><rect x="42" y="33" width="4" height="3" rx="1.2" fill="var(--paint-lo)"/>
  <path d="M23 1 C33 1 39 4 40.5 10 L42 30 L41.5 78 C41 92 36 99 23 99 C10 99 5 92 4.5 78 L4 30 L5.5 10 C7 4 13 1 23 1Z" fill="url(#${g}p)" stroke="var(--rim-shade)" stroke-opacity=".4" stroke-width=".3"/>
  <path d="M10 26 C14 22 32 22 36 26 L35 37 C29 35 17 35 11 37Z" fill="url(#${g}g)"/>
  <rect x="11.5" y="40" width="23" height="30" rx="5" fill="url(#${g}g)" opacity=".85"/>
  <path d="M12 75 C17 73 29 73 34 75 L35 83 C29 85 17 85 11 83Z" fill="url(#${g}g)"/>
  <path d="M15 8 C20 6 26 6 31 8" stroke="#fff" stroke-opacity=".25" stroke-width=".6" fill="none"/>
  <path d="M7.5 4.2 L14 2.6 M38.5 4.2 L32 2.6" stroke="var(--led)" stroke-width="1.2" stroke-linecap="round"/>
  <path d="M9 97.2 C16 98.6 30 98.6 37 97.2" stroke="var(--tail)" stroke-width="1.2" stroke-linecap="round" fill="none"/>
  </svg>`;
};
/* Physical zones on the top-down car (front is up; physical left/right never mirror). */
TM.ZONES = { front: [0.5, 0.03], frontLeft: [0.04, 0.2], frontRight: [0.96, 0.2], left: [-0.02, 0.5], right: [1.02, 0.5], roof: [0.5, 0.55], rearLeft: [0.04, 0.8], rearRight: [0.96, 0.8], rear: [0.5, 0.97] };
TM.pins = (states, small = false) => Object.entries(TM.ZONES).map(([z, [x, y]]) => {
  const s = states[z] || "rem"; const ic = s === "ok" ? "check" : s === "bad" ? "alert" : s === "skip" ? "minus" : "camera";
  return `<span class="pin ${s} ${small ? "s" : ""}" style="left:${x * 100}%;top:${y * 100}%"><i>${TM.icon(ic, "", 2.2)}</i></span>`;
}).join("");

/* ---------- domain: case lifecycle (CaseMachine) ---------- */
TM.STATES = {
  draft: { l: ["مسودة", "Draft"], tone: "", step: 1, owner: "driver" },
  submitted: { l: ["أُرسل", "Submitted"], tone: "info", step: 2, owner: "operations" },
  assigned: { l: ["قيد المراجعة", "Under review"], tone: "warn", step: 4, owner: "assessor" },
  infoRequested: { l: ["مطلوب منك", "Needs you"], tone: "bad", step: 4, owner: "driver" },
  reviewed: { l: ["رُوجع", "Reviewed"], tone: "info", step: 5, owner: "adjuster" },
  decided: { l: ["صدر القرار", "Decided"], tone: "ok", step: 6, owner: "driver" },
  inRepair: { l: ["قيد الإصلاح", "In repair"], tone: "warn", step: 7, owner: "workshop" },
  awaitingApproval: { l: ["بانتظار موافقتك", "Awaiting approval"], tone: "bad", step: 8, owner: "driver" },
  handedOver: { l: ["سُلّمت السيارة", "Handed over"], tone: "ok", step: 8, owner: "operations" },
  closed: { l: ["مغلقة", "Closed"], tone: "", step: 9, owner: null },
  withdrawn: { l: ["مسحوبة", "Withdrawn"], tone: "", step: 0, owner: null },
};
TM.stateLabel = (s) => TM.pick(TM.STATES[s]?.l || [s, s]);
TM.stateTag = (s) => `<span class="tag ${TM.STATES[s]?.tone || ""}"><span class="dot"></span>${TM.stateLabel(s)}</span>`;
TM.ROLES = {
  driver: ["السائق", "Driver"], operations: ["العمليات", "Operations"], assessor: ["المقيّم", "Assessor"],
  adjuster: ["مسوّي المطالبات", "Adjuster"], workshop: ["الورشة", "Workshop"], system: ["النظام", "System"],
};
const EVENTS = {
  submit: { roles: ["driver"], from: ["draft"], to: "submitted" },
  assign: { roles: ["operations", "system"], from: ["submitted"], to: "assigned" },
  requestInfo: { roles: ["assessor", "adjuster"], from: ["assigned"], to: "infoRequested" },
  provideInfo: { roles: ["driver"], from: ["infoRequested"], to: "assigned" },
  signDossier: { roles: ["assessor"], from: ["assigned"], to: "reviewed" },
  decide: { roles: ["adjuster", "system"], from: ["reviewed"], to: (o) => (o.approved === false ? "infoRequested" : "decided") },
  startRepair: { roles: ["workshop"], from: ["decided"], to: "inRepair" },
  finishRepair: { roles: ["workshop"], from: ["inRepair"], to: "awaitingApproval" },
  approveRepair: { roles: ["driver", "adjuster"], from: ["awaitingApproval"], to: "handedOver" },
  rejectRepair: { roles: ["driver", "adjuster"], from: ["awaitingApproval"], to: "inRepair" },
  close: { roles: ["adjuster", "operations", "system"], from: ["handedOver"], to: "closed" },
  withdraw: { roles: ["driver"], from: ["draft", "submitted"], to: "withdrawn" },
};
TM.EVENT_LABEL = {
  submit: ["أُرسل البلاغ", "Report submitted"], assign: ["عُيّن مقيّم مرخّص", "Licensed assessor assigned"],
  requestInfo: ["طلب المقيّم صورًا إضافية", "Assessor requested more photos"], provideInfo: ["أُرسلت الصور المطلوبة", "Requested photos sent"],
  signDossier: ["وقّع المقيّم ملف التقييم", "Assessment dossier signed"], decide: ["صدر قرار التأمين", "Insurance decision issued"],
  startRepair: ["استلمت الورشة السيارة", "Workshop received the car"], finishRepair: ["انتهى الإصلاح", "Repair finished"],
  approveRepair: ["وافق السائق على الإصلاح", "Repair approved by driver"], rejectRepair: ["أُعيد للورشة لملاحظة", "Returned to workshop with a note"],
  close: ["أُغلقت المطالبة", "Claim closed"], withdraw: ["سُحب البلاغ", "Report withdrawn"],
  workshopChosen: ["اختار السائق الورشة", "Driver chose the workshop"], stage: ["حدّثت الورشة مرحلة الإصلاح", "Workshop updated the repair stage"],
  priority: ["تغيرت أولوية الحالة", "Case priority changed"],
};
TM.canAct = (state, ev, role) => { const e = EVENTS[ev]; return !!e && e.roles.includes(role) && e.from.includes(state); };
TM.next = (state, ev, role, opts = {}) => {
  const e = EVENTS[ev]; if (!e) throw new Error("Unknown event " + ev);
  if (!e.roles.includes(role)) throw new Error(`Role ${role} cannot send ${ev}`);
  if (!e.from.includes(state)) throw new Error(`Event ${ev} is not allowed from ${state}`);
  return typeof e.to === "function" ? e.to(opts) : e.to;
};
TM.TRUTH = { reported: ["مُبلَّغ", "Reported", ""], suggested: ["مقترح", "Suggested", "info"], verified: ["متحقَّق", "Verified", "ok"], reviewed: ["مُراجَع", "Reviewed", "warn"], official: ["رسمي", "Official", "ok"] };
TM.truthTag = (t) => { const x = TM.TRUTH[t] || TM.TRUTH.reported; return `<span class="tag ${x[2]}" style="height:22px;font-size:11.5px">${TM.L(x[0], x[1])}</span>`; };
const ROLE_TRUTH = { driver: "reported", operations: "verified", system: "verified", assessor: "reviewed", adjuster: "official", workshop: "verified" };
TM.REPAIR_STAGES = [["الاستلام", "Received", "inbox"], ["الفحص", "Inspection", "search"], ["طلب القطع", "Parts ordered", "package"], ["الإصلاح", "Repair", "wrench"], ["الدهان", "Paint", "paint"], ["فحص الجودة", "Quality check", "shieldCheck"], ["جاهزة", "Ready", "check"]];

/* ---------- capture plan, triage, frame quality ---------- */
TM.SHOTS = [
  ["front", "الأمام", "Front"], ["frontRight", "الزاوية الأمامية اليمنى", "Front-right corner"], ["right", "الجانب الأيمن", "Right side"],
  ["rearRight", "الزاوية الخلفية اليمنى", "Rear-right corner"], ["rear", "الخلف", "Rear"], ["rearLeft", "الزاوية الخلفية اليسرى", "Rear-left corner"],
  ["left", "الجانب الأيسر", "Left side"], ["frontLeft", "الزاوية الأمامية اليسرى", "Front-left corner"], ["roof", "السقف", "Roof"],
  ["damage", "قرب الضرر", "Damage close-up"], ["plate", "لوحة سيارتك", "Your number plate"], ["otherPlate", "لوحة السيارة الأخرى", "Other car's plate"], ["scene", "المشهد كاملًا", "The whole scene"],
];
TM.EXTRA_SHOTS = [["leftWheel", "قرب العجلة اليسرى", "Left wheel close-up"], ["vin", "لوحة رقم الهيكل", "VIN plate"], ["interior", "المقصورة الداخلية", "Interior"], ["underside", "أسفل الصدام", "Under the bumper"]];
TM.PLAN = TM.SHOTS.map((s) => s[0]);
TM.OPTIONAL = new Set(["roof", "otherPlate"]);
TM.shotName = (k) => { const s = [...TM.SHOTS, ...TM.EXTRA_SHOTS].find((x) => x[0] === k); return s ? TM.L(s[1], s[2]) : k; };
TM.SKIP = { unsafe: ["الوقوف هناك غير آمن", "Standing there isn't safe"], blocked: ["شيء يحجبها", "Something is blocking it"], na: ["لا تنطبق", "Doesn't apply"] };
TM.TRIAGE_ORDER = ["injury", "fire", "inTraffic", "carsMovable"];
const risky = (a) => a === "yes" || a === "unsure";
TM.nextQuestion = (a) => (risky(a.injury) || risky(a.fire) ? null : TM.TRIAGE_ORDER.find((q) => !a[q]) ?? null);
TM.triageOutcome = (a) => {
  const inj = risky(a.injury), fire = risky(a.fire), traf = risky(a.inTraffic), mov = a.carsMovable === "yes";
  const acts = [], svc = [];
  if (fire) { acts.push("leave", "call"); svc.push("911", "998"); }
  if (inj) { if (!acts.includes("call")) acts.push("call"); if (!svc.includes("911")) svc.push("911"); svc.push("997"); }
  if (inj || fire) return { em: true, acts: [...acts, "away"], svc };
  acts.push("hazard"); if (traf && mov) acts.push("shoulder"); if (traf) acts.push("away"); if (traf && !mov) svc.push("993");
  return { em: false, acts, svc };
};
TM.assessFrame = (luma, n) => {
  let s = 0; for (const v of luma) s += v; const mean = s / luma.length; const vals = [];
  for (let y = 1; y < n - 1; y++) for (let x = 1; x < n - 1; x++) { const c = luma[y * n + x]; vals.push(luma[(y - 1) * n + x] + luma[(y + 1) * n + x] + luma[y * n + x - 1] + luma[y * n + x + 1] - 4 * c); }
  const m = vals.reduce((a, b) => a + b, 0) / vals.length; const v = vals.reduce((a, b) => a + (b - m) * (b - m), 0) / vals.length;
  const light = mean < 45 ? "dark" : mean > 225 ? "bright" : "ok"; return { light, sharp: v > 60, ok: light === "ok" && v > 60 };
};

/* ---------- Saudi specifics ---------- */
const PLATE = { "أ": "A", "ا": "A", "إ": "A", "آ": "A", "ب": "B", "ح": "J", "ج": "J", "د": "D", "ر": "R", "س": "S", "ص": "X", "ط": "T", "ع": "E", "ق": "G", "ك": "K", "ل": "L", "م": "Z", "ن": "N", "ه": "H", "و": "U", "ى": "V", "ي": "V" };
TM.PLATE_LETTERS = ["أ", "ب", "ح", "د", "ر", "س", "ص", "ط", "ع", "ق", "ك", "ل", "م", "ن", "ه", "و", "ى"];
TM.westernDigits = (s) => String(s || "").replace(/[٠-٩]/g, (d) => "٠١٢٣٤٥٦٧٨٩".indexOf(d)).replace(/[۰-۹]/g, (d) => "۰۱۲۳۴۵۶۷۸۹".indexOf(d)).replace(/\D/g, "");
TM.plateLatin = (letters, digits) => [[...(letters || "")].filter((c) => PLATE[c]).slice(0, 3).map((c) => PLATE[c]).join(""), TM.westernDigits(digits).slice(0, 4)].filter(Boolean).join(" ");
TM.plateAr = (letters, digits) => [[...(letters || "")].filter((c) => PLATE[c]).slice(0, 3).join(" "), TM.westernDigits(digits).slice(0, 4)].filter(Boolean).join(" ");
TM.plateBadge = (letters, digits) => `<span class="row gap8" dir="ltr" style="display:inline-flex;border:1.5px solid var(--ink);border-radius:8px;padding:3px 10px;font-weight:700;gap:10px;background:var(--surface)"><span class="num">${TM.esc(TM.westernDigits(digits).slice(0, 4) || "----")}</span><span style="width:1px;align-self:stretch;background:var(--ink)"></span><span>${TM.esc([...(letters || "")].filter((c) => PLATE[c]).join(" ") || "- - -")}</span></span>`;
TM.normalizeMobile = (raw) => {
  const d = TM.westernDigits(raw); let l9 = null;
  if (d.startsWith("966") && d.length === 12 && d[3] === "5") l9 = d.slice(3); else if (d.startsWith("05") && d.length === 10) l9 = d.slice(1); else if (d.startsWith("5") && d.length === 9) l9 = d;
  return l9 ? `+966 ${l9.slice(0, 2)} ${l9.slice(2, 5)} ${l9.slice(5)}` : null;
};
TM.validMobile = (r) => !r || !!TM.normalizeMobile(r);
TM.validId = (r) => { if (!r) return true; const d = TM.westernDigits(r); return d.length === 10 && (d[0] === "1" || d[0] === "2"); };
TM.maskId = (r) => { const d = TM.westernDigits(r); return d.length <= 4 ? d : "•".repeat(d.length - 4) + d.slice(-4); };
TM.INSURERS = [["tawuniya", "التعاونية", "Tawuniya"], ["bupa", "بوبا العربية", "Bupa Arabia"], ["medgulf", "ميدغلف", "Medgulf"], ["rajhi", "الراجحي تكافل", "Al Rajhi Takaful"], ["walaa", "ولاء", "Walaa"], ["malath", "ملاذ", "Malath"], ["saico", "سايكو", "SAICO"], ["allianz", "أليانز السعودي الفرنسي", "Allianz Saudi Fransi"], ["axa", "أكسا التعاونية", "AXA Cooperative"], ["gig", "مجموعة الخليج للتأمين", "Gulf Insurance Group"], ["arabian_shield", "الدرع العربي", "Arabian Shield"], ["salama", "سلامة", "Salama"], ["buruj", "بروج", "Buruj"], ["amana", "أمانة", "Amana"], ["enaya", "عناية السعودية", "Saudi Enaya"], ["uca", "المتحدة للتأمين التعاوني", "United Cooperative Assurance"]];
TM.insurerName = (id) => { const i = TM.INSURERS.find((x) => x[0] === id); return i ? TM.L(i[1], i[2]) : ""; };
TM.ROADS = [["city", "شارع داخل المدينة", "City street"], ["highway", "طريق سريع", "Highway"], ["parking", "موقف", "Parking"], ["roundabout", "دوّار", "Roundabout"], ["intersection", "تقاطع", "Intersection"]];
TM.EMERGENCY = [["911", "الطوارئ الموحد 911", "Unified emergency 911"], ["997", "الهلال الأحمر 997", "Red Crescent 997"], ["998", "الدفاع المدني 998", "Civil Defense 998"], ["993", "المرور 993", "Traffic police 993"], ["920000560", "نجم 920000560", "Najm 920000560"]];

/* ---------- hashing ---------- */
TM.sha256 = async (data) => {
  const buf = typeof data === "string" ? new TextEncoder().encode(data) : data instanceof ArrayBuffer ? data : await data.arrayBuffer();
  const h = await crypto.subtle.digest("SHA-256", buf); return [...new Uint8Array(h)].map((b) => b.toString(16).padStart(2, "0")).join("");
};
TM.manifestRoot = async (caseId, items) => TM.sha256(["tammat-manifest-v1", caseId, ...[...items].sort((a, b) => (a.id < b.id ? -1 : 1)).map((i) => `${i.id}|${i.kind}|${i.sha}|${i.bytes}`)].join("\n"));
TM.fp = (hex) => [0, 4, 8, 12].map((i) => (hex || "").slice(i, i + 4)).join(" ");
TM.thumb = (blob, max = 360) => new Promise((res) => {
  const url = URL.createObjectURL(blob); const img = new Image();
  img.onload = () => { const s = Math.min(1, max / Math.max(img.width, img.height)); const c = document.createElement("canvas"); c.width = Math.round(img.width * s); c.height = Math.round(img.height * s); c.getContext("2d").drawImage(img, 0, 0, c.width, c.height); URL.revokeObjectURL(url); res(c.toDataURL("image/jpeg", 0.72)); };
  img.onerror = () => { URL.revokeObjectURL(url); res(null); }; img.src = url;
});

/* ---------- people & places (demo directory) ---------- */
TM.TEAM = [
  { id: "as-1", name: ["م. فيصل الدوسري", "Eng. Faisal Al-Dossari"], role: "assessor", region: ["الرياض", "Riyadh"], lic: "SAMA-AS-2219" },
  { id: "as-2", name: ["م. خالد الحربي", "Eng. Khalid Alharbi"], role: "assessor", region: ["الرياض", "Riyadh"], lic: "SAMA-AS-1874" },
  { id: "as-3", name: ["م. ريم العنزي", "Eng. Reem Alanazi"], role: "assessor", region: ["جدة", "Jeddah"], lic: "SAMA-AS-3021" },
  { id: "aj-1", name: ["أ. هند السبيعي", "Hind Alsubaie"], role: "adjuster", region: ["الرياض", "Riyadh"], lic: "TW-ADJ-118" },
  { id: "op-1", name: ["أ. ماجد الشمري", "Majed Alshammari"], role: "operations", region: ["الرياض", "Riyadh"], lic: "OPS-07" },
];
TM.WORKSHOPS = [
  { id: "ws-1", name: ["مركز عبداللطيف جميل للصيانة", "Abdul Latif Jameel Service Centre"], tag: "agency", km: 4.2, days: 6, rating: 4.8, area: ["طريق الملك فهد، الرياض", "King Fahd Rd, Riyadh"] },
  { id: "ws-2", name: ["ورشة النخبة للسمكرة والدهان", "Al Nukhba Body & Paint"], tag: "independent", km: 2.7, days: 5, rating: 4.6, area: ["حي العليا، الرياض", "Al Olaya, Riyadh"] },
  { id: "ws-3", name: ["مركز الجزيرة لإصلاح المركبات", "Al Jazeera Vehicle Repair"], tag: "independent", km: 7.9, days: 4, rating: 4.4, area: ["حي الملز، الرياض", "Al Malaz, Riyadh"] },
];
TM.person = (id) => TM.TEAM.find((p) => p.id === id);
/* Certified workshop directory (workshops.json, built by apps/android/tools/workshops/build.py). */
TM.WS = { list: null, ins: {}, svc: {}, byId: {}, p: null };
TM.loadWorkshops = () => TM.WS.p || (TM.WS.p = fetch("workshops.json").then((r) => r.json()).then((d) => {
  TM.WS.list = d.workshops; TM.WS.ins = d.insurers || {}; TM.WS.svc = d.services || {};
  TM.WS.byId = Object.fromEntries(d.workshops.map((w) => [w.id, w])); return TM.WS;
}).catch(() => { TM.WS.p = null; return null; }));
const wsNames = () => { try { return JSON.parse(TM.ls.get("tm.wsnames", "{}")) || {}; } catch (e) { return {}; } };
/* A chosen directory workshop is remembered by name, so the case and the admin portal can show it. */
TM.rememberShop = (w) => {
  const m = wsNames();
  m[w.id] = { name: [w.name, w.name], area: [[w.district?.ar, w.city.ar].filter(Boolean).join("، "), [w.district?.en, w.city.en].filter(Boolean).join(", ")] };
  TM.ls.set("tm.wsnames", JSON.stringify(m));
};
TM.shop = (id) => TM.WORKSHOPS.find((w) => w.id === id) || wsNames()[id] || (id ? { name: ["ورشة معتمدة", "Certified workshop"], area: ["", ""] } : undefined);

/* ---------- local data store shared by the driver app and the administration portal ---------- */
const KEY = "tm.db.v3";
const subs = new Set();
const minus = (mins) => new Date(Date.now() - mins * 60000).toISOString();
function ev(caseId, name, role, at, extra = {}) { return { id: TM.uid("ev"), caseId, ev: name, role, at, truth: ROLE_TRUTH[role], ...extra }; }
function seed() {
  const D = 1440;
  const cases = [
    { id: "case-0142", ref: "TM-2026-0142", driverId: "drv-001", vehicleId: "veh-1", state: "assigned", createdAt: minus(2 * D + 300), updatedAt: minus(14), assessorId: "as-1", priority: "normal",
      title: { ar: "حادث مروري — طريق الملك فهد", en: "Road incident — King Fahd Road" }, location: { ar: "طريق الملك فهد، مخرج 5، الرياض", en: "King Fahd Road, Exit 5, Riyadh" },
      details: { when: minus(2 * D + 320), road: "highway", other: { involved: true, letters: "سنر", digits: "4471", make: "Hyundai", model: "Elantra", color: "white", insurer: "walaa", name: "", hitAndRun: false }, statement: { ar: "كنت متوقفًا عند الإشارة وصدمتني السيارة الأخرى من الجهة الأمامية اليمنى.", en: "I was stopped at the light when the other car hit my front-right corner." }, passengers: 1, najm: "NJM-2026-88412" } },
    { id: "case-0098", ref: "TM-2026-0098", driverId: "drv-001", vehicleId: "veh-1", state: "closed", createdAt: minus(107 * D), updatedAt: minus(89 * D), assessorId: "as-2", workshopId: "ws-1", priority: "normal", repairStage: 6,
      decision: { repair: true, amount: 7850, parts: [["المصد الخلفي", "Rear bumper"], ["الرفرف الخلفي الأيسر", "Rear-left quarter panel"], ["الإضاءة الخلفية", "Tail light"]] },
      title: { ar: "حادث مروري — حي العليا", en: "Road incident — Al Olaya District" }, location: { ar: "شارع التحلية، حي العليا، الرياض", en: "Al Tahlia Street, Al Olaya, Riyadh" }, details: { when: minus(107 * D + 60), road: "city" } },
    { id: "case-0151", ref: "TM-2026-0151", driverId: "drv-002", vehicleId: "veh-x2", state: "submitted", createdAt: minus(41), updatedAt: minus(41), priority: "high",
      driver: { name: ["سارة القحطاني", "Sara Alqahtani"], phone: "0551209483" }, vehicle: { make: "Kia", model: "Sportage", year: 2023, color: "silver", letters: "دلك", digits: "2290" },
      title: { ar: "حادث عند تقاطع — طريق العروبة", en: "Intersection incident — Al Urubah Rd" }, location: { ar: "تقاطع العروبة مع العليا، الرياض", en: "Al Urubah × Olaya junction, Riyadh" }, details: { when: minus(55), road: "intersection", injuries: false } },
    { id: "case-0149", ref: "TM-2026-0149", driverId: "drv-003", vehicleId: "veh-x3", state: "reviewed", createdAt: minus(3 * D), updatedAt: minus(180), assessorId: "as-2", priority: "normal",
      driver: { name: ["محمد الغامدي", "Mohammed Alghamdi"], phone: "0508831274" }, vehicle: { make: "Toyota", model: "Land Cruiser", year: 2022, color: "white", letters: "ححط", digits: "8812" },
      dossier: { amount: 14200, parts: [["الصدام الأمامي", "Front bumper"], ["الشبك الأمامي", "Front grille"], ["حساس الرادار", "Radar sensor"]], note: { ar: "الضرر أمامي متوسط، لا أضرار هيكلية.", en: "Moderate front damage, no structural damage." } },
      title: { ar: "اصطدام خلفي — الدائري الشمالي", en: "Rear-end collision — Northern Ring Rd" }, location: { ar: "الدائري الشمالي، مخرج 7، الرياض", en: "Northern Ring Rd, Exit 7, Riyadh" }, details: { when: minus(3 * D + 30), road: "highway" } },
    { id: "case-0127", ref: "TM-2026-0127", driverId: "drv-004", vehicleId: "veh-x4", state: "inRepair", createdAt: minus(12 * D), updatedAt: minus(20 * 60), assessorId: "as-3", workshopId: "ws-2", repairStage: 3, priority: "normal",
      decision: { repair: true, amount: 5400, parts: [["الباب الأمامي الأيسر", "Front-left door"], ["المرآة الجانبية", "Side mirror"]] },
      driver: { name: ["نورة الشهري", "Noura Alshehri"], phone: "0532204871" }, vehicle: { make: "Hyundai", model: "Tucson", year: 2024, color: "navy", letters: "مقص", digits: "5137" },
      title: { ar: "خدش جانبي — موقف مجمع", en: "Side scrape — mall parking" }, location: { ar: "موقف الرياض بارك، الرياض", en: "Riyadh Park parking, Riyadh" }, details: { when: minus(12 * D + 90), road: "parking" } },
  ];
  const events = [
    ev("case-0142", "submit", "driver", minus(2 * D + 300)), ev("case-0142", "assign", "operations", minus(2 * D + 240), { actor: "op-1", note: "as-1" }),
    ...["submit:driver", "assign:system", "signDossier:assessor", "decide:adjuster", "startRepair:workshop", "finishRepair:workshop", "approveRepair:driver", "close:operations"].map((s, i) => { const [n, r] = s.split(":"); return ev("case-0098", n, r, minus((107 - i * 2.4) * D)); }),
    ev("case-0151", "submit", "driver", minus(41)),
    ev("case-0149", "submit", "driver", minus(3 * D)), ev("case-0149", "assign", "operations", minus(3 * D - 50)), ev("case-0149", "signDossier", "assessor", minus(180)),
    ...["submit:driver", "assign:operations", "signDossier:assessor", "decide:adjuster", "startRepair:workshop"].map((s, i) => { const [n, r] = s.split(":"); return ev("case-0127", n, r, minus((12 - i * 2.5) * D)); }),
  ];
  const evd = (caseId, kind, shot, label, seedStr, at, truth = "reported", damage = false) => ({ id: TM.uid("evd"), caseId, kind, shot, label, seedStr, sha: "", tsha: "", bytes: 1400000 + Math.round(Math.random() * 1.2e6), at, truth, damage, thumb: null });
  const evidence = [
    evd("case-0142", "photo", "frontRight", null, "seed-0142-front-right", minus(2 * D + 310), "reported", true),
    evd("case-0142", "photo", "front", null, "seed-0142-front", minus(2 * D + 309)), evd("case-0142", "photo", "right", null, "seed-0142-right", minus(2 * D + 308)),
    evd("case-0142", "photo", "plate", null, "seed-0142-plate", minus(2 * D + 306)), evd("case-0142", "photo", "otherPlate", null, "seed-0142-otherplate", minus(2 * D + 305)),
    evd("case-0142", "statement", null, ["إفادة السائق المكتوبة", "Driver written statement"], "seed-0142-statement", minus(2 * D + 302)),
    evd("case-0098", "document", null, ["وثيقة قرار نجم", "Najm decision document"], "seed-0098-najm", minus(102 * D), "official"),
    evd("case-0098", "photo", "rearLeft", null, "seed-0098-rear-left", minus(107 * D), "reviewed", true),
    evd("case-0151", "photo", "front", null, "seed-0151-front", minus(43), "reported", true), evd("case-0151", "photo", "scene", null, "seed-0151-scene", minus(42)),
    evd("case-0149", "photo", "front", null, "seed-0149-front", minus(3 * D + 10), "reviewed", true), evd("case-0149", "photo", "damage", null, "seed-0149-damage", minus(3 * D + 9), "reviewed", true),
    evd("case-0127", "photo", "left", null, "seed-0127-left", minus(12 * D), "reviewed", true),
  ];
  return {
    v: 3,
    driver: { id: "drv-001", name: ["عبدالله العتيبي", "Abdullah Alotaibi"], phone: "0504821930", insurer: "tawuniya", policy: "TW-2026-884210", policyType: ["شامل", "Comprehensive"], validUntil: "2027-03-31" },
    vehicles: [{ id: "veh-1", make: ["تويوتا", "Toyota"], model: ["كامري", "Camry"], year: 2024, color: "black", letters: "أبح", digits: "1234", vin: "4T1BZ1HK7RU104928", selected: true }],
    cases, events, evidence,
    messages: [{ id: "m1", caseId: "case-0142", from: "assessor", body: "مرحبًا، تم استلام بلاغك ويجري فحص الصور. يمكنك مراسلتي هنا عند أي استفسار.", at: minus(2 * D + 230) }],
    notifications: [
      { id: "n1", caseId: "case-0142", title: ["عُيّن مقيّم لحالتك", "Assessor assigned to your case"], body: ["البلاغ TM-2026-0142 قيد المراجعة الآن من مقيّم مرخّص.", "Case TM-2026-0142 is now with a licensed assessor."], at: minus(2 * D + 240), unread: true },
      { id: "n2", caseId: null, title: ["وثيقة التأمين سارية", "Insurance policy active"], body: ["وثيقة التعاونية TW-2026-884210 سارية حتى 2027-03-31.", "Tawuniya policy TW-2026-884210 is valid until 2027-03-31."], at: minus(9 * D), unread: false },
    ],
    adminFeed: [],
  };
}
async function hashSeeds(db) {
  let changed = false;
  for (const e of db.evidence) if (!e.sha && e.seedStr) { e.sha = await TM.sha256(e.seedStr); e.tsha = e.sha; changed = true; }
  for (const c of db.cases) if (!c.manifestRoot) { c.manifestRoot = await TM.manifestRoot(c.id, db.evidence.filter((e) => e.caseId === c.id)); changed = true; }
  if (changed) TM.save();
}
TM.db = null;
TM.load = () => { try { TM.db = JSON.parse(ls.get(KEY, "null")); } catch (e) { TM.db = null; } if (!TM.db || TM.db.v !== 3) { TM.db = seed(); TM.save(); } TM.ready = hashSeeds(TM.db); return TM.db; };
TM.save = () => { if (!ls.set(KEY, JSON.stringify(TM.db))) { /* storage full: drop the oldest thumbnails so the record itself survives */ TM.db.evidence.forEach((e, i) => { if (i < TM.db.evidence.length / 2) e.thumb = null; }); ls.set(KEY, JSON.stringify(TM.db)); } subs.forEach((f) => f("local")); };
TM.reset = async () => { ls.del(KEY); ls.del("tm.draft"); TM.load(); await TM.ready; subs.forEach((f) => f("reset")); };
TM.on = (fn) => subs.add(fn);
window.addEventListener("storage", (e) => { if (e.key === KEY && e.newValue) { try { TM.db = JSON.parse(e.newValue); subs.forEach((f) => f("remote")); } catch (er) {} } });
TM.case = (id) => TM.db.cases.find((c) => c.id === id);
TM.caseEvents = (id) => TM.db.events.filter((e) => e.caseId === id).sort((a, b) => (a.at < b.at ? -1 : 1));
TM.caseEvidence = (id) => TM.db.evidence.filter((e) => e.caseId === id);
TM.vehicle = (c) => (c.vehicle ? { make: [c.vehicle.make, c.vehicle.make], model: [c.vehicle.model, c.vehicle.model], year: c.vehicle.year, color: c.vehicle.color, letters: c.vehicle.letters, digits: c.vehicle.digits } : TM.db.vehicles.find((v) => v.id === c.vehicleId) || TM.db.vehicles[0]);
TM.driverOf = (c) => (c.driver ? c.driver : { name: TM.db.driver.name, phone: TM.db.driver.phone });
TM.notify = (caseId, title, body) => TM.db.notifications.unshift({ id: TM.uid("n"), caseId, title, body, at: TM.nowISO(), unread: true });
/* Apply one lifecycle event. Throws on an illegal transition, exactly like CaseMachine.next. */
TM.act = (caseId, name, role, opts = {}) => {
  const c = TM.case(caseId); const to = TM.next(c.state, name, role, opts);
  c.state = to; c.updatedAt = TM.nowISO(); if (opts.patch) Object.assign(c, opts.patch);
  TM.db.events.push(ev(caseId, name, role, c.updatedAt, { actor: opts.actor || null, note: opts.note || null }));
  const N = {
    assign: [["عُيّن مقيّم لحالتك", "An assessor was assigned"], ["مقيّم مرخّص يراجع صورك الآن. لا يلزمك شيء.", "A licensed assessor is reviewing your photos. Nothing needed from you."]],
    requestInfo: [["المقيّم يحتاج صورًا إضافية", "The assessor needs more photos"], ["افتح الحالة وصوّر اللقطات المطلوبة.", "Open the case and take the requested shots."]],
    signDossier: [["اكتمل تقييم الأضرار", "Damage assessment complete"], ["الملف الآن لدى شركة التأمين لإصدار القرار.", "The file is with your insurer for a decision."]],
    decide: [["صدر قرار التأمين", "Insurance decision issued"], ["اختر ورشة معتمدة لبدء الإصلاح.", "Choose an approved workshop to start repair."]],
    startRepair: [["استلمت الورشة سيارتك", "The workshop received your car"], ["تابع مراحل الإصلاح من الحالة.", "Follow the repair stages in the case."]],
    finishRepair: [["سيارتك جاهزة للمعاينة", "Your car is ready to inspect"], ["قارن صور قبل وبعد ثم وافق على الاستلام.", "Compare before and after, then approve collection."]],
    close: [["أُغلقت المطالبة", "Claim closed"], ["حُفظت جميع السجلات الرسمية.", "All official records are stored."]],
  }[name === "decide" && to === "infoRequested" ? "requestInfo" : name];
  if (N && c.driverId === TM.db.driver.id) TM.notify(caseId, N[0], N[1]);
  TM.save(); return c;
};
TM.needsDriver = (c) => c.state === "infoRequested" || c.state === "awaitingApproval" || (c.state === "decided" && !c.workshopId);
TM.nextStepText = (c) => ({
  draft: ["أكمل الصور والتفاصيل ثم أرسل.", "Finish the photos and details, then submit."],
  submitted: ["فريق العمليات يعيّن مقيّمًا مرخّصًا. لا يلزمك شيء الآن.", "Operations is assigning a licensed assessor. Nothing needed from you now."],
  assigned: ["المقيّم يراجع صورك وأدلتك. لا يلزمك شيء الآن.", "The assessor is reviewing your photos and evidence. Nothing needed from you now."],
  infoRequested: ["صوّر اللقطات الإضافية التي طلبها المقيّم.", "Take the extra photos the assessor requested."],
  reviewed: ["شركة التأمين تصدر قرار المطالبة.", "Your insurer is issuing the claim decision."],
  decided: [c.workshopId ? "الورشة ستستلم سيارتك قريبًا." : "اختر ورشة معتمدة لبدء الإصلاح.", c.workshopId ? "The workshop will receive your car shortly." : "Choose an approved workshop to start repair."],
  inRepair: ["الورشة تنفّذ مراحل الإصلاح وتنشر الصور.", "The workshop is working through the repair stages."],
  awaitingApproval: ["قارن صور قبل وبعد ثم وافق على الاستلام.", "Compare before and after photos, then approve collection."],
  handedOver: ["العمليات تغلق الحالة المكتملة.", "Operations is closing the completed case."],
  closed: ["أُغلقت الحالة وحُفظت كل السجلات الرسمية.", "Case closed with all official records stored."],
  withdrawn: ["سُحب البلاغ.", "Report withdrawn."],
}[c.state]);

/* ---------- shared UI helpers ---------- */
TM.toast = (msg, icon = "check") => { document.querySelectorAll(".toast").forEach((t) => t.remove()); const d = document.createElement("div"); d.className = "toast"; d.setAttribute("role", "status"); d.innerHTML = TM.icon(icon) + `<span>${TM.esc(msg)}</span>`; document.body.appendChild(d); setTimeout(() => d.remove(), 2200); };
TM.sheet = (html, bind) => {
  const bg = document.createElement("div"); bg.className = "sheet-bg";
  bg.innerHTML = `<div class="sheet" role="dialog" aria-modal="true"><div class="grab"></div>${html}</div>`;
  const close = () => { bg.remove(); document.removeEventListener("keydown", esc); };
  const esc = (e) => { if (e.key === "Escape") close(); };
  bg.addEventListener("click", (e) => { if (e.target === bg || e.target.closest("[data-close]")) close(); });
  document.addEventListener("keydown", esc); document.body.appendChild(bg); bind?.(bg.querySelector(".sheet"), close);
  setTimeout(() => bg.querySelector("input,button:not([data-close])")?.focus({ preventScroll: true }), 60); return close;
};
TM.vib = (ms = 10) => navigator.vibrate && navigator.vibrate(ms);
TM.splash = (sub) => {
  const s = document.getElementById("splash"); if (!s) return;
  s.innerHTML = `<div class="mark"><svg class="outline" viewBox="-4 6 108 32" dir="ltr" aria-hidden="true"><path d="M2 28.5 C2 24 3.5 22 8 21 L27 19.2 C33 13 39 10.3 47 10 L64 10.2 C71 10.6 76 13.5 82 18.4 L94 20.6 C98 21.5 99.5 23.8 99.5 27 L99.5 30.5 C99.5 32 98.6 33 97 33 L87.5 33 M69.5 33 L30.5 33 M12.5 33 L4.5 33 C3 33 2 32 2 30.5 Z"/><path d="M30 19.3 C35 14 40 11.6 47.5 11.3 L63.5 11.5 C69.5 12 73.5 14.5 78.5 18.8 Z"/><circle cx="21.5" cy="33" r="7.4"/><circle cx="78.5" cy="33" r="7.4"/></svg><div class="word">${TM.L("تمت", "Tammat")}</div><div class="sub">${TM.esc(sub)}</div><div class="loader-line"></div></div>`;
  return () => { s.classList.add("out"); setTimeout(() => s.remove(), 500); };
};
/* Make the page installable: a PNG home-screen icon drawn at runtime (iOS needs PNG), plus offline caching where allowed. */
TM.pwa = (bg = "#121316") => {
  try {
    const c = document.createElement("canvas"); c.width = c.height = 180; const x = c.getContext("2d");
    x.fillStyle = bg; x.fillRect(0, 0, 180, 180); x.fillStyle = "#fff"; x.textAlign = "center"; x.textBaseline = "middle"; x.font = "700 64px 'IBM Plex Sans Arabic', sans-serif"; x.fillText("تمت", 90, 84);
    x.strokeStyle = "#2FBF71"; x.lineWidth = 6; x.lineCap = "round"; x.beginPath(); x.moveTo(62, 128); x.lineTo(118, 128); x.stroke();
    const l = document.createElement("link"); l.rel = "apple-touch-icon"; l.href = c.toDataURL("image/png"); document.head.appendChild(l);
  } catch (e) {}
  if ("serviceWorker" in navigator && location.protocol === "https:") navigator.serviceWorker.register("sw.js").catch(() => {});
};

TM.applyLang(); TM.applyTheme();
})();
