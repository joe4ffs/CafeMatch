-- Café intelligence: first-party evidence and visit feedback.
--
-- Estimates (quietness, Wi-Fi, study-friendliness, ...) are always COMPUTED from
-- observations; nothing here stores an AI's opinion as a fact. Evidence derived from
-- Google Places content (listing fields, review text) is computed on the fly and not
-- stored here, per Google Maps Platform caching rules. Only CafeMatch's own sources are kept.

create table public.cafe_attribute_evidence (
    id          uuid primary key default gen_random_uuid(),
    place_id    text not null,
    attribute   text not null check (attribute in (
                    'WIFI', 'CHARGING', 'OUTDOOR_SEATING', 'GROUP_SEATING', 'DESSERT', 'BREAKFAST', 'TAKEAWAY',
                    'QUIETNESS', 'STUDY', 'LONG_STAY', 'COZY', 'SOCIAL', 'DATE')),
    positive    boolean not null,              -- the observation supports (true) or contradicts (false)
    source      text not null check (source in ('CAFE_OWNER', 'VISITOR_FEEDBACK')),
    source_ref  uuid,                          -- e.g. the visit_feedback row it came from
    observed_at timestamptz not null default now(),
    created_at  timestamptz not null default now()
);
create index cafe_attribute_evidence_place_idx on public.cafe_attribute_evidence (place_id, attribute);

-- "How was it for your request?" after a visit. Each answer becomes evidence rows above.
create table public.visit_feedback (
    id           uuid primary key default gen_random_uuid(),
    user_id      uuid not null references auth.users (id) on delete cascade,
    place_id     text not null,
    search_id    uuid references public.searches (id) on delete set null,
    -- 1..4 (😣 😐 🙂 😍); null when not answered
    quietness    smallint check (quietness between 1 and 4),
    wifi         smallint check (wifi between 1 and 4),
    study        smallint check (study between 1 and 4),
    would_return boolean,
    visited_at   timestamptz not null default now(),
    created_at   timestamptz not null default now(),
    unique (user_id, place_id, visited_at)
);
create index visit_feedback_place_idx on public.visit_feedback (place_id);

-- Wrong facts reported by users ("It has no Wi-Fi anymore"), reviewed before becoming evidence.
create table public.cafe_reports (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid references auth.users (id) on delete set null,
    place_id   text not null,
    attribute  text,
    message    text not null check (char_length(message) <= 1000),
    status     text not null default 'open' check (status in ('open', 'accepted', 'rejected')),
    created_at timestamptz not null default now()
);

alter table public.cafe_attribute_evidence enable row level security;
alter table public.visit_feedback          enable row level security;
alter table public.cafe_reports            enable row level security;

-- Evidence is readable by anyone (it explains recommendations); only the backend writes it.
create policy "evidence is public" on public.cafe_attribute_evidence for select using (true);
create policy "own feedback" on public.visit_feedback
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "file own reports" on public.cafe_reports
    for insert with check (auth.uid() = user_id);
