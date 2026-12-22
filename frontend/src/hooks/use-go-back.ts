"use client";

import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useRef } from "react";

const KEY = "cafematch:has-in-app-history";
/** Last page seen in this tab; module-level so React's dev double-invoked effects don't count twice. */
let lastSeen: string | null = null;

/** Set by Back/Forward, whose scroll position the browser (or the page) restores itself. */
let popped = false;

/** Marks the tab as having in-app history once the user moves from one CafeMatch page to another. */
export function useTrackNavigation() {
  const pathname = usePathname();
  const search = useSearchParams();

  useEffect(() => {
    const onPop = () => (popped = true);
    window.addEventListener("popstate", onPop);
    return () => window.removeEventListener("popstate", onPop);
  }, []);

  // Next.js skips its own scroll-to-top when the new page first renders empty (client pages behind
  // Suspense), which left café pages opening half-way down. Only forward navigations start at the top.
  const previousPath = useRef(pathname);
  useEffect(() => {
    if (previousPath.current !== pathname && !popped && !window.location.hash) window.scrollTo(0, 0);
    previousPath.current = pathname;
    popped = false;
  }, [pathname, search]);

  useEffect(() => {
    const here = `${pathname}?${search.toString()}`;
    if (lastSeen !== null && lastSeen !== here) {
      try {
        sessionStorage.setItem(KEY, "1");
      } catch {
        // storage unavailable (private mode): Back falls back to a safe default
      }
    }
    lastSeen = here;
  }, [pathname, search]);
}

/**
 * Back to the page the user came from inside CafeMatch. When the page was opened
 * directly (new tab, shared link), there's no CafeMatch page to return to, so go to Nearby
 * instead of leaving the site.
 */
export function useGoBack(fallback = "/discover") {
  const router = useRouter();
  return useCallback(() => {
    let hasHistory = false;
    try {
      hasHistory = sessionStorage.getItem(KEY) === "1";
    } catch {
      hasHistory = false;
    }
    if (hasHistory) router.back();
    else router.push(fallback);
  }, [router, fallback]);
}
