# Tammat claims workflow (proposal, 2026-12-23)

Status: **Accepted with defaults** (2026-12-23). The three questions in §5 are still open; Core uses the defaults until they are answered. The architecture is in `docs/decisions/ADR-0002-separate-connected-apps.md`.

## 1. What the research says happens today in Saudi Arabia

Sources are listed at the end. **[P]** is a regulator, Taqdeer or insurer document. **[S]** is a secondary source.

1. **Najm** documents the accident and issues the accident report with **liability percentages**. Accidents with injuries and some other cases go to **Muroor**. Najm sends SMS notices to the parties.
2. **The driver drives the car to a Taqdeer centre** (towed if it can't be driven). Taqdeer is run by **Taqeem**, the Saudi Authority for Accredited Valuers, not by Najm. The centre issues a **priced damage report**: parts plus labour, and its system is linked to parts suppliers. The report goes to the insurer. Najm and Taqeem have also had a remote assessment for minor accidents since 2025. [P]
3. **The driver can object to the Taqdeer estimate within 10 working days.** The centre answers within 2 days. After that the complaint goes to the Insurance Authority (IA) and then to the Insurance Disputes Committees. [P]
4. **The insurer acknowledges the claim within 3 working days, accepts or rejects it within 5, and settles within 15** (5 for individual claims of SAR 2,000 or less). An SMS update is required at every stage. [P, IA Claims Settlement Instructions 2023]
5. **Who chooses the repair:**
   - **Third-party claim (TPL):** the claimant chooses **cash or repair**. For repair, the insurer arranges an agreed repair centre. [P, Unified Compulsory Policy Art. 7]
   - **Comprehensive:** the repairer (dealer agency or approved workshop) is **already fixed in the policy schedule**. The insurer collects the car and delivers it there. The deductible applies in proportion to the policyholder's share of liability, and is zero when that share is 0%. [P, IA Comprehensive Motor Rules]
6. **Pricing:** normally the Taqdeer estimate *is* the price. Asking several workshops for quotes is a **fallback only where there is no Taqdeer centre**: three workshop estimates plus a parts quote. Competitive parts sourcing (RFQs to parts suppliers) is real in the market, run by insurers or their networks for cost control. It is a **contract choice, not a regulated step**. [P/S]
7. **Payment:** cash goes to the claimant's IBAN. For repairs, the insurer pays the workshop and supplier under its network contract. The trigger is probably the invoice plus the driver's delivery confirmation (**not confirmed**).

## 2. Where the proposed flow needed correcting

| Proposed | Reality | What we do |
|---|---|---|
| The evaluation centre issues a damage report | Yes, and it is **priced** (parts + labour) | The centre's report carries reference prices. It is the ceiling every later price is checked against. |
| The insurer sends an RFQ to its approved workshops, and they price every item | Labour is set by the assessment. Workshop RFQs are only a fallback where there's no centre | The RFQ is for **parts**, sent to **approved parts suppliers**. The workshop RFQ is kept as the "no assessment centre" fallback. |
| The driver picks the pricing | The driver chooses **cash or repair** (TPL) and can **object to the estimate**. They don't pick between prices | The driver gets one **repair plan to accept**: workshop, parts type (OEM / aftermarket / used), days, and their deductible. Accepting it is consent, not a price auction. They can also object. |
| The insurer approves based on the customer's choice | The insurer accepts or rejects the claim within deadlines, then authorises the repair | The insurer **authorises** after the driver accepts the plan. |
| The approval also goes to the supplier | Not a regulated step, but it is how parts get ordered | When the insurer authorises, the winning supplier gets a **purchase order**. |
| *(missing)* | Liability %, TPL vs comprehensive, deductible, legal clocks, objection path, car handover receipt, hidden-damage supplements | All added below. |

## 3. Proposed workflow

There is one claim per vehicle (`claim_id`). Each step is owned by one party, in its own app, and every hand-off is an event.

| # | Owner (app) | Step | Event out | Clock |
|---|---|---|---|---|
| 1 | Najm (stand-in system) | Issues the accident report: parties, plates, VINs, photos, liability % | `accident.issued` | — |
| 2 | Tammat Core | Opens a claim for each vehicle with the right insurer: TPL goes to the other party's insurer, comprehensive to the driver's own. Notifies the driver by app, SMS or WhatsApp | `claim.opened` | IA 3-day acknowledgement starts |
| 3 | Driver app | Driver sees the report. Books an assessment slot and drives in, or requests a tow | `assessment.booked`, `tow.requested` | — |
| 4 | Evaluation centre (Taqdeer stand-in) | Checks the car in, inspects it, issues the **priced damage report**: parts list with reference prices, labour hours, paint, photos | `assessment.issued` | Driver's 10-day objection window opens |
| 5 | Driver app | Accepts the report, or **objects** with a reason (the centre re-inspects) | `assessment.objected` / `.revised` | Centre answers within 2 days |
| 6 | Insurer app | Accepts or rejects the claim (coverage, documents) | `claim.accepted` / `.rejected` | 5 days |
| 7 | Driver app (TPL only) | Chooses **cash** or **repair** (comprehensive skips this; the policy fixes the repairer) | `route.chosen` | — |
| 7a | Insurer app | Cash route: pays the assessed amount to the IBAN, then closes | `payment.released` | 15 days |
| 8 | Insurer app | Repair route: assigns the repairer (from the policy, or from its network for TPL, where the driver may pick from the insurer's list) and issues the **parts RFQ** from the assessment's parts list and the VIN | `repair.assigned`, `rfq.issued` | — |
| 9 | Supplier app | Each approved supplier quotes per part: price, OEM / aftermarket / used, delivery days | `rfq.quoted` | Quote window (insurer sets it, e.g. 24 h) |
| 10 | Workshop app | Receives the car (handover receipt), confirms labour against the assessment, and flags **hidden damage** as a supplement | `vehicle.received`, `supplement.requested` | — |
| 11 | Insurer app | Chooses a supplier per part (the cheapest that meets the parts-type rule), builds the **repair plan**, and sends it to the driver | `plan.proposed` | — |
| 12 | Driver app | **Accepts the plan** (workshop, parts type, days, deductible), or declines with a reason (which sends it back to step 11, or the driver switches to cash on TPL) | `plan.accepted` / `.declined` | — |
| 13 | Insurer app | **Authorises the repair.** Tammat sends the **purchase order** to the chosen supplier(s) and the **work order** to the workshop | `repair.authorized`, `po.issued` | — |
| 14 | Supplier app → Workshop app | Supplier ships; workshop confirms parts received | `parts.shipped`, `parts.received` | — |
| 15 | Workshop app | Repair stages, visible to the driver live; car ready | `repair.status`, `vehicle.ready` | — |
| 16 | Driver app | Collects the car and **signs delivery** | `vehicle.delivered` | — |
| 17 | Insurer app | Pays the workshop and supplier against invoices plus the delivery signature, then closes the claim | `payment.released`, `claim.closed` | 15-day settlement |

These rules hold throughout:
- **Liability comes only from Najm.** Tammat never computes it. It drives who pays and the deductible.
- **The assessment price is the ceiling.** Any price above it needs a supplement with a reason and photos, and the insurer's approval.
- **Every price change is logged**: who, when, the supplier's quote, and the photo (decision from the 2026-12-20 pilot meeting).
- **Who approves which price is set per insurer**, for example whether the insurer or the workshop issues the parts RFQ.
- **The legal clocks are visible to everyone.** A missed clock raises `clock.breached`.

## 4. What the earlier pilot decision (2026-12-20) changes

The product owner's 2026-12-20 flow was: customer picks a workshop from the insurer's list → RFQ → suppliers quote to the insurer → insurer approves → work order to the workshop → live status → customer signs. It fits this proposal at steps 8–16, with two additions:
- the assessment report in front of it;
- the driver accepting the plan before authorisation.

That decision also said **"Najm is reference data only, never a portal"**. Our Najm screen therefore stays a **stand-in for Najm's own system**, a separate app that only feeds `accident.issued`. It is not a portal Najm staff would use.

## 5. Decisions needed from the product owner

1. **Who issues the parts RFQ: the insurer (proposed default) or the workshop?** It can be a per-insurer setting, but the pilot needs one default.
2. **Is the cash route in the pilot?** The pilot was frozen to comprehensive policies, where the driver doesn't choose cash vs repair.
3. **Does the driver accepting the plan block authorisation, or is it informational?** In comprehensive cases the law doesn't require it. We propose it blocks only when the parts type is not OEM, or when the driver pays a deductible.

## Sources

- IA, Motor Claims Settlement Instructions (2023): https://www.ia.gov.sa/Regulations/Issuance%20of%20Instructions%20for%20Motor%20Insurance%20Claims%E2%80%99%20Settlement.pdf
- IA, Comprehensive Motor Insurance Rules: https://www.ia.gov.sa/Regulations/Comprehensive%20Motor%20Insurance%20Rules.pdf
- Unified Compulsory Motor Insurance Policy: https://rulebook.sama.gov.sa/en/unified-compulsory-motor-insurance-policy
- Taqdeer (Taqeem) services, centre visit and objections: https://taqdeer.taqeem.gov.sa/vehicle-damage-assessment-center-services · https://taqdeer.sa/centerservices · https://taqdeer.taqeem.gov.sa/en/objections
- Taqeem and Najm remote assessment agreement: https://www.spa.gov.sa/en/N2329306
- Medgulf motor claim procedure (SMS sequence, the three-estimate fallback): https://www.medgulf.com.sa/Library/Assets/Gallery/Submitting-a-motor-claim-Procedures-request.pdf
- Najm Repair Network: https://najm.sa/sites/en/Pages/NRN_VehicleRepair.aspx
- Parts procurement market (secondary): https://tashweesh.net/solutions/ · https://www.axxion.co/insights/files/from-cash-to-repair.pdf
