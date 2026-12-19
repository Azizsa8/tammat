# Tammat (تمت) — Google AI Studio prompt package 1 of 4: Driver app

**Audience:** the everyday driver (civilian) who has just had an accident.
**Next packages:** 2 Administration · 3 Insurers · 4 Maintenance and parts sourcing.

## How to use this package

1. In Google AI Studio, open **Build** and start a new app.
2. Paste **Prompt 1**. Wait until it finishes and the app runs.
3. Paste the next prompt **in the same project**. Never start a new project between prompts.
4. After each prompt, check its **Acceptance checks** yourself in the preview at full width and at phone width. If one fails, reply: `Acceptance check "<name>" fails: <what you see>. Fix only that.`
5. When all 8 are done, download the source code (zip) and hand it over. It will be moved into the Tammat repo and deployed.

Every prompt repeats the **non-negotiable rules** at the top on purpose. AI Studio forgets earlier instructions; repetition keeps it on track.

---

## Prompt 1 — Foundation: the real app shell, design system, data layer

```
You are building the REAL production web app "Tammat" (تمت), a Saudi car-accident reporting and claims platform. This is the Driver app. Do the work, do not describe it.

NON-NEGOTIABLE RULES (apply to this and every later prompt)
1. Build the actual app. NEVER render a phone frame, device mockup, bezel, notch, "preview" wrapper, marketing landing page, or a page that shows screenshots of an app. The root route IS the app. When the browser is phone-width the app fills the screen edge to edge like a native app; when wide it becomes a proper desktop layout.
2. Responsive by layout, not by scaling: mobile-first CSS. Breakpoints: <768px = phone layout with a bottom tab bar; 768–1199px = tablet with a left navigation rail; >=1200px = desktop with a left rail and a two-column content area (max content width 1200px, centred). No horizontal scrolling at any width from 320px to 2560px. Respect safe areas with env(safe-area-inset-*). Use 100dvh, not 100vh.
3. Arabic first. Default language Arabic with dir="rtl"; English available with dir="ltr". Every string lives in a translation file (src/i18n/ar.ts and en.ts) — no hard-coded text in components. Use Western digits (0-9) in both languages. Use CSS logical properties (margin-inline-start, padding-inline-end, inset-inline) so RTL works without special cases. Car diagrams never mirror: physical left/right of a car stays physical.
4. Only design tokens. Every colour, radius, spacing, shadow and font size comes from src/styles/tokens.css custom properties. No raw hex values, no ad-hoc pixel values in components.
5. Words we never use anywhere in the UI: at fault, your fault, guilty, admit, blame, oops, awesome, amazing, seamless, effortless, smart, magic, just, simply, easy, AI-powered. Liability is decided by Najm, never by this app; say "Najm will issue the liability decision".
6. One primary action per screen (the black pill button). Everything else is secondary.
7. Evidence is never lost: anything the driver captures is saved locally (IndexedDB) before any network call, with its SHA-256 computed via Web Crypto.
8. Truth levels on every fact shown to users: Reported (said by a person), Suggested (produced by a model — never shown as fact), Verified (checked against a registry), Reviewed (confirmed by a licensed assessor), Official (issued by Najm or the insurer). Show a small label next to facts.
9. Accessibility: WCAG 2.2 AA contrast, visible focus rings, every icon button has an aria-label, minimum touch target 44x44px, respects prefers-reduced-motion and prefers-color-scheme.

STACK
React + TypeScript (the AI Studio default). Libraries: react-router-dom (routing), zustand (state), framer-motion (motion), idb-keyval (IndexedDB), lucide-react (icons, 1.75 stroke), three + @react-three/fiber + @react-three/drei (3D car, used from prompt 2). Folder structure:
src/app (shell, routes), src/features/<feature>, src/components (design system), src/styles (tokens.css, global.css), src/i18n, src/domain (pure TypeScript logic, no React), src/data (mock API + IndexedDB repositories), docs/RULES.md.

DESIGN TOKENS — create src/styles/tokens.css exactly with these values (light, and dark under [data-theme="dark"] plus prefers-color-scheme):
canvas #EEF0F3 / #0D0E10; surface #FFFFFF / #17191C; surface-sunken #E6E8EC / #101113; line #E2E4E8 / #26292E;
ink #121316 / #F3F4F6; ink-2 #5C616A / #A3A8B0; ink-3 #9DA2AA / #6A7079;
action #121316 / #F3F4F6; on-action #FFFFFF / #121316;
success #2FBF71 / #3DD685; success-soft #D8F6E5 / #123323;
danger #EE3F2C / #FF5A47; danger-soft #FDE1DC / #3A1612;
warning #E9A800 / #F5BF2A; warning-soft #FCF0CC / #3A2E0A;
raised-hi #FFFFFF / #23262B; raised-lo #E8EAEE / #131518; action-hi #383B42 / #FFFFFF; action-lo #08090B / #D6D9DE.
Radius: card 26px, control 18px, chip 999px. Spacing scale 4, 8, 12, 16, 20, 24, 32, 40, 56. Sizes: primary button height 56px, circle button 44px (56px large), status pin 34px, tab bar 72px.
Fonts: "IBM Plex Sans Arabic" for Arabic, "Inter" for English (load from Google Fonts); display 34/40 semibold, title 22/28 semibold, headline 17/22 semibold, body 16/24 regular, caption 13/18 medium, micro 11/14 medium.
Shadows: card = 0 1px 2px rgba(0,0,0,.04), 0 12px 32px rgba(18,19,22,.06); float = 0 16px 40px rgba(18,19,22,.14).
Gradients are allowed ONLY for material and depth (raised controls, car paint, glass): never as decorative page backgrounds.

VISUAL IDENTITY (follow strictly)
Calm, premium automotive minimalism: soft off-white canvas, white rounded cards with a hairline border and a soft two-layer shadow, a black pill primary button lit subtly from the top (action-hi → action-lo vertical gradient + 1px top highlight), round "raised" icon buttons (raised-hi → raised-lo disc inside a sunken ring), pill chips where the selected chip looks pressed in, green/red/grey status pins, a 4-icon tab bar with a filled icon and a small dot under the active tab. Lots of whitespace, no clutter, no stock illustrations, no emoji.

DESIGN SYSTEM — build these components in src/components with all states (default, hover, pressed, focus, disabled, loading) and use them everywhere:
Card, PrimaryButton (tones: action, danger; loading spinner state), SecondaryButton, TextAction, CircleButton (raised/flat, optional badge dot), QuickAction (circle + label), ChipGroup, Tag (neutral/success/warning/danger + truth-level variant), StepBar (segmented progress), TopBar (title, subtitle, leading and trailing slots), TabBar (phone) and NavRail (tablet/desktop) driven by the same route list, Sheet (bottom sheet on phone, centred dialog on desktop), Toast, Skeleton (shimmer), EmptyState, ErrorState (always says what happened, that data is safe, and what to do), Field (text, phone, plate, date), Toggle, Checkbox, Avatar, SectionHeader, Divider, LoadingScreen.
Press feedback: scale .97 with a spring (framer-motion), 120ms. Page transitions: 220ms fade + 8px slide in reading direction. Disable all non-essential motion under prefers-reduced-motion.

APP SHELL AND ROUTES
Tabs: Home (/), Cases (/cases), Report (/report — starts the accident flow), Settings (/settings). The accident flow (/report/*) is full-screen without the tab bar on phone. Add a 404 route styled with EmptyState.

DOMAIN (src/domain, pure TypeScript, with unit-testable functions)
- caseMachine.ts: states draft → submitted → assigned → infoRequested ↔ assigned → reviewed → decided → inRepair → awaitingApproval → handedOver → closed, plus withdrawn (from draft or submitted). Events: submit, assign, requestInfo, provideInfo, signDossier, decide(approved), startRepair, finishRepair, approveRepair, rejectRepair, close, withdraw. Each event lists which roles may send it (driver, assessor, adjuster, workshop, operations, system). next(state, event, role) throws a typed error when not allowed. State is always derived by replaying the event log, never set directly.
- evidence.ts: EvidenceItem { id, kind: photo|video|audio|document|statement, sha256, capturedAt, byteCount } and buildManifest(caseId, items) that sorts by id and computes a root SHA-256 over "tammat-manifest-v1\n"+caseId+each "id|kind|sha256|byteCount" line.
- truth.ts: the five truth levels with labels.

DATA LAYER (src/data)
A mock API with realistic latency (300–900ms) and a 5% random failure toggle in Settings › Developer, so loading and error states are always exercised. Seed data: one driver "عبدالله العتيبي / Abdullah Alotaibi", vehicle Toyota Camry 2024, colour black, Saudi plate "أ ب ج 1234 / ABJ 1234", insurer "التعاونية / Tawuniya", comprehensive policy valid to 2027-03-31, one past closed case and one active case in state assigned. Repositories read/write through IndexedDB so data survives reloads.

DELIVER IN THIS PROMPT
The shell, tokens, design system, i18n with language toggle (instant RTL/LTR switch), theme toggle (system/light/dark), routing, domain + data layer, and docs/RULES.md that copies the NON-NEGOTIABLE RULES and the VISUAL IDENTITY above so later work can follow them. Home, Cases, Report and Settings may show simple placeholders built from real components for now.

ACCEPTANCE CHECKS
- Opening the app shows the app itself, never a phone frame or a landing page.
- At 375px wide: bottom tab bar, no horizontal scroll. At 1440px: left rail, centred content.
- Switching to English flips the whole layout to LTR instantly; back to Arabic flips it back.
- Dark mode changes every surface; nothing stays white.
- grep the code for "#" colour literals outside tokens.css: none.
```

---

## Prompt 2 — Home, vehicle and the 3D car

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. Reminder: no phone frames or previews; the app itself, responsive from 320px to 2560px; Arabic RTL first; tokens only.

BUILD THE HOME SCREEN (/)
Phone layout, top to bottom:
1. TopBar: menu CircleButton at the start, vehicle name "كامري 2024 / Camry 2024" as title with plate "ABJ 1234" below it in ink-3, a notification bell CircleButton at the end with a red badge dot when unread notifications exist.
2. Hero: a 3D model of the driver's car (see 3D CAR below), about 220px tall on phone, 320px on desktop, sitting on a soft contact shadow, slowly idling (gentle 4° yaw sway, 8s loop). The user can drag to rotate it (inertia, springs back to the 3/4 front view after release). Below it, a row of small chips: colour, policy status (green "Insured"), and the last-updated time.
3. Two cards side by side: "Current case" (title, warning Tag "Under review", "Updated 14 min ago" on its own line, StepBar 9 segments with 4 done, big "4" with "/9") and "Insurance" (insurer name, green Tag "Valid", shield icon, valid-until date).
4. QuickActions row of four: Call Najm (phone 920000560), Tow request, Documents, Emergency (red icon, opens a sheet with 911, 997 Red Crescent, 998 Civil Defense, 993 Traffic Police — each tappable as tel: links).
5. Two cards: "Next step" (plain sentence of what happens next and whether the driver must do anything) and "Accident location" (pin icon + address).
6. Sticky bottom PrimaryButton "Report an accident / الإبلاغ عن حادث" with a camera icon, sitting above the tab bar, which starts /report.
Desktop layout: hero and the two cards in the left column (60%), next step / location / quick actions in the right column (40%), the primary button in the hero card.

3D CAR
Build src/features/vehicle/Car3D.tsx with @react-three/fiber + drei:
- Load a glTF model from /models/sedan.glb when that file exists. Until a licensed model is supplied, generate a refined procedural sedan from geometry so the app never shows an empty box: a lofted body with rounded shoulders, separate glass greenhouse (dark tinted, reflective), four wheels with 5-spoke rims and dark tyres, LED headlight strips and a full-width red tail strip, door seams as thin dark lines, side mirrors. It must read as a modern mid-size sedan from every angle, not a toy.
- Car paint is a MeshPhysicalMaterial with clearcoat 1, clearcoatRoughness .08, metalness .6, roughness .35, colour taken from the vehicle (black → #1A1C20). Use drei Environment with a soft studio preset and ContactShadows. Tone mapping ACES, sRGB output.
- Props: color, view ("hero" | "topDown"), interactive, zoneStatuses (used in prompt 4 to place pins on the car). In topDown view the camera looks straight down, orthographic, car pointing up.
- Performance: dpr [1, 2], frameloop "demand" when idle-animation is off, pause rendering when the tab is hidden, lazy-load the 3D bundle with a Skeleton placeholder of the car silhouette. If WebGL is unavailable, fall back to a crisp SVG side-view of a sedan in the same style.

LOADING AND MOTION
- App launch LoadingScreen: canvas background, the Tammat wordmark "تمت" fades in, a thin line draws itself across beneath it (700ms), then the Home content rises in with a 40ms stagger between cards. Show it only on cold start, max 1.2s, never block on network.
- Skeletons for every card while data loads; ErrorState inside the card when its request fails, with a Retry TextAction. Pull-to-refresh on phone.

VEHICLES
/settings/vehicles lists the driver's vehicles (cards with a small 3D or SVG thumbnail, make, model, year, plate, colour). "Add vehicle" Sheet with fields: make, model, year, colour (swatches), Saudi plate (three Arabic letters + up to four digits, with the Latin letters shown automatically using the official mapping), VIN optional. The selected vehicle drives Home.

ACCEPTANCE CHECKS
- The car is clearly a 3D sedan, rotates by drag on touch and mouse, and never appears as an empty canvas.
- Home has no truncated text in Arabic or English at 360px.
- Reload while offline: Home still shows cached data with a quiet "Offline — showing saved data" chip.
- Lighthouse mobile performance >= 85 with the 3D car on screen.
```

---

## Prompt 3 — Safety triage (before anything else)

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

The accident flow starts at /report with SAFETY TRIAGE. Safety comes before evidence: nobody photographs a car while someone is hurt. Triage works before sign-in and offline.

DOMAIN: src/domain/safetyTriage.ts (pure functions + unit tests)
Questions in order: injury ("Is anyone hurt, even slightly?"), fire ("Do you see smoke, fire or leaking fuel?"), inTraffic ("Are you or the cars in moving traffic?"), carsMovable ("Can both cars be driven?").
Answers: yes | no | unsure. "Unsure" counts as YES for injury and fire.
nextQuestion(answers): returns null as soon as injury or fire is risky (stop asking), else the first unanswered question.
outcome(answers):
- fire risky → actions [leaveVehicle, callEmergency], services [911, 998].
- injury risky → callEmergency (once), services add 911 then 997.
- either → emergency outcome, append stayAwayFromTraffic.
- otherwise → [hazardLights]; if inTraffic and carsMovable → add moveToShoulder, THEN stayAwayFromTraffic (clear the lane first, then get people out of harm's way); if inTraffic and not movable → add stayAwayFromTraffic and service 993.
Capture is always allowed after the driver confirms they are safe; it is never forced.

SCREENS
1. Question screen, one question per screen: close CircleButton at the start, step dots (current one elongated) in the centre; a large halo icon (two soft rings around a raised disc) in the question's tone (danger for injury/fire, warning for traffic, ink for movable); the question in title size and a one-line helper below; two large answer cards "Yes" and "No" side by side (icon in a sunken circle + word), and an "I'm not sure" TextAction below. Pinned at the bottom on every question: a danger-soft strip "In danger now?" with a red "Call 911" pill (tel:911).
2. Emergency outcome: red phone halo, "Call emergency services now", the sentence "The photos can wait. Your report is saved and you can finish it later.", a numbered action card (urgent steps have red number circles), chips for the other relevant services, a danger PrimaryButton "Call 911", and a TextAction "I'm safe now, continue documenting".
3. Safe outcome: green shield halo, "Before you take photos", "Do these first, then start documenting.", the numbered checklist, PrimaryButton "I'm safe, start documenting".
Transitions: each new question slides in from the reading direction; answering vibrates briefly (navigator.vibrate(10)) where supported.
The triage answers are stored on the draft case as Reported facts.

ACCEPTANCE CHECKS
- Unit tests cover: unsure counts as yes; fire+injury list 911 once but both 997 and 998; movable cars in traffic give [hazardLights, moveToShoulder, stayAwayFromTraffic]; stuck cars give service 993.
- The 911 strip is visible on every question without scrolling at 360x640.
- No button label is clipped in English or Arabic.
```

---

## Prompt 4 — Guided photo capture

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

Build /report/capture: a full-screen guided camera that walks the driver around the car.

CAPTURE PLAN (src/domain/captureSession.ts, pure + tests)
13 shots in order: front, front-right corner, right side, rear-right corner, rear, rear-left corner, left side, front-left corner, roof (optional), damage close-up, your number plate, other car's plate (optional), the whole scene.
Each shot is pending | captured(evidenceId, damage: boolean) | skipped(reason: unsafe | blocked | notApplicable). isComplete = every required shot captured or skipped. Retake reopens a slot; the older photo stays in the evidence log.

CAMERA
- getUserMedia with facingMode "environment", highest available resolution, torch toggle when the track supports it. Full-bleed video with object-fit cover.
- Live quality gate on a 64x64 greyscale sample every ~200ms (OffscreenCanvas): mean luma <45 = too dark, >225 = too bright; variance of a 4-neighbour Laplacian <60 = blurry. Show two chips at the top: "Sharp"/"Hold steady" and "Good light"/"Too dark, use flash"/"Too bright" (green when fine, amber with the fix when not). The shutter is only enabled when both are fine.
- Corner-bracket guide frame that turns green when the frame is acceptable; hint pill "Step back two paces so the whole corner fits".
- Top bar: close (glass circle), centre pill "5/13 · Rear" (Western digits always), flash toggle.
- Bottom bar: a mini top-down car (use Car3D view="topDown" at small size, or the SVG fallback) with dots per zone (green captured, red damage, white pulsing ring on the current position); the shutter (white ring + disc, dims when disabled); a "Skip" pill that opens a Sheet asking why (Standing there isn't safe / Something is blocking it / Doesn't apply). When isComplete, "Skip" becomes a white "Review →" pill.
- After each shot: a 150ms white flash, a thumbnail flies into the mini car's zone, haptic tick. A "Damage?" toggle appears for 3 seconds on the thumbnail to mark the shot as showing damage.
- Saving: compress to JPEG (quality .85, longest side 2560px), compute SHA-256 with crypto.subtle, store blob + EvidenceItem in IndexedDB BEFORE updating the UI. If storage fails, show ErrorState and keep the shutter disabled.
- Camera denied: dark screen with an icon and "The camera can't open. Your report is saved. Allow camera access in your browser settings, then come back." plus an "Upload photos instead" SecondaryButton that accepts image files and runs the same quality checks.
- Desktop: the camera view is a 16:9 card on the left, the shot list with thumbnails on the right.

COVERAGE SCREEN (/cases/:id/coverage, also reachable from capture via the mini car)
Large top-down 3D car with glossy status pins (34px, two halo rings, check / exclamation / camera glyph), chips to filter (All, Damage, Remaining), and a bottom card with count, StepBar and legend.

ACCEPTANCE CHECKS
- On a phone the camera fills the screen; on desktop it sits in a card; no letterboxing artefacts.
- The shutter cannot fire on a black or blurry frame.
- Reloading mid-capture restores every photo and the current position from IndexedDB.
- Tests cover the plan order, completeness with optional shots, skip reasons and retake.
```

---

## Prompt 5 — The other party, the scene and the statement

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

Build /report/details, reached after capture, as a short stepper (StepBar at the top, one topic per step, autosaves every field to IndexedDB as Reported facts):

1. WHEN AND WHERE: date and time prefilled from the first photo's capture time (editable); location from navigator.geolocation shown on a map card (use a static styled map tile from OpenStreetMap via Leaflet with a minimal monochrome style to match the identity) with the pin draggable; reverse-geocoded address text (mock if no network); road type chips (City street, Highway, Parking, Roundabout, Intersection).
2. THE OTHER VEHICLE: "Was another vehicle involved?" Yes/No cards. If yes: Saudi plate input (Arabic letters + digits with automatic Latin mapping, and an "Read plate from photo" action that uses the other-plate photo), make/model/colour pickers, number of vehicles involved (1–5), and a "Hit and run / the other driver left" toggle that hides the other-driver fields and adds a note for Najm.
3. THE OTHER DRIVER: name, mobile (Saudi format +966 5X XXX XXXX validation), national ID / Iqama number (10 digits, masked after entry), insurer (searchable list of Saudi insurers: Tawuniya, Bupa Arabia, Medgulf, Al Rajhi Takaful, Walaa, Malath, SAICO, Allianz Saudi Fransi, AXA Cooperative, Gulf Insurance Group, Arabian Shield, Salama, Buruj, Amana, Saudi Enaya, United Cooperative Assurance) and policy number. Option "Invite the other driver to Tammat" which creates a share link + QR so they confirm their own details on their phone (mock the link). Fields the other driver confirms become Verified-by-party; fields the reporting driver typed stay Reported.
4. WHAT HAPPENED: a simple top-down sketch builder: drag two car icons onto a road canvas, rotate them, draw an arrow for each direction of travel, tap the point of impact. Plus a statement: free text OR hold-to-record voice note (MediaRecorder, max 2 minutes, waveform while recording, playback, re-record). The voice note is evidence (hashed and saved like photos). Optional: "Draft a summary from my answers" uses the Gemini API to write a neutral 3-sentence description from the structured answers only; it is labelled Suggested, the driver must edit or accept it, and it must never assign liability.
5. PEOPLE: number of passengers in each car, any witnesses (name + mobile, optional), "Did the police or Najm attend?" with the Najm report number field if yes.

Rules: every step can be skipped with "I'll add this later" except step 1. Validation messages appear under the field, in plain words, only after the user leaves the field. Inputs use the right mobile keyboards (inputmode numeric / tel).

ACCEPTANCE CHECKS
- Closing the browser mid-step and reopening returns to the same step with every value intact.
- The sketch builder works with touch (drag, two-finger rotate) and mouse.
- No field shows a red error before the user has touched it.
```

---

## Prompt 6 — Review and submit

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

Build /report/review — everything the assessor will see, in one place, before anything leaves the device — and /report/submitted.

DOMAIN: src/domain/submission.ts (pure + tests)
blockers(session, details, confirmed) returns, in order: shotsPending(list of required shots not captured or skipped), noPhotos, missingRequiredDetails(list), notConfirmed. submit(...) refuses while blocked, refuses if any captured shot points at evidence not in IndexedDB (missingEvidence), builds the manifest (root hash), moves the case draft → submitted through caseMachine, and returns a reference "TM-" + first 8 hex characters of the root hash, uppercase.

REVIEW SCREEN
Header: back CircleButton, "Review your report", "Nothing is sent until you tap Submit".
Sections (cards):
1. Summary: top-down car with pins, big "9" with "/13 photos", StepBar, skipped count.
2. If anything is pending: a warning-soft card "7 required photos not taken yet" with a "Continue taking photos" link that jumps straight to the first missing shot.
3. Photos: a 3-column grid (5 on desktop) of square thumbnails with the shot name pill, a red dot for damage, and a retake button; tapping a photo opens a full-screen viewer with pinch-zoom and swipe.
4. Skipped photos with their reasons ("The assessor sees the reason next to each one.").
5. Details summary from prompt 5 with an Edit link per section; each fact shows its truth-level Tag.
6. Evidence fingerprint: lock icon in a success-soft circle, the root hash shown as four monospaced groups of 4 characters, "Changing any photo after submitting changes this fingerprint."
7. Optional Suggested damage notes: if the driver taps "Get an estimate of visible damage", send the damage photos to the Gemini API and show a list of likely damaged parts with a severity chip, clearly labelled Suggested with the note "A licensed assessor confirms the damage. This is not a decision." Never show a price.
8. Confirmation checkbox card: "I confirm these photos show this accident as it is now." with "Your photos are recorded as reported until a licensed assessor reviews them."
Bottom: PrimaryButton "Submit report" with a paper-plane icon, disabled (35% opacity) until there are no blockers.

SUBMITTING
Upload progress screen: the photos stack and fly into an envelope-like card, a progress ring with "Sending 6 of 13 photos", and "You can lock your phone; we'll keep going." Upload resumes automatically after a network drop (retry with backoff); if it ultimately fails the report stays saved locally with a "Send again" action — never lose the draft.

SUBMITTED SCREEN
Green check halo, "Report sent", "You'll get a notification at each step. Nothing needed from you now.", a reference card with "TM-53BD0F31" in large monospace (tap to copy, toast "Copied"), "Quote it when you contact Najm or your insurer.", a vertical next-steps list (Report sent ✓ Now · Assessor assigned · Damage review · Insurance decision), and PrimaryButton "Done" that lands on Cases with the new case highlighted.

ACCEPTANCE CHECKS
- Submit stays disabled until every blocker is cleared; each blocker tells the user how to fix it.
- Turning off the network during upload and back on finishes the upload without user action.
- The same evidence always yields the same reference; adding a photo changes it (unit test).
```

---

## Prompt 7 — Case tracking, requests and repair approval

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

Build Cases (/cases) and the case detail (/cases/:id).

CASES LIST
Active cases first (card: reference, vehicle, date, state Tag, StepBar of progress through the lifecycle, the next thing that will happen), then past cases (compact rows). Filter chips: All, Active, Needs you, Closed. Empty state when none.

CASE DETAIL
Top: reference, state Tag, vehicle with a small 3D thumbnail, and a "Needs you" banner when the case waits on the driver.
Tabs inside the case (segmented control): Timeline, Evidence, Documents, Messages.
- Timeline: vertical list of events from the event log (done = green check, current = ink dot, pending = outlined), each with time, actor role and a truth-level Tag; events come from caseMachine replay so they can never disagree with the state.
- Information requests: when the assessor sends requestInfo (simulate it 20 seconds after submission in the mock API), show a card "The assessor needs 2 more photos: left wheel close-up, VIN plate" with a PrimaryButton that opens the camera directly on those shots; answering sends provideInfo.
- Assessment result (state reviewed/decided): damaged parts list with Reviewed tags, repair vs. total loss, approved amount if decided (Official), the insurer's decision letter as a PDF document card, and Najm's liability decision shown as Official with its document — never computed by the app.
- Workshop choice (decided): list of approved workshops (name, rating, distance, estimated days, "Agency" or "Independent" tag) on a map card; choosing one starts repair.
- Repair progress (inRepair): stage tracker (Received, Inspection, Parts ordered, Repair, Paint, Quality check, Ready) with photos the workshop posts.
- Repair approval (awaitingApproval): before/after photo comparison slider, "Approve and collect" PrimaryButton or "Something isn't right" which asks for photos and a note (rejectRepair).
- Evidence: the photo grid and the manifest fingerprint with a "Verify integrity" action that recomputes every SHA-256 locally and shows ✓ per file.
- Messages: a calm chat with the assigned assessor (mock replies), attachments allowed, read receipts, no typing-indicator noise.

NOTIFICATIONS
/notifications list plus in-app toasts for each case event. Ask for push permission only after the first submission, with an explanation sheet first.

ACCEPTANCE CHECKS
- Simulated assessor request appears, can be answered from the camera, and the timeline updates.
- Every state of the lifecycle has a designed screen (use Settings › Developer › "Jump case to state" to check each).
- The timeline and the state Tag always agree after a reload.
```

---

## Prompt 8 — Account, settings, offline and the polish pass

```
Continue the same Tammat Driver app. Follow docs/RULES.md exactly. No phone frames; real responsive app; Arabic RTL first; tokens only.

ACCOUNT AND ONBOARDING
- Sign-in with Saudi mobile number + 6-digit one-time code (mock: any code 123456 works), with a note that the National ID is verified through Nafath/Absher later (mock the verification; show Verified tags once done). The safety triage and capture must still work BEFORE sign-in; sign-in is asked for at submit time and the draft is attached to the account afterwards.
- First-run onboarding of three calm cards (what Tammat does, that evidence stays on the phone until you submit, that Najm decides liability), skippable, never shown again.

SETTINGS
Profile, vehicles, insurance policies (add by scanning or typing the policy number; show validity), language (Arabic/English), appearance (system/light/dark), notifications, privacy (what is stored where; data stays in Saudi Arabia; export my data as a zip; delete my account with a typed confirmation), help (call Najm, FAQ, contact support), about (version, licences), Developer (failure toggle, jump case to state, reset demo data).

OFFLINE AND RELIABILITY
Service worker that caches the app shell and fonts so the app opens with no network; an "Offline" chip in the top bar; queued actions (submissions, answers to requests, messages) sync when back online with a quiet toast. Make the app installable (web manifest with Tammat name, theme colour #EEF0F3, maskable icon generated from the wordmark).

POLISH PASS — go through every screen and fix:
1. Spacing: only the 4/8/12/16/20/24/32/40/56 scale; card padding 16 on phone, 20 on tablet, 24 on desktop; screen side margins 20/24/32.
2. Typography: only the six text styles; no text below 11px; line lengths <= 70 characters on desktop.
3. Consistency: every list row, card header, empty state, error state and loading state uses the shared components; no screen has two primary buttons.
4. Motion: one easing curve (cubic-bezier(.2,.8,.2,1)), durations 120 (press), 220 (transition), 320 (sheet); skeleton shimmer 1.4s; nothing animates on scroll except the TopBar shadow.
5. Responsiveness: check 320, 360, 375, 390, 414, 768, 1024, 1280, 1440, 1920 widths in both languages and both themes; fix any clipping, overflow, wrapping of numbers, or misaligned icons.
6. Copy: plain, calm, specific; tells the driver what happens next; none of the banned words; Western digits everywhere.
7. Accessibility: tab order, focus rings, aria-labels on every icon button, live regions for toasts and upload progress, 44px targets, AA contrast in both themes.

ACCEPTANCE CHECKS
- With the network off, the installed app opens, triage and capture work, and the report sends itself when the network returns.
- Lighthouse: Performance >= 85 (mobile), Accessibility >= 95, Best Practices >= 95, PWA installable.
- A written checklist at docs/QA.md lists every screen with its states checked at the widths above.
```

---

## What comes back to me

When AI Studio is done, download the full source (including `docs/RULES.md` and `docs/QA.md`) and send it over. I will:
- move it into `apps/web-driver` in the Tammat repo, behind the same CI gates as the iPhone app;
- replace the mock API with the real contracts;
- swap the procedural car for a licensed 3D model;
- deploy it.
