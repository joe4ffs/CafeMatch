package com.cafematch.recommendation;

import java.util.List;

import com.cafematch.enrichment.EnrichmentService;
import com.cafematch.owner.FirstPartyEvidence;
import com.cafematch.places.GooglePlace;
import com.cafematch.places.PlacesProvider;
import com.cafematch.recommendation.RecommendationDtos.RecommendationResponse;
import org.springframework.stereotype.Service;

/** One Places search per request, then cheap in-process filtering and scoring. */
@Service
public class RecommendationService {

    private final PlacesProvider places;
    private final RecommendationEngine engine;
    private final EnrichmentService enrichment;
    private final FirstPartyEvidence evidence;

    public RecommendationService(PlacesProvider places, RecommendationEngine engine, EnrichmentService enrichment,
            FirstPartyEvidence evidence) {
        this.places = places;
        this.engine = engine;
        this.enrichment = enrichment;
        this.evidence = evidence;
    }

    private static List<GooglePlace> merge(List<GooglePlace> a, List<GooglePlace> b) {
        java.util.Map<String, GooglePlace> byId = new java.util.LinkedHashMap<>();
        java.util.stream.Stream.concat(a.stream(), b.stream())
                .filter(p -> p.id() != null)
                .forEach(p -> byId.putIfAbsent(p.id(), p));
        return List.copyOf(byId.values());
    }

    public RecommendationResponse recommend(double lat, double lng, Preferences prefs) {
        List<GooglePlace> candidates;
        if (prefs.namesACafe()) {
            // A specific café or chain: find it by name, nearest branches first. Distances are from the user.
            candidates = places.searchTextForRecommendation(prefs.place(), lat, lng);
        } else if (prefs.hasPlace()) {
            // An area: look it up, then search inside it, so nearby cafés elsewhere don't creep in.
            candidates = places.searchAreaForRecommendation(prefs.place(), lat, lng).cafes();
        } else {
            double radiusMeters = Math.min(50_000, prefs.distanceKm() * 1000);
            candidates = places.searchNearbyForRecommendation(lat, lng, radiusMeters);
        }
        if (prefs.wantsPopular()) {
            // "Most famous": add the places Google itself ranks as best known for that area. The engine then
            // re-ranks all of them on how many people rate them and how highly, with the user's other wishes.
            String where = prefs.hasPlace() && !prefs.namesACafe() ? " in " + prefs.place() : "";
            candidates = merge(candidates, places.searchTextForRecommendation("famous cafe" + where, lat, lng));
        }
        var firstParty = evidence.forPlaces(candidates.stream().map(GooglePlace::id).filter(java.util.Objects::nonNull).toList());
        RecommendationResponse response = engine.recommend(candidates, prefs, lat, lng, firstParty);
        // Warm the enrichment cache for cafés the user is likely to open next.
        response.recommendations().forEach(r -> enrichment.enqueue(r.cafe().id(), r.cafe().websiteUri()));
        return response;
    }
}
