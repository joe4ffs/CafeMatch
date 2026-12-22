package com.cafematch.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Base scoring weights, tunable in application.yml without code changes. The engine then
 * adjusts them per request (e.g. studying weighs quietness more than star ratings).
 */
@ConfigurationProperties(prefix = "cafematch.recommendation")
public record RecommendationProperties(
        @DefaultValue("10") int maxResults,
        @DefaultValue Weights weights) {

    public record Weights(
            @DefaultValue("0.20") double distance,
            @DefaultValue("0.20") double budget,
            @DefaultValue("0.20") double vibe,
            @DefaultValue("0.15") double purpose,
            @DefaultValue("0.15") double rating,
            @DefaultValue("0.10") double requirements,
            @DefaultValue("0.05") double niceToHave) {}

    public static RecommendationProperties defaults() {
        return new RecommendationProperties(10, new Weights(0.20, 0.20, 0.20, 0.15, 0.15, 0.10, 0.05));
    }
}
