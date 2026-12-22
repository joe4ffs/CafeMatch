package com.cafematch.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import com.cafematch.intelligence.Confidence;
import com.cafematch.places.GooglePlace;
import com.cafematch.places.GooglePlace.LatLng;
import com.cafematch.places.GooglePlace.LocalizedText;
import com.cafematch.places.GooglePlace.Money;
import com.cafematch.places.GooglePlace.OpeningHours;
import com.cafematch.places.GooglePlace.PriceRange;
import com.cafematch.places.GooglePlace.Review;
import com.cafematch.recommendation.Preferences.Mood;
import com.cafematch.recommendation.Preferences.PlaceKind;
import com.cafematch.recommendation.Preferences.Purpose;
import com.cafematch.recommendation.Preferences.Requirement;
import com.cafematch.recommendation.Preferences.Vibe;
import com.cafematch.recommendation.RecommendationDtos.Alternative;
import com.cafematch.recommendation.RecommendationDtos.Factor;
import com.cafematch.recommendation.RecommendationDtos.Recommendation;
import com.cafematch.recommendation.RecommendationDtos.RecommendationResponse;
import org.junit.jupiter.api.Test;

class RecommendationEngineTest {

    // User in Gulshan, Dhaka. 0.001 deg latitude is ~111 m.
    private static final double LAT = 23.7806;
    private static final double LNG = 90.4167;

    private final RecommendationEngine engine = new RecommendationEngine(RecommendationProperties.defaults());

    private static final Preferences STUDY_UNDER_500 = new Preferences(
            Mood.TIRED, Set.of(Vibe.QUIET), Purpose.STUDY, 500, 2.0, Set.of(Requirement.WIFI), null, null);

    private static final GooglePlace QUIET = place("quiet", 0.012, 4.4, 200, true, bdt(200, 450),
            "Quiet and calm, great to study with a laptop. Good wifi.",
            "Peaceful place, I come here to study.",
            "Stayed for hours, nobody rushes you.");
    private static final GooglePlace LOUD = place("loud", 0.009, 4.9, 900, true, bdt(300, 480),
            "Very loud and crowded but amazing coffee.",
            "Noisy on weekends.");

    @Test
    void quietStudyCafeBeatsHigherRatedLoudOne() {
        RecommendationResponse res = engine.recommend(List.of(LOUD, QUIET), STUDY_UNDER_500, LAT, LNG);

        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("quiet", "loud");
        Recommendation top = res.recommendations().getFirst();
        assertThat(top.reasons()).anyMatch(r -> r.contains("fits your ৳500 budget"));
        assertThat(top.reasons()).anyMatch(r -> r.contains("recent reviews say it's quiet"));
        assertThat(res.recommendations().get(1).caveats()).contains("Reviews mention noise or crowds");
    }

    @Test
    void explainsTheScoreWithWeightedFactorsStrengthDrawbackAndConfidence() {
        Recommendation top = engine.recommend(List.of(QUIET, LOUD), STUDY_UNDER_500, LAT, LNG).recommendations().getFirst();

        assertThat(top.factors()).extracting(Factor::key)
                .contains("distance", "budget", "vibe:QUIET", "purpose", "must", "rating");
        assertThat(top.factors().stream().mapToInt(Factor::weight).sum()).isBetween(98, 102);
        assertThat(top.factors()).filteredOn(f -> f.key().equals("vibe:QUIET")).singleElement()
                .satisfies(f -> assertThat(f.detail()).isEqualTo("2 of 3 recent reviews"));
        assertThat(top.strongest()).contains("Quietness");
        assertThat(top.walkMinutes()).isBetween(20, 24); // ~1.33 km * 1.3 / 80 m/min
        assertThat(top.confidence().level()).isEqualTo(Confidence.HIGH);
        assertThat(top.confidence().signals()).isGreaterThanOrEqualTo(6);
    }

    @Test
    void whyNotExplainsTheHigherRatedCloserCafe() {
        RecommendationResponse res = engine.recommend(List.of(QUIET, LOUD), STUDY_UNDER_500, LAT, LNG);

        assertThat(res.whyNot()).isNotNull();
        assertThat(res.whyNot().cafeId()).isEqualTo("loud");
        assertThat(res.whyNot().text())
                .contains("rated higher (4.9 vs 4.4)")
                .contains("ranked lower")
                .contains("reviews mention noise or crowds");
    }

    @Test
    void studyingShiftsWeightTowardFitAndAwayFromStars() {
        RecommendationResponse study = engine.recommend(List.of(QUIET), STUDY_UNDER_500, LAT, LNG);
        Preferences quick = new Preferences(null, null, Purpose.QUICK_COFFEE, null, 2.0, null, null, null);
        RecommendationResponse coffee = engine.recommend(List.of(QUIET), quick, LAT, LNG);

        assertThat(study.priorities()).contains("Because you want to study");
        assertThat(coffee.priorities()).contains("being close counts most");
        int studyRating = weightOf(study.recommendations().getFirst(), "rating");
        int studyPurpose = weightOf(study.recommendations().getFirst(), "purpose");
        assertThat(studyPurpose).isGreaterThan(studyRating);
        assertThat(weightOf(coffee.recommendations().getFirst(), "distance"))
                .isGreaterThan(weightOf(coffee.recommendations().getFirst(), "purpose"));
    }

    @Test
    void hardRequirementExcludesOnSolidEvidenceButNiceToHaveNeverDoes() {
        GooglePlace indoor = withOutdoor(place("indoor", 0.003, 4.5, 100, true, null), false); // Google says no
        GooglePlace garden = withOutdoor(place("garden", 0.004, 4.5, 100, true, null), true);

        Preferences required = new Preferences(null, null, null, null, 2.0, Set.of(Requirement.OUTDOOR_SEATING), null, null);
        RecommendationResponse hard = engine.recommend(List.of(indoor, garden), required, LAT, LNG);
        assertThat(hard.recommendations()).extracting(r -> r.cafe().id()).containsExactly("garden");
        assertThat(hard.excluded()).containsEntry("no outdoor seating", 1);

        Preferences wanted = new Preferences(null, null, null, null, 2.0, null, Set.of(Requirement.OUTDOOR_SEATING), null);
        RecommendationResponse soft = engine.recommend(List.of(indoor, garden), wanted, LAT, LNG);
        assertThat(soft.recommendations()).extracting(r -> r.cafe().id()).containsExactly("garden", "indoor");
        assertThat(soft.excluded()).isEmpty();
    }

    @Test
    void aSingleNegativeReviewIsACaveatNotAnExclusion() {
        GooglePlace oneComplaint = place("one", 0.004, 4.2, 80, true, null, "There is no wifi here.");
        Preferences needWifi = new Preferences(null, null, null, null, 2.0, Set.of(Requirement.WIFI), null, null);

        RecommendationResponse res = engine.recommend(List.of(oneComplaint), needWifi, LAT, LNG);

        assertThat(res.recommendations()).hasSize(1);
        assertThat(res.recommendations().getFirst().caveats()).contains("Wi-Fi not confirmed");
    }

    @Test
    void offersQuieterCheaperAndCloserAlternatives() {
        GooglePlace balanced = place("balanced", 0.008, 4.6, 400, true, bdt(250, 450),
                "Nice coffee, decent place.", "Good for studying.", "Quiet enough.");
        GooglePlace library = place("library", 0.015, 4.3, 90, true, bdt(300, 480),
                "Very quiet, peaceful.", "Silent and calm, like a library.", "So quiet and calm.");
        GooglePlace cheap = place("cheap", 0.012, 4.0, 60, true, bdt(60, 200), "Cheap tea.");
        GooglePlace nextDoor = place("nextdoor", 0.002, 4.1, 70, true, bdt(200, 400), "Fine for a quick cup.");
        Preferences study = new Preferences(null, null, Purpose.STUDY, 500, 2.0, null, null, null);

        RecommendationResponse res = engine.recommend(List.of(balanced, library, cheap, nextDoor), study, LAT, LNG);

        String top = res.recommendations().getFirst().cafe().id();
        assertThat(res.alternatives()).extracting(Alternative::kind).contains("cheaper", "closer");
        assertThat(res.alternatives()).extracting(a -> a.match().cafe().id()).doesNotContain(top).doesNotHaveDuplicates();
        assertThat(res.alternatives()).filteredOn(a -> a.kind().equals("cheaper")).singleElement()
                .satisfies(a -> assertThat(a.reason()).isEqualTo("Typical spend ৳60–200"));
    }

    @Test
    void hardFiltersRemoveFarClosedAndOverBudgetCafes() {
        GooglePlace ok = place("ok", 0.005, 4.2, 50, true, null);
        GooglePlace far = place("far", 0.030, 4.8, 500, true, null);        // ~3.3 km > 2 km
        GooglePlace closed = place("closed", 0.004, 4.8, 500, false, null);
        GooglePlace pricey = place("pricey", 0.006, 4.8, 500, true, bdt(800, 1500));

        RecommendationResponse res = engine.recommend(List.of(ok, far, closed, pricey), STUDY_UNDER_500, LAT, LNG);

        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("ok");
        assertThat(res.excluded()).containsEntry("too far", 1).containsEntry("closed now", 1).containsEntry("over budget", 1);
        assertThat(res.candidatesFound()).isEqualTo(4);
    }

    @Test
    void unknownDataIsNeutralAndNeverClaimed() {
        GooglePlace bare = place("bare", 0.005, null, null, null, null);

        Recommendation r = engine.recommend(List.of(bare), STUDY_UNDER_500, LAT, LNG).recommendations().getFirst();

        assertThat(r.reasons()).singleElement().asString().contains("m away");
        assertThat(r.caveats()).contains("Wi-Fi not confirmed");
        assertThat(r.factors()).filteredOn(f -> f.key().equals("vibe:QUIET")).singleElement()
                .satisfies(f -> {
                    assertThat(f.score()).isEqualTo(50);
                    assertThat(f.detail()).isEqualTo("No evidence yet");
                });
        assertThat(r.confidence().level()).isEqualTo(Confidence.UNKNOWN);
    }

    @Test
    void moodExplainsItselfWithoutDiagnosing() {
        Preferences tired = new Preferences(Mood.TIRED, null, null, null, null, null, null, null);
        assertThat(tired.effectiveVibes()).containsExactlyInAnyOrder(Vibe.QUIET, Vibe.COZY);

        RecommendationResponse res = engine.recommend(List.of(), tired, LAT, LNG);
        assertThat(res.notes().getFirst()).isEqualTo("You said you're feeling tired, so we favored quiet and cozy places.");
        assertThat(res.whyNot()).isNull();
        assertThat(res.alternatives()).isEmpty();
    }

    @Test
    void neverReturnsMoreThanMaxResults() {
        List<GooglePlace> many = java.util.stream.IntStream.range(0, 14)
                .mapToObj(i -> place("c" + i, 0.001 * (i + 1), 4.0, 30, true, null))
                .toList();
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null);

        assertThat(engine.recommend(many, any, LAT, LNG).recommendations()).hasSize(10);
    }

    @Test
    void aFewPerfectRatingsDontBeatAThousandGreatOnes() {
        GooglePlace teaStall = named("stall", "Rahim Tea Stall", "Dhaka", true, 5.0, 3);
        GooglePlace loved = named("loved", "Hobnob Coffee", "Dhaka", true, 4.5, 2500);
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null);

        assertThat(engine.recommend(List.of(teaStall, loved), any, LAT, LNG).recommendations())
                .extracting(r -> r.cafe().id()).containsExactly("loved", "stall");
        assertThat(RecommendationEngine.adjustedRating(5.0, 3)).isBetween(4.15, 4.25);
        assertThat(RecommendationEngine.adjustedRating(4.5, 2500)).isBetween(4.49, 4.5);
    }

    @Test
    void askingForTheFamousOnesPutsTheBestKnownFirst() {
        GooglePlace famous = named("gj", "Gloria Jean's Coffees", "Dhaka", true, 4.4, 9205);
        GooglePlace famous2 = named("tb", "Tabaq Coffee", "Dhaka", true, 4.5, 4722);
        GooglePlace littleKnown = named("new", "2BROS CAFE", "Dhaka", true, 4.6, 68);
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null, "Gulshan", PlaceKind.AREA);
        Preferences famousOnes = any.withPopular(true);

        RecommendationResponse res = engine.recommend(List.of(littleKnown, famous2, famous), famousOnes, LAT, LNG);
        // Both famous ones before the little-known one; Tabaq edges ahead on rating, as on Google.
        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("tb", "gj", "new");
        assertThat(res.priorities()).contains("best-known");
        assertThat(res.recommendations().getFirst().reasons()).anyMatch(r -> r.contains("best-known cafés around"));
        // Without asking, a small, highly rated café can still win.
        assertThat(engine.recommend(List.of(littleKnown, famous2, famous), any, LAT, LNG).recommendations())
                .extracting(r -> r.cafe().id()).first().isNotEqualTo("gj");
    }

    @Test
    void anUnratedShopNeverOutranksAWellRatedCafe() {
        GooglePlace unrated = named("unrated", "Riaz store", "Dhaka", true, 0, 0);
        GooglePlace rated = named("rated", "A Tale of Brew", "Dhaka", true, 4.5, 296);
        GooglePlace noRating = new GooglePlace("none", new LocalizedText("Palace", "en"), null, null,
                new LatLng(LAT + 0.004, LNG), null, null, null, null, new OpeningHours(true, null), null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, List.of());
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null);

        RecommendationResponse res = engine.recommend(List.of(unrated, noRating, rated), any, LAT, LNG);
        assertThat(res.recommendations().getFirst().cafe().id()).isEqualTo("rated");
        assertThat(res.recommendations()).allSatisfy(r -> assertThat(r.matchScore()).isLessThan(100));
        assertThat(res.recommendations().get(1).caveats()).contains("No ratings yet");
    }

    @Test
    void tenResultsAreTenChoicesNotOneChainRepeated() {
        List<GooglePlace> places = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            places.add(named("ne" + i, "NORTH END Coffee Roasters Branch " + i, "Dhaka", true, 4.8, 900));
        }
        for (int i = 0; i < 10; i++) {
            places.add(named("o" + i, "Cafe Number" + i, "Dhaka", true, 4.2, 100));
        }
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null);

        List<Recommendation> recs = engine.recommend(places, any, LAT, LNG).recommendations();
        assertThat(recs).hasSize(10);
        assertThat(recs).filteredOn(r -> r.cafe().name().startsWith("NORTH END")).hasSize(2);

        // Asking for the chain by name lifts the limit.
        Preferences northEnd = new Preferences(null, null, null, null, 5.0, null, null, null, "North End", PlaceKind.CAFE);
        assertThat(engine.recommend(places, northEnd, LAT, LNG).recommendations())
                .filteredOn(r -> r.cafe().name().startsWith("NORTH END")).hasSize(6);
    }

    @Test
    void aRealCafeBeatsARestaurantThatAlsoServesTea() {
        GooglePlace cafe = typed("cafe", "coffee_shop");
        GooglePlace restaurant = typed("resto", "restaurant");
        Preferences any = new Preferences(null, null, null, null, 5.0, null, null, null);

        RecommendationResponse res = engine.recommend(List.of(restaurant, cafe), any, LAT, LNG);
        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("cafe", "resto");
        assertThat(res.recommendations().get(1).caveats()).contains("Mainly a restaurant, not a café");
    }

    private static GooglePlace typed(String id, String primaryType) {
        GooglePlace p = named(id, id, "Dhaka", true, 4.4, 300);
        return new GooglePlace(p.id(), p.displayName(), p.shortFormattedAddress(), p.formattedAddress(), p.location(),
                p.rating(), p.userRatingCount(), null, null, p.currentOpeningHours(), null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, List.of(), primaryType, "OPERATIONAL");
    }

    // ---- fixtures ----

    private static int weightOf(Recommendation r, String key) {
        return r.factors().stream().filter(f -> f.key().equals(key)).findFirst().orElseThrow().weight();
    }

    private static PriceRange bdt(long min, long max) {
        return new PriceRange(new Money("BDT", String.valueOf(min), 0), new Money("BDT", String.valueOf(max), 0));
    }

    private static GooglePlace place(String id, double latOffset, Double rating, Integer count, Boolean openNow,
            PriceRange price, String... reviews) {
        List<Review> rs = java.util.Arrays.stream(reviews)
                .map(t -> new Review(new LocalizedText(t, "en"), null, 5.0))
                .toList();
        return new GooglePlace(id, new LocalizedText(id, "en"), null, null, new LatLng(LAT + latOffset, LNG),
                rating, count, null, price, openNow == null ? null : new OpeningHours(openNow, null), null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, rs);
    }

    @Test
    void namedAreaIgnoresDistanceFromTheUser() {
        GooglePlace far = place("far", 0.06, 4.5, 300, true, null); // ~6.7 km, beyond the 2 km default
        Preferences nearby = new Preferences(null, null, null, null, null, null, null, null);
        Preferences inBanani = new Preferences(null, null, null, null, null, null, null, null, "Banani", PlaceKind.AREA);

        assertThat(engine.recommend(List.of(far), nearby, LAT, LNG).recommendations()).isEmpty();
        RecommendationResponse res = engine.recommend(List.of(far), inBanani, LAT, LNG);
        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("far");
        assertThat(res.recommendations().getFirst().factors()).extracting(Factor::key).doesNotContain("distance");
        assertThat(res.notes()).anyMatch(n -> n.contains("“Banani”"));
    }

    @Test
    void theCafeTheUserNamedComesFirstEvenWhenClosed() {
        GooglePlace northEnd = named("ne", "North End Coffee Roasters", "Road 35, Gulshan 2, Dhaka", false, 4.1);
        GooglePlace other = named("other", "Brew Lab", "Road 11, Banani, Dhaka", true, 4.9);
        Preferences prefs = new Preferences(null, null, null, null, null, null, null, null, "north end", PlaceKind.CAFE);

        RecommendationResponse res = engine.recommend(List.of(other, northEnd), prefs, LAT, LNG);

        assertThat(res.recommendations()).extracting(r -> r.cafe().id()).containsExactly("ne", "other");
        assertThat(res.recommendations().getFirst().caveats()).contains("Closed right now");
        assertThat(res.notes()).anyMatch(n -> n.startsWith("North End Coffee Roasters is the café you named"));
    }

    @Test
    void anAreaNameInsideACafeNameIsNotTreatedAsThatCafe() {
        GooglePlace localGulshan = named("lg", "The Local Coffee Gulshan", "Road 90, Gulshan 2, Dhaka", true, 4.0);
        GooglePlace smiths = named("sm", "Smith's Caffè Regalo", "Gulshan Ave, Dhaka", true, 4.3);

        assertThat(RecommendationEngine.isNamedCafe(localGulshan, "Gulshan")).isFalse();
        assertThat(RecommendationEngine.isNamedCafe(smiths, "smiths caffe")).isFalse(); // "smith s" after normalizing
        assertThat(RecommendationEngine.isNamedCafe(smiths, "Smith's Caffe")).isTrue();
        assertThat(RecommendationEngine.isNamedCafe(smiths, "regalo")).isTrue();
    }

    @Test
    void anAreaSearchNeverPinsACafeNamedAfterTheArea() {
        // Google's short address often leaves out the neighbourhood, so the name check alone would pin this.
        GooglePlace bianca = named("bc", "Biancaffé Gulshan", "House 37, Road 35, Dhaka", true, 4.2);
        GooglePlace other = named("o", "Brew Lab", "Road 11, Dhaka", true, 4.8);

        for (Preferences p : List.of(
                new Preferences(null, null, null, null, null, null, null, null, "Gulshan", PlaceKind.AREA),
                new Preferences(null, null, null, null, null, null, null, null, "gulshan 2", null))) {
            RecommendationResponse res = engine.recommend(List.of(bianca, other), p, LAT, LNG);
            assertThat(res.recommendations().getFirst().cafe().id()).isEqualTo("o"); // better rated wins
            assertThat(res.notes().getFirst()).startsWith("Showing cafés for");
        }
    }

    private static GooglePlace named(String id, String name, String address, boolean openNow, double rating) {
        return named(id, name, address, openNow, rating, 200);
    }

    private static GooglePlace named(String id, String name, String address, boolean openNow, double rating,
            int ratingCount) {
        return new GooglePlace(id, new LocalizedText(name, "en"), address, address, new LatLng(LAT + 0.004, LNG),
                rating, ratingCount, null, null, new OpeningHours(openNow, null), null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, List.of());
    }

    private static GooglePlace withOutdoor(GooglePlace p, boolean outdoor) {
        return new GooglePlace(p.id(), p.displayName(), null, null, p.location(), p.rating(), p.userRatingCount(),
                null, p.priceRange(), p.currentOpeningHours(), null, null, null, null, null, null, null, outdoor,
                null, null, null, null, null, null, p.reviews());
    }
}
