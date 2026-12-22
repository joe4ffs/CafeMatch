"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { AnimatePresence, motion, useReducedMotion } from "framer-motion";
import { ArrowLeft, RotateCcw, TriangleAlert } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useRef, useState, useSyncExternalStore } from "react";
import { useForm } from "react-hook-form";

import { BrewingStage, type BrewPhase } from "@/components/match/brewing-stage";
import { ComposeStage } from "@/components/match/compose-stage";
import { ResultsStage } from "@/components/match/results-stage";
import { useAppConfig } from "@/hooks/use-app-config";
import { useGeolocation } from "@/hooks/use-geolocation";
import { fetchRecommendations, parsePreferences } from "@/lib/api";
import {
  DEFAULT_FORM,
  describePreferences,
  DISTANCES_KM,
  formToPreferences,
  mergeParsed,
  MOODS,
  type Option,
  type PreferencesForm,
  preferencesSchema,
  PURPOSES,
  VIBES,
} from "@/lib/preferences";
import type { Coordinates } from "@/types/cafe";
import type { Preferences, RecommendationResponse } from "@/types/recommendation";

const EASE = [0.22, 1, 0.36, 1] as const;
/** Last results for this tab, so Back from a café returns to them (not to an empty form). */
const RESULTS_KEY = "cafematch:last-results";

interface SavedResults {
  result: RecommendationResponse;
  understood: { label: string; value: string }[];
  coords: Coordinates;
  text: string;
  form: PreferencesForm;
  scrollY: number;
}
/** Long enough for the "brewing" playback to be read; skipped under reduced motion. */
const MIN_BREW_MS = 2600;

type Stage =
  | { name: "compose" }
  | { name: "brewing"; phase: BrewPhase; quote: string | null; lines: { label: string; value: string }[] }
  | {
      name: "results";
      result: RecommendationResponse;
      understood: { label: string; value: string }[];
      coords: Coordinates;
    }
  | { name: "error"; message: string };

export default function MatchPage() {
  return (
    <Suspense>
      <MatchFlow />
    </Suspense>
  );
}

const noSubscribe = () => () => {};

/**
 * Saved results live in sessionStorage, which the server can't read. When the URL asks for results,
 * render nothing until hydration is done, so server and browser agree on the first render.
 */
function MatchFlow() {
  const wantsResults = useSearchParams().get("view") === "results";
  const hydrated = useSyncExternalStore(noSubscribe, () => true, () => false);
  if (wantsResults && !hydrated) return <div className="min-h-[70vh]" aria-busy="true" />;
  return <MatchFlowInner />;
}

function MatchFlowInner() {
  const searchParams = useSearchParams();
  const reduce = useReducedMotion();
  const config = useAppConfig();
  const { state: location, retry: relocate, choosePlace } = useGeolocation();
  const coords = location.status === "ready" ? location.coords : null;

  const [presets] = useState(() => presetsFromUrl(searchParams));
  // Back from a café lands on ?view=results: pick up those results instead of an empty form.
  // (MatchFlow only mounts this after hydration in that case, so storage is available.)
  const [restored] = useState(() => (searchParams.get("view") === "results" ? readSaved() : null));
  const form = useForm<PreferencesForm>({
    resolver: zodResolver(preferencesSchema),
    defaultValues: restored?.form ?? presets.form,
  });
  const [text, setText] = useState(restored?.text ?? "");
  const [notice, setNotice] = useState<string | null>(null);
  const [stage, setStage] = useState<Stage>(() =>
    restored
      ? { name: "results", result: restored.result, understood: restored.understood, coords: restored.coords }
      : { name: "compose" },
  );
  const runId = useRef(0);
  const skipScrollReset = useRef(restored != null);
  const firstStage = useRef(true);
  const lastScrollY = useRef(restored?.scrollY ?? 0);

  // The search lives at ?view=results (pushed via the router-integrated History API), so the
  // browser Back button returns to the composer with everything still filled in.
  const inSearch = searchParams.get("view") === "results";
  const wasInSearch = useRef(inSearch);
  useEffect(() => {
    if (wasInSearch.current && !inSearch) {
      runId.current++; // cancel an in-flight search
      setStage({ name: "compose" });
    }
    wasInSearch.current = inSearch;
  }, [inSearch]);

  // Restored results return to where the user was; with nothing saved, drop the stale ?view=results.
  useEffect(() => {
    if (restored) {
      requestAnimationFrame(() => requestAnimationFrame(() => window.scrollTo({ top: restored.scrollY })));
    } else if (new URLSearchParams(window.location.search).get("view") === "results") {
      window.history.replaceState(null, "", withoutView(window.location.search));
    }
  }, [restored]);

  // Remember where the user was in the results, so Back returns to the same spot.
  useEffect(() => {
    if (stage.name !== "results") return;
    let frame = 0;
    const onScroll = () => {
      cancelAnimationFrame(frame);
      frame = requestAnimationFrame(() => (lastScrollY.current = window.scrollY));
    };
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => {
      window.removeEventListener("scroll", onScroll);
      const saved = readSaved();
      if (saved) writeSaved({ ...saved, scrollY: lastScrollY.current });
    };
  }, [stage.name]);

  // Each stage starts at the top, and focus moves to its heading for screen readers.
  useEffect(() => {
    // A fresh page load already starts at the top, with focus wherever the user puts it.
    const first = firstStage.current;
    firstStage.current = false;
    if (skipScrollReset.current) {
      skipScrollReset.current = false; // restored results keep their scroll position
      return;
    }
    if (first) return;
    window.scrollTo({ top: 0, behavior: reduce ? "auto" : "smooth" });
    const t = setTimeout(() => {
      // Never pull focus away from a field the user has already moved into.
      const active = document.activeElement;
      if (active && active !== document.body && active.matches("input, textarea, select, [contenteditable]")) return;
      document.getElementById("stage-heading")?.focus({ preventScroll: true });
    }, 450);
    return () => clearTimeout(t);
  }, [stage.name, reduce]);

  const backToCompose = useCallback(() => {
    if (new URLSearchParams(window.location.search).get("view") === "results") window.history.back();
    else setStage({ name: "compose" });
  }, []);

  const run = useCallback(async () => {
    if (!coords) return;
    const id = ++runId.current;
    const started = Date.now();
    const quote = text.trim() || null;
    setNotice(null);
    const params = new URLSearchParams(window.location.search);
    if (params.get("view") !== "results") {
      params.set("view", "results");
      window.history.pushState(null, "", `?${params}`);
    }

    let values = form.getValues();
    // Set only from the text just submitted, so an old "Gulshan" never sticks to a new search.
    let place: string | null = null;
    let placeKind: Preferences["placeKind"] = null;
    let popular: boolean | null = null;
    setStage({
      name: "brewing",
      phase: quote ? "reading" : "searching",
      quote,
      lines: quote ? [] : describePreferences(values),
    });

    if (quote && config.data?.aiConfigured !== false) {
      try {
        const parsed = await parsePreferences(quote);
        if (id !== runId.current) return;
        values = mergeParsed(values, parsed.preferences);
        place = parsed.preferences.place ?? null;
        placeKind = parsed.preferences.placeKind ?? null;
        popular = parsed.preferences.popular ?? null;
        form.reset(values);
      } catch {
        if (id !== runId.current) return;
        setNotice("We couldn't read your description automatically, so we used your selected preferences.");
      }
    }
    const understood = describePreferences(values, place);
    if (popular) understood.unshift({ label: "Looking for", value: "The best-known cafés" });
    setStage({ name: "brewing", phase: "searching", quote, lines: understood });

    try {
      const [result] = await Promise.all([
        fetchRecommendations(coords, { ...formToPreferences(values), place, placeKind, popular }),
        sleep(reduce ? 0 : Math.max(0, MIN_BREW_MS - (Date.now() - started)) + understood.length * 120),
      ]);
      if (id !== runId.current) return;
      writeSaved({ result, understood, coords, text, form: values, scrollY: 0 });
      lastScrollY.current = 0;
      setStage({ name: "results", result, understood, coords });
    } catch (e) {
      if (id !== runId.current) return;
      setStage({ name: "error", message: e instanceof Error ? e.message : "Something went wrong." });
    }
  }, [coords, text, form, config.data?.aiConfigured, reduce]);

  const toCompose = stage.name === "compose";

  return (
    <AnimatePresence mode="wait" initial={false}>
      <motion.div
        key={stage.name}
        // Transform + opacity only: a full-page blur filter is too expensive to animate on phones.
        initial={{ opacity: 0, y: toCompose ? -16 : 16 }}
        animate={{ opacity: 1, y: 0 }}
        exit={{ opacity: 0, y: toCompose ? 16 : -16, transition: { duration: 0.3, ease: EASE } }}
        transition={{ duration: 0.55, ease: EASE }}
      >
        {stage.name === "compose" && (
          <ComposeStage
            form={form}
            text={text}
            onTextChange={setText}
            onSubmit={run}
            location={location}
            onRetryLocation={relocate}
            onChoosePlace={choosePlace}
            aiAvailable={config.data?.aiConfigured !== false}
            refineOpenInitially={presets.fromUrl}
            notice={notice}
          />
        )}
        {stage.name === "brewing" && <BrewingStage phase={stage.phase} quote={stage.quote} lines={stage.lines} />}
        {stage.name === "results" && (
          <ResultsStage
            result={stage.result}
            understood={stage.understood}
            coords={stage.coords}
            onAdjust={backToCompose}
          />
        )}
        {stage.name === "error" && <ErrorStage message={stage.message} onRetry={run} onAdjust={backToCompose} />}
      </motion.div>
    </AnimatePresence>
  );
}

function ErrorStage({ message, onRetry, onAdjust }: { message: string; onRetry: () => void; onAdjust: () => void }) {
  return (
    <div className="mx-auto w-full max-w-2xl px-4 py-24 sm:px-6">
      <TriangleAlert className="size-7 text-destructive" aria-hidden />
      <h1 id="stage-heading" tabIndex={-1} className="mt-5 font-display text-4xl leading-tight outline-none">
        We couldn&apos;t brew your matches.
      </h1>
      <p className="mt-3 text-muted-foreground" role="alert">
        {message}
      </p>
      <div className="mt-8 flex flex-wrap gap-3">
        <button
          type="button"
          onClick={onRetry}
          className="inline-flex h-11 cursor-pointer items-center gap-2 rounded-md bg-primary px-5 text-primary-foreground transition-colors hover:bg-primary/90 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
        >
          <RotateCcw className="size-4" aria-hidden />
          Try again
        </button>
        <button
          type="button"
          onClick={onAdjust}
          className="inline-flex h-11 cursor-pointer items-center gap-2 rounded-md border px-5 transition-colors hover:border-foreground/30 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
        >
          <ArrowLeft className="size-4" aria-hidden />
          Change my request
        </button>
      </div>
    </div>
  );
}

function readSaved(): SavedResults | null {
  try {
    const raw = sessionStorage.getItem(RESULTS_KEY);
    return raw ? (JSON.parse(raw) as SavedResults) : null;
  } catch {
    return null;
  }
}

function writeSaved(saved: SavedResults) {
  try {
    sessionStorage.setItem(RESULTS_KEY, JSON.stringify(saved));
  } catch {
    // storage full or unavailable: Back will simply start a fresh search
  }
}

function withoutView(search: string): string {
  const params = new URLSearchParams(search);
  params.delete("view");
  const q = params.toString();
  return q ? `?${q}` : window.location.pathname;
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** Presets from homepage deep links, e.g. /match?mood=TIRED&vibe=QUIET. Unknown values are ignored. */
function presetsFromUrl(params: URLSearchParams): { form: PreferencesForm; fromUrl: boolean } {
  const pick = <T extends string>(options: Option<T>[], value: string | null) =>
    options.find((o) => o.value === value)?.value ?? null;
  const vibes = params
    .getAll("vibe")
    .map((v) => pick(VIBES, v))
    .filter((v): v is NonNullable<typeof v> => v != null);
  const distance = Number(params.get("distance"));
  const form: PreferencesForm = {
    ...DEFAULT_FORM,
    mood: pick(MOODS, params.get("mood")),
    purpose: pick(PURPOSES, params.get("purpose")),
    vibes: [...new Set(vibes)],
    maxDistanceKm: (DISTANCES_KM as readonly number[]).includes(distance) ? distance : DEFAULT_FORM.maxDistanceKm,
  };
  const fromUrl = form.mood != null || form.purpose != null || form.vibes.length > 0;
  return { form, fromUrl };
}
