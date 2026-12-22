package com.cafematch.common;

import java.util.LinkedHashMap;
import java.util.Map;

import com.cafematch.ai.AiProperties;
import com.cafematch.config.PlacesProperties;
import com.cafematch.config.SupabaseProperties;
import com.cafematch.places.PlacesProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final JdbcTemplate jdbc;
    private final PlacesProperties places;
    private final AiProperties ai;
    private final PlacesProvider provider;
    private final SupabaseProperties supabase;

    public HealthController(JdbcTemplate jdbc, PlacesProperties places, AiProperties ai, PlacesProvider provider,
            SupabaseProperties supabase) {
        this.jdbc = jdbc;
        this.places = places;
        this.ai = ai;
        this.provider = provider;
        this.supabase = supabase;
    }

    /** Reports which dependencies are configured/reachable. The app still serves cafes if the DB is down. */
    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("placesProvider", provider.name());
        status.put("placesApiKeyConfigured", places.hasApiKey());
        status.put("geminiApiKeyConfigured", ai.hasApiKey());
        status.put("authConfigured", supabase.hasUrl());
        status.put("database", databaseStatus());
        return status;
    }

    /** Instant (no DB call) feature flags for the web app: demo banner, whether sign-in and AI are available. */
    @GetMapping("/api/config")
    public Map<String, Object> config() {
        return Map.of(
                "placesProvider", provider.name(),
                "authConfigured", supabase.hasUrl(),
                "aiConfigured", ai.hasApiKey());
    }

    private String databaseStatus() {
        try {
            jdbc.queryForObject("select 1", Integer.class);
            return "UP";
        } catch (Exception e) {
            return "DOWN";
        }
    }
}
