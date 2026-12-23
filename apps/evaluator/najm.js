// Najm-issued accidents. In this workflow the driver does not report: a Najm officer at the scene
// fills in the accident (parties, photos, liability) and issues it. Issuing creates one Tammat case
// per party, so the claims desk, the tow app and the evaluation centre work on it as before.
// Each driver's phone finds its accident by plate number (plus the VIN tail when Najm recorded one)
// and VIN tail, and links to the case with a random device key, which then works like the case's upload secret.
//
// Officer side (session role "najm"):  /api/accidents[/:id[/photos/:pid | /issue]]
// Driver side (open, rate-limited):     POST /api/najm/inbox, POST /api/najm/open,
//                                       GET /api/cases/:id/najm[/photos/:pid] with X-Upload-Token
import fsp from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";

const MAX_PARTIES = 6, MAX_PHOTOS = 40;
const PHOTO_CATS = ["scene", "vehicle", "damage", "plate", "document", "other"];
const ROADS = ["city", "highway", "parking", "roundabout", "intersection"];
const INJURY = ["none", "minor", "serious"];
// Saudi plate letters and the Latin letter printed beside each. Matching compares the Latin form.
const PLATE = { "أ": "A", "ا": "A", "إ": "A", "آ": "A", "ب": "B", "ح": "J", "ج": "J", "د": "D", "ر": "R", "س": "S", "ص": "X", "ط": "T", "ع": "E", "ق": "G", "ك": "K", "ل": "L", "م": "Z", "ن": "N", "ه": "H", "ة": "H", "و": "U", "ى": "V", "ي": "V" };
const LATIN = new Set(Object.values(PLATE));
const digitsOf = (s) => String(s || "").replace(/[٠-٩]/g, (d) => "٠١٢٣٤٥٦٧٨٩".indexOf(d)).replace(/\D/g, "");

// One plate, however it was typed: "أ ب ح 1234", "ABJ 1234", "١٢٣٤ أبح". Returns "ABJ1234" or "".
export function plateKey(letters, digits) {
  const L = [...String(letters || "").toUpperCase()].map((c) => PLATE[c] || (LATIN.has(c) ? c : "")).join("");
  const d = digitsOf(digits).slice(0, 4);
  return L.length >= 1 && L.length <= 3 && d.length >= 1 ? L + d : "";
}
const vinOf = (v) => String(v || "").toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 17);

export function najm(ctx) {
  const { DATA, cache, save, withLock, broadcast, pushClaim, summary, send, readJson, readBody, str, sha256, nowIso, caseDir, MAX_PHOTO } = ctx;
  const ROOT = path.join(DATA, "accidents");
  const accidents = new Map();
  const accDir = (id) => path.join(ROOT, id);
  const ACC_RE = /^acc-[0-9a-f]{24}$/;

  async function load() {
    await fsp.mkdir(ROOT, { recursive: true });
    for (const id of await fsp.readdir(ROOT)) { try { accidents.set(id, JSON.parse(await fsp.readFile(path.join(accDir(id), "accident.json"), "utf8"))); } catch {} }
  }
  async function store(a) {
    await fsp.mkdir(path.join(accDir(a.id), "photos"), { recursive: true });
    const tmp = path.join(accDir(a.id), "accident.json.tmp");
    await fsp.writeFile(tmp, JSON.stringify(a, null, 1));
    await fsp.rename(tmp, path.join(accDir(a.id), "accident.json"));
    accidents.set(a.id, a);
  }

  // Driver lookups are open, so they are limited three ways:
  // - per address: 400 requests per 15 minutes, and at most 15 different plates an hour;
  // - wrong VINs for a real issued plate: 10 a day from one address stops that address asking about
  //   that plate; 200 a day from all addresses together locks the plate for the day. A full VIN's
  //   serial alone is about a million possibilities, so 200 tries barely dent it, while one person
  //   can't block a driver's notification with a handful of wrong guesses;
  // - overall: 3000 lookups a minute, counting only requests that passed the per-address limits.
  // Old entries are dropped one at a time (oldest first), never by clearing the whole table.
  const hits = new Map();   // ip -> request times
  const plates = new Map(); // ip -> Map(plate key -> last asked)
  const fails = new Map();  // plate key, and "plate|ip" -> wrong-VIN times
  let global = [];
  const MAX_IPS = 5000, MAX_FAIL_KEYS = 20000;
  const trim = (map, max) => { while (map.size > max) map.delete(map.keys().next().value); };
  function limited(req, keys) {
    const ip = String(req.headers["cf-connecting-ip"] || req.socket.remoteAddress || "?").slice(0, 64), now = Date.now();
    const a = (hits.get(ip) || []).filter((t) => now - t < 900_000); a.push(now);
    hits.delete(ip); hits.set(ip, a); trim(hits, MAX_IPS);
    const seen = plates.get(ip) || new Map();
    for (const [k, t] of seen) if (now - t > 3_600_000) seen.delete(k);
    for (const k of keys) if (k) seen.set(k, now);
    plates.delete(ip); plates.set(ip, seen); trim(plates, MAX_IPS);
    if (a.length > 400 || seen.size > 15) return true; // one noisy address doesn't use up everyone's share
    global = global.filter((t) => now - t < 60_000);
    if (global.length >= 3000) return true;
    global.push(now); return false;
  }
  const ipOf = (req) => String(req.headers["cf-connecting-ip"] || req.socket.remoteAddress || "?").slice(0, 64);
  const recentFails = (key) => (fails.get(key) || []).filter((t) => Date.now() - t < 86_400_000);
  const locked = (key, ip) => recentFails(key).length >= 200 || recentFails(key + "|" + ip).length >= 10;
  function failed(key, ip) {
    for (const k of [key, key + "|" + ip]) {
      const f = recentFails(k); f.push(Date.now());
      fails.delete(k); fails.set(k, f);
    }
    trim(fails, MAX_FAIL_KEYS);
  }

  // Every party has a stable id (uid) that survives edits, removals and reordering. A photo is tagged
  // with the uid of the person it belongs to; its slot number (party) is recomputed after every save.
  // A tag whose person is gone becomes null, and a document photo with no party goes to nobody, so one
  // driver's licence photo can never land on another driver's case.
  const UID_RE = /^[0-9a-f]{16}$/;
  function retag(photos, after) {
    return photos.map((ph) => {
      const i = ph.partyUid ? after.findIndex((p) => p.uid === ph.partyUid) : -1;
      return i >= 0 ? { ...ph, party: i } : { ...ph, party: null, partyUid: null };
    });
  }

  // What the officer fills in. Unknown fields are dropped; nothing here is trusted for display without escaping.
  function normalise(b, prev) {
    const taken = new Set();
    const parties = (Array.isArray(b.parties) ? b.parties : []).slice(0, MAX_PARTIES).map((p, i) => {
      const letters = str(p.plate?.letters, 12), digits = digitsOf(p.plate?.digits).slice(0, 4);
      // The officer screen makes the uid when it adds a party; anything missing, malformed or repeated gets a new one.
      let uid = typeof p.uid === "string" && UID_RE.test(p.uid) && !taken.has(p.uid) ? p.uid : crypto.randomBytes(8).toString("hex");
      taken.add(uid);
      return {
        idx: i, uid,
        driver: { name: str(p.driver?.name, 120).trim(), mobile: digitsOf(p.driver?.mobile).slice(0, 15), nationalId: digitsOf(p.driver?.nationalId).slice(0, 10) },
        vehicle: { make: str(p.vehicle?.make, 60), model: str(p.vehicle?.model, 60), year: Number(p.vehicle?.year) || null, color: str(p.vehicle?.color, 40), vin: str(p.vehicle?.vin, 17).toUpperCase().replace(/[^A-Z0-9]/g, "") },
        plate: { letters, digits, key: plateKey(letters, digits) },
        insurer: str(p.insurer, 40), policyNo: str(p.policyNo, 40),
        liabilityPct: [0, 25, 50, 75, 100].includes(Number(p.liabilityPct)) ? Number(p.liabilityPct) : null,
        injuries: INJURY.includes(p.injuries) ? p.injuries : "none",
        damage: str(p.damage, 400),
        caseId: prev?.parties?.[i]?.caseId || null,
      };
    });
    const lat = Number(b.where?.lat), lng = Number(b.where?.lng);
    return {
      najmRef: str(b.najmRef, 40).trim() || prev?.najmRef || "NJM-" + new Date().getFullYear() + "-" + String(crypto.randomInt(100000, 999999)),
      when: str(b.when, 40) || prev?.when || nowIso(),
      where: { address: str(b.where?.address, 240), city: str(b.where?.city, 60), ...(Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180 ? { lat: Math.round(lat * 1e6) / 1e6, lng: Math.round(lng * 1e6) / 1e6 } : {}) },
      roadType: ROADS.includes(b.roadType) ? b.roadType : "city",
      narrative: str(b.narrative, 4000),
      officer: { name: str(b.officer?.name, 120), badge: str(b.officer?.badge, 30) },
      demo: !!b.demo,
      parties,
    };
  }
  const listItem = (a) => ({ id: a.id, najmRef: a.najmRef, status: a.status, when: a.when, address: a.where?.address || "", createdAt: a.createdAt, issuedAt: a.issuedAt || null,
    parties: a.parties.map((p) => ({ name: p.driver.name, plate: p.plate, make: p.vehicle.make, model: p.vehicle.model, liabilityPct: p.liabilityPct, caseId: p.caseId })), photos: a.photos.length, demo: !!a.demo });

  // Before issuing: what Najm would refuse to send.
  function problems(a) {
    const out = [];
    if (!a.parties.length) out.push("add at least one party");
    a.parties.forEach((p, i) => {
      if (!p.plate.key) out.push(`party ${i + 1}: plate number`);
      if (!p.driver.name) out.push(`party ${i + 1}: driver name`);
      // The VIN (from the registration card) is the second check: a plate alone is visible to anyone.
      if (p.vehicle.vin.length !== 17) out.push(`party ${i + 1}: VIN (17 characters)`);
      if (p.liabilityPct == null) out.push(`party ${i + 1}: liability`);
    });
    const sum = a.parties.reduce((s, p) => s + (p.liabilityPct || 0), 0);
    if (a.parties.length > 1 && a.parties.every((p) => p.liabilityPct != null) && sum !== 100) out.push(`liability must add up to 100% (now ${sum}%)`);
    if (new Set(a.parties.map((p) => p.plate.key).filter(Boolean)).size !== a.parties.filter((p) => p.plate.key).length) out.push("two parties have the same plate");
    if (!a.photos.length) out.push("add at least one photo");
    if (!a.where.address && a.where.lat == null) out.push("location");
    return out;
  }

  // Issue: one case per party, in the store the claims desk, tow and evaluation centre already use.
  async function issue(a, by) {
    const t = nowIso(), hex = () => crypto.randomBytes(12).toString("hex");
    // A document photo (registration, licence, ID) goes only to the party it belongs to. Numbering stays
    // the accident's, so najmN is the same photo on every party's case.
    const mine = (ph, idx) => ph.cat !== "document" || ph.party === idx;
    const photoShots = (idx) => a.photos.flatMap((ph, n) => (!mine(ph, idx) ? [] : [{
      id: "najm" + (n + 1), index: 100 + n, status: "captured", damage: ph.party === idx || (ph.party == null && ph.cat === "damage"),
      sha256: ph.sha256, receivedSha256: ph.sha256, photo: true, verified: true, label: ph.label || "", source: "najm", cat: ph.cat, party: ph.party,
    }]));
    for (const p of a.parties) {
      const id = `najm-${hex()}`;
      const others = a.parties.filter((x) => x !== p);
      const o = others[0];
      const c = {
        id, reference: `TM-${a.najmRef.replace(/[^A-Za-z0-9]/g, "").slice(-6)}-${p.idx + 1}`, source: "najm", accidentId: a.id, partyIndex: p.idx,
        submittedAt: t, manifestRoot: sha256(JSON.stringify({ najmRef: a.najmRef, photos: a.photos.map((x) => x.sha256) })), language: "ar", demo: !!a.demo,
        driver: { name: p.driver.name, phone: p.driver.mobile },
        vehicle: { make: p.vehicle.make, model: p.vehicle.model, year: p.vehicle.year, color: p.vehicle.color, plate: [p.plate.letters, p.plate.digits].filter(Boolean).join(" "), vin: p.vehicle.vin },
        details: {
          whenWhere: { dateTime: a.when, latitude: a.where.lat ?? null, longitude: a.where.lng ?? null, address: a.where.address, roadType: a.roadType },
          otherVehicle: o ? { involved: true, plateLettersAr: o.plate.letters, plateDigits: o.plate.digits, make: o.vehicle.make, model: o.vehicle.model, colorKey: o.vehicle.color, vehicleCount: a.parties.length, hitAndRun: false } : { involved: false },
          otherDriver: o ? { name: o.driver.name, mobile: o.driver.mobile, nationalId: o.driver.nationalId ? "•".repeat(Math.max(0, o.driver.nationalId.length - 4)) + o.driver.nationalId.slice(-4) : "", insurerId: o.insurer, policyNumber: o.policyNo } : {},
          happened: { statementText: a.narrative },
          people: { authoritiesAttended: true, najmReportNumber: a.najmRef, witnesses: [] },
          najm: { officer: a.officer, issuedAt: t, liability: a.parties.map((x) => ({ idx: x.idx, plate: x.plate, pct: x.liabilityPct })), injuries: p.injuries, damage: p.damage },
        },
        shots: photoShots(p.idx),
        uploadTokenHash: "", deviceTokenHashes: [],
        status: "new", receivedAt: t, updatedAt: t, evaluation: {}, messages: [],
        timeline: [{ at: t, event: "najm:issued", by: `najm: ${a.officer.name || "officer"}` }],
        claim: { status: "received", quotes: [], liability: { najmRef: a.najmRef, ratio: p.liabilityPct, issuedBy: "najm" }, coverage: { insurer: p.insurer, policyNo: p.policyNo }, assignee: "", messages: [] },
      };
      await fsp.mkdir(path.join(caseDir(id), "photos"), { recursive: true });
      for (const [n, ph] of a.photos.entries()) if (mine(ph, p.idx)) await fsp.copyFile(path.join(accDir(a.id), "photos", ph.id + ".jpg"), path.join(caseDir(id), "photos", `najm${n + 1}.jpg`));
      await save(c);
      p.caseId = id;
      broadcast("case", summary(c)); pushClaim(c, "najm");
    }
    a.status = "issued"; a.issuedAt = t; a.issuedBy = str(by, 80); a.updatedAt = t;
    await store(a);
  }

  // What a driver sees: the whole Najm report for their accident, with the other parties' ID and phone masked.
  const mask = (s, keep = 4) => (s ? "•".repeat(Math.max(0, s.length - keep)) + s.slice(-keep) : "");
  function driverReport(a, myIdx) {
    return {
      najmRef: a.najmRef, issuedAt: a.issuedAt, when: a.when, where: a.where, roadType: a.roadType, narrative: a.narrative, officer: a.officer,
      parties: a.parties.map((p) => ({
        idx: p.idx, you: p.idx === myIdx, driverName: p.driver.name,
        mobile: p.idx === myIdx ? p.driver.mobile : mask(p.driver.mobile, 3), nationalId: mask(p.driver.nationalId),
        plate: { letters: p.plate.letters, digits: p.plate.digits }, vehicle: { make: p.vehicle.make, model: p.vehicle.model, year: p.vehicle.year, color: p.vehicle.color },
        insurer: p.insurer, policyNo: p.idx === myIdx ? p.policyNo : "", liabilityPct: p.liabilityPct, injuries: p.injuries, damage: p.damage,
      })),
      photos: a.photos.map((ph, n) => ({ id: "najm" + (n + 1), cat: ph.cat, party: ph.party, label: ph.label || "", sha256: ph.sha256, at: ph.at }))
        .filter((ph) => ph.cat !== "document" || ph.party === myIdx),
    };
  }
  // The issued parties whose plate and full VIN both match this car. Never the plate alone.
  function matches(plate, vin, ip) {
    const key = plateKey(plate?.letters, plate?.digits), v = vinOf(vin), out = [];
    if (!key || v.length !== 17 || locked(key, ip)) return out;
    let wrong = false;
    for (const a of accidents.values()) {
      if (a.status !== "issued") continue;
      for (const p of a.parties) {
        if (p.plate.key !== key || !p.caseId) continue;
        if (vinOf(p.vehicle.vin) === v) out.push({ a, p }); else wrong = true;
      }
    }
    if (wrong && !out.length) failed(key, ip); // a real issued plate with the wrong VIN
    return out;
  }
  const devHash = (k) => (typeof k === "string" && /^[a-f0-9]{64}$/.test(k) ? sha256(k) : null);

  async function route(req, res, parts, role) {
    const m = req.method, [, , resource, id, sub, pid] = parts;

    // ---------- driver side ----------
    if (resource === "najm") {
      if (m !== "POST") return send(res, 405, { error: "method" });
      const b = await readJson(req), dh = devHash(b.deviceKey);
      const asked = id === "inbox" ? (Array.isArray(b.vehicles) ? b.vehicles : []).slice(0, 5).map((v) => plateKey(v?.plate?.letters, v?.plate?.digits)) : [plateKey(b.plate?.letters, b.plate?.digits)];
      if (limited(req, asked)) return send(res, 429, { error: "too many lookups, wait a few minutes" });
      if (!dh) return send(res, 400, { error: "device key required" });
      if (id === "inbox") {
        const cars = (Array.isArray(b.vehicles) ? b.vehicles : []).slice(0, 5);
        const found = cars.flatMap((v) => matches(v.plate, v.vin, ipOf(req))).map(({ a, p }) => ({
          accidentId: a.id, caseId: p.caseId, najmRef: a.najmRef, issuedAt: a.issuedAt, when: a.when, address: a.where.address,
          plate: { letters: p.plate.letters, digits: p.plate.digits }, opened: !!cache.get(p.caseId)?.deviceTokenHashes?.includes(dh),
        }));
        return send(res, 200, { accidents: found });
      }
      if (id === "open") {
        const hit = matches(b.plate, b.vin, ipOf(req)).find(({ a }) => a.id === b.accidentId);
        if (!hit) return send(res, 404, { error: "no Najm report for this car" });
        const c = await withLock(hit.p.caseId, async () => {
          const cur = cache.get(hit.p.caseId);
          cur.deviceTokenHashes ||= [];
          if (!cur.deviceTokenHashes.includes(dh)) {
            // At most five phones per car. A sixth is refused rather than silently pushing a linked phone out.
            if (cur.deviceTokenHashes.length >= 5) throw Object.assign(new Error("this report is already open on five phones"), { code: 409 });
            cur.deviceTokenHashes = [...cur.deviceTokenHashes, dh];
            cur.timeline.push({ at: nowIso(), event: "najm:opened", by: "driver" });
            cur.updatedAt = nowIso(); await save(cur);
          }
          return cur;
        });
        return send(res, 200, { caseId: c.id, reference: c.reference, report: driverReport(hit.a, hit.p.idx) });
      }
      return send(res, 404, { error: "not found" });
    }

    // ---------- officer side ----------
    if (role !== "najm") return send(res, 403, { error: "Najm officers only" });
    if (id && !ACC_RE.test(id)) return send(res, 400, { error: "bad id" });
    if (!id && m === "GET") return send(res, 200, [...accidents.values()].sort((x, y) => (x.createdAt < y.createdAt ? 1 : -1)).map(listItem));
    if (!id && m === "POST") {
      const b = await readJson(req), t = nowIso();
      const a = { id: "acc-" + crypto.randomBytes(12).toString("hex"), status: "draft", createdAt: t, updatedAt: t, photos: [], ...normalise(b) };
      await store(a); return send(res, 200, a);
    }
    const a0 = accidents.get(id);
    if (!a0) return send(res, 404, { error: "unknown accident" });
    if (!sub && m === "GET") return send(res, 200, a0);
    if (!sub && m === "PUT") {
      const b = await readJson(req);
      const a = await withLock(id, async () => {
        const cur = accidents.get(id);
        if (cur.status !== "draft") throw Object.assign(new Error("an issued report can't be changed"), { code: 409 });
        const next = { ...cur, ...normalise(b, cur), updatedAt: nowIso() };
        next.photos = retag(cur.photos, next.parties);
        await store(next); return next;
      });
      return send(res, 200, a);
    }
    if (sub === "photos" && pid) {
      if (!/^p[0-9a-f]{12}$/.test(pid)) return send(res, 400, { error: "bad photo id" });
      if (m === "GET") {
        if (!a0.photos.some((x) => x.id === pid)) return send(res, 404, { error: "no photo" });
        const buf = await fsp.readFile(path.join(accDir(id), "photos", pid + ".jpg"));
        return send(res, 200, buf, { "Content-Type": "image/jpeg", "Cache-Control": "private, max-age=3600" });
      }
      if (a0.status !== "draft") return send(res, 409, { error: "an issued report can't be changed" });
      // Status and the photo count are checked again inside the lock: the report may have been issued while
      // this request waited (or uploaded its body), and an issued report's files must never change.
      const draftOnly = (cur) => { if (cur.status !== "draft") throw Object.assign(new Error("an issued report can't be changed"), { code: 409 }); };
      if (m === "DELETE") {
        const a = await withLock(id, async () => {
          const cur = accidents.get(id); draftOnly(cur);
          cur.photos = cur.photos.filter((x) => x.id !== pid); cur.updatedAt = nowIso(); await store(cur);
          await fsp.rm(path.join(accDir(id), "photos", pid + ".jpg"), { force: true });
          return cur;
        });
        return send(res, 200, a);
      }
      if (m === "PUT") {
        if (a0.photos.length >= MAX_PHOTOS) return send(res, 409, { error: `at most ${MAX_PHOTOS} photos` });
        const q = new URL(req.url, "http://x").searchParams;
        const buf = await readBody(req, MAX_PHOTO);
        if (buf.length < 4 || buf[0] !== 0xff || buf[1] !== 0xd8) return send(res, 415, { error: "jpeg only" });
        const party = q.get("party") === "" || q.get("party") == null ? null : Number(q.get("party"));
        const a = await withLock(id, async () => {
          const cur = accidents.get(id); draftOnly(cur);
          if (!cur.photos.some((x) => x.id === pid) && cur.photos.length >= MAX_PHOTOS) throw Object.assign(new Error(`at most ${MAX_PHOTOS} photos`), { code: 409 });
          // Every check comes before any side effect: a refused upload leaves the files and the record as they were.
          // The screen sends the uid of the person it means. An unknown uid (that person was removed
          // meanwhile) is refused, so the officer sees it and tags the photo again: never guess by slot.
          // A slot number is used only when no uid was sent at all (a plain API call).
          const u = q.get("partyUid");
          const owner = u ? cur.parties.find((p) => p.uid === u) || null : Number.isInteger(party) && party >= 0 ? cur.parties[party] || null : null;
          if (u && !owner) throw Object.assign(new Error("that party is no longer in this report"), { code: 409 });
          const photo = { id: pid, cat: PHOTO_CATS.includes(q.get("cat")) ? q.get("cat") : "other", party: owner ? cur.parties.indexOf(owner) : null, partyUid: owner?.uid || null,
            label: str(q.get("label"), 80), sha256: crypto.createHash("sha256").update(buf).digest("hex"), bytes: buf.length, at: nowIso() };
          const next = { ...cur, photos: [...cur.photos.filter((x) => x.id !== pid), photo], updatedAt: nowIso() };
          // The file goes in under a temporary name and is renamed into place, so a failed write never
          // leaves half a photo where the old one was.
          const dir = path.join(accDir(id), "photos"), tmp = path.join(dir, pid + ".jpg.tmp");
          await fsp.mkdir(dir, { recursive: true });
          await fsp.writeFile(tmp, buf);
          await fsp.rename(tmp, path.join(dir, pid + ".jpg"));
          await store(next); return next;
        });
        return send(res, 200, a);
      }
    }
    if (sub === "issue" && m === "POST") {
      const b = await readJson(req);
      const a = await withLock(id, async () => {
        const cur = accidents.get(id);
        if (cur.status !== "draft") throw Object.assign(new Error("already issued"), { code: 409 });
        const bad = problems(cur);
        if (bad.length) throw Object.assign(new Error("not ready: " + bad.join("; ")), { code: 422 });
        await issue(cur, b.by || cur.officer.name); return cur;
      });
      return send(res, 200, a);
    }
    return send(res, 405, { error: "method" });
  }

  // The driver's phone reads its Najm report and photos with its device key (already checked by the caller).
  async function caseReport(req, res, c, pid) {
    const a = accidents.get(c.accidentId);
    if (!a) return send(res, 404, { error: "no Najm report" });
    if (!pid) return send(res, 200, driverReport(a, c.partyIndex));
    const shot = /^najm[0-9]{1,2}$/.test(pid) && c.shots.find((s) => s.id === pid);
    if (!shot || (shot.cat === "document" && shot.party !== c.partyIndex)) return send(res, 404, { error: "no photo" });
    const buf = await fsp.readFile(path.join(caseDir(c.id), "photos", pid + ".jpg"));
    return send(res, 200, buf, { "Content-Type": "image/jpeg", "Cache-Control": "private, max-age=3600" });
  }

  return { load, route, caseReport };
}
