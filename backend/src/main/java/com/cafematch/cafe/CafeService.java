package com.cafematch.cafe;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.cafematch.cafe.CafeDtos.Amenities;
import com.cafematch.cafe.CafeDtos.Attribution;
import com.cafematch.cafe.CafeDtos.CafeDetails;
import com.cafematch.cafe.CafeDtos.CafeSummary;
import com.cafematch.cafe.CafeDtos.IntelligenceItem;
import com.cafematch.cafe.CafeDtos.PhotoRef;
import com.cafematch.cafe.CafeDtos.PriceRange;
import com.cafematch.common.Geo;
import com.cafematch.enrichment.EnrichmentService;
import com.cafematch.intelligence.Attribute;
import com.cafematch.intelligence.AttributeEstimate;
import com.cafematch.intelligence.CafeIntelligence;
import com.cafematch.owner.FirstPartyEvidence;
import com.cafematch.places.GooglePlace;
import com.cafematch.places.PlacesProvider;
import com.cafematch.recommendation.RecommendationEngine;
import org.springframework.stereotype.Service;

@Service
public class CafeService {

    private static final int LIST_PHOTO_WIDTH = 600;
    private static final int DETAIL_PHOTO_WIDTH = 1200;
    private static final int MAX_DETAIL_PHOTOS = 6;

    private final PlacesProvider places;
    private final EnrichmentService enrichment;
    private final FirstPartyEvidence evidence;

    public CafeService(PlacesProvider places, EnrichmentService enrichment, FirstPartyEvidence evidence) {
        this.places = places;
        this.enrichment = enrichment;
        this.evidence = evidence;
    }

    public List<CafeSummary> nearby(double lat, double lng, int radiusMeters, int limit) {
        List<GooglePlace> found = places.searchNearbyCafes(lat, lng, radiusMeters, limit).stream()
                .filter(p -> p.id() != null && p.location() != null)
                .toList();
        if (enrichment != null) {
            found.forEach(p -> enrichment.enqueue(p.id(), p.websiteUri())); // background: logos and photos
        }
        return found.stream()
                .map(p -> toSummary(p, lat, lng))
                .sorted(Comparator.comparing(CafeSummary::distanceMeters))
                .toList();
    }

    public CafeDetails details(String placeId, Double userLat, Double userLng) {
        GooglePlace p = places.getPlace(placeId);
        if (enrichment != null) {
            enrichment.enqueue(p.id(), p.websiteUri()); // background: logo, official menu, socials
        }
        List<PhotoRef> photos = p.photos() == null ? List.of() : p.photos().stream()
                .limit(MAX_DETAIL_PHOTOS)
                .map(ph -> toPhotoRef(ph, DETAIL_PHOTO_WIDTH))
                .toList();

        return new CafeDetails(
                p.id(),
                text(p.displayName()),
                p.formattedAddress() != null ? p.formattedAddress() : p.shortFormattedAddress(),
                p.location().latitude(),
                p.location().longitude(),
                distance(p, userLat, userLng),
                p.rating(),
                p.userRatingCount(),
                normalizePriceLevel(p.priceLevel()),
                toPriceRange(p.priceRange()),
                p.currentOpeningHours() == null ? null : p.currentOpeningHours().openNow(),
                p.currentOpeningHours() == null ? List.of() : Objects.requireNonNullElse(
                        p.currentOpeningHours().weekdayDescriptions(), List.of()),
                photos,
                p.googleMapsUri(),
                p.websiteUri(),
                p.nationalPhoneNumber(),
                text(p.editorialSummary()),
                new Amenities(p.dineIn(), p.takeout(), p.outdoorSeating(), p.goodForGroups(),
                        p.servesCoffee(), p.servesDessert(), p.servesBreakfast(), p.restroom(), p.reservable()),
                walkMinutes(distance(p, userLat, userLng)),
                intelligence(CafeIntelligence.of(p, evidence.forPlace(p.id()))),
                p.primaryType());
    }

    private static List<IntelligenceItem> intelligence(CafeIntelligence intel) {
        return java.util.Arrays.stream(Attribute.values())
                .map(intel::get)
                .map(CafeService::toItem)
                .toList();
    }

    private static IntelligenceItem toItem(AttributeEstimate e) {
        Integer score = e.score() == null ? null : (int) Math.round(e.score() * 10);
        return new IntelligenceItem(e.attribute().name(), e.attribute().label(), e.attribute().kind().name().toLowerCase(),
                e.value(), e.attribute().kind() == Attribute.Kind.SCALE ? score : null, e.confidence().name(), e.basis());
    }

    /** Null past 45 minutes: that's a ride, and "~95 min walk" helps nobody. */
    private static Integer walkMinutes(Integer meters) {
        return RecommendationEngine.walkableMinutes(meters);
    }

    /** {@code lat}/{@code lng} are the user's position; null leaves distance unknown. */
    public static CafeSummary toSummary(GooglePlace p, Double lat, Double lng) {
        PhotoRef photo = p.photos() == null || p.photos().isEmpty()
                ? null
                : toPhotoRef(p.photos().getFirst(), LIST_PHOTO_WIDTH);
        return new CafeSummary(
                p.id(),
                text(p.displayName()),
                p.shortFormattedAddress(),
                p.location().latitude(),
                p.location().longitude(),
                distance(p, lat, lng),
                p.rating(),
                p.userRatingCount(),
                normalizePriceLevel(p.priceLevel()),
                toPriceRange(p.priceRange()),
                p.currentOpeningHours() == null ? null : p.currentOpeningHours().openNow(),
                photo,
                p.googleMapsUri(),
                p.websiteUri(),
                p.primaryType());
    }

    private static Integer distance(GooglePlace p, Double lat, Double lng) {
        if (lat == null || lng == null || p.location() == null) {
            return null;
        }
        return (int) Math.round(Geo.distanceMeters(lat, lng, p.location().latitude(), p.location().longitude()));
    }

    /** "PRICE_LEVEL_MODERATE" -> "MODERATE"; unspecified -> null. */
    static String normalizePriceLevel(String raw) {
        if (raw == null || raw.equals("PRICE_LEVEL_UNSPECIFIED")) {
            return null;
        }
        return raw.startsWith("PRICE_LEVEL_") ? raw.substring("PRICE_LEVEL_".length()) : raw;
    }

    private static PriceRange toPriceRange(GooglePlace.PriceRange range) {
        if (range == null || (range.startPrice() == null && range.endPrice() == null)) {
            return null;
        }
        GooglePlace.Money any = range.startPrice() != null ? range.startPrice() : range.endPrice();
        Long min = units(range.startPrice());
        // Google's cheapest band starts at 1 (e.g. "৳1–200"), which really means "up to ৳200".
        return new PriceRange(any.currencyCode(), min != null && min <= 1 ? null : min, units(range.endPrice()));
    }

    private static Long units(GooglePlace.Money money) {
        if (money == null || money.units() == null) {
            return null;
        }
        return Long.parseLong(money.units());
    }

    private static PhotoRef toPhotoRef(GooglePlace.Photo photo, int maxWidth) {
        List<Attribution> attributions = photo.authorAttributions() == null ? List.of() : photo.authorAttributions().stream()
                .map(a -> new Attribution(a.displayName(), a.uri()))
                .toList();
        String url = "/api/photos?name=" + URLEncoder.encode(photo.name(), StandardCharsets.UTF_8) + "&maxWidth=" + maxWidth;
        return new PhotoRef(photo.name(), url, photo.widthPx(), photo.heightPx(), attributions);
    }

    private static String text(GooglePlace.LocalizedText t) {
        return t == null ? null : t.text();
    }
}
