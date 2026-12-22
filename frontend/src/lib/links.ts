import type { CafeSummary } from "@/types/cafe";

/** Details page URL; carries the user's position so the page can show distance without asking again. */
export function cafeHref(cafeId: string, userCoords?: { lat: number; lng: number } | null): string {
  const q = userCoords ? `?lat=${userCoords.lat.toFixed(5)}&lng=${userCoords.lng.toFixed(5)}` : "";
  return `/cafes/${encodeURIComponent(cafeId)}${q}`;
}

export function directionsUrl(cafe: Pick<CafeSummary, "id" | "latitude" | "longitude">): string {
  const placeParam = cafe.id.startsWith("demo_") ? "" : `&destination_place_id=${cafe.id}`;
  return `https://www.google.com/maps/dir/?api=1&destination=${cafe.latitude},${cafe.longitude}${placeParam}`;
}
