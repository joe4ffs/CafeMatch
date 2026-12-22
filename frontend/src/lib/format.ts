import type { CafeSummary, PriceLevel } from "@/types/cafe";

export function formatDistance(meters: number | null): string | null {
  if (meters == null) return null;
  return meters < 1000 ? `${meters} m` : `${(meters / 1000).toFixed(1)} km`;
}

const PRICE_LEVEL_LABELS: Record<PriceLevel, string> = {
  FREE: "Free",
  INEXPENSIVE: "Inexpensive",
  MODERATE: "Moderate",
  EXPENSIVE: "Expensive",
  VERY_EXPENSIVE: "Very expensive",
};

/** Real price range first, then Google's price level. Returns null when unknown: never guess. */
export function formatPrice(cafe: Pick<CafeSummary, "priceRange" | "priceLevel">): string | null {
  const range = cafe.priceRange;
  if (range && (range.min != null || range.max != null)) {
    const symbol = range.currency === "BDT" ? "৳" : `${range.currency ?? ""} `;
    if (range.min != null && range.max != null) return `${symbol}${range.min}–${range.max}`;
    if (range.min != null) return `from ${symbol}${range.min}`;
    return `up to ${symbol}${range.max}`;
  }
  return cafe.priceLevel ? PRICE_LEVEL_LABELS[cafe.priceLevel] : null;
}
