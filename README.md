# CafeMatch

Find the café that fits what you want right now.

AI understands the user, APIs provide reality, and our recommendation engine makes the decision. The LLM never invents café data.

```
frontend/   Next.js 16 · React 19 · TypeScript · Tailwind 4 · shadcn/ui · TanStack Query · Framer Motion
backend/    Spring Boot 4 · Java 21 · holds all API keys, recommendation engine
supabase/   Postgres schema + Auth (Supabase)
docs/       architecture, api, database, screenshots
```

```
Browser → Next.js (/api/* proxied) → Spring Boot → Google Places (or demo data)
   │                                             → Gemini (text → preferences)
   └── Supabase Auth (sign-in)                   → Supabase Postgres (saved cafés)
```
The browser only talks to Next.js. Next.js forwards `/api/*` to Spring Boot on the server side, so API keys never reach the browser and no CORS setup is needed.

## Status (vertical slices)

- [x] Slice 1: location → nearby cafés → café cards (`/discover`)
- [x] Slice 2: mood, vibe, purpose and budget → `POST /api/recommendations` → match % and "Why this café?" (`/match`)
- [x] AI natural-language search: Gemini fills in the form. It only extracts preferences and never picks cafés.
- [x] Café details page (`/cafes/[id]`): hours, facilities, directions, and "Menu unavailable" instead of guessed prices
- [x] Accounts (Supabase Auth): email/password, Google sign-in, password reset, account page
- [x] Saved cafés (`/favorites`) with a heart on every card
- [x] Demo mode: fictional, clearly labelled cafés for development without Google billing
- [x] Location search: type any area, road or landmark (Google Places Autocomplete; built-in Dhaka areas in demo mode). Works when GPS is denied or slow, and the pick is remembered across pages
- [x] Hardening: per-client rate limits on paid endpoints (plus a global cap on AI calls), one problem-details error format, error pages, page titles, social preview image, sitemap and robots.txt
- [x] Café owners: claim a café, confirm its facts (Wi-Fi, outlets, quietness, …) shown as "Confirmed by the café" and weighted above reviews in matches; admins approve claims for real cafés (demo cafés are approved instantly)
- [ ] Map view (needs Google Maps billing: Places results must be shown on a Google Map)
- [ ] Saved preferences, recommendation history, 👍/👎 feedback, visits and reviews

## Run locally

**Prerequisites:** Java 21 and Node 20+.

1. Put your settings in `backend/.env`. This file is git-ignored and the backend loads it on startup.
   - `PLACES_PROVIDER`: `demo` serves fictional sample cafés and needs no key. `google` serves real data and needs `GOOGLE_PLACES_API_KEY` with **Places API (New)** enabled and billing on.
   - `GEMINI_API_KEY` (optional): powers "Fill in for me". Get one at https://aistudio.google.com/apikey. A system environment variable with the same name also works.
2. **Double-click `CafeMatch.cmd`** in the project folder. Both servers start in the background and http://localhost:3000/match opens when they're ready (about a minute the first time, then around 40 s). Double-clicking again just reopens the link. **`Stop CafeMatch.cmd`** stops everything. Server output goes to `logs\backend.log` and `logs\frontend.log`.

   To see each server in its own window instead, run `.\start.ps1` from PowerShell. On first run either way installs the frontend dependencies.

To start the servers by hand instead, run `cd backend; .\mvnw.cmd spring-boot:run` in one terminal and `cd frontend; npm run dev` in another.

`http://localhost:8080/api/health` shows which keys are configured.

### Switching on accounts (Supabase, free tier)
Without this step the app works fully, but the Sign in button and the save hearts stay hidden.

1. Create a project at https://supabase.com.
2. In **SQL Editor**, run every file in `supabase/migrations/` in name order.
3. **Backend:** in `backend/.env`, uncomment and fill in:
   - `SUPABASE_URL`, from Project Settings → API
   - `SUPABASE_DB_URL`, `SUPABASE_DB_USER` and `SUPABASE_DB_PASSWORD`, from **Connect → Session pooler**
4. **Frontend:** copy `frontend/.env.local.example` to `frontend/.env.local`, then fill in the URL and the publishable key.
5. In Supabase **Authentication → URL Configuration**, add `http://localhost:3000/**` to the Redirect URLs.
6. Owner claims for real cafés are approved by admins: set `ADMIN_EMAILS=you@example.com` (comma-separated) in `backend/.env`. Admins see **Review owner claims** at `/owner`.
7. Optional Google sign-in: in **Authentication → Providers → Google**, add a Google OAuth client ID and secret.

The backend verifies Supabase access tokens (JWKS, with issuer and audience checks). Everything under `/api/favorites` requires sign-in, and all other endpoints are public.

**Rate limits** (per client per minute, in `RateLimitFilter`): 15 AI parses (and 120 across all clients), 60 searches and café lookups, 120 location suggestions, 200 photos. Enrichment polling and `/api/health` are not limited. Over the limit the API answers `429` with `Retry-After`.

## How recommendations work

CafeMatch is a **decision layer on top of place data**. The user describes a situation, and CafeMatch turns it into a transparent decision.

1. **Understand (Gemini, language only).**
   - Free text in English, Bangla or Banglish becomes structured preferences: mood, purpose, vibes, budget, distance, **must-haves** (hard) and **nice-to-haves** (soft). Examples: "৫০০ টাকার মধ্যে শান্ত একটা cafe চাই", "wifi thakle valo hoy".
   - Gemini never sees or ranks cafés.
2. **Find.** One Places Nearby Search returns up to 20 cafés (or fictional ones in demo mode).
3. **Evidence → café intelligence** (`backend/.../intelligence`).
   - Every attribute (Wi-Fi, charging, quietness, study-friendliness, long stays, …) is **computed from observations**. Each observation has a value, a source (café owner > Google listing > CafeMatch visitors > review mention) and a weight. The result is an estimate plus a confidence (high / medium / low / unknown) and a readable basis such as "2 of 3 recent reviews" or "1 for, 1 against".
   - The AI's opinion is never stored as a fact, and unknown stays unknown.
4. **Hard constraints** remove cafés that are too far, closed, over budget, or *solidly* known to lack a must-have. A single complaining review is only a caveat.
5. **Scoring with intent-based weights.**
   - Studying weighs study-friendliness, quiet and Wi-Fi more than stars.
   - A quick coffee weighs distance most.
   - Being tired shortens acceptable trips.
   - The base weights are in `application.yml`.
6. **Explanations.** Each match includes:
   - a factor breakdown (fit, weight and evidence)
   - its strongest fit and main drawback
   - data confidence, e.g. "High · 10 relevant signals"
   - walking time
   - **"Why isn't X first?"** (e.g. the closer or higher-rated café)
   - **alternatives**: quieter, cheaper or closer.
7. **Café Intelligence Profile** on each details page: every attribute with its score, confidence and source.

First-party evidence (owner confirmations, visit feedback, user reports) has tables in `supabase/migrations/20260925000000_cafe_intelligence.sql`. Google-derived evidence is computed live and not stored.

## API

| Method | Path | Notes |
|---|---|---|
| GET | `/api/cafes/nearby?lat&lng&radius=2000&limit=10` | radius 100–50000 m, limit 1–20, closest first |
| GET | `/api/cafes/{placeId}?lat&lng` | details: opening hours, amenities, up to 6 photos |
| GET | `/api/photos?name=places/…/photos/…&maxWidth=800` | 302 redirect to the Google-hosted image |
| GET | `/api/locations/suggest?q&lat&lng&session` | type-ahead places for the location search (cached for 6 h) |
| GET | `/api/locations/{id}?session` | coordinates of a picked suggestion (Place Details Essentials, same session) |
| POST | `/api/recommendations` | `{lat, lng, preferences}` → top 5 with `matchScore`, `reasons`, `caveats`, `breakdown` |
| POST | `/api/recommendations/parse` | `{text}` → `{preferences, summary}` (Gemini) |
| GET/PUT/DELETE | `/api/favorites`, `/api/favorites/ids`, `/api/favorites/{placeId}` | sign-in required (Bearer token from Supabase) |
| GET | `/api/config` | `{placesProvider, authConfigured, aiConfigured}`, used by the web app |
| GET | `/api/health` | shows which keys are configured and whether the database is reachable |

## Tests
```powershell
cd backend;  .\mvnw.cmd test          # unit + API/security tests (no network, no database)
cd frontend; npm run lint; npm run build
cd frontend; npm run test:e2e         # Playwright, desktop + mobile, against a production build in demo mode
```
- **End-to-end** (`frontend/e2e/`): guest journeys (match flow, café page and back, nearby list), no-GPS place search, edge cases (unknown café, 404, backend errors, rate limits, HTML in user text), link previews, and axe-core accessibility scans (WCAG 2.1 AA) plus a keyboard-only run. The first run downloads a test browser: `npx playwright install chromium`.
- **Accounts and owners** (`e2e/accounts-and-owners.spec.ts`) run only when Supabase is configured with *Confirm email* off: saved cafés, claiming a demo café, confirming facts, and that other users can't edit it. Each run creates throwaway `@example.com` users.

## Deployment (later)
Deploy the frontend to Vercel with `BACKEND_URL` set to the backend's address and `NEXT_PUBLIC_SITE_URL` set to the site's own URL (used for link previews and the sitemap). Deploy the backend to Render or Railway with the environment variables above. The database is Supabase.
