"use client";

import { FlaskConical } from "lucide-react";

import { useAppConfig } from "@/hooks/use-app-config";

/**
 * Shown while the backend serves fictional cafés, so they're never mistaken for real places.
 * Lives in the fixed-height header: it can't cover content or shift the layout when it appears.
 */
export function DemoBadge() {
  const config = useAppConfig();
  if (config.data?.placesProvider !== "demo") return null;
  return (
    <span
      role="note"
      title="Demo mode: sample cafés, not real places"
      className="inline-flex items-center gap-1.5 rounded-full border border-amber-300/80 bg-amber-100/80 px-2.5 py-0.5 text-[11px] font-medium text-amber-950"
    >
      <FlaskConical className="size-3 shrink-0" aria-hidden />
      Demo<span className="hidden sm:inline"> · sample cafés</span>
    </span>
  );
}
