# Tammat — Google AI Studio build prompts (8 phases)

How to use: open a new app in Google AI Studio (Build). Paste Phase 1 and let it finish. Test it in the preview. Then paste Phase 2 into the SAME app, and so on. Never skip a phase; each one builds on the code the last one produced.

What AI Studio can and cannot do: it builds a browser app (React + TypeScript) that can call Gemini. It cannot run Postgres, Temporal, COLMAP or a real insurer API. So these prompts make it build a simulated backend inside the browser, behind the same interfaces the real backend will have. When you later move to a real backend, you replace the adapters, not the screens.

---

## REPAIR PROMPT — only if you already ran the old Phase 1

The first version of Phase 1 told AI Studio to build a "platform preview" with a phone frame and a role switcher. That was wrong. If you already have that app, paste this into the SAME app before Phase 2. If you'd rather start clean, open a new app and paste the corrected Phase 1 below instead.

```
Correction to Phase 1. You built a "platform preview": a top bar with a role switcher, a case picker, a simulation menu, and the driver app inside a phone frame. That is wrong. Tammat must be the real product, not a preview of it. Restructure the app now, keeping all the good parts (design tokens, primitives, i18n, RTL, truth levels, domain types, simulated backend, event log, state machine).

RENAME THE APP
- The app is called تمت in Arabic and Tammat in English. Replace every occurrence of أثر / Athar in code, strings, the wordmark, page titles, the PWA manifest and the README. Case numbers use the prefix TMT (TMT-YYYY-NNNNNN) instead of ATH.

REMOVE COMPLETELY
- The phone frame, bezel, rounded device outline and the dark canvas around it.
- The top bar with the role switcher ("الدور"), the case picker, and the language/theme/simulation buttons.
- Any wording like "preview", "prototype" or "demo" in the UI.
- Pre-loaded cases. A new user must start with no cases.

BUILD INSTEAD
1. DRIVER APP at / — full-screen, mobile-first web app, installable as a PWA (web manifest, service worker, app icon, standalone display, offline support). On a phone it fills the screen edge to edge with safe-area insets. On a desktop browser it is a single centred column, max-width 480px, on the page background — no frame of any kind.
   - Header: Tammat wordmark, notifications bell, profile icon. Nothing else.
   - Language (العربية / English) and theme (Auto default / Light / Dark) move to Profile → Settings.
   - Home: the driver's own cases (empty state when none: "No reports yet. If you have an accident, start here." — no illustration) and the "Report an accident" primary button fixed in the thumb zone at the bottom.
   - Sign-in: phone number + one-time code (simulated). Safety triage will run before sign-in (Phase 2), so do not put a login wall in front of "Report an accident".
2. PROFESSIONAL WORKSPACE at /work/* — /work/login with email + password. The signed-in account's role (assessor, adjuster, workshop, tow, operations) decides the navigation and pages; routes are guarded and show "You don't have access to this page" otherwise. Header: wordmark, global search, notifications, user menu (language, theme, sign out). Left navigation rail 72/240px. /work/tow is mobile-responsive.
3. DEVELOPER PANEL — move every test control (data seeding and reset, connectivity simulator, failure injection, clock, evidence debug, OTP codes) into one hidden side drawer that opens only with Ctrl+Shift+D or ?dev=1. No visible button or link to it in the product. Exclude it from production builds unless the dev flag is set. Move the style guide to /dev/ui, reachable only from this panel.
4. SAMPLE DATA — the three sample cases and one sample account per professional role load only from the developer panel ("Load sample data"). List the sample logins in the README, never on a login screen.

CHECK BEFORE FINISHING
- Opening / with no flag shows only the driver app, full screen, no switcher, no frame, no test controls.
- Opening /work/login and signing in as each sample account shows only that role's workspace.
- Ctrl+Shift+D opens the developer panel; without it there is no trace of it.
- All Phase 1 acceptance checks still pass.
```

---

## PHASE 1 of 8 — Foundation: shell, design system, domain model, simulated backend

```
You are building "Tammat" (تمت), an accident-to-handover platform for Saudi Arabia: one case per car crash, evidence that holds up in a dispute, and a driver who always knows the next step. Tammat is a technology and evidence platform sold to insurers. It never decides fault; Najm and insurers do. This is Phase 1 of 8. Later phases will add features on top of what you build now, so build the foundation carefully and keep it modular.

TECH STACK (do not deviate)
- React 18 + TypeScript (strict mode), Vite-style single-page app as AI Studio scaffolds it.
- Tailwind CSS for styling, driven entirely by CSS variables (design tokens below). No component library (no MUI, no shadcn defaults, no Chakra). Build our own primitives.
- State: Zustand for UI state. Domain data lives in a simulated backend (see below), never in component state.
- Persistence: IndexedDB (use the idb library) so data survives reloads.
- Icons: lucide-react, always paired with a text label on any action that changes data.
- Gemini via the @google/genai SDK, using the API key the AI Studio environment provides. Never hardcode a key. Wrap every Gemini call in one module: src/ai/gemini.ts.
- Fonts: IBM Plex Sans Arabic and IBM Plex Sans from Google Fonts.

APP STRUCTURE — THIS IS THE REAL PRODUCT, NOT A PREVIEW
Build the actual Tammat app that real users will use. Do NOT build a showcase, platform preview, prototype viewer, device mock-up, phone frame, bezel, role switcher, case picker, or any "demo" chrome around the app. Whoever opens the app is a user of the product, and the screen they see is the product.
- One codebase, two products, chosen by who is signed in:
  1. DRIVER APP at / — a full-screen, mobile-first responsive web app, installable as a PWA (web manifest, service worker, offline support, app icon, standalone display). On a phone it fills the whole screen edge to edge with safe-area insets. On a desktop browser it is simply a single centred column (max-width 480px) on the page background: no device frame, no fake status bar, no rounded phone outline.
  2. PROFESSIONAL WORKSPACE at /work/* — a desktop web app for assessors, insurer adjusters, workshop staff, tow operators and Tammat operations, with a left navigation rail (collapsible, 72px collapsed / 240px expanded). The tow operator's area (/work/tow) is mobile-responsive because tow drivers use phones.
- Sign-in decides the role. There is no role switcher anywhere.
  - Driver: safety triage (built in Phase 2) runs BEFORE sign-in. Sign-in is phone number + one-time code (OTP is simulated; the code is visible only in the developer panel).
  - Professionals: /work/login with email + password. The account's role decides which workspace and navigation they get; routes are guarded by role and return a proper "You don't have access to this page" screen otherwise.
  - Seed professional accounts (one per role) are listed in the README only, never on the login screen.
- Driver app header: Tammat wordmark, notifications bell, profile. Language (العربية / English) and theme (Auto / Light / Dark, Auto by default) live in Profile → Settings, not in a header bar.
- Workspace header: Tammat wordmark, global search (case number, plate, name), notifications, user menu (language, theme, sign out).
- Routing with react-router: / and /cases/:id etc. for the driver app; /work/login, /work/assessor/*, /work/adjuster/*, /work/workshop/*, /work/tow/*, /work/ops/*.

DEVELOPER PANEL (test tooling, NOT part of the product)
All testing controls built in this and later phases (connectivity simulator, failure injection, simulated clock, sample footage, seed and reset data, evidence debug, OTP codes, access checks) live in ONE hidden developer panel. It opens only with Ctrl+Shift+D or the URL flag ?dev=1, as a side drawer over the app. It never appears in normal use, has no button or link in the product UI, and must be completely excluded when the app is built for production unless the dev flag is set. Wherever later prompts mention test controls, put them in this panel.
- The real app starts EMPTY: a new driver sees no cases until they report one. Seed data is loaded only from the developer panel ("Load sample data").

LANGUAGE AND DIRECTION
- Arabic is the default language and the layout is RTL. English is LTR. Set dir and lang on <html>. Use logical CSS properties only (margin-inline-start, padding-inline-end, inset-inline-start); never left/right.
- Icons that imply direction (back, next, chevrons, timeline arrows) mirror in RTL. Maps, media controls, charts and the camera do not mirror.
- All strings come from src/i18n/ar.ts and src/i18n/en.ts with typed keys. No hardcoded user-facing text in components.
- Arabic copy is Modern Standard Arabic, plain and short. Western digits by default.

DESIGN TOKENS (put in src/styles/tokens.css as CSS variables, map them into tailwind.config)
Light theme:
  --bg #F7F7F5; --surface #FFFFFF; --surface-2 #F0F0EC; --border #E3E3DE; --border-strong #C9C9C2
  --text #14161A; --text-2 #5B6068; --text-3 #8A9098
  --accent #0F5E63; --accent-hover #0B4A4E; --accent-weak #E3F0F0; --on-accent #FFFFFF
  --critical #B42318; --critical-weak #FEE4E2; --warning #B54708; --warning-weak #FEF0C7
  --success #067647; --success-weak #DCFAE6; --info #175CD3; --info-weak #D1E9FF
Dark theme:
  --bg #0E1012; --surface #16191C; --surface-2 #1E2226; --border #2A2F35; --border-strong #3A4048
  --text #F2F3F4; --text-2 #A3A9B0; --text-3 #737A82
  --accent #5CC3C7; --accent-hover #7FD3D6; --accent-weak #12383A; --on-accent #0E1012
  --critical #F97066; --critical-weak #3D1512; --warning #FDB022; --warning-weak #3A2A06
  --success #47CD89; --success-weak #0E2E1F; --info #84ADFF; --info-weak #102A4C
Type: body 17px mobile / 15px web; scale 13 / 15 / 17 / 20 / 24 / 30; weights 400, 500, 600 only. Arabic line-height 1.6, Latin 1.45. Minimum size anywhere 13px.
Spacing: 4px grid. Radius: 8px controls, 12px cards, 20px sheets. Borders 1px. No shadows except one subtle elevation token for sheets and popovers: 0 8px 24px rgba(0,0,0,0.08) (dark: rgba(0,0,0,0.4)).
Motion: 150–250ms, cubic-bezier(0.2, 0, 0, 1). Respect prefers-reduced-motion by disabling all non-essential motion.
Touch targets: 48px minimum; 56px for primary roadside actions.
Auto theme: dark between local sunset and sunrise (approximate using 18:00–06:00 if location is unknown).

PRIMITIVES TO BUILD (src/ui/), each with all states: default, hover, focus-visible (2px accent ring, 2px offset), pressed, disabled, loading
Button (primary, secondary, ghost, danger; sizes md 44px, lg 56px; full-width variant), IconButton (requires aria-label), TextField (label always visible, helper text, error text, character count), Select, Checkbox, RadioCard (large tappable card for one-question screens), Stepper, Chip, Badge, Card, Sheet (bottom sheet on mobile, side sheet on web), Dialog, Toast (max one visible at a time), Tabs, Table (sortable, keyboard navigable, sticky header), EmptyState (title + one sentence + one action, no illustration), InlineProgress (labelled), Skeleton (only for content that will resolve within 2s), Timeline, KeyboardShortcutHint.
Build a /dev/ui route, reachable only from the developer panel, that renders every primitive in both themes and both directions, as a living style guide for the team.

TRUTH LEVELS (core concept, build now)
Every fact in a case has exactly one truth level. Build a <TruthChip level=...> component used everywhere a fact is shown:
- reported: outlined neutral chip, speech-bubble icon, label "Reported by {name}" / "أفاد به {name}"
- verified: success-outlined chip, check icon, label "Verified · {source}"
- ai_suggested: dashed accent outline, label "Suggested" / "مقترح" plus "{n} sources" link. NEVER use sparkle, robot or magic icons.
- reviewed: solid accent-weak fill, label "Reviewed · {reviewer} · {time}"
- official: neutral dark chip with shield icon, label "Official · {authority}"
Meaning is carried by shape, icon AND label, never colour alone.

DOMAIN MODEL (src/domain/types.ts) — define all of these now, even if later phases use them
Case { id, number (format TMT-YYYY-NNNNNN), state, openedAt, location {lat, lng, accuracyM, roadName?, landmark?}, insurerId, vehicleCount, participants[], createdBy }
CaseState = 'draft' | 'submitted' | 'under_assessment' | 'more_evidence_requested' | 'scope_approved' | 'repair_authorised' | 'in_repair' | 'ready_for_pickup' | 'handed_over' | 'declined' | 'total_loss' | 'settlement' | 'closed'
Participant { id, caseId, role ('driver_a'|'driver_b'|'passenger'|'witness'), name, nationalIdMasked, phone, inviteStatus, identityStatus }
Vehicle { id, caseId, participantId, plate, vin?, make, model, year, colour, registrationHolder, relationshipToDriver }
EvidencePackage { id, participantId, frozenAt?, manifestHash? , assetIds[] }
EvidenceAsset { id, packageId, kind ('photo'|'video'|'audio'|'document'), sha256, capturedAt, uploadedAt?, uploadState ('local'|'uploading'|'uploaded'|'quarantined'), device, vehicleId?, side?, captureStepId?, quality {blur, exposure, motion}, pose? }
DerivedAsset { id, sourceAssetIds[], process, processVersion, createdAt }
Fact { id, caseId, subject, value, truthLevel, sourceIds[], setBy, setAt, supersedes? }
Statement { id, participantId, questionTemplateId?, verbatimText, audioAssetId?, language, version, createdAt }
DamageObservation { id, vehicleId, part, damageType, region, factId }
Claim, InsurerDecision, RepairEstimate { lineItems[{type:'part'|'labour'|'paint'|'materials', description, qty, unitPriceSar, totalSar}], parentEstimateId? }, RepairOrder, TowOrder, Approval { actor, objectType, objectId, stepUp?, at }, AuditEvent { id, actor, action, objectType, objectId, purpose, at }, WorkflowEvent { id, caseId, type, payload, at, actor }

SIMULATED BACKEND (src/backend/) — this is the most important part of Phase 1
Build it as if it were a real server, with an async API and artificial latency:
- api.ts: the ONLY thing components may import for data. Every function is async, returns typed results, and adds 120–600ms random latency. Functions return {ok:true, data} or {ok:false, error:{code, message, retryable}}.
- store.ts: IndexedDB tables for every entity above.
- events.ts: an append-only event log (WorkflowEvent). Case state is NEVER set directly; it is derived by replaying events through a state machine (statemachine.ts) that only allows the transitions listed below. Expose subscribe(caseId, callback) so screens update live.
- Allowed transitions: draft→submitted (driver submits); submitted→under_assessment (assigned); under_assessment→more_evidence_requested (assessor asks) and back (driver adds); under_assessment→scope_approved (insurer approves); under_assessment→declined; under_assessment→total_loss→settlement→closed; scope_approved→repair_authorised (driver approves); repair_authorised→in_repair (car checked in); in_repair→ready_for_pickup (QC passed); ready_for_pickup→handed_over (pickup code used); handed_over→closed (7 days, no open issue); declined→closed. Any other transition throws.
- audit.ts: every api read or write of evidence appends an AuditEvent.
- adapters/: interfaces only for now (IdentityAdapter, VehicleDataAdapter, InsurerAdapter, NajmAdapter, TowAdapter, WorkshopAdapter). Each has a mock implementation. Later phases fill behaviour.
- seed.ts (loaded only from the developer panel): sample accounts and three sample cases in different states (one draft, one under_assessment with two drivers and 24 photos using placeholder images generated as simple SVG car silhouettes with labels, one in_repair). Realistic Saudi data: Riyadh and Jeddah locations, Arabic names, Saudi plate format (3 Arabic letters + 4 digits, e.g. "أ ب ج 1234"), insurers named "Insurer A" and "Insurer B" (do not use real insurer brands).
- "Load sample data" and "Reset all data" actions in the developer panel.

HOME SCREENS FOR THIS PHASE (real screens, finished quality)
- Driver home: one large "Report an accident" primary button (56px, full width, fixed in the thumb zone at the bottom), and below the header the driver's own cases with state and next step. With no cases: an empty state ("No reports yet. If you have an accident, start here.") — no illustration.
- Each professional workspace: a queue table of the cases that role is responsible for, using the Table primitive, with columns case number, age, state, next action. Clicking opens a case page showing the case spine: participants, vehicles, facts with TruthChips, and the event log.

ANTI-SLOP RULES (apply now and in every later phase)
- No gradients, glassmorphism, glows, neon, or decorative illustrations. Flat surfaces, 1px borders.
- No sparkle/robot/magic icons for AI anywhere. AI output is marked only by the "Suggested" TruthChip.
- One primary button per screen. Maximum two accent-coloured elements visible in any view.
- No exclamation marks in the driver app. Banned words in any UI string: oops, awesome, amazing, seamless, effortless, smart, magic, powerful, revolutionary, AI-powered, just, simply, easy, hang tight, "we're on it", "at fault", "your fault", admit, guilty.
- Every error message says what happened, whether data is safe, and what to do next.
- No spinner without a label if it lasts over 400ms. No fake progress bars.
- No carousels, confetti, or celebration animations.

ACCEPTANCE CHECKLIST (verify before finishing)
1. Switching Arabic/English flips direction with no broken layouts.
2. Light, dark and auto themes all work; text contrast meets WCAG AA everywhere.
3. /dev/ui shows every primitive in every state.
3b. Opening the app with no dev flag shows only the product: no frame, no role switcher, no test controls. Opening it on a phone fills the screen.
4. Reloading the page keeps data (IndexedDB).
5. Trying to force an illegal state transition from the console throws a clear error.
6. No component imports from src/backend/store.ts directly; only api.ts.
Finish with a short README section in the app describing the folder structure.
```

---

## PHASE 2 of 8 — Driver app: safety triage, open the case, identity and documents

```
Phase 2 of 8 for Tammat. Keep everything from Phase 1: tokens, primitives, i18n, truth levels, simulated backend, anti-slop rules. Only add and refine. Everything here is the real driver app at / (full screen, mobile-first). No frames, no previews, no role switching.

GOAL
Build the first three driver flows: F1 Safety triage, F2 Open the case, F3 Identity, licence, vehicle and consent. The driver is stressed, outdoors, one hand free, maybe at night, with patchy signal. Design for that: one question per screen, huge targets, no clutter.

GLOBAL DRIVER RULES
- One question per screen during F1–F2. Question in 24px/600 at the top, answers as RadioCards or full-width buttons in the bottom half (thumb zone).
- A thin step indicator at the top (segments, not a percentage).
- Every input autosaves to IndexedDB immediately (optimistic). Killing the tab and reopening resumes at the same screen with all inputs. Build a useDraftCase hook that handles this.
- Offline: add a connectivity simulator in the developer panel (Online / Slow 3G / Offline). When offline, show a single calm banner at the top: "No signal. Everything is saved on your phone." Nothing blocks.
- Back is always available and never loses data.

F1 SAFETY TRIAGE (must work before sign-in)
Screen 1 "Is anyone hurt?" — RadioCards: "Someone is hurt", "No one is hurt", and a smaller "Not sure" (treated as hurt).
Screen 2 "Any of these right now?" — multi-select RadioCards with icons and labels: Fire or smoke, Fuel leaking, Someone trapped, Car in a moving lane, None of these.
If hurt/not sure or any hazard: go to the Emergency screen. It shows: a large critical-coloured "Call 997" button (tel: link) and a secondary "Call 911"; the current location as coordinates plus nearest landmark in large readable type so the driver can read it aloud; one line "Your report is saved. Come back when you are safe." There are NO capture prompts on this screen. A small "I'm safe now" link is only enabled after the driver confirms; it continues to F2.
Otherwise go to F2.
Edge: if the driver does nothing for 60s, show one gentle line under the question; never auto-advance.

F2 OPEN THE CASE
Screen "Where did it happen?" — map (use Leaflet with OpenStreetMap tiles; OpenStreetMap is acceptable for the pilot) pinned to browser geolocation with an accuracy ring; road name via reverse geocoding (Nominatim) if available. Buttons "This is correct" / drag the pin. If geolocation is denied: an address search with recent places.
Screen "How many vehicles?" — Stepper 1, 2, 3, 4+. One vehicle skips all second-party steps later.
Screen "Case opened" — the case number in 30px/600, a copy button, and "We also sent it to you by SMS" (simulated). Creating the case calls api.createCase which appends a WorkflowEvent; the case is in state 'draft'.
Edge: if a draft case from this device exists from the last 6 hours, offer "Continue your report from {time}" before creating a new one.

F3 IDENTITY, LICENCE, VEHICLE (runs while the driver moves on)
- "Confirm it's you" with a Nafath-style simulated sign-in: enter national ID / Iqama (10 digits, validated), then a screen showing a 2-digit number "Open the Nafath app and choose {NN}" with a waiting state. The IdentityAdapter mock resolves after 4–25s (random). If it takes over 20s, the driver sees "You can continue. We'll finish checking in the background." and proceeds. The result later attaches to the case as a 'verified' Fact.
- Document capture for driving licence and vehicle registration (Istimara): open the camera with getUserMedia (rear camera preferred), draw a document-shaped frame overlay, and auto-capture when the frame is steady (compare consecutive frames; low difference for 800ms) and sharp (variance of Laplacian on a downscaled canvas above a threshold). Also allow uploading an image file for desktop testing.
- OCR: send the captured image to Gemini with a strict JSON schema response (responseSchema) for fields: fullName, idNumber, licenceNumber, expiryDate, plate, make, model, year, colour, registrationHolder. Each field returns value + confidence (0–1). Show the extracted fields as a review list with "Looks right" primary button; each field is editable inline. Fields with confidence under 0.7 show a warning-coloured "Please check" label. Store as 'reported' facts with the document asset as source; the identity adapter can later upgrade them to 'verified'.
- After 3 failed captures, show manual entry with input masks.
- If registration holder differs from driver name: ask "How are you related to the owner?" RadioCards: Owner, Family, Employer, Rental company, Other.
- Expired documents: record and show a neutral note "Expired on {date}. Your report continues; your insurer will see this." Never block.
- Policy: if the InsurerAdapter mock returns a policy for the plate, show it pre-filled for confirmation; else ask for a photo of the policy card (same OCR path).

CONSENT
One screen, plain language: a short list of what is collected (location, photos, voice, ID documents) and who sees it (your insurer, the assessor, the workshop for your car). A "Read the full notice" link opens a Sheet. A separate toggle, default OFF: "Use my anonymised photos to improve damage detection." Primary button "I agree and continue". Store an Approval record and an AuditEvent.

EVIDENCE FILES
Every captured image is immediately: hashed with SubtleCrypto SHA-256, stored as a Blob in IndexedDB with metadata (capturedAt, device user agent, dimensions), and added to an upload queue. Build src/backend/uploadQueue.ts: processes items with simulated network depending on the connectivity simulator, chunk progress, retries with exponential backoff, and resumes after reload. Show upload status only in one place: a small "{n} of {m} uploaded" line on the case home. Never lose a file.

STATES TO DESIGN for every screen: loading, offline, permission denied (camera, location), error with recovery, longest Arabic strings.

COPY EXAMPLES (use this tone)
- "Too blurry. Hold still for a second."
- "12 photos are saved on your phone and will upload when you have signal. You can continue."
- Never: "Oops", "Something went wrong", "Please try again later".

ACCEPTANCE
1. A full run F1→F3 works in Arabic and English, online and offline.
2. Kill the tab mid-F3; reopening resumes at the same field.
3. Emergency path never shows capture UI.
4. OCR returns structured fields with confidence; low-confidence fields are flagged.
5. Every captured file has a SHA-256 hash visible in a debug drawer (developer panel → "Evidence debug").
```

---

## PHASE 3 of 8 — Guided spatial capture with live quality checks

```
Phase 3 of 8 for Tammat. Keep everything from Phases 1–2. This phase builds F4 Guided capture, the most important driver screen. It must feel precise and calm, like a professional instrument.

CAPTURE SCREEN LAYOUT (full-screen camera, edge to edge, respecting safe-area insets)
Only three persistent elements:
1. Top: the current instruction, one line, 17px/600 on a translucent dark bar (this is the only translucent surface allowed in the app, for legibility over video). Example: "Stay where you are. Show both cars and the road."
2. Bottom-centre: the shutter/record control (72px), with the torch toggle to one side and "Skip this view" to the other.
3. Bottom strip above the shutter: the coverage indicator (see below).
No other overlays, logos or decorations.

CAPTURE PLAN
Step A — Scene overview: the driver records a 5–10 second slow pan from where they stand.
Step B — Plan: send 3 frames from the overview to Gemini with a JSON schema asking for: vehicles (index, approximate bounding box per frame, visible sides, visible damage regions, plate visible yes/no) and hazards (traffic lane visible near the camera). From that, generate a capture plan: for each vehicle, the required views — front, rear, left side, right side, each visible damaged area close-up, the plate — plus a "contact zone" view showing both cars together, and a "road and markings" view. NEVER generate a step that would require standing in a moving lane; if Gemini reports a live lane near a side, mark that view "skipped: unsafe" automatically.
If Gemini fails or is slow (>8s), fall back to a fixed checklist: 8 views per vehicle + contact zone + road. The fallback must be invisible to the driver except that it works.
Step C — Per-view capture: show the current view's instruction ("Vehicle 2 — front left corner. Take 3 steps back."). A small top-down car diagram (SVG) in the coverage strip highlights which side is next.

LIVE QUALITY CHECKS (run in a Web Worker on downscaled frames at ~8 fps; each must return in <120ms)
- Blur: variance of Laplacian; threshold tuned so a hand-held still photo passes.
- Exposure: luminance histogram; flag too dark (mean < 50) or blown out (>15% pixels at 250+).
- Motion: mean absolute difference between consecutive frames; flag "moving too fast".
- Overlap (for walking between views): ORB-like approach is too heavy; approximate with a downscaled frame similarity score against the last accepted frame; flag "move slower" if similarity drops sharply.
Show only ONE fix at a time, the most important: "Too dark. Turn on the torch." (with the torch button pulsing once, no looping animation), "Too blurry. Hold still for a second.", "Moving too fast. Slow down."
Auto-capture: when all checks pass for 600ms on the current view, capture automatically, give one short haptic (navigator.vibrate(15) where supported) and a brief 150ms white edge flash. Manual shutter is always available too; a manual photo that fails a check is kept but marked "low quality" for reviewers.
Night mode: when mean luminance is low for 3s, lower the blur threshold slightly and tag the photos "captured at night" so reviewers know.

POSE DATA
Browsers do not give ARKit/ARCore here. Record what we can: DeviceOrientationEvent (alpha, beta, gamma) and DeviceMotion where available, plus GPS, on every captured frame, stored as EvidenceAsset.pose with source 'device_sensors'. Design the type so a future native app can store source 'arkit' | 'arcore' with a full 4x4 transform and camera intrinsics.

COVERAGE INDICATOR
For each vehicle, a small top-down car outline with four sides and corners. Sides fill (accent-weak with accent border) as their views are captured; skipped sides show a diagonal hatch with the reason. Under it, one line listing gaps in words: "Vehicle 2: rear right not captured." Tapping the strip opens a Sheet with the full plan as a checklist.

SKIP WITH REASON
"Skip this view" opens a small Sheet with reason chips: Unsafe to stand there, Blocked, Car already moved, Can't reach, Other. A reason is required. Skipped views count as "resolved" for completeness.

CLOSE-UPS
For each damaged region from the plan, a close-up step with the instruction "Fill the frame with the damage." Require at least one frame per vehicle where the plate is legible (ask Gemini to confirm plate legibility on that frame; if not legible after 2 tries, allow skip).

VEHICLES-ALREADY-MOVED MODE
If the driver says the cars were already moved off the road (ask at the start of F4: "Are the cars still where they stopped?"), switch to a shorter plan: damage close-ups, plates, and a scene photo from where the crash happened if they can see it.

OVERHEATING / LONG SESSIONS
Every 60 seconds, checkpoint the session to IndexedDB. If the session runs over 4 minutes, show a calm line: "Saving your progress." Resuming restores the exact plan and completed views.

DONE SCREEN
"Photos saved" with per-vehicle counts, the upload line "{n} of {m} uploaded", and the primary button "Continue to your statement". Uploads keep running in the background via the Phase 2 queue.

STORAGE PRE-CHECK
At the start of F4, use navigator.storage.estimate(); if less than 300 MB is free, warn: "Your phone has {x} MB free. Photos need about 300 MB." with "Continue anyway".

DESKTOP TESTING
Because AI Studio preview runs on desktop, add a "Use sample footage" option in the developer panel that feeds a bundled set of sample crash images (generate simple placeholder SVG scenes of two cars if no images exist) into the capture pipeline so every step can be tested without a phone.

ACCEPTANCE
1. Quality checks visibly reject a blurred frame and a dark frame.
2. Auto-capture fires only on a stable, sharp frame.
3. Plan generation falls back silently to the fixed checklist when Gemini fails (add a developer-panel toggle "Fail AI calls" to test this).
4. Every capture has hash, timestamp, sensors data, view id, vehicle id, side.
5. Reloading mid-capture resumes at the same view.
6. No AI wording, sparkles or percentages appear on the capture screen.
```

---

## PHASE 4 of 8 — Statement interview, second party, review and submit

```
Phase 4 of 8 for Tammat. Keep everything from Phases 1–3. Build F5 Statement interview, F6 Second party joins, F7 Review and submit.

F5 STATEMENT INTERVIEW
Purpose: record what each driver says, word for word, and ask a few follow-ups that establish facts. It must never lead the driver, suggest fault, or summarise their words back to them as if it were their statement.
- Screen 1 "Speak or type": voice is default if mic permission is granted. Use the Web Speech API for live transcription where available, and also record the raw audio with MediaRecorder; store audio as an EvidenceAsset. If speech recognition is unavailable or the language is Arabic and recognition fails, send the audio to Gemini for transcription. Show a live waveform (simple bars, no glow).
- Screen 2 "In your own words, what happened?" The answer is stored verbatim as a Statement (version 1). Never edit or "clean up" the text automatically.
- Follow-ups: build src/interview/templates.ts with question templates grouped by incident type: rear_end, side_intersection, lane_change, parking, single_vehicle, roundabout, unknown. Each template has id, text (ar/en), slots, and a "reason" string (ar/en). Write at least 8 templates per type, factual and neutral. Examples: "Were both cars moving in the same direction?", "Was there a traffic light, stop sign or road marking at the junction?", "Where was your car when you first saw the other car?"
- Interview engine (src/interview/engine.ts): call Gemini with the driver's free answer, the incident's evidence summary (vehicles, damaged sides from the capture plan) and the template list. Gemini must return JSON: {incidentType, nextTemplateId, slotValues, reason}. The engine ONLY uses template ids that exist; any unknown id is rejected and the next fixed template is used instead. Ask 3–6 follow-ups, then stop.
- Each question shows its reason in 13px text-2 under it: "Asked because the damage is on the front left."
- Assistant turns are capped at 2 sentences and 30 words. Add a guard that truncates and logs any violation.
- Read-back screen: the driver sees their OWN words for every answer (not a summary), each with an "Edit" link. Edits create a new Statement version; old versions remain in history.
- Driver can answer "I'd rather not say" on any question; store as declined and continue.
- Banned in any assistant text: fault, liable, blame, admit, guilty, "you should have". Add a runtime filter that blocks a Gemini response containing these and falls back to the template text.

F6 SECOND PARTY JOINS (only when vehicleCount >= 2)
- On Driver A's phone: "Add the other driver" screen with a QR code (use a QR library) encoding an invite link, plus "Share link" buttons (WhatsApp, SMS — simulated with navigator.share where available).
- The invite link (/join/:token) opens the same driver app for Driver B, in Driver B's own signed-in session, and runs F1, F3, F4 and F5 for Driver B independently. To test with one computer, open the link in a private window or a second browser; never add a role switcher for this.
- Mutual blindness: Driver A can never see Driver B's statement or photos and vice versa. Enforce this in api.ts with an authorisation check based on the current role and participant; any attempt returns {ok:false, error:{code:'forbidden'}}. Each side only sees "The other driver has submitted" / "has not submitted".
- Late join: Driver B can join up to 72 hours later (add a developer-panel control "Advance clock" by hours). Late captures are tagged "Captured {n} hours after the report. The scene may have changed."
- If Driver B never joins, Driver A submits alone. Copy: "The other driver has not submitted. Your report is complete without them."
- If Driver B disputes involvement, give them a short path: "I wasn't involved" with a brief statement.

F7 REVIEW AND SUBMIT
One scrollable summary page (this one may be denser): location with mini map, vehicles, people, photo counts per vehicle, first 140 characters of the statement verbatim, and the completeness result in plain words, e.g. "Vehicle 1: all sides captured. Vehicle 2: rear right skipped (blocked)."
Completeness gate rules: each vehicle has all plan views captured or skipped-with-reason, at least one plate frame, at least one contact-zone or scene view, and a statement or a recorded decline. If the gate fails, show exactly what's missing with a "Capture now" link to that view; the driver may still submit ("Submit anyway"), which marks the case "incomplete at submission" for the assessor.
Single primary button: "Submit to {Insurer}".
On submit: freeze the EvidencePackage — compute a manifest (sorted list of asset ids and their SHA-256 hashes), hash the manifest, store manifestHash and frozenAt. Append WorkflowEvent 'driver_submitted' so state moves draft→submitted. After freezing, any new photo the driver adds becomes a new, separately hashed asset in a new "addition" package; the frozen package is never changed.
Post-submit screen: "Sent to {Insurer}" with the case number and what happens next with a time range: "An assessor will review your case. Most reviews start within 1 working day."

ACCEPTANCE
1. Statement text is stored exactly as spoken/typed; edits create versions.
2. Interview never shows a question that is not in templates.ts.
3. Driver A cannot fetch Driver B's data through api.ts (write a small test in the developer panel: "Run access checks" that tries and shows pass/fail).
4. Submitting produces a manifestHash; changing any stored asset afterwards makes the debug drawer show "manifest mismatch".
5. Advance clock + late join works and tags the late evidence.
```

---

## PHASE 5 of 8 — Durable workflow engine, case timeline, notifications, operations console

```
Phase 5 of 8 for Tammat. Keep everything from Phases 1–4. This phase makes the case behave like a real long-running process that survives failures, and gives the driver and operations team a truthful view of it.

WORKFLOW ENGINE (src/backend/workflow/) — simulate Temporal's guarantees in the browser
- One parent workflow per case, plus child workflows: verification, evidenceUpload, reconstruction, assessment, claim, recovery, repair, handover.
- Each workflow is a list of activities (async functions calling adapters). Persist workflow state after every activity in IndexedDB so a page reload resumes exactly where it stopped — this simulates a worker crash. Add a developer-panel control "Crash workers" that reloads the engine mid-activity and verifies no activity runs twice (use idempotency keys per activity execution; adapters must ignore duplicates).
- Retry policy per activity: initial 1s, backoff x2, max 5 attempts, jitter; after that the activity goes to a dead-letter list.
- Timers: activities can wait for signals (e.g. "driver approved") or timeouts (e.g. "if no assessor in 24h, escalate"). Timers use the simulated clock from Phase 4.
- A child workflow failing NEVER moves the case state backwards; it records a Fact like "Reconstruction unavailable" or "Identity check pending" and the parent continues.
- Circuit breaker per adapter: after 5 consecutive failures, open for 60 simulated seconds; calls fail fast with retryable errors and go to a manual queue.

ADAPTER BEHAVIOUR (fill the Phase 1 mocks)
Each mock adapter gets configurable failure modes in the developer panel: Healthy, Slow (3–10s), Flaky (30% errors), Down. InsurerAdapter webhooks: simulate incoming events with signatures; the webhook processor validates the signature, stores the raw event, deduplicates by event id, and handles out-of-order delivery per case (hold an event until its predecessor arrives, or reconcile by version). Add developer-panel buttons "Send duplicate webhook" and "Send out-of-order webhooks" to prove it.

CASE TIMELINE — DRIVER F8 (home screen while a case is open)
- Top card: the ONE thing the driver must do, or "Nothing needed from you" with the expected next event and a date range ("Assessment expected Sun 22 – Mon 23 Dec").
- Below: the event timeline, newest first, each event one line with time and a small state icon. Only events from WorkflowEvents appear; there is no other way to change the timeline.
- Facts the driver sees: only reported, verified, official, and reviewed damage after assessor sign-off. Never ai_suggested facts.
- "Request more evidence" from an assessor (Phase 6) appears as the top task with the exact view needed and a "Capture now" button that opens F4 straight at that view.

NOTIFICATIONS
- In-app notification centre for every role, plus real Web Push notifications where the browser allows (service worker + Notification API), and an in-app banner at the top of the driver app when it is open (slide down, 4s, tap opens the relevant screen). Push events map 1:1 to timeline events. No marketing notifications.
- Copy rule: what happened + when + what's next. Example: "Insurer A is reviewing the repair estimate. Most reviews finish within 2 working days."

OPERATIONS CONSOLE (/work/ops, desktop, keyboard-first)
- Stuck cases queue: any case with no state change past its SLA (define SLAs per state in a config file: submitted→assessed 24h, estimate approval 48h, repair per estimate days). Columns: case, state, time in state, SLA remaining (warning under 25%, critical when breached), blocker, owner.
- Integration health: one row per adapter with status (Healthy / Degraded / Down), last success time, error rate over the last 50 calls, circuit state. Each row links to its failed calls.
- Dead-letter queue: failed activities with payload preview (personal data masked), error, attempts, and actions Retry, Retry all for this adapter, Mark resolved (requires a note).
- Audit search: filter AuditEvents by case, actor, action, date; export CSV.
- Keyboard: J/K to move, Enter to open, R to retry, / to search, ? to show all shortcuts. Shortcut hints visible in tooltips.
- No vanity tiles. The only summary at the top is a single row of counts, each a link to its queue: "Stuck 3 · Failed jobs 7 · Adapters degraded 1".

OBSERVABILITY (browser version, until the real backend exists)
Every api call and activity carries a traceId tied to the caseId; the Evidence debug drawer gets a "Trace" tab that shows the span list for a case (name, duration, status). Mask national IDs and phone numbers in all traces and logs.

ACCEPTANCE
1. Set InsurerAdapter to Down, submit a case: case stays submitted, activity retries, goes to dead-letter, ops console shows it, Retry succeeds after setting Healthy.
2. Crash workers mid-flow 5 times: no duplicate events, no stuck case.
3. Duplicate and out-of-order webhooks produce exactly one correct state change.
4. Driver timeline matches the event log exactly.
```

---

## PHASE 6 of 8 — Evidence Review Studio, damage AI, dossier

```
Phase 6 of 8 for Tammat. Keep everything from Phases 1–5. Build the Evidence Review Studio for the Assessor and Insurer adjuster roles. This is the flagship professional surface: dense, fast, keyboard-driven, and honest about what is known.

LAYOUT (desktop, min width 1280; three resizable panes, sizes saved per user)
- Left — Case spine (280px default): participants, vehicles, and facts grouped by subject, each with its TruthChip. A "Conflicts" block pinned at the very top when any two reported facts disagree (e.g. Driver A says the light was green, Driver B says red): both shown side by side, attributed, with a conflict marker. The system never picks one.
- Centre — Evidence canvas, with a segmented control: Photos | Scene | Compare.
  - Photos: grid grouped by vehicle, then by side (front, rear, left, right, close-ups, plate, scene), never by upload order. Thumbnails progressive. Each thumbnail shows small badges: low quality, night, late capture, manual.
  - Scene: a three.js (react-three-fiber) top-down and orbit view showing a simple ground plane, the two vehicles as labelled boxes placed from the capture plan's relative positions, and each photo's camera position as a small frustum (from GPS + device orientation). Clicking a frustum opens the original photo in a lightbox. Show a clear label: "Camera positions are approximate (phone sensors). Not a measured reconstruction." Reserve a slot for a future mesh ("3D reconstruction: arrives in release 2").
  - Compare: Party A vs Party B split view, synchronised by vehicle and side. Never merged into one gallery.
- Right — Inspector (360px): for the selected photo or part: provenance (SHA-256, captured at, uploaded at, device, uploader, package, manifest status), AI suggestions with evidence thumbnails, annotations, and review history.
- Photo lightbox: zoom/pan, annotation tools (rectangle, arrow, note), and next/prev within the same vehicle side.

VEHICLE DIAGRAM AND PART LOOKUP
Above the photo grid, an SVG top-down diagram of each vehicle with ~20 named parts (front bumper, bonnet, left headlight, front-left wing, front-left door, rear-left door, left mirror, ... rear bumper, boot lid, windscreen, rear windscreen, roof, wheels). Clicking a part filters the grid to every photo showing it, sorted by sharpness. Parts with AI-suggested damage get a dashed accent outline; reviewed damage gets a solid accent fill; nothing else uses colour.

DAMAGE AI
- For each vehicle, send its photos (batch of up to 12 per call) to Gemini with a strict JSON schema: [{part, damageType ('scratch'|'dent'|'deformation'|'crack'|'broken'|'missing'|'paint'), region, evidencePhotoIds[], visibleInPhotos:int, needsStructuralInspection:boolean}].
- Discard any suggestion without at least one evidencePhotoId that exists. Log discarded ones in the debug drawer.
- Show confidence ONLY as three bands, derived from how many distinct photos show it: "Clear in 3+ photos", "Visible in 1–2 photos", "Uncertain — check". Never show a percentage anywhere.
- Never infer hidden structural damage. If needsStructuralInspection is true, show "Inspect for structural damage" as a task, not a finding.
- Every suggestion is an ai_suggested Fact with sourceIds = photo ids and the model name/version recorded.

REVIEW ACTIONS (keyboard-first)
- With a suggestion focused: A = accept, C = correct (opens an inline form to change part/type/region, and requires a reason code: wrong part, wrong damage type, not damage, pre-existing, duplicate, other), R = reject (requires reason). Each action creates a new 'reviewed' Fact that supersedes the suggestion; history keeps both.
- Assessor can also add damage manually from the diagram (N).
- "Request more evidence" (E): opens a pre-written request naming the exact missing view ("Vehicle 2, rear right, 2 metres back"), editable; sending it appends a WorkflowEvent, moves the case to more_evidence_requested, and creates the top task in the driver's F8 timeline (Phase 5).
- Shortcut legend on "?". Show the current shortcut next to each action button.

DOSSIER
Build "Generate dossier" which assembles, in this fixed order:
1. Established by evidence (verified and reviewed facts only).
2. Party A's account (verbatim excerpts with links to the full statement and audio).
3. Party B's account (same).
4. Conflicts between accounts and evidence.
5. Missing evidence and open questions.
6. Items requiring a human decision.
Gemini may draft sections 4 and 5 only, returning JSON with each item citing fact/statement ids; items without citations are discarded. Sections 1–3 are assembled deterministically from data, not by the model. Accounts are never merged into one narrative. No liability recommendation appears anywhere — add a filter that blocks words like fault, liable, responsible for the accident.
Dossier view: a clean print-ready page (A4 print stylesheet) with every item carrying its TruthChip and source links. "Sign off" requires the assessor to confirm; it records an Approval, sets facts to reviewed, and fires the WorkflowEvent that lets the insurer decide. Export as PDF (browser print) and as JSON (every field carries truthLevel and sourceIds).

PERFORMANCE
Opening a case with 120 photos must be interactive within 2 seconds: virtualise the grid, generate thumbnails once and cache them in IndexedDB, lazy-load the three.js view.

ACCEPTANCE
1. Click "front-left wing" → only photos showing it, sharpest first.
2. A/C/R work without the mouse; corrections require a reason.
3. No percentage confidence anywhere; no suggestion without evidence links.
4. Party A and B never appear merged.
5. Dossier sections 1–3 contain no model-written text.
```

---

## PHASE 7 of 8 — Claims workspace, insurer portal, workshop portal, recovery portal

```
Phase 7 of 8 for Tammat. Keep everything from Phases 1–6. Build the operational portals that take a case from assessment to repair.

CLAIMS WORKSPACE (insurer adjuster accounts, /work/adjuster)
- Queue sorted by SLA risk, not arrival. Columns: case, age, state, next action, blocker, SLA remaining, assigned to. Saved filters as tabs: My queue, Awaiting decision, Awaiting documents, Supplements, Total loss.
- Case view reuses the Studio's spine and inspector (read-only evidence for adjusters unless they also hold the assessor role).
- Decisions are structured forms, never free text: Approve scope (select the reviewed damage items and repair method per item: repair / replace), Decline (reason code + required note), Request documents (checklist of document types), Refer to investigation, Declare total loss (with valuation input in SAR). Each decision goes through InsurerAdapter.receiveDecision and appends WorkflowEvents. Free text is only ever a note attached to a decision.
- Deductible and the approval threshold (above which the driver must confirm with Nafath step-up in Phase 8) are configured per insurer on a Settings page.
- Insurer partner portal mode: a toggle in Settings that applies the insurer's brand colour to the accent token only (one colour, validated for AA contrast; reject colours that fail) and the insurer's name in the top bar. Everything else stays Tammat's design system. Include bulk CSV export and an SLA report table (per week: cases received, decided, median decision time, breaches).

WORKSHOP PORTAL (workshop accounts, /work/workshop) — tablet-first (design at 1024x768, touch targets 48px)
- Jobs board with columns by stage: Arriving, Intake, Estimate, Awaiting approval, In repair, QC, Ready, Handed over. Cards show plate, make/model, insurer, days in stage. Drag-and-drop is allowed only for in-shop stages (disassembly → body → paint → reassembly → QC); stages that depend on insurer or driver actions can only change through events.
- Intake: on arrival, a checklist with mandatory photos (6 angles + odometer + fuel level) captured with the Phase 3 camera component (quality checks on), and a note of pre-existing damage.
- Estimate builder: line items only — type (part, labour, paint, materials), part name from the reviewed damage list or free entry, part number, OEM/aftermarket, quantity, unit price SAR, labour hours x hourly rate. Totals with VAT 15% shown separately. The API rejects a lump-sum estimate (an estimate with a single line and no detail). Each line links to the reviewed damage item it addresses; lines that address nothing are flagged for the adjuster.
- Supplementary estimate: during repair, "Found hidden damage" creates a child estimate with new photos attached; it goes back through adjuster approval; the original stays unchanged.
- Progress: updating a stage sends a WorkflowEvent and updates the driver's timeline. Estimated ready date is required when entering In repair.
- Ready for pickup: requires after-repair photos (same 6 angles) and a QC checklist sign-off.

RECOVERY PORTAL (tow operator accounts, /work/tow) — mobile-first, full screen on the operator's phone, one-hand use
- Job offers arrive with a countdown (90s) to accept; show pickup location, drop-off workshop, distance, vehicle, and fee in SAR.
- After accepting: "Navigate" opens Google Maps / Waze deep links; status buttons En route, Arrived, Loaded, Delivered.
- At pickup: mandatory 6-angle condition photos with quality checks, then driver signature on glass (canvas signature pad) and a "Driver not present" path with a reason.
- At drop-off: workshop staff signature and time.
- GPS track (simulated points) stored only for the job duration and deleted 30 days after delivery (show that retention note in the job details).
- Driver-side: the driver's F8 timeline shows tow events and an ETA line. Add a "Request a tow" action in the driver app after submit, which creates a TowOrder through TowAdapter.

CROSS-PORTAL RULES
- Every portal is a view of the same case. No portal has its own copy of case data.
- Anything that changes money, repair scope or case state requires a named user and creates an Approval + AuditEvent.
- Each portal has full empty, loading, error and offline states, designed, not default.

ACCEPTANCE
1. Run a case end-to-end through adjuster approval → workshop estimate → adjuster approves estimate → in repair → supplement → approval → ready.
2. Lump-sum estimate is rejected with a clear message.
3. Tow job with signatures appears on the driver timeline.
4. Insurer brand colour that fails contrast is refused with the reason.
```

---

## PHASE 8 of 8 — Repair approval, handover, end-to-end test run, quality hardening

```
Phase 8 of 8 for Tammat. Keep everything from Phases 1–7. Finish the driver journey, then harden the whole app so it is ready for a pilot with a real insurer.

F9 REPAIR APPROVAL (driver)
When the case reaches scope_approved and the workshop estimate is approved, the driver sees one screen:
- Workshop name, distance, and address with a map link.
- What will be repaired vs replaced, as two plain lists using part names in everyday language ("Front bumper — replaced").
- Out-of-pocket amount (deductible) in SAR, large and clear; "Insurer A pays the rest."
- Estimated ready date as a range.
- Courtesy car eligibility (from the policy mock).
- If the insurer allows a choice of workshop, show up to 3 options as RadioCards with distance, ready date and rating; otherwise show none.
Primary button "Approve repair". If the deductible or total exceeds the insurer's threshold (Phase 7 settings), require a simulated Nafath step-up confirmation. Records an Approval with stepUp method and fires 'driver_approved_repair'.

F10 HANDOVER (driver)
- When the workshop marks Ready, the driver gets: a pickup time slot picker (next 3 working days, 1-hour slots), a 6-digit pickup code shown large, and the after-repair photo set.
- At pickup: a walkaround checklist (exterior, lights, interior, documents returned), a signature on glass, and an optional "Report an issue" that creates an issue sub-case with photos WITHOUT reopening the claim workflow.
- Case moves handed_over → closed after 7 simulated days with no open issue.
- After closing, the driver may rate the experience once: "How easy was reporting?" 1–7 scale. No other surveys.

END-TO-END TEST RUN (developer panel → "Run end-to-end test")
An automated test, not a user-facing feature: it drives one complete two-car case through the real api.ts calls each role would make — Driver A triage → capture (sample footage) → statement → invite Driver B → B submits → submit → assessor review → dossier sign-off → adjuster approval → tow → workshop estimate → approval → repair → driver approval → handover → closed — and reports pass/fail per step in the developer panel. Options to inject failures during the run (insurer down, AI fails, driver offline) and confirm the case still completes. It never changes what a normal user sees.

QUALITY HARDENING — audit and fix the whole app
1. Copy linter: build src/quality/copyLint.ts that scans both i18n files for the banned word list (Phase 1) and for exclamation marks in driver strings; show results on a /quality page and fix every violation.
2. Anti-slop audit on /quality: a checklist the app evaluates where it can (e.g. counts of primary buttons per route via a dev-only data attribute, presence of percentage confidence strings, sparkle icon imports) and lists manual checks for the rest.
3. Accessibility: every interactive element reachable by keyboard with visible focus; all icons-only buttons have aria-labels; images of evidence have alt text "Photo {n}, vehicle {v}, {side}"; live regions announce upload progress and timeline updates politely; test with Arabic screen reader labels; dynamic type up to 200% without clipped buttons (test by setting root font-size to 200%).
4. States: walk every route and make sure loading, empty, partial, offline, error, permission-denied and long-content states exist and look designed. Longest-string test: render with a pseudo-locale that expands strings by 40%.
5. Performance budgets, shown on /quality with measured values: driver first screen interactive < 1.5s on a throttled CPU (4x), screen transitions < 300ms, Studio with 120 photos interactive < 2s. Fix anything over budget (code-split per role, lazy-load three.js and Leaflet, memoise heavy lists).
6. Privacy: mask national IDs (show last 4 digits) and phone numbers everywhere except the fields' owner and roles with a recorded purpose; blur faces and third-party plates in thumbnails using a simple on-device blur over regions Gemini returns (originals stay unblurred in storage; blurred versions are DerivedAssets).
7. Truth levels: confirm the driver app never shows an ai_suggested fact; confirm every export field has truthLevel and sourceIds.
8. Remove dead code, unused dependencies and leftover console logs. Keep the README updated with: architecture, folder map, how the simulated backend maps to the future real backend (Postgres + Temporal + adapters), and the list of things that are simulated.

FINAL ACCEPTANCE
- The end-to-end test run passes in Arabic and in English, light and dark, with and without injected failures, and every screen of every role looks finished.
- /quality shows zero copy-lint violations and all budgets green.
- No evidence file is ever lost across reloads, offline periods and simulated crashes.
```
