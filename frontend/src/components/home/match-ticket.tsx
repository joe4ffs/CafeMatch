"use client";

import NumberFlow from "@number-flow/react";
import { motion, useReducedMotion } from "framer-motion";
import { Check, MapPin } from "lucide-react";
import { useEffect, useState } from "react";

const EASE = [0.22, 1, 0.36, 1] as const;

const CHIPS = ["Tired", "Quiet", "Study", "Up to ৳500", "Within 2 km"];
const REASONS = [
  "450 m away",
  "Typical spend ৳200–450 fits your budget",
  "2 of 3 recent reviews mention it's quiet",
];

/**
 * The hero's product demo: a sentence becomes preferences, then an explained match.
 * Clearly labelled as an example; it never names a real café.
 */
export function MatchTicket() {
  const reduce = useReducedMotion();
  const [score, setScore] = useState(reduce ? 92 : 0);

  useEffect(() => {
    if (reduce) return;
    // Count up once the ticket has landed (matches the reveal timing below).
    const t = setTimeout(() => setScore(92), 1500);
    return () => clearTimeout(t);
  }, [reduce]);

  return (
    <div className="relative mx-auto w-full max-w-md" aria-label="Example of a CafeMatch recommendation" role="img">
      {/* The request, as the person typed it */}
      <motion.p
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.6, delay: 0.5, ease: EASE }}
        className="mb-3 ml-auto w-fit max-w-[88%] rounded-lg rounded-br-sm bg-night-foreground/10 px-4 py-3 text-sm leading-relaxed text-night-foreground ring-1 ring-night-foreground/10"
      >
        &ldquo;I&apos;m tired and want somewhere quiet to study. Around 500 taka, not too far.&rdquo;
      </motion.p>

      {/* What CafeMatch understood */}
      <div className="mb-4 flex flex-wrap justify-end gap-1.5">
        {CHIPS.map((chip, i) => (
          <motion.span
            key={chip}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.4, delay: 0.9 + i * 0.06, ease: EASE }}
            className="rounded-full border border-caramel/40 px-2.5 py-1 text-xs text-caramel"
          >
            {chip}
          </motion.span>
        ))}
      </div>

      {/* The match ticket: the single elevated element on the page */}
      <motion.div
        initial={{ opacity: 0, y: 24, rotate: -1.5 }}
        animate={{ opacity: 1, y: 0, rotate: -1 }}
        transition={{ duration: 0.8, delay: 1.2, ease: EASE }}
        className="relative rounded-lg bg-card text-card-foreground shadow-[0_30px_60px_-20px_rgba(201,138,58,0.35),0_18px_36px_-18px_rgba(0,0,0,0.6)]"
      >
        <div className="flex items-start justify-between gap-4 p-5">
          <div className="min-w-0">
            <p className="text-[11px] font-medium tracking-[0.14em] text-muted-foreground uppercase">
              Your match · example
            </p>
            <p className="mt-1 font-display text-2xl leading-tight">A quiet corner café</p>
            <p className="mt-1 flex items-center gap-1 text-sm text-muted-foreground">
              <MapPin className="size-3.5" aria-hidden />
              450 m · open now
            </p>
          </div>
          <div className="flex shrink-0 flex-col items-end">
            <span className="font-display text-4xl leading-none text-caramel-ink tabular-nums">
              <NumberFlow value={score} suffix="%" />
            </span>
            <span className="mt-1 text-[11px] tracking-[0.14em] text-muted-foreground uppercase">match</span>
          </div>
        </div>

        {/* Receipt tear line */}
        <div className="mx-5 border-t border-dashed border-border" aria-hidden />

        <div className="p-5">
          <p className="text-sm font-medium">Why this café?</p>
          <ul className="mt-2 space-y-1.5 text-sm">
            {REASONS.map((r, i) => (
              <motion.li
                key={r}
                initial={{ opacity: 0, x: -6 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ duration: 0.45, delay: 1.7 + i * 0.12, ease: EASE }}
                className="flex gap-2"
              >
                <Check className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
                {r}
              </motion.li>
            ))}
          </ul>
        </div>
      </motion.div>
    </div>
  );
}
