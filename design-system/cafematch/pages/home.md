# Home page: overrides and composition

This page inherits everything from `../MASTER.md`. The rules below are specific to the homepage.

## Purpose
Show what CafeMatch does within one screen, and get the visitor into `/match` with as little friction as possible.

## Composition (journey, not template)
1. **Hero** (night surface, 7/5 grid)
   - Left: eyebrow, then a 3-line Fraunces headline with "*Your café,*" in caramel italic, the supporting line, one primary CTA and one quiet link.
   - Right: the **match ticket**, which shows the actual product in action: request → understood chips → explained match, counting to 92%. It is labelled "example" and never names a real café.
   - Atmosphere: lamp glow, "YOU" location rings, steam and film grain. All of it is decorative and `aria-hidden`.
2. **How it works: "From a feeling to a table."** A sticky heading (4 columns) plus 3 chapters (7 columns). Each chapter shows a real artefact (chips, filter ledger, reasons) rather than an icon.
3. **Honest by design.** The receipt motif: what goes into a match, and "Made-up details: 0".
4. **Mood CTA** (night surface). Large Fraunces mood words that deep-link into `/match` with presets (`?mood=&purpose=&vibe=&distance=`).

## Motion timeline (hero)
| t (s) | Element |
|---|---|
| 0.0 | eyebrow fades in |
| 0.1–1.0 | headline words: fade + 12px rise + de-blur, 60ms stagger, 3 lines offset 0 / 0.35 / 0.55 |
| 0.5 | request bubble |
| 0.9 | understood chips (60ms stagger) |
| 0.9 / 1.05 | supporting copy / CTAs |
| 1.2 | ticket lands (-1° tilt, no bounce) |
| 1.5 | score counts 0 → 92 (NumberFlow) |
| 1.7 | reasons appear one by one (120ms) |

With reduced motion, everything renders in its final state and the ambient CSS animations are off.

## Components used
- `components/ui/text-effect.tsx`: Text Effect by ibelick (listed on 21st.dev; installed from its open-source Motion Primitives registry because the 21st.dev registry requires an account).
- `@number-flow/react`: the counting primitive behind Skiper UI's skiper37, used directly instead of importing the demo page.
