# Tammat — Agent Fleet Operating Manual

Every engineer on this repo, human or agent, reads this file first. It defines how work is
described, how it is handed off, and how anyone can tell at a glance whether something is done.

## 1. The product in one paragraph

Tammat (تمت) is an accident-to-handover platform for Saudi Arabia: one case per crash, evidence
that holds up in a dispute, and a driver who always knows the next step. It never decides fault;
Najm and insurers do. Full spec: `docs/PRD.md` (source: the "Tammat — PRD" doc).

## 2. Apps and who uses them

| App | Folder | Users | Platform |
|---|---|---|---|
| Driver app | `apps/ios`, `apps/android` | Drivers (both parties) | Native iPhone (SwiftUI, built with xtool) and native Android (Kotlin, Jetpack Compose) |
| Professional portals | `apps/portal` | Assessors, insurer adjusters, workshops, tow operators, Tammat ops | Web, desktop-first; tow is mobile-web |
| Shared contracts | `packages/contracts` | All apps | OpenAPI + JSON schemas |
| Design tokens | `packages/design-tokens` | All apps | One JSON source, generated into Swift, Kotlin and CSS |

No app talks to a third party directly. Every app talks only to the Tammat API.

## 3. Status signals

Every task, module and screen carries exactly one signal. Read it like a traffic light.

| Signal | Meaning | What you do |
|---|---|---|
| 🟢 GREEN — Done | Meets every item in its Definition of Done, and the proof is linked | Build on it. Do not reopen without a new task. |
| 🟡 AMBER — In progress / partial | Work exists but at least one DoD item is unmet. The unmet items are listed. | Do not build on it unless the listed gaps don't affect you. |
| 🔴 RED — Blocked or broken | Fails a check, or waits on something outside the agent's control. The blocker is named. | Stop. Fix the blocker or escalate it. Never work around it silently. |
| ⚪ WHITE — Not started | Nothing exists yet | Pick it up only if it is assigned to you. |

The live board is `docs/STATUS.md`. An agent that changes a signal updates the board in the same commit.

Signals are earned by evidence, never by assertion:
- "Builds" means CI or a local build log shows success, linked or pasted.
- "Tested" means named tests ran and passed; give the command and its result.
- "Looks right" means a screenshot, light and dark, Arabic and English.
If you cannot produce the evidence, the signal is AMBER at best, and you say which proof is missing.

## 4. Task format

Each task is a file in `docs/tasks/` or a GitHub issue using the Task template:

```
ID:          T-0001
Title:       Case state machine in TammatCore
Owner:       ios-core agent
Signal:      ⚪
Depends on:  —
Goal:        One sentence on the outcome a user or another agent gets.
Deliverables:
  - exact files / screens / endpoints produced
Definition of Done:
  - [ ] testable check 1
  - [ ] testable check 2
Proof:       links to CI run, test output, screenshots
Out of scope: what this task must NOT touch
```

Rules:
- One owner per task. One task per branch: `t-0001-short-name`.
- A task that grows past about one day of work is split before work starts.
- "Out of scope" is binding. Touching files outside it needs a new task.

## 5. Definition of Done (applies to every task, on top of its own checks)

1. Builds on CI with zero warnings treated as acceptable debt (each remaining warning is listed).
2. New logic has tests; all tests pass.
3. UI: Arabic (right-to-left) and English, light and dark, Dynamic Type at the largest size, VoiceOver/TalkBack labels on every control.
4. No banned copy (section 7) and no hard-coded colours, sizes or strings outside tokens and localisation files.
5. Every error state says what happened, whether data is safe, and what to do next.
6. `docs/STATUS.md` updated; proof linked.
7. A reviewer agent other than the author has signed off in the PR.

## 6. Handoff note (end of every work session)

```
Task:      T-0001
Signal:    🟡
Done:      what now works, with proof
Not done:  exact remaining DoD items
Next step: the single next action
Risks:     anything the next agent must know
```

## 7. Product rules every agent enforces

- Truth levels on every fact: Reported, Verified, Suggested (AI), Reviewed, Official. AI output is only ever "Suggested".
- Never imply fault. Banned in any UI string: at fault, your fault, guilty, admit, blame.
- Banned filler: oops, awesome, amazing, seamless, effortless, smart, magic, just, simply, easy, AI-powered.
- Gradients only to render material and depth (car paint, glass, raised controls), only from tokens; never as decorative backgrounds. No neon glow, no sparkle/robot icons for AI, no confetti, no fake progress bars.
- One primary action per screen. Spinners over 400 ms have a label.
- Evidence is never lost: everything captured is saved on the phone first, uploaded later, hashed (SHA-256) and locked at submit.
- Personal data stays in Saudi Arabia (PDPL).

## 8. Who may decide what

- Product scope and copy: the PRD. If the PRD is silent, raise a question in the PR; do not invent policy.
- Visual design: `packages/design-tokens` and `docs/design/`. Agents never introduce a new colour, font or radius.
- Architecture changes: a new ADR in `docs/decisions/` approved before code.
