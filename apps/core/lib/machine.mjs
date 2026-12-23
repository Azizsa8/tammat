// The claim state machine: docs/design/claims-workflow.md §3, one action per step.
// Each action names who may take it, the statuses it may start from, and what it changes.
// Liability always comes from Najm. Core uses Najm's percentages to route the claim and
// to apply the deductible rule, and never computes or changes them.
import { hex, round2, fail, str, num, oneOf, arr, sha, addWorkingDays } from "./util.mjs";

export const VAT = 0.15;
export const PART_KINDS = ["oem", "aftermarket", "used"];
export const LINE_ACTIONS = ["replace", "repair", "paint"];
export const REPAIR_STAGES = ["disassembly", "bodywork", "parts_fitting", "paint", "assembly", "quality_check"];

const LIVE = (s) => s !== "closed" && s !== "rejected";
const BEFORE_AUTH = ["repair_assigned", "rfq_open", "plan_proposed", "plan_accepted"];

// Default (2026-12-23, pending the product owner): the driver must accept the plan only
// when the parts are not all from the dealer (OEM), or when the driver pays a deductible.
export function driverAcceptanceRequired(claim, plan) {
  const allOem = plan.lines.every((l) => l.kind === "oem");
  return !allOem || plan.totals.deductibleShare > 0;
}

// ---------- prices ----------

function assessmentTotals(lines, labourRate, paintRate) {
  const parts = round2(lines.filter((l) => l.action === "replace").reduce((s, l) => s + l.qty * l.partPrice, 0));
  const labour = round2(lines.reduce((s, l) => s + l.hours * labourRate, 0));
  const paint = round2(lines.filter((l) => l.paint).length * paintRate);
  const subtotal = round2(parts + labour + paint), vat = round2(subtotal * VAT);
  return { parts, labour, paint, subtotal, vat, total: round2(subtotal + vat) };
}

function readLines(raw, { withPrice }) {
  return arr(raw, "lines", { min: 1, max: 60 }).map((l, i) => {
    const action = oneOf(l.action, `lines[${i}].action`, LINE_ACTIONS);
    return {
      id: `l-${hex(4)}`,
      part: str(l.part, `lines[${i}].part`, { max: 80 }),
      action,
      qty: num(l.qty ?? 1, `lines[${i}].qty`, { min: 1, max: 20, int: true }),
      partPrice: action === "replace" && withPrice ? num(l.partPrice, `lines[${i}].partPrice`, { min: 0.01, max: 500000 }) : 0,
      hours: num(l.hours ?? 0, `lines[${i}].hours`, { min: 0, max: 200 }),
      paint: !!l.paint || action === "paint",
    };
  });
}

// The lines a price may be checked against: the assessment, plus supplements the insurer approved.
export function ceilingLines(c) {
  const extra = (c.supplements || []).filter((s) => s.status === "approved").map((s) => s.line);
  return [...(c.assessment?.lines || []), ...extra];
}

// ---------- clocks (IA Motor Claims Settlement Instructions 2023, Taqdeer objection rules) ----------

export const CLOCKS = [
  { name: "acknowledge", owner: "insurer", days: () => 3, startOn: ["claim.opened"], stopOn: ["claim.acknowledged", "claim.accepted", "claim.rejected"] },
  { name: "decide", owner: "insurer", days: () => 5, startOn: ["assessment.issued", "assessment.revised"], stopOn: ["claim.accepted", "claim.rejected"] },
  { name: "objection_window", owner: "driver", window: true, days: () => 10, startOn: ["assessment.issued"], stopOn: ["assessment.accepted", "assessment.objected"] },
  { name: "objection_answer", owner: "centre", days: () => 2, startOn: ["assessment.objected"], stopOn: ["assessment.revised"] },
  { name: "settle", owner: "insurer", days: (c) => (c.assessment?.totals.total <= 2000 ? 5 : 15), startOn: ["claim.accepted"], stopOn: ["repair.authorized", "payment.released", "claim.rejected"] },
];

export function runClocks(c, type, at) {
  c.clocks ||= [];
  for (const def of CLOCKS) {
    const running = c.clocks.find((k) => k.name === def.name && !k.stoppedAt);
    if (running && (def.stopOn.includes(type) || type === "claim.closed")) Object.assign(running, { stoppedAt: at, stoppedBy: type });
    if (def.startOn.includes(type)) {
      const again = c.clocks.find((k) => k.name === def.name && !k.stoppedAt);
      if (again) Object.assign(again, { stoppedAt: at, stoppedBy: "restarted" });
      const days = def.days(c);
      c.clocks.push({ name: def.name, owner: def.owner, window: !!def.window, days, startedAt: at, dueAt: addWorkingDays(at, days) });
    }
  }
}

// ---------- the actions ----------

const assigned = (c, ctx) => {
  if (ctx.actor.type === "workshop" && c.workshopId !== ctx.actor.id)
    fail(403, "not_your_job", "This car is assigned to another workshop.", "Open the cars on your own list.");
};
const cancelRfqs = (c, at) => {
  const suppliers = new Set();
  for (const r of c.rfqs || []) if (r.status === "open") { r.status = "cancelled"; r.closedAt = at; r.supplierIds.forEach((s) => suppliers.add(s)); }
  return [...suppliers];
};
const supersedePlan = (c) => { if (c.plan && ["proposed", "accepted"].includes(c.plan.status)) c.plan.status = "superseded"; };

export const ACTIONS = {
  "claim.acknowledge": {
    by: ["insurer"], from: LIVE, event: "claim.acknowledged",
    apply: (c, p, ctx) => {
      if (c.acknowledgedAt) fail(409, "already_done", "This claim was already acknowledged.", "No action needed.");
      c.acknowledgedAt = ctx.now;
    },
  },

  "assessment.book": {
    by: ["driver", "insurer"], from: ["opened", "assessment_booked"], to: "assessment_booked", event: "assessment.booked",
    apply: (c, p, ctx) => {
      const centre = ctx.orgs.get(str(p.centreId, "centreId", { max: 40 }));
      if (!centre || centre.type !== "centre") fail(400, "unknown_centre", "That evaluation centre is not connected to Tammat.", "Pick a centre from the list of connected centres.");
      const at = str(p.at, "at", { max: 40 });
      if (Number.isNaN(Date.parse(at))) fail(400, "bad_field", "at must be a date and time.", "Send the appointment as an ISO date and time.");
      c.centreId = centre.id;
      c.booking = { centreId: centre.id, at: new Date(at).toISOString(), bookedBy: ctx.actor.type, bookedAt: ctx.now };
      return { audience: [centre.id] };
    },
  },

  "tow.request": {
    by: ["driver"], from: LIVE, event: "tow.requested",
    apply: (c, p, ctx) => {
      if (c.tow && c.tow.status !== "delivered") fail(409, "already_done", "A tow is already on its way or waiting for a truck.", "Wait for the tow, or call the tow company shown on your claim.");
      c.tow = { status: "requested", pickup: str(p.pickup, "pickup", { max: 200 }), to: c.centreId || null, requestedAt: ctx.now };
      return { audience: ctx.orgs.list("tow").map((o) => o.id) };
    },
  },
  "tow.accept": {
    by: ["tow"], from: LIVE, event: "tow.accepted",
    apply: (c, p, ctx) => {
      if (c.tow?.status !== "requested") fail(409, "taken", "This tow job is no longer open.", "Refresh your job list.");
      Object.assign(c.tow, { status: "accepted", orgId: ctx.actor.id, acceptedAt: ctx.now, etaMinutes: num(p.etaMinutes ?? 30, "etaMinutes", { min: 1, max: 600, int: true }) });
    },
  },
  "tow.deliver": {
    by: ["tow"], from: LIVE, event: "tow.delivered",
    apply: (c, p, ctx) => {
      if (c.tow?.orgId !== ctx.actor.id || c.tow.status !== "accepted") fail(409, "wrong_status", "This tow is not one you have accepted.", "Accept the job first.");
      Object.assign(c.tow, { status: "delivered", deliveredAt: ctx.now });
    },
  },

  "assessment.issue": {
    by: ["centre"], from: ["opened", "assessment_booked", "objected"], event: "assessment.issued",
    apply: (c, p, ctx) => {
      if (c.centreId && c.centreId !== ctx.actor.id) fail(403, "not_your_job", "This car is booked with another centre.", "Open the cars booked with your centre.");
      const lines = readLines(p.lines, { withPrice: true });
      const labourRate = num(p.labourRate, "labourRate", { min: 1, max: 2000 });
      const paintRate = num(p.paintRate ?? 0, "paintRate", { min: 0, max: 5000 });
      const photos = arr(p.photos ?? [], "photos", { max: 60 }).map((h, i) => sha(h, `photos[${i}]`));
      const revision = c.status === "objected";
      c.centreId = ctx.actor.id;
      c.assessment = {
        version: (c.assessment?.version || 0) + 1, issuedAt: ctx.now, by: ctx.actor.id,
        lines, labourRate, paintRate, photos, notes: str(p.notes, "notes", { max: 1000, required: false }),
        totals: assessmentTotals(lines, labourRate, paintRate), acceptedByDriver: false,
      };
      if (revision) {
        // A revised price basis: the insurer re-sources from scratch.
        c.status = c.acceptedAt ? (c.workshopId ? "repair_assigned" : "accepted") : "assessed";
        return { type: "assessment.revised" };
      }
      c.status = "assessed";
    },
  },
  "assessment.accept": {
    by: ["driver"], from: ["assessed", "accepted", ...BEFORE_AUTH], event: "assessment.accepted",
    apply: (c, p, ctx) => {
      if (!c.assessment) fail(409, "wrong_status", "There is no damage report yet.", "Wait for the evaluation centre's report.");
      if (c.assessment.acceptedByDriver) fail(409, "already_done", "You already accepted this report.", "No action needed.");
      c.assessment.acceptedByDriver = true;
      c.assessment.acceptedAt = ctx.now;
    },
  },
  "assessment.object": {
    by: ["driver"], from: ["assessed", "accepted", "repair_assigned", "rfq_open", "plan_proposed"], event: "assessment.objected",
    apply: (c, p, ctx) => {
      const win = (c.clocks || []).find((k) => k.name === "objection_window" && !k.stoppedAt);
      if (!win) fail(409, "window_closed", "The 10 working days to object to this report have ended, or you already answered it.", "You can still complain to the Insurance Authority.");
      c.assessment.objection = { reason: str(p.reason, "reason", { max: 1000 }), at: ctx.now };
      const suppliers = cancelRfqs(c, ctx.now);
      supersedePlan(c);
      c.status = "objected";
      return { audience: suppliers };
    },
  },

  "claim.accept": {
    by: ["insurer"], from: ["assessed"], to: "accepted", event: "claim.accepted",
    apply: (c, p, ctx) => {
      c.acceptedAt = ctx.now;
      c.acknowledgedAt ||= ctx.now;
      c.policy.deductible = c.kind === "comprehensive" ? num(p.deductible ?? 0, "deductible", { min: 0, max: 100000 }) : 0;
      // Comprehensive: the repairer is fixed by the policy, so there is no cash-or-repair choice.
      if (c.kind === "comprehensive") c.route = "repair";
    },
  },
  "claim.reject": {
    by: ["insurer"], from: ["opened", "assessment_booked", "assessed", "objected", "accepted"], to: "rejected", event: "claim.rejected",
    apply: (c, p, ctx) => {
      c.rejection = { reason: str(p.reason, "reason", { max: 1000 }), at: ctx.now };
    },
  },
  "route.choose": {
    by: ["driver"], from: ["accepted"], event: "route.chosen",
    apply: (c, p, ctx) => {
      if (c.kind !== "tpl") fail(409, "not_needed", "Your policy already sets where the car is repaired.", "Wait for the insurer to assign the workshop.");
      if (c.route) fail(409, "already_done", `You already chose ${c.route}.`, "Contact your insurer to change it.");
      const route = oneOf(p.route, "route", ["cash", "repair"]);
      if (route === "cash" && !ctx.config.cashRoute) fail(409, "cash_route_off", "Cash settlement is not offered in this pilot.", "Choose repair.");
      c.route = route;
      if (route === "cash") c.status = "cash_pending";
    },
  },

  "repair.assign": {
    by: ["insurer"], from: ["accepted", "repair_assigned", "rfq_open", "plan_proposed", "plan_accepted"], to: "repair_assigned", event: "repair.assigned",
    apply: (c, p, ctx) => {
      if (c.route !== "repair") fail(409, "wrong_status", "The driver has not chosen repair.", "Wait for the driver's choice.");
      const ws = ctx.orgs.get(str(p.workshopId, "workshopId", { max: 40 }));
      if (!ws || ws.type !== "workshop") fail(400, "unknown_workshop", "That workshop is not connected to Tammat.", "Pick a connected workshop.");
      if (ws.id === c.workshopId) fail(409, "already_done", "This workshop already has the car.", "No action needed.");
      const audience = [ws.id, ...(c.workshopId ? [c.workshopId] : []), ...cancelRfqs(c, ctx.now)];
      supersedePlan(c);
      c.workshopId = ws.id;
      c.assignedAt = ctx.now;
      return { audience };
    },
  },

  "rfq.issue": {
    by: ["insurer", "workshop"], from: ["repair_assigned", "rfq_open", "plan_proposed"], to: "rfq_open", event: "rfq.issued",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      const issuer = ctx.orgs.get(c.insurerId)?.settings?.rfqIssuer || "insurer";
      if (ctx.actor.type !== issuer) fail(403, "not_your_step", `For this insurer the ${issuer} sends parts requests.`, `Ask the ${issuer} to send it.`);
      if ((c.rfqs || []).length >= 10) fail(409, "too_many", "This claim already has 10 parts requests.", "Pick from the quotes you have.");
      const supplierIds = [...new Set(arr(p.supplierIds, "supplierIds", { min: 1, max: 20 }))];
      for (const id of supplierIds) if (ctx.orgs.get(id)?.type !== "supplier") fail(400, "unknown_supplier", `${id} is not a connected parts supplier.`, "Pick suppliers from the connected list.");
      const replace = ceilingLines(c).filter((l) => l.action === "replace");
      const ids = p.lineIds ? arr(p.lineIds, "lineIds", { min: 1, max: 60 }) : replace.map((l) => l.id);
      const lines = ids.map((id) => {
        const l = replace.find((x) => x.id === id);
        if (!l) fail(400, "unknown_line", `Line ${id} is not a part to replace on this claim.`, "Send line ids from the damage report.");
        return { lineId: l.id, part: l.part, qty: l.qty };
      });
      if (!lines.length) fail(409, "nothing_to_price", "No parts on this claim need replacing.", "Propose the repair plan directly.");
      const hours = num(p.hours ?? 24, "hours", { min: 1, max: 168, int: true });
      supersedePlan(c);
      const rfq = { id: `rfq-${hex(4)}`, issuedAt: ctx.now, by: ctx.actor.id, supplierIds, lines, closesAt: new Date(Date.parse(ctx.now) + hours * 3600e3).toISOString(), status: "open", quotes: [] };
      (c.rfqs ||= []).push(rfq);
      return { data: { rfqId: rfq.id }, audience: supplierIds };
    },
  },
  "rfq.quote": {
    by: ["supplier"], from: ["rfq_open", "plan_proposed"], event: "rfq.quoted",
    apply: (c, p, ctx) => {
      const rfq = (c.rfqs || []).find((r) => r.id === p.rfqId);
      if (!rfq || !rfq.supplierIds.includes(ctx.actor.id)) fail(404, "rfq_not_found", "No parts request with this id was sent to you.", "Open the requests on your list.");
      if (rfq.status !== "open" || ctx.now > rfq.closesAt) fail(409, "rfq_closed", "This parts request is closed.", "Watch for new requests.");
      const lines = arr(p.lines, "lines", { min: 1, max: 60 }).map((l, i) => {
        if (!rfq.lines.some((x) => x.lineId === l.lineId)) fail(400, "unknown_line", `lines[${i}] is not a part in this request.`, "Quote only the parts listed.");
        return { lineId: l.lineId, price: num(l.price, `lines[${i}].price`, { min: 0.01, max: 500000 }), kind: oneOf(l.kind, `lines[${i}].kind`, PART_KINDS), days: num(l.days ?? 1, `lines[${i}].days`, { min: 0, max: 120, int: true }) };
      });
      const quote = { supplierId: ctx.actor.id, at: ctx.now, lines, note: str(p.note, "note", { max: 500, required: false }) };
      const i = rfq.quotes.findIndex((q) => q.supplierId === ctx.actor.id);
      if (i >= 0) rfq.quotes[i] = quote; else rfq.quotes.push(quote);
      return { data: { rfqId: rfq.id } };
    },
  },

  "vehicle.receive": {
    by: ["workshop"], from: [...BEFORE_AUTH, "authorized"], event: "vehicle.received",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      if (c.receivedAt) fail(409, "already_done", "The car is already marked as received.", "No action needed.");
      c.receivedAt = ctx.now;
    },
  },
  "supplement.request": {
    by: ["workshop"], from: [...BEFORE_AUTH, "authorized", "in_repair"], event: "supplement.requested",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      const [line] = readLines([p], { withPrice: true });
      const s = {
        id: `sup-${hex(4)}`, line, status: "pending", by: ctx.actor.id, at: ctx.now,
        reason: str(p.reason, "reason", { max: 1000 }),
        photos: arr(p.photos, "photos", { min: 1, max: 20 }).map((h, i) => sha(h, `photos[${i}]`)),
      };
      (c.supplements ||= []).push(s);
      return { data: { supplementId: s.id } };
    },
  },
  "supplement.decide": {
    by: ["insurer"], from: [...BEFORE_AUTH, "authorized", "in_repair"], event: "supplement.decided",
    apply: (c, p, ctx) => {
      const s = (c.supplements || []).find((x) => x.id === p.supplementId && x.status === "pending");
      if (!s) fail(404, "not_found", "No pending supplement has this id.", "Reload the claim.");
      const decision = oneOf(p.decision, "decision", ["approve", "decline"]);
      const note = str(p.note, "note", { max: 1000, required: decision === "decline" });
      Object.assign(s, { status: decision === "approve" ? "approved" : "declined", decidedAt: ctx.now, note });
      return { data: { supplementId: s.id, decision } };
    },
  },

  "plan.propose": {
    by: ["insurer"], from: ["repair_assigned", "rfq_open", "plan_proposed"], to: "plan_proposed", event: "plan.proposed",
    apply: (c, p, ctx) => {
      const lines = ceilingLines(c);
      const choices = arr(p.choices ?? [], "choices", { max: 60 });
      const planLines = lines.filter((l) => l.action === "replace").map((l) => {
        const ch = choices.find((x) => x.lineId === l.id);
        if (!ch) fail(400, "missing_choice", `No price chosen for ${l.part}.`, "Pick a supplier quote or the workshop's own price for every part.");
        let price, kind, days, supplierId = null, rfqId = null;
        if (ch.supplierId) {
          const rfq = (c.rfqs || []).find((r) => r.id === ch.rfqId);
          const q = rfq?.quotes.find((x) => x.supplierId === ch.supplierId)?.lines.find((x) => x.lineId === l.id);
          if (!q) fail(400, "no_quote", `That supplier has no quote for ${l.part} in that request.`, "Pick a quote that exists.");
          ({ price, kind, days } = q);
          supplierId = ch.supplierId; rfqId = rfq.id;
        } else {
          price = num(ch.workshopPrice, `price for ${l.part}`, { min: 0.01, max: 500000 });
          kind = oneOf(ch.kind ?? "oem", `kind for ${l.part}`, PART_KINDS);
          days = num(ch.days ?? 1, `days for ${l.part}`, { min: 0, max: 120, int: true });
        }
        // The assessed price is the ceiling. Paying more needs an approved supplement.
        if (price > l.partPrice) fail(409, "above_ceiling", `${l.part} at ${price} is above the assessed ${l.partPrice}.`, "Pick a cheaper quote, or ask the workshop to file a supplement with photos.");
        return { lineId: l.id, part: l.part, qty: l.qty, price, kind, days, supplierId, rfqId };
      });
      const a = c.assessment;
      const parts = round2(planLines.reduce((s, l) => s + l.qty * l.price, 0));
      const labour = round2(lines.reduce((s, l) => s + l.hours * a.labourRate, 0));
      const paint = round2(lines.filter((l) => l.paint).length * a.paintRate);
      const subtotal = round2(parts + labour + paint), vat = round2(subtotal * VAT), total = round2(subtotal + vat);
      // IA comprehensive rules: the deductible follows the driver's Najm liability share, and is zero at 0%.
      const deductibleShare = c.kind === "comprehensive" ? round2((c.policy.deductible || 0) * c.party.liability / 100) : 0;
      supersedePlan(c);
      const plan = {
        version: (c.plan?.version || 0) + 1, proposedAt: ctx.now, by: ctx.actor.id, status: "proposed",
        workshopId: c.workshopId, lines: planLines,
        days: num(p.days ?? Math.max(1, ...planLines.map((l) => l.days)), "days", { min: 1, max: 180, int: true }),
        note: str(p.note, "note", { max: 1000, required: false }),
        totals: { parts, labour, paint, subtotal, vat, total, deductibleShare, insurerPays: round2(total - deductibleShare) },
      };
      plan.needsDriver = driverAcceptanceRequired(c, plan);
      c.plan = plan;
      return { data: { planVersion: plan.version } };
    },
  },
  "plan.accept": {
    by: ["driver"], from: ["plan_proposed"], to: "plan_accepted", event: "plan.accepted",
    apply: (c, p, ctx) => {
      if (p.planVersion !== c.plan.version) fail(409, "plan_changed", "The insurer changed the plan after you opened it.", "Read the new plan, then answer again.");
      Object.assign(c.plan, { status: "accepted", answeredAt: ctx.now });
    },
  },
  "plan.decline": {
    by: ["driver"], from: ["plan_proposed"], event: "plan.declined",
    apply: (c, p, ctx) => {
      if (p.planVersion !== c.plan.version) fail(409, "plan_changed", "The insurer changed the plan after you opened it.", "Read the new plan, then answer again.");
      Object.assign(c.plan, { status: "declined", answeredAt: ctx.now, reason: str(p.reason, "reason", { max: 1000 }) });
      c.status = (c.rfqs || []).some((r) => r.status === "open") ? "rfq_open" : "repair_assigned";
    },
  },

  "repair.authorize": {
    by: ["insurer"], from: ["plan_accepted", "plan_proposed"], to: "authorized", event: "repair.authorized",
    apply: (c, p, ctx) => {
      if (c.status === "plan_proposed" && c.plan.needsDriver) fail(409, "needs_driver", "The driver has to accept this plan first.", "Wait for the driver's answer.");
      c.plan.status = "authorized";
      c.authorizedAt = ctx.now;
      for (const r of c.rfqs || []) if (r.status === "open") { r.status = "closed"; r.closedAt = ctx.now; }
      const bySupplier = new Map();
      for (const l of c.plan.lines) if (l.supplierId) (bySupplier.get(l.supplierId) || bySupplier.set(l.supplierId, []).get(l.supplierId)).push(l);
      c.orders = [...bySupplier].map(([supplierId, lines]) => ({
        id: `po-${hex(4)}`, supplierId, status: "issued", issuedAt: ctx.now, deliverTo: c.workshopId,
        lines: lines.map(({ lineId, part, qty, price, kind, days }) => ({ lineId, part, qty, price, kind, days })),
        total: round2(lines.reduce((s, l) => s + l.qty * l.price, 0)),
      }));
      c.workOrder = { workshopId: c.workshopId, issuedAt: ctx.now, planVersion: c.plan.version };
      const losers = new Set((c.rfqs || []).flatMap((r) => r.supplierIds));
      return {
        audience: [...losers],
        more: c.orders.map((o) => ({ type: "po.issued", data: { orderId: o.id }, audience: [o.supplierId] })),
      };
    },
  },

  "parts.ship": {
    by: ["supplier"], from: ["authorized", "in_repair"], event: "parts.shipped",
    apply: (c, p, ctx) => {
      const o = (c.orders || []).find((x) => x.id === p.orderId && x.supplierId === ctx.actor.id);
      if (!o) fail(404, "order_not_found", "No order with this id was sent to you.", "Open the orders on your list.");
      if (o.status !== "issued") fail(409, "already_done", "This order is already shipped.", "No action needed.");
      Object.assign(o, { status: "shipped", shippedAt: ctx.now });
      return { data: { orderId: o.id } };
    },
  },
  "parts.receive": {
    by: ["workshop"], from: ["authorized", "in_repair"], event: "parts.received",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      const o = (c.orders || []).find((x) => x.id === p.orderId);
      if (!o) fail(404, "order_not_found", "No parts order has this id.", "Reload the claim.");
      if (o.status === "received") fail(409, "already_done", "These parts are already marked as received.", "No action needed.");
      Object.assign(o, { status: "received", receivedAt: ctx.now });
      return { data: { orderId: o.id }, audience: [o.supplierId] };
    },
  },
  "repair.status": {
    by: ["workshop"], from: ["authorized", "in_repair"], to: "in_repair", event: "repair.status",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      const stage = oneOf(p.stage, "stage", REPAIR_STAGES);
      (c.repairStages ||= []).push({ stage, at: ctx.now });
      return { data: { stage } };
    },
  },
  "vehicle.ready": {
    by: ["workshop"], from: ["authorized", "in_repair"], to: "ready", event: "vehicle.ready",
    apply: (c, p, ctx) => {
      assigned(c, ctx);
      if ((c.orders || []).some((o) => o.status !== "received")) fail(409, "parts_missing", "Some ordered parts are not marked as received.", "Mark every parts order received first.");
      c.readyAt = ctx.now;
    },
  },
  "vehicle.deliver": {
    by: ["driver"], from: ["ready"], to: "delivered", event: "vehicle.delivered",
    apply: (c, p, ctx) => {
      if (p.accepted !== true) fail(400, "not_signed", "The delivery was not confirmed.", "Check the car, then confirm and sign.");
      c.delivery = { signedName: str(p.signedName, "signedName", { max: 120 }), at: ctx.now };
    },
  },

  "payment.release": {
    by: ["insurer"], from: ["delivered", "cash_pending"], to: "closed", event: "payment.released",
    apply: (c, p, ctx) => {
      const payees = c.status === "cash_pending"
        ? [{ payee: "claimant", amount: c.assessment.totals.total }]
        : [
            { payee: c.workshopId, amount: round2(c.plan.totals.insurerPays - (c.orders || []).reduce((s, o) => s + round2(o.total * (1 + VAT)), 0)) },
            ...(c.orders || []).map((o) => ({ payee: o.supplierId, amount: round2(o.total * (1 + VAT)) })),
          ];
      c.payments = payees.map((x) => ({ ...x, at: ctx.now }));
      c.closedAt = ctx.now;
      return { audience: payees.map((x) => x.payee).filter((x) => x !== "claimant"), more: [{ type: "claim.closed", data: {} }] };
    },
  },
};
