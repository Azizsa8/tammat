# Tammat (تمت) — Non-Negotiable Rules & Visual Identity

## Non-Negotiable Rules
1. Build the actual app. NEVER render a phone frame, device mockup, bezel, notch, "preview" wrapper, marketing landing page, or screenshots of an app. The root route IS the app.
2. Responsive by layout, not by scaling:
   - Compact (< 600dp / phone): bottom tab bar, full screen edge to edge.
   - Medium (600dp–839dp / tablet): left navigation rail.
   - Expanded (>= 840dp / desktop): left navigation rail and two-column content area (max content width 1200dp, centred).
   - No horizontal scrolling at any width. Respect safe areas and edge-to-edge WindowInsets.
3. Arabic first. Default language Arabic with RTL (`LayoutDirection.Rtl`); English available with LTR (`LayoutDirection.Ltr`). Every user-facing string lives in the translation files (`ArStrings.kt` and `EnStrings.kt`) — no hard-coded text in components. Use Western digits (`0-9`) in both languages. Use logical start/end layout padding and alignment so RTL works without special cases. Car diagrams never mirror: physical left/right of a car stays physical.
4. Only design tokens. Every colour, radius, spacing, shadow and font size comes from `ui/theme/Color.kt`, `ui/theme/Theme.kt`, and `ui/theme/Type.kt`. No raw hex color literals (`Color(0x...)`) in Composables or feature screens.
5. Prohibited words anywhere in the UI: `at fault`, `your fault`, `guilty`, `admit`, `blame`, `oops`, `awesome`, `amazing`, `seamless`, `effortless`, `smart`, `magic`, `just`, `simply`, `easy`, `AI-powered`. Liability is decided by Najm, never by this app; say "Najm will issue the liability decision" / "ستصدر نجم قرار تحديد المسؤولية".
6. One primary action per screen (the black pill button). Everything else is secondary.
7. Evidence is never lost: anything the driver captures is saved locally (Room Database) before any network call, with its SHA-256 computed via `java.security.MessageDigest`.
8. Truth levels on every fact shown to users:
   - Reported (said by a person)
   - Suggested (produced by a model — never shown as fact)
   - Verified (checked against a registry)
   - Reviewed (confirmed by a licensed assessor)
   - Official (issued by Najm or the insurer)
   Show a small label next to facts.
9. Accessibility: WCAG 2.2 AA contrast, visible focus indicators, every icon button has a meaningful `contentDescription`, minimum touch target `48.dp x 48.dp`, respects system reduced motion and dark/light color scheme.

## Visual Identity
Calm, premium automotive minimalism:
- Soft off-white canvas (`#EEF0F3` light / `#0D0E10` dark).
- White rounded cards (`#FFFFFF` light / `#17191C` dark) with `26.dp` radius, hairline border (`#E2E4E8` / `#26292E`), and a soft two-layer shadow.
- Black pill primary button (`56.dp` height) lit subtly from the top (`actionHi -> actionLo` vertical gradient + `1.dp` top highlight).
- Round "raised" icon buttons (`raisedHi -> raisedLo` disc inside a sunken ring, `44.dp` visual inside `48.dp` min touch target, or `56.dp` large).
- Pill chips where the selected chip looks pressed in (`surfaceSunken` fill + inner-style hairline border).
- Green / red / grey status pins (`34.dp`).
- 4-icon tab bar (`72.dp` height) with a filled icon and a small dot under the active tab.
- Lots of whitespace, no clutter, no stock illustrations, no emoji.
- Gradients are allowed ONLY for material and depth (raised controls, car paint, glass): never as decorative page backgrounds.

## Motion
- Press feedback: scale `0.97f` with a spring, ~120ms feel.
- Page transitions: 220ms fade + `8.dp` slide in reading direction.
- Disable non-essential motion when system animator duration scale is reduced/off.
