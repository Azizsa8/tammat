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
import http from "node:http";
import fs from "node:fs";
import fsp from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { assist } from "./assist.js";

const ROOT = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.env.PORT || 8080);
const DATA = process.env.DATA_DIR || path.join(ROOT, "data");
const PUBLIC = path.join(ROOT, "public");
const EVAL_CODE = process.env.EVAL_CODE || "";
const INSURER_CODE = process.env.INSURER_CODE || "";
const INSURER_PUBLIC = path.join(ROOT, "insurer");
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
function broadcast(type, payload) {
  const msg = `event: ${type}\ndata: ${JSON.stringify(payload)}\n\n`;
  for (const res of clients) res.write(msg);
}
setInterval(() => { for (const res of clients) res.write(": ping\n\n"); }, 25_000);

// ---------- helpers ----------
const sha256 = (v) => crypto.createHash("sha256").update(v).digest("hex");
const sameHex = (a, b) => typeof a === "string" && typeof b === "string" && a.length === b.length && crypto.timingSafeEqual(Buffer.from(a), Buffer.from(b));

// Evaluator sessions: random, server-side, 12 h, ended on sign-out. Stored as hashes.
const SESSION_MS = 12 * 3600 * 1000;
const sessions = new Map(); // sha256(token) -> { exp, role }
const COOKIE = { evaluator: "tm_eval", insurer: "tm_ins" };
function sessionToken(req, role) { return new RegExp(`(?:^|;\\s*)${COOKIE[role]}=([a-f0-9]{64})`).exec(req.headers.cookie || "")?.[1] || null; }
function authed(req, role = "evaluator") {
  const tok = sessionToken(req, role);
  if (!tok) return false;
  const s = sessions.get(sha256(tok));
  if (!s || s.exp < Date.now() || s.role !== role) { if (s && s.exp < Date.now()) sessions.delete(sha256(tok)); return false; }
  return true;
}
const staff = (req) => (authed(req, "evaluator") ? "evaluator" : authed(req, "insurer") ? "insurer" : null);
setInterval(() => { const n = Date.now(); for (const [k, v] of sessions) if (v.exp < n) sessions.delete(k); }, 600_000);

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
function uploadOk(req, c) {
  const tok = req.headers["x-upload-token"];
  return typeof tok === "string" && tok.length >= 32 && sameHex(sha256(tok), c.uploadTokenHash || "");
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
  };
}
const pushClaim = (c, by) => { broadcast("claim", { id: c.id, summary: claimSummary(c), by: str(by, 40) }); };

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
    const { code, role: wanted } = await readJson(req);
    const role = wanted === "insurer" ? "insurer" : "evaluator";
    const want = role === "insurer" ? INSURER_CODE : EVAL_CODE;
    const ok = want && typeof code === "string" && code.length === want.length &&
      crypto.timingSafeEqual(Buffer.from(code), Buffer.from(want));
    if (!ok) { await new Promise((r) => setTimeout(r, 600)); return send(res, 401, { error: "wrong code" }); }
    const tok = crypto.randomBytes(32).toString("hex");
    sessions.set(sha256(tok), { exp: Date.now() + SESSION_MS, role });
    return send(res, 200, { ok: true, role }, { "Set-Cookie": `${COOKIE[role]}=${tok}; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age=${SESSION_MS / 1000}` });
  }
  if (resource === "session" && m === "DELETE") {
    const role = new URL(req.url, "http://x").searchParams.get("role") === "insurer" ? "insurer" : "evaluator";
    const tok = sessionToken(req, role); if (tok) sessions.delete(sha256(tok));
    return send(res, 200, { ok: true }, { "Set-Cookie": `${COOKIE[role]}=; Path=/; Max-Age=0` });
  }
  if (resource === "session" && m === "GET") return send(res, 200, { evaluator: authed(req, "evaluator"), insurer: authed(req, "insurer") });

  // Camera assistant (vision + voice) for the driver apps: open like the report upload, rate-limited in assist.js.
  if (resource === "assist") return assist(req, res, id, { send, readBody });

  if (!["cases", "stream", "claims"].includes(resource)) return send(res, 404, { error: "not found" });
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
  if (resource === "cases" && ["driver", "decision", "driver-messages"].includes(sub)) {
    const cur0 = cache.get(id);
    if (!cur0) return send(res, 404, { error: "unknown case" });
    if (!uploadOk(req, cur0)) return send(res, 403, { error: "not your case" });
    if (sub === "driver" && m === "GET") return send(res, 200, driverView(cur0));
    if (sub === "decision" && m === "POST") {
      const b = await readJson(req);
      const next = await withLock(id, async () => {
        const cur = cache.get(id), cl = ensureClaim(cur), q = cl.quotes.at(-1);
        if (!q || q.id !== b.quoteId) throw Object.assign(new Error("that quotation is no longer current"), { code: 409 });
        if (q.status !== "sent") throw Object.assign(new Error("already answered"), { code: 409 });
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

  const role = staff(req);
  if (!role) return send(res, 401, { error: "sign in" });

  if (resource === "stream") {
    res.writeHead(200, { "Content-Type": "text/event-stream", "Cache-Control": "no-store", Connection: "keep-alive", "X-Accel-Buffering": "no" });
    res.write("retry: 3000\n\n");
    clients.add(res);
    req.on("close", () => clients.delete(res));
    return;
  }

  // Insurer: claims, liability, quotations, messages to the driver.
  if (resource === "claims") {
    if (role !== "insurer") return send(res, 403, { error: "insurer only" });
    if (!id && m === "GET") {
      return send(res, 200, [...cache.values()].map(claimSummary).sort((a, b) => (b.receivedAt || "").localeCompare(a.receivedAt || "")));
    }
    if (!cache.has(id)) return send(res, 404, { error: "unknown case" });
    const b = m === "GET" ? {} : await readJson(req);
    if (!sub && m === "GET") { const c = cache.get(id); ensureClaim(c); return send(res, 200, publicCase(c)); }
    const next = await withLock(id, async () => {
      const cur = cache.get(id), cl = ensureClaim(cur), t = nowIso(), by = str(b.by, 80) || "insurer";
      if (!sub && m === "PATCH") {
        if (b.status && CLAIM_STATUSES.includes(b.status) && b.status !== cl.status) {
          if (b.status === "authorized" && cl.status !== "approved") throw Object.assign(new Error("authorize only after the driver approves"), { code: 409 });
          cl.status = b.status; cur.timeline.push({ at: t, event: `claim:${b.status}`, by });
        }
        if (b.liability) cl.liability = { najmRef: str(b.liability.najmRef, 40), ratio: [0, 25, 50, 75, 100].includes(b.liability.ratio) ? b.liability.ratio : null, note: str(b.liability.note, 500) };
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
  if (host.startsWith("tammat-insurer.")) base = INSURER_PUBLIC;
  else if (pathname === "/insurer") { res.writeHead(301, { Location: "/insurer/" }); return res.end(); }
  else if (pathname.startsWith("/insurer/")) { base = INSURER_PUBLIC; pathname = pathname.slice("/insurer".length); }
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

await loadAll();
http.createServer(async (req, res) => {
  const { pathname } = new URL(req.url, "http://x");
  const driverCall = req.method === "GET" ? /^\/api\/cases\/[^/]+\/driver$/.test(pathname) : ["POST", "PUT", "OPTIONS"].includes(req.method);
  if ((pathname.startsWith("/api/cases") && driverCall) || pathname.startsWith("/api/assist/")) {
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
