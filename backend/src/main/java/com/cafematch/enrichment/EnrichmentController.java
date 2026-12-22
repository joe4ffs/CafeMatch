package com.cafematch.enrichment;

import java.util.Arrays;
import java.util.List;

import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only: enrichment is started by viewing or recommending a café, never by this call. */
@RestController
public class EnrichmentController {

    private final EnrichmentService enrichment;

    public EnrichmentController(EnrichmentService enrichment) {
        this.enrichment = enrichment;
    }

    @GetMapping("/api/cafes/{placeId}/enrichment")
    public CafeEnrichment get(@PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{10,300}") String placeId) {
        return enrichment.get(placeId);
    }

    /** For a results page: one call instead of ten. Unknown or malformed ids are simply skipped. */
    @GetMapping("/api/cafes/enrichment")
    public List<CafeEnrichment> getAll(@RequestParam String ids) {
        List<String> valid = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(id -> id.matches("[A-Za-z0-9_-]{10,300}"))
                .distinct()
                .limit(MAX_BATCH)
                .toList();
        return enrichment.getAll(valid);
    }

    static final int MAX_BATCH = 30;
}
