// Tammat evaluator service: receives driver submissions and pushes them live to the
// evaluation-centre portal. No dependencies; Node 22+.
//
//   Driver app (open):     POST /api/cases                  report JSON (upsert, idempotent)
//                          PUT  /api/cases/:id/photos/:shot  raw JPEG, one per shot
//   Portal (access code):  POST /api/session {code}          sets an HttpOnly cookie
//                          GET  /api/stream                  Server-Sent Events: case / photo / update
//                          GET  /api/cases, /api/cases/:id, /api/cases/:id/photos/:shot
//                          PATCH /api/cases/:id              status + evaluation (merged)
//                          POST /api/cases/:id/messages      {to, text}
//   Insurer (access code):  POST /api/session {code, role:"insurer"}
//                          GET  /api/claims                  claim summaries
//                          PATCH /api/claims/:id             {status, liability, coverage, assignee}
//                          POST /api/claims/:id/quotes       quotation, sent to the driver
//                          POST /api/claims/:id/messages     {text} to the driver
//   Driver (upload token):  GET  /api/cases/:id/driver        status, claim and messages for the driver
//                          POST /api/cases/:id/decision      {quoteId, decision: approve|decline, note}
//                          POST /api/cases/:id/driver-messages {text}
//                          POST /api/cases/:id/tow           {pickup, dropoff} ask for a tow truck
//   Tow operator (code):    GET  /api/tow                     open and own jobs
//                          POST /api/tow/:id                 {action, operator, eta}
//                          POST /api/tow/:id/position        {lat, lng, heading, eta}
//   Workshop, parts supplier and the insurer's repair approval: see repair.js.
import http from "node:http";
import fs from "node:fs";
import fsp from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { assist } from "./assist.js";
import { vehicles } from "./vehicles.js";
import { najm } from "./najm.js";
import { repair } from "./repair.js";

const safeDecode = (s) => { try { return decodeURIComponent(s); } catch { return "\u0000"; } }; // a bad %-sequence fails validation downstream
const ROOT = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.env.PORT || 8080);
const DATA = process.env.DATA_DIR || path.join(ROOT, "data");
const PUBLIC = path.join(ROOT, "public");
const EVAL_CODE = process.env.EVAL_CODE || "";
const INSURER_CODE = process.env.INSURER_CODE || "";
const INSURER_PUBLIC = path.join(ROOT, "insurer");
const TOW_CODE = process.env.TOW_CODE || "";
const TOW_PUBLIC = path.join(ROOT, "tow");
const NAJM_CODE = process.env.NAJM_CODE || "";
const NAJM_PUBLIC = path.join(ROOT, "najm");
const WORKSHOP_PUBLIC = path.join(ROOT, "workshop");
const SUPPLIER_PUBLIC = path.join(ROOT, "supplier");
const PARTNER_ROLES = ["workshop", "supplier"];
// Where a towed car goes when no workshop has been chosen yet: the evaluation centre (Riyadh).
const CENTRE_SITE = { kind: "centre", name: "مركز تمّت للتقييم", nameEn: "Tammat evaluation centre", lat: 24.7743, lng: 46.7386 };
// The tow job, step by step. "cancelled" can follow any step before loading.
const TOW_STEPS = ["requested", "accepted", "en_route", "at_pickup", "loaded", "delivering", "delivered"];
const MAX_JSON = 1_000_000;
const MAX_PHOTO = 12_000_000;
const ID_RE = /^[A-Za-z0-9_-]{4,80}$/;
const STATUSES = ["new", "arrived", "evaluating", "awaiting_parts", "quoted", "report_issued", "closed"];
// The insurer's view of the same case. "approved" and "declined" are the driver's answer to a quotation.
const CLAIM_STATUSES = ["received", "reviewing", "info_requested", "quoted", "approved", "declined", "authorized", "settled", "closed"];
const VAT = 0.15;

if (!EVAL_CODE) console.warn("EVAL_CODE is not set: the portal cannot be opened.");
if (!INSURER_CODE) console.warn("INSURER_CODE is not set: the insurer portal cannot be opened.");
fs.mkdirSync(path.join(DATA, "cases"), { recursive: true });

// ---------- storage (one folder per case; writes serialised per case) ----------
const cache = new Map();
const locks = new Map();
const caseDir = (id) => path.join(DATA, "cases", id);
const nowIso = () => new Date().toISOString();

async function loadAll() {
  for (const id of await fsp.readdir(path.join(DATA, "cases"))) {
    try { cache.set(id, JSON.parse(await fsp.readFile(path.join(caseDir(id), "case.json"), "utf8"))); } catch {}
  }
}
function withLock(id, fn) {
  const prev = locks.get(id) || Promise.resolve();
  const next = prev.then(fn, fn);
  locks.set(id, next.catch(() => {}));
  return next;
}
async function save(c) {
  await fsp.mkdir(path.join(caseDir(c.id), "photos"), { recursive: true });
  const tmp = path.join(caseDir(c.id), "case.json.tmp");
  await fsp.writeFile(tmp, JSON.stringify(c, null, 1));
  await fsp.rename(tmp, path.join(caseDir(c.id), "case.json"));
  cache.set(c.id, c);
}

// ---------- live push ----------
const clients = new Set();
// A stream is only as good as its session: once the session is gone or expired, the stream is closed.
function liveStream(res) {
  const s = sessions.get(res.tmSid);
  if (s && s.exp > Date.now()) return true;
  clients.delete(res); try { res.end(); } catch {}
  return false;
}
function broadcast(type, payload) {
  const msg = `event: ${type}\ndata: ${JSON.stringify(payload)}\n\n`;
  // Tow operators get tow jobs only, never claim or evaluation details.
  // Workshops and parts suppliers get their own events only (repair.js), never other cases.
  for (const res of clients) if (liveStream(res) && !["tow", ...PARTNER_ROLES].includes(res.tmRole)) res.write(msg); // tow operators get pushTow only
}
setInterval(() => { for (const res of clients) res.write(": ping\n\n"); }, 25_000);

// ---------- helpers ----------
const sha256 = (v) => crypto.createHash("sha256").update(v).digest("hex");
const sameHex = (a, b) => typeof a === "string" && typeof b === "string" && a.length === b.length && crypto.timingSafeEqual(Buffer.from(a), Buffer.from(b));

// Evaluator sessions: random, server-side, 12 h, ended on sign-out. Stored as hashes.
const SESSION_MS = 12 * 3600 * 1000;
const sessions = new Map(); // sha256(token) -> { exp, role }
const COOKIE = { evaluator: "tm_eval", insurer: "tm_ins", tow: "tm_tow", najm: "tm_najm", workshop: "tm_ws", supplier: "tm_sup" };
const ROLES = ["insurer", "tow", "najm", ...PARTNER_ROLES];
function sessionToken(req, role) { return new RegExp(`(?:^|;\\s*)${COOKIE[role]}=([a-f0-9]{64})`).exec(req.headers.cookie || "")?.[1] || null; }
function authed(req, role = "evaluator") {
  const tok = sessionToken(req, role);
  if (!tok) return false;
  const s = sessions.get(sha256(tok));
  if (!s || s.exp < Date.now() || s.role !== role) { if (s && s.exp < Date.now()) sessions.delete(sha256(tok)); return false; }
  return true;
}
// The operator id of a tow session: a job belongs to the session that accepted it.
const towOp = (req) => { const tok = sessionToken(req, "tow"); return tok ? sessions.get(sha256(tok))?.op || null : null; };
// One browser may hold several portal sign-ins (all portals share this host). The portal a call is
// for decides which one counts: the resource's own role first, or ?as= on the live stream.
const RESOURCE_ROLE = { repairs: "workshop", rfqs: "supplier", claims: "insurer", partners: "insurer", tow: "tow", accidents: "najm" };
function staff(req, resource) {
  const want = RESOURCE_ROLE[resource] || (resource === "stream" ? new URL(req.url, "http://x").searchParams.get("as") : null);
  if (want && ROLES.includes(want) && authed(req, want)) return want;
  return ["evaluator", ...ROLES].find((r) => authed(req, r)) || null;
}
// The workshop or supplier a partner session belongs to.
const sessOrg = (req, role) => { const tok = sessionToken(req, role); return tok ? sessions.get(sha256(tok)) || null : null; };
setInterval(() => { const n = Date.now(); for (const [k, v] of sessions) if (v.exp < n) sessions.delete(k); for (const r of clients) liveStream(r); }, 600_000);

// Sign-in attempts: 10 per address and 60 overall per 15 minutes. The port is bound to
// 127.0.0.1 and only the Cloudflare tunnel reaches it; Cloudflare sets CF-Connecting-IP itself.
const WINDOW = 900_000;
const attempts = new Map();
let globalAttempts = [];
function tooMany(req) {
  const ip = String(req.headers["cf-connecting-ip"] || req.socket.remoteAddress || "?").slice(0, 64);
  const now = Date.now();
  globalAttempts = globalAttempts.filter((t) => now - t < WINDOW); globalAttempts.push(now);
  const a = (attempts.get(ip) || []).filter((t) => now - t < WINDOW); a.push(now);
  if (attempts.size > 5000) attempts.clear();
  attempts.set(ip, a);
  return a.length > 10 || globalAttempts.length > 60;
}
setInterval(() => { const n = Date.now(); for (const [k, v] of attempts) if (!v.some((t) => n - t < WINDOW)) attempts.delete(k); }, 600_000);

// Each case is owned by the phone that created it: it sends a random upload secret with
// the first report, the server keeps its hash, and every later write must present it.
function uploadOk(req, c, { device = false } = {}) {
  const tok = req.headers["x-upload-token"];
  if (typeof tok !== "string" || tok.length < 32) return false;
  const h = sha256(tok);
  if (sameHex(h, c.uploadTokenHash || "")) return true;
  // A Najm-issued case has no reporting phone; the drivers' phones that opened it hold device keys. Those
  // keys read the claim and answer it (driver sub-routes only): they never add or replace evidence.
  return device && (c.deviceTokenHashes || []).some((d) => sameHex(h, d));
}
function send(res, code, body, headers = {}) {
  const isBuf = Buffer.isBuffer(body);
  res.writeHead(code, {
    "Content-Type": isBuf ? "application/octet-stream" : "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
    ...headers,
  });
  res.end(isBuf ? body : JSON.stringify(body));
}
function readBody(req, limit) {
  return new Promise((resolve, reject) => {
    const chunks = []; let size = 0;
    req.on("data", (c) => { size += c.length; if (size > limit) { reject(Object.assign(new Error("too large"), { code: 413 })); req.destroy(); } else chunks.push(c); });
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}
async function readJson(req) {
  try { return JSON.parse((await readBody(req, MAX_JSON)).toString("utf8")); }
  catch (e) { throw Object.assign(new Error(e.code === 413 ? "too large" : "bad json"), { code: e.code || 400 }); }
}
const str = (v, n = 500) => (typeof v === "string" ? v.slice(0, n) : v == null ? "" : String(v).slice(0, n));

function summary(c) {
  const shots = c.shots || [];
  return {
    id: c.id, reference: c.reference, status: c.status, receivedAt: c.receivedAt, updatedAt: c.updatedAt,
    vehicle: c.vehicle, driverName: c.driver?.name || "", address: c.details?.whenWhere?.address || "",
    photos: shots.filter((s) => s.photo).length, shotsCaptured: shots.filter((s) => s.status === "captured").length,
    damageShots: shots.filter((s) => s.damage).length, arrival: c.arrival?.how || null, total: c.evaluation?.totals?.total ?? null, demo: !!c.demo,
    unread: (c.messages || []).filter((m) => m.from === "driver" && !m.read).length,
  };
}

// On a re-sent report, photos already received keep their received hash and check result.
function mergeShots(prev = [], next = []) {
  const merged = next.map((n) => {
    const p = prev.find((x) => x.id === n.id);
    if (p && p.photo && p.verified) return { ...p };               // verified evidence never changes
    if (p && p.photo) return { ...n, photo: true, receivedSha256: p.receivedSha256, verified: !!n.sha256 && n.sha256 === p.receivedSha256 };
    return n;
  });
  for (const p of prev) if (p.photo && p.verified && !merged.some((m) => m.id === p.id)) merged.push({ ...p });
  return merged;
}
const publicCase = ({ uploadTokenHash, ...c }) => c;

// ---------- claims (the insurer's side of a case) ----------
const num = (v, lo, hi, d = 0) => { const n = Number(v); return Number.isFinite(n) ? Math.min(hi, Math.max(lo, n)) : d; };
const round2 = (n) => Math.round(n * 100) / 100;
function ensureClaim(c) {
  if (!c.claim) c.claim = { status: "received", quotes: [], liability: {}, coverage: {}, assignee: "", messages: [] };
  c.claim.quotes ||= []; c.claim.messages ||= [];
  return c.claim;
}
// Totals are always computed here, never taken from the client.
function buildQuote(b, version) {
  const items = (Array.isArray(b.items) ? b.items : []).slice(0, 60).map((i) => ({
    part: str(i.part, 120).trim(), action: ["replace", "repair", "paint", "check"].includes(i.action) ? i.action : "repair",
    qty: Math.round(num(i.qty, 1, 20, 1)), price: round2(num(i.price, 0, 1_000_000)), hours: round2(num(i.hours, 0, 200)),
  })).filter((i) => i.part);
  if (!items.length) throw Object.assign(new Error("a quotation needs at least one line"), { code: 400 });
  const laborRate = round2(num(b.laborRate, 0, 5000, 180));
  const parts = round2(items.reduce((a, i) => a + i.qty * i.price, 0));
  const labor = round2(items.reduce((a, i) => a + i.hours, 0) * laborRate);
  const subtotal = round2(parts + labor), vat = round2(subtotal * VAT), total = round2(subtotal + vat);
  const deductible = round2(Math.min(total, num(b.deductible, 0, 100_000, 0)));
  return {
    id: crypto.randomUUID(), version, items, laborRate,
    workshop: { id: str(b.workshop?.id, 40), name: str(b.workshop?.name, 160), city: str(b.workshop?.city, 80) },
    note: str(b.note, 1000), validDays: Math.round(num(b.validDays, 1, 60, 14)),
    totals: { parts, labor, subtotal, vat, total, deductible, insurerPays: round2(total - deductible), customerPays: deductible },
    status: "sent", sentAt: nowIso(), by: str(b.by, 80) || "insurer",
  };
}
function claimSummary(c) {
  const cl = ensureClaim(c), q = cl.quotes.at(-1);
  return {
    id: c.id, reference: c.reference, receivedAt: c.receivedAt, updatedAt: c.updatedAt, demo: !!c.demo,
    claimStatus: cl.status, assignee: cl.assignee || "", evaluationStatus: c.status,
    driverName: c.driver?.name || "", vehicle: c.vehicle, address: c.details?.whenWhere?.address || "",
    photos: (c.shots || []).filter((s) => s.photo).length, damageShots: (c.shots || []).filter((s) => s.damage).length,
    quote: q ? { version: q.version, status: q.status, total: q.totals.total, insurerPays: q.totals.insurerPays } : null,
    estimate: c.evaluation?.totals?.total ?? null, najmRef: cl.liability?.najmRef || "",
    unread: cl.messages.filter((m) => m.from === "driver" && !m.read).length,
    repair: R.repairSummary(c),
  };
}
// What the driver's phone may see: no internal notes, no other staff data.
function driverView(c) {
  const cl = ensureClaim(c);
  return {
    id: c.id, reference: c.reference, evaluationStatus: c.status, claimStatus: cl.status, updatedAt: c.updatedAt,
    liability: { najmRef: cl.liability?.najmRef || "", ratio: cl.liability?.ratio ?? null },
    quotes: cl.quotes.map(({ by, ...q }) => q),
    messages: cl.messages.map(({ read, ...m }) => m),
    tow: towView(c, true),
    repair: R.driverRepair(c),
  };
}
const pushClaim = (c, by) => { broadcast("claim", { id: c.id, summary: claimSummary(c), by: str(by, 40) }); };

// ---------- tow (the tow operator's side of a case) ----------
const geo = (v) => {
  const lat = Number(v?.lat), lng = Number(v?.lng);
  return Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180 ? { lat: Math.round(lat * 1e6) / 1e6, lng: Math.round(lng * 1e6) / 1e6 } : null;
};
function towView(c, forDriver) {
  const t = c.tow; if (!t) return null;
  const v = { status: t.status, requestedAt: t.requestedAt, updatedAt: t.updatedAt, pickup: t.pickup, dropoff: t.dropoff, eta: t.eta ?? null, truck: t.truck || null, steps: t.steps || [] };
  // The driver sees who is coming only once a truck accepted; the operator sees the driver's phone only then too.
  if (t.operator && t.status !== "requested") v.operator = { name: t.operator.name, plate: t.operator.plate, phone: t.operator.phone, ...(forDriver ? {} : { company: t.operator.company }) };
  return v;
}
const TOW_ACTIVE = ["accepted", "en_route", "at_pickup", "loaded", "delivering"];
function towSummary(c, op) {
  const t = c.tow, v = c.vehicle || {};
  const car = { make: v.make || "", model: v.model || "", year: v.year || null, color: v.color || "" };
  if (t.status === "requested") return { id: c.id, reference: c.reference, vehicle: car, demo: !!c.demo, status: t.status, requestedAt: t.requestedAt, updatedAt: t.updatedAt, pickup: t.pickup, dropoff: t.dropoff };
  if (!op || t.operator?.sid !== op) return { id: c.id, status: t.status === "cancelled" ? "cancelled" : "taken" };
  return {
    id: c.id, reference: c.reference, vehicle: { ...car, plate: v.plate || "" }, driverName: c.driver?.name || "", demo: !!c.demo,
    driverPhone: TOW_ACTIVE.includes(t.status) ? c.driver?.phone || "" : "", ...towView(c, false),
  };
}
// Each tow operator gets the job as they may see it; other staff get no tow events.
const pushTow = (c, by) => {
  for (const res of clients) if (res.tmRole === "tow" && liveStream(res)) res.write(`event: tow\ndata: ${JSON.stringify({ id: c.id, tow: towSummary(c, res.tmOp), by: str(by, 40) })}\n\n`);
};
const ORPHAN_MS = 20 * 60 * 1000;
setInterval(() => {
  const live = new Set([...sessions.values()].filter((v) => v.role === "tow" && v.exp > Date.now()).map((v) => v.op));
  for (const c of cache.values()) {
    const tw = c.tow;
    if (!tw || !["accepted", "en_route"].includes(tw.status) || live.has(tw.operator?.sid)) continue;
    if (Date.now() - Date.parse(tw.updatedAt) < ORPHAN_MS) continue;
    withLock(c.id, async () => {
      const cur = cache.get(c.id), t = nowIso();
      if (!cur.tow || !["accepted", "en_route"].includes(cur.tow.status)) return cur;
      Object.assign(cur.tow, { status: "requested", operator: null, truck: null, eta: null, updatedAt: t });
      cur.tow.steps.push({ status: "requested", at: t, by: "system: operator offline" });
      cur.timeline.push({ at: t, event: "tow:returned", by: "system" });
      await save(cur); pushTow(cur, "system"); return cur;
    }).catch(() => {});
  }
}, 60_000);
// Certified workshops (the claims desk's copy): a workshop drop-off is resolved here, never taken from the client.
let WORKSHOPS = null;
async function workshopById(wid) {
  if (!WORKSHOPS) { try { const d = JSON.parse(await fsp.readFile(path.join(INSURER_PUBLIC, "workshops.json"), "utf8")); WORKSHOPS = new Map(d.workshops.map((w) => [w.id, w])); } catch { WORKSHOPS = new Map(); } }
  return WORKSHOPS.get(wid) || null;
}

// Builds the stored case from what the driver app sends. Unknown fields are dropped.
function normaliseSubmission(b, existing) {
  const shots = Array.isArray(b.shots) ? b.shots.slice(0, 30).map((s) => ({
    id: str(s.id, 40), index: Number(s.index) || 0, status: ["captured", "skipped", "pending"].includes(s.status) ? s.status : "pending",
    damage: !!s.damage, sha256: str(s.sha256, 64), skipReason: str(s.skipReason, 30),
    photo: !!existing?.shots?.find((x) => x.id === s.id && x.photo),
  })) : [];
  return {
    id: b.id,
    reference: str(b.reference, 40),
    submittedAt: str(b.submittedAt, 40) || nowIso(),
    manifestRoot: str(b.manifestRoot, 64),
    language: b.language === "en" ? "en" : "ar",
    demo: !!b.demo,
    driver: { name: str(b.driver?.name, 120), phone: str(b.driver?.phone, 30) },
    vehicle: {
      make: str(b.vehicle?.make, 60), model: str(b.vehicle?.model, 60), year: Number(b.vehicle?.year) || null,
      color: str(b.vehicle?.color, 40), plate: str(b.vehicle?.plate, 40), vin: str(b.vehicle?.vin, 40),
    },
    details: b.details && typeof b.details === "object" ? JSON.parse(JSON.stringify(b.details).slice(0, 200_000)) : {},
    shots,
  };
}

// ---------- routes ----------
async function api(req, res, parts) {
  const [, , resource, id, sub, shot] = parts; // ["", "api", "cases", id, "photos", shot]
  const m = req.method;

  if (resource === "health") return send(res, 200, { ok: true, cases: cache.size, live: clients.size });

  if (resource === "session" && m === "POST") {
    if (tooMany(req)) return send(res, 429, { error: "too many attempts, wait 15 minutes" });
    const { code, role: wanted, opKey } = await readJson(req);
    const role = ROLES.includes(wanted) ? wanted : "evaluator";
    let acct = null;
    if (PARTNER_ROLES.includes(role)) acct = await R.account(role, code);
    else {
      const want = { insurer: INSURER_CODE, tow: TOW_CODE, najm: NAJM_CODE, evaluator: EVAL_CODE }[role];
      if (want && typeof code === "string" && code.length === want.length && crypto.timingSafeEqual(Buffer.from(code), Buffer.from(want))) acct = {};
    }
    if (!acct) { await new Promise((r) => setTimeout(r, 600)); return send(res, 401, { error: "wrong code" }); }
    const tok = crypto.randomBytes(32).toString("hex");
    sessions.set(sha256(tok), { exp: Date.now() + SESSION_MS, role, op: role === "tow" ? (/^[a-f0-9]{64}$/.test(opKey || "") ? sha256("tow-op:" + opKey) : crypto.randomUUID()) : null, org: acct.org || null, orgName: acct.orgName || "" });
    return send(res, 200, { ok: true, role, org: acct.org || null, orgName: acct.orgName || "" }, { "Set-Cookie": `${COOKIE[role]}=${tok}; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age=${SESSION_MS / 1000}` });
  }
  if (resource === "session" && m === "DELETE") {
    const asked = new URL(req.url, "http://x").searchParams.get("role");
    const role = ROLES.includes(asked) ? asked : "evaluator";
    const tok = sessionToken(req, role); if (tok) sessions.delete(sha256(tok));
    for (const r of clients) liveStream(r); // a signed-out session's streams close now
    return send(res, 200, { ok: true }, { "Set-Cookie": `${COOKIE[role]}=; Path=/; Max-Age=0` });
  }
  if (resource === "session" && m === "GET") {
    const out = Object.fromEntries(["evaluator", ...ROLES].map((r) => [r, authed(req, r)]));
    for (const r of PARTNER_ROLES) if (out[r]) out[r + "Name"] = sessOrg(req, r)?.orgName || "";
    return send(res, 200, out);
  }

  // Camera assistant (vision + voice) for the driver apps: open like the report upload, rate-limited in assist.js.
  if (resource === "assist") return assist(req, res, id, { send, readBody });

  // Drivers find and open the accident Najm issued for their car (open, rate-limited in najm.js).
  if (resource === "najm") return N.route(req, res, parts, null);
  if (!["cases", "stream", "claims", "tow", "vehicles", "accidents", "repairs", "rfqs", "partners"].includes(resource)) return send(res, 404, { error: "not found" });
  if (id && !ID_RE.test(id)) return send(res, 400, { error: "bad id" });

  // Driver side: open, size-capped, idempotent.
  if (resource === "cases" && m === "POST" && !id) {
    const b = await readJson(req);
    if (!b || !ID_RE.test(b.id || "")) return send(res, 400, { error: "bad id" });
    const tok = req.headers["x-upload-token"];
    if (typeof tok !== "string" || tok.length < 32 || tok.length > 128) return send(res, 401, { error: "upload token required" });
    if (!cache.has(b.id) && !/-[0-9a-f]{24,}$/.test(b.id)) return send(res, 400, { error: "case id must end in 24+ random hex characters" });
    const c = await withLock(b.id, async () => {
      const prev = cache.get(b.id);
      if (prev && !uploadOk(req, prev)) throw Object.assign(new Error("not your case"), { code: 403 });
      const base = normaliseSubmission(b, prev);
      const t = nowIso();
      const next = prev
        ? { ...prev, ...base, shots: mergeShots(prev.shots, base.shots), uploadTokenHash: prev.uploadTokenHash, status: prev.status, evaluation: prev.evaluation, messages: prev.messages, timeline: prev.timeline, arrival: prev.arrival, receivedAt: prev.receivedAt, updatedAt: t }
        : { ...base, uploadTokenHash: sha256(tok), status: "new", receivedAt: t, updatedAt: t, evaluation: {}, messages: [], timeline: [{ at: t, event: "received", by: "driver" }],
            claim: { status: "received", quotes: [], liability: {}, coverage: {}, assignee: "", messages: [] } };
      await save(next);
      return next;
    });
    broadcast("case", summary(c)); pushClaim(c, "driver");
    return send(res, 200, { ok: true, id: c.id, status: c.status });
  }
  if (resource === "cases" && sub === "photos" && m === "PUT") {
    if (!/^[A-Za-z0-9_-]{1,40}$/.test(shot || "")) return send(res, 400, { error: "bad shot" });
    if (!cache.has(id)) return send(res, 404, { error: "unknown case" });
    if (!uploadOk(req, cache.get(id))) return send(res, 403, { error: "not your case" });
    const known = cache.get(id).shots.find((x) => x.id === shot);
    if (!known || known.status !== "captured") return send(res, 409, { error: "shot not in the report" });
    if (known.photo && known.verified) return send(res, 409, { error: "photo already received and verified" });
    const buf = await readBody(req, MAX_PHOTO);
    if (buf.length < 4 || buf[0] !== 0xff || buf[1] !== 0xd8) return send(res, 415, { error: "jpeg only" });
    const sha = crypto.createHash("sha256").update(buf).digest("hex");
    const c = await withLock(id, async () => {
      const cur = cache.get(id);
      await fsp.mkdir(path.join(caseDir(id), "photos"), { recursive: true });
      await fsp.writeFile(path.join(caseDir(id), "photos", `${shot}.jpg`), buf);
      const s = cur.shots.find((x) => x.id === shot);
      s.photo = true; s.receivedSha256 = sha; s.verified = !!s.sha256 && s.sha256 === sha;
      cur.timeline.push({ at: nowIso(), event: s.verified ? "photo:verified" : "photo:unverified", by: "driver", shot });
      cur.updatedAt = nowIso();
      await save(cur);
      return cur;
    });
    broadcast("photo", { id, shot, verified: c.shots.find((x) => x.id === shot).verified, summary: summary(c) });
    return send(res, 200, { ok: true, verified: c.shots.find((x) => x.id === shot).verified });
  }

  // Driver: read the claim and answer a quotation, with the case's upload secret.
  if (resource === "cases" && ["driver", "decision", "driver-messages", "tow", "najm"].includes(sub)) {
    const cur0 = cache.get(id);
    if (!cur0) return send(res, 404, { error: "unknown case" });
    if (!uploadOk(req, cur0, { device: true })) return send(res, 403, { error: "not your case" });
    if (sub === "najm" && m === "GET") return N.caseReport(req, res, cur0, shot === "photos" ? parts[6] : null);
    if (sub === "driver" && m === "GET") return send(res, 200, driverView(cur0));
    if (sub === "tow" && m === "POST") {
      const b = await readJson(req);
      const next = await withLock(id, async () => {
        const cur = cache.get(id), t = nowIso();
        if (b.cancel) {
          if (!cur.tow || ["loaded", "delivering", "delivered", "cancelled"].includes(cur.tow.status)) throw Object.assign(new Error("nothing to cancel"), { code: 409 });
          cur.tow.status = "cancelled"; cur.tow.updatedAt = t; cur.tow.steps.push({ status: "cancelled", at: t, by: "driver" });
        } else {
          if (cur.tow && !["delivered", "cancelled"].includes(cur.tow.status)) throw Object.assign(new Error("a tow is already on its way"), { code: 409 });
          const pickup = geo(b.pickup) || geo(cur.details?.whenWhere ? { lat: cur.details.whenWhere.latitude, lng: cur.details.whenWhere.longitude } : null);
          if (!pickup) throw Object.assign(new Error("pickup location needed"), { code: 400 });
          const q = cur.claim?.quotes?.at(-1);
          const shop = b.dropoff?.workshopId && q?.status === "approved" && q.workshop?.id === b.dropoff.workshopId ? await workshopById(q.workshop.id) : null;
          cur.tow = {
            status: "requested", requestedAt: t, updatedAt: t, eta: null, truck: null, operator: null,
            pickup: { ...pickup, address: str(b.pickup?.address, 200) || str(cur.details?.whenWhere?.address, 200) },
            dropoff: shop && geo(shop) ? { kind: "workshop", id: shop.id, name: str(shop.name, 160), ...geo(shop) } : { ...CENTRE_SITE },
            steps: [{ status: "requested", at: t, by: "driver" }],
          };
        }
        cur.timeline.push({ at: t, event: `tow:${cur.tow.status}`, by: "driver" });
        cur.updatedAt = t; await save(cur); return cur;
      });
      pushTow(next, "driver");
      return send(res, 200, driverView(next));
    }
    if (sub === "decision" && m === "POST") {
      const b = await readJson(req);
      const next = await withLock(id, async () => {
        const cur = cache.get(id), cl = ensureClaim(cur), q = cl.quotes.at(-1);
        if (!q || q.id !== b.quoteId) throw Object.assign(new Error("that quotation is no longer current"), { code: 409 });
        if (q.status !== "sent") throw Object.assign(new Error("already answered"), { code: 409 });
        // A late answer must never roll back a claim the insurer already authorized, settled or closed.
        if (cl.status !== "quoted") throw Object.assign(new Error("this quotation is no longer open"), { code: 409 });
        const ok = b.decision === "approve", t = nowIso();
        q.status = ok ? "approved" : "declined"; q.decidedAt = t; q.driverNote = str(b.note, 1000);
        cl.status = ok ? "approved" : "declined";
        cur.timeline.push({ at: t, event: `quote:${q.status}`, by: "driver", version: q.version });
        cur.updatedAt = t; await save(cur); return cur;
      });
      pushClaim(next, "driver");
      return send(res, 200, driverView(next));
    }
    if (sub === "driver-messages" && m === "POST") {
      const b = await readJson(req); const text = str(b.text, 2000).trim();
      if (!text) return send(res, 400, { error: "empty" });
      const next = await withLock(id, async () => {
        const cur = cache.get(id), cl = ensureClaim(cur);
        cl.messages.push({ id: crypto.randomUUID(), from: "driver", text, at: nowIso(), read: false });
        cur.updatedAt = nowIso(); await save(cur); return cur;
      });
      pushClaim(next, "driver");
      return send(res, 200, driverView(next));
    }
    return send(res, 405, { error: "method" });
  }

  const role = staff(req, resource);
  if (!role) return send(res, 401, { error: "sign in" });

  // Vehicle data (NHTSA vPIC): evaluators and the claims desk.
  // Najm officers work on accidents only; nobody else may open the officer routes.
  if (resource === "accidents") return N.route(req, res, parts, role);
  if (role === "najm") return send(res, 403, { error: "Najm officers see accidents only" });
  if (resource === "vehicles") return ["tow", ...PARTNER_ROLES].includes(role) ? send(res, 403, { error: "not for tow operators" }) : vehicles(req, res, id, safeDecode(sub || ""), { send });

  if (resource === "stream") {
    res.writeHead(200, { "Content-Type": "text/event-stream", "Cache-Control": "no-store", Connection: "keep-alive", "X-Accel-Buffering": "no" });
    res.write("retry: 3000\n\n");
    res.tmRole = role; res.tmOp = role === "tow" ? towOp(req) : null; res.tmSid = sha256(sessionToken(req, role));
    res.tmOrg = PARTNER_ROLES.includes(role) ? sessOrg(req, role)?.org || null : null;
    clients.add(res);
    req.on("close", () => clients.delete(res));
    return;
  }

  // Workshops and parts suppliers: their own cases and price requests only (repair.js).
  if (resource === "repairs") { if (role !== "workshop") return send(res, 403, { error: "workshops only" }); const s = sessOrg(req, role); return R.workshop(req, res, id, sub, shot, s.org); }
  if (resource === "rfqs") { if (role !== "supplier") return send(res, 403, { error: "parts suppliers only" }); const s = sessOrg(req, role); return R.supplier(req, res, id, sub, s.org, s.orgName); }
  if (PARTNER_ROLES.includes(role)) return send(res, 403, { error: "not for workshops or suppliers" });
  if (resource === "partners") return role === "insurer" && m === "GET" ? send(res, 200, await R.partners()) : send(res, 403, { error: "insurer only" });

  // Tow operator: open requests, accepting a job, each step, and the truck's live position.
  if (resource === "tow") {
    if (role !== "tow") return send(res, 403, { error: "tow operators only" });
    const op = towOp(req);
    if (!op) return send(res, 401, { error: "sign in" });
    if (!id && m === "GET") {
      const recent = Date.now() - 6 * 3600e3;
      const list = [...cache.values()].filter((c) => c.tow && (c.tow.status === "requested" || (c.tow.operator?.sid === op && c.tow.status !== "cancelled" && (c.tow.status !== "delivered" || Date.parse(c.tow.updatedAt) > recent))))
        .map((c) => towSummary(c, op)).sort((a, b) => (b.requestedAt || "").localeCompare(a.requestedAt || ""));
      return send(res, 200, list);
    }
    if (!cache.get(id)?.tow) return send(res, 404, { error: "no tow on this case" });
    const b = await readJson(req);
    const next = await withLock(id, async () => {
      const cur = cache.get(id), tw = cur.tow, t = nowIso();
      const mine = tw.operator?.sid === op;
      if (sub === "position" && m === "POST") {
        if (!mine) throw Object.assign(new Error("not your job"), { code: 403 });
        const p = geo(b);
        if (!p) throw Object.assign(new Error("bad position"), { code: 400 });
        if (!["accepted", "en_route", "at_pickup", "loaded", "delivering"].includes(tw.status)) throw Object.assign(new Error("job not active"), { code: 409 });
        tw.truck = { ...p, heading: Number.isFinite(Number(b.heading)) ? Math.round(Number(b.heading)) : null, at: t };
        if (b.eta != null && b.eta !== "" && Number.isFinite(Number(b.eta))) tw.eta = Math.max(0, Math.round(Number(b.eta)));
        tw.updatedAt = t;
        return cur; // positions are not written to disk one by one; the next step saves them
      }
      if (sub || m !== "POST") throw Object.assign(new Error("method"), { code: 405 });
      const action = str(b.action, 20);
      if (action !== "accepted" && !mine) throw Object.assign(new Error("not your job"), { code: 403 });
      const at = TOW_STEPS.indexOf(tw.status), to = TOW_STEPS.indexOf(action);
      if (action === "release") {
        if (tw.status !== "accepted") throw Object.assign(new Error("only an accepted job can be released"), { code: 409 });
        tw.status = "requested"; tw.operator = null; tw.truck = null; tw.eta = null;
      } else {
        if (to < 1 || to !== at + 1) throw Object.assign(new Error(`cannot go from ${tw.status} to ${action}`), { code: 409 });
        if (action === "accepted") tw.operator = { sid: op, name: str(b.operator?.name, 80) || "سائق السطحة", plate: str(b.operator?.plate, 30), phone: str(b.operator?.phone, 30), company: str(b.operator?.company, 80) };
        tw.status = action;
        if (b.eta != null && b.eta !== "" && Number.isFinite(Number(b.eta))) tw.eta = Math.max(0, Math.round(Number(b.eta)));
        if (action === "delivered") {
          tw.eta = 0;
          // Delivered to the evaluation centre: the centre's queue shows the car as arrived by tow.
          if (tw.dropoff?.kind === "centre" && !cur.arrival) {
            cur.arrival = { how: "towed", at: t, by: tw.operator?.name || "tow", note: tw.operator?.plate || "" };
            cur.timeline.push({ at: t, event: "arrived:towed", by: cur.arrival.by });
            if (cur.status === "new") cur.status = "arrived";
          }
        }
      }
      tw.steps.push({ status: tw.status, at: t, by: tw.operator?.name || "tow" });
      tw.updatedAt = t; cur.updatedAt = t;
      cur.timeline.push({ at: t, event: `tow:${tw.status}`, by: tw.operator?.name || "tow" });
      await save(cur); return cur;
    });
    pushTow(next, b.clientId);
    if (next.tow.status === "delivered") broadcast("update", { id, summary: summary(next), by: "tow" });
    return send(res, 200, towSummary(next, op));
  }
  // Everything below is evaluation and claims data: never for tow operators.
  if (role === "tow") return send(res, 403, { error: "not for tow operators" });

  // Insurer: claims, liability, quotations, messages to the driver.
  if (resource === "claims") {
    if (role !== "insurer") return send(res, 403, { error: "insurer only" });
    if (!id && m === "GET") {
      return send(res, 200, [...cache.values()].map(claimSummary).sort((a, b) => (b.receivedAt || "").localeCompare(a.receivedAt || "")));
    }
    if (!cache.has(id)) return send(res, 404, { error: "unknown case" });
    if (sub === "workshop" || sub === "repair-decision") return send(res, 200, publicCase(await R.insurer(req, res, sub, id)));
    const b = m === "GET" ? {} : await readJson(req);
    if (!sub && m === "GET") { const c = cache.get(id); ensureClaim(c); return send(res, 200, publicCase(c)); }
    const next = await withLock(id, async () => {
      const cur = cache.get(id), cl = ensureClaim(cur), t = nowIso(), by = str(b.by, 80) || "insurer";
      if (!sub && m === "PATCH") {
        if (b.status && b.status !== cl.status) {
          if (!["reviewing", "info_requested", "authorized", "settled", "closed"].includes(b.status)) throw Object.assign(new Error("status not allowed"), { code: 400 });
          const driverOk = cl.status === "approved" && cl.quotes.at(-1)?.status === "approved", repairOk = R.repairStatus(cur.repair) === "approved";
          if (b.status === "authorized" && ["authorized", "settled", "closed"].includes(cl.status)) throw Object.assign(new Error("already authorized"), { code: 409 });
          if (b.status === "authorized" && !driverOk && !repairOk) throw Object.assign(new Error("authorize only after the driver approves a quotation or you approve the workshop's quote"), { code: 409 });
          // Authorizing on the workshop's quote closes any driver quotation still waiting for an answer.
          if (b.status === "authorized" && !driverOk) cl.quotes.forEach((o) => { if (o.status === "sent") o.status = "superseded"; });
          if (b.status === "settled" && cl.status !== "authorized") throw Object.assign(new Error("settle only after authorizing"), { code: 409 });
          cl.status = b.status; cur.timeline.push({ at: t, event: `claim:${b.status}`, by });
        }
        // On a Najm-issued case the reference and the ratio are Najm's decision: the desk may only add a note.
        if (b.liability && cur.source === "najm") cl.liability = { ...cl.liability, note: str(b.liability.note, 500) };
        else if (b.liability) cl.liability = { najmRef: str(b.liability.najmRef, 40), ratio: [0, 25, 50, 75, 100].includes(b.liability.ratio) ? b.liability.ratio : null, note: str(b.liability.note, 500) };
        if (b.coverage) cl.coverage = { policy: str(b.coverage.policy, 60), type: str(b.coverage.type, 40), valid: !!b.coverage.valid, note: str(b.coverage.note, 500) };
        if (typeof b.assignee === "string") cl.assignee = str(b.assignee, 80);
        if (b.readMessages) cl.messages.forEach((mm) => { if (mm.from === "driver") mm.read = true; });
      } else if (sub === "quotes" && m === "POST") {
        const q = buildQuote(b, cl.quotes.length + 1);
        cl.quotes.forEach((o) => { if (o.status === "sent") o.status = "superseded"; });
        cl.quotes.push(q); cl.status = "quoted";
        cur.timeline.push({ at: t, event: "quote:sent", by, version: q.version, total: q.totals.total });
      } else if (sub === "messages" && m === "POST") {
        const text = str(b.text, 2000).trim();
        if (!text) throw Object.assign(new Error("empty"), { code: 400 });
        cl.messages.push({ id: crypto.randomUUID(), from: "insurer", text, at: t, read: true });
      } else throw Object.assign(new Error("method"), { code: 405 });
      cur.updatedAt = t; await save(cur); return cur;
    });
    pushClaim(next, b.clientId);
    return send(res, 200, publicCase(next));
  }

  // Everything below is for evaluators (and read access for the insurer).

  if (!id && m === "GET") {
    const list = [...cache.values()].map(summary).sort((a, b) => (b.receivedAt || "").localeCompare(a.receivedAt || ""));
    return send(res, 200, list);
  }
  const c = cache.get(id);
  if (!c) return send(res, 404, { error: "unknown case" });

  if (!sub && m === "GET") return send(res, 200, publicCase(c));
  if (sub === "photos" && m === "GET") {
    if (!/^[A-Za-z0-9_-]{1,40}$/.test(shot || "")) return send(res, 400, { error: "bad shot" });
    try {
      const buf = await fsp.readFile(path.join(caseDir(id), "photos", `${shot}.jpg`));
      return send(res, 200, buf, { "Content-Type": "image/jpeg", "Cache-Control": "private, max-age=86400" });
    } catch { return send(res, 404, { error: "no photo" }); }
  }
  if (role !== "evaluator" && m !== "GET") return send(res, 403, { error: "evaluators only" });
  if (!sub && m === "PATCH") {
    const b = await readJson(req);
    const next = await withLock(id, async () => {
      const cur = cache.get(id);
      const t = nowIso();
      if (b.status && STATUSES.includes(b.status) && b.status !== cur.status) {
        cur.timeline.push({ at: t, event: `status:${b.status}`, by: str(b.by, 60) || "evaluator" });
        cur.status = b.status;
      }
      if (b.evaluation && typeof b.evaluation === "object") {
        const raw = JSON.stringify(b.evaluation);
        if (raw.length > 400_000) throw Object.assign(new Error("too large"), { code: 413 });
        cur.evaluation = JSON.parse(raw);
      }
      if (b.arrival && ["towed", "driven"].includes(b.arrival.how)) {
        cur.arrival = { how: b.arrival.how, at: t, by: str(b.by, 60) || "evaluator", note: str(b.arrival.note, 300) };
        cur.timeline.push({ at: t, event: `arrived:${b.arrival.how}`, by: cur.arrival.by });
        if (cur.status === "new") cur.status = "arrived";
      }
      if (b.readMessages) cur.messages.forEach((mm) => { if (mm.from === "driver") mm.read = true; });
      cur.updatedAt = t;
      await save(cur);
      return cur;
    });
    broadcast("update", { id, summary: summary(next), by: str(b.clientId, 40) });
    return send(res, 200, publicCase(next));
  }
  if (sub === "messages" && m === "POST") {
    const b = await readJson(req);
    const text = str(b.text, 2000).trim();
    if (!text) return send(res, 400, { error: "empty" });
    const next = await withLock(id, async () => {
      const cur = cache.get(id);
      const msg = { id: crypto.randomUUID(), from: "evaluator", to: ["driver", "insurer", "workshop", "najm"].includes(b.to) ? b.to : "driver", text, at: nowIso(), read: true };
      cur.messages.push(msg);
      cur.updatedAt = msg.at;
      await save(cur);
      return cur;
    });
    broadcast("update", { id, summary: summary(next), by: str(b.clientId, 40) });
    return send(res, 200, publicCase(next));
  }
  return send(res, 405, { error: "method" });
}

const TYPES = { ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".svg": "image/svg+xml", ".png": "image/png", ".jpg": "image/jpeg", ".ico": "image/x-icon", ".webmanifest": "application/manifest+json" };
async function statics(req, res, pathname) {
  // The insurer portal: tammat-insurer.* (own hostname) or /insurer/ on this one.
  const host = String(req.headers.host || "");
  let base = PUBLIC;
  const APPS = { insurer: INSURER_PUBLIC, tow: TOW_PUBLIC, najm: NAJM_PUBLIC, workshop: WORKSHOP_PUBLIC, supplier: SUPPLIER_PUBLIC };
  const own = Object.keys(APPS).find((k) => host.startsWith(`tammat-${k}.`));
  const sub = pathname.split("/")[1];
  if (own) base = APPS[own];
  else if (APPS[sub] && pathname === "/" + sub) { res.writeHead(301, { Location: `/${sub}/` }); return res.end(); }
  else if (APPS[sub]) { base = APPS[sub]; pathname = pathname.slice(sub.length + 1); }
  const rel = pathname === "/" ? "index.html" : pathname.slice(1);
  const file = path.normalize(path.join(base, rel));
  if (!file.startsWith(base)) return send(res, 400, { error: "bad path" });
  try {
    const buf = await fsp.readFile(file);
    res.writeHead(200, { "Content-Type": TYPES[path.extname(file)] || "application/octet-stream", "Cache-Control": "no-cache", "X-Robots-Tag": "noindex, nofollow", "X-Content-Type-Options": "nosniff", "Referrer-Policy": "same-origin" });
    res.end(buf);
  } catch {
    const buf = await fsp.readFile(path.join(base, "index.html"));
    res.writeHead(200, { "Content-Type": TYPES[".html"], "Cache-Control": "no-cache", "X-Robots-Tag": "noindex, nofollow" });
    res.end(buf);
  }
}

// The browser version of the driver app (tammat.wasm.ink/app/) sends reports from another
// origin. Only the driver upload calls are opened to it, and never with cookies, so the
// evaluator's own session stays same-site.
const DRIVER_ORIGINS = new Set(["https://tammat.wasm.ink", "https://azizsa8.github.io", "http://localhost:5180", "http://127.0.0.1:5180", "http://localhost:5173", "http://127.0.0.1:5173"]);
function driverCors(req, res) {
  const o = req.headers.origin;
  if (!o || !DRIVER_ORIGINS.has(o)) return;
  res.setHeader("Access-Control-Allow-Origin", o);
  res.setHeader("Vary", "Origin");
}

const R = repair({ cache, save, withLock, send, readJson, str, nowIso, caseDir, workshopById, pushClaim, clients, liveStream, ensureClaim });
const N = najm({ DATA, cache, save, withLock, broadcast, pushClaim, summary, send, readJson, readBody, str, sha256, nowIso, caseDir, MAX_PHOTO });
await loadAll();
await N.load();
if (!NAJM_CODE) console.warn("NAJM_CODE is not set: the Najm officer screen cannot be opened.");
http.createServer(async (req, res) => {
  const { pathname } = new URL(req.url, "http://x");
  const driverCall = req.method === "GET" ? /^\/api\/cases\/[^/]+\/(driver|najm(\/photos\/[^/]+)?)$/.test(pathname) : ["POST", "PUT", "OPTIONS"].includes(req.method);
  if ((pathname.startsWith("/api/cases") && driverCall) || pathname.startsWith("/api/assist/") || pathname.startsWith("/api/najm/")) {
    driverCors(req, res);
    if (req.method === "OPTIONS") {
      res.writeHead(204, { "Access-Control-Allow-Methods": "GET, POST, PUT", "Access-Control-Allow-Headers": "Content-Type, X-Upload-Token", "Access-Control-Max-Age": "600" });
      return res.end();
    }
  }
  try {
    if (pathname.startsWith("/api/")) return await api(req, res, pathname.split("/"));
    return await statics(req, res, pathname);
  } catch (e) {
    if (!res.headersSent) send(res, e.code >= 400 && e.code < 600 ? e.code : 500, { error: e.code ? e.message : "server error" });
    if (!e.code) console.error(e);
  }
}).listen(PORT, () => console.log(`tammat evaluator on :${PORT}, ${cache.size} cases`));
