"use client";

import { motion } from "framer-motion";

import type { IntelligenceItem } from "@/types/cafe";

/** Confirmed / likely / unknown at a glance; the segments grow in once when shown. */
export function TrustSummary({ items }: { items: IntelligenceItem[] }) {
  const confirmed = items.filter((i) => i.confidence === "HIGH" || i.confidence === "MEDIUM").length;
  const likely = items.filter((i) => i.confidence === "LOW").length;
  const unknown = items.length - confirmed - likely;
  const share = (n: number) => n / items.length;

  return (
    <div>
      <p className="font-display text-xl leading-snug">
        We can back up <span className="text-emerald-700">{confirmed}</span> of {items.length} things about this café.
      </p>
      <div
        className="mt-5 flex h-3 gap-0.5 overflow-hidden rounded-full bg-card"
        role="img"
        aria-label={`${confirmed} confirmed, ${likely} likely, ${unknown} unknown`}
      >
        {[
          { n: confirmed, cls: "bg-emerald-600" },
          { n: likely, cls: "bg-caramel" },
        ].map((seg, i) =>
          seg.n > 0 ? (
            <motion.span
              key={i}
              className={`h-full origin-left ${seg.cls}`}
              style={{ width: `${share(seg.n) * 100}%` }}
              initial={{ scaleX: 0 }}
              whileInView={{ scaleX: 1 }}
              viewport={{ once: true }}
              transition={{ duration: 0.7, delay: 0.1 + i * 0.15, ease: [0.22, 1, 0.36, 1] }}
            />
          ) : null,
        )}
      </div>
      <dl className="mt-3 flex flex-wrap gap-x-5 gap-y-1 text-sm">
        <Legend dot="bg-emerald-600" label="Confirmed" value={confirmed} />
        <Legend dot="bg-caramel" label="Likely" value={likely} />
        <Legend dot="bg-muted-foreground/30" label="Unknown" value={unknown} />
      </dl>
      <p className="mt-3 text-xs text-muted-foreground">
        Unknown means we have no evidence yet, not that the café lacks it.
      </p>
    </div>
  );
}

function Legend({ dot, label, value }: { dot: string; label: string; value: number }) {
  return (
    <div className="flex items-center gap-2">
      <span className={`size-2 rounded-full ${dot}`} aria-hidden />
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="font-medium tabular-nums">{value}</dd>
    </div>
  );
}
