# Status board

Legend: 🟢 done · 🟡 in progress / partial · 🔴 blocked · ⚪ not started. Rules in AGENTS.md §3.

| Area | Signal | Proof / blocker |
|---|---|---|
| Agent operating manual (AGENTS.md) | 🟢 | This repo |
| Stack decision (ADR-0001) | 🟢 | docs/decisions/ADR-0001-stack.md |
| iOS: TammatCore domain (case state machine, truth levels, manifest) | 🟢 | 11 tests in 2 suites passed on macOS CI: https://github.com/Azizsa8/tammat/actions/runs/50300933561 |
| iOS: design system + 4 screens (Home, Case, Damage coverage, Settings) | 🟡 | All 12 snapshots (ar light, ar dark, en light) reviewed: https://github.com/Azizsa8/tammat/actions/runs/50379890461 — docs/design/snapshots/. Not yet run on a physical iPhone |
| iOS: detailed car render (top + side) with 3D drag tilt | 🟡 | Renders verified in snapshots; tilt gesture needs on-device check |
| iOS F1: safety triage (4 questions, emergency + safe outcomes, 911 always one tap away) | 🟡 | 8 rule tests pass; 9 snapshots reviewed: https://github.com/Azizsa8/tammat/actions/runs/50416343614 — tel: dialling needs on-device check |
| iOS F4: guided photo capture (live camera, sharpness/light gate, local save + SHA-256) | 🟡 | 8 session/quality tests pass; 6 snapshots reviewed (simulated viewfinder): https://github.com/Azizsa8/tammat/actions/runs/50416343614 — live camera needs on-device check |
| CI macOS runner | 🟢 | Repo made public 2026-12-18; runs complete again: https://github.com/Azizsa8/tammat/actions/runs/50379890461 |
| iOS: xtool local build on this PC | 🔴 | Needs WSL Swift 6.4 toolchain, Xcode.xip download (Apple ID), `xtool setup` — owner action |
| Design tokens | 🟢 | packages/design-tokens/tokens.json from owner reference; generator checked in CI |
| Android app | ⚪ | Needs Android SDK on the build machine (not installed) |
| Professional portals | 🟡 | ADR-0002 proposed 2026-12-23 (separate apps connected through Tammat Core); stage 1 of 5 built. Portals still run inside apps/evaluator until stages 2–4 move each one out |
| Repair flow: workshop portal, parts supplier portal, insurer approval (apps/evaluator /workshop/, /supplier/, insurer "Repair & workshop" tab) | 🟡 | 55-check API flow test and a browser walkthrough (Arabic, English, phone width) passed on a local server 2026-12-23. Not yet used by a real workshop or supplier; dark mode not built (no portal has one) |
| API + contracts | 🟡 | packages/contracts/openapi.yaml + events.schema.json; apps/core implements them. `cd apps/core && npm test`: 20 tests passed locally 2026-12-23 (full claim from Najm report to payment over HTTP, per-party visibility, signed webhooks, price ceiling, legal clocks, audit chain, contract match). Not deployed; no app calls it yet (stage 2). Webhooks are resolved and checked at send time, pinned to the checked address, and never follow redirects |
| Driver web demo: no admin portal | 🟢 | Settings and menu links to admin.html removed; admin.html, admin.js, manifest-admin removed; offline cache bumped to tammat-v11 |
| App Store / Play release pipeline | ⚪ | Needs Apple Developer + Play Console accounts |
