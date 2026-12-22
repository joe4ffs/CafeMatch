package com.cafematch.location;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.cafematch.places.PlacesProvider;
import com.cafematch.places.PlacesProvider.LocationSuggestion;
import com.cafematch.places.PlacesProvider.ResolvedLocation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Location search for "where should we look?". Identical searches near the same spot are answered
 * from a short-lived cache, so typing "dhan" twice doesn't cost two autocomplete calls.
 */
@Service
public class LocationService {

    static final long TTL_MS = 6 * 60 * 60 * 1000L;
    private static final int MAX_CACHED = 5_000;

    private final PlacesProvider places;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @Autowired
    public LocationService(PlacesProvider places) {
        this(places, Clock.systemUTC());
    }

    LocationService(PlacesProvider places, Clock clock) {
        this.places = places;
        this.clock = clock;
    }

    public List<LocationSuggestion> suggest(String input, Double lat, Double lng, String sessionToken) {
        String query = input.trim().replaceAll("\s+", " ");
        // ~1 km grid: nearby users share cache entries, but Dhaka and Chattogram don't.
        String key = query.toLowerCase(Locale.ROOT) + "|" + round(lat) + "|" + round(lng);
        long now = clock.millis();
        Cached hit = cache.get(key);
        if (hit != null && now - hit.at() < TTL_MS) return hit.suggestions();

        List<LocationSuggestion> fresh = places.suggestLocations(query, lat, lng, sessionToken);
        if (cache.size() >= MAX_CACHED) cache.values().removeIf(c -> now - c.at() >= TTL_MS);
        if (cache.size() < MAX_CACHED) cache.put(key, new Cached(fresh, now));
        return fresh;
    }

    public ResolvedLocation resolve(String id, String sessionToken) {
        return places.resolveLocation(id, sessionToken);
    }

    private static String round(Double v) {
        return v == null ? "-" : String.format(Locale.ROOT, "%.2f", v);
    }

    private record Cached(List<LocationSuggestion> suggestions, long at) {}
}
