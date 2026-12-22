"use client";

import { ChevronDown, LocateFixed, MapPin } from "lucide-react";
import { useId, useState } from "react";

import type { GeolocationState } from "@/hooks/use-geolocation";
import { type Area, AREAS, areaById } from "@/lib/areas";
import { cn } from "@/lib/utils";

interface Props {
  location: GeolocationState;
  onRetry: () => void;
  onChooseArea: (area: Area) => void;
  className?: string;
}

/** Where we're searching from, with an area picker whenever GPS is slow, refused or unwanted. */
export function LocationControl({ location, onRetry, onChooseArea, className }: Props) {
  const [picking, setPicking] = useState(false);

  if (location.status === "ready") {
    const { area } = location;
    return (
      <div className={cn("flex flex-wrap items-center gap-x-3 gap-y-2 text-sm text-muted-foreground", className)}>
        <span className="flex items-center gap-2">
          <MapPin className="size-4 shrink-0 text-emerald-700" aria-hidden />
          {area ? (
            <span>
              Searching around <span className="font-medium text-foreground">{area.name}</span>
            </span>
          ) : (
            "Searching around your current location"
          )}
        </span>
        {area || picking ? (
          <>
            <AreaSelect value={area?.id ?? null} onChange={onChooseArea} label="Change area" />
            {area && <TextButton onClick={onRetry}>Use my location</TextButton>}
          </>
        ) : (
          <TextButton onClick={() => setPicking(true)}>Change area</TextButton>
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
              ? "Waiting for location. Choose Allow in your browser's prompt, or pick an area."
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
      {(problem || slow) && <AreaSelect value={null} onChange={onChooseArea} label="Pick an area" prominent />}
    </div>
  );
}

function AreaSelect({
  value,
  onChange,
  label,
  prominent = false,
}: {
  value: string | null;
  onChange: (area: Area) => void;
  label: string;
  prominent?: boolean;
}) {
  const id = useId();
  return (
    <span className="relative inline-flex w-fit">
      <label htmlFor={id} className="sr-only">
        {label}
      </label>
      <select
        id={id}
        value={value ?? ""}
        onChange={(e) => {
          const area = areaById(e.target.value);
          if (area) onChange(area);
        }}
        className={cn(
          "cursor-pointer appearance-none rounded-full border bg-card py-1.5 pr-8 pl-3.5 text-sm text-foreground shadow-rest transition-colors",
          "hover:border-foreground/30 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
          prominent && "h-10 border-caramel/50 pl-4",
        )}
      >
        <option value="" disabled>
          {label}…
        </option>
        {AREAS.map((a) => (
          <option key={a.id} value={a.id}>
            {a.name}
          </option>
        ))}
      </select>
      <ChevronDown
        className="pointer-events-none absolute top-1/2 right-3 size-3.5 -translate-y-1/2 text-muted-foreground"
        aria-hidden
      />
    </span>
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
