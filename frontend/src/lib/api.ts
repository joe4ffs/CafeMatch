import type { AppConfig, CafeDetails, CafeEnrichment, CafeSummary, Coordinates, FavoriteCafe } from "@/types/cafe";
import type { ParseResponse, Preferences, RecommendationResponse } from "@/types/recommendation";

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

interface Options {
  method?: "GET" | "POST" | "PUT" | "DELETE";
  body?: unknown;
  /** Supabase access token; required for per-user endpoints. */
  token?: string | null;
  signal?: AbortSignal;
}

async function request<T>(path: string, { method = "GET", body, token, signal }: Options = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (token) headers.Authorization = `Bearer ${token}`;

  let res: Response;
  try {
    res = await fetch(path, { method, headers, signal, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (e) {
    if (signal?.aborted) throw e;
    throw new ApiError("Could not reach CafeMatch. Check your connection.", 0);
  }
  if (!res.ok) {
    // Spring returns RFC 9457 problem details: { title, status, detail }
    const problem = await res.json().catch(() => null);
    const detail = typeof problem?.detail === "string" ? problem.detail : null;
    const fallback =
      res.status === 401
        ? "Please sign in again."
        : res.status >= 500
          ? "CafeMatch is having trouble right now. Please try again in a moment."
          : `Request failed (${res.status})`;
    throw new ApiError(res.status === 401 ? fallback : (detail ?? fallback), res.status);
  }
  return (res.status === 204 ? undefined : await res.json()) as T;
}

const qs = (params: Record<string, string | number | null | undefined>) =>
  new URLSearchParams(
    Object.entries(params).flatMap(([k, v]) => (v == null ? [] : [[k, String(v)]])),
  ).toString();

export const fetchAppConfig = () => request<AppConfig>("/api/config");

export function fetchNearbyCafes({ lat, lng }: Coordinates, radiusMeters: number, limit = 12) {
  return request<CafeSummary[]>(`/api/cafes/nearby?${qs({ lat, lng, radius: radiusMeters, limit })}`);
}

export function fetchCafeDetails(placeId: string, coords: Coordinates | null) {
  return request<CafeDetails>(`/api/cafes/${encodeURIComponent(placeId)}?${qs({ lat: coords?.lat, lng: coords?.lng })}`);
}

export const fetchEnrichment = (placeId: string) =>
  request<CafeEnrichment>(`/api/cafes/${encodeURIComponent(placeId)}/enrichment`);

/** Several cafés in one call (a results page or the Nearby list). */
export const fetchEnrichments = (placeIds: string[]) =>
  request<CafeEnrichment[]>(`/api/cafes/enrichment?ids=${placeIds.map(encodeURIComponent).join(",")}`);

export function fetchRecommendations(coords: Coordinates, preferences: Preferences) {
  return request<RecommendationResponse>("/api/recommendations", {
    method: "POST",
    body: { lat: coords.lat, lng: coords.lng, preferences },
  });
}

export function parsePreferences(text: string) {
  return request<ParseResponse>("/api/recommendations/parse", { method: "POST", body: { text } });
}

export interface LocationSuggestion {
  id: string;
  name: string;
  detail: string | null;
}

export interface ResolvedLocation {
  id: string;
  name: string | null;
  lat: number;
  lng: number;
}

export function suggestLocations(query: string, near: Coordinates | null, session: string, signal?: AbortSignal) {
  return request<LocationSuggestion[]>(
    `/api/locations/suggest?${qs({ q: query, lat: near?.lat, lng: near?.lng, session })}`,
    { signal },
  );
}

export const resolveLocation = (id: string, session: string) =>
  request<ResolvedLocation>(`/api/locations/${encodeURIComponent(id)}?${qs({ session })}`);

export const fetchFavoriteIds = (token: string) => request<string[]>("/api/favorites/ids", { token });

export function fetchFavorites(token: string, coords: Coordinates | null) {
  return request<FavoriteCafe[]>(`/api/favorites?${qs({ lat: coords?.lat, lng: coords?.lng })}`, { token });
}

export function setFavorite(token: string, placeId: string, saved: boolean) {
  return request<void>(`/api/favorites/${encodeURIComponent(placeId)}`, {
    method: saved ? "PUT" : "DELETE",
    token,
  });
}

export type ClaimRole = "OWNER" | "MANAGER" | "STAFF";
export type ClaimStatus = "PENDING" | "APPROVED" | "REJECTED";

export interface OwnerClaim {
  id: string;
  placeId: string;
  cafeName: string;
  role: ClaimRole;
  status: ClaimStatus;
  createdAt: string;
}

export type FactKey =
  | "WIFI"
  | "CHARGING"
  | "OUTDOOR_SEATING"
  | "GROUP_SEATING"
  | "DESSERT"
  | "BREAKFAST"
  | "TAKEAWAY"
  | "QUIETNESS"
  | "STUDY"
  | "LONG_STAY"
  | "COZY"
  | "SOCIAL"
  | "DATE";

export interface CafeFacts {
  placeId: string;
  cafeName: string;
  facts: Partial<Record<FactKey, boolean>>;
}

export interface ClaimForReview extends OwnerClaim {
  phone: string | null;
  note: string | null;
  email: string;
}

export const fetchMe = (token: string) => request<{ email: string | null; admin: boolean }>("/api/me", { token });

export const fetchMyClaims = (token: string) => request<OwnerClaim[]>("/api/owner/claims", { token });

export const submitClaim = (
  token: string,
  claim: { placeId: string; role: ClaimRole; phone: string | null; note: string | null },
) => request<OwnerClaim>("/api/owner/claims", { method: "POST", body: claim, token });

export const fetchCafeFacts = (token: string, placeId: string) =>
  request<CafeFacts>(`/api/owner/cafes/${encodeURIComponent(placeId)}/facts`, { token });

export const saveCafeFacts = (token: string, placeId: string, facts: Partial<Record<FactKey, boolean | null>>) =>
  request<CafeFacts>(`/api/owner/cafes/${encodeURIComponent(placeId)}/facts`, { method: "PUT", body: { facts }, token });

export const fetchClaimsForReview = (token: string) => request<ClaimForReview[]>("/api/admin/claims", { token });

export const decideClaim = (token: string, id: string, approve: boolean) =>
  request<void>(`/api/admin/claims/${encodeURIComponent(id)}/${approve ? "approve" : "reject"}`, {
    method: "POST",
    token,
  });
