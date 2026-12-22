-- CafeMatch initial schema (Supabase / Postgres).
--
-- Users come from Supabase Auth (auth.users). We store only our own data plus
-- Google place_id values: Places content (names, ratings, photos, ...) is NOT
-- persisted, per Google Maps Platform caching rules (place_id is exempt).

create table public.profiles (
    id           uuid primary key references auth.users (id) on delete cascade,
    display_name text,
    created_at   timestamptz not null default now()
);

create table public.saved_cafes (
    user_id    uuid not null references auth.users (id) on delete cascade,
    place_id   text not null,
    list_type  text not null default 'saved' check (list_type in ('saved', 'visited')),
    created_at timestamptz not null default now(),
    primary key (user_id, place_id, list_type)
);

-- What the user asked for and what the parser understood (our own derived data).
create table public.searches (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null references auth.users (id) on delete cascade,
    query_text  text not null,
    preferences jsonb not null default '{}'::jsonb,
    created_at  timestamptz not null default now()
);
create index searches_user_created_idx on public.searches (user_id, created_at desc);

-- Which cafes we recommended for a search, and how our engine scored them.
create table public.recommendations (
    search_id uuid not null references public.searches (id) on delete cascade,
    place_id  text not null,
    rank      smallint not null,
    score     real not null,
    primary key (search_id, place_id)
);

create table public.recommendation_feedback (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid not null references auth.users (id) on delete cascade,
    search_id  uuid references public.searches (id) on delete set null,
    place_id   text not null,
    helpful    boolean not null,
    reasons    text[] not null default '{}' check (reasons <@ array[
                   'too_expensive', 'too_crowded', 'too_far', 'wrong_vibe',
                   'not_enough_seating', 'did_not_match_request', 'other']::text[]),
    comment    text,
    created_at timestamptz not null default now()
);
create index feedback_user_idx on public.recommendation_feedback (user_id);

-- Row Level Security: the Spring Boot backend connects as a privileged role and
-- bypasses RLS; these policies protect the data if the app ever talks to
-- Supabase directly with a user's JWT.
alter table public.profiles                enable row level security;
alter table public.saved_cafes             enable row level security;
alter table public.searches                enable row level security;
alter table public.recommendations         enable row level security;
alter table public.recommendation_feedback enable row level security;

create policy "own profile" on public.profiles
    for all using (auth.uid() = id) with check (auth.uid() = id);
create policy "own saved cafes" on public.saved_cafes
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own searches" on public.searches
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own recommendations" on public.recommendations
    for select using (exists (
        select 1 from public.searches s where s.id = search_id and s.user_id = auth.uid()));
create policy "own feedback" on public.recommendation_feedback
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
