package com.cafematch.cafe;

import java.util.List;

import com.cafematch.cafe.CafeDtos.CafeDetails;
import com.cafematch.cafe.CafeDtos.CafeSummary;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cafes")
public class CafeController {

    private final CafeService cafes;

    public CafeController(CafeService cafes) {
        this.cafes = cafes;
    }

    /** Milestone 1: "show me the nearest cafes around me". */
    @GetMapping("/nearby")
    public List<CafeSummary> nearby(
            @RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
            @RequestParam @DecimalMin("-180") @DecimalMax("180") double lng,
            @RequestParam(defaultValue = "2000") @Min(100) @Max(50000) int radius,
            @RequestParam(defaultValue = "10") @Min(1) @Max(20) int limit) {
        return cafes.nearby(lat, lng, radius, limit);
    }

    @GetMapping("/{placeId}")
    public CafeDetails details(
            @PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{10,300}") String placeId,
            @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
            @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng) {
        return cafes.details(placeId, lat, lng);
    }
}
