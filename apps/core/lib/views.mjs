// What each party may see of a claim. A party only ever gets its own view;
// webhooks carry ids, and the receiving app fetches the view its key allows.

const vehicle = (v) => ({ make: v.make, model: v.model, year: v.year, color: v.color, vin: v.vin });
const car = (v) => ({ ...vehicle(v), plate: v.plate });
const pick = (o, keys) => Object.fromEntries(keys.filter((k) => o[k] !== undefined).map((k) => [k, o[k]]));
const BASE = ["id", "version", "status", "kind", "route", "occurredAt", "updatedAt", "createdAt", "najmReference"];
const name = (orgs, id) => (id ? { id, name: orgs.get(id)?.name || id } : null);

export function canSee(actor, c) {
  switch (actor.type) {
    case "driver": return actor.claimId === c.id;
    case "najm": return c.najmOrgId === actor.id;
    case "insurer": return c.insurerId === actor.id;
    case "centre": return c.centreId === actor.id;
    case "workshop": return c.workshopId === actor.id;
    case "supplier": return (c.rfqs || []).some((r) => r.supplierIds.includes(actor.id)) || (c.orders || []).some((o) => o.supplierId === actor.id);
    case "tow": return (c.tow?.status === "requested" && c.status !== "closed" && c.status !== "rejected") || c.tow?.orgId === actor.id;
    default: return false;
  }
}

const openClocks = (c) => (c.clocks || []).map(({ name, owner, window, days, startedAt, dueAt, stoppedAt, stoppedBy, breachedAt, expiredAt }) =>
  ({ name, owner, window, days, startedAt, dueAt, stoppedAt, stoppedBy, breachedAt, expiredAt }));

function supplierRfq(c, r, me, orgs) {
  const mine = r.quotes.find((q) => q.supplierId === me) || null;
  const won = c.plan?.status === "authorized" ? c.plan.lines.filter((l) => l.rfqId === r.id && l.supplierId === me).map((l) => l.lineId) : [];
  const outcome = r.status === "open" ? "open" : won.length ? "won" : mine && c.plan?.status === "authorized" ? "lost" : r.status;
  return {
    rfqId: r.id, claimId: c.id, issuedAt: r.issuedAt, closesAt: r.closesAt, status: r.status, outcome,
    vehicle: vehicle(c.party.vehicle), workshop: name(orgs, c.workshopId),
    lines: r.lines, quoteCount: r.quotes.length, myQuote: mine, wonLines: won,
  };
}

export function viewFor(actor, c, orgs) {
  const base = pick(c, BASE);
  const liability = c.liability; // Najm's decision, shown as issued.
  switch (actor.type) {
    case "insurer": {
      const { driverTokenHash, audit, ...rest } = c;
      return { ...rest, centre: name(orgs, c.centreId), workshop: name(orgs, c.workshopId), clocks: openClocks(c) };
    }
    case "centre":
      return {
        ...base, liability, vehicle: car(c.party.vehicle), driver: { name: c.party.driver.name, phone: c.party.driver.phone },
        insurer: name(orgs, c.insurerId), booking: c.booking, assessment: c.assessment || null, clocks: openClocks(c).filter((k) => k.owner === "centre"),
      };
    case "workshop":
      return {
        ...base, vehicle: car(c.party.vehicle), driver: { firstName: (c.party.driver.name || "").split(" ")[0] },
        insurer: name(orgs, c.insurerId), assignedAt: c.assignedAt, receivedAt: c.receivedAt || null,
        assessment: c.assessment ? { version: c.assessment.version, lines: c.assessment.lines, labourRate: c.assessment.labourRate, paintRate: c.assessment.paintRate, photos: c.assessment.photos } : null,
        supplements: c.supplements || [], rfqs: (c.rfqs || []).map((r) => ({ ...r, quotes: r.quotes.map((q) => ({ ...q, supplier: name(orgs, q.supplierId) })) })),
        plan: c.plan && ["accepted", "authorized"].includes(c.plan.status) ? c.plan : c.plan ? { version: c.plan.version, status: c.plan.status } : null,
        orders: (c.orders || []).map((o) => ({ ...o, supplier: name(orgs, o.supplierId) })),
        workOrder: c.workOrder || null, repairStages: c.repairStages || [], readyAt: c.readyAt || null, delivery: c.delivery || null,
      };
    case "supplier":
      return {
        claimId: c.id, status: c.status,
        rfqs: (c.rfqs || []).filter((r) => r.supplierIds.includes(actor.id)).map((r) => supplierRfq(c, r, actor.id, orgs)),
        orders: (c.orders || []).filter((o) => o.supplierId === actor.id).map((o) => ({ ...o, workshop: name(orgs, o.deliverTo) })),
      };
    case "tow":
      // Before a company takes the job it sees the area, the car type and where to take it; the
      // driver's name and phone, the plate and the VIN appear only for the company that accepted.
      if (c.tow?.orgId !== actor.id)
        return { id: c.id, status: c.status, tow: { status: c.tow.status, pickup: c.tow.pickup, requestedAt: c.tow.requestedAt }, vehicle: { make: c.party.vehicle.make, model: c.party.vehicle.model, color: c.party.vehicle.color }, destination: name(orgs, c.tow.to) };
      return {
        ...pick(c, ["id", "version", "status"]), vehicle: car(c.party.vehicle), driver: { name: c.party.driver.name, phone: c.party.driver.phone },
        tow: c.tow, destination: name(orgs, c.tow?.to),
      };
    case "najm":
      return { ...pick(c, ["id", "status", "kind", "najmReference", "accidentId", "createdAt", "updatedAt"]), insurer: name(orgs, c.insurerId) };
    case "driver":
      return {
        ...base, liability, myShare: c.party.liability, vehicle: car(c.party.vehicle), location: c.location,
        insurer: name(orgs, c.insurerId), centre: name(orgs, c.centreId), workshop: name(orgs, c.workshopId),
        booking: c.booking || null, tow: c.tow ? { status: c.tow.status, etaMinutes: c.tow.etaMinutes, company: name(orgs, c.tow.orgId) } : null,
        assessment: c.assessment || null, rejection: c.rejection || null,
        plan: c.plan ? { ...c.plan, lines: c.plan.lines.map((l) => ({ ...l, supplier: name(orgs, l.supplierId) })) } : null,
        repairStages: c.repairStages || [], readyAt: c.readyAt || null, delivery: c.delivery || null,
        clocks: openClocks(c), timeline: c.timeline,
      };
    default:
      return null;
  }
}

export { supplierRfq };
