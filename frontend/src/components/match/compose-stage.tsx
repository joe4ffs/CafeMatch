"use client";

import { AnimatePresence, motion } from "framer-motion";
import { ArrowRight, ChevronDown, SlidersHorizontal, Sparkles } from "lucide-react";
import { useId, useState } from "react";
import { Controller, type UseFormReturn } from "react-hook-form";

import { LocationControl } from "@/components/location/location-control";
import { ChipGroup } from "@/components/recommendation/chip-group";
import { Label } from "@/components/ui/label";
import { Slider } from "@/components/ui/slider";
import { Switch } from "@/components/ui/switch";
import type { GeolocationState } from "@/hooks/use-geolocation";
import type { Area } from "@/lib/areas";
import {
  BUDGET,
  describePreferences,
  DISTANCES_KM,
  MOODS,
  type Option,
  type PreferencesForm,
  PURPOSES,
  REQUIREMENTS,
  VIBES,
} from "@/lib/preferences";
import { cn } from "@/lib/utils";

const EASE = [0.22, 1, 0.36, 1] as const;

const EXAMPLE =
  "I'm tired and want somewhere quiet where I can study for two hours. Around 500 taka, within 2 km, with Wi-Fi.";

const DISTANCE_OPTIONS: Option<string>[] = DISTANCES_KM.map((km) => ({ value: String(km), label: `${km} km` }));

interface Props {
  form: UseFormReturn<PreferencesForm>;
  text: string;
  onTextChange: (text: string) => void;
  onSubmit: () => void;
  location: GeolocationState;
  onRetryLocation: () => void;
  onChooseArea: (area: Area) => void;
  aiAvailable: boolean;
  /** Start with refinements open (e.g. when arriving from a homepage mood link). */
  refineOpenInitially: boolean;
  /** Shown after returning from a search whose text couldn't be understood. */
  notice: string | null;
}

export function ComposeStage({
  form,
  text,
  onTextChange,
  onSubmit,
  location,
  onRetryLocation,
  onChooseArea,
  aiAvailable,
  refineOpenInitially,
  notice,
}: Props) {
  const [refineOpen, setRefineOpen] = useState(refineOpenInitially);
  const textareaId = useId();
  const refineId = useId();
  const ready = location.status === "ready";
  const summary = describePreferences(form.watch()).filter((l) => l.label !== "Your budget" && l.label !== "Distance");

  return (
    <div className="mx-auto w-full max-w-3xl px-4 pt-12 pb-24 sm:px-6 sm:pt-20">
      <motion.p
        initial={{ opacity: 0, y: 8 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5, ease: EASE }}
        className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase"
      >
        Find my café
      </motion.p>
      <motion.h1
        id="stage-heading"
        tabIndex={-1}
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.7, delay: 0.05, ease: EASE }}
        className="mt-4 font-display text-4xl leading-[1.05] tracking-[-0.015em] text-balance outline-none sm:text-6xl"
      >
        What kind of café are you looking for <em className="text-caramel-ink">today</em>?
      </motion.h1>

      <motion.form
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.7, delay: 0.15, ease: EASE }}
        onSubmit={(e) => {
          e.preventDefault();
          if (ready) onSubmit();
        }}
        className="mt-10"
      >
        {/* The writing surface */}
        <div className="rounded-lg border bg-card shadow-[0_1px_0_rgba(33,22,15,0.04)] transition-[border-color,box-shadow] duration-200 focus-within:border-foreground/25 focus-within:shadow-[0_18px_40px_-24px_rgba(33,22,15,0.35)]">
          <label htmlFor={textareaId} className="sr-only">
            Describe the café you want
          </label>
          <textarea
            id={textareaId}
            value={text}
            onChange={(e) => onTextChange(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && (e.metaKey || e.ctrlKey) && ready) onSubmit();
            }}
            maxLength={500}
            rows={4}
            placeholder={EXAMPLE}
            className="block w-full resize-none bg-transparent px-5 pt-5 pb-2 text-lg leading-relaxed outline-none placeholder:text-muted-foreground/70 sm:px-6 sm:pt-6"
          />
          <div className="flex flex-wrap items-center justify-between gap-3 px-5 pb-4 sm:px-6">
            <p className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <Sparkles className="size-3.5 text-caramel-ink" aria-hidden />
              {aiAvailable ? "Write it the way you'd say it to a friend." : "Choose your preferences below."}
            </p>
            {!text && (
              <button
                type="button"
                onClick={() => onTextChange(EXAMPLE)}
                className="cursor-pointer text-xs text-muted-foreground underline decoration-border underline-offset-4 transition-colors hover:text-foreground hover:decoration-caramel"
              >
                Use an example
              </button>
            )}
          </div>
        </div>

        {notice && (
          <p role="status" className="mt-3 text-sm text-muted-foreground">
            {notice}
          </p>
        )}

        {/* Primary action + location state */}
        <div className="mt-6 flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <LocationControl location={location} onRetry={onRetryLocation} onChooseArea={onChooseArea} className="sm:pt-3" />
          <button
            type="submit"
            disabled={!ready}
            className={cn(
              "group inline-flex h-12 shrink-0 cursor-pointer items-center justify-center gap-2 rounded-md bg-primary px-7 text-base font-medium text-primary-foreground",
              "transition-[background-color,opacity] duration-150 hover:bg-primary/90 active:translate-y-px",
              "outline-none focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:ring-offset-2",
              "disabled:cursor-not-allowed disabled:opacity-50",
            )}
          >
            Find my café
            <ArrowRight className="size-4 transition-transform duration-200 group-hover:translate-x-0.5" aria-hidden />
          </button>
        </div>

        {/* Progressive disclosure: manual refinements */}
        <div className="mt-12 border-t pt-6">
          <button
            type="button"
            aria-expanded={refineOpen}
            aria-controls={refineId}
            onClick={() => setRefineOpen((o) => !o)}
            className="flex w-full cursor-pointer items-center justify-between gap-4 rounded-md py-2 text-left outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
          >
            <span className="flex items-center gap-3">
              <SlidersHorizontal className="size-4 text-muted-foreground" aria-hidden />
              <span className="font-medium">Refine it yourself</span>
              {!refineOpen && summary.length > 0 && (
                <span className="hidden truncate text-sm text-muted-foreground sm:inline">
                  {summary.map((l) => l.value).join(" · ")}
                </span>
              )}
            </span>
            <ChevronDown
              className={cn("size-4 text-muted-foreground transition-transform duration-300 ease-brew", refineOpen && "rotate-180")}
              aria-hidden
            />
          </button>

          <AnimatePresence initial={false}>
            {refineOpen && (
              <motion.div
                id={refineId}
                key="refine"
                initial={{ height: 0, opacity: 0 }}
                animate={{ height: "auto", opacity: 1 }}
                exit={{ height: 0, opacity: 0 }}
                transition={{ duration: 0.45, ease: EASE }}
                className="overflow-hidden"
              >
                <div className="divide-y pt-4">
                  <Row title="How are you feeling?">
                    <Controller
                      control={form.control}
                      name="mood"
                      render={({ field }) => (
                        <ChipGroup hideLabel label="Mood" options={MOODS} value={field.value} onChange={field.onChange} />
                      )}
                    />
                  </Row>
                  <Row title="What for?">
                    <Controller
                      control={form.control}
                      name="purpose"
                      render={({ field }) => (
                        <ChipGroup hideLabel label="Purpose" options={PURPOSES} value={field.value} onChange={field.onChange} />
                      )}
                    />
                  </Row>
                  <Row title="Vibe">
                    <Controller
                      control={form.control}
                      name="vibes"
                      render={({ field }) => (
                        <ChipGroup multiple hideLabel label="Vibe" options={VIBES} value={field.value} onChange={field.onChange} />
                      )}
                    />
                  </Row>
                  <Row title="Budget per person">
                    <Controller
                      control={form.control}
                      name="budget"
                      render={({ field }) => (
                        <div className="max-w-md">
                          <p className="mb-4 font-display text-2xl tabular-nums" aria-live="polite">
                            {field.value >= BUDGET.noLimit ? "No limit" : `Up to ৳${field.value}`}
                          </p>
                          <Slider
                            aria-label="Budget per person"
                            min={BUDGET.min}
                            max={BUDGET.max}
                            step={BUDGET.step}
                            value={[field.value]}
                            onValueChange={(v) => field.onChange(Array.isArray(v) ? v[0] : v)}
                          />
                          <div className="mt-2 flex justify-between text-xs text-muted-foreground">
                            <span>৳{BUDGET.min}</span>
                            <span>No limit</span>
                          </div>
                        </div>
                      )}
                    />
                  </Row>
                  <Row title="How far will you go?">
                    <Controller
                      control={form.control}
                      name="maxDistanceKm"
                      render={({ field }) => (
                        <ChipGroup
                          hideLabel
                          label="Distance"
                          options={withCurrentDistance(field.value)}
                          value={String(field.value)}
                          onChange={(v) => v && field.onChange(Number(v))}
                        />
                      )}
                    />
                  </Row>
                  <Row title="Must have" hint="Cafés known to lack these are left out.">
                    <Controller
                      control={form.control}
                      name="requirements"
                      render={({ field }) => (
                        <ChipGroup
                          multiple
                          hideLabel
                          label="Must have"
                          options={REQUIREMENTS}
                          value={field.value}
                          onChange={(next) => {
                            field.onChange(next);
                            // A facility is either required or nice to have, never both.
                            form.setValue("niceToHave", form.getValues("niceToHave").filter((r) => !next.includes(r)));
                          }}
                        />
                      )}
                    />
                  </Row>
                  <Row title="Nice to have" hint="Moves cafés up, never rules them out.">
                    <Controller
                      control={form.control}
                      name="niceToHave"
                      render={({ field }) => (
                        <ChipGroup
                          multiple
                          hideLabel
                          label="Nice to have"
                          options={REQUIREMENTS}
                          value={field.value}
                          onChange={(next) => {
                            field.onChange(next);
                            form.setValue("requirements", form.getValues("requirements").filter((r) => !next.includes(r)));
                          }}
                        />
                      )}
                    />
                  </Row>
                  <Row title="Open right now">
                    <Controller
                      control={form.control}
                      name="openNow"
                      render={({ field }) => (
                        <div className="flex items-center gap-3">
                          <Switch id="open-now" checked={field.value} onCheckedChange={(c) => field.onChange(c)} />
                          <Label htmlFor="open-now" className="font-normal text-muted-foreground">
                            {field.value ? "Only cafés open now" : "Include closed cafés"}
                          </Label>
                        </div>
                      )}
                    />
                  </Row>
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </motion.form>
    </div>
  );
}

function Row({ title, hint, children }: { title: string; hint?: string; children: React.ReactNode }) {
  return (
    <div className="grid gap-4 py-6 md:grid-cols-[11rem_1fr] md:gap-8">
      <div className="pt-2">
        <h2 className="text-sm font-medium">{title}</h2>
        {hint && <p className="mt-1 text-xs leading-relaxed text-muted-foreground">{hint}</p>}
      </div>
      <div>{children}</div>
    </div>
  );
}

/** Keeps an AI-parsed distance (e.g. 1.5 km) visible and selected. */
function withCurrentDistance(km: number): Option<string>[] {
  return DISTANCE_OPTIONS.some((o) => o.value === String(km))
    ? DISTANCE_OPTIONS
    : [...DISTANCE_OPTIONS, { value: String(km), label: `${km} km` }].sort((a, b) => Number(a.value) - Number(b.value));
}
