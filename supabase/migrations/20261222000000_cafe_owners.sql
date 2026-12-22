-- Café owners: a signed-in user claims a café; once approved they can confirm its facts.
-- Confirmed facts are stored as CAFE_OWNER rows in cafe_attribute_evidence, the strongest evidence source.

create table public.cafe_owner_claims (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null references auth.users (id) on delete cascade,
    place_id    text not null,
    cafe_name   text not null check (char_length(cafe_name) <= 200),
    role        text not null check (role in ('OWNER', 'MANAGER', 'STAFF')),
    phone       text check (char_length(phone) <= 40),
    note        text check (char_length(note) <= 1000),
    status      text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    created_at  timestamptz not null default now(),
    reviewed_at timestamptz,
    unique (user_id, place_id)
);
create index cafe_owner_claims_status_idx on public.cafe_owner_claims (status, created_at);

alter table public.cafe_owner_claims enable row level security;
-- The backend writes claims; owners may read their own.
create policy "own claims" on public.cafe_owner_claims for select using (auth.uid() = user_id);

-- Who confirmed an owner fact, so it can be replaced when they update it.
alter table public.cafe_attribute_evidence
    add column user_id uuid references auth.users (id) on delete set null;
