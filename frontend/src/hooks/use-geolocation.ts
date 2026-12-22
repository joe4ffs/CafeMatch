"use client";

import { useCallback, useEffect, useRef, useState } from "react";

import type { Coordinates } from "@/types/cafe";

export type GeolocationState =
  | { status: "locating"; /** True once we've waited a while, usually on an unanswered permission prompt. */ slow: boolean }
  | { status: "ready"; coords: Coordinates; /** Set when the user searched for a place instead of sharing GPS. */ place: ChosenPlace | null }
  | { status: "error"; message: string };

const MESSAGES: Record<number, string> = {
  1: "Location access is blocked. Allow it in your browser, or search for a place instead.",
  2: "Your location could not be determined. Search for a place instead, or try again.",
  3: "Finding your location took too long. Search for a place instead, or try again.",
};

/** A place picked in the location search, used instead of GPS. */
export interface ChosenPlace {
  name: string;
  coords: Coordinates;
}

const SLOW_AFTER_MS = 6_000;
/** Shared by every page, so a place picked on /match also applies on /discover. */
const PLACE_KEY = "cafematch:place";

function readPlace(): ChosenPlace | null {
  try {
    const raw = localStorage.getItem(PLACE_KEY);
    if (!raw) return null;
    const p = JSON.parse(raw) as Partial<ChosenPlace>;
    const valid =
      typeof p.name === "string" &&
      Number.isFinite(p.coords?.lat) &&
      Number.isFinite(p.coords?.lng) &&
      Math.abs(p.coords!.lat) <= 90 &&
      Math.abs(p.coords!.lng) <= 180;
    return valid ? (p as ChosenPlace) : null;
  } catch {
    return null;
  }
}

function writePlace(place: ChosenPlace | null) {
  try {
    if (place) localStorage.setItem(PLACE_KEY, JSON.stringify(place));
    else localStorage.removeItem(PLACE_KEY);
  } catch {
    // storage unavailable (private mode): the choice lasts for this page only
  }
}

/** Asks the browser for a position; reports only via the callback (never synchronously). */
function requestPosition(onResult: (state: GeolocationState) => void) {
  if (!("geolocation" in navigator)) {
    queueMicrotask(() => onResult({ status: "error", message: "This browser can't share your location. Search for a place instead." }));
    return;
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => onResult({ status: "ready", coords: { lat: pos.coords.latitude, lng: pos.coords.longitude }, place: null }),
    (err) => onResult({ status: "error", message: MESSAGES[err.code] ?? err.message }),
    { enableHighAccuracy: true, timeout: 15_000, maximumAge: 60_000 },
  );
}

/** Browser geolocation (https:// or localhost only), or a remembered searched-for place instead. */
export function useGeolocation() {
  const [state, setState] = useState<GeolocationState>({ status: "locating", slow: false });
  const [attempt, setAttempt] = useState(0);
  // Bumped by every new request or choice, so a slow GPS answer can't overwrite a place picked meanwhile.
  const generation = useRef(0);

  useEffect(() => {
    let cancelled = false;
    const mine = ++generation.current;
    const current = () => !cancelled && generation.current === mine;
    const place = readPlace();
    if (place) {
      queueMicrotask(() => current() && setState({ status: "ready", coords: place.coords, place }));
    } else {
      requestPosition((s) => current() && setState(s));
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

  /** Back to GPS: forgets any picked place. */
  const retry = useCallback(() => {
    writePlace(null);
    setState({ status: "locating", slow: false });
    setAttempt((n) => n + 1);
  }, []);

  const choosePlace = useCallback((place: ChosenPlace) => {
    generation.current++;
    writePlace(place);
    setState({ status: "ready", coords: place.coords, place });
  }, []);

  return { state, retry, choosePlace };
}
