package com.cafematch.location;

import java.util.List;

import com.cafematch.places.PlacesProvider.LocationSuggestion;
import com.cafematch.places.PlacesProvider.ResolvedLocation;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/locations")
public class LocationController {

    private final LocationService locations;

    public LocationController(LocationService locations) {
        this.locations = locations;
    }

    /** Places matching what the user has typed so far, nearest to them first when we know where they are. */
    @GetMapping("/suggest")
    public List<LocationSuggestion> suggest(
            @RequestParam @Size(min = 2, max = 100) String q,
            @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
            @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng,
            @RequestParam(required = false) @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String session) {
        if (q.isBlank()) return List.of();
        return locations.suggest(q, lat, lng, session);
    }

    @GetMapping("/{id}")
    public ResolvedLocation resolve(
            @PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{3,300}") String id,
            @RequestParam(required = false) @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String session) {
        return locations.resolve(id, session);
    }
}
