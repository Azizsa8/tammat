// Repair: the workshop prices the repair, parts suppliers quote the parts, the insurer approves it.
//
//   Insurer:   GET  /api/partners                             workshops that have a Tammat account
//              POST /api/claims/:id/workshop {workshopId}      send the case to a certified workshop
//              POST /api/claims/:id/repair-decision {quoteId, decision: approve|decline, note}
//   Workshop:  GET  /api/repairs                              cases sent to this workshop
//              GET  /api/repairs/:id                          the case as the workshop sees it
//              GET  /api/repairs/:id/photos/:shot             an accident photo
//              PUT  /api/repairs/:id {lines, laborRate, paintRate}   damaged parts and rates
//              POST /api/repairs/:id/rfq {lineIds}            ask parts suppliers for prices
//              POST /api/repairs/:id/choose {lineId, offerId} pick a supplier price (null clears it)
//              POST /api/repairs/:id/quote {note}             send the repair quote to the insurer
//   Supplier:  GET  /api/rfqs                                 open price requests and own offers
//              POST /api/rfqs/:rfqId/offer {lines:[{lineId, price, kind, days}], note}
//
// Accounts come from the environment, never from the client:
//   WORKSHOP_CODES="<workshopId>:<code>;..."            ids from the certified workshop directory
//   SUPPLIER_CODES="<supplierId>:<name>:<code>;..."
// A supplier sees the car's make, model, year and VIN and the parts asked for: never the driver,
// the plate, the photos or another supplier's prices.
import fsp from "node:fs/promises";
import path from "node:path";
import crypto from "node:crypto";

export const VAT = 0.15;
const LINE_ID = /^[a-z0-9]{6,12}$/;
const ACTIONS = ["replace", "repair", "paint"];
const KINDS = ["oem", "aftermarket", "used"];
const MAX_LINES = 60, MAX_RFQS = 10;
// What a workshop may see of the evidence: car, damage and scene photos, never identity or registration documents.
const wsShot = (s) => s.photo && s.cat !== "document";

export function parseAccounts(raw, withName) {
  const out = [];
  for (const e of String(raw || "").split(/[;\n]/)) {
    const s = e.trim(); if (!s) continue;
    const a = s.indexOf(":"), z = s.lastIndexOf(":");
    if (a < 1 || (withName && z === a)) continue;
    const id = s.slice(0, a).trim(), code = s.slice(z + 1).trim(), name = z > a ? s.slice(a + 1, z).trim().slice(0, 120) : "";
    if (!/^[A-Za-z0-9_-]{1,40}$/.test(id) || code.length < 10) continue;
    out.push({ id, name, code });
  }
  return out;
}

const num = (v, lo, hi, d = 0) => { const n = Number(v); return Number.isFinite(n) ? Math.min(hi, Math.max(lo, n)) : d; };
const round2 = (n) => Math.round(n * 100) / 100;
const fail = (code, msg) => Object.assign(new Error(msg), { code });

export function repairStatus(r) {
  if (!r) return "none";
  const q = r.quotes.at(-1);
  if (q && ["submitted", "approved", "declined"].includes(q.status)) return q.status;
  if (r.rfqs.some((x) => x.status === "open")) return "rfq";
  return r.lines.length ? "estimating" : "assigned";
}

// Totals are computed here from the lines, the chosen supplier prices and the rates; never taken from the client.
export function buildRepairQuote(r, note, by, version) {
  const offerFor = (lineId) => {
    const ch = r.choices[lineId]; if (!ch) return null;
    const rfq = r.rfqs.find((x) => x.id === ch.rfqId), o = rfq?.offers.find((x) => x.id === ch.offerId);
    const l = o?.lines.find((x) => x.lineId === lineId && x.price > 0);
    const asked = rfq?.lines.find((x) => x.lineId === lineId);
    const line = r.lines.find((x) => x.id === lineId);
    return l && asked && line && asked.part === line.part ? { offerId: o.id, supplierId: o.supplierId, supplierName: o.supplierName, kind: l.kind, days: l.days, unit: l.price } : null;
  };
  if (!r.lines.length) throw fail(400, "add at least one damaged part");
  const items = r.lines.map((l) => {
    const src = l.action === "replace" ? offerFor(l.id) : null;
    const unit = l.action === "replace" ? (src ? src.unit : l.price) : 0;
    if (l.action === "replace" && !(unit > 0)) throw fail(400, `"${l.part}" needs a supplier price or your own parts price`);
    const parts = round2(unit * l.qty), labor = round2(l.hours * r.laborRate), paint = l.paint ? round2(r.paintRate) : 0;
    return { lineId: l.id, part: l.part, action: l.action, qty: l.qty, hours: l.hours, paint: l.paint, unit, source: src ? { ...src } : (l.action === "replace" ? { self: true } : null), parts, labor, paintCost: paint, total: round2(parts + labor + paint) };
  });
  const parts = round2(items.reduce((a, i) => a + i.parts, 0)), labor = round2(items.reduce((a, i) => a + i.labor, 0)), paint = round2(items.reduce((a, i) => a + i.paintCost, 0));
  const subtotal = round2(parts + labor + paint), vat = round2(subtotal * VAT);
  return { id: crypto.randomUUID(), version, items, laborRate: r.laborRate, paintRate: r.paintRate, totals: { parts, labor, paint, subtotal, vat, total: round2(subtotal + vat) }, note, status: "submitted", submittedAt: new Date().toISOString(), by };
}

export function repair(ctx) {
  const { cache, save, withLock, send, readJson, str, nowIso, caseDir, workshopById, pushClaim, clients, liveStream, ensureClaim } = ctx;
  const WORKSHOPS = parseAccounts(process.env.WORKSHOP_CODES, false);
  const SUPPLIERS = parseAccounts(process.env.SUPPLIER_CODES, true);
  if (!WORKSHOPS.length) console.warn("WORKSHOP_CODES is not set: no workshop can sign in.");
  if (!SUPPLIERS.length) console.warn("SUPPLIER_CODES is not set: no parts supplier can sign in.");

  // The account a code belongs to. Every entry is compared, so the time taken does not depend on which matched.
  async function account(role, code) {
    const list = role === "workshop" ? WORKSHOPS : role === "supplier" ? SUPPLIERS : [];
    let hit = null;
    const c = Buffer.from(typeof code === "string" ? code : "");
    for (const a of list) { const b = Buffer.from(a.code); if (b.length === c.length && crypto.timingSafeEqual(b, c) && !hit) hit = a; }
    if (!hit) return null;
    if (role === "supplier") return { org: hit.id, orgName: hit.name || hit.id };
    const w = await findWorkshop(hit.id);
    return { org: hit.id, orgName: w?.name || hit.id };
  }
  // A directory workshop, or a demo workshop named in WORKSHOP_CODES ("id:name:code").
  async function findWorkshop(id) {
    const w = await workshopById(id); if (w) return w;
    const a = WORKSHOPS.find((x) => x.id === id && x.name);
    return a ? { id: a.id, name: a.name, city: "" } : null;
  }

  // ---------- views ----------
  const car = (v = {}) => ({ make: v.make || "", model: v.model || "", year: v.year || null, color: v.color || "" });
  function repairSummary(c) {
    const r = c.repair; if (!r) return null;
    const q = r.quotes.at(-1);
    return { status: repairStatus(r), workshop: { id: r.workshop.id, name: r.workshop.name, city: r.workshop.city }, quote: q ? { id: q.id, version: q.version, status: q.status, total: q.totals.total } : null };
  }
  function workshopSummary(c) {
    const r = c.repair, offers = r.rfqs.reduce((a, x) => a + x.offers.length, 0);
    return { id: c.id, reference: c.reference, vehicle: { ...car(c.vehicle), plate: c.vehicle?.plate || "" }, demo: !!c.demo, status: repairStatus(r), assignedAt: r.assignedAt, updatedAt: c.updatedAt, offers };
  }
  function workshopView(c) {
    const r = c.repair, d = c.details || {};
    return {
      id: c.id, reference: c.reference, demo: !!c.demo, status: repairStatus(r),
      vehicle: { ...car(c.vehicle), plate: c.vehicle?.plate || "", vin: c.vehicle?.vin || "" },
      accident: { when: d.whenWhere?.dateTime || c.submittedAt || "", address: d.whenWhere?.address || "" },
      shots: (c.shots || []).filter(wsShot).map((s) => ({ id: s.id, damage: !!s.damage })),
      repair: r,
    };
  }
  // The supplier's view of one price request: own offer only, and the outcome once the insurer decided.
  function supplierRfq(c, rfq, sid) {
    const mine = rfq.offers.find((o) => o.supplierId === sid) || null;
    const q = c.repair.quotes.at(-1);
    let outcome = rfq.status === "open" ? "open" : "closed";
    if (mine && q?.status === "approved") outcome = q.items.some((i) => i.source?.offerId === mine.id) ? "won" : "lost";
    const won = mine && q?.status === "approved" ? q.items.filter((i) => i.source?.offerId === mine.id).map((i) => i.lineId) : [];
    return {
      id: rfq.id, at: rfq.at, status: rfq.status, outcome, won,
      vehicle: { ...car(c.vehicle), vin: c.vehicle?.vin || "" },
      workshop: { name: c.repair.workshop.name, city: c.repair.workshop.city },
      lines: rfq.lines, offers: rfq.offers.length, mine,
    };
  }
  function driverRepair(c) {
    const r = c.repair; if (!r) return null;
    const q = r.quotes.at(-1), st = repairStatus(r);
    return { workshop: { name: r.workshop.name, city: r.workshop.city }, status: st, total: st === "approved" ? q.totals.total : null };
  }

  // ---------- live ----------
  function push(c, prevOrg, hadRfqs = false) {
    const orgs = new Set([c.repair?.workshop?.id, prevOrg].filter(Boolean));
    for (const res of clients) {
      if (!liveStream(res)) continue;
      if (res.tmRole === "workshop" && orgs.has(res.tmOrg)) res.write(`event: repair\ndata: ${JSON.stringify({ id: c.id })}\n\n`);
      if (res.tmRole === "supplier" && (hadRfqs || c.repair?.rfqs?.length)) res.write(`event: rfq\ndata: {}\n\n`);
    }
    pushClaim(c, "repair");
  }

  // ---------- input ----------
  const rid = () => crypto.randomBytes(5).toString("hex");
  function cleanLines(list) {
    const seen = new Set();
    return (Array.isArray(list) ? list : []).slice(0, MAX_LINES).map((l) => {
      let id = typeof l?.id === "string" && LINE_ID.test(l.id) && !seen.has(l.id) ? l.id : rid();
      seen.add(id);
      return {
        id, part: str(l?.part, 120).trim(), action: ACTIONS.includes(l?.action) ? l.action : "repair",
        qty: Math.round(num(l?.qty, 1, 20, 1)), hours: round2(num(l?.hours, 0, 200)), paint: !!l?.paint,
        price: round2(num(l?.price, 0, 1_000_000)), note: str(l?.note, 300),
      };
    }).filter((l) => l.part);
  }
  const locked = (r) => ["submitted", "approved"].includes(repairStatus(r));

  // ---------- insurer ----------
  async function insurer(req, res, sub, id) {
    const m = req.method;
    const b = await readJson(req);
    let prevOrg = null, hadRfqs = false;
    const next = await withLock(id, async () => {
      const cur = cache.get(id), t = nowIso(), by = str(b.by, 80) || "insurer";
      ensureClaim(cur);
      if (sub === "workshop" && m === "POST") {
        const w = await findWorkshop(str(b.workshopId, 40));
        if (!w) throw fail(400, "unknown workshop");
        if (cur.repair && repairStatus(cur.repair) === "approved") throw fail(409, "the repair is already approved");
        if (cur.repair?.workshop.id === w.id) throw fail(409, "already with this workshop");
        prevOrg = cur.repair?.workshop.id || null; hadRfqs = !!cur.repair?.rfqs.length;
        const city = w.city && typeof w.city === "object" ? (w.city.ar || w.city.en || "") : str(w.city, 80);
        cur.repair = { workshop: { id: w.id, name: str(w.name, 160), city: str(city, 80) }, assignedAt: t, by, lines: [], rfqs: [], choices: {}, laborRate: 180, paintRate: 350, quotes: [] };
        cur.timeline.push({ at: t, event: prevOrg ? "repair:reassigned" : "repair:assigned", by, workshop: w.id });
      } else if (sub === "repair-decision" && m === "POST") {
        const q = cur.repair?.quotes.at(-1);
        if (!q || q.id !== b.quoteId) throw fail(409, "that quote is no longer current");
        if (q.status !== "submitted") throw fail(409, "already decided");
        const ok = b.decision === "approve", note = str(b.note, 1000).trim();
        if (!ok && !note) throw fail(400, "say why the quote is declined, so the workshop can revise it");
        q.status = ok ? "approved" : "declined"; q.decidedAt = t; q.decidedBy = by; q.insurerNote = note;
        if (ok) for (const x of cur.repair.rfqs) x.status = "closed";
        cur.timeline.push({ at: t, event: `repair:${q.status}`, by, version: q.version, total: q.totals.total });
      } else throw fail(405, "method");
      cur.updatedAt = t; await save(cur); return cur;
    });
    push(next, prevOrg, hadRfqs);
    return next;
  }

  // ---------- workshop ----------
  async function workshop(req, res, id, sub, shot, org) {
    const m = req.method;
    if (!id && m === "GET") {
      const list = [...cache.values()].filter((c) => c.repair?.workshop.id === org).map(workshopSummary).sort((a, b) => (b.updatedAt || "").localeCompare(a.updatedAt || ""));
      return send(res, 200, list);
    }
    const c0 = cache.get(id);
    if (!c0 || c0.repair?.workshop.id !== org) return send(res, 404, { error: "not one of your cases" });
    if (!sub && m === "GET") return send(res, 200, workshopView(c0));
    if (sub === "photos" && m === "GET") {
      if (!/^[A-Za-z0-9_-]{1,40}$/.test(shot || "") || !(c0.shots || []).some((s) => s.id === shot && wsShot(s))) return send(res, 404, { error: "no photo" });
      try {
        const buf = await fsp.readFile(path.join(caseDir(id), "photos", `${shot}.jpg`));
        return send(res, 200, buf, { "Content-Type": "image/jpeg", "Cache-Control": "private, max-age=86400" });
      } catch { return send(res, 404, { error: "no photo" }); }
    }
    const b = await readJson(req);
    const next = await withLock(id, async () => {
      const cur = cache.get(id), r = cur.repair, t = nowIso();
      if (!r || r.workshop.id !== org) throw fail(404, "not one of your cases");
      if (locked(r)) throw fail(409, repairStatus(r) === "approved" ? "the insurer already approved this repair" : "the quote is with the insurer; wait for the decision");
      const by = r.workshop.name;
      if (!sub && m === "PUT") {
        const before = new Map(r.lines.map((l) => [l.id, l]));
        r.lines = cleanLines(b.lines);
        for (const l of r.lines) { const p = before.get(l.id); if (p && (p.part !== l.part || p.qty !== l.qty)) delete r.choices[l.id]; }
        if (b.laborRate != null) r.laborRate = round2(num(b.laborRate, 0, 5000, r.laborRate));
        if (b.paintRate != null) r.paintRate = round2(num(b.paintRate, 0, 20000, r.paintRate));
        const ids = new Set(r.lines.filter((l) => l.action === "replace").map((l) => l.id));
        for (const k of Object.keys(r.choices)) if (!ids.has(k)) delete r.choices[k];
      } else if (sub === "rfq" && m === "POST") {
        if (r.rfqs.length >= MAX_RFQS) throw fail(409, `at most ${MAX_RFQS} price requests per case`);
        const want = new Set(Array.isArray(b.lineIds) ? b.lineIds : []);
        const lines = r.lines.filter((l) => l.action === "replace" && want.has(l.id)).map((l) => ({ lineId: l.id, part: l.part, qty: l.qty, note: l.note }));
        if (!lines.length) throw fail(400, "choose at least one part to replace");
        r.rfqs.push({ id: crypto.randomUUID(), at: t, status: "open", lines, offers: [] });
        cur.timeline.push({ at: t, event: "repair:rfq", by, parts: lines.length });
      } else if (sub === "choose" && m === "POST") {
        const lineId = str(b.lineId, 12);
        if (!r.lines.some((l) => l.id === lineId && l.action === "replace")) throw fail(400, "unknown part");
        if (b.offerId == null) delete r.choices[lineId];
        else {
          const rfq = r.rfqs.find((x) => x.offers.some((o) => o.id === b.offerId));
          const o = rfq?.offers.find((x) => x.id === b.offerId);
          const line = r.lines.find((l) => l.id === lineId);
          if (!o?.lines.some((l) => l.lineId === lineId && l.price > 0) || rfq.lines.find((l) => l.lineId === lineId)?.part !== line.part) throw fail(400, "that supplier did not price this part");
          r.choices[lineId] = { rfqId: rfq.id, offerId: o.id };
        }
      } else if (sub === "quote" && m === "POST") {
        const q = buildRepairQuote(r, str(b.note, 1000), by, r.quotes.length + 1);
        if (b.expectedTotal != null && Math.abs(Number(b.expectedTotal) - q.totals.total) > 0.01) throw fail(409, "prices changed since you checked them; review the quote and send it again");
        r.quotes.forEach((o) => { if (o.status === "submitted") o.status = "superseded"; });
        r.quotes.push(q);
        for (const x of r.rfqs) x.status = "closed"; // prices are final once the quote goes to the insurer
        cur.timeline.push({ at: t, event: "repair:submitted", by, version: q.version, total: q.totals.total });
      } else throw fail(405, "method");
      cur.updatedAt = t; await save(cur); return cur;
    });
    push(next);
    return send(res, 200, workshopView(next));
  }

  // ---------- supplier ----------
  function findRfq(rfqId) {
    for (const c of cache.values()) { const x = c.repair?.rfqs.find((r) => r.id === rfqId); if (x) return [c, x]; }
    return [null, null];
  }
  async function supplier(req, res, id, sub, org, orgName) {
    const m = req.method;
    if (!id && m === "GET") {
      const out = [];
      for (const c of cache.values()) for (const x of c.repair?.rfqs || []) if (x.status === "open" || x.offers.some((o) => o.supplierId === org)) out.push(supplierRfq(c, x, org));
      return send(res, 200, out.sort((a, b) => (b.at || "").localeCompare(a.at || "")));
    }
    if (sub !== "offer" || m !== "POST") return send(res, 405, { error: "method" });
    const [c0] = findRfq(id);
    if (!c0) return send(res, 404, { error: "unknown request" });
    const b = await readJson(req);
    const next = await withLock(c0.id, async () => {
      const cur = cache.get(c0.id), rfq = cur.repair?.rfqs.find((x) => x.id === id), t = nowIso();
      if (!rfq) throw fail(404, "unknown request");
      if (rfq.status !== "open") throw fail(409, "this price request is closed");
      const given = new Map((Array.isArray(b.lines) ? b.lines : []).map((l) => [l?.lineId, l]));
      const lines = rfq.lines.map((rl) => {
        const g = given.get(rl.lineId); const price = round2(num(g?.price, 0, 1_000_000));
        return price > 0 ? { lineId: rl.lineId, price, kind: KINDS.includes(g.kind) ? g.kind : "oem", days: Math.round(num(g.days, 0, 90, 0)), note: str(g.note, 200) } : null;
      }).filter(Boolean);
      if (!lines.length) throw fail(400, "price at least one part");
      const prev = rfq.offers.find((o) => o.supplierId === org);
      const offer = { id: prev?.id || crypto.randomUUID(), supplierId: org, supplierName: orgName, at: t, lines, note: str(b.note, 500) };
      rfq.offers = [...rfq.offers.filter((o) => o.supplierId !== org), offer];
      // A changed price no longer stands for the workshop's earlier pick of it.
      if (prev) for (const [k, ch] of Object.entries(cur.repair.choices)) if (ch.offerId === offer.id) { const a = prev.lines.find((l) => l.lineId === k), z = lines.find((l) => l.lineId === k); if (!z || a?.price !== z.price || a?.kind !== z.kind || a?.days !== z.days) delete cur.repair.choices[k]; }
      cur.timeline.push({ at: t, event: prev ? "repair:offer-updated" : "repair:offer", by: orgName });
      cur.updatedAt = t; await save(cur); return cur;
    });
    push(next);
    return send(res, 200, supplierRfq(next, next.repair.rfqs.find((x) => x.id === id), org));
  }

  const partners = async () => ({ workshops: await Promise.all(WORKSHOPS.map(async (w) => { const d = await workshopById(w.id); return { id: w.id, name: d?.name || w.name || w.id, demo: !d }; })) });
  return { account, insurer, workshop, supplier, partners, repairSummary, driverRepair, repairStatus };
}
