# CafeMatch Design System (Master)

The source of truth for every page. A page-specific file in `pages/` overrides this one where they differ.

**Identity:** warm · sophisticated · cozy · premium · modern · slightly cinematic · human · location-aware.
**Never:** generic SaaS layouts, purple/blue AI gradients, heavy glassmorphism, rounded-everything cards, dashboard aesthetics, repeated 3-column card grids, meaningless motion.

Derived from `/ui-ux-pro-max` recommendations for "premium café discovery", with these curated changes:
- **Style:** rejected "Liquid Glass", because it conflicts with the no-glassmorphism rule.
- **Colors:** kept espresso + gold accent, but swapped the cool slate muted tones for warm stone.
- **Typography:** replaced Bodoni (too fashion) with Fraunces (warm, soft serif).
- **Pattern:** kept "Scroll-Triggered Storytelling", readable without motion.

---

## 1. Color

Semantic tokens live in `frontend/src/app/globals.css`. Components use tokens, never raw hex.

| Token | Light | Use |
|---|---|---|
| `--background` | crema `#F7F1E8` | page |
| `--card` | steamed milk `#FFFBF5` | raised surfaces |
| `--foreground` | espresso `#21160F` | text (≈15:1 on crema) |
| `--muted-foreground` | roasted stone `#6B5B4E` | secondary text (≈5.8:1) |
| `--primary` | espresso `#2A1B12` | primary buttons, strong UI |
| `--primary-foreground` | crema | text on primary |
| `--caramel` (`text-caramel`) | `#C98A3A` | highlights, match rings, focus ring, italic accent words on night. **Not** for small text on light |
| `--accent` | `#F1E4D0` | subtle hover/selected backgrounds (shadcn role) |
| `--caramel-ink` | `#8A5A1C` | caramel-coloured text on light (≈5.6:1) |
| `--border` | `#E6DCCD` | hairlines |
| `--destructive` | `#B42318` | errors, always with an icon or text |

**Cinematic surfaces** (hero, feature bands) use their own tokens:
- `--night` `#150E0A` (espresso night), `--night-2` `#21160F`
- `--night-foreground` `#F3E9DA`, `--night-muted` `#BFAE98` (≈8:1 on night)
- Warmth comes from a single, low-opacity caramel radial "lamp" glow. No colourful gradients.

**Status:** open = emerald 700 plus the word "Open"; closed = neutral plus the word "Closed". Colour is never used alone.

## 2. Typography

| Role | Font | Size (mobile → desktop) | Weight / leading |
|---|---|---|---|
| Display (hero) | **Fraunces** (opsz, SOFT) | 44 → 76px `clamp()` | 400, 1.02, -0.02em |
| Section heading | Fraunces | 32 → 48px | 400, 1.1 |
| Title (cards, items) | Fraunces | 20–24px | 500 |
| Body | **Geist** | 16–18px | 400, 1.6 |
| Label / eyebrow | Geist | 12–13px, uppercase, +0.14em tracking | 500 |
| Data (prices, %, distance) | Geist, `tabular-nums` | inherit | 500 |

- Use italic Fraunces for a single emotional word per heading at most, e.g. "*your* café".
- Noto Sans Bengali is the fallback for ৳ and Bangla text.
- Line length: 60–70 characters for body text, and never full-width paragraphs.

## 3. Spacing and grid

- Spacing uses a 4px base: 4 · 8 · 12 · 16 · 24 · 32 · 48 · 64 · 96 · 128.
- Section padding: 64px on mobile, 96px on tablet, 128px on desktop. The hero sits tighter to the header.
- Container is `max-w-6xl` (1152px). Gutters are 16px on mobile, 24px on tablet and 32px on desktop.
- Grid: 12 columns on desktop, used **asymmetrically** (7/5, 5/7, 4/8), never 4/4/4.
- Breakpoints: 375 · 640 (`sm`) · 768 (`md`) · 1024 (`lg`) · 1440.

## 4. Surfaces, cards and elevation

**Elevation scale.** The tokens live in `globals.css` `@theme` as Tailwind `shadow-*`, and every shadow uses warm espresso tint, never grey.

| Token | Use |
|---|---|
| `shadow-rest` | resting cards, photo tiles, small floating chips |
| `shadow-lift` | hover and focus-within on interactive cards (paired with `-translate-y-1`, 300ms `ease-brew`) |
| `shadow-float` | **one** hero surface per view: the best-match card and the official logo tile |

**No pop-up surfaces.** Key facts live *inside* the page structure (for example the details hero's at-a-glance band), never in a separate card that pops over content. Persistent actions dock into existing sticky bars (the section nav), never into new floating overlays.


- Radius: `rounded-lg` (≈10px) for cards, `rounded-md` for controls. No bubbly 24px cards.
- Elevation: 1px warm hairline border by default. At most **one** elevated element per view (the hero "match ticket"), with a soft, warm-tinted shadow.
- **Ticket motif:** recommendation previews and "honest data" ledgers borrow from café receipts, with dashed dividers, tabular numbers and a perforated edge. Use it sparingly, as a signature.
- Photos, when real data exists, sit in a 4:3 or 16:10 frame with the photo credit overlaid.

## 5. Buttons and links

| Variant | Look | Use |
|---|---|---|
| Primary | espresso fill, crema text; on night surfaces caramel fill, espresso text | one per view |
| Secondary | 1px border, transparent | alternatives |
| Quiet link | text with a caramel underline that thickens on hover | tertiary |

- Height is at least 44px for primary CTAs (`h-11`) and at least 36px for inline actions. Radius is `rounded-md`, and pills are reserved for filter chips.
- States:
  - Hover: colour shift, 150ms.
  - Pressed: `translate-y-px`.
  - Focus: 3px caramel ring at 50%, always visible.
  - Disabled: 50% opacity and not clickable.

## 6. Navigation

- The top bar is sticky, crema at 85% with a slight blur (the only blur in the system), and has a hairline bottom border.
- The wordmark is set in Fraunces. Links sit on the right, the active link is shown in weight and colour, plus the account button.
- In demo mode, a floating "Demo data" badge (fixed, bottom-left) is always visible. It is fixed rather than in the page flow, so it never shifts the layout.
- On mobile the bar keeps the same items, with the wordmark icon only below `sm`.

## 7. Motion

- Easing: `cubic-bezier(0.22, 1, 0.36, 1)` (a soft ease-out). No spring overshoot and no bounce.
- Durations:
  - 150–200ms for micro interactions
  - 500–700ms for entrances
  - 60ms stagger per word or item
  - exits run at 60–70% of the entrance duration
- Allowed motion:
  - staggered headline reveal (fade + 12px rise + slight blur)
  - the match-ticket assembling
  - slow ambient steam and lamp glow (CSS, transform/opacity only)
  - viewport reveals for story chapters (once)
- Forbidden: looping attention-grabbers, parallax on text, bouncing CTAs, scroll-jacking.
- `prefers-reduced-motion`: `MotionConfig reducedMotion="user"` globally, ambient CSS animations are disabled, and content renders in its final state.

## 8. Responsive behaviour

- The hero is two columns (7/5) on `lg`. Below that it stacks: text first, then the ticket at full width.
- Story chapters: on `lg` a sticky heading on the left with chapters scrolling on the right. On mobile they form a single column with the heading on top.
- Test at 375, 768, 1024 and 1440 widths, with no horizontal scroll.

## 9. Voice

- Speak to one person, warmly and plainly: "Tell us how you feel."
- Never claim what the data doesn't show. Say "Wi-Fi not confirmed", never "Great Wi-Fi!".
- Mood language avoids diagnosis. Say "You said you're tired", never "You need rest".

## 10. Trust patterns (the core UX principle)

The user must always see why a café was recommended, and what is confirmed versus unknown.

- **Evidence wording:** facilities read as **Confirmed** (high or medium confidence), **Likely** (one weak signal), **Not available**, or **Unknown**. Never show unknown as "no".
- **Every claim has a source line,** for example "Google Maps listing", "2 of 3 recent reviews" or "1 for, 1 against in 3 recent reviews".
- **Trust meter** on the details page: a segmented bar of confirmed (emerald), likely (caramel) and unknown (muted), with counts in text. Colour is never the only signal.
- **Recommendations show:** the match %, a confidence badge ("High confidence · 10 relevant signals"), the top 3 reasons, one caveat, and the main drawback. The featured match also shows its factor breakdown and "Why isn't X first?".
- **Menus** are shown as "Menu unavailable" unless verified. Prices are never guessed.
