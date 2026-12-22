"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { LoaderCircle, LocateFixed, MapPin, Search, X } from "lucide-react";
import { useEffect, useId, useRef, useState } from "react";

import type { ChosenPlace } from "@/hooks/use-geolocation";
import { type LocationSuggestion, resolveLocation, suggestLocations } from "@/lib/api";
import { cn } from "@/lib/utils";
import type { Coordinates } from "@/types/cafe";

const DEBOUNCE_MS = 250;
const MIN_CHARS = 2;

interface Props {
  /** Biases suggestions towards here (the current GPS fix or previously picked place). */
  near: Coordinates | null;
  onChoose: (place: ChosenPlace) => void;
  /** Shown as the first option; omitted when GPS is what the user is escaping from. */
  onUseMyLocation?: () => void;
  autoFocus?: boolean;
  className?: string;
}

/** "Where should we look?": type-ahead search for any area, road or landmark (ARIA combobox). */
export function LocationSearch({ near, onChoose, onUseMyLocation, autoFocus = false, className }: Props) {
  const inputId = useId();
  const listId = useId();
  const inputRef = useRef<HTMLInputElement>(null);
  const [text, setText] = useState("");
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const [resolving, setResolving] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  // One token per typing session: Google bills the suggestions and the final pick together.
  const session = useRef<string | null>(null);

  useEffect(() => {
    const t = setTimeout(() => setQuery(text.trim()), DEBOUNCE_MS);
    return () => clearTimeout(t);
  }, [text]);

  useEffect(() => {
    if (autoFocus) inputRef.current?.focus();
  }, [autoFocus]);

  const searching = query.length >= MIN_CHARS;
  const suggestions = useQuery({
    queryKey: ["locations", query.toLowerCase(), near && round(near.lat), near && round(near.lng)],
    queryFn: ({ signal }) => suggestLocations(query, near, sessionToken(session), signal),
    enabled: searching,
    staleTime: 5 * 60_000,
    placeholderData: keepPreviousData,
    retry: 0,
  });

  const items: Item[] = [
    ...(onUseMyLocation ? [{ kind: "gps" as const }] : []),
    ...(searching && suggestions.data ? suggestions.data.map((s) => ({ kind: "place" as const, s })) : []),
  ];
  const showList = open && (items.length > 0 || searching);

  async function pick(item: Item) {
    setError(null);
    if (item.kind === "gps") {
      setOpen(false);
      onUseMyLocation?.();
      return;
    }
    setResolving(item.s.id);
    try {
      const where = await resolveLocation(item.s.id, sessionToken(session));
      session.current = null;
      setOpen(false);
      setText("");
      onChoose({ name: item.s.name, coords: { lat: where.lat, lng: where.lng } });
    } catch {
      setError("We couldn't open that place. Try another one.");
    } finally {
      setResolving(null);
    }
  }

  function onKeyDown(e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      setOpen(true);
      if (items.length === 0) return;
      const step = e.key === "ArrowDown" ? 1 : -1;
      setActive((i) => (i + step + items.length) % items.length);
    } else if (e.key === "Enter") {
      e.preventDefault();
      const item = items[active] ?? items.find((i) => i.kind === "place");
      if (item && open) void pick(item);
    } else if (e.key === "Escape") {
      if (open) {
        e.preventDefault();
        setOpen(false);
      } else {
        setText("");
      }
    }
  }

  const activeId = active >= 0 && active < items.length ? `${listId}-${active}` : undefined;

  return (
    <div className={cn("relative w-full max-w-md", className)}>
      <label htmlFor={inputId} className="sr-only">
        Search for an area, road or landmark
      </label>
      <div className="relative">
        <Search className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted-foreground" aria-hidden />
        <input
          ref={inputRef}
          id={inputId}
          type="text"
          role="combobox"
          aria-expanded={showList}
          aria-controls={listId}
          aria-autocomplete="list"
          aria-activedescendant={activeId}
          autoComplete="off"
          spellCheck={false}
          maxLength={100}
          value={text}
          placeholder="Search an area, road or landmark…"
          onChange={(e) => {
            setText(e.target.value);
            setActive(-1);
            setOpen(true);
            setError(null);
          }}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={onKeyDown}
          className="h-11 w-full rounded-full border bg-card pr-10 pl-10 text-sm shadow-rest outline-none transition-[border-color,box-shadow] placeholder:text-muted-foreground/80 hover:border-foreground/25 focus:border-caramel/60 focus:ring-3 focus:ring-ring/30"
        />
        {resolving || (suggestions.isFetching && searching) ? (
          <LoaderCircle
            className="absolute top-1/2 right-3.5 size-4 -translate-y-1/2 animate-spin text-muted-foreground"
            aria-label="Searching"
          />
        ) : (
          text && (
            <button
              type="button"
              aria-label="Clear search"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => {
                setText("");
                inputRef.current?.focus();
              }}
              className="absolute top-1/2 right-2 flex size-7 -translate-y-1/2 cursor-pointer items-center justify-center rounded-full text-muted-foreground hover:bg-muted hover:text-foreground"
            >
              <X className="size-3.5" aria-hidden />
            </button>
          )
        )}
      </div>

      {showList && (
        <ul
          id={listId}
          role="listbox"
          aria-label="Places"
          // Keep focus in the input while clicking an option.
          onMouseDown={(e) => e.preventDefault()}
          className="absolute inset-x-0 top-full z-30 mt-2 max-h-80 overflow-y-auto rounded-xl border bg-popover p-1.5 shadow-float"
        >
          {items.map((item, i) => (
            <li
              key={item.kind === "gps" ? "gps" : item.s.id}
              id={`${listId}-${i}`}
              role="option"
              aria-selected={i === active}
              onClick={() => void pick(item)}
              onMouseEnter={() => setActive(i)}
              className={cn(
                "flex cursor-pointer items-start gap-3 rounded-lg px-3 py-2.5 text-sm",
                i === active && "bg-secondary",
              )}
            >
              {item.kind === "gps" ? (
                <>
                  <LocateFixed className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
                  <span className="font-medium">Use my current location</span>
                </>
              ) : (
                <>
                  <MapPin className="mt-0.5 size-4 shrink-0 text-caramel-ink" aria-hidden />
                  <span className="min-w-0">
                    <span className="block truncate font-medium">{item.s.name}</span>
                    {item.s.detail && <span className="block truncate text-xs text-muted-foreground">{item.s.detail}</span>}
                  </span>
                  {resolving === item.s.id && <LoaderCircle className="ml-auto size-4 animate-spin text-muted-foreground" aria-hidden />}
                </>
              )}
            </li>
          ))}
          {searching && !suggestions.isFetching && suggestions.data?.length === 0 && (
            <li role="presentation" className="px-3 py-2.5 text-sm text-muted-foreground">
              No places match &ldquo;{query}&rdquo;.
            </li>
          )}
          {searching && suggestions.isError && (
            <li role="presentation" className="px-3 py-2.5 text-sm text-destructive">
              {suggestions.error.message}
            </li>
          )}
        </ul>
      )}

      {error && (
        <p role="alert" className="mt-2 text-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  );
}

type Item = { kind: "gps" } | { kind: "place"; s: LocationSuggestion };

const round = (n: number) => Math.round(n * 100) / 100;

function sessionToken(ref: React.RefObject<string | null>): string {
  ref.current ??= crypto.randomUUID();
  return ref.current;
}
