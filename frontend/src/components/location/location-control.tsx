"use client";

import { LocateFixed, MapPin } from "lucide-react";

import type { ChosenPlace, GeolocationState } from "@/hooks/use-geolocation";
import { cn } from "@/lib/utils";

import { LocationSearch } from "./location-search";

interface Props {
  location: GeolocationState;
  onRetry: () => void;
  onChoosePlace: (place: ChosenPlace) => void;
  className?: string;
}

/**
 * Where we're searching from (one status line) above an always-visible place search.
 * Same height in every state, so nothing below jumps when GPS answers or fails.
 */
export function LocationControl({ location, onRetry, onChoosePlace, className }: Props) {
  const ready = location.status === "ready";
  const place = ready ? location.place : null;
  const problem = location.status === "error";
  const slow = location.status === "locating" && location.slow;

  return (
    <div className={cn("flex w-full max-w-md flex-col gap-2.5 text-sm", className)}>
      <p
        aria-live="polite"
        className={cn("flex min-h-5 items-start gap-2", problem ? "text-destructive" : "text-muted-foreground")}
      >
        {ready ? (
          <MapPin className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
        ) : (
          <LocateFixed className={cn("mt-0.5 size-4 shrink-0", !problem && "animate-pulse")} aria-hidden />
        )}
        <span>
          {ready ? (
            place ? (
              <>
                Searching around <span className="font-medium text-foreground">{place.name}</span>
              </>
            ) : (
              "Searching around your current location"
            )
          ) : problem ? (
            location.message
          ) : slow ? (
            "Waiting for location. Allow it in your browser, or search for a place."
          ) : (
            "Finding your location…"
          )}
          {(problem || slow) && (
            <>
              {" "}
              <TextButton onClick={onRetry} className="text-foreground">
                Try again
              </TextButton>
            </>
          )}
        </span>
      </p>
      <LocationSearch
        near={ready ? location.coords : null}
        onChoose={onChoosePlace}
        onUseMyLocation={place ? onRetry : undefined}
      />
    </div>
  );
}

function TextButton({ onClick, className, children }: { onClick: () => void; className?: string; children: React.ReactNode }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={cn(
        "cursor-pointer rounded-sm font-medium underline decoration-caramel/60 underline-offset-4 transition-colors hover:text-foreground hover:decoration-caramel focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
        className,
      )}
    >
      {children}
    </button>
  );
}
