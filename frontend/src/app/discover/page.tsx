"use client";

import { ArrowRight, Coffee, LocateFixed, RefreshCw, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useState } from "react";

import { CafeRow, CafeRowSkeleton } from "@/components/cafe/cafe-row";
import { DataAttribution } from "@/components/cafe/data-attribution";
import { PageState, primaryButton, secondaryButton } from "@/components/cafe/page-state";
import { LocationControl } from "@/components/location/location-control";
import { ChipGroup } from "@/components/recommendation/chip-group";
import { useGeolocation } from "@/hooks/use-geolocation";
import { useNearbyCafes } from "@/hooks/use-nearby-cafes";
import type { Option } from "@/lib/preferences";
import { cn } from "@/lib/utils";

const RADII: Option<string>[] = [
  { value: "1000", label: "1 km" },
  { value: "2000", label: "2 km" },
  { value: "5000", label: "5 km" },
];

export default function DiscoverPage() {
  const [radius, setRadius] = useState(2000);
  const { state: location, retry: relocate, choosePlace } = useGeolocation();
  const coords = location.status === "ready" ? location.coords : null;
  const place = location.status === "ready" ? location.place : null;
  const cafes = useNearbyCafes(coords, radius);
  const loading = location.status === "locating" || (coords != null && !cafes.data && !cafes.isError);

  return (
    <div className="mx-auto w-full max-w-5xl px-4 pt-12 pb-24 sm:px-6 sm:pt-16">
      <header className="flex flex-col gap-6 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">Nearby</p>
          <h1 className="mt-3 font-display text-4xl leading-[1.05] tracking-[-0.015em] sm:text-5xl">
            Cafés <em className="text-caramel-ink">around {place ? place.name : "you"}</em>.
          </h1>
          <p className="mt-3 max-w-md text-muted-foreground">
            Closest first. Want the best fit instead of the closest?{" "}
            <Link
              href="/match"
              className="text-foreground underline decoration-caramel/60 underline-offset-4 hover:decoration-caramel"
            >
              Find my café
            </Link>
          </p>
          <LocationControl location={location} onRetry={relocate} onChoosePlace={choosePlace} className="mt-5" />
        </div>
        <div className="flex items-center gap-3">
          <ChipGroup
            hideLabel
            label="Search radius"
            options={RADII}
            value={String(radius)}
            onChange={(v) => v && setRadius(Number(v))}
          />
          <button
            type="button"
            aria-label="Refresh"
            disabled={!coords || cafes.isFetching}
            onClick={() => cafes.refetch()}
            className="inline-flex size-10 cursor-pointer items-center justify-center rounded-full border bg-card text-muted-foreground transition-colors hover:border-foreground/30 hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50"
          >
            <RefreshCw className={cn("size-4", cafes.isFetching && "animate-spin")} aria-hidden />
          </button>
        </div>
      </header>

      <div className="mt-10" aria-busy={loading}>
        {location.status === "error" ? (
          <PageState
            icon={LocateFixed}
            title="Where should we look?"
          >
            Share your location or search for a place above, and we&apos;ll list the cafés around it.
          </PageState>
        ) : cafes.isError ? (
          <PageState
            icon={TriangleAlert}
            title="Couldn't load cafés"
            tone="problem"
            action={
              <button type="button" onClick={() => cafes.refetch()} className={primaryButton}>
                Try again
              </button>
            }
          >
            {cafes.error.message}
          </PageState>
        ) : loading ? (
          <ol className="border-t">
            {Array.from({ length: 5 }, (_, i) => (
              <CafeRowSkeleton key={i} />
            ))}
          </ol>
        ) : cafes.data && cafes.data.length === 0 ? (
          <PageState
            icon={Coffee}
            title={`No cafés within ${radius / 1000} km`}
            action={
              radius < 5000 ? (
                <button type="button" onClick={() => setRadius(5000)} className={secondaryButton}>
                  Search within 5 km
                  <ArrowRight className="size-4" aria-hidden />
                </button>
              ) : undefined
            }
          >
            Try a wider radius, or check back later as new places are added.
          </PageState>
        ) : cafes.data ? (
          <>
            <p className="mb-2 text-xs text-muted-foreground">
              {cafes.data.length} café{cafes.data.length === 1 ? "" : "s"} within {radius / 1000} km
            </p>
            <ol className="border-t">
              {cafes.data.map((cafe, i) => (
                <CafeRow key={cafe.id} cafe={cafe} index={i} userCoords={coords} />
              ))}
            </ol>
            <DataAttribution className="mt-8" />
          </>
        ) : null}
      </div>
    </div>
  );
}
