"use client";

/* eslint-disable @next/next/no-img-element -- photos/logos come from Google (via our proxy) and the café's own site */
import { useQuery } from "@tanstack/react-query";
import { motion, useReducedMotion, useScroll, useTransform } from "framer-motion";
import { ArrowLeft, AtSign, Coffee, ExternalLink, Globe, MapPin, Phone, Store, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useParams, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useMemo, useRef, useState } from "react";

import { useAuth } from "@/components/auth/auth-provider";
import { AtAGlance } from "@/components/cafe-details/at-a-glance";
import { MenuSection } from "@/components/cafe-details/menu-section";
import { type FacilityTile, FacilityTiles, HoursList, Panel, QualityBars } from "@/components/cafe-details/panels";
import { type NavSection, SectionNav } from "@/components/cafe-details/section-nav";
import { TrustSummary } from "@/components/cafe-details/trust-summary";
import { CafeVisual } from "@/components/cafe/cafe-visual";
import { PageState, primaryButton } from "@/components/cafe/page-state";
import { useEnrichment } from "@/hooks/use-enrichment";
import { useGoBack } from "@/hooks/use-go-back";
import { ApiError, fetchCafeDetails } from "@/lib/api";
import type { Amenities, CafeDetails, CafeEnrichment, IntelligenceItem, PhotoRef } from "@/types/cafe";

const EASE = [0.22, 1, 0.36, 1] as const;

/** Listing facts not already covered by the evidence profile. */
const AMENITY_LABELS: Partial<Record<keyof Amenities, string>> = {
  dineIn: "Dine-in",
  servesCoffee: "Serves coffee",
  restroom: "Restroom",
  reservable: "Takes reservations",
};

export default function CafePage() {
  return (
    <Suspense>
      <CafeDetailsView />
    </Suspense>
  );
}

function CafeDetailsView() {
  const { id } = useParams<{ id: string }>();
  const search = useSearchParams();
  const lat = Number(search.get("lat"));
  const lng = Number(search.get("lng"));
  const coords = search.get("lat") && Number.isFinite(lat) && Number.isFinite(lng) ? { lat, lng } : null;

  const details = useQuery({
    queryKey: ["cafe", id, coords?.lat, coords?.lng],
    queryFn: () => fetchCafeDetails(id, coords),
    staleTime: 5 * 60_000,
    // A missing café won't appear on a second try.
    retry: (count, error) => !(error instanceof ApiError && error.status < 500) && count < 1,
  });
  // Loading details is what queues the background website check; this polls for its result.
  const enrichment = useEnrichment(id);

  if (details.isPending) return <DetailsSkeleton />;
  if (details.isError && details.error instanceof ApiError && (details.error.status === 404 || details.error.status === 400)) {
    return (
      <div className="mx-auto w-full max-w-3xl px-4 py-16 sm:px-6">
        <PageState
          icon={Coffee}
          title="We couldn't find that café"
          action={
            <Link href="/discover" className={primaryButton}>
              See cafés nearby
            </Link>
          }
        >
          The link may be wrong, or the café may have closed or left Google Maps.
        </PageState>
      </div>
    );
  }
  if (details.isError) {
    return (
      <div className="mx-auto w-full max-w-3xl px-4 py-16 sm:px-6">
        <PageState
          icon={TriangleAlert}
          title="Couldn't load this café"
          tone="problem"
          action={
            <button type="button" onClick={() => details.refetch()} className={primaryButton}>
              Try again
            </button>
          }
        >
          {details.error.message}
        </PageState>
      </div>
    );
  }
  return <Details cafe={details.data} enrichment={enrichment.data} />;
}

function Details({ cafe, enrichment }: { cafe: CafeDetails; enrichment: CafeEnrichment | undefined }) {
  const heroRef = useRef<HTMLDivElement>(null);
  const socials = enrichment?.socials ?? [];
  const hasContact = Boolean(cafe.phone || cafe.websiteUri || cafe.googleMapsUri || socials.length);
  const qualities = cafe.intelligence.filter((i) => i.kind === "scale");
  const facilities = useMemo(() => facilityTiles(cafe), [cafe]);
  const gallery = useMemo(() => galleryOf(cafe, enrichment), [cafe, enrichment]);
  // With one Google photo it's already the hero; the café's own photos are worth a strip even alone.
  const showGallery = gallery.length > 1 || (gallery.length === 1 && gallery[0].source === "website");

  useEffect(() => {
    if (cafe.name) document.title = `${cafe.name} · CafeMatch`;
  }, [cafe.name]);

  // Most-needed first: menu, can I trust it, when, what it's like, facilities, how to reach them.
  const sections = useMemo<NavSection[]>(
    () =>
      [
        { id: "menu", label: "Menu", show: true },
        { id: "hours", label: "Hours", show: true },
        { id: "evidence", label: "What we know", show: true },
        { id: "qualities", label: "Atmosphere", show: qualities.length > 0 },
        { id: "facilities", label: "Facilities", show: facilities.length > 0 },
        { id: "contact", label: "Contact", show: hasContact },
        { id: "photos", label: "Photos", show: showGallery },
      ].filter((s) => s.show),
    [qualities.length, facilities.length, hasContact, showGallery],
  );

  return (
    <article>
      <Hero cafe={cafe} enrichment={enrichment} heroRef={heroRef} />
      <SectionNav sections={sections} />

      <div className="mx-auto w-full max-w-6xl px-4 pt-10 pb-24 sm:px-6 sm:pt-12">
        <div className="grid gap-4 sm:gap-5 lg:grid-cols-12">
          <Panel id="menu" title="Menu" eyebrow="Straight from the source" index={0} className="lg:col-span-7">
            <MenuSection cafe={cafe} enrichment={enrichment} />
          </Panel>

          <Panel id="hours" title="Opening hours" eyebrow="This week" tone="night" index={1} className="lg:col-span-5 lg:row-span-2">
            <HoursList lines={cafe.openingHours} />
          </Panel>

          <Panel
            id="evidence"
            title="What we know"
            eyebrow="Every line shows its source"
            tone="caramel"
            index={2}
            className="lg:col-span-7 lg:row-start-2"
          >
            <TrustSummary items={cafe.intelligence} />
          </Panel>

          {qualities.length > 0 && (
            <Panel id="qualities" title="What it's like" eyebrow="From reviews and the listing" index={3} className="lg:col-span-5">
              <QualityBars items={qualities} />
            </Panel>
          )}

          {facilities.length > 0 && (
            <Panel
              id="facilities"
              title="Facilities"
              eyebrow="Confirmed, likely or unknown"
              tone="latte"
              index={4}
              className={qualities.length > 0 ? "lg:col-span-7" : "lg:col-span-12"}
            >
              <FacilityTiles tiles={facilities} />
            </Panel>
          )}

          {hasContact && (
            <Panel id="contact" title="Get in touch" eyebrow="Contact" index={5} className="lg:col-span-12">
              <ul className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-4">
                {cafe.phone && <ContactTile href={`tel:${cafe.phone}`} icon={Phone} label="Call" detail={cafe.phone} />}
                {cafe.websiteUri && (
                  <ContactTile href={cafe.websiteUri} icon={Globe} label="Website" detail={hostOf(cafe.websiteUri)} external />
                )}
                {socials.map((s) => (
                  <ContactTile key={s.url} href={s.url} icon={AtSign} label={s.network} detail={hostOf(s.url)} external />
                ))}
                {cafe.googleMapsUri && (
                  <ContactTile href={cafe.googleMapsUri} icon={MapPin} label="Google Maps" detail="Reviews, photos, route" external />
                )}
              </ul>
            </Panel>
          )}

          <OwnerCallout placeId={cafe.id} />

          {showGallery && (
            <Panel id="photos" title="Photos" eyebrow="Shared on Google Maps" index={6} className="lg:col-span-12">
              <PhotoStrip photos={gallery} name={cafe.name} />
            </Panel>
          )}
        </div>
      </div>
    </article>
  );
}

const STATUS: Record<IntelligenceItem["confidence"], string> = {
  HIGH: "Confirmed",
  MEDIUM: "Confirmed",
  LOW: "Likely",
  UNKNOWN: "Unknown",
};

/** Evidence-backed facilities, then plain listing facts the evidence doesn't already cover; known answers first. */
function facilityTiles(cafe: CafeDetails): FacilityTile[] {
  const fromEvidence: FacilityTile[] = cafe.intelligence
    .filter((i) => i.kind === "facility")
    .map((i) => {
      const unknown = i.confidence === "UNKNOWN" || i.value === null;
      return {
        key: i.key,
        label: i.label,
        value: unknown ? null : i.value,
        status: unknown ? "Unknown" : i.value === false ? `${STATUS[i.confidence]}: not available` : STATUS[i.confidence],
        source: i.basis,
      };
    });
  const fromListing: FacilityTile[] = (Object.keys(AMENITY_LABELS) as (keyof Amenities)[])
    .filter((k) => cafe.amenities[k] != null)
    .map((k) => ({
      key: `listing-${k}`,
      label: AMENITY_LABELS[k]!,
      value: cafe.amenities[k] ?? null,
      status: cafe.amenities[k] ? "Confirmed" : "Confirmed: not available",
      source: "Google listing",
    }));
  return [...fromEvidence, ...fromListing].sort((a, b) => Number(a.value === null) - Number(b.value === null));
}

/** Cinematic header: name, official logo (if found) and the at-a-glance essentials. */
function Hero({
  cafe,
  enrichment,
  heroRef,
}: {
  cafe: CafeDetails;
  enrichment: CafeEnrichment | undefined;
  heroRef: React.RefObject<HTMLDivElement | null>;
}) {
  const goBack = useGoBack();
  const reduce = useReducedMotion();
  const { scrollYProgress } = useScroll({ target: heroRef, offset: ["start start", "end start"] });
  const y = useTransform(scrollYProgress, [0, 1], ["0%", "16%"]);
  const scale = useTransform(scrollYProgress, [0, 1], [1.04, 1.1]);
  const [logoFailed, setLogoFailed] = useState(false);
  const logo = !logoFailed ? enrichment?.logo : null;
  const credit = cafe.photos[0]?.attributions[0];
  // Without a Google photo the hero shows the café's own website photo (see CafeVisual); credit it here,
  // since the hero's backdrop sits under the text and can't hold a clickable link.
  const sitePhoto = !cafe.photos[0] ? enrichment?.photos?.[0] : undefined;

  return (
    <div ref={heroRef} className="relative isolate overflow-hidden bg-night text-night-foreground">
      <motion.div aria-hidden className="absolute inset-0 -z-10" style={reduce ? undefined : { y, scale }}>
        <CafeVisual
          photo={cafe.photos[0] ?? null}
          name={cafe.name}
          placeId={cafe.id}
          kind={cafe.primaryType}
          placeholder="watermark"
          showCredit={false}
          className="size-full"
        />
      </motion.div>
      <div aria-hidden className="pointer-events-none absolute inset-0 -z-10 bg-gradient-to-t from-night via-night/80 to-night/35" />

      <div className="mx-auto w-full max-w-6xl px-4 pt-6 pb-12 sm:px-6 sm:pb-14">
        <button
          type="button"
          onClick={goBack}
          className="inline-flex cursor-pointer items-center gap-2 rounded-full bg-night/50 px-3.5 py-2 text-sm backdrop-blur-sm transition-colors hover:bg-night/70 focus-visible:ring-3 focus-visible:ring-caramel/60 focus-visible:outline-none"
        >
          <ArrowLeft className="size-4" aria-hidden />
          Back
        </button>

        <div className="mt-16 flex items-end gap-5 sm:mt-24">
          {logo && (
            <motion.figure
              initial={{ opacity: 0, scale: 0.92 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.5, ease: EASE }}
              className="hidden size-20 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-white p-2 shadow-float sm:flex"
              title="Official logo, from the café's website"
            >
              <img
                src={logo.url}
                alt={`${cafe.name ?? "Café"} logo`}
                className="max-h-full max-w-full object-contain"
                referrerPolicy="no-referrer"
                onError={() => setLogoFailed(true)}
              />
            </motion.figure>
          )}
          <div className="min-w-0">
            <motion.p
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              transition={{ duration: 0.5, ease: EASE }}
              className="text-xs font-medium tracking-[0.16em] text-caramel uppercase"
            >
              Café{cafe.address && <span className="text-night-muted"> · {shortArea(cafe.address)}</span>}
            </motion.p>
            <motion.h1
              initial={{ opacity: 0, y: 16 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.75, delay: 0.08, ease: EASE }}
              className="mt-3 font-display text-4xl leading-[1.02] tracking-[-0.02em] text-balance sm:text-6xl"
            >
              {cafe.name ?? "Unnamed café"}
            </motion.h1>
            {cafe.address && (
              <motion.p
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ duration: 0.5, delay: 0.2, ease: EASE }}
                className="mt-3 max-w-2xl text-sm text-night-muted"
              >
                {cafe.address}
              </motion.p>
            )}
          </div>
        </div>

        <div className="mt-10">
          <AtAGlance cafe={cafe} enrichment={enrichment} />
        </div>
      </div>

      {credit?.displayName && (
        <a
          href={credit.uri ?? undefined}
          target="_blank"
          rel="noopener noreferrer"
          className="absolute right-3 bottom-3 rounded bg-black/45 px-2 py-0.5 text-[11px] text-white hover:underline"
        >
          Google Maps · {credit.displayName}
        </a>
      )}
      {sitePhoto && (
        <a
          href={sitePhoto.sourceUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="absolute right-3 bottom-3 rounded bg-black/45 px-2 py-0.5 text-[11px] text-white hover:underline"
        >
          Photo from the café&apos;s website
        </a>
      )}
    </div>
  );
}

function ContactTile({
  href,
  icon: Icon,
  label,
  detail,
  external = false,
}: {
  href: string;
  icon: typeof Phone;
  label: string;
  detail: string;
  external?: boolean;
}) {
  return (
    <li>
      <a
        href={href}
        {...(external ? { target: "_blank", rel: "noopener noreferrer" } : {})}
        className="group/tile flex h-full items-center gap-3 rounded-md border bg-secondary/40 px-4 py-3.5 transition-colors duration-200 hover:border-caramel/50 hover:bg-secondary focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
      >
        <span className="flex size-9 shrink-0 items-center justify-center rounded-full bg-card text-caramel-ink shadow-rest" aria-hidden>
          <Icon className="size-4" />
        </span>
        <span className="min-w-0 flex-1">
          <span className="block text-sm font-medium capitalize">{label}</span>
          <span className="block truncate text-xs text-muted-foreground">{detail}</span>
        </span>
        {external && (
          <ExternalLink
            className="size-3.5 shrink-0 text-muted-foreground transition-transform duration-200 group-hover/tile:translate-x-0.5 group-hover/tile:-translate-y-0.5"
            aria-hidden
          />
        )}
      </a>
    </li>
  );
}

function hostOf(url: string) {
  try {
    return new URL(url).hostname.replace(/^www\./, "");
  } catch {
    return url;
  }
}

interface GalleryPhoto {
  key: string;
  url: string;
  source: "google" | "website";
  credit: string | null;
  creditHref: string | null;
}

/** Google Maps photos when there are any; otherwise the photos the café put on its own website. */
function galleryOf(cafe: CafeDetails, enrichment: CafeEnrichment | undefined): GalleryPhoto[] {
  if (cafe.photos.length > 0) {
    return cafe.photos.map((p: PhotoRef) => ({
      key: p.name,
      url: p.url,
      source: "google" as const,
      credit: p.attributions[0]?.displayName ? `Google Maps · ${p.attributions[0].displayName}` : null,
      creditHref: p.attributions[0]?.uri ?? null,
    }));
  }
  return (enrichment?.photos ?? []).map((p) => ({
    key: p.url,
    url: p.url,
    source: "website" as const,
    credit: "From the café's website",
    creditHref: p.sourceUrl,
  }));
}

/** Horizontal, snap-scrolling photo strip; every photo keeps its credit. Broken website images drop out. */
function PhotoStrip({ photos, name }: { photos: GalleryPhoto[]; name: string | null }) {
  const [broken, setBroken] = useState<Set<string>>(() => new Set());
  return (
    <div className="-mx-4 flex snap-x snap-mandatory gap-3 overflow-x-auto px-4 pb-2 [scrollbar-width:thin] sm:mx-0 sm:px-0">
      {photos
        .filter((p) => !broken.has(p.key))
        .map((p, i) => (
          <figure
            key={p.key}
            className="group relative aspect-[4/3] w-64 shrink-0 snap-start overflow-hidden rounded-md bg-muted shadow-rest sm:w-72"
          >
            <img
              src={p.url}
              alt={`${name ?? "Café"} photo ${i + 1}`}
              loading="lazy"
              referrerPolicy={p.source === "website" ? "no-referrer" : undefined}
              onError={() => setBroken((prev) => new Set(prev).add(p.key))}
              className="size-full object-cover transition-transform duration-500 ease-brew group-hover:scale-[1.03]"
            />
            {p.credit && (
              <figcaption className="absolute right-0 bottom-0 max-w-full truncate rounded-tl-md bg-black/55 px-2 py-0.5 text-[11px] text-white">
                <a href={p.creditHref ?? undefined} target="_blank" rel="noopener noreferrer" className="hover:underline">
                  {p.credit}
                </a>
              </figcaption>
            )}
          </figure>
        ))}
    </div>
  );
}

/** "3rd floor, …, 46 Gulshan Ave, Dhaka 1212, Bangladesh" -> "Gulshan Ave, Dhaka". */
function shortArea(address: string) {
  const parts = address
    .split(",")
    .map((p) => p.trim().replace(/\b\d{4}\b/, "").trim())
    .filter((p) => p && !/^bangladesh$/i.test(p));
  return parts.slice(-2).join(", ").replace(/^\d+\s+/, "");
}

function DetailsSkeleton() {
  return (
    <div aria-busy="true" aria-label="Loading café">
      <div className="bg-night">
        <div className="mx-auto w-full max-w-6xl px-4 pt-6 pb-14 sm:px-6">
          <div className="h-9 w-20 animate-pulse rounded-full bg-night-foreground/10" />
          <div className="mt-24 h-4 w-40 animate-pulse rounded bg-night-foreground/10" />
          <div className="mt-4 h-14 w-2/3 animate-pulse rounded bg-night-foreground/10" />
          <div className="mt-12 grid grid-cols-2 gap-6 md:grid-cols-4">
            {Array.from({ length: 4 }, (_, i) => (
              <div key={i} className="h-20 animate-pulse rounded bg-night-foreground/10" />
            ))}
          </div>
        </div>
      </div>
      <div className="h-14 border-b" />
      <div className="mx-auto w-full max-w-6xl px-4 pt-12 sm:px-6">
        <div className="grid gap-5 lg:grid-cols-12">
          <div className="h-48 animate-pulse rounded-lg bg-muted lg:col-span-7" />
          <div className="h-48 animate-pulse rounded-lg bg-night/15 lg:col-span-5" />
          <div className="h-64 animate-pulse rounded-lg bg-muted lg:col-span-5" />
          <div className="h-64 animate-pulse rounded-lg bg-secondary lg:col-span-7" />
        </div>
      </div>
    </div>
  );
}

/** Owners confirm facts; hidden when accounts aren't set up (there'd be nothing to sign in to). */
function OwnerCallout({ placeId }: { placeId: string }) {
  const { enabled } = useAuth();
  if (!enabled) return null;
  return (
    <div className="flex flex-col gap-3 rounded-lg border border-dashed px-5 py-4 sm:flex-row sm:items-center sm:justify-between lg:col-span-12">
      <p className="flex items-center gap-3 text-sm text-muted-foreground">
        <Store className="size-4 shrink-0 text-caramel-ink" aria-hidden />
        Own or manage this café? Confirm its facts so the right guests find you.
      </p>
      <Link
        href={`/owner/claim?placeId=${encodeURIComponent(placeId)}`}
        className="text-sm font-medium underline decoration-caramel/60 underline-offset-4 hover:decoration-caramel"
      >
        Claim this café
      </Link>
    </div>
  );
}
