"use client";

import NumberFlow from "@number-flow/react";
import { motion, useInView, useReducedMotion } from "framer-motion";
import { Check, Footprints, Navigation, Star, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";

import { CafeVisual } from "@/components/cafe/cafe-visual";
import { FavoriteButton } from "@/components/cafe/favorite-button";
import { formatDistance, formatPrice } from "@/lib/format";
import { cafeHref, directionsUrl } from "@/lib/links";
import { cn } from "@/lib/utils";
import type { Coordinates } from "@/types/cafe";
import type { Recommendation } from "@/types/recommendation";

import { ConfidenceBadge } from "./confidence-badge";

const EASE = [0.22, 1, 0.36, 1] as const;

/**
 * A ranked match as a premium card: evidence first (score, confidence, reasons, one caveat),
 * then the next step. The whole card links to the café; actions sit above that link.
 */
export function RecommendationCard({
  rec,
  rank,
  coords,
  delay = 0,
}: {
  rec: Recommendation;
  rank: number;
  coords: Coordinates;
  delay?: number;
}) {
  const { cafe } = rec;
  const href = cafeHref(cafe.id, coords);
  const price = formatPrice(cafe);
  const distance = formatDistance(cafe.distanceMeters);
  const caveat = rec.drawback ?? rec.caveats[0] ?? null;

  return (
    <motion.article
      initial={{ opacity: 0, y: 24 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, margin: "-8% 0px" }}
      transition={{ duration: 0.6, delay, ease: EASE }}
      aria-labelledby={`match-${cafe.id}`}
      className="group relative flex flex-col overflow-hidden rounded-lg border bg-card shadow-rest transition-[transform,box-shadow] duration-300 ease-brew hover:-translate-y-1 hover:shadow-lift focus-within:shadow-lift"
    >
      <div className="relative">
        <CafeVisual
          photo={cafe.photo}
          name={cafe.name}
          placeId={cafe.id}
          kind={cafe.primaryType}
          showCredit
          className="aspect-[16/9] w-full transition-transform duration-500 ease-brew group-hover:scale-[1.02]"
        />
        <span className="absolute top-3 left-3 rounded-full bg-card/95 px-2.5 py-1 text-xs font-medium shadow-rest">
          #{rank}
        </span>
        <span className="absolute top-3 right-3 flex items-baseline gap-1 rounded-full bg-card/95 px-3 py-1 shadow-rest">
          <Score value={rec.matchScore} delay={delay + 0.3} />
          <span className="text-[10px] tracking-[0.14em] text-muted-foreground uppercase">match</span>
        </span>
      </div>

      <div className="flex flex-1 flex-col p-5">
        <div className="flex items-start justify-between gap-3">
          <h3 id={`match-${cafe.id}`} className="font-display text-2xl leading-tight">
            <Link
              href={href}
              className="after:absolute after:inset-0 hover:underline hover:decoration-caramel hover:underline-offset-4 focus-visible:outline-none"
            >
              {cafe.name ?? "Unnamed café"}
            </Link>
          </h3>
          {cafe.openNow != null && (
            <span className={cn("mt-1.5 shrink-0 text-xs font-medium", cafe.openNow ? "text-emerald-700" : "text-muted-foreground")}>
              {cafe.openNow ? "Open now" : "Closed"}
            </span>
          )}
        </div>

        <p className="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground">
          {cafe.rating != null && (
            <span className="flex items-center gap-1 text-foreground">
              <Star className="size-3.5 fill-caramel text-caramel" aria-hidden />
              {cafe.rating.toFixed(1)}
            </span>
          )}
          {price && <span className="tabular-nums">{price}</span>}
          {distance && (
            <span className="flex items-center gap-1">
              <Footprints className="size-3.5" aria-hidden />
              {distance}
              {rec.walkMinutes != null && <> · ~{rec.walkMinutes} min</>}
            </span>
          )}
        </p>

        <ul className="mt-4 space-y-2 text-sm">
          {rec.reasons.slice(0, 3).map((r) => (
            <li key={r} className="flex gap-2.5">
              <Check className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
              {r}
            </li>
          ))}
        </ul>

        {caveat && (
          <p className="mt-3 flex gap-2.5 text-sm text-muted-foreground">
            <TriangleAlert className="mt-0.5 size-4 shrink-0 text-amber-600" aria-hidden />
            {caveat}
          </p>
        )}

        <div className="mt-auto pt-5" />
        <div className="flex items-center justify-between gap-3 border-t border-dashed pt-4">
          <ConfidenceBadge level={rec.confidence.level} signals={rec.confidence.signals} />
          <div className="relative z-10 flex items-center gap-2">
            <FavoriteButton placeId={cafe.id} className="size-10" />
            <a
              href={directionsUrl(cafe)}
              target="_blank"
              rel="noopener noreferrer"
              aria-label={`Directions to ${cafe.name ?? "this café"}`}
              className="inline-flex size-10 items-center justify-center rounded-md bg-primary text-primary-foreground transition-colors hover:bg-primary/90 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
            >
              <Navigation className="size-4" aria-hidden />
            </a>
          </div>
        </div>
      </div>
    </motion.article>
  );
}

/** Counts up once the card is visible; final value immediately under reduced motion. */
function Score({ value, delay }: { value: number; delay: number }) {
  const ref = useRef<HTMLSpanElement>(null);
  const inView = useInView(ref, { once: true });
  const reduce = useReducedMotion();
  const [shown, setShown] = useState(reduce ? value : 0);

  useEffect(() => {
    if (!inView || reduce) return;
    const t = setTimeout(() => setShown(value), delay * 1000);
    return () => clearTimeout(t);
  }, [inView, reduce, value, delay]);

  return (
    <span ref={ref} className="font-display text-xl leading-none text-caramel-ink tabular-nums">
      <span className="sr-only">{value}% match</span>
      <span aria-hidden>
        <NumberFlow value={shown} suffix="%" />
      </span>
    </span>
  );
}
