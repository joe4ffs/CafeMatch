"use client";

import NumberFlow from "@number-flow/react";
import { motion, useInView, useReducedMotion } from "framer-motion";
import { Navigation, Phone, UtensilsCrossed } from "lucide-react";
import { useEffect, useRef, useState } from "react";

import { FavoriteButton } from "@/components/cafe/favorite-button";
import { directionsUrl } from "@/lib/links";
import { cn } from "@/lib/utils";
import type { CafeDetails, CafeEnrichment } from "@/types/cafe";

const EASE = [0.22, 1, 0.36, 1] as const;

/**
 * The four things people check first, in the order they check them:
 * is it open (and until when) → how far → what it costs → is it good.
 * Built into the hero, not a separate card; numbers count up once, then settle.
 */
export function AtAGlance({ cafe, enrichment }: { cafe: CafeDetails; enrichment: CafeEnrichment | undefined }) {
  const ref = useRef<HTMLDivElement>(null);
  const inView = useInView(ref, { once: true });
  const hours = todayHours(cafe.openingHours);
  const closes = hours?.split(/–|-/)[1]?.trim();
  const opens = hours?.split(/–|-/)[0]?.trim();
  const priceMax = cafe.priceRange?.currency === "BDT" ? cafe.priceRange.max : null;
  const priceMin = cafe.priceRange?.currency === "BDT" ? cafe.priceRange.min : null;
  const menu = enrichment?.menu;

  return (
    <div ref={ref} className="relative">
      {/* A caramel rule draws across first, then the essentials settle in one by one. */}
      <motion.div
        aria-hidden
        className="h-px origin-left bg-gradient-to-r from-caramel via-caramel/60 to-transparent"
        initial={{ scaleX: 0 }}
        animate={inView ? { scaleX: 1 } : undefined}
        transition={{ duration: 0.9, delay: 0.3, ease: EASE }}
      />
      <dl className="grid grid-cols-2 gap-x-6 gap-y-6 pt-6 md:grid-cols-4 md:gap-0 md:divide-x md:divide-night-foreground/15">
        <Essential index={0} label="Right now" inView={inView}>
          {cafe.openNow == null ? (
            <Big muted>Unknown</Big>
          ) : (
            <Big className={cafe.openNow ? "text-night-foreground" : "text-[#f2a38f]"}>
              <span className="flex items-center gap-2.5">
                <span className="relative flex size-2.5" aria-hidden>
                  {cafe.openNow && <span className="absolute inline-flex size-full animate-ping rounded-full bg-emerald-400 opacity-60 motion-reduce:hidden" />}
                  <span className={cn("relative inline-flex size-2.5 rounded-full", cafe.openNow ? "bg-emerald-400" : "bg-[#f2a38f]")} />
                </span>
                {cafe.openNow ? "Open" : "Closed"}
              </span>
            </Big>
          )}
          <Sub>{cafe.openNow ? (closes ? `until ${closes}` : "Hours not listed") : opens ? `opens ${opens}` : "Hours not listed"}</Sub>
        </Essential>

        <Essential index={1} label="Walk" inView={inView}>
          {cafe.walkMinutes != null ? (
            <Big>
              ~<Count value={cafe.walkMinutes} run={inView} delay={0.6} /> min
            </Big>
          ) : cafe.distanceMeters != null ? (
            <Big>{formatMeters(cafe.distanceMeters)}</Big>
          ) : (
            <Big muted>—</Big>
          )}
          <Sub>
            {cafe.distanceMeters == null
              ? "Share location to see"
              : cafe.walkMinutes != null
                ? `${formatMeters(cafe.distanceMeters)} away`
                : "Too far to walk"}
          </Sub>
        </Essential>

        <Essential index={2} label="Typical spend" inView={inView}>
          {priceMax != null ? (
            <Big>
              ৳<Count value={priceMax} run={inView} delay={0.75} />
            </Big>
          ) : (
            <Big muted>Not listed</Big>
          )}
          <Sub>{priceMax != null ? (priceMin != null ? `from ৳${priceMin}, per person` : "up to, per person") : "No price data yet"}</Sub>
        </Essential>

        <Essential index={3} label="Rating" inView={inView}>
          {cafe.rating != null ? (
            <Big>
              <Count value={cafe.rating} run={inView} delay={0.9} decimals={1} />
              <span className="ml-1 text-caramel">★</span>
            </Big>
          ) : (
            <Big muted>—</Big>
          )}
          <Sub>{cafe.userRatingCount != null ? `${cafe.userRatingCount.toLocaleString()} ratings` : "No ratings yet"}</Sub>
        </Essential>
      </dl>

      <motion.div
        initial={{ opacity: 0, y: 10 }}
        animate={inView ? { opacity: 1, y: 0 } : undefined}
        transition={{ duration: 0.5, delay: 1.05, ease: EASE }}
        className="mt-8 flex flex-wrap items-center gap-3"
      >
        <a
          href={directionsUrl(cafe)}
          target="_blank"
          rel="noopener noreferrer"
          className="group inline-flex h-12 items-center gap-2 rounded-md bg-caramel px-6 font-medium text-night transition-colors hover:bg-[#d69a4c] active:translate-y-px focus-visible:ring-3 focus-visible:ring-caramel/50 focus-visible:ring-offset-2 focus-visible:ring-offset-night focus-visible:outline-none"
        >
          <Navigation className="size-4 transition-transform duration-200 group-hover:-translate-y-0.5 group-hover:translate-x-0.5" aria-hidden />
          Get directions
        </a>
        {menu && (
          <a
            href={menu.url}
            target="_blank"
            rel="noopener noreferrer"
            className={ghostOnNight}
          >
            <UtensilsCrossed className="size-4" aria-hidden />
            {menu.kind === "ORDERING" ? "Ordering page" : "View menu"}
          </a>
        )}
        {cafe.phone && (
          <a href={`tel:${cafe.phone}`} className={ghostOnNight}>
            <Phone className="size-4" aria-hidden />
            Call
          </a>
        )}
        <FavoriteButton
          placeId={cafe.id}
          withLabel
          className="h-12 border-night-foreground/25 bg-transparent px-5 text-night-foreground hover:bg-night-foreground/10"
        />
      </motion.div>
    </div>
  );
}

const ghostOnNight =
  "inline-flex h-12 items-center gap-2 rounded-md border border-night-foreground/25 px-5 text-night-foreground transition-colors hover:bg-night-foreground/10 focus-visible:ring-3 focus-visible:ring-caramel/50 focus-visible:outline-none";

function Essential({
  index,
  label,
  inView,
  children,
}: {
  index: number;
  label: string;
  inView: boolean;
  children: React.ReactNode;
}) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 14 }}
      animate={inView ? { opacity: 1, y: 0 } : undefined}
      transition={{ duration: 0.6, delay: 0.45 + index * 0.12, ease: EASE }}
      className="md:px-6 md:first:pl-0 md:last:pr-0"
    >
      <dt className="text-[11px] font-medium tracking-[0.16em] text-night-muted uppercase">{label}</dt>
      <dd className="mt-2">{children}</dd>
    </motion.div>
  );
}

function Big({ children, muted, className }: { children: React.ReactNode; muted?: boolean; className?: string }) {
  return (
    <p
      className={cn(
        // Fixed line box so every value (with or without the status dot) sits on one baseline.
        "flex h-10 items-center font-display text-3xl leading-none tabular-nums sm:h-11 sm:text-4xl",
        muted ? "text-night-muted" : "text-night-foreground",
        className,
      )}
    >
      {children}
    </p>
  );
}

function Sub({ children }: { children: React.ReactNode }) {
  return <p className="mt-2 text-sm text-night-muted">{children}</p>;
}

/** Counts up once when shown; shows the final value immediately under reduced motion. */
function Count({ value, run, delay, decimals = 0 }: { value: number; run: boolean; delay: number; decimals?: number }) {
  const reduce = useReducedMotion();
  const [shown, setShown] = useState(reduce ? value : 0);
  useEffect(() => {
    if (!run || reduce) return;
    const t = setTimeout(() => setShown(value), delay * 1000);
    return () => clearTimeout(t);
  }, [run, reduce, value, delay]);
  return (
    <>
      <span className="sr-only">{value.toFixed(decimals)}</span>
      <span aria-hidden>
        <NumberFlow value={shown} format={{ minimumFractionDigits: decimals, maximumFractionDigits: decimals }} />
      </span>
    </>
  );
}

function todayHours(lines: string[]): string | null {
  const today = new Date().toLocaleDateString("en-US", { weekday: "long" });
  const line = lines.find((l) => l.startsWith(today + ":"));
  return line ? line.slice(today.length + 2) : null;
}

function formatMeters(m: number) {
  return m < 1000 ? `${m} m` : `${(m / 1000).toFixed(1)} km`;
}
