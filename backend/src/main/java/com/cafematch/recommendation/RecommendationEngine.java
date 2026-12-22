package com.cafematch.recommendation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.cafematch.cafe.CafeDtos.CafeSummary;
import com.cafematch.cafe.CafeService;
import com.cafematch.intelligence.Attribute;
import com.cafematch.intelligence.AttributeEstimate;
import com.cafematch.intelligence.CafeIntelligence;
import com.cafematch.intelligence.Observation;
import com.cafematch.intelligence.Confidence;
import com.cafematch.places.GooglePlace;
import com.cafematch.recommendation.Preferences.Purpose;
import com.cafematch.recommendation.Preferences.Requirement;
import com.cafematch.recommendation.Preferences.Vibe;
import com.cafematch.recommendation.RecommendationDtos.Alternative;
import com.cafematch.recommendation.RecommendationDtos.DataConfidence;
import com.cafematch.recommendation.RecommendationDtos.Factor;
import com.cafematch.recommendation.RecommendationDtos.Recommendation;
import com.cafematch.recommendation.RecommendationDtos.RecommendationResponse;
import com.cafematch.recommendation.RecommendationDtos.WhyNot;
import org.springframework.stereotype.Component;

/**
 * Deterministic, explainable recommender. The AI never ranks.
 *
 * <ol>
 *   <li>Build each café's evidence-backed {@link CafeIntelligence}.</li>
 *   <li>Hard constraints remove cafés (too far, closed, over budget, known to lack a must-have).</li>
 *   <li>Soft preferences are scored as weighted factors; weights shift with the request's intent.</li>
 *   <li>Every factor carries its evidence, so the score, strengths, drawback, "why not" and
 *       alternatives can all be explained. Unknown evidence is neutral and never claimed.</li>
 * </ol>
 */
@Component
public class RecommendationEngine {

    static final double UNKNOWN = 0.5;
    private static final double WALK_METERS_PER_MIN = 80;
    private static final double STREET_DETOUR = 1.3;

    private final RecommendationProperties props;

    public RecommendationEngine(RecommendationProperties props) {
        this.props = props;
    }

    /** Internal: a scored café with what we know about it. */
    record Scored(Recommendation rec, CafeIntelligence intel, Map<String, Factor> factors) {
        CafeSummary cafe() {
            return rec.cafe();
        }
    }

    public RecommendationResponse recommend(List<GooglePlace> places, Preferences prefs, double lat, double lng) {
        return recommend(places, prefs, lat, lng, Map.of());
    }

    /** @param firstParty CafeMatch's own evidence per place id (owner confirmations, visitor feedback) */
    public RecommendationResponse recommend(List<GooglePlace> places, Preferences prefs, double lat, double lng,
            Map<String, List<Observation>> firstParty) {
        Weights weights = Weights.forRequest(props.weights(), prefs);
        Map<String, Integer> excluded = new LinkedHashMap<>();
        List<Scored> scored = new ArrayList<>();

        Set<String> named = new HashSet<>();
        for (GooglePlace place : places) {
            if (place.id() == null || place.location() == null) {
                continue;
            }
            CafeSummary cafe = CafeService.toSummary(place, lat, lng);
            CafeIntelligence intel = CafeIntelligence.of(place, firstParty.getOrDefault(place.id(), List.of()));
            // The café the user asked for by name always shows; its drawbacks become caveats instead.
            boolean isNamed = prefs.namesACafe() && isNamedCafe(place, prefs.place());
            String rejection = isNamed ? null : hardFilter(cafe, intel, prefs);
            if (rejection != null) {
                excluded.merge(rejection, 1, Integer::sum);
                continue;
            }
            if (isNamed) {
                named.add(cafe.id());
            }
            scored.add(score(cafe, intel, prefs, weights));
        }

        // The café the user named comes first; for a chain, its nearest branch leads.
        Comparator<Scored> byDistance = Comparator.comparing(s -> s.cafe().distanceMeters(),
                Comparator.nullsLast(Comparator.naturalOrder()));
        scored.sort(Comparator.comparing((Scored s) -> !named.contains(s.cafe().id()))
                .thenComparing((a, b) -> named.contains(a.cafe().id()) ? byDistance.compare(a, b) : 0)
                .thenComparing(Comparator.comparingInt((Scored s) -> s.rec().matchScore()).reversed())
                .thenComparing(byDistance));

        List<Recommendation> top = diverse(scored, named, props.maxResults()).stream().map(Scored::rec).toList();
        return new RecommendationResponse(
                top,
                places.size(),
                excluded,
                weights.explanation(),
                scored.isEmpty() ? null : whyNot(scored),
                scored.isEmpty() ? List.of() : alternatives(scored),
                notes(prefs, scored.stream().filter(s -> named.contains(s.cafe().id())).findFirst().orElse(null),
                        named.size()));
    }

    /** At most this many branches of one chain in the list, so ten results are ten real choices. */
    static final int MAX_PER_CHAIN = 2;

    /**
     * Best first, but skipping a third branch of the same chain (unless the user asked for that chain).
     * If skipping leaves the list short, the skipped branches fill it back up rather than showing fewer.
     */
    static List<Scored> diverse(List<Scored> ranked, Set<String> named, int limit) {
        Map<String, Integer> perChain = new java.util.HashMap<>();
        List<Scored> picked = new ArrayList<>();
        List<Scored> skipped = new ArrayList<>();
        for (Scored s : ranked) {
            if (picked.size() == limit) {
                break;
            }
            int n = perChain.merge(chainKey(s.cafe().name()), 1, Integer::sum);
            if (n <= MAX_PER_CHAIN || named.contains(s.cafe().id())) {
                picked.add(s);
            } else {
                skipped.add(s);
            }
        }
        for (Scored s : skipped) {
            if (picked.size() == limit) {
                break;
            }
            picked.add(s);
        }
        return picked;
    }

    /** "NORTH END coffee roasters Cityscape" and "North End Coffee Roasters Dhanmondi" -> "north end". */
    static String chainKey(String name) {
        String[] words = normalize(name).replaceFirst("^the ", "").split(" ");
        return words.length >= 2 ? words[0] + " " + words[1] : words[0];
    }

    /**
     * True when the user typed this café's name ("north end" -> "North End Coffee Roasters"), rather than
     * an area. A search for "Gulshan" must not pin "The Local Coffee Gulshan", so a match that is also
     * part of the café's address counts as an area.
     */
    static boolean isNamedCafe(GooglePlace place, String query) {
        String q = normalize(query);
        String name = place.displayName() == null ? "" : normalize(place.displayName().text());
        if (q.length() < 3 || name.isEmpty()) {
            return false;
        }
        String address = normalize(Objects.requireNonNullElse(place.formattedAddress(),
                Objects.requireNonNullElse(place.shortFormattedAddress(), "")));
        boolean nameMatches = (" " + name + " ").contains(" " + q + " ") || (name.length() >= 4 && q.contains(name));
        return nameMatches && !address.contains(q);
    }

    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{N}]+");

    /** "Smith's Caffè" -> "smith s caffe": lower case, accents dropped, punctuation as spaces. */
    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String plain = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return NON_ALNUM.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ").strip();
    }

    // ---- Hard constraints ----------------------------------------------------------------------

    /** Returns the exclusion reason, or null if the café stays in. */
    String hardFilter(CafeSummary cafe, CafeIntelligence intel, Preferences prefs) {
        // With a named place the user chose where to go, so distance from them is shown but never filters.
        if (!prefs.hasPlace() && cafe.distanceMeters() != null && cafe.distanceMeters() > prefs.distanceKm() * 1000) {
            return "too far";
        }
        if (prefs.requireOpen() && Boolean.FALSE.equals(cafe.openNow())) {
            return "closed now";
        }
        Long minPrice = bdt(cafe) ? cafe.priceRange().min() : null;
        if (prefs.budgetMax() != null && minPrice != null && minPrice > prefs.budgetMax()) {
            return "over budget";
        }
        for (Requirement req : prefs.requirementSet()) {
            AttributeEstimate est = intel.get(attributeOf(req));
            // Only exclude on solid evidence; a single complaining review is a caveat, not a verdict.
            boolean knownMissing = Boolean.FALSE.equals(est.value())
                    && (est.confidence() == Confidence.HIGH || est.confidence() == Confidence.MEDIUM);
            if (knownMissing) {
                return "no " + attributeOf(req).label().toLowerCase(Locale.ROOT);
            }
        }
        return null;
    }

    // ---- Scoring -------------------------------------------------------------------------------

    Scored score(CafeSummary cafe, CafeIntelligence intel, Preferences prefs, Weights w) {
        List<WeightedFactor> factors = new ArrayList<>();

        distanceFactor(cafe, prefs).ifPresent(f -> factors.add(new WeightedFactor(f, w.distance())));
        if (prefs.budgetMax() != null) {
            factors.add(new WeightedFactor(budgetFactor(cafe, prefs.budgetMax()), w.budget()));
        }
        Set<Vibe> vibes = prefs.effectiveVibes();
        for (Vibe vibe : vibes) {
            factors.add(new WeightedFactor(vibeFactor(vibe, intel), w.atmosphere() / vibes.size()));
        }
        if (prefs.purpose() != null) {
            factors.add(new WeightedFactor(purposeFactor(prefs.purpose(), intel), w.purpose()));
        }
        if (!prefs.requirementSet().isEmpty()) {
            factors.add(new WeightedFactor(amenityFactor("must", "Must-haves", prefs.requirementSet(), intel, 0.4), w.mustHaves()));
        }
        if (!prefs.niceToHaveSet().isEmpty()) {
            factors.add(new WeightedFactor(amenityFactor("nice", "Nice-to-haves", prefs.niceToHaveSet(), intel, UNKNOWN), w.niceToHave()));
        }
        ratingFactor(cafe).ifPresent(f -> factors.add(new WeightedFactor(f, w.rating())));
        cafeFitFactor(cafe).ifPresent(f -> factors.add(new WeightedFactor(f, CAFE_FIT_WEIGHT)));
        factors.add(new WeightedFactor(popularityFactor(cafe), w.popularity()));

        double totalWeight = factors.stream().mapToDouble(WeightedFactor::weight).sum();
        double score = factors.stream().mapToDouble(f -> f.weight() * f.score()).sum() / totalWeight;

        List<Factor> visible = factors.stream()
                .map(f -> new Factor(f.key(), f.label(), pct(f.score()), (int) Math.round(f.weight() / totalWeight * 100),
                        f.detail(), f.score() < 0.45 ? f.concern() : null))
                .sorted(Comparator.comparingInt(Factor::weight).reversed())
                .toList();

        List<String> caveats = caveats(cafe, factors, prefs, intel);
        Recommendation rec = new Recommendation(
                cafe,
                pct(score),
                walkableMinutes(cafe.distanceMeters()),
                visible,
                strongest(factors),
                drawback(factors, caveats),
                confidence(cafe, intel, prefs),
                reasons(cafe, factors),
                caveats);
        return new Scored(rec, intel, visible.stream().collect(Collectors.toMap(Factor::key, Function.identity())));
    }

    /** A factor during scoring: exact 0..1 score plus the user-facing text. */
    record WeightedFactor(String key, String label, double score, double weight, String detail, String concern,
            String reason) {
        WeightedFactor(RawFactor f, double weight) {
            this(f.key(), f.label(), f.score(), weight, f.detail(), f.concern(), f.reason());
        }
    }

    /** @param reason positive evidence sentence shown in "Why this café?", or null */
    record RawFactor(String key, String label, double score, String detail, String concern, String reason) {}

    private Optional<RawFactor> distanceFactor(CafeSummary cafe, Preferences prefs) {
        if (cafe.distanceMeters() == null || prefs.hasPlace()) {
            return Optional.empty();
        }
        double ratio = cafe.distanceMeters() / (prefs.distanceKm() * 1000);
        String where = formatDistance(cafe.distanceMeters()) + " · about " + walkMinutes(cafe.distanceMeters()) + " min walk";
        String reason = formatDistance(cafe.distanceMeters()) + " away · about " + walkMinutes(cafe.distanceMeters()) + " min walk";
        return Optional.of(new RawFactor("distance", "Distance", clamp(1.0 - 0.7 * ratio), where,
                "Near the edge of your distance", reason));
    }

    private RawFactor budgetFactor(CafeSummary cafe, int budgetMax) {
        if (bdt(cafe) && (cafe.priceRange().min() != null || cafe.priceRange().max() != null)) {
            Long max = cafe.priceRange().max();
            String range = formatRange(cafe.priceRange().min(), max);
            if (max != null && max <= budgetMax) {
                return new RawFactor("budget", "Budget", 1.0, "Typical spend " + range, null,
                        "Typical spend " + range + " fits your ৳" + budgetMax + " budget");
            }
            // min <= budget is guaranteed by the hard filter
            return new RawFactor("budget", "Budget", 0.6, "Typical spend " + range,
                    "Some items may be over your ৳" + budgetMax + " budget", null);
        }
        String level = cafe.priceLevel();
        if (level == null) {
            return new RawFactor("budget", "Budget", UNKNOWN, "Prices not listed", null, null);
        }
        double score = switch (level) {
            case "FREE", "INEXPENSIVE" -> 0.9;
            case "MODERATE" -> budgetMax >= 400 ? 0.8 : 0.5;
            case "EXPENSIVE" -> budgetMax >= 1000 ? 0.6 : 0.25;
            default -> budgetMax >= 2000 ? 0.5 : 0.1;
        };
        String label = level.charAt(0) + level.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
        return new RawFactor("budget", "Budget", score, "Google lists prices as " + label,
                "Prices may exceed ৳" + budgetMax, score >= 0.8 ? "Google lists prices as " + label : null);
    }

    private RawFactor vibeFactor(Vibe vibe, CafeIntelligence intel) {
        Attribute attribute = switch (vibe) {
            case QUIET -> Attribute.QUIETNESS;
            case COZY -> Attribute.COZY;
            case LIVELY -> Attribute.SOCIAL;
            case ROMANTIC -> Attribute.DATE;
        };
        AttributeEstimate est = intel.get(attribute);
        double score = est.scoreOrNeutral();
        if (vibe == Vibe.LIVELY && Boolean.TRUE.equals(intel.get(Attribute.GROUP_SEATING).value())) {
            score = Math.max(score, 0.7);
        }
        return new RawFactor("vibe:" + vibe.name(), attribute.label(), score, detail(est), concernFor(attribute),
                positiveSentence(est));
    }

    private RawFactor purposeFactor(Purpose purpose, CafeIntelligence intel) {
        List<Attribute> parts = switch (purpose) {
            case STUDY, WORK -> List.of(Attribute.STUDY, Attribute.WIFI, Attribute.QUIETNESS, Attribute.LONG_STAY);
            case READ -> List.of(Attribute.QUIETNESS, Attribute.COZY, Attribute.LONG_STAY);
            case SOCIALIZE -> List.of(Attribute.GROUP_SEATING, Attribute.SOCIAL);
            case DATE -> List.of(Attribute.DATE, Attribute.COZY);
            case RELAX -> List.of(Attribute.QUIETNESS, Attribute.COZY, Attribute.LONG_STAY);
            case QUICK_COFFEE -> List.of(Attribute.TAKEAWAY);
        };
        String label = switch (purpose) {
            case STUDY -> "Study-friendly";
            case WORK -> "Work-friendly";
            case READ -> "Good for reading";
            case SOCIALIZE -> "Good for friends";
            case DATE -> "Date-friendly";
            case RELAX -> "Good for relaxing";
            case QUICK_COFFEE -> "Quick coffee";
        };
        List<AttributeEstimate> estimates = parts.stream().map(intel::get).toList();
        double score = estimates.stream().mapToDouble(AttributeEstimate::scoreOrNeutral).average().orElse(UNKNOWN);
        List<String> known = estimates.stream()
                .filter(AttributeEstimate::isKnown)
                .map(e -> e.attribute().label() + " (" + e.basis() + ")")
                .toList();
        String detail = known.isEmpty() ? "No direct evidence yet" : String.join(", ", known.subList(0, Math.min(2, known.size())));
        String reason = estimates.stream()
                .filter(e -> e.isKnown() && e.scoreOrNeutral() >= 0.7)
                .findFirst()
                .map(RecommendationEngine::positiveSentence)
                .orElse(null);
        // Name the real negative evidence when there is some (e.g. noise), not just "low score".
        String concern = estimates.stream()
                .filter(e -> e.isKnown() && e.scoreOrNeutral() < 0.4)
                .findFirst()
                .map(e -> concernFor(e.attribute()))
                .orElse("Little evidence it's " + label.toLowerCase(Locale.ROOT));
        return new RawFactor("purpose", label, score, detail, concern, reason);
    }

    private RawFactor amenityFactor(String key, String label, Set<Requirement> reqs, CafeIntelligence intel, double unknownScore) {
        List<String> details = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        String reason = null;
        double total = 0;
        for (Requirement req : reqs) {
            AttributeEstimate est = intel.get(attributeOf(req));
            String name = est.attribute().label();
            if (Boolean.TRUE.equals(est.value())) {
                total += est.confidence() == Confidence.LOW ? 0.8 : 1.0;
                details.add(name + (est.confidence() == Confidence.LOW ? " likely" : " confirmed"));
                if (reason == null) {
                    reason = positiveSentence(est);
                }
            } else if (Boolean.FALSE.equals(est.value())) {
                total += 0.1;
                details.add(name + ": " + est.basis() + " say no");
                missing.add(name);
            } else {
                total += unknownScore;
                details.add(name + " not confirmed");
                missing.add(name);
            }
        }
        String concern = missing.isEmpty() ? null : String.join(", ", missing) + " not confirmed";
        return new RawFactor(key, label, total / reqs.size(), String.join(" · ", details), concern, reason);
    }

    /** Typical Dhaka café rating, and how many ratings it takes before a café's own average dominates. */
    static final double PRIOR_RATING = 4.1;
    static final double PRIOR_WEIGHT = 25;

    /**
     * Bayesian average: a 5.0 from 3 people is mostly unknown (~4.2), while 4.6 from 3,000 is solid (~4.6).
     * Plain stars, as a map shows them, would put the three-review tea stall first.
     */
    static double adjustedRating(double rating, int count) {
        return (PRIOR_WEIGHT * PRIOR_RATING + count * rating) / (PRIOR_WEIGHT + count);
    }

    /**
     * Always scored. Leaving unrated places out of the rating would average them over fewer factors and
     * put an unknown shop at 100%; instead "no ratings" counts as a typical café (the prior) and says so.
     */
    private Optional<RawFactor> ratingFactor(CafeSummary cafe) {
        if (cafe.rating() == null || cafe.userRatingCount() == null || cafe.userRatingCount() == 0) {
            double score = clamp((PRIOR_RATING - 3.6) / 1.2);
            return Optional.of(new RawFactor("rating", "Rating", score, "No ratings yet", "No ratings yet", null));
        }
        int count = cafe.userRatingCount();
        // 3.6 -> 0, 4.2 -> 0.5, 4.8+ -> 1: the range Dhaka cafés actually spread over.
        double score = clamp((adjustedRating(cafe.rating(), count) - 3.6) / 1.2);
        String detail = String.format(Locale.ROOT, "%.1f from %,d ratings", cafe.rating(), count);
        String reason = cafe.rating() >= 4.3 && count >= 20
                ? String.format(Locale.ROOT, "Rated %.1f by %,d people", cafe.rating(), count) : null;
        return Optional.of(new RawFactor("rating", "Rating", score, detail, "Mixed ratings", reason));
    }

    static final double CAFE_FIT_WEIGHT = 0.08;
    /** How well known a café is always counts a little; asking for "famous" makes it count most. */
    static final double POPULARITY_WEIGHT = 0.06;
    static final double POPULAR_REQUEST_WEIGHT = 0.45;
    /** Ratings at which a café counts as fully "well known" in Dhaka (the famous ones have 2,000-9,000). */
    static final double WELL_KNOWN_RATINGS = 5_000;

    /** Log scale: 50 ratings ~0.46, 500 ~0.73, 5,000 = 1. Unrated places score 0 here and say so. */
    static RawFactor popularityFactor(CafeSummary cafe) {
        int count = cafe.userRatingCount() == null ? 0 : cafe.userRatingCount();
        double score = clamp(Math.log10(count + 1) / Math.log10(WELL_KNOWN_RATINGS + 1));
        String detail = count == 0 ? "No ratings yet" : String.format(Locale.ROOT, "%,d ratings", count);
        String reason = count >= 1_000
                ? String.format(Locale.ROOT, "One of the best-known cafés around (%,d ratings)", count) : null;
        return new RawFactor("popularity", "How well known", score, detail, "Few people have rated it", reason);
    }

    private static final Set<String> CAFES = Set.of("coffee_shop", "cafe", "tea_house", "cat_cafe", "dog_cafe");
    private static final Set<String> CAFE_ADJACENT = Set.of("bakery", "cake_shop", "dessert_shop", "ice_cream_shop",
            "bistro", "confectionery", "juice_shop", "book_store", "coffee_roastery");

    /** A real café beats a restaurant that also serves tea; Google's search type "cafe" includes both. */
    static Optional<RawFactor> cafeFitFactor(CafeSummary cafe) {
        String type = cafe.primaryType();
        if (type == null) {
            return Optional.empty();
        }
        String label = type.replace('_', ' ');
        if (CAFES.contains(type)) {
            return Optional.of(new RawFactor("cafe", "Café fit", 1.0, "Listed as a " + label, null, null));
        }
        if (CAFE_ADJACENT.contains(type)) {
            return Optional.of(new RawFactor("cafe", "Café fit", 0.75, "Listed as a " + label, null, null));
        }
        return Optional.of(new RawFactor("cafe", "Café fit", 0.35, "Listed as a " + label,
                "Mainly a " + label + ", not a café", null));
    }

    // ---- Explanations --------------------------------------------------------------------------

    private static List<String> reasons(CafeSummary cafe, List<WeightedFactor> factors) {
        List<String> reasons = factors.stream()
                .filter(f -> f.reason() != null && f.score() >= 0.7)
                .sorted(Comparator.comparingDouble((WeightedFactor f) -> f.weight() * f.score()).reversed())
                .map(WeightedFactor::reason)
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        if (Boolean.TRUE.equals(cafe.openNow())) {
            reasons.add("Open now");
        }
        return reasons.stream().limit(5).toList();
    }

    private static List<String> caveats(CafeSummary cafe, List<WeightedFactor> factors, Preferences prefs, CafeIntelligence intel) {
        List<String> caveats = new ArrayList<>();
        // Only a café the user named gets past the open-now filter while closed; say so first.
        if (prefs.requireOpen() && Boolean.FALSE.equals(cafe.openNow())) {
            caveats.add("Closed right now");
        }
        factors.stream()
                .filter(f -> f.score() < 0.45 && f.concern() != null)
                .sorted(Comparator.comparingDouble((WeightedFactor f) -> f.weight() * (1 - f.score())).reversed())
                .forEach(f -> caveats.add(f.concern()));
        for (Requirement req : prefs.requirementSet()) {
            AttributeEstimate est = intel.get(attributeOf(req));
            if (!Boolean.TRUE.equals(est.value())) {
                caveats.add(est.attribute().label() + " not confirmed");
            }
        }
        if (prefs.budgetMax() != null && !bdt(cafe) && cafe.priceLevel() == null) {
            caveats.add("Prices not listed");
        }
        if (cafe.openNow() == null) {
            caveats.add("Opening hours not available");
        }
        return caveats.stream().distinct().limit(3).toList();
    }

    /** The two preference factors that fit best, e.g. "Quietness + Study-friendly". */
    private static String strongest(List<WeightedFactor> factors) {
        List<String> best = factors.stream()
                .filter(f -> f.score() >= 0.75 && !f.key().equals("distance") && !f.key().equals("rating") && !f.key().equals("budget"))
                .sorted(Comparator.comparingDouble((WeightedFactor f) -> f.weight() * f.score()).reversed())
                .map(WeightedFactor::label)
                .limit(2)
                .toList();
        return best.isEmpty() ? null : String.join(" + ", best);
    }

    private static String drawback(List<WeightedFactor> factors, List<String> caveats) {
        return factors.stream()
                .filter(f -> f.score() < 0.5 && f.concern() != null)
                .max(Comparator.comparingDouble(f -> f.weight() * (1 - f.score())))
                .map(WeightedFactor::concern)
                .orElse(caveats.isEmpty() ? null : caveats.getFirst());
    }

    /** Counts evidence relevant to this request: attributes asked about, plus price, rating and hours. */
    private static DataConfidence confidence(CafeSummary cafe, CafeIntelligence intel, Preferences prefs) {
        Set<Attribute> relevant = java.util.EnumSet.noneOf(Attribute.class);
        prefs.effectiveVibes().forEach(v -> relevant.add(switch (v) {
            case QUIET -> Attribute.QUIETNESS;
            case COZY -> Attribute.COZY;
            case LIVELY -> Attribute.SOCIAL;
            case ROMANTIC -> Attribute.DATE;
        }));
        if (prefs.purpose() == Purpose.STUDY || prefs.purpose() == Purpose.WORK) {
            relevant.addAll(List.of(Attribute.STUDY, Attribute.WIFI, Attribute.LONG_STAY));
        }
        prefs.requirementSet().forEach(r -> relevant.add(attributeOf(r)));
        prefs.niceToHaveSet().forEach(r -> relevant.add(attributeOf(r)));
        int signals = relevant.stream().mapToInt(a -> intel.get(a).signals()).sum();
        if (cafe.priceRange() != null || cafe.priceLevel() != null) {
            signals++;
        }
        if (cafe.userRatingCount() != null && cafe.userRatingCount() >= 20) {
            signals++;
        }
        if (cafe.openNow() != null) {
            signals++;
        }
        return new DataConfidence(Confidence.fromSignals(signals), signals);
    }

    /** Why the most tempting other café (higher rated or clearly closer) is not first. */
    static WhyNot whyNot(List<Scored> scored) {
        Scored top = scored.getFirst();
        CafeSummary t = top.cafe();
        Scored rival = scored.stream().skip(1)
                .filter(s -> higherRated(s.cafe(), t) || clearlyCloser(s.cafe(), t))
                .max(Comparator.comparingDouble((Scored s) -> higherRated(s.cafe(), t) ? s.cafe().rating() : 0)
                        .thenComparing(s -> -Objects.requireNonNullElse(s.cafe().distanceMeters(), Integer.MAX_VALUE)))
                .orElse(null);
        if (rival == null) {
            return null;
        }
        CafeSummary r = rival.cafe();
        List<String> advantages = new ArrayList<>();
        if (clearlyCloser(r, t)) {
            advantages.add("closer (" + formatDistance(r.distanceMeters()) + " vs " + formatDistance(t.distanceMeters()) + ")");
        }
        if (higherRated(r, t)) {
            advantages.add(String.format(Locale.ROOT, "rated higher (%.1f vs %.1f)", r.rating(), t.rating()));
        }

        Factor biggestGap = null;
        double gap = 0;
        for (Factor tf : top.factors().values()) {
            Factor rf = rival.factors().get(tf.key());
            if (rf == null || tf.key().equals("distance") || tf.key().equals("rating")) {
                continue;
            }
            double g = (tf.score() - rf.score()) * tf.weight();
            if (g > gap) {
                gap = g;
                biggestGap = rf;
            }
        }
        String because;
        if (biggestGap != null && top.factors().get(biggestGap.key()).score() - biggestGap.score() >= 15) {
            Factor tf = top.factors().get(biggestGap.key());
            String evidence = biggestGap.concern() != null ? " (" + lowerFirst(biggestGap.concern()) + ")" : "";
            because = "it scores " + biggestGap.score() + "% vs " + tf.score() + "% on " + tf.label().toLowerCase(Locale.ROOT)
                    + evidence + ", and your request weighs that heavily";
        } else {
            because = "it fits your request slightly less well overall (" + rival.rec().matchScore() + "% vs "
                    + top.rec().matchScore() + "%)";
        }
        String text = r.name() + " is " + String.join(" and ", advantages) + ", but ranked lower: " + because + ".";
        return new WhyNot(r.id(), r.name(), text);
    }

    /** "If you want it quieter / to spend less / closer": each a different café than the top match. */
    static List<Alternative> alternatives(List<Scored> scored) {
        Scored top = scored.getFirst();
        List<Scored> others = scored.subList(1, scored.size());
        Map<String, Alternative> picks = new LinkedHashMap<>();

        double topQuiet = top.intel().get(Attribute.QUIETNESS).scoreOrNeutral();
        others.stream()
                .filter(s -> s.intel().get(Attribute.QUIETNESS).isKnown()
                        && s.intel().get(Attribute.QUIETNESS).scoreOrNeutral() >= topQuiet + 0.15)
                .max(Comparator.comparingDouble((Scored s) -> s.intel().get(Attribute.QUIETNESS).scoreOrNeutral())
                        .thenComparingInt(s -> s.rec().matchScore()))
                .ifPresent(s -> picks.putIfAbsent(s.cafe().id(), new Alternative("quieter", "If you want it quieter", s.rec(),
                        positiveSentence(s.intel().get(Attribute.QUIETNESS)))));

        Long topMin = bdt(top.cafe()) ? top.cafe().priceRange().min() : null;
        if (topMin != null) {
            others.stream()
                    .filter(s -> bdt(s.cafe()) && s.cafe().priceRange().min() != null && s.cafe().priceRange().min() < topMin)
                    .min(Comparator.comparingLong(s -> s.cafe().priceRange().min()))
                    .filter(s -> !picks.containsKey(s.cafe().id()))
                    .ifPresent(s -> picks.put(s.cafe().id(), new Alternative("cheaper", "If you want to spend less", s.rec(),
                            "Typical spend " + formatRange(s.cafe().priceRange().min(), s.cafe().priceRange().max()))));
        }

        Integer topDistance = top.cafe().distanceMeters();
        if (topDistance != null) {
            others.stream()
                    .filter(s -> s.cafe().distanceMeters() != null && s.cafe().distanceMeters() < topDistance * 0.7
                            && s.rec().matchScore() >= 50)
                    .min(Comparator.comparingInt(s -> s.cafe().distanceMeters()))
                    .filter(s -> !picks.containsKey(s.cafe().id()))
                    .ifPresent(s -> picks.put(s.cafe().id(), new Alternative("closer", "If you want it closer", s.rec(),
                            formatDistance(s.cafe().distanceMeters()) + " · about " + walkMinutes(s.cafe().distanceMeters())
                                    + " min walk")));
        }
        return List.copyOf(picks.values());
    }

    private static List<String> notes(Preferences prefs, Scored namedCafe, int namedCount) {
        List<String> notes = new ArrayList<>();
        if (prefs.hasPlace()) {
            String quoted = "“" + prefs.place() + "”";
            if (namedCafe == null) {
                notes.add("Showing cafés for " + quoted + ". Distances are from where you are, and don't count against a café.");
            } else if (namedCount > 1) {
                notes.add(namedCount + " branches match " + quoted + ", nearest first. Distances are from where you are.");
            } else {
                notes.add(namedCafe.cafe().name() + " is the café you named, so it's shown first. Distances are from where you are.");
            }
        }
        if (prefs.mood() != null) {
            String vibes = Preferences.impliedVibes(prefs.mood()).stream()
                    .map(v -> v.name().toLowerCase(Locale.ROOT))
                    .collect(Collectors.joining(" and "));
            notes.add("You said you're feeling " + prefs.mood().name().toLowerCase(Locale.ROOT)
                    + ", so we favored " + vibes + " places.");
        }
        notes.add("Qualities like quietness and Wi-Fi come only from real evidence (listings and recent reviews). "
                + "Unknown stays unknown.");
        return notes;
    }

    // ---- Evidence wording ----------------------------------------------------------------------

    private static final Map<Attribute, String> PHRASES = new EnumMap<>(Map.ofEntries(
            Map.entry(Attribute.QUIETNESS, "say it's quiet"),
            Map.entry(Attribute.STUDY, "mention studying or working there"),
            Map.entry(Attribute.LONG_STAY, "mention staying for hours"),
            Map.entry(Attribute.COZY, "call it cozy"),
            Map.entry(Attribute.SOCIAL, "describe a lively, social atmosphere"),
            Map.entry(Attribute.DATE, "call it good for a date"),
            Map.entry(Attribute.WIFI, "mention Wi-Fi"),
            Map.entry(Attribute.CHARGING, "mention charging points")));

    /** e.g. "2 of 3 recent reviews say it's quiet" or "Outdoor seating confirmed (Google Maps listing)". */
    static String positiveSentence(AttributeEstimate est) {
        if (!est.isKnown() || est.scoreOrNeutral() < 0.6) {
            return null;
        }
        String phrase = PHRASES.get(est.attribute());
        boolean reviewsOnly = est.basis().endsWith("recent reviews") && !est.basis().contains("·");
        if (phrase != null && reviewsOnly) {
            return est.basis() + " " + phrase;
        }
        if (est.attribute().kind() == Attribute.Kind.FACILITY) {
            String strength = est.confidence() == Confidence.LOW ? " likely" : " confirmed";
            return est.attribute().label() + strength + " (" + est.basis() + ")";
        }
        return est.attribute().label() + " (" + est.basis() + ")";
    }

    private static String detail(AttributeEstimate est) {
        return est.isKnown() ? est.basis() : "No evidence yet";
    }

    private static String concernFor(Attribute attribute) {
        if (attribute.kind() == Attribute.Kind.FACILITY) {
            return attribute.label() + " reported missing";
        }
        return switch (attribute) {
            case QUIETNESS -> "Reviews mention noise or crowds";
            case SOCIAL -> "Reviews suggest it's quiet rather than lively";
            case LONG_STAY -> "Reviews suggest long stays aren't welcome";
            default -> "Little evidence it's " + attribute.label().toLowerCase(Locale.ROOT);
        };
    }

    static Attribute attributeOf(Requirement req) {
        return switch (req) {
            case WIFI -> Attribute.WIFI;
            case POWER_OUTLETS -> Attribute.CHARGING;
            case OUTDOOR_SEATING -> Attribute.OUTDOOR_SEATING;
            case GROUP_SEATING -> Attribute.GROUP_SEATING;
            case DESSERT -> Attribute.DESSERT;
            case BREAKFAST -> Attribute.BREAKFAST;
        };
    }

    // ---- Small helpers -------------------------------------------------------------------------

    private static boolean higherRated(CafeSummary a, CafeSummary b) {
        return a.rating() != null && b.rating() != null && a.rating() >= b.rating() + 0.15
                && a.userRatingCount() != null && a.userRatingCount() >= 20;
    }

    private static boolean clearlyCloser(CafeSummary a, CafeSummary b) {
        return a.distanceMeters() != null && b.distanceMeters() != null && a.distanceMeters() < b.distanceMeters() * 0.75;
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    static final int MAX_WALK_MINUTES = 45;

    /** Walking time to show on a card, or null when it's too far to walk (a named area can be across town). */
    public static Integer walkableMinutes(Integer meters) {
        Integer minutes = walkMinutes(meters);
        return minutes == null || minutes > MAX_WALK_MINUTES ? null : minutes;
    }

    static Integer walkMinutes(Integer meters) {
        return meters == null ? null : Math.max(1, (int) Math.round(meters * STREET_DETOUR / WALK_METERS_PER_MIN));
    }

    private static boolean bdt(CafeSummary cafe) {
        return cafe.priceRange() != null && "BDT".equals(cafe.priceRange().currency());
    }

    private static int pct(double v) {
        return (int) Math.round(clamp(v) * 100);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static String formatDistance(int meters) {
        return meters < 1000 ? meters + " m" : String.format(Locale.ROOT, "%.1f km", meters / 1000.0);
    }

    private static String formatRange(Long min, Long max) {
        if (min != null && max != null) {
            return "৳" + min + "–" + max;
        }
        return min != null ? "from ৳" + min : "up to ৳" + max;
    }

    /** Per-request weights: the base config, shifted by what the person is doing. */
    record Weights(double distance, double budget, double atmosphere, double purpose, double rating, double mustHaves,
            double niceToHave, double popularity, String explanation) {

        static Weights forRequest(RecommendationProperties.Weights base, Preferences prefs) {
            double distance = base.distance();
            double budget = base.budget();
            double atmosphere = base.vibe();
            double purpose = base.purpose();
            double rating = base.rating();
            double must = base.requirements();
            List<String> why = new ArrayList<>();

            if (prefs.purpose() != null) {
                switch (prefs.purpose()) {
                    case STUDY, WORK, READ -> {
                        purpose *= 1.6;
                        atmosphere *= 1.2;
                        must *= 1.2;
                        rating *= 0.7;
                        why.add("Because you want to " + (prefs.purpose() == Purpose.READ ? "read" : prefs.purpose() == Purpose.WORK ? "work" : "study")
                                + ", quiet, study-friendly places with Wi-Fi count for more than star ratings.");
                    }
                    case SOCIALIZE -> {
                        purpose *= 1.4;
                        atmosphere *= 1.2;
                        distance *= 0.8;
                        why.add("Because you're meeting friends, group seating and a social atmosphere count for more.");
                    }
                    case DATE -> {
                        atmosphere *= 1.4;
                        purpose *= 1.2;
                        rating *= 1.2;
                        distance *= 0.8;
                        why.add("For a date, atmosphere and ratings count for more than distance.");
                    }
                    case RELAX -> {
                        atmosphere *= 1.4;
                        why.add("To relax, a calm, cozy atmosphere counts for more.");
                    }
                    case QUICK_COFFEE -> {
                        distance *= 2.0;
                        atmosphere *= 0.5;
                        purpose *= 0.8;
                        why.add("For a quick coffee, being close counts most.");
                    }
                }
            }
            double popularity = POPULARITY_WEIGHT;
            if (prefs.wantsPopular()) {
                popularity = POPULAR_REQUEST_WEIGHT;
                rating *= 1.5;
                distance *= 0.3;
                why.add("You asked for the best-known cafés, so how many people rate a café counts most, "
                        + "then how highly they rate it.");
            }
            if (prefs.mood() == Preferences.Mood.TIRED || prefs.mood() == Preferences.Mood.STRESSED) {
                distance *= 1.2;
                why.add("You said you're " + prefs.mood().name().toLowerCase(Locale.ROOT) + ", so shorter trips count for more.");
            }
            return new Weights(distance, budget, atmosphere, purpose, rating, must, base.niceToHave(), popularity,
                    why.isEmpty() ? null : String.join(" ", why));
        }
    }
}
