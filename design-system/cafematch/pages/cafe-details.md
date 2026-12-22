# /cafes/[id]: café details

This page inherits `../MASTER.md`. The layout is ordered by what people need first, and nothing pops over the content.

1. **Hero** (night surface, gentle parallax, off under reduced motion). It shows the Back pill, the **official logo** tile (only when the crawler found one on the café's own site), "Café · area", the name in Fraunces, and the address.
2. **At a glance**, built into the bottom of the hero rather than a card:
   - **Right now:** Open or Closed, with "until …" / "opens …"
   - **Walk:** ~N min, with the distance
   - **Typical spend:** ৳ max, "from ৳ min"
   - **Rating:** with the count
   - **Motion:** a caramel rule draws across, then the four values rise in with a 120ms stagger and the numbers count up (NumberFlow). The actions come last.
   - **Actions:** Get directions (primary), View menu / Ordering page (if found), Call (if a phone number is known), Save.
3. **Sticky section nav**: Menu · Hours · What we know · Atmosphere · Facilities · Contact · Photos. The underline glides to whichever panel is being read. It holds no actions; the hero's Get directions is the only one.
4. **Panel grid** (`components/cafe-details/panels.tsx`): the body is a full-width 12-column grid of tinted panels, not a narrow column. On phones the panels stack in the order below.
   - **Menu** (cream, 7 cols). Found on the café's own site: "Official café menu", with page, PDF or image, and "Found <date>". On a third-party site: "Ordering page". An old year shows "May be outdated". Nothing found: "Menu not available online", with Call / Website.
   - **Opening hours** (espresso, 5 cols, spans two rows). Today is a caramel bar, and a source note sits at the bottom.
   - **What we know** (caramel tint, 7 cols). "We can back up N of 13 things", with the segmented bar and legend.
   - **What it's like** (cream, 5 cols). Quality bars fill to score/10 (green 7+, caramel 4+, red below). Unknown bars are dashed, and each bar has a confidence · basis line.
   - **Facilities** (latte, 7 cols). Tiles show Confirmed, Likely or Unknown, with their source. Evidence and Google listing facts are merged, and known facilities come first.
   - **Get in touch** (full width). Tiles for Call, Website, socials and Google Maps.
   - **Photos** (full width, only when there's more than one). Credited to Google Maps.
   - **Motion:** panels rise in (opacity + y, alternating 100ms delay), a caramel accent draws along each top edge, and rows and tiles stagger in. Hover lifts a panel to `shadow-lift`. All of this respects reduced motion through MotionConfig.
5. **Back** returns to the previous CafeMatch page. Results restore their items and scroll position (they're saved per tab), and a page opened directly falls back to /discover. Sources are shown inline per section, with no separate Sources card.
6. **Pictures** (`components/cafe/cafe-visual.tsx`, `cafe-emblem.tsx`), in order of preference:
   1. **Google Maps photo:** credited "Google Maps · author".
   2. **The café's own website photo:**
      - Sources, in order: its schema.org `image`, then its og:/twitter: share image, then large `<img>` or CSS-background photos on the homepage.
      - Only images hosted on the café's own domain, its CDN, or a standard upload host (wp.com, wixstatic…). Never a theme vendor's demo image, localhost/private hosts, logos, icons or trackers.
      - Credited "From the café's website" and linked to the page.
   3. **The official logo** from its website, in a white tile ("Official logo · no photo yet").
   4. **An illustrated emblem for the kind of place,** from Google's primaryType first and the name second: coffee, tea, bakery, desserts, ice cream, food, book café, cat café. Always labelled "… · illustration".
   - Never images from Google Images or any image search (often another branch or another café), and never a made-up logo.
   - Results pages fetch all cafés' logos and photos in one batched call (`GET /api/cafes/enrichment?ids=…`).
