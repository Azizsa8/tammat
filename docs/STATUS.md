# Status board

Legend: 🟢 done · 🟡 in progress / partial · 🔴 blocked · ⚪ not started. Rules in AGENTS.md §3.

| Area | Signal | Proof / blocker |
|---|---|---|
| Agent operating manual (AGENTS.md) | 🟢 | This repo |
| Stack decision (ADR-0001) | 🟢 | docs/decisions/ADR-0001-stack.md |
| iOS: TammatCore domain (case state machine, truth levels, manifest) | 🟢 | 11 tests in 2 suites passed on macOS CI: https://github.com/Azizsa8/tammat/actions/runs/50300933561 |
| iOS: design system + 4 screens (Home, Case, Damage coverage, Settings) | 🟡 | Coverage + Case reviewed from CI snapshots (run 50366485237). Home fix (title clash, hero size) pushed but not yet re-rendered: macOS CI job did not get a runner |
| CI macOS runner | 🔴 | Run 50367057168 cancelled twice with no steps run; likely the monthly macOS Actions allowance on a private repo. Owner to check GitHub billing |
| iOS: xtool local build on this PC | 🔴 | Needs WSL Swift 6.4 toolchain, Xcode.xip download (Apple ID), `xtool setup` — owner action |
| Design tokens | 🟢 | packages/design-tokens/tokens.json from owner reference; generator checked in CI |
| Android app | ⚪ | Needs Android SDK on the build machine (not installed) |
| Professional portals | ⚪ | ADR-0002 pending |
| API + contracts | ⚪ | — |
| App Store / Play release pipeline | ⚪ | Needs Apple Developer + Play Console accounts |
