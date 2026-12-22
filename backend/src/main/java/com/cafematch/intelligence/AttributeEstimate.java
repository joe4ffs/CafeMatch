package com.cafematch.intelligence;

/**
 * CafeMatch's current belief about one attribute, with how sure it is and why.
 *
 * @param value      facilities only: true / false, null when unknown
 * @param score      0..1 (facilities: 1 or 0), null when unknown
 * @param confidence how much evidence supports the estimate
 * @param signals    number of observations used
 * @param basis      human-readable source, e.g. "3 of 5 recent reviews" or "Google Maps listing"
 */
public record AttributeEstimate(
        Attribute attribute,
        Boolean value,
        Double score,
        Confidence confidence,
        int signals,
        String basis) {

    public static AttributeEstimate unknown(Attribute attribute) {
        return new AttributeEstimate(attribute, null, null, Confidence.UNKNOWN, 0, null);
    }

    public boolean isKnown() {
        return confidence != Confidence.UNKNOWN;
    }

    /** Score for ranking: unknown counts as neutral 0.5. */
    public double scoreOrNeutral() {
        return score == null ? 0.5 : score;
    }
}
