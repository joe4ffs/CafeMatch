"use client";

import { useQuery } from "@tanstack/react-query";

import { fetchNearbyCafes } from "@/lib/api";
import type { Coordinates } from "@/types/cafe";

export function useNearbyCafes(coords: Coordinates | null, radiusMeters: number) {
  return useQuery({
    // Round to ~100 m so tiny GPS jitter doesn't trigger new (billed) searches.
    queryKey: ["cafes", "nearby", coords && round(coords.lat), coords && round(coords.lng), radiusMeters],
    queryFn: () => fetchNearbyCafes(coords!, radiusMeters),
    enabled: coords != null,
    staleTime: 5 * 60_000,
  });
}

const round = (n: number) => Math.round(n * 1000) / 1000;
