"use client";

import { LocateFixed, MapPin } from "lucide-react";
import { useState } from "react";

import type { ChosenPlace, GeolocationState } from "@/hooks/use-geolocation";
import { cn } from "@/lib/utils";

import { LocationSearch } from "./location-search";

interface Props {
  location: GeolocationState;
  onRetry: () => void;
  onChoosePlace: (place: ChosenPlace) => void;
  className?: string;
}

/** Where we're searching from, with a place search whenever GPS is slow, refused or unwanted. */
export function LocationControl({ location, onRetry, onChoosePlace, className }: Props) {
  const [changing, setChanging] = useState(false);

  if (location.status === "ready") {
    const { place } = location;
    return (
      <div className={cn("flex flex-col gap-3 text-sm text-muted-foreground", className)}>
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
          <span className="flex items-center gap-2">
            <MapPin className="size-4 shrink-0 text-emerald-700" aria-hidden />
            {place ? (
              <span>
                Searching around <span className="font-medium text-foreground">{place.name}</span>
              </span>
            ) : (
              "Searching around your current location"
            )}
          </span>
          <TextButton onClick={() => setChanging((c) => !c)}>{changing ? "Cancel" : "Change"}</TextButton>
        </div>
        {changing && (
          <LocationSearch
            autoFocus
            near={location.coords}
            onChoose={(p) => {
              setChanging(false);
              onChoosePlace(p);
            }}
            onUseMyLocation={
              place
                ? () => {
                    setChanging(false);
                    onRetry();
                  }
                : undefined
            }
          />
        )}
      </div>
    );
  }

  const problem = location.status === "error";
  const slow = location.status === "locating" && location.slow;
  return (
    <div className={cn("flex flex-col gap-3 text-sm", className)} aria-live="polite">
      <p className={cn("flex items-start gap-2", problem ? "text-destructive" : "text-muted-foreground")}>
        <LocateFixed className={cn("mt-0.5 size-4 shrink-0", !problem && "animate-pulse")} aria-hidden />
        <span>
          {problem
            ? location.message
            : slow
              ? "Waiting for location. Choose Allow in your browser's prompt, or search for a place."
              : "Finding your location…"}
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
      {(problem || slow) && <LocationSearch near={null} onChoose={onChoosePlace} />}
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
