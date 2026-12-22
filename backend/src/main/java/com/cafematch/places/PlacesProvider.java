package com.cafematch.places;

import java.util.List;

/**
 * Source of café data. {@link PlacesClient} talks to Google Places (New);
 * {@link DemoPlacesProvider} serves clearly-labelled fictional cafés for local
 * development without a billing-enabled key. Select with
 * {@code cafematch.places.provider=google|demo}.
 */
public interface PlacesProvider {

    List<GooglePlace> searchNearbyCafes(double lat, double lng, double radiusMeters, int maxResults);

    /** Same search, plus the evidence fields (reviews, amenities) the recommendation engine needs. */
    List<GooglePlace> searchNearbyForRecommendation(double lat, double lng, double radiusMeters);

    /**
     * Cafés matching a named area or café ("Gulshan", "North End"), biased towards the user's city.
     * Includes the same evidence fields as {@link #searchNearbyForRecommendation}.
     */
    List<GooglePlace> searchTextForRecommendation(String query, double lat, double lng);

    /**
     * Cafés inside a named area ("Shahbag", "Uttara Sector 7", "Jamuna Future Park"): the area is looked up
     * first, then cafés within it are searched, so results never drift back towards the user.
     */
    AreaResult searchAreaForRecommendation(String area, double lat, double lng);

    /** @param resolvedName Google's name for the area ("Maghbazar" for "moghbazar"), or null if not found */
    record AreaResult(List<GooglePlace> cafes, String resolvedName) {}

    GooglePlace getPlace(String placeId);

    /**
     * Type-ahead suggestions for any place a user might search from: areas, streets, landmarks, cafés.
     * Calls sharing a {@code sessionToken} (one typing session) are billed together with the
     * {@link #resolveLocation} call that ends the session.
     */
    List<LocationSuggestion> suggestLocations(String input, Double lat, Double lng, String sessionToken);

    /** Coordinates for a suggestion the user picked. */
    ResolvedLocation resolveLocation(String id, String sessionToken);

    /** @param detail the secondary line, e.g. "Dhaka, Bangladesh"; may be null */
    record LocationSuggestion(String id, String name, String detail) {}

    record ResolvedLocation(String id, String name, double lat, double lng) {}

    /** Resolves a photo resource name to a URL the browser can load. */
    String resolvePhotoUri(String photoName, int maxWidthPx);

    /** "google" or "demo"; shown to the app so demo data is always labelled. */
    String name();
}
