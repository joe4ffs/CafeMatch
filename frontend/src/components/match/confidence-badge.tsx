import { cn } from "@/lib/utils";
import type { ConfidenceLevel } from "@/types/recommendation";

const COPY: Record<ConfidenceLevel, { label: string; dot: string }> = {
  HIGH: { label: "High confidence", dot: "bg-emerald-600" },
  MEDIUM: { label: "Medium confidence", dot: "bg-amber-500" },
  LOW: { label: "Low confidence", dot: "bg-orange-600" },
  UNKNOWN: { label: "Little data yet", dot: "bg-muted-foreground/50" },
};

/** How much real evidence stands behind a match. Colour is paired with text, never alone. */
export function ConfidenceBadge({
  level,
  signals,
  className,
}: {
  level: ConfidenceLevel;
  signals: number;
  className?: string;
}) {
  const { label, dot } = COPY[level];
  return (
    <span
      className={cn("inline-flex items-center gap-2 text-xs text-muted-foreground", className)}
      title="Relevant evidence: listing facts, recent review mentions, price, rating and opening status."
    >
      <span className={cn("size-2 shrink-0 rounded-full", dot)} aria-hidden />
      <span>
        <span className="font-medium text-foreground">{label}</span> · {signals} relevant signal{signals === 1 ? "" : "s"}
      </span>
    </span>
  );
}
