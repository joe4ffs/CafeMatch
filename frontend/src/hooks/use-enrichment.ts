"use client";

import { useQuery } from "@tanstack/react-query";

import { loadEnrichment } from "@/lib/enrichment-batcher";

const POLL_MS = 1500;
const MAX_POLLS = 20;

/**
 * Logo, photos, official menu and socials found in the background; polls briefly while the crawl runs.
 * Calls from many cards at once are batched into one request.
 */
export function useEnrichment(placeId: string | null | undefined) {
  return useQuery({
    queryKey: ["enrichment", placeId],
    queryFn: () => loadEnrichment(placeId!),
    enabled: Boolean(placeId),
    staleTime: 60_000,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      const waiting = status === "PENDING" || status === "NOT_STARTED";
      return waiting && query.state.dataUpdateCount < MAX_POLLS ? POLL_MS : false;
    },
  });
}
