# /match: overrides and composition

Inherits `../MASTER.md`. The page is a **single column with full-screen stage switches** and no split layout.

| Stage | URL | Surface | Content |
|---|---|---|---|
| Describe | `/match` | crema | Fraunces question, large writing surface, one primary CTA, location line, "Refine it yourself" disclosure (settings-sheet rows) |
| Brewing | `/match?view=results` | night | echoes the typed quote while the AI reads it, then plays back the understood preferences line by line; steam status (`role=status`) |
| Results | `/match?view=results` | crema | headline "N cafés fit how you feel *right now*", understood summary, featured best match (visual reveal → name → score count-up → reasons), ranked editorial rows |

- **Transitions:** `AnimatePresence mode="wait"` with fade + 12px + blur(8px). Enter takes 550ms and exit 300ms.
- **Brewing time:** at least 2.6s, so the playback can be read. Under reduced motion it's skipped and results show as soon as they arrive.
- **History:** `?view=results` is pushed with `window.history.pushState` (router-integrated). Back and "Adjust" return to Describe with the text and choices kept. Reloading on `?view=results` starts cleanly at Describe.
- **Focus:** moves to `#stage-heading` on each stage change.
- **Icons:** icons come from Lucide, with no emoji. Chips are 40px high, and the selected state is espresso with a caramel icon.
- **Demo badge:** the floating badge is rendered outside the header, because `backdrop-filter` traps fixed children.
- **Named places:** Gemini returns `place` + `placeKind` (AREA/CAFE).
  - **Areas:** Google finds the area itself first (fixing the spelling, e.g. "moghbazar" → Maghbazar), then searches for cafés **inside** it, ranked by popularity. The radius follows the area's size (0.8–2 km); a district bigger than that (Old Dhaka, Uttara) keeps to a 1.5 km core. If fewer than 5 cafés turn up, the nearest ones around it are added after the area's own.
  - **Cafés:** a name search, with the named café pinned first even when closed (it gets a "Closed right now" caveat); chain branches come nearest first.
  - **Distance:** always measured from the user, but it never filters or scores. Walk time is hidden past 45 minutes.
  - **AI resilience:** models are hedged (the next one starts after 2.5 s or on failure) with a 12 s deadline. After that, or if Gemini misses the place, `KnownAreas` reads the area (English, Banglish, Bangla, Bangla digits) and a taka amount deterministically, so a named area is never silently lost.
- **Ten results:** the top match, then "Also a good fit · 9 more" in a 3-column grid (2 on tablets, 1 on phones).
  - **Candidates:** up to ~40 per search. Two Google searches (most popular + nearest) run in parallel and are merged; name searches read two pages.
  - **Closed and non-cafés:** places Google marks temporarily or permanently closed, and internet/computer "cafés", are never candidates.
  - **Ratings:** Bayesian (prior 4.1 ★, weight 25 ratings), so 5.0 ★ from 3 people ≈ 4.2 and never beats 4.6 ★ from 4,000. An unrated place counts as the prior, with a "No ratings yet" caveat, never 100%.
  - **Café fit:** a coffee shop, café or tea house scores above a bakery or bistro, which scores above a restaurant ("Mainly a restaurant, not a café").
  - **Variety:** at most 2 branches per chain unless the user named that chain. If that leaves fewer than 10, skipped branches refill the list.
