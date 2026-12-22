"use client";

import { motion } from "framer-motion";
import { Check, CircleHelp, X } from "lucide-react";

import { cn } from "@/lib/utils";
import type { IntelligenceItem } from "@/types/cafe";

const EASE = [0.22, 1, 0.36, 1] as const;

export type PanelTone = "card" | "latte" | "night" | "caramel";

const TONES: Record<PanelTone, string> = {
  card: "border bg-card",
  latte: "border border-transparent bg-secondary",
  night: "border border-night-2 bg-night text-night-foreground",
  caramel: "border border-caramel/30 bg-[color-mix(in_oklab,var(--caramel)_12%,var(--card))]",
};

/**
 * One tinted information panel. Panels rise in one after another as they enter the
 * viewport and lift slightly on hover; the tint says what kind of information it holds.
 */
export function Panel({
  id,
  title,
  eyebrow,
  tone = "card",
  index = 0,
  className,
  children,
}: {
  id?: string;
  title: string;
  eyebrow?: string;
  tone?: PanelTone;
  index?: number;
  className?: string;
  children: React.ReactNode;
}) {
  const onNight = tone === "night";
  return (
    <motion.section
      id={id}
      aria-labelledby={id ? `${id}-title` : undefined}
      initial={{ opacity: 0, y: 28 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, margin: "-6% 0px" }}
      transition={{ duration: 0.65, delay: (index % 2) * 0.1, ease: EASE }}
      className={cn(
        "group relative flex scroll-mt-32 flex-col overflow-hidden rounded-lg p-6 shadow-rest transition-[box-shadow,transform] duration-300 ease-brew hover:-translate-y-0.5 hover:shadow-lift sm:p-7",
        TONES[tone],
        className,
      )}
    >
      {/* A short caramel accent draws in along the top edge when the panel appears. */}
      <motion.span
        aria-hidden
        className="absolute top-0 left-6 h-0.5 w-12 origin-left rounded-full bg-caramel sm:left-7"
        initial={{ scaleX: 0 }}
        whileInView={{ scaleX: 1 }}
        viewport={{ once: true }}
        transition={{
          duration: 0.6,
          delay: 0.25 + (index % 2) * 0.1,
          ease: EASE,
        }}
      />
      {eyebrow && (
        <p
          className={cn(
            "text-[11px] font-medium tracking-[0.16em] uppercase",
            onNight ? "text-night-muted" : "text-muted-foreground",
          )}
        >
          {eyebrow}
        </p>
      )}
      <h2 id={id ? `${id}-title` : undefined} className={cn("font-display text-2xl", eyebrow && "mt-1")}>
        {title}
      </h2>
      <div className="mt-5 flex flex-1 flex-col">{children}</div>
    </motion.section>
  );
}

const CONFIDENCE: Record<IntelligenceItem["confidence"], string> = {
  HIGH: "High confidence",
  MEDIUM: "Medium confidence",
  LOW: "Low confidence",
  UNKNOWN: "No evidence yet",
};

/** Quality scores as bars that fill once in view; unknown ones stay visibly empty. */
export function QualityBars({ items }: { items: IntelligenceItem[] }) {
  return (
    <ul className="space-y-4">
      {items.map((q, i) => {
        const known = q.score != null;
        return (
          <li key={q.key}>
            <div className="flex items-baseline justify-between gap-3">
              <span className="text-sm font-medium">{q.label}</span>
              <span className={cn("text-sm tabular-nums", known ? "text-foreground" : "text-muted-foreground")}>
                {known ? `${q.score}/10` : "Unknown"}
              </span>
            </div>
            <div
              className={cn(
                "mt-2 h-2 overflow-hidden rounded-full",
                known ? "bg-muted" : "bg-[repeating-linear-gradient(90deg,var(--muted)_0_6px,transparent_6px_10px)]",
              )}
              aria-hidden
            >
              {known && (
                <motion.div
                  className={cn(
                    "h-full w-full origin-left rounded-full",
                    q.score! >= 7 ? "bg-emerald-600" : q.score! >= 4 ? "bg-caramel" : "bg-destructive/80",
                  )}
                  initial={{ scaleX: 0 }}
                  whileInView={{ scaleX: q.score! / 10 }}
                  viewport={{ once: true }}
                  transition={{
                    duration: 0.8,
                    delay: 0.15 + i * 0.07,
                    ease: EASE,
                  }}
                />
              )}
            </div>
            <p className="mt-1.5 text-xs text-muted-foreground">
              <span className="sr-only">
                {q.label}: {known ? `${q.score} out of 10` : "unknown"}.{" "}
              </span>
              {CONFIDENCE[q.confidence]}
              {q.basis && <> · {q.basis}</>}
            </p>
          </li>
        );
      })}
    </ul>
  );
}

export interface FacilityTile {
  key: string;
  label: string;
  /** true / false / null = unknown */
  value: boolean | null;
  /** e.g. "Likely", "Confirmed" */
  status: string;
  source: string | null;
}

/** Facilities as small status tiles; unknown is shown as unknown, never as "no". */
export function FacilityTiles({ tiles }: { tiles: FacilityTile[] }) {
  return (
    <ul className="grid gap-2.5 sm:grid-cols-2">
      {tiles.map((t, i) => (
        <motion.li
          key={t.key}
          initial={{ opacity: 0, y: 8 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          transition={{ duration: 0.4, delay: 0.1 + i * 0.04, ease: EASE }}
          className={cn(
            "flex items-start gap-3 rounded-md border bg-card/80 px-3.5 py-3",
            t.value === true && "border-emerald-600/20",
            t.value === null && "border-dashed",
          )}
        >
          <span
            className={cn(
              "mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full",
              t.value === true && "bg-emerald-600/12 text-emerald-700",
              t.value === false && "bg-destructive/10 text-destructive",
              t.value === null && "bg-muted text-muted-foreground",
            )}
            aria-hidden
          >
            {t.value === true ? (
              <Check className="size-3.5" />
            ) : t.value === false ? (
              <X className="size-3.5" />
            ) : (
              <CircleHelp className="size-3.5" />
            )}
          </span>
          <div className="min-w-0">
            <p className="text-sm font-medium">
              {t.label}
              <span className="sr-only">: {t.status}</span>
            </p>
            <p className="truncate text-xs text-muted-foreground" title={t.source ?? undefined}>
              {t.status}
              {t.source && <> · {t.source}</>}
            </p>
          </div>
        </motion.li>
      ))}
    </ul>
  );
}

/** Weekly hours on the espresso panel; today glows caramel. */
export function HoursList({ lines }: { lines: string[] }) {
  if (lines.length === 0) return <p className="text-night-muted">Opening hours aren&apos;t listed for this café.</p>;
  const today = new Date().toLocaleDateString("en-US", { weekday: "long" });
  return (
    <>
      <ul className="mb-6 text-sm">
        {lines.map((line, i) => {
          const [day, ...rest] = line.split(": ");
          const isToday = day === today;
          return (
            <motion.li
              key={line}
              initial={{ opacity: 0, x: -8 }}
              whileInView={{ opacity: 1, x: 0 }}
              viewport={{ once: true }}
              transition={{ duration: 0.4, delay: 0.1 + i * 0.05, ease: EASE }}
              className={cn(
                "flex items-center justify-between gap-4 rounded-md px-3 py-2",
                isToday ? "bg-caramel text-night" : "text-night-muted",
              )}
            >
              <span className={cn(isToday && "font-medium")}>
                {day}
                {isToday && <span className="ml-2 text-xs opacity-80">Today</span>}
              </span>
              <span className={cn("text-right tabular-nums", isToday ? "font-medium" : "text-night-foreground/85")}>
                {rest.join(": ")}
              </span>
            </motion.li>
          );
        })}
      </ul>
      <p className="mt-auto border-t border-night-foreground/10 pt-4 text-xs text-night-muted">
        From the Google listing. Holiday hours can differ, so call ahead on special days.
      </p>
    </>
  );
}
