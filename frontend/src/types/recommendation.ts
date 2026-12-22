import type { CafeSummary } from "./cafe";

// Mirrors backend com.cafematch.recommendation.Preferences
export type Mood = "TIRED" | "STRESSED" | "CALM" | "FOCUSED" | "SOCIAL" | "HAPPY" | "BORED";
export type Vibe = "QUIET" | "COZY" | "LIVELY" | "ROMANTIC";
export type Purpose = "STUDY" | "WORK" | "READ" | "SOCIALIZE" | "DATE" | "RELAX" | "QUICK_COFFEE";
export type Requirement = "WIFI" | "POWER_OUTLETS" | "OUTDOOR_SEATING" | "GROUP_SEATING" | "DESSERT" | "BREAKFAST";

export interface Preferences {
  mood: Mood | null;
  vibes: Vibe[];
  purpose: Purpose | null;
  budgetMax: number | null;
  maxDistanceKm: number | null;
  /** Hard: a café known to lack one is excluded. */
  requirements: Requirement[];
  /** Soft: only moves cafés up or down. */
  niceToHave: Requirement[];
  openNow: boolean | null;
  /** An area or café the user named ("Gulshan", "North End"); searched there instead of around them. */
  place?: string | null;
  placeKind?: "AREA" | "CAFE" | null;
  /** The user asked for famous / best-known places. */
  popular?: boolean | null;
}

export type ConfidenceLevel = "HIGH" | "MEDIUM" | "LOW" | "UNKNOWN";

/** One scored ingredient of a match, with its evidence. */
export interface Factor {
  key: string;
  label: string;
  score: number;
  /** Share of the total score, in percent. */
  weight: number;
  detail: string;
  /** Set when this factor counts against the café. */
  concern: string | null;
}

export interface WhyNot {
  cafeId: string;
  cafeName: string;
  text: string;
}

export interface Alternative {
  kind: "quieter" | "cheaper" | "closer";
  label: string;
  match: Recommendation;
  reason: string;
}

export interface Recommendation {
  cafe: CafeSummary;
  matchScore: number;
  walkMinutes: number | null;
  factors: Factor[];
  strongest: string | null;
  drawback: string | null;
  confidence: { level: ConfidenceLevel; signals: number };
  reasons: string[];
  caveats: string[];
}

export interface RecommendationResponse {
  recommendations: Recommendation[];
  candidatesFound: number;
  /** Exclusion reason -> count, e.g. { "too far": 3 } */
  excluded: Record<string, number>;
  /** How the request changed the weighting. */
  priorities: string | null;
  whyNot: WhyNot | null;
  alternatives: Alternative[];
  notes: string[];
}

export interface ParseResponse {
  preferences: Preferences;
  summary: string;
}
