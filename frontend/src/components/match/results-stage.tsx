"use client";

import NumberFlow from "@number-flow/react";
import { motion, useInView, useReducedMotion } from "framer-motion";
import {
  ArrowLeft,
  ArrowUpRight,
  Check,
  CircleHelp,
  Footprints,
  Info,
  Navigation,
  RotateCcw,
  Scale,
  Star,
  TriangleAlert,
} from "lucide-react";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";

import { CafeVisual } from "@/components/cafe/cafe-visual";
import { DataAttribution } from "@/components/cafe/data-attribution";
import { FavoriteButton } from "@/components/cafe/favorite-button";
import { formatDistance, formatPrice } from "@/lib/format";
import { cafeHref, directionsUrl } from "@/lib/links";
import { cn } from "@/lib/utils";
import type { Coordinates } from "@/types/cafe";
import type { Alternative, Recommendation, RecommendationResponse, WhyNot } from "@/types/recommendation";

import { ConfidenceBadge } from "./confidence-badge";
import { FactorBreakdown } from "./factor-breakdown";
import { RecommendationCard } from "./recommendation-card";

const EASE = [0.22, 1, 0.36, 1] as const;

interface Props {
  result: RecommendationResponse;
  understood: { label: string; value: string }[];
  coords: Coordinates;
  onAdjust: () => void;
}

export function ResultsStage({ result, understood, coords, onAdjust }: Props) {
  // Set when the user named an area or café; results then come from there, not from around them.
  const where = understood.find((l) => l.label === "Where")?.value;
  const [top, ...rest] = result.recommendations;
  const excluded = Object.entries(result.excluded).map(([reason, n]) => `${n} ${reason}`);
  const count = result.recommendations.length;

  return (
    <div className="mx-auto w-full max-w-5xl px-4 pt-8 pb-24 sm:px-6 sm:pt-12">
      <button
        type="button"
        onClick={onAdjust}
        className="-ml-1 inline-flex cursor-pointer items-center gap-2 rounded-md px-1 py-1 text-sm text-muted-foreground transition-colors hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
      >
        <ArrowLeft className="size-4" aria-hidden />
        Adjust what you asked for
      </button>

      <header className="mt-8">
        <motion.p
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          transition={{ duration: 0.5, ease: EASE }}
          className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase"
        >
          Your CafeMatches
        </motion.p>
        <motion.h1
          id="stage-heading"
          tabIndex={-1}
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.7, ease: EASE }}
          className="mt-3 font-display text-4xl leading-[1.05] tracking-[-0.015em] text-balance outline-none sm:text-5xl"
        >
          {count === 0 ? (
            <>Nothing fits everything, yet.</>
          ) : count === 1 ? (
            <>
              One café fits <em className="text-caramel-ink">right now</em>.
            </>
          ) : (
            <>
              {count} cafés fit how you feel <em className="text-caramel-ink">right now</em>.
            </>
          )}
        </motion.h1>

        <motion.dl
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, delay: 0.15, ease: EASE }}
          className="mt-6 flex flex-wrap gap-x-6 gap-y-2 text-sm"
        >
          {understood.map((l) => (
            <div key={l.label} className="flex gap-1.5">
              <dt className="text-muted-foreground">{l.label}</dt>
              <dd className="font-medium">{l.value}</dd>
            </div>
          ))}
        </motion.dl>
        {result.priorities && (
          <p className="mt-4 flex max-w-3xl gap-2 text-sm text-muted-foreground">
            <Scale className="mt-0.5 size-4 shrink-0 text-caramel-ink" aria-hidden />
            {result.priorities}
          </p>
        )}
        <p className="mt-3 text-xs text-muted-foreground">
          Checked {result.candidatesFound} {where ? "" : "nearby "}café{result.candidatesFound === 1 ? "" : "s"}
          {where && <> for {where}</>}
          {excluded.length > 0 && <> · left out {excluded.join(", ")}</>}
        </p>
      </header>

      {count === 0 ? (
        <div className="mt-14 rounded-lg border border-dashed p-10 text-center">
          <p className="font-display text-2xl">No café matched all of that.</p>
          <p className="mx-auto mt-2 max-w-md text-muted-foreground">
            Try a wider distance, a higher budget, or turn some must-haves into nice-to-haves. We&apos;d rather show
            nothing than a bad match.
          </p>
          <button
            type="button"
            onClick={onAdjust}
            className="mt-6 inline-flex h-11 cursor-pointer items-center gap-2 rounded-md bg-primary px-5 text-primary-foreground transition-colors hover:bg-primary/90 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
          >
            <RotateCcw className="size-4" aria-hidden />
            Adjust and try again
          </button>
        </div>
      ) : (
        <>
          <FeaturedMatch rec={top} coords={coords} />
          {result.whyNot && <WhyNotCallout whyNot={result.whyNot} coords={coords} />}
          {result.alternatives.length > 0 && <Alternatives items={result.alternatives} coords={coords} />}
          {rest.length > 0 && (
            <section aria-labelledby="more-heading" className="mt-16">
              <h2 id="more-heading" className="text-xs font-medium tracking-[0.14em] text-muted-foreground uppercase">
                Also a good fit <span className="tabular-nums">· {rest.length} more</span>
              </h2>
              <div className="mt-5 grid gap-5 md:grid-cols-2 xl:grid-cols-3">
                {rest.map((rec, i) => (
                  <RecommendationCard key={rec.cafe.id} rec={rec} rank={i + 2} coords={coords} delay={(i % 3) * 0.08} />
                ))}
              </div>
            </section>
          )}
        </>
      )}

      <div className="mt-14 space-y-1 text-xs text-muted-foreground">
        {result.notes.map((n) => (
          <p key={n}>{n}</p>
        ))}
        <DataAttribution />
      </div>
    </div>
  );
}

/** Counts up to the score once visible (final value immediately under reduced motion). */
function Score({ value, delay, className }: { value: number; delay: number; className?: string }) {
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
    <span ref={ref} className={cn("font-display tabular-nums", className)}>
      <span className="sr-only">{value}% match</span>
      <span aria-hidden>
        <NumberFlow value={shown} suffix="%" />
      </span>
    </span>
  );
}

function Meta({ rec }: { rec: Recommendation }) {
  const { cafe } = rec;
  const parts = [
    formatDistance(cafe.distanceMeters),
    formatPrice(cafe),
    cafe.openNow == null ? null : cafe.openNow ? "Open now" : "Closed",
  ].filter(Boolean);
  return (
    <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground">
      {cafe.rating != null && (
        <span className="flex items-center gap-1 text-foreground">
          <Star className="size-3.5 fill-caramel text-caramel" aria-hidden />
          {cafe.rating.toFixed(1)}
        </span>
      )}
      {parts.map((p) => (
        <span key={p}>{p}</span>
      ))}
      {rec.walkMinutes != null && (
        <span className="flex items-center gap-1">
          <Footprints className="size-3.5" aria-hidden />~{rec.walkMinutes} min walk
        </span>
      )}
    </p>
  );
}

function FeaturedMatch({ rec, coords }: { rec: Recommendation; coords: Coordinates }) {
  const { cafe } = rec;
  const href = cafeHref(cafe.id, coords);

  return (
    <article aria-labelledby="best-match" className="mt-12 overflow-hidden rounded-lg border bg-card shadow-float">
      <div className="grid md:grid-cols-12">
        <motion.div
          initial={{ clipPath: "inset(0 0 100% 0)" }}
          animate={{ clipPath: "inset(0 0 0% 0)" }}
          transition={{ duration: 0.9, delay: 0.25, ease: EASE }}
          className="md:col-span-5"
        >
          <CafeVisual
            photo={cafe.photo}
            name={cafe.name}
            placeId={cafe.id}
            kind={cafe.primaryType}
            className="aspect-[4/3] size-full md:aspect-auto md:min-h-[22rem]"
          />
        </motion.div>

        <div className="flex flex-col p-6 sm:p-8 md:col-span-7">
          <div className="flex items-start justify-between gap-6">
            <motion.div
              initial={{ opacity: 0, y: 12 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.6, delay: 0.55, ease: EASE }}
              className="min-w-0"
            >
              <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">Best match</p>
              <h2 id="best-match" className="mt-2 font-display text-3xl leading-tight sm:text-4xl">
                <Link
                  href={href}
                  className="hover:underline hover:decoration-caramel hover:decoration-2 hover:underline-offset-4"
                >
                  {cafe.name ?? "Unnamed café"}
                </Link>
              </h2>
              <div className="mt-2">
                <Meta rec={rec} />
              </div>
            </motion.div>
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              transition={{ duration: 0.5, delay: 0.8, ease: EASE }}
              className="shrink-0 text-right"
            >
              <Score value={rec.matchScore} delay={0.9} className="text-5xl leading-none text-caramel-ink sm:text-6xl" />
              <p className="mt-1 text-[11px] tracking-[0.14em] text-muted-foreground uppercase">match</p>
            </motion.div>
          </div>

          <motion.dl
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 1.0, ease: EASE }}
            className="mt-6 grid gap-3 border-t border-dashed pt-5 text-sm sm:grid-cols-2"
          >
            {rec.strongest && (
              <div>
                <dt className="text-xs text-muted-foreground">Strongest fit</dt>
                <dd className="mt-0.5 flex items-center gap-1.5 font-medium">
                  <Check className="size-4 text-emerald-700" aria-hidden />
                  {rec.strongest}
                </dd>
              </div>
            )}
            <div>
              <dt className="text-xs text-muted-foreground">Main drawback</dt>
              <dd className="mt-0.5 flex items-center gap-1.5 font-medium">
                {rec.drawback ? (
                  <>
                    <TriangleAlert className="size-4 shrink-0 text-amber-600" aria-hidden />
                    {rec.drawback}
                  </>
                ) : (
                  <span className="text-muted-foreground">None found</span>
                )}
              </dd>
            </div>
          </motion.dl>

          <motion.div
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 1.5, ease: EASE }}
            className="mt-auto flex flex-wrap items-center gap-3 pt-8"
          >
            <a
              href={directionsUrl(cafe)}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex h-11 items-center gap-2 rounded-md bg-primary px-5 font-medium text-primary-foreground transition-colors hover:bg-primary/90 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
            >
              <Navigation className="size-4" aria-hidden />
              Get directions
            </a>
            <Link
              href={href}
              className="inline-flex h-11 items-center gap-2 rounded-md border px-5 transition-colors hover:border-foreground/30 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
            >
              View café
            </Link>
            <FavoriteButton placeId={cafe.id} className="size-11" />
          </motion.div>
        </div>
      </div>

      {/* Why + how the score is made, full width */}
      <div className="grid gap-8 border-t p-6 sm:p-8 md:grid-cols-2 md:gap-10">
        <div>
          <h3 className="text-sm font-medium">Why this café?</h3>
          <ul className="mt-3 space-y-2.5">
            {rec.reasons.map((r, i) => (
              <motion.li
                key={r}
                initial={{ opacity: 0, x: -8 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ duration: 0.5, delay: 1.1 + i * 0.12, ease: EASE }}
                className="flex gap-3 text-sm"
              >
                <Check className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
                {r}
              </motion.li>
            ))}
            {rec.caveats.map((c, i) => (
              <motion.li
                key={c}
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ duration: 0.5, delay: 1.1 + (rec.reasons.length + i) * 0.12, ease: EASE }}
                className="flex gap-3 text-sm text-muted-foreground"
              >
                <Info className="mt-0.5 size-4 shrink-0" aria-hidden />
                {c}
              </motion.li>
            ))}
          </ul>
          <ConfidenceBadge level={rec.confidence.level} signals={rec.confidence.signals} className="mt-6" />
        </div>
        <div>
          <h3 className="mb-3 text-sm font-medium">How the {rec.matchScore}% is made</h3>
          <FactorBreakdown factors={rec.factors} delay={1.2} />
        </div>
      </div>
    </article>
  );
}

function WhyNotCallout({ whyNot, coords }: { whyNot: WhyNot; coords: Coordinates }) {
  return (
    <motion.aside
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.6, delay: 1.6, ease: EASE }}
      aria-labelledby="why-not"
      className="mt-6 flex gap-4 rounded-lg border border-dashed bg-secondary/40 p-5 sm:p-6"
    >
      <CircleHelp className="mt-0.5 size-5 shrink-0 text-caramel-ink" aria-hidden />
      <div>
        <h2 id="why-not" className="font-medium">
          Why isn&apos;t{" "}
          <Link href={cafeHref(whyNot.cafeId, coords)} className="underline decoration-caramel/60 underline-offset-4 hover:decoration-caramel">
            {whyNot.cafeName}
          </Link>{" "}
          first?
        </h2>
        <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">{whyNot.text}</p>
      </div>
    </motion.aside>
  );
}

function Alternatives({ items, coords }: { items: Alternative[]; coords: Coordinates }) {
  return (
    <section aria-labelledby="alt-heading" className="mt-16">
      <h2 id="alt-heading" className="text-xs font-medium tracking-[0.14em] text-muted-foreground uppercase">
        Other ways to go
      </h2>
      <ul className="mt-4 divide-y border-y">
        {items.map((a, i) => (
          <motion.li
            key={a.kind}
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, delay: 1.7 + i * 0.08, ease: EASE }}
            className="group relative grid grid-cols-[1fr_auto] items-center gap-4 py-5 sm:grid-cols-[13rem_1fr_auto]"
          >
            <p className="text-sm font-medium text-caramel-ink sm:col-auto">{a.label}</p>
            <div className="col-span-2 min-w-0 sm:col-span-1">
              <Link
                href={cafeHref(a.match.cafe.id, coords)}
                className="font-display text-xl after:absolute after:inset-0 hover:underline hover:decoration-caramel hover:underline-offset-4"
              >
                {a.match.cafe.name}
              </Link>
              <p className="mt-0.5 text-sm text-muted-foreground">{a.reason}</p>
            </div>
            <div className="col-start-2 row-start-1 flex items-center gap-3 sm:col-start-auto sm:row-start-auto">
              <span className="font-display text-2xl tabular-nums">{a.match.matchScore}%</span>
              <ArrowUpRight
                className="size-5 text-muted-foreground transition-transform duration-200 group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:text-caramel-ink"
                aria-hidden
              />
            </div>
          </motion.li>
        ))}
      </ul>
    </section>
  );
}
