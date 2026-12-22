package com.cafematch.places;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Subset of the Google Places (New) Place resource. Only fields listed in a
 * field mask are populated; everything else stays null.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GooglePlace(
        String id,
        LocalizedText displayName,
        String shortFormattedAddress,
        String formattedAddress,
        LatLng location,
        Double rating,
        Integer userRatingCount,
        String priceLevel,
        PriceRange priceRange,
        OpeningHours currentOpeningHours,
        List<Photo> photos,
        String googleMapsUri,
        String websiteUri,
        String nationalPhoneNumber,
        LocalizedText editorialSummary,
        Boolean dineIn,
        Boolean takeout,
        Boolean outdoorSeating,
        Boolean goodForGroups,
        Boolean servesCoffee,
        Boolean servesDessert,
        Boolean servesBreakfast,
        Boolean restroom,
        Boolean reservable,
        List<Review> reviews,
        /** e.g. "coffee_shop", "cafe", "restaurant": what the place mainly is. */
        String primaryType,
        /** "OPERATIONAL", "CLOSED_TEMPORARILY" or "CLOSED_PERMANENTLY". */
        String businessStatus) {

    /** Without type and status (demo data and tests). */
    public GooglePlace(String id, LocalizedText displayName, String shortFormattedAddress, String formattedAddress,
            LatLng location, Double rating, Integer userRatingCount, String priceLevel, PriceRange priceRange,
            OpeningHours currentOpeningHours, List<Photo> photos, String googleMapsUri, String websiteUri,
            String nationalPhoneNumber, LocalizedText editorialSummary, Boolean dineIn, Boolean takeout,
            Boolean outdoorSeating, Boolean goodForGroups, Boolean servesCoffee, Boolean servesDessert,
            Boolean servesBreakfast, Boolean restroom, Boolean reservable, List<Review> reviews) {
        this(id, displayName, shortFormattedAddress, formattedAddress, location, rating, userRatingCount, priceLevel,
                priceRange, currentOpeningHours, photos, googleMapsUri, websiteUri, nationalPhoneNumber,
                editorialSummary, dineIn, takeout, outdoorSeating, goodForGroups, servesCoffee, servesDessert,
                servesBreakfast, restroom, reservable, reviews, null, null);
    }

    /** Google still lists closed places; they must never be recommended. */
    public boolean isOperating() {
        return businessStatus == null || businessStatus.equals("OPERATIONAL");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Review(LocalizedText text, LocalizedText originalText, Double rating) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LocalizedText(String text, String languageCode) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LatLng(double latitude, double longitude) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Money(String currencyCode, String units, Integer nanos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PriceRange(Money startPrice, Money endPrice) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OpeningHours(Boolean openNow, List<String> weekdayDescriptions) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Photo(String name, Integer widthPx, Integer heightPx, List<AuthorAttribution> authorAttributions) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AuthorAttribution(String displayName, String uri, String photoUri) {}
}
