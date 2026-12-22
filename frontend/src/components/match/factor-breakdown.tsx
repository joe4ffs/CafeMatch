"use client";

import { motion } from "framer-motion";

import { cn } from "@/lib/utils";
import type { Factor } from "@/types/recommendation";

const EASE = [0.22, 1, 0.36, 1] as const;

/**
 * What the match score is made of: each factor's fit, its share of the total,
 * and the evidence behind it. Neutral (no evidence) is shown as such, not as a fit.
 */
export function FactorBreakdown({ factors, delay = 0 }: { factors: Factor[]; delay?: number }) {
  return (
    <div>
      <div className="grid grid-cols-[1fr_auto] gap-x-4 text-[11px] tracking-[0.14em] text-muted-foreground uppercase">
        <span>Factor · evidence</span>
        <span>Fit</span>
      </div>
      <ul className="mt-2 divide-y divide-dashed">
        {factors.map((f, i) => {
          const noEvidence = f.detail === "No evidence yet" || f.detail === "No direct evidence yet";
          return (
            <li key={f.key} className="grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-1.5 py-2.5">
              <div className="min-w-0">
                <p className="flex items-baseline gap-2 text-sm">
                  <span className="font-medium">{f.label}</span>
                  <span className="text-xs text-muted-foreground tabular-nums">weight {f.weight}%</span>
                </p>
                <p className={cn("truncate text-xs", f.concern ? "text-destructive" : "text-muted-foreground")} title={f.detail}>
                  {f.concern ?? f.detail}
                </p>
              </div>
              <span className={cn("text-sm font-medium tabular-nums", noEvidence && "text-muted-foreground")}>
                {noEvidence ? "—" : `${f.score}%`}
              </span>
              <div className="col-span-2 h-1 overflow-hidden rounded-full bg-muted" aria-hidden>
                <motion.div
                  className={cn(
                    "h-full w-full origin-left rounded-full",
                    noEvidence
                      ? "bg-muted-foreground/25"
                      : f.score >= 70
                        ? "bg-emerald-600"
                        : f.score >= 45
                          ? "bg-caramel"
                          : "bg-destructive",
                  )}
                  initial={{ scaleX: 0 }}
                  animate={{ scaleX: (noEvidence ? 50 : f.score) / 100 }}
                  transition={{ duration: 0.7, delay: delay + i * 0.06, ease: EASE }}
                />
              </div>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
