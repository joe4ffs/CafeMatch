"use client";

import { useCallback, useEffect, useState } from "react";

import { type Area, areaById } from "@/lib/areas";
import type { Coordinates } from "@/types/cafe";

export type GeolocationState =
  | { status: "locating"; /** True once we've waited a while, usually on an unanswered permission prompt. */ slow: boolean }
  | { status: "ready"; coords: Coordinates; /** Set when the user picked an area instead of sharing GPS. */ area: Area | null }
  | { status: "error"; message: string };

const MESSAGES: Record<number, string> = {
  1: "Location access is blocked. Allow it in your browser, or pick an area instead.",
  2: "Your location could not be determined. Pick an area instead, or try again.",
  3: "Finding your location took too long. Pick an area instead, or try again.",
};

const SLOW_AFTER_MS = 6_000;
/** Shared by every page, so an area picked on /match also applies on /discover. */
const AREA_KEY = "cafematch:area";

function readArea(): Area | null {
  try {
    return areaById(localStorage.getItem(AREA_KEY));
  } catch {
    return null;
  }
}

function writeArea(area: Area | null) {
  try {
    if (area) localStorage.setItem(AREA_KEY, area.id);
    else localStorage.removeItem(AREA_KEY);
  } catch {
    // storage unavailable (private mode): the choice lasts for this page only
  }
}

/** Asks the browser for a position; reports only via the callback (never synchronously). */
function requestPosition(onResult: (state: GeolocationState) => void) {
  if (!("geolocation" in navigator)) {
    queueMicrotask(() => onResult({ status: "error", message: "This browser can't share your location. Pick an area instead." }));
    return;
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => onResult({ status: "ready", coords: { lat: pos.coords.latitude, lng: pos.coords.longitude }, area: null }),
    (err) => onResult({ status: "error", message: MESSAGES[err.code] ?? err.message }),
    { enableHighAccuracy: true, timeout: 15_000, maximumAge: 60_000 },
  );
}

/** Browser geolocation (https:// or localhost only), or a remembered Dhaka area as the fallback. */
export function useGeolocation() {
  const [state, setState] = useState<GeolocationState>({ status: "locating", slow: false });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let cancelled = false;
    const area = readArea();
    if (area) {
      queueMicrotask(() => !cancelled && setState({ status: "ready", coords: area.coords, area }));
    } else {
      requestPosition((s) => !cancelled && setState(s));
    }
    return () => {
      cancelled = true;
    };
  }, [attempt]);

  // The browser's timeout only starts after permission is granted, so an ignored prompt waits forever.
  const locating = state.status === "locating";
  useEffect(() => {
    if (!locating) return;
    const timer = setTimeout(
      () => setState((s) => (s.status === "locating" ? { status: "locating", slow: true } : s)),
      SLOW_AFTER_MS,
    );
    return () => clearTimeout(timer);
  }, [locating, attempt]);

  /** Back to GPS: forgets any picked area. */
  const retry = useCallback(() => {
    writeArea(null);
    setState({ status: "locating", slow: false });
    setAttempt((n) => n + 1);
  }, []);

  const chooseArea = useCallback((area: Area) => {
    writeArea(area);
    setState({ status: "ready", coords: area.coords, area });
  }, []);

  return { state, retry, chooseArea };
}
