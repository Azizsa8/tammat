# Status board

Legend: 🟢 done · 🟡 in progress / partial · 🔴 blocked · ⚪ not started. Rules in AGENTS.md §3.

| Area | Signal | Proof / blocker |
|---|---|---|
| Agent operating manual (AGENTS.md) | 🟢 | This repo |
| Stack decision (ADR-0001) | 🟢 | docs/decisions/ADR-0001-stack.md |
| iOS: TammatCore domain (case state machine, truth levels, manifest) | 🟢 | 11 tests in 2 suites passed on macOS CI: https://github.com/Azizsa8/tammat/actions/runs/50300933561 |
| iOS: app shell (SwiftUI) | 🟡 | Builds for iPhone on CI (BUILD SUCCEEDED, https://github.com/Azizsa8/tammat/actions/runs/50300933561); no visual design until UI references arrive |
| iOS: xtool local build on this PC | 🔴 | Needs WSL Swift 6.4 toolchain, Xcode.xip download (Apple ID), `xtool setup` — owner action |
| Design tokens | 🔴 | Blocked on UI inspiration images from product owner |
| Android app | ⚪ | Needs Android SDK on the build machine (not installed) |
| Professional portals | ⚪ | ADR-0002 pending |
| API + contracts | ⚪ | — |
| App Store / Play release pipeline | ⚪ | Needs Apple Developer + Play Console accounts |
