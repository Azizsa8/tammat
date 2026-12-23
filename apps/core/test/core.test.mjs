// End-to-end test of Tammat Core over HTTP: every party uses its own key, as a separate app would.
import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createCore } from "../lib/core.mjs";
import { addWorkingDays, hmac } from "../lib/util.mjs";

let clock = "2026-12-23T08:00:00.000Z"; // a Wednesday
const tick = (min) => { clock = new Date(Date.parse(clock) + min * 60e3).toISOString(); };
const texts = [], hooks = [];
let dir, core, srv, hookSrv, base, hookBase;
const K = {}, ID = {}, SECRET = {};

async function call(key, method, path, body, headers = {}) {
  const r = await fetch(base + path, {
    method, body: body ? JSON.stringify(body) : undefined,
    headers: { ...(key ? { Authorization: `Bearer ${key}` } : {}), ...(body ? { "Content-Type": "application/json" } : {}), ...headers },
  });
  return { s: r.status, j: await r.json() };
}
const act = (key, claimId, action, body, headers) => call(key, "POST", `/v1/claims/${claimId}/actions/${action}`, body, headers);
const driverToken = (claimId) => {
  const t = texts.find((x) => x.claimId === claimId && x.type === "claim.opened");
  return /t=(tmd_[^\s]+)/.exec(t.text)[1];
};
const accident = (reference, parties) => ({
  reference, occurredAt: "2026-12-23T06:30:00Z", location: { city: "Riyadh", text: "King Fahd Rd" },
  parties: parties.map(([liability, type, plate, phone]) => ({
    liability, driver: { name: `Driver ${plate}`, phone }, vehicle: { plate, vin: `VIN${plate}`.padEnd(17, "0"), make: "Toyota", model: "Camry", year: 2023, color: "white" },
    policy: { type, insurer: "INS-A" },
  })),
});

before(async () => {
  dir = await mkdtemp(join(tmpdir(), "tammat-core-"));
  core = await createCore({ dataDir: dir, now: () => clock, notifier: (m) => texts.push(m), config: { allowLocalWebhooks: true, driverAppUrl: "https://app.test/" } });
  srv = createServer(core.handler).listen(0);
  base = `http://127.0.0.1:${srv.address().port}`;
  hookSrv = createServer((req, res) => {
    let b = ""; req.on("data", (c) => (b += c)).on("end", () => { hooks.push({ path: req.url, sig: req.headers["tammat-signature"], body: b }); res.end("ok"); });
  }).listen(0);
  hookBase = `http://127.0.0.1:${hookSrv.address().port}`;
  for (const [k, type, name, settings] of [
    ["najm", "najm", "Najm stand-in"], ["ins", "insurer", "Demo Insurer", { code: "INS-A" }], ["centre", "centre", "Demo Centre"],
    ["ws", "workshop", "Demo Workshop"], ["ws2", "workshop", "Other Workshop"], ["supA", "supplier", "Supplier A"], ["supB", "supplier", "Supplier B"], ["tow", "tow", "Demo Tow"],
  ]) {
    const { org, key } = await core.orgs.create({ type, name, settings });
    K[k] = key; ID[k] = org.id;
  }
  for (const k of ["ins", "supA"]) SECRET[k] = (await call(K[k], "PUT", "/v1/webhook", { url: `${hookBase}/${k}` })).j.secret;
});
after(async () => { await core.deliverDue(); srv.close(); hookSrv.close(); await rm(dir, { recursive: true, force: true }); });

test("working days skip Friday and Saturday", () => {
  assert.equal(addWorkingDays("2026-12-24T09:00:00Z", 1).slice(0, 10), "2026-12-27"); // Thu -> Sun
  assert.equal(addWorkingDays("2026-12-23T09:00:00Z", 3).slice(0, 10), "2026-12-28"); // Wed -> Mon
});

test("keys: missing, wrong, and org keys from a browser are refused", async () => {
  assert.equal((await call(null, "GET", "/v1/claims")).s, 401);
  assert.equal((await call("tmk_insurer-00000000." + "0".repeat(48), "GET", "/v1/claims")).s, 401);
  const r = await call(K.ins, "GET", "/v1/claims", null, { Origin: "https://evil.test" });
  assert.equal(r.s, 403);
  assert.equal(r.j.error.code, "keys_server_only");
  assert.ok(r.j.error.next);
  assert.equal((await call(K.ins, "PUT", "/v1/webhook", { url: "https://10.0.0.5/hook" })).s, 400);
});

let claimId, drv, rfqId;

test("Najm issues an accident: one claim per car, routed by Najm's shares", async () => {
  assert.equal((await call(K.ins, "POST", "/v1/accidents", accident("NJ-0", [[100, "tpl", "AAA1", "0501111111"]]))).s, 403);
  const bad = await call(K.najm, "POST", "/v1/accidents", accident("NJ-X", [[50, "comprehensive", "AAA1", "0501111111"], [40, "tpl", "BBB2", "0502222222"]]));
  assert.equal(bad.s, 400);
  assert.equal(bad.j.error.code, "liability_total");
  const r = await call(K.najm, "POST", "/v1/accidents", accident("NJ-1", [[0, "comprehensive", "AAA1", "0501111111"], [100, "tpl", "BBB2", "0502222222"]]));
  assert.equal(r.s, 201);
  assert.equal(r.j.claims.length, 1);
  assert.equal(r.j.claims[0].kind, "comprehensive");
  assert.equal(r.j.skipped[0].reason, "third_party_only_no_other_share");
  assert.equal(r.j._driverTokens, undefined, "driver tokens never go back to Najm");
  claimId = r.j.claims[0].id;
  assert.equal((await call(K.najm, "POST", "/v1/accidents", accident("NJ-1", [[0, "comprehensive", "AAA1", "0501111111"], [100, "tpl", "BBB2", "0502222222"]]))).j.duplicate, true);
  drv = driverToken(claimId);
  assert.match(texts[0].text, /AAA1/);
  assert.equal(texts[0].to, "+966501111111");
  const d = await call(drv, "GET", "/v1/claims");
  assert.equal(d.j.claims.length, 1);
  assert.deepEqual(d.j.claims[0].liability.map((x) => x.percent), [0, 100]);
});

test("only the insurer, Najm and the driver can see a new claim", async () => {
  assert.equal((await call(K.ins, "GET", `/v1/claims/${claimId}`)).s, 200);
  for (const k of ["ws", "supA", "centre"]) assert.equal((await call(K[k], "GET", `/v1/claims/${claimId}`)).s, 404, k);
  const najm = (await call(K.najm, "GET", `/v1/claims/${claimId}`)).j;
  assert.equal(najm.party, undefined);
});

test("driver books the centre; centre issues a priced report; insurer accepts", async () => {
  const centres = (await call(drv, "GET", "/v1/orgs?type=centre")).j.orgs;
  assert.equal(centres[0].id, ID.centre);
  assert.equal((await act(drv, claimId, "assessment.book", { centreId: ID.centre, at: "2026-12-24T07:00:00Z" })).j.status, "assessment_booked");
  assert.equal((await act(K.ins, claimId, "claim.accept", {})).j.error.code, "wrong_status");
  tick(60 * 24);
  const a = await act(K.centre, claimId, "assessment.issue", {
    labourRate: 150, paintRate: 350, photos: ["a".repeat(64)],
    lines: [
      { part: "Front bumper", action: "replace", qty: 1, partPrice: 1500, hours: 3, paint: true },
      { part: "Headlamp L", action: "replace", qty: 1, partPrice: 900, hours: 1 },
      { part: "Fender L", action: "repair", hours: 4, paint: true },
    ],
  });
  assert.equal(a.s, 200);
  assert.equal(a.j.assessment.totals.total, 4945); // (2400 + 1200 + 700) * 1.15
  assert.equal((await act(K.ins, claimId, "claim.accept", { deductible: 1000 })).j.route, "repair");
  const c = (await call(K.ins, "GET", `/v1/claims/${claimId}`)).j;
  assert.equal(c.clocks.find((k) => k.name === "acknowledge").stoppedBy, "claim.accepted");
  const settle = c.clocks.find((k) => k.name === "settle");
  assert.equal(settle.days, 15);
  assert.equal(settle.stoppedAt, undefined);
});

test("insurer assigns a workshop and sends the parts request", async () => {
  await act(K.ins, claimId, "repair.assign", { workshopId: ID.ws });
  const ws = await call(K.ws, "GET", `/v1/claims/${claimId}`);
  assert.equal(ws.s, 200);
  assert.ok(!JSON.stringify(ws.j).includes("+96650"), "workshop never sees the driver's phone");
  assert.equal((await call(K.ws2, "GET", `/v1/claims/${claimId}`)).s, 404);
  assert.equal((await act(K.ws, claimId, "rfq.issue", { supplierIds: [ID.supA] })).j.error.code, "not_your_step");
  const r = await act(K.ins, claimId, "rfq.issue", { supplierIds: [ID.supA, ID.supB], hours: 24 });
  assert.equal(r.j.status, "rfq_open");
  rfqId = r.j.rfqs[0].id;
  const list = (await call(K.supA, "GET", "/v1/rfqs")).j.rfqs;
  assert.equal(list.length, 1);
  assert.equal(list[0].vehicle.plate, undefined, "suppliers see the car, not the plate");
  assert.ok(!JSON.stringify(list).includes("Driver"), "suppliers never see the driver");
  assert.equal(list[0].lines.length, 2);
});

test("webhooks are signed and carry no personal data", async () => {
  await core.deliverDue();
  const h = hooks.find((x) => x.path === "/supA" && JSON.parse(x.body).type === "rfq.issued");
  assert.ok(h, "supplier A got rfq.issued");
  const [, t, v1] = /^t=(\d+),v1=([0-9a-f]{64})$/.exec(h.sig);
  assert.equal(hmac(SECRET.supA, `${t}.${h.body}`), v1);
  const body = JSON.parse(h.body);
  assert.deepEqual(Object.keys(body).sort(), ["claimId", "data", "id", "occurredAt", "type"]);
  assert.ok(hooks.some((x) => x.path === "/ins" && JSON.parse(x.body).type === "claim.opened"));
});

test("suppliers quote; the assessed price is the ceiling", async () => {
  const lines = (await call(K.supA, "GET", "/v1/rfqs")).j.rfqs[0].lines;
  const [bumper, lamp] = lines.map((l) => l.lineId);
  assert.equal((await act(K.supA, claimId, "rfq.quote", { rfqId, lines: [{ lineId: bumper, price: 1400, kind: "oem", days: 2 }, { lineId: lamp, price: 950, kind: "aftermarket", days: 1 }] })).s, 200);
  assert.equal((await act(K.supB, claimId, "rfq.quote", { rfqId, lines: [{ lineId: bumper, price: 1300, kind: "aftermarket", days: 3 }, { lineId: lamp, price: 800, kind: "oem", days: 2 }] })).s, 200);
  const sB = (await call(K.supB, "GET", `/v1/claims/${claimId}`)).j;
  assert.equal(sB.rfqs[0].myQuote.supplierId, ID.supB);
  assert.ok(!/"price":(950|1400)\b/.test(JSON.stringify(sB)), "a supplier never sees another supplier's prices");
  const over = await act(K.ins, claimId, "plan.propose", { choices: [{ lineId: bumper, supplierId: ID.supA, rfqId }, { lineId: lamp, supplierId: ID.supA, rfqId }] });
  assert.equal(over.s, 409);
  assert.equal(over.j.error.code, "above_ceiling");
});

test("hidden damage: a supplement needs photos and the insurer's approval", async () => {
  assert.equal((await act(K.ws, claimId, "vehicle.receive", {})).s, 200);
  assert.equal((await act(K.ws, claimId, "supplement.request", { part: "Bumper bracket", action: "repair", hours: 2, reason: "Cracked behind the bumper", photos: [] })).s, 400);
  const s = await act(K.ws, claimId, "supplement.request", { part: "Bumper bracket", action: "repair", hours: 2, reason: "Cracked behind the bumper", photos: ["b".repeat(64)] });
  const supId = s.j.supplements[0].id;
  assert.equal((await act(K.ins, claimId, "supplement.decide", { supplementId: supId, decision: "decline" })).s, 400, "a decline needs a note");
  assert.equal((await act(K.ins, claimId, "supplement.decide", { supplementId: supId, decision: "approve" })).s, 200);
});

let planVersion;
test("insurer proposes the plan; the driver must accept non-OEM parts", async () => {
  const lines = (await call(K.supA, "GET", "/v1/rfqs")).j.rfqs[0].lines.map((l) => l.lineId);
  const p = await act(K.ins, claimId, "plan.propose", { choices: lines.map((lineId) => ({ lineId, supplierId: ID.supB, rfqId })) });
  assert.equal(p.s, 200);
  const t = p.j.plan.totals;
  assert.equal(t.parts, 2100);
  assert.equal(t.labour, 1500); // (3 + 1 + 4 + 2) hours * 150
  assert.equal(t.total, 4945); // (2100 + 1500 + 700) * 1.15
  assert.equal(t.deductibleShare, 0, "Najm gave this driver 0%, so no deductible");
  assert.equal(p.j.plan.needsDriver, true);
  planVersion = p.j.plan.version;
  assert.equal((await act(K.ins, claimId, "repair.authorize", {})).j.error.code, "needs_driver");
  assert.equal((await act(drv, claimId, "plan.accept", { planVersion: planVersion + 1 })).j.error.code, "plan_changed");
  assert.equal((await act(drv, claimId, "plan.accept", { planVersion })).j.status, "plan_accepted");
});

test("authorising issues the purchase order and the work order", async () => {
  const v = (await call(K.ins, "GET", `/v1/claims/${claimId}`)).j.version;
  assert.equal((await act(K.ins, claimId, "repair.authorize", {}, { "If-Match": String(v - 1) })).j.error.code, "version_conflict");
  const a = await act(K.ins, claimId, "repair.authorize", {}, { "If-Match": String(v) });
  assert.equal(a.j.status, "authorized");
  assert.equal(a.j.orders.length, 1);
  assert.equal(a.j.orders[0].supplierId, ID.supB);
  assert.equal(a.j.clocks.find((k) => k.name === "settle").stoppedBy, "repair.authorized");
  const outcomeA = (await call(K.supA, "GET", "/v1/rfqs")).j.rfqs[0].outcome;
  const outcomeB = (await call(K.supB, "GET", "/v1/rfqs")).j.rfqs[0];
  assert.equal(outcomeA, "lost");
  assert.equal(outcomeB.outcome, "won");
  assert.equal(outcomeB.wonLines.length, 2);
});

test("parts, repair, delivery and payment close the claim", async () => {
  const orderId = (await call(K.supB, "GET", `/v1/claims/${claimId}`)).j.orders[0].id;
  assert.equal((await act(K.supB, claimId, "parts.ship", { orderId })).s, 200);
  assert.equal((await act(K.ws, claimId, "vehicle.ready", {})).j.error.code, "parts_missing");
  assert.equal((await act(K.ws, claimId, "parts.receive", { orderId })).s, 200);
  assert.equal((await act(K.ws, claimId, "repair.status", { stage: "bodywork" })).j.status, "in_repair");
  assert.equal((await act(K.ws, claimId, "vehicle.ready", {})).j.status, "ready");
  assert.ok(texts.some((x) => x.claimId === claimId && x.type === "vehicle.ready"));
  assert.equal((await act(drv, claimId, "vehicle.deliver", { accepted: true, signedName: "Driver AAA1" })).j.status, "delivered");
  const paid = await act(K.ins, claimId, "payment.release", {});
  assert.equal(paid.j.status, "closed");
  const pay = Object.fromEntries(paid.j.payments.map((x) => [x.payee, x.amount]));
  assert.equal(pay[ID.supB], 2415); // 2100 + VAT
  assert.equal(pay[ID.ws], 2530); // 4945 - 2415
});

test("the audit log records every step and detects tampering", async () => {
  const a = (await call(K.ins, "GET", `/v1/claims/${claimId}/audit`)).j;
  assert.equal(a.intact, true);
  assert.ok(a.entries.some((e) => e.action === "rfq.quote" && e.actor.id === ID.supA && e.payload.lines[0].price === 1400));
  assert.equal((await call(K.ws, "GET", `/v1/claims/${claimId}/audit`)).s, 404);
  const c = structuredClone(core.store.claims.get(claimId));
  c.audit.find((e) => e.action === "rfq.quote").payload.lines[0].price = 1;
  assert.equal(core.auditIntact(c), false);
});

test("each org's event feed holds only its own events", async () => {
  const a = (await call(K.supA, "GET", "/v1/events")).j.events.map((e) => e.type);
  assert.ok(a.includes("rfq.issued") && a.includes("repair.authorized"));
  assert.ok(!a.includes("vehicle.ready") && !a.includes("po.issued") && !a.includes("claim.opened"));
  const b = (await call(K.supB, "GET", "/v1/events")).j.events.map((e) => e.type);
  assert.ok(b.includes("po.issued"));
  const ws2 = (await call(K.ws2, "GET", "/v1/events")).j.events;
  assert.equal(ws2.length, 0);
});

test("a missed legal deadline raises clock.breached", async () => {
  const r = await call(K.najm, "POST", "/v1/accidents", accident("NJ-2", [[0, "tpl", "CCC3", "0503333333"], [100, "tpl", "DDD4", "0504444444"]]));
  assert.equal(r.j.claims[0].kind, "tpl", "a third-party policy claims on the other party's insurer");
  const id = r.j.claims[0].id;
  tick(60 * 24 * 8);
  await core.sweep();
  const ev = (await call(K.ins, "GET", "/v1/events")).j.events.find((e) => e.claimId === id && e.type === "clock.breached");
  assert.equal(ev.data.clock, "acknowledge");
  await core.sweep();
  assert.equal(core.events().filter((e) => e.claimId === id && e.type === "clock.breached").length, 1, "a breach fires once");
});

test("cash settlement is off in the pilot", async () => {
  const id = core.events().filter((e) => e.type === "claim.opened").at(-1).claimId;
  const d = driverToken(id);
  await act(d, id, "assessment.book", { centreId: ID.centre, at: "2027-01-05T07:00:00Z" });
  await act(K.centre, id, "assessment.issue", { labourRate: 150, lines: [{ part: "Door", action: "repair", hours: 2 }] });
  await act(K.ins, id, "claim.accept", {});
  const r = await act(d, id, "route.choose", { route: "cash" });
  assert.equal(r.j.error.code, "cash_route_off");
  assert.equal((await act(d, id, "route.choose", { route: "repair" })).j.route, "repair");
});

test("webhook addresses: private targets are refused, including after DNS", async () => {
  const { isPrivateAddress, postWebhook } = await import("../lib/net.mjs");
  for (const ip of ["10.1.2.3", "127.0.0.1", "169.254.169.254", "100.86.158.23", "::1", "fd00::1", "fe80::1", "::ffff:192.168.1.1"]) assert.equal(isPrivateAddress(ip), true, ip);
  for (const ip of ["8.8.8.8", "2606:4700::1111"]) assert.equal(isPrivateAddress(ip), false, ip);
  for (const url of ["https://[::ffff:10.0.0.1]/h", "https://169.254.169.254./h", "https://LOCALHOST/h", "https://intranet/h"])
    assert.equal((await call(K.ins, "PUT", "/v1/webhook", { url })).s, 400, url);
  await assert.rejects(postWebhook("https://localhost/h", {}, "{}"), /private/);
  await assert.rejects(postWebhook("http://example.com/h", {}, "{}"), /https/);
});

test("security fixes: audit view, tow view, key rotation, insurer codes, bad URLs", async () => {
  // Driver's audit log: every step, but no supplier prices.
  const da = (await call(driverToken(claimId), "GET", `/v1/claims/${claimId}/audit`)).j;
  assert.equal(da.intact, true);
  assert.ok(da.entries.some((e) => e.action === "rfq.quote"));
  assert.ok(!JSON.stringify(da).includes("1400"), "the driver never sees supplier quotes");
  // Tow companies see an open job without the driver's details.
  const r = await call(K.najm, "POST", "/v1/accidents", accident("NJ-3", [[0, "comprehensive", "EEE5", "0505555555"], [100, "comprehensive", "FFF6", "0506666666"]]));
  const id = r.j.claims[0].id, d = driverToken(id);
  await act(d, id, "tow.request", { pickup: "Olaya St, Riyadh" });
  const open = JSON.stringify((await call(K.tow, "GET", `/v1/claims/${id}`)).j);
  assert.ok(!open.includes("+96650") && !open.includes("EEE5"), "no phone or plate before accepting");
  await act(K.tow, id, "tow.accept", { etaMinutes: 20 });
  assert.equal((await call(K.tow, "GET", `/v1/claims/${id}`)).j.driver.phone, "+966505555555");
  // A key rotated by the admin tool (another process) stops working at once.
  const { openStore } = await import("../lib/store.mjs");
  const { orgRegistry } = await import("../lib/orgs.mjs");
  const other = orgRegistry(await openStore(dir)); await other.load();
  await new Promise((res) => setTimeout(res, 20));
  const newKey = await other.rotateKey(ID.tow);
  assert.equal((await call(K.tow, "GET", "/v1/claims")).s, 401);
  assert.equal((await call(newKey, "GET", "/v1/claims")).s, 200);
  // Insurer codes are unique, and an empty insurer never matches.
  await assert.rejects(core.orgs.create({ type: "insurer", name: "Copy", settings: { code: "ins-a" } }), /already uses/);
  const bad = await call(K.najm, "POST", "/v1/accidents", { ...accident("NJ-4", [[100, "comprehensive", "GGG7", "0507777777"]]), parties: [{ ...accident("x", [[100, "comprehensive", "GGG7", "0507777777"]]).parties[0], policy: { type: "comprehensive", insurer: "" } }] });
  assert.equal(bad.j.error.code, "insurer_not_connected");
  // A malformed request address answers 400 instead of stopping the server.
  const res = await new Promise((resolve) => {
    const s = require("node:net").connect(srv.address().port, "127.0.0.1", () => s.write("GET //[ HTTP/1.1\r\nHost: x\r\n\r\n"));
    let out = ""; s.on("data", (c) => { out += c; s.end(); resolve(out); });
  });
  assert.match(res, /^HTTP\/1\.1 400/);
  assert.equal((await call(null, "GET", "/v1/health")).s, 200);
});

test("a damaged orgs.json keeps the last good keys; hidden audit steps carry no hash", async () => {
  const { writeFile, readFile } = await import("node:fs/promises");
  const good = await readFile(join(dir, "orgs.json"), "utf8");
  await new Promise((r) => setTimeout(r, 20));
  await writeFile(join(dir, "orgs.json"), "{ not json");
  assert.equal((await call(K.ins, "GET", "/v1/claims")).s, 200, "keys still work");
  await writeFile(join(dir, "orgs.json"), good);
  const hidden = (await call(driverToken(claimId), "GET", `/v1/claims/${claimId}/audit`)).j.entries.find((e) => e.action === "rfq.quote");
  assert.equal(hidden.hash, undefined);
  const all = JSON.stringify((await call(driverToken(claimId), "GET", `/v1/claims/${claimId}/audit`)).j);
  for (const e of core.store.claims.get(claimId).audit) assert.ok(!all.includes(e.hash), "no audit hash reaches the driver");
  assert.equal(hidden.details, "hidden");
});
