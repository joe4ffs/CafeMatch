package com.cafematch.recommendation;

import java.util.List;
import java.util.Map;

import com.cafematch.cafe.CafeDtos.CafeSummary;
import com.cafematch.intelligence.Confidence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RecommendationDtos {

    private RecommendationDtos() {}

    public record RecommendRequest(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
            @NotNull @Valid Preferences preferences) {}

    public record ParseRequest(@NotBlank @Size(max = 500) String text) {}

    /** {@code summary} restates what was understood; it never mentions cafes. */
    public record ParseResponse(Preferences preferences, String summary) {}

    /**
     * One scored ingredient of a match, e.g. Quietness 90% (weight 24%), with its evidence.
     *
     * @param concern set when this factor counts against the café, phrased for the user
     */
    public record Factor(String key, String label, int score, int weight, String detail, String concern) {}

    /** How much real evidence stands behind a match. */
    public record DataConfidence(Confidence level, int signals) {}

    public record Recommendation(
            CafeSummary cafe,
            int matchScore,
            /** Rough walking time, from straight-line distance with a detour factor. */
            Integer walkMinutes,
            List<Factor> factors,
            /** e.g. "Quietness + Study-friendly"; null when nothing stands out. */
            String strongest,
            /** The main thing that counts against it, or null. */
            String drawback,
            DataConfidence confidence,
            List<String> reasons,
            List<String> caveats) {}

    /** Explains why an obviously tempting café (closer / higher rated) is not first. */
    public record WhyNot(String cafeId, String cafeName, String text) {}

    /** "If you want quieter / cheaper / closer". */
    public record Alternative(String kind, String label, Recommendation match, String reason) {}

    public record RecommendationResponse(
            List<Recommendation> recommendations,
            int candidatesFound,
            Map<String, Integer> excluded,
            /** How the request changed the weighting, e.g. "Because you want to study, ...". */
            String priorities,
            WhyNot whyNot,
            List<Alternative> alternatives,
            List<String> notes) {}
}
