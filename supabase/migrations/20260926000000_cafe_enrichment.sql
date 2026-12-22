-- Café Enrichment Engine: what CafeMatch found on cafés' own websites.
--
-- Keyed by Google place_id (the only Places value we store). Google photos are never stored:
-- photo names expire and must come from a current Places response.

create table public.cafe_enrichment (
    place_id        text primary key,
    website_url     text,                       -- the café's own site (as found by the crawler)
    website_checked boolean not null default false,
    logo_status     text not null default 'unknown' check (logo_status in ('unknown', 'found', 'none')),
    menu_status     text not null default 'unknown' check (menu_status in ('unknown', 'found', 'none', 'outdated')),
    crawl_status    text not null default 'pending'
                    check (crawl_status in ('pending', 'done', 'no_website', 'blocked', 'failed')),
    note            text,
    last_checked    timestamptz,
    next_check      timestamptz,                -- popular cafés weekly, others monthly
    view_count      integer not null default 0  -- drives re-check frequency
);
create index cafe_enrichment_next_check_idx on public.cafe_enrichment (next_check);

-- Logos and other media from official sources (never AI-generated, never Google photos).
create table public.cafe_media (
    id          uuid primary key default gen_random_uuid(),
    place_id    text not null references public.cafe_enrichment (place_id) on delete cascade,
    type        text not null check (type in ('logo', 'menu_image')),
    url         text not null,
    source      text not null check (source in ('official_website', 'cafe_owner')),
    method      text,                          -- STRUCTURED_DATA / HEADER_IMAGE / TOUCH_ICON / FAVICON
    source_url  text,                          -- page it was found on
    verified    boolean not null default false,
    detected_at timestamptz not null default now()
);
create index cafe_media_place_idx on public.cafe_media (place_id, type);

create table public.cafe_menus (
    id           uuid primary key default gen_random_uuid(),
    place_id     text not null references public.cafe_enrichment (place_id) on delete cascade,
    source_url   text not null,
    source_type  text not null check (source_type in ('official_website', 'structured_data', 'third_party', 'cafe_owner')),
    menu_format  text not null check (menu_format in ('page', 'pdf', 'image', 'ordering')),
    year_mentioned smallint,
    status       text not null default 'found' check (status in ('found', 'outdated', 'gone')),
    last_checked timestamptz not null default now()
);

-- Only filled for menus we could read (e.g. a text PDF); always shown with its source.
create table public.menu_items (
    id           uuid primary key default gen_random_uuid(),
    menu_id      uuid not null references public.cafe_menus (id) on delete cascade,
    name         text not null,
    category     text,
    price        numeric(10, 2),
    currency     text not null default 'BDT',
    availability text
);

alter table public.cafe_enrichment enable row level security;
alter table public.cafe_media      enable row level security;
alter table public.cafe_menus      enable row level security;
alter table public.menu_items      enable row level security;

-- Public, read-only facts about cafés; only the backend writes.
create policy "enrichment is public" on public.cafe_enrichment for select using (true);
create policy "media is public"      on public.cafe_media      for select using (true);
create policy "menus are public"     on public.cafe_menus      for select using (true);
create policy "menu items are public" on public.menu_items     for select using (true);
