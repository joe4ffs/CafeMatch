import {
  Armchair,
  BatteryLow,
  BookMarked,
  BookOpen,
  CakeSlice,
  Coffee,
  EggFried,
  Flame,
  Heart,
  Laptop,
  Leaf,
  type LucideIcon,
  Meh,
  Music,
  PlugZap,
  Smile,
  Sofa,
  Target,
  Trees,
  Users,
  UsersRound,
  VolumeX,
  Wifi,
  Wind,
} from "lucide-react";
import { z } from "zod";

import type { Mood, Preferences, Purpose, Requirement, Vibe } from "@/types/recommendation";

export interface Option<T extends string> {
  value: T;
  label: string;
  icon?: LucideIcon;
}

export const MOODS: Option<Mood>[] = [
  { value: "TIRED", label: "Tired", icon: BatteryLow },
  { value: "STRESSED", label: "Stressed", icon: Wind },
  { value: "CALM", label: "Calm", icon: Leaf },
  { value: "FOCUSED", label: "Need to focus", icon: Target },
  { value: "SOCIAL", label: "Social", icon: Users },
  { value: "HAPPY", label: "Happy", icon: Smile },
  { value: "BORED", label: "Bored", icon: Meh },
];

export const VIBES: Option<Vibe>[] = [
  { value: "QUIET", label: "Quiet", icon: VolumeX },
  { value: "COZY", label: "Cozy", icon: Sofa },
  { value: "LIVELY", label: "Lively", icon: Music },
  { value: "ROMANTIC", label: "Romantic", icon: Flame },
];

export const PURPOSES: Option<Purpose>[] = [
  { value: "STUDY", label: "Study", icon: BookOpen },
  { value: "WORK", label: "Work", icon: Laptop },
  { value: "READ", label: "Read", icon: BookMarked },
  { value: "SOCIALIZE", label: "Friends", icon: Users },
  { value: "DATE", label: "Date", icon: Heart },
  { value: "RELAX", label: "Relax", icon: Armchair },
  { value: "QUICK_COFFEE", label: "Quick coffee", icon: Coffee },
];

export const REQUIREMENTS: Option<Requirement>[] = [
  { value: "WIFI", label: "Wi-Fi", icon: Wifi },
  { value: "POWER_OUTLETS", label: "Charging", icon: PlugZap },
  { value: "OUTDOOR_SEATING", label: "Outdoor seating", icon: Trees },
  { value: "GROUP_SEATING", label: "Group seating", icon: UsersRound },
  { value: "DESSERT", label: "Desserts", icon: CakeSlice },
  { value: "BREAKFAST", label: "Breakfast", icon: EggFried },
];

export const DISTANCES_KM = [1, 2, 3, 5] as const;

/** Budget slider range in ৳. The top value means "no limit". */
export const BUDGET = { min: 100, max: 2000, step: 50, noLimit: 2000 } as const;

const values = <T extends string>(opts: Option<T>[]) => opts.map((o) => o.value) as [T, ...T[]];

export const preferencesSchema = z.object({
  mood: z.enum(values(MOODS)).nullable(),
  vibes: z.array(z.enum(values(VIBES))),
  purpose: z.enum(values(PURPOSES)).nullable(),
  budget: z.number().min(BUDGET.min).max(BUDGET.max),
  maxDistanceKm: z.number().min(0.2).max(20),
  requirements: z.array(z.enum(values(REQUIREMENTS))),
  niceToHave: z.array(z.enum(values(REQUIREMENTS))),
  openNow: z.boolean(),
});

export type PreferencesForm = z.infer<typeof preferencesSchema>;

export const DEFAULT_FORM: PreferencesForm = {
  mood: null,
  vibes: [],
  purpose: null,
  budget: 500,
  maxDistanceKm: 2,
  requirements: [],
  niceToHave: [],
  openNow: true,
};

export function formToPreferences(form: PreferencesForm): Preferences {
  return {
    mood: form.mood,
    vibes: form.vibes,
    purpose: form.purpose,
    budgetMax: form.budget >= BUDGET.noLimit ? null : form.budget,
    maxDistanceKm: form.maxDistanceKm,
    requirements: form.requirements,
    niceToHave: form.niceToHave.filter((r) => !form.requirements.includes(r)),
    openNow: form.openNow,
  };
}

/** Applies AI-parsed preferences onto the form, keeping current values where the AI found nothing. */
export function mergeParsed(current: PreferencesForm, parsed: Preferences): PreferencesForm {
  const snap = (n: number) => Math.round(n / BUDGET.step) * BUDGET.step;
  return {
    mood: parsed.mood ?? current.mood,
    vibes: parsed.vibes.length ? parsed.vibes : current.vibes,
    purpose: parsed.purpose ?? current.purpose,
    budget:
      parsed.budgetMax != null
        ? Math.min(BUDGET.max, Math.max(BUDGET.min, snap(parsed.budgetMax)))
        : current.budget,
    maxDistanceKm: parsed.maxDistanceKm ?? current.maxDistanceKm,
    requirements: parsed.requirements.length ? parsed.requirements : current.requirements,
    niceToHave: parsed.niceToHave?.length ? parsed.niceToHave : current.niceToHave,
    openNow: parsed.openNow ?? current.openNow,
  };
}

export const labelOf = <T extends string>(options: Option<T>[], value: T) =>
  options.find((o) => o.value === value)?.label ?? value;

/** Human-readable lines of what we understood, e.g. ["Your mood", "Tired"]. Only includes what was set. */
export function describePreferences(form: PreferencesForm, place?: string | null): { label: string; value: string }[] {
  const lines: { label: string; value: string }[] = [];
  if (place) lines.push({ label: "Where", value: place });
  if (form.mood) lines.push({ label: "Your mood", value: labelOf(MOODS, form.mood) });
  if (form.purpose) lines.push({ label: "You want to", value: labelOf(PURPOSES, form.purpose) });
  if (form.vibes.length) lines.push({ label: "Your vibe", value: form.vibes.map((v) => labelOf(VIBES, v)).join(" + ") });
  lines.push({ label: "Your budget", value: form.budget >= BUDGET.noLimit ? "No limit" : `Up to ৳${form.budget}` });
  // A named place replaces the distance limit, so don't claim one.
  if (!place) lines.push({ label: "Distance", value: `Within ${form.maxDistanceKm} km` });
  if (form.requirements.length)
    lines.push({ label: "Must have", value: form.requirements.map((r) => labelOf(REQUIREMENTS, r)).join(", ") });
  const soft = form.niceToHave.filter((r) => !form.requirements.includes(r));
  if (soft.length) lines.push({ label: "Nice to have", value: soft.map((r) => labelOf(REQUIREMENTS, r)).join(", ") });
  return lines;
}
