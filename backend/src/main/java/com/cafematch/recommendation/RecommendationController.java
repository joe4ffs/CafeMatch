package com.cafematch.recommendation;

import com.cafematch.ai.PreferenceParser;
import com.cafematch.recommendation.RecommendationDtos.ParseRequest;
import com.cafematch.recommendation.RecommendationDtos.ParseResponse;
import com.cafematch.recommendation.RecommendationDtos.RecommendRequest;
import com.cafematch.recommendation.RecommendationDtos.RecommendationResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendations;
    private final PreferenceParser parser;

    public RecommendationController(RecommendationService recommendations, PreferenceParser parser) {
        this.recommendations = recommendations;
        this.parser = parser;
    }

    @PostMapping
    public RecommendationResponse recommend(@Valid @RequestBody RecommendRequest request) {
        return recommendations.recommend(request.lat(), request.lng(), request.preferences());
    }

    /** Natural language -> structured preferences. Never returns cafes. */
    @PostMapping("/parse")
    public ParseResponse parse(@Valid @RequestBody ParseRequest request) {
        return parser.parse(request.text());
    }
}
