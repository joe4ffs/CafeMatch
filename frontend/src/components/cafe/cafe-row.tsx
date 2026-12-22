"use client";

import { motion } from "framer-motion";
import { ArrowUpRight, Footprints, Navigation, Star } from "lucide-react";
import Link from "next/link";

import { formatDistance, formatPrice } from "@/lib/format";
import { cafeHref, directionsUrl } from "@/lib/links";
import { cn } from "@/lib/utils";
import type { CafeSummary, Coordinates } from "@/types/cafe";

import { CafeVisual } from "./cafe-visual";
import { FavoriteButton } from "./favorite-button";

/** Rough walking time from straight-line distance (same rule as the backend). */
const walkMinutes = (m: number | null) => (m == null ? null : Math.max(1, Math.round((m * 1.3) / 80)));

/**
 * One café as an editorial list row: numeral, visual, name, facts, actions.
 * Used by Nearby and Saved; the whole row is a link to the café's page.
 */
export function CafeRow({
  cafe,
  index,
  userCoords,
}: {
  cafe: CafeSummary;
  index: number;
  userCoords?: Coordinates | null;
}) {
  const delay = Math.min(index, 8) * 0.04;
  const href = cafeHref(cafe.id, userCoords);
  const distance = formatDistance(cafe.distanceMeters);
  const price = formatPrice(cafe);
  const walk = walkMinutes(cafe.distanceMeters);

  return (
    <motion.li
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, delay, ease: [0.22, 1, 0.36, 1] }}
      className="group relative -mx-3 grid grid-cols-[2.5rem_1fr_auto] items-start gap-4 rounded-md border-b px-3 py-6 transition-colors duration-200 hover:bg-card focus-within:bg-card sm:grid-cols-[3rem_6.5rem_1fr_auto] sm:gap-6"
    >
      <span className="pt-1 font-display text-3xl leading-none text-caramel-ink italic" aria-hidden>
        {String(index + 1).padStart(2, "0")}
      </span>
      <CafeVisual
        photo={cafe.photo}
        name={cafe.name}
        placeId={cafe.id}
        kind={cafe.primaryType}
        className="hidden aspect-[4/3] rounded-md sm:block"
      />
      <div className="min-w-0">
        <h2 className="font-display text-xl leading-snug sm:text-2xl">
          <Link
            href={href}
            className="after:absolute after:inset-0 hover:underline hover:decoration-caramel hover:underline-offset-4 focus-visible:outline-none"
          >
            {cafe.name ?? "Unnamed café"}
          </Link>
        </h2>
        {cafe.address && <p className="mt-0.5 truncate text-sm text-muted-foreground">{cafe.address}</p>}
        <p className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
          {cafe.openNow != null && (
            <span className={cn("font-medium", cafe.openNow ? "text-emerald-700" : "text-muted-foreground")}>
              {cafe.openNow ? "Open now" : "Closed"}
            </span>
          )}
          {cafe.rating != null && (
            <span className="flex items-center gap-1">
              <Star className="size-3.5 fill-caramel text-caramel" aria-hidden />
              {cafe.rating.toFixed(1)}
              {cafe.userRatingCount != null && (
                <span className="text-muted-foreground">({cafe.userRatingCount.toLocaleString()})</span>
              )}
            </span>
          )}
          {price && <span className="tabular-nums">{price}</span>}
          {distance && (
            <span className="flex items-center gap-1 text-muted-foreground">
              <Footprints className="size-3.5" aria-hidden />
              {distance}
              {walk != null && <> · ~{walk} min</>}
            </span>
          )}
        </p>
      </div>
      {/* z-10 keeps actions clickable above the row-wide link */}
      <div className="relative z-10 flex items-center gap-2 self-center">
        <a
          href={directionsUrl(cafe)}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={`Directions to ${cafe.name ?? "this café"}`}
          className="inline-flex size-10 items-center justify-center rounded-md border bg-card text-muted-foreground transition-colors hover:border-foreground/30 hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
        >
          <Navigation className="size-4" aria-hidden />
        </a>
        <FavoriteButton placeId={cafe.id} className="size-10" />
        <ArrowUpRight
          className="hidden size-5 text-muted-foreground transition-transform duration-200 group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:text-caramel-ink sm:block"
          aria-hidden
        />
      </div>
    </motion.li>
  );
}

/** Same geometry as CafeRow, so nothing jumps when data arrives. */
export function CafeRowSkeleton() {
  return (
    <li className="grid grid-cols-[2.5rem_1fr_auto] items-start gap-4 border-b py-6 sm:grid-cols-[3rem_6.5rem_1fr_auto] sm:gap-6" aria-hidden>
      <span className="h-7 w-8 animate-pulse rounded bg-muted" />
      <span className="hidden aspect-[4/3] animate-pulse rounded-md bg-muted sm:block" />
      <span className="flex flex-col gap-2.5">
        <span className="h-6 w-2/3 animate-pulse rounded bg-muted" />
        <span className="h-4 w-1/2 animate-pulse rounded bg-muted" />
        <span className="h-4 w-3/4 animate-pulse rounded bg-muted" />
      </span>
      <span className="flex gap-2 self-center">
        <span className="size-10 animate-pulse rounded-md bg-muted" />
        <span className="size-10 animate-pulse rounded-md bg-muted" />
      </span>
    </li>
  );
}
