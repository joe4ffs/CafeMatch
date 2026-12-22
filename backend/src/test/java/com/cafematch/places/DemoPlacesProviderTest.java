package com.cafematch.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import com.cafematch.common.Geo;
import com.cafematch.recommendation.Preferences;
import com.cafematch.recommendation.Preferences.Purpose;
import com.cafematch.recommendation.Preferences.Requirement;
import com.cafematch.recommendation.Preferences.Vibe;
import com.cafematch.recommendation.RecommendationEngine;
import com.cafematch.recommendation.RecommendationProperties;
import org.junit.jupiter.api.Test;

class DemoPlacesProviderTest {

    private static final double LAT = 23.7806;
    private static final double LNG = 90.4167;

    private final DemoPlacesProvider demo = new DemoPlacesProvider();

    @Test
    void everyDemoCafeIsLabelledAsDemo() {
        List<GooglePlace> all = demo.searchNearbyForRecommendation(LAT, LNG, 50_000);
        assertThat(all).hasSize(DemoPlacesProvider.TEMPLATES.size());
        assertThat(all).allSatisfy(p -> {
            assertThat(p.displayName().text()).startsWith("Demo ");
            assertThat(p.shortFormattedAddress()).contains("not a real place");
            assertThat(p.id()).matches("[A-Za-z0-9_-]{10,300}"); // passes the controller's placeId validation
        });
    }

    @Test
    void respectsRadiusAndSortsByDistance() {
        List<GooglePlace> near = demo.searchNearbyCafes(LAT, LNG, 1000, 20);
        assertThat(near).isNotEmpty().allSatisfy(p ->
                assertThat(Geo.distanceMeters(LAT, LNG, p.location().latitude(), p.location().longitude())).isLessThanOrEqualTo(1000));
        List<Double> distances = near.stream()
                .map(p -> Geo.distanceMeters(LAT, LNG, p.location().latitude(), p.location().longitude()))
                .toList();
        assertThat(distances).isSorted();
    }

    @Test
    void detailsRoundTripFromId() {
        GooglePlace listed = demo.searchNearbyCafes(LAT, LNG, 3000, 20).getFirst();
        GooglePlace details = demo.getPlace(listed.id());
        assertThat(details.displayName()).isEqualTo(listed.displayName());
        assertThat(details.location().latitude()).isCloseTo(listed.location().latitude(), org.assertj.core.data.Offset.offset(1e-9));
        assertThatThrownBy(() -> demo.getPlace("demo_99_1_1")).isInstanceOf(PlaceNotFoundException.class);
        assertThatThrownBy(() -> demo.getPlace("ChIJnotademoid")).isInstanceOf(PlaceNotFoundException.class);
    }

    @Test
    void engineRanksTheQuietStudyCafeFirstForAStudyRequest() {
        Preferences study = new Preferences(null, Set.of(Vibe.QUIET), Purpose.STUDY, 500, 2.0, Set.of(Requirement.WIFI), null, null);
        var res = new RecommendationEngine(RecommendationProperties.defaults())
                .recommend(demo.searchNearbyForRecommendation(LAT, LNG, 2000), study, LAT, LNG);

        assertThat(res.recommendations().getFirst().cafe().name()).isIn("Demo Quiet Pages Café", "Demo Focus Lab Coffee");
        assertThat(res.excluded()).containsKey("closed now");
    }

    @Test
    void ownerConfirmationOutweighsAReviewAndChangesTheResult() {
        List<GooglePlace> cafes = demo.searchNearbyForRecommendation(LAT, LNG, 2000);
        String beans = cafes.stream().filter(p -> p.displayName().text().equals("Demo Budget Beans")).findFirst().orElseThrow().id();
        Preferences wifi = new Preferences(null, Set.of(), null, null, 2.0, Set.of(Requirement.WIFI), null, null);
        var engine = new RecommendationEngine(RecommendationProperties.defaults());
        java.util.function.Function<Boolean, java.util.Optional<String>> ranked = ownerSaysWifi -> engine
                .recommend(cafes, wifi, LAT, LNG, java.util.Map.of(beans, List.of(new com.cafematch.intelligence.Observation(
                        com.cafematch.intelligence.Attribute.WIFI, ownerSaysWifi,
                        com.cafematch.intelligence.Observation.Source.CAFE_OWNER))))
                .recommendations().stream().map(r -> r.cafe().id()).filter(beans::equals).findFirst();

        // A review says "No wifi"; the owner confirming Wi-Fi (weight 4 vs 1) keeps it in, denying it rules it out.
        assertThat(ranked.apply(true)).contains(beans);
        assertThat(ranked.apply(false)).isEmpty();
    }
}
