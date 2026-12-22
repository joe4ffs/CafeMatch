package com.cafematch.intelligence;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.cafematch.places.GooglePlace;
import com.cafematch.recommendation.ReviewSignals;
import com.cafematch.recommendation.ReviewSignals.Signal;

/**
 * A café's intelligence profile: one evidence-backed estimate per {@link Attribute}.
 * Built fresh from live sources (Places content is not stored); first-party evidence
 * such as owner confirmations and visitor feedback can be passed in as extra observations.
 */
public record CafeIntelligence(Map<Attribute, AttributeEstimate> estimates, int reviewCount) {

    public AttributeEstimate get(Attribute attribute) {
        return estimates.getOrDefault(attribute, AttributeEstimate.unknown(attribute));
    }

    public static CafeIntelligence of(GooglePlace place) {
        return of(place, List.of());
    }

    public static CafeIntelligence of(GooglePlace place, List<Observation> firstParty) {
        List<String> reviews = reviewTexts(place);
        List<Observation> observations = new ArrayList<>(firstParty);
        observations.addAll(fromListing(place));
        observations.addAll(fromReviews(reviews));
        return aggregate(observations, reviews.size());
    }

    static CafeIntelligence aggregate(List<Observation> observations, int reviewCount) {
        Map<Attribute, List<Observation>> byAttribute = observations.stream()
                .collect(Collectors.groupingBy(Observation::attribute, () -> new EnumMap<>(Attribute.class), Collectors.toList()));
        Map<Attribute, AttributeEstimate> estimates = new EnumMap<>(Attribute.class);
        for (Attribute attribute : Attribute.values()) {
            List<Observation> obs = byAttribute.getOrDefault(attribute, List.of());
            estimates.put(attribute, estimate(attribute, obs, reviewCount));
        }
        return new CafeIntelligence(estimates, reviewCount);
    }

    private static AttributeEstimate estimate(Attribute attribute, List<Observation> obs, int reviewCount) {
        if (obs.isEmpty()) {
            return AttributeEstimate.unknown(attribute);
        }
        double pos = obs.stream().filter(Observation::positive).mapToDouble(Observation::weight).sum();
        double neg = obs.stream().filter(o -> !o.positive()).mapToDouble(Observation::weight).sum();
        double total = pos + neg;
        Confidence confidence = Confidence.fromWeight(total);
        String basis = basis(obs, reviewCount);

        if (attribute.kind() == Attribute.Kind.FACILITY) {
            boolean value = pos >= neg;
            return new AttributeEstimate(attribute, value, value ? 1.0 : 0.0, confidence, obs.size(), basis);
        }
        // Balance of evidence, shrunk toward neutral when there is little of it.
        double balance = (pos - neg) / total;
        double score = 0.5 + 0.5 * balance * Math.min(1.0, total / 2.0);
        return new AttributeEstimate(attribute, null, score, confidence, obs.size(), basis);
    }

    /** e.g. "Google Maps listing · 3 of 5 recent reviews". */
    private static String basis(List<Observation> obs, int reviewCount) {
        Map<Observation.Source, List<Observation>> bySource = obs.stream()
                .collect(Collectors.groupingBy(Observation::source, LinkedHashMap::new, Collectors.toList()));
        List<String> parts = new ArrayList<>();
        bySource.forEach((source, list) -> parts.add(switch (source) {
            case CAFE_OWNER -> "Confirmed by the café";
            case GOOGLE_LISTING -> "Google Maps listing";
            case VISITOR_FEEDBACK -> list.size() + " CafeMatch visitor" + (list.size() == 1 ? "" : "s");
            case REVIEW -> {
                long against = list.stream().filter(o -> !o.positive()).count();
                long forIt = list.size() - against;
                yield against == 0 || forIt == 0
                        ? list.size() + " of " + reviewCount + " recent reviews"
                        : forIt + " for, " + against + " against in " + reviewCount + " recent reviews";
            }
        }));
        return String.join(" · ", parts);
    }

    private static List<Observation> fromListing(GooglePlace p) {
        List<Observation> obs = new ArrayList<>();
        addListing(obs, Attribute.OUTDOOR_SEATING, p.outdoorSeating());
        addListing(obs, Attribute.GROUP_SEATING, p.goodForGroups());
        addListing(obs, Attribute.DESSERT, p.servesDessert());
        addListing(obs, Attribute.BREAKFAST, p.servesBreakfast());
        addListing(obs, Attribute.TAKEAWAY, p.takeout());
        return obs;
    }

    private static void addListing(List<Observation> obs, Attribute attribute, Boolean value) {
        if (value != null) {
            obs.add(new Observation(attribute, value, Observation.Source.GOOGLE_LISTING));
        }
    }

    private static final Map<Signal, Attribute> SIGNAL_TO_ATTRIBUTE = Map.of(
            Signal.QUIET, Attribute.QUIETNESS,
            Signal.COZY, Attribute.COZY,
            Signal.LIVELY, Attribute.SOCIAL,
            Signal.GROUPS, Attribute.SOCIAL,
            Signal.ROMANTIC, Attribute.DATE,
            Signal.WORK_FRIENDLY, Attribute.STUDY,
            Signal.WIFI, Attribute.WIFI,
            Signal.POWER, Attribute.CHARGING,
            Signal.LONG_STAY, Attribute.LONG_STAY);

    /** One observation per review mention (a review counts at most once per attribute). */
    private static List<Observation> fromReviews(List<String> reviews) {
        List<Observation> obs = new ArrayList<>();
        for (String review : reviews) {
            Map<Attribute, Boolean> seen = new EnumMap<>(Attribute.class);
            ReviewSignals.analyze(List.of(review)).forEach((signal, evidence) -> {
                Attribute attribute = SIGNAL_TO_ATTRIBUTE.get(signal);
                if (attribute == null || !evidence.isKnown()) {
                    return;
                }
                boolean positive = evidence.positive() > 0;
                // A negative mention wins over a positive one for the same attribute in one review.
                seen.merge(attribute, positive, (a, b) -> a && b);
            });
            seen.forEach((attribute, positive) -> obs.add(new Observation(attribute, positive, Observation.Source.REVIEW)));
        }
        return obs;
    }

    private static List<String> reviewTexts(GooglePlace place) {
        if (place.reviews() == null) {
            return List.of();
        }
        Function<GooglePlace.Review, GooglePlace.LocalizedText> text =
                r -> r.originalText() != null ? r.originalText() : r.text();
        return place.reviews().stream()
                .map(text)
                .filter(Objects::nonNull)
                .map(GooglePlace.LocalizedText::text)
                .filter(Objects::nonNull)
                .toList();
    }
}
