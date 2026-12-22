// Mirrors backend com.cafematch.cafe.CafeDtos. `null` always means "unknown", never "no".

export type PriceLevel = "FREE" | "INEXPENSIVE" | "MODERATE" | "EXPENSIVE" | "VERY_EXPENSIVE";

export interface Attribution {
  displayName: string | null;
  uri: string | null;
}

export interface PhotoRef {
  name: string;
  /** Backend-relative URL, e.g. /api/photos?name=... */
  url: string;
  widthPx: number | null;
  heightPx: number | null;
  attributions: Attribution[];
}

export interface PriceRange {
  currency: string | null;
  min: number | null;
  max: number | null;
}

export interface CafeSummary {
  id: string;
  name: string | null;
  address: string | null;
  latitude: number;
  longitude: number;
  distanceMeters: number | null;
  rating: number | null;
  userRatingCount: number | null;
  priceLevel: PriceLevel | null;
  priceRange: PriceRange | null;
  openNow: boolean | null;
  photo: PhotoRef | null;
  googleMapsUri: string | null;
  websiteUri: string | null;
  /** Google's main category ("coffee_shop", "restaurant"...). */
  primaryType?: string | null;
}

export interface Amenities {
  dineIn: boolean | null;
  takeout: boolean | null;
  outdoorSeating: boolean | null;
  goodForGroups: boolean | null;
  servesCoffee: boolean | null;
  servesDessert: boolean | null;
  servesBreakfast: boolean | null;
  restroom: boolean | null;
  reservable: boolean | null;
}

export interface IntelligenceItem {
  key: string;
  label: string;
  kind: "facility" | "scale";
  /** Facilities: true / false / null (unknown). */
  value: boolean | null;
  /** Qualities: 0..10, null when unknown. */
  score: number | null;
  confidence: "HIGH" | "MEDIUM" | "LOW" | "UNKNOWN";
  basis: string | null;
}

export interface CafeDetails extends Omit<CafeSummary, "photo"> {
  openingHours: string[];
  photos: PhotoRef[];
  phone: string | null;
  summary: string | null;
  amenities: Amenities;
  walkMinutes: number | null;
  intelligence: IntelligenceItem[];
}

/** What CafeMatch found on the café's own website (never generated). */
export interface SitePhoto {
  url: string;
  method: "STRUCTURED_DATA" | "SHARE_IMAGE" | "PAGE_IMAGE";
  /** The page it was found on; the credit links here. */
  sourceUrl: string;
}

export interface CafeEnrichment {
  placeId: string;
  status: "NOT_STARTED" | "PENDING" | "DONE" | "NO_WEBSITE" | "BLOCKED" | "FAILED";
  website: string | null;
  logo: { url: string; method: "STRUCTURED_DATA" | "HEADER_IMAGE" | "TOUCH_ICON" | "FAVICON"; sourceUrl: string } | null;
  menu: {
    url: string;
    kind: "PAGE" | "PDF" | "IMAGE" | "ORDERING";
    label: string;
    sourceUrl: string;
    official: boolean;
    year: number | null;
    possiblyOutdated: boolean;
  } | null;
  socials: { network: string; url: string }[];
  /** Photos the café published on its own website (never generated, never from image search). */
  photos: SitePhoto[];
  checkedAt: string;
  note: string | null;
}

export interface FavoriteCafe {
  placeId: string;
  savedAt: string;
  /** Null if the place can no longer be loaded. */
  cafe: CafeSummary | null;
}

export interface AppConfig {
  placesProvider: "google" | "demo";
  authConfigured: boolean;
  aiConfigured: boolean;
}

export interface Coordinates {
  lat: number;
  lng: number;
}
