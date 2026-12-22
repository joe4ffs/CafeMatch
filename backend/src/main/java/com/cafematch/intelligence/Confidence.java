package com.cafematch.intelligence;

public enum Confidence {
    HIGH, MEDIUM, LOW, UNKNOWN;

    /** From the total weight of evidence behind an estimate. */
    static Confidence fromWeight(double weight) {
        if (weight >= 3) {
            return HIGH;
        }
        if (weight >= 2) {
            return MEDIUM;
        }
        return weight > 0 ? LOW : UNKNOWN;
    }

    /** From the number of request-relevant signals behind a whole recommendation. */
    public static Confidence fromSignals(int signals) {
        if (signals >= 6) {
            return HIGH;
        }
        if (signals >= 3) {
            return MEDIUM;
        }
        return signals > 0 ? LOW : UNKNOWN;
    }
}
