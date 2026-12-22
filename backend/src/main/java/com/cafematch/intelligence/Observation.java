package com.cafematch.intelligence;

/**
 * One piece of evidence about one attribute of one café, e.g. "a review says it's quiet"
 * or "the Google listing says outdoor seating: yes". Estimates are always computed from
 * observations; an AI's opinion is never stored as a fact.
 *
 * <p>Mirrors a row of {@code public.cafe_attribute_evidence} for first-party sources.
 */
public record Observation(Attribute attribute, boolean positive, Source source) {

    /** Where evidence comes from, and how much a single observation counts. */
    public enum Source {
        CAFE_OWNER(4.0),
        GOOGLE_LISTING(3.0),
        VISITOR_FEEDBACK(2.0),
        REVIEW(1.0);

        private final double weight;

        Source(double weight) {
            this.weight = weight;
        }

        public double weight() {
            return weight;
        }
    }

    public double weight() {
        return source.weight();
    }
}
