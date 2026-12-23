# ADR-0002: Separate apps, connected through one claims API and signed webhooks

Status: **Accepted** (2026-12-23, by the product owner). Stage 1 built: apps/core and packages/contracts.
Workflow it serves: `docs/design/claims-workflow.md`.

## Problem
Today every party shares one place:
- **One server process for every portal.** `apps/evaluator/server.js` serves the evaluation centre, the insurer, tow, the Najm stand-in, the workshop, the supplier and the driver API.
- **One data store for everyone.** All of it sits in one `case.json` per case.
- **One web address for everyone.** One browser can hold every role's login.
- **The driver web demo** links to `admin.html`, a role switcher over fake browser data.

Parties are not separated. A change for one breaks another. Nobody can tell which party owns which data. We also can't show an insurer or regulator a believable integration story.

## Decision
**Separate but connected.** Each party has its own app, sign-in and data, and they talk only through a published contract. No party reads another party's data directly.

### Parts
| App | Users | Owns (its own store) | Talks to |
|---|---|---|---|
| **Tammat Core** (claims API) | none directly | `claim_id`, state machine, legal clocks, documents and photos (SHA-256), audit log of every price and decision, notification log | Everyone, through the API and webhooks |
| **Driver app** (Android, iOS, web demo) | Drivers only | The phone's local copy of its cases and evidence | Core (device key) |
| **Najm stand-in** | Demo officer (stands in for Najm's own system) | Accident reports | Pushes `accident.issued` to Core |
| **Evaluation centre** (Taqdeer stand-in) | Assessors | Bookings, inspections, damage reports | Core |
| **Insurer desk** | Claims handlers | Staff assignments, internal notes, network and supplier lists, approval rules | Core |
| **Workshop app** | One workshop's staff | Its job board, technicians, internal notes | Core |
| **Supplier app** | One supplier's staff | Its catalogue and stock, its own quotes | Core |
| **Tow app** | Tow operators | Trucks, jobs | Core |

### How they connect
- **Calls:** every app calls Core's REST API with its own **organisation API key**. Each key carries **scopes**: a workshop key reads only claims assigned to that workshop, and a supplier key sees only RFQs sent to it, with car make, model, year and VIN and no driver data. Keys are stored hashed, can be rotated, and every call is logged.
- **Events:** Core sends **webhooks** to the apps subscribed to each event (the list is in the workflow, §3).
  - Each webhook is signed with **HMAC-SHA256** and carries a timestamp, an event id (so each event is applied once) and retries with backoff.
  - A webhook carries the event and the `claim_id` only. The receiving app then fetches what its scope allows. Personal data is never pushed blindly.
- **Contract first:** OpenAPI for the API and JSON Schema for each event, in `packages/contracts`. Each app has contract tests. A change that breaks the contract fails CI.
- **External systems are adapters:** the Najm stand-in and the evaluation-centre stand-in talk to Core exactly as a real Najm or Taqdeer feed would. Replacing a stand-in later means writing an adapter, not changing Core. This follows the 2026-12-20 rule: "no deep integrations; adapters are swappable".
- **Hosting:** each app is its own container with its own data volume and its own hostname. Planned names, for example: `api.`, `najm-demo.`, `centre.`, `insurer.`, `workshop.`, `supplier.` and `tow.tammat-…`. Separate hostnames mean separate cookies: no shared sign-in, and no role switcher anywhere.

### What goes away
- The driver app's link to an "administration portal", and `admin.html` itself.
- Role logic inside one server. Each app checks only its own users. Core checks only API keys and device keys.

## Consequences
- More moving parts: about eight containers instead of one. Each app's server stays small (Node, no framework, as now).
- Each app keeps a local copy of what it shows, so it keeps working briefly when Core is down. Core stays the system of record.
- The demo becomes something we can show partners and sign against: each party sees only its own screens, and every hand-off is a visible, logged event.
- Personal data stays on our AIS-04 server in Saudi Arabia (PDPL). API keys stay on servers, never in browsers or apps.

## Migration (each phase ends with a working demo)
1. **Contracts and Core.**
   - Write the OpenAPI spec and event schemas.
   - Pull Core out of `apps/evaluator/server.js`: case store, state machine, clocks, audit log, webhooks, API keys.
   - Remove the admin link from the driver app.
2. **Driver and Najm.**
   - Point the driver apps at Core.
   - Make the Najm stand-in its own app that sends `accident.issued`.
3. **Evaluation centre and insurer.** Make each its own app. The insurer gets the full flow: accept or reject, route, RFQ, plan, authorisation.
4. **Workshop, supplier and tow.**
   - Make each its own app.
   - Issue purchase orders and work orders.
   - Add delivery and payment.
5. **Retire the old shared server.** Then run the full workflow end to end with automated contract and flow tests.

## Rejected options
- **Keep one server and add per-role checks.** This is the current state. It doesn't separate data or ownership, and a bug in one role exposes all of them.
- **Fully isolated apps that exchange files or email.** That isn't connected: no live status, and nothing is auditable.
- **A message broker** (Kafka, RabbitMQ). It is too heavy for an 8-party prototype. Signed webhooks with retries give the same guarantees at this scale, and a broker can replace them later behind the same event contract.
