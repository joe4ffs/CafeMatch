package com.cafematch.cafe;

import java.util.List;

/** Response shapes the app consumes. Built only from real Places data; never invented. */
public final class CafeDtos {

    private CafeDtos() {}

    public record CafeSummary(
            String id,
            String name,
            String address,
            double latitude,
            double longitude,
            Integer distanceMeters,
            Double rating,
            Integer userRatingCount,
            String priceLevel,
            PriceRange priceRange,
            Boolean openNow,
            PhotoRef photo,
            String googleMapsUri,
            String websiteUri,
            /** Google's main category ("coffee_shop", "restaurant"...), or null. */
            String primaryType) {}

    public record CafeDetails(
            String id,
            String name,
            String address,
            double latitude,
            double longitude,
            Integer distanceMeters,
            Double rating,
            Integer userRatingCount,
            String priceLevel,
            PriceRange priceRange,
            Boolean openNow,
            List<String> openingHours,
            List<PhotoRef> photos,
            String googleMapsUri,
            String websiteUri,
            String phone,
            String summary,
            Amenities amenities,
            Integer walkMinutes,
            /** Evidence-backed profile: every attribute, known or not, with confidence and source. */
            List<IntelligenceItem> intelligence,
            String primaryType) {}

    /**
     * One line of the café intelligence profile.
     *
     * @param value facilities: true / false / null (unknown)
     * @param score qualities: 0..10, null when unknown
     */
    public record IntelligenceItem(String key, String label, String kind, Boolean value, Integer score,
            String confidence, String basis) {}

    /** Null means "unknown", which the UI must not display as "no". */
    public record Amenities(
            Boolean dineIn,
            Boolean takeout,
            Boolean outdoorSeating,
            Boolean goodForGroups,
            Boolean servesCoffee,
            Boolean servesDessert,
            Boolean servesBreakfast,
            Boolean restroom,
            Boolean reservable) {}

    public record PriceRange(String currency, Long min, Long max) {}

    /** {@code url} points at our backend proxy, so the Places key stays server-side. */
    public record PhotoRef(String name, String url, Integer widthPx, Integer heightPx, List<Attribution> attributions) {}

    public record Attribution(String displayName, String uri) {}
}
