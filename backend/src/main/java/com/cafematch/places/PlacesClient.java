package com.cafematch.places;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import com.cafematch.common.Geo;
import com.cafematch.common.QuotaExceededException;
import com.cafematch.common.UpstreamException;
import com.cafematch.config.PlacesProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Thin wrapper over Google Places API (New). Field masks are kept minimal
 * because the requested fields determine the billing SKU.
 */
@Component
@ConditionalOnProperty(name = "cafematch.places.provider", havingValue = "google", matchIfMissing = true)
public class PlacesClient implements PlacesProvider {

    /** Fields needed for the result list. */
    static final String NEARBY_FIELD_MASK = String.join(",",
            "places.id",
            "places.displayName",
            "places.shortFormattedAddress",
            "places.location",
            "places.rating",
            "places.userRatingCount",
            "places.priceLevel",
            "places.priceRange",
            "places.currentOpeningHours.openNow",
            "places.photos",
            "places.googleMapsUri",
            "places.websiteUri",
            "places.primaryType",
            "places.businessStatus");

    /**
     * List fields plus the evidence the recommendation engine scores on:
     * amenities and review text (reviews are a pricier SKU, so only used here).
     */
    static final String RECOMMEND_FIELD_MASK = NEARBY_FIELD_MASK + "," + String.join(",",
            "places.editorialSummary",
            "places.reviews",
            "places.outdoorSeating",
            "places.goodForGroups",
            "places.servesCoffee",
            "places.servesDessert",
            "places.servesBreakfast",
            "places.takeout",
            "places.dineIn");

    /** Extra fields requested only when the user opens a cafe. */
    static final String DETAILS_FIELD_MASK = String.join(",",
            "id", "displayName", "formattedAddress", "shortFormattedAddress", "location",
            "rating", "userRatingCount", "priceLevel", "priceRange", "currentOpeningHours",
            "photos", "googleMapsUri", "websiteUri", "nationalPhoneNumber", "editorialSummary",
            "dineIn", "takeout", "outdoorSeating", "goodForGroups", "servesCoffee",
            "servesDessert", "servesBreakfast", "restroom", "reservable", "reviews", "primaryType", "businessStatus");

    /**
     * Details without the "Atmosphere" fields (reviews, summary, amenities), which are billed at the
     * highest tier and have their own, smaller daily quota. Used when that quota runs out.
     */
    static final String DETAILS_LIGHT_FIELD_MASK = String.join(",",
            "id", "displayName", "formattedAddress", "shortFormattedAddress", "location",
            "rating", "userRatingCount", "priceLevel", "priceRange", "currentOpeningHours",
            "photos", "googleMapsUri", "websiteUri", "nationalPhoneNumber", "primaryType", "businessStatus");

    static final List<String> CAFE_TYPES = List.of("cafe", "coffee_shop");

    private static final Logger log = LoggerFactory.getLogger(PlacesClient.class);

    private static UpstreamException failure(String what, int status) {
        return status == 429
                ? new QuotaExceededException(what + " failed: Google's daily quota is used up (HTTP 429)")
                : new UpstreamException(what + " failed: HTTP " + status);
    }

    private final RestClient restClient;
    private final PlacesProperties props;

    public PlacesClient(@Qualifier("placesRestClient") RestClient restClient, PlacesProperties props) {
        this.restClient = restClient;
        this.props = props;
    }

    @Override
    public List<GooglePlace> searchNearbyCafes(double lat, double lng, double radiusMeters, int maxResults) {
        return searchNearby(lat, lng, radiusMeters, maxResults, NEARBY_FIELD_MASK);
    }

    /**
     * Google returns at most 20 per search, and "nearest 20" alone misses the well-loved café 800 m away.
     * So we ask twice in parallel (nearest and most popular) and merge, giving the engine up to 40 to rank.
     */
    @Override
    public List<GooglePlace> searchNearbyForRecommendation(double lat, double lng, double radiusMeters) {
        return merge(parallel(
                () -> searchNearby(lat, lng, radiusMeters, 20, RECOMMEND_FIELD_MASK, "POPULARITY"),
                () -> searchNearby(lat, lng, radiusMeters, 20, RECOMMEND_FIELD_MASK, "DISTANCE")));
    }

    private final ExecutorService searches = Executors.newVirtualThreadPerTaskExecutor();

    @SafeVarargs
    private List<List<GooglePlace>> parallel(Supplier<List<GooglePlace>>... calls) {
        List<Future<List<GooglePlace>>> futures = java.util.Arrays.stream(calls)
                .map(c -> searches.submit(c::get))
                .toList();
        List<List<GooglePlace>> results = new ArrayList<>();
        for (Future<List<GooglePlace>> f : futures) {
            try {
                results.add(f.get());
            } catch (ExecutionException e) {
                throw e.getCause() instanceof RuntimeException r ? r : new UpstreamException("Places search failed", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new UpstreamException("Interrupted during Places search", e);
            }
        }
        return results;
    }

    /** Concatenates, keeping the first occurrence of each place. */
    static List<GooglePlace> merge(List<List<GooglePlace>> lists) {
        Set<String> seen = new HashSet<>();
        List<GooglePlace> merged = new ArrayList<>();
        lists.stream().flatMap(List::stream).filter(p -> p.id() != null && seen.add(p.id())).forEach(merged::add);
        return merged;
    }

    /** "Gulshan" alone would also find banks and parks; say what we want unless the user already did. */
    private static final Pattern MENTIONS_CAFE =
            Pattern.compile("(?iu)\\b(cafe|café|caffe|caffè|coffee|tea|bakery)\\b|ক্যাফে|কফি");

    /** Bias (not restrict) to the user's surroundings, so "Gulshan" means the Gulshan in their city. */
    static final double TEXT_BIAS_RADIUS_M = 30_000;

    /** Two pages (up to 40): a chain like North End alone has 11 branches, and we still want other options. */
    @Override
    public List<GooglePlace> searchTextForRecommendation(String query, double lat, double lng) {
        try {
            return searchText(query, lat, lng, RECOMMEND_FIELD_MASK);
        } catch (QuotaExceededException e) {
            log.warn("{}; retrying without reviews and amenities", e.getMessage());
            return searchText(query, lat, lng, NEARBY_FIELD_MASK);
        }
    }

    private List<GooglePlace> searchText(String query, double lat, double lng, String fieldMask) {
        requireKey();
        String textQuery = MENTIONS_CAFE.matcher(query).find() ? query : query + " cafe";
        List<GooglePlace> all = new ArrayList<>();
        String pageToken = null;
        for (int page = 0; page < 2; page++) {
            Map<String, Object> body = new java.util.HashMap<>(Map.of(
                    "textQuery", textQuery,
                    "includedType", "cafe",
                    "pageSize", 20,
                    "locationBias", Map.of(
                            "circle", Map.of(
                                    "center", Map.of("latitude", lat, "longitude", lng),
                                    "radius", TEXT_BIAS_RADIUS_M))));
            if (pageToken != null) {
                body.put("pageToken", pageToken);
            }
            NearbyResponse response = call(() -> restClient.post()
                    .uri("/v1/places:searchText")
                    // nextPageToken is a top-level field, so it has to be in the mask too.
                    .header("X-Goog-FieldMask", fieldMask + ",nextPageToken")
                    .body(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw failure("Places text search", res.getStatusCode().value());
                    })
                    .body(NearbyResponse.class));
            if (response == null || response.places() == null) {
                break;
            }
            all.addAll(response.places());
            pageToken = response.nextPageToken();
            if (pageToken == null || pageToken.isBlank()) {
                break;
            }
        }
        return merge(List.of(all)).stream().filter(PlacesClient::usable).toList();
    }

    /** Cheap lookup of the area itself: where it is and how big. */
    static final String AREA_FIELD_MASK = "places.displayName,places.location,places.viewport,places.types";
    static final double MIN_AREA_RADIUS_M = 800;
    static final double MAX_AREA_RADIUS_M = 2_000;
    static final double BIG_DISTRICT_CORE_M = 1_500;
    /** Fewer than this in the area (after merging) and we look a little wider once. */
    static final int ENOUGH_CAFES = 15;

    @Override
    public AreaResult searchAreaForRecommendation(String area, double lat, double lng) {
        requireKey();
        Map<String, Object> body = Map.of(
                "textQuery", area,
                "pageSize", 1,
                "locationBias", Map.of(
                        "circle", Map.of(
                                "center", Map.of("latitude", lat, "longitude", lng),
                                "radius", TEXT_BIAS_RADIUS_M)));
        AreaResponse response = call(() -> restClient.post()
                .uri("/v1/places:searchText")
                .header("X-Goog-FieldMask", AREA_FIELD_MASK)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places area lookup", res.getStatusCode().value());
                })
                .body(AreaResponse.class));

        AreaPlace found = response == null || response.places() == null || response.places().isEmpty()
                ? null : response.places().getFirst();
        // Not a place Google knows, or it's actually a café ("Crimson Cup"): search by name instead.
        if (found == null || found.location() == null || found.isCafe()) {
            return new AreaResult(searchTextForRecommendation(area, lat, lng), null);
        }

        double radius = found.radiusMeters();
        double cLat = found.location().latitude();
        double cLng = found.location().longitude();
        // Popular and central cafés of the area, in parallel.
        List<GooglePlace> cafes = merge(parallel(
                () -> searchNearby(cLat, cLng, radius, 20, RECOMMEND_FIELD_MASK, "POPULARITY"),
                () -> searchNearby(cLat, cLng, radius, 20, RECOMMEND_FIELD_MASK, "DISTANCE")));
        if (cafes.size() < ENOUGH_CAFES) {
            // Few cafés listed in the area itself: add the closest ones around it (by distance, so a
            // popular neighbouring district doesn't take over), keeping the area's own cafés first.
            cafes = merge(List.of(cafes, searchNearby(cLat, cLng, radius * 2, 20, RECOMMEND_FIELD_MASK, "DISTANCE")));
        }
        String name = found.displayName() == null ? null : found.displayName().text();
        return new AreaResult(cafes, name);
    }

    private List<GooglePlace> searchNearby(double lat, double lng, double radiusMeters, int maxResults, String fieldMask) {
        return searchNearby(lat, lng, radiusMeters, maxResults, fieldMask, "DISTANCE");
    }

    private List<GooglePlace> searchNearby(double lat, double lng, double radiusMeters, int maxResults, String fieldMask,
            String rankPreference) {
        try {
            return searchNearbyOnce(lat, lng, radiusMeters, maxResults, fieldMask, rankPreference);
        } catch (QuotaExceededException e) {
            if (!fieldMask.equals(NEARBY_FIELD_MASK)) {
                // Out of the evidence tier's quota: still show cafés, just without reviews and amenities.
                log.warn("{}; retrying without reviews and amenities", e.getMessage());
                try {
                    return searchNearbyOnce(lat, lng, radiusMeters, maxResults, NEARBY_FIELD_MASK, rankPreference);
                } catch (QuotaExceededException again) {
                    log.warn("{}; using text search instead", again.getMessage());
                }
            } else {
                log.warn("{}; using text search instead", e.getMessage());
            }
            // Nearby search's daily quota is gone; text search has its own. Same area, same cafés, mostly.
            return cafesInCircleByText(lat, lng, radiusMeters, rankPreference);
        }
    }

    /** "cafe" restricted to the circle's bounding box, then trimmed back to the circle. One page. */
    private List<GooglePlace> cafesInCircleByText(double lat, double lng, double radiusMeters, String rankPreference) {
        requireKey();
        double dLat = radiusMeters / 111_320.0;
        double dLng = radiusMeters / (111_320.0 * Math.cos(Math.toRadians(lat)));
        Map<String, Object> body = Map.of(
                "textQuery", "cafe",
                "includedType", "cafe",
                "pageSize", 20,
                "rankPreference", "DISTANCE".equals(rankPreference) ? "DISTANCE" : "RELEVANCE",
                "locationRestriction", Map.of("rectangle", Map.of(
                        "low", Map.of("latitude", lat - dLat, "longitude", lng - dLng),
                        "high", Map.of("latitude", lat + dLat, "longitude", lng + dLng))));
        NearbyResponse response = call(() -> restClient.post()
                .uri("/v1/places:searchText")
                .header("X-Goog-FieldMask", NEARBY_FIELD_MASK)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places text search", res.getStatusCode().value());
                })
                .body(NearbyResponse.class));
        return response == null || response.places() == null ? List.of() : response.places().stream()
                .filter(PlacesClient::usable)
                .filter(p -> p.location() != null && Geo.distanceMeters(lat, lng,
                        p.location().latitude(), p.location().longitude()) <= radiusMeters)
                .toList();
    }

    private List<GooglePlace> searchNearbyOnce(double lat, double lng, double radiusMeters, int maxResults,
            String fieldMask, String rankPreference) {
        requireKey();
        Map<String, Object> body = Map.of(
                "includedTypes", CAFE_TYPES,
                "maxResultCount", maxResults,
                "rankPreference", rankPreference,
                "locationRestriction", Map.of(
                        "circle", Map.of(
                                "center", Map.of("latitude", lat, "longitude", lng),
                                "radius", radiusMeters)));

        NearbyResponse response = call(() -> restClient.post()
                .uri("/v1/places:searchNearby")
                .header("X-Goog-FieldMask", fieldMask)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places nearby search", res.getStatusCode().value());
                })
                .body(NearbyResponse.class));

        return response == null || response.places() == null ? List.of() : response.places().stream()
                .filter(PlacesClient::usable)
                .toList();
    }

    /** Open for business and actually a café. */
    static boolean usable(GooglePlace p) {
        return p.isOperating() && !looksLikeInternetCafe(p);
    }

    private static final Pattern NOT_A_CAFE =
            Pattern.compile("\\b(computer|computers|cyber|internet|printing|photocopy)\\b", Pattern.CASE_INSENSITIVE);

    /**
     * Google tags cyber cafés and computer shops as "cafe" too (e.g. "M.A COMPUTER" in Gulshan,
     * with types [cafe, food]). Their names give them away.
     */
    static boolean looksLikeInternetCafe(GooglePlace p) {
        return p.displayName() != null && p.displayName().text() != null
                && NOT_A_CAFE.matcher(p.displayName().text()).find();
    }

    @Override
    public GooglePlace getPlace(String placeId) {
        try {
            return getPlace(placeId, DETAILS_FIELD_MASK);
        } catch (QuotaExceededException e) {
            log.warn("{}; retrying without reviews and amenities", e.getMessage());
            return getPlace(placeId, DETAILS_LIGHT_FIELD_MASK);
        }
    }

    private GooglePlace getPlace(String placeId, String fieldMask) {
        requireKey();
        return call(() -> restClient.get()
                .uri("/v1/places/{id}", placeId)
                .header("X-Goog-FieldMask", fieldMask)
                .retrieve()
                .onStatus(status -> status.value() == 404, (req, res) -> {
                    throw new PlaceNotFoundException(placeId);
                })
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places details", res.getStatusCode().value());
                })
                .body(GooglePlace.class));
    }

    /**
     * Resolves a photo resource name ("places/X/photos/Y") to a short-lived
     * googleusercontent URL that does not contain our API key.
     */
    @Override
    public String resolvePhotoUri(String photoName, int maxWidthPx) {
        requireKey();
        PhotoMedia media = call(() -> restClient.get()
                .uri(props.baseUrl() + "/v1/" + photoName + "/media?maxWidthPx={w}&skipHttpRedirect=true", maxWidthPx)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new UpstreamException("Places photo failed: HTTP " + res.getStatusCode().value());
                })
                .body(PhotoMedia.class));
        if (media == null || media.photoUri() == null) {
            throw new UpstreamException("Places photo response had no photoUri");
        }
        return media.photoUri();
    }

    /** Biases suggestions towards the user without excluding places elsewhere (the API's maximum). */
    static final double SUGGEST_BIAS_RADIUS_M = 50_000;
    static final String SUGGEST_FIELD_MASK =
            "suggestions.placePrediction.placeId,suggestions.placePrediction.structuredFormat";
    /** Essentials-tier fields only: a picked suggestion costs the cheapest Place Details SKU. */
    static final String LOCATION_FIELD_MASK = "id,location,shortFormattedAddress";

    @Override
    public List<LocationSuggestion> suggestLocations(String input, Double lat, Double lng, String sessionToken) {
        requireKey();
        Map<String, Object> body = new HashMap<>();
        body.put("input", input);
        if (sessionToken != null) body.put("sessionToken", sessionToken);
        if (lat != null && lng != null) {
            body.put("locationBias", Map.of("circle", Map.of(
                    "center", Map.of("latitude", lat, "longitude", lng),
                    "radius", SUGGEST_BIAS_RADIUS_M)));
        }
        AutocompleteResponse response = call(() -> restClient.post()
                .uri("/v1/places:autocomplete")
                .header("X-Goog-FieldMask", SUGGEST_FIELD_MASK)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places autocomplete", res.getStatusCode().value());
                })
                .body(AutocompleteResponse.class));
        if (response == null || response.suggestions() == null) return List.of();
        return response.suggestions().stream()
                .map(AutocompleteSuggestion::placePrediction)
                .filter(p -> p != null && p.placeId() != null && p.structuredFormat() != null
                        && p.structuredFormat().mainText() != null)
                .map(p -> new LocationSuggestion(p.placeId(), p.structuredFormat().mainText().text(),
                        p.structuredFormat().secondaryText() == null ? null : p.structuredFormat().secondaryText().text()))
                .toList();
    }

    @Override
    public ResolvedLocation resolveLocation(String id, String sessionToken) {
        requireKey();
        LocationDetails details = call(() -> restClient.get()
                .uri(b -> {
                    b.path("/v1/places/{id}");
                    if (sessionToken != null) b.queryParam("sessionToken", sessionToken);
                    return b.build(id);
                })
                .header("X-Goog-FieldMask", LOCATION_FIELD_MASK)
                .retrieve()
                .onStatus(status -> status.value() == 404 || status.value() == 400, (req, res) -> {
                    throw new PlaceNotFoundException(id);
                })
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw failure("Places location lookup", res.getStatusCode().value());
                })
                .body(LocationDetails.class));
        if (details == null || details.location() == null) throw new PlaceNotFoundException(id);
        return new ResolvedLocation(id, details.shortFormattedAddress(),
                details.location().latitude(), details.location().longitude());
    }

    @Override
    public String name() {
        return "google";
    }

    private void requireKey() {
        if (!props.hasApiKey()) {
            throw new UpstreamException("GOOGLE_PLACES_API_KEY is not configured");
        }
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            throw new UpstreamException("Places API unreachable: " + e.getMessage(), e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AutocompleteResponse(List<AutocompleteSuggestion> suggestions) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AutocompleteSuggestion(PlacePrediction placePrediction) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PlacePrediction(String placeId, StructuredFormat structuredFormat) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StructuredFormat(FormattedText mainText, FormattedText secondaryText) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FormattedText(String text) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LocationDetails(String id, GooglePlace.LatLng location, String shortFormattedAddress) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NearbyResponse(List<GooglePlace> places, String nextPageToken) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PhotoMedia(String name, String photoUri) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AreaResponse(List<AreaPlace> places) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AreaPlace(GooglePlace.LocalizedText displayName, GooglePlace.LatLng location, Viewport viewport,
            List<String> types) {

        boolean isCafe() {
            return types != null && types.stream().anyMatch(CAFE_TYPES::contains);
        }

        /** Half the viewport's diagonal, or 0 when Google gave no viewport. */
        double halfDiagonalMeters() {
            if (viewport == null || viewport.low() == null || viewport.high() == null) {
                return 0;
            }
            return Geo.distanceMeters(viewport.low().latitude(), viewport.low().longitude(),
                    viewport.high().latitude(), viewport.high().longitude()) / 2;
        }

        /**
         * Search radius: the area's own size, kept between a few streets and a district's core. A district
         * larger than that ("Old Dhaka" spans ~11 km, Uttara ~6 km) keeps to a tighter core, because by
         * popularity its busy edge (Dhanmondi, for Old Dhaka) would otherwise fill the list.
         */
        double radiusMeters() {
            double half = halfDiagonalMeters();
            return half > MAX_AREA_RADIUS_M ? BIG_DISTRICT_CORE_M : Math.max(MIN_AREA_RADIUS_M, half);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Viewport(GooglePlace.LatLng low, GooglePlace.LatLng high) {}
}
