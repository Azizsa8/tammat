// Tammat Core: the claims record every party's app connects to.
// It owns the claim state, the legal clocks, the audit log and the event feed.
// Apps call it with their own API key, and it tells them what happened by signed webhook.
import { openStore } from "./store.mjs";
import { orgRegistry } from "./orgs.mjs";
import { ACTIONS, runClocks } from "./machine.mjs";
import { canSee, viewFor, supplierRfq } from "./views.mjs";
import { driverText } from "./messages.mjs";
import { postWebhook } from "./net.mjs";
import { hex, sha256, hmac, safeEq, fail, ApiError, str, num, oneOf, arr, phone } from "./util.mjs";

const BACKOFF_S = [0, 5, 30, 120, 600, 3600]; // a webhook is tried 6 times, then marked failed
const MAX_BODY = 256 * 1024;

export async function createCore({
  dataDir, now = () => new Date().toISOString(), notifier = null, send = postWebhook,
  config = {},
} = {}) {
  config = { cashRoute: false, driverAppUrl: "https://tammat.wasm.ink/app/", corsOrigins: [], allowLocalWebhooks: false, ...config };
  const store = await openStore(dataDir);
  const orgs = orgRegistry(store, { allowLocalWebhooks: config.allowLocalWebhooks });
  await orgs.load();
  const events = await store.readLines("events.jsonl");
  let seq = events.at(-1)?.seq || 0;
  let outbox = await store.readJson("outbox.json", []);
  // Without a real SMS or WhatsApp sender, messages go to a local file with the claim link and phone
  // number removed, so no file on disk can be used to open a driver's claim.
  const notify = notifier || ((msg) => store.appendLine("notifications.jsonl", {
    ...msg, to: msg.to.slice(0, 6) + "****" + msg.to.slice(-2), text: msg.text.replace(/tmd_[^\s&]+/g, "[link token removed]"),
  }));
  if (!notifier) console.warn("core: no SMS/WhatsApp sender set; drivers will not receive claim links");

  // ---------- events: one log, a per-org feed, webhooks and driver messages ----------

  function audienceFor(c, type, extra = []) {
    const to = new Set([c.insurerId, c.centreId, c.workshopId, c.tow?.orgId, ...extra]);
    if (type === "claim.opened" || type === "claim.closed") to.add(c.najmOrgId);
    to.delete(undefined); to.delete(null);
    return [...to];
  }

  async function record(c, type, data, extra) {
    const ev = { seq: ++seq, id: `evt_${hex(8)}`, type, claimId: c.id, at: now(), data: data || {}, to: audienceFor(c, type, extra) };
    events.push(ev);
    await store.appendLine("events.jsonl", ev);
    for (const orgId of ev.to) if (orgs.get(orgId)?.webhook) outbox.push({ eventId: ev.id, seq: ev.seq, orgId, attempts: 0, nextAt: ev.at });
    await saveOutbox();
    const text = driverText(type, { plate: c.party.vehicle.plate, insurer: orgs.get(c.insurerId)?.name || "", link: c._link || config.driverAppUrl });
    if (text) await notify({ to: c.party.driver.phone, claimId: c.id, type, text, at: ev.at });
    return ev;
  }

  // Each organisation's queue drains on its own, in order, at most 25 deliveries per run, so a slow
  // or failing app can't hold up anyone else's.
  const inFlight = new Map();
  const saveOutbox = () => store.writeJson("outbox.json", outbox.filter((j) => !j.done));
  function deliverDue() {
    const t = now(), byOrg = new Map();
    for (const job of outbox.filter((j) => !j.done && !j.failed && j.nextAt <= t)) (byOrg.get(job.orgId) || byOrg.set(job.orgId, []).get(job.orgId)).push(job);
    const runs = [...byOrg].map(([orgId, jobs]) => {
      if (!inFlight.has(orgId)) inFlight.set(orgId, drain(jobs.slice(0, 25), t).catch((e) => console.error("core: webhook delivery", e.message)).finally(() => inFlight.delete(orgId)));
      return inFlight.get(orgId);
    });
    return Promise.all(runs);
  }
  async function drain(jobs, t) {
      for (const job of jobs) {
        const org = orgs.get(job.orgId), ev = events.find((e) => e.id === job.eventId);
        if (!org?.webhook || !ev) { job.done = true; continue; }
        const body = JSON.stringify({ id: ev.id, type: ev.type, claimId: ev.claimId, occurredAt: ev.at, data: ev.data });
        const ts = Math.floor(Date.parse(t) / 1000);
        let ok = false, error = "";
        try {
          const headers = { "Content-Type": "application/json", "Tammat-Event-Id": ev.id, "Tammat-Signature": `t=${ts},v1=${hmac(org.webhook.secret, `${ts}.${body}`)}` };
          // Redirects are not followed: a 3xx counts as a failed delivery.
          const status = await send(org.webhook.url, headers, body, { allowLocal: config.allowLocalWebhooks });
          ok = status >= 200 && status < 300;
          if (!ok) error = `HTTP ${status}`;
        } catch (e) { error = e.message; }
        job.attempts++;
        if (ok) job.done = true;
        else if (job.attempts >= BACKOFF_S.length) Object.assign(job, { failed: true, lastError: error });
        else Object.assign(job, { nextAt: new Date(Date.parse(t) + BACKOFF_S[job.attempts] * 1000).toISOString(), lastError: error });
        await saveOutbox();
        if (!ok) break; // keep this org's order: later events wait for the retry
      }
      outbox = outbox.filter((j) => !j.done);
  }

  // ---------- audit log: each entry carries the hash of the one before it ----------

  function appendAudit(c, actor, action, payload, at) {
    const prevHash = c.audit.at(-1)?.hash || "genesis";
    const entry = { seq: c.audit.length + 1, at, actor: { type: actor.type, id: actor.id }, action, payload, prevHash };
    entry.hash = sha256(prevHash + JSON.stringify(entry));
    c.audit.push(entry);
  }
  function auditIntact(c) {
    let prev = "genesis";
    for (const e of c.audit) {
      const { hash, ...rest } = e;
      if (rest.prevHash !== prev || sha256(prev + JSON.stringify(rest)) !== hash) return false;
      prev = hash;
    }
    return true;
  }

  // ---------- Najm issues an accident; Core opens one claim per car ----------

  function resolveInsurer(ref) {
    if (typeof ref !== "string" || !ref.trim()) return null;
    const r = ref.trim().toLowerCase();
    return orgs.list("insurer").find((o) => o.id === ref.trim() || (o.settings?.code && o.settings.code.toLowerCase() === r));
  }

  async function issueAccident(actor, p) {
    if (actor.type !== "najm") fail(403, "not_your_step", "Only Najm issues accident reports.", "Send this from the Najm system.");
    const reference = str(p.reference, "reference", { max: 40 });
    // One report at a time per reference, so a retried send can't open the claims twice.
    return store.withLock(`accident:${actor.id}:${reference}`, () => openAccident(actor, p, reference));
  }

  async function openAccident(actor, p, reference) {
    const dup = [...store.accidents.values()].find((a) => a.najmOrgId === actor.id && a.reference === reference);
    if (dup) return { status: 200, body: { accident: dup, claims: dup.claimIds.map((id) => viewFor(actor, store.claims.get(id), orgs)), skipped: dup.skipped, duplicate: true } };
    const occurredAt = str(p.occurredAt, "occurredAt", { max: 40 });
    if (Number.isNaN(Date.parse(occurredAt)) || Date.parse(occurredAt) > Date.parse(now()) + 3600e3)
      fail(400, "bad_field", "occurredAt must be a past date and time.", "Send when the accident happened, as an ISO date and time.");
    const location = { city: str(p.location?.city, "location.city", { max: 80 }), text: str(p.location?.text, "location.text", { max: 200, required: false }) };
    const parties = arr(p.parties, "parties", { min: 1, max: 6 }).map((x, i) => {
      const k = `parties[${i}]`;
      const ins = resolveInsurer(x.policy?.insurer);
      if (!ins) fail(422, "insurer_not_connected", `${k}.policy.insurer is not an insurer connected to Tammat.`, "Connect that insurer first, then send the report again.");
      return {
        index: i, liability: num(x.liability, `${k}.liability`, { min: 0, max: 100 }),
        driver: { name: str(x.driver?.name, `${k}.driver.name`, { max: 120 }), phone: phone(x.driver?.phone, `${k}.driver.phone`) },
        vehicle: {
          plate: str(x.vehicle?.plate, `${k}.vehicle.plate`, { max: 20 }), vin: str(x.vehicle?.vin, `${k}.vehicle.vin`, { max: 17, required: false }),
          make: str(x.vehicle?.make, `${k}.vehicle.make`, { max: 40 }), model: str(x.vehicle?.model, `${k}.vehicle.model`, { max: 40 }),
          year: num(x.vehicle?.year, `${k}.vehicle.year`, { min: 1960, max: 2030, int: true }), color: str(x.vehicle?.color, `${k}.vehicle.color`, { max: 30, required: false }),
        },
        policy: { type: oneOf(x.policy?.type, `${k}.policy.type`, ["comprehensive", "tpl"]), insurerId: ins.id, number: str(x.policy?.number, `${k}.policy.number`, { max: 40, required: false }) },
      };
    });
    const total = parties.reduce((s, x) => s + x.liability, 0);
    if (Math.abs(total - 100) > 0.01) fail(400, "liability_total", `Najm's liability shares add up to ${total}, not 100.`, "Check the shares on the report and send it again.");

    const at = now();
    const accident = { id: `acc-${hex(6)}`, reference, najmOrgId: actor.id, occurredAt: new Date(occurredAt).toISOString(), location, issuedAt: at, parties: parties.map(({ index, liability, vehicle }) => ({ index, liability, plate: vehicle.plate })), claimIds: [], skipped: [] };
    const liability = parties.map(({ index, liability }) => ({ party: index, percent: liability }));
    const opened = [];
    for (const party of parties) {
      // Who pays follows Najm's shares: a comprehensive policy claims on its own insurer;
      // a third-party policy claims on the insurer of the other party with the largest share.
      let insurerId, kind;
      if (party.policy.type === "comprehensive") { insurerId = party.policy.insurerId; kind = "comprehensive"; }
      else {
        const other = parties.filter((x) => x !== party && x.liability > 0).sort((a, b) => b.liability - a.liability)[0];
        if (!other) { accident.skipped.push({ party: party.index, reason: "third_party_only_no_other_share", message: "This car has third-party cover only and Najm gave no share to another party, so no insurer pays for its repair." }); continue; }
        insurerId = other.policy.insurerId; kind = "tpl";
      }
      const id = `clm-${hex(6)}`, token = `tmd_${id}.${hex(24)}`;
      const c = {
        id, version: 1, createdAt: at, updatedAt: at, status: "opened", kind, route: null,
        accidentId: accident.id, najmOrgId: actor.id, najmReference: reference, occurredAt: accident.occurredAt, location,
        party, liability, insurerId, policy: { ...party.policy },
        driverTokenHash: sha256(token), timeline: [], audit: [], clocks: [],
      };
      appendAudit(c, actor, "accident.issue", { reference, party: party.index, liability }, at);
      c.timeline.push({ at, type: "claim.opened", by: "najm" });
      runClocks(c, "claim.opened", at);
      c._link = `${config.driverAppUrl}#claim=${id}&t=${token}`;
      await store.saveClaim({ ...c, _link: undefined });
      accident.claimIds.push(id);
      opened.push({ c, token });
    }
    await store.saveAccident(accident);
    for (const { c } of opened) { await record(c, "claim.opened", { accidentId: accident.id }); delete c._link; }
    deliverDue();
    return { status: 201, body: { accident, claims: opened.map(({ c }) => viewFor(actor, c, orgs)), skipped: accident.skipped, _driverTokens: opened.map(({ c, token }) => ({ claimId: c.id, token })) } };
  }

  // ---------- every other step: one action on one claim ----------

  async function act(actor, claimId, name, payload, ifMatch) {
    const spec = ACTIONS[name];
    if (!spec) fail(404, "unknown_action", `${name} is not a step Core knows.`, "See packages/contracts/openapi.yaml for the list of actions.");
    return store.withLock(claimId, async () => {
      const c = store.claims.get(claimId);
      if (!c || !canSee(actor, c)) fail(404, "claim_not_found", "No claim with this id is visible to you.", "Check the id on your list of claims.");
      if (!spec.by.includes(actor.type)) fail(403, "not_your_step", `${name} is a step for the ${spec.by.join(" or ")}.`, "Open the steps your app shows for this claim.");
      if (ifMatch != null && String(c.version) !== String(ifMatch)) fail(409, "version_conflict", "Someone changed this claim since you loaded it.", "Reload the claim and try again.");
      const okFrom = typeof spec.from === "function" ? spec.from(c.status) : spec.from.includes(c.status);
      if (!okFrom) fail(409, "wrong_status", `The claim is at "${c.status}", so ${name} can't happen now.`, "Reload the claim to see its current step.");
      const at = now(), draft = structuredClone(c);
      const out = spec.apply(draft, payload || {}, { now: at, actor, orgs, config }) || {};
      if (spec.to) draft.status = spec.to;
      draft.version++; draft.updatedAt = at;
      const emitted = [{ type: out.type || spec.event, data: out.data, audience: out.audience }, ...(out.more || [])];
      appendAudit(draft, actor, name, payload || {}, at);
      for (const e of emitted) { draft.timeline.push({ at, type: e.type, by: actor.type }); runClocks(draft, e.type, at); }
      await store.saveClaim(draft);
      for (const e of emitted) await record(draft, e.type, e.data, e.audience);
      deliverDue();
      return viewFor(actor, draft, orgs);
    });
  }

  // ---------- legal clocks: a missed deadline is an event everyone involved receives ----------

  async function sweep() {
    const t = now();
    for (const id of store.claims.keys()) {
      await store.withLock(id, async () => {
        const c = store.claims.get(id);
        if (!c || c.status === "closed" || c.status === "rejected") return;
        const due = (c.clocks || []).filter((k) => !k.stoppedAt && !k.breachedAt && k.dueAt <= t);
        if (!due.length) return;
        const draft = structuredClone(c), fired = [];
        for (const k of draft.clocks.filter((x) => due.some((d) => d.name === x.name && d.startedAt === x.startedAt))) {
          if (k.window) { Object.assign(k, { stoppedAt: k.dueAt, stoppedBy: "expired", expiredAt: t }); fired.push({ type: "clock.expired", data: { clock: k.name } }); }
          else { k.breachedAt = t; fired.push({ type: "clock.breached", data: { clock: k.name, owner: k.owner } }); }
        }
        draft.version++; draft.updatedAt = t;
        for (const e of fired) { draft.timeline.push({ at: t, type: e.type, by: "core" }); appendAudit(draft, { type: "core", id: "core" }, e.type, e.data, t); }
        await store.saveClaim(draft);
        for (const e of fired) await record(draft, e.type, e.data);
      });
    }
    await deliverDue();
  }

  // ---------- HTTP ----------

  function authenticate(req) {
    const h = req.headers.authorization || "";
    const d = /^Bearer (tmd_(clm-[0-9a-f]{12})\.[0-9a-f]{48})$/.exec(h);
    if (d) {
      const c = store.claims.get(d[2]);
      return c && safeEq(c.driverTokenHash, sha256(d[1])) ? { type: "driver", id: `driver:${c.id}`, claimId: c.id } : null;
    }
    const o = orgs.authenticate(h);
    if (o && req.headers.origin) fail(403, "keys_server_only", "Organisation keys must stay on your server, not in a browser.", "Call Core from your app's server.");
    return o ? { type: o.type, id: o.id, name: o.name } : null;
  }

  const readBody = (req) => new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on("data", (ch) => { size += ch.length; if (size > MAX_BODY) { reject(new ApiError(413, "too_large", "The request body is over 256 KB.", "Send less data in one request.")); req.destroy(); } else chunks.push(ch); });
    req.on("end", () => {
      if (!chunks.length) return resolve({});
      try { resolve(JSON.parse(Buffer.concat(chunks).toString("utf8"))); } catch { reject(new ApiError(400, "bad_json", "The body is not valid JSON.", "Send a JSON object.")); }
    });
    req.on("error", reject);
  });

  async function route(req, actor, url) {
    const parts = url.pathname.split("/").filter(Boolean); // ["v1", ...]
    const [, a, b, c2, d] = parts;
    const m = req.method;
    if (m === "GET" && a === "me") return { body: { type: actor.type, id: actor.id, name: actor.name || null } };
    if (m === "POST" && a === "accidents" && !b) return issueAccident(actor, await readBody(req));
    if (a === "claims" && !b && m === "GET") {
      const list = [...store.claims.values()].filter((c) => canSee(actor, c)).sort((x, y) => (x.updatedAt < y.updatedAt ? 1 : -1));
      return { body: { claims: list.map((c) => viewFor(actor, c, orgs)) } };
    }
    if (a === "claims" && b && !c2 && m === "GET") {
      const c = store.claims.get(b);
      if (!c || !canSee(actor, c)) fail(404, "claim_not_found", "No claim with this id is visible to you.", "Check the id on your list of claims.");
      return { body: viewFor(actor, c, orgs) };
    }
    if (a === "claims" && b && c2 === "audit" && m === "GET") {
      const c = store.claims.get(b);
      if (!c || !canSee(actor, c) || !["insurer", "driver"].includes(actor.type)) fail(404, "claim_not_found", "No audit log for this claim is visible to you.", "Ask the insurer for it.");
      // The insurer sees every entry in full. The driver sees every step and its hash, and the
      // details only of steps the driver, Najm or Core took (no supplier prices, no internal notes).
      const entries = actor.type === "insurer" ? c.audit : c.audit.map(({ seq, at, actor: who, action, prevHash, hash, payload }) =>
        ["driver", "najm", "core"].includes(who.type) ? { seq, at, actor: { type: who.type }, action, prevHash, hash, payload } : { seq, at, actor: { type: who.type }, action, details: "hidden" });
      // Hashes of hidden steps are not sent: with the inputs known, a hash could be used to guess them.
      // `intact` is checked here on the full log.
      return { body: { claimId: c.id, intact: auditIntact(c), entries } };
    }
    if (a === "claims" && b && c2 === "actions" && d && m === "POST") {
      return { body: await act(actor, b, d, await readBody(req), req.headers["if-match"]) };
    }
    if (a === "rfqs" && m === "GET") {
      if (actor.type !== "supplier") fail(403, "not_your_step", "Only parts suppliers have a list of parts requests.", "Use /v1/claims.");
      const out = [];
      for (const c of store.claims.values()) for (const r of c.rfqs || []) if (r.supplierIds.includes(actor.id)) out.push(supplierRfq(c, r, actor.id, orgs));
      return { body: { rfqs: out.sort((x, y) => (x.issuedAt < y.issuedAt ? 1 : -1)) } };
    }
    if (a === "orgs" && m === "GET") {
      const type = url.searchParams.get("type");
      const allowed = actor.type === "insurer" ? ["centre", "workshop", "supplier", "tow"] : actor.type === "driver" ? ["centre"] : [];
      if (!allowed.includes(type)) fail(403, "not_allowed", `You can't list ${type || "these"} organisations.`, `Ask for one of: ${allowed.join(", ") || "none"}.`);
      return { body: { orgs: orgs.list(type).map((o) => ({ id: o.id, type: o.type, name: o.name, city: o.settings?.city || null })) } };
    }
    if (a === "webhook" && m === "PUT") {
      if (actor.type === "driver") fail(403, "not_allowed", "Drivers don't receive webhooks.", "Use the app.");
      const secret = await orgs.setWebhook(actor.id, str((await readBody(req)).url, "url", { max: 300 }));
      return { body: { url: orgs.get(actor.id).webhook.url, secret, note: "Shown once. Verify each delivery: HMAC-SHA256 of `${t}.${body}` with this secret must equal v1 in the Tammat-Signature header." } };
    }
    if (a === "events" && m === "GET") {
      const after = num(url.searchParams.get("after") ?? 0, "after", { min: 0, max: 1e12, int: true });
      const limit = num(url.searchParams.get("limit") ?? 100, "limit", { min: 1, max: 500, int: true });
      const mine = (e) => (actor.type === "driver" ? e.claimId === actor.claimId : e.to.includes(actor.id));
      const list = events.filter((e) => e.seq > after && mine(e)).slice(0, limit).map(({ to, ...e }) => e);
      return { body: { events: list, next: list.at(-1)?.seq ?? after } };
    }
    fail(404, "not_found", `${m} ${url.pathname} is not part of the Core API.`, "See packages/contracts/openapi.yaml.");
  }

  async function handler(req, res) {
    const url = URL.canParse(req.url, "http://core") ? new URL(req.url, "http://core") : null;
    const origin = req.headers.origin;
    const cors = origin && config.corsOrigins.includes(origin);
    const send = (status, body) => {
      const headers = { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff" };
      if (cors) Object.assign(headers, { "Access-Control-Allow-Origin": origin, Vary: "Origin" });
      res.writeHead(status, headers); res.end(JSON.stringify(body));
    };
    try {
      if (req.method === "OPTIONS" && cors) {
        res.writeHead(204, { "Access-Control-Allow-Origin": origin, "Access-Control-Allow-Methods": "GET, POST, PUT", "Access-Control-Allow-Headers": "Authorization, Content-Type, If-Match", "Access-Control-Max-Age": "600", Vary: "Origin" });
        return res.end();
      }
      if (!url) fail(400, "bad_url", "The request address could not be read.", "Check the path and try again.");
      await orgs.refresh();
      if (url.pathname === "/v1/health") return send(200, { ok: true, claims: store.claims.size, orgs: orgs.list().length });
      if (!url.pathname.startsWith("/v1/")) fail(404, "not_found", "This address is not part of the Core API.", "API paths start with /v1/.");
      const actor = authenticate(req);
      if (!actor) fail(401, "sign_in", "The API key or claim link is missing or not valid.", "Send your organisation's key as `Authorization: Bearer tmk_…`, or open the claim link again.");
      const out = await route(req, actor, url);
      const { _driverTokens, ...body } = out.body;
      send(out.status || 200, body);
    } catch (e) {
      if (e instanceof ApiError) return send(e.status, { error: { code: e.code, message: e.message, next: e.next } });
      console.error(e);
      send(500, { error: { code: "server_error", message: "Core hit an unexpected error.", next: "Reload the claim to see whether your change went through, then try again." } });
    }
  }

  return { handler, sweep, deliverDue, issueAccident, act, orgs, store, events: () => events, outbox: () => outbox, auditIntact };
}
