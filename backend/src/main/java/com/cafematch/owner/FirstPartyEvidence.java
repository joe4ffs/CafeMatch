package com.cafematch.owner;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.cafematch.intelligence.Attribute;
import com.cafematch.intelligence.Observation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * CafeMatch's own evidence (owner confirmations, visitor feedback) from public.cafe_attribute_evidence.
 * Optional by design: without a database, or when it's down, cafés are scored on Google data alone
 * instead of the search failing.
 */
@Service
public class FirstPartyEvidence {

    private static final Logger log = LoggerFactory.getLogger(FirstPartyEvidence.class);

    private final JdbcClient jdbc;
    private final boolean configured;

    public FirstPartyEvidence(JdbcClient jdbc, @Value("${SUPABASE_DB_URL:}") String databaseUrl) {
        this.jdbc = jdbc;
        // Without this the datasource points at localhost, and every search would wait for a connect timeout.
        this.configured = !databaseUrl.isBlank();
    }

    public Map<String, List<Observation>> forPlaces(Collection<String> placeIds) {
        if (!configured || placeIds.isEmpty()) return Map.of();
        try {
            Map<String, List<Observation>> byPlace = new HashMap<>();
            jdbc.sql("""
                            select place_id, attribute, positive, source from public.cafe_attribute_evidence
                            where place_id in (:ids)""")
                    .param("ids", placeIds)
                    .query(rs -> {
                        Observation o = toObservation(rs.getString("attribute"), rs.getBoolean("positive"), rs.getString("source"));
                        if (o != null) byPlace.computeIfAbsent(rs.getString("place_id"), k -> new java.util.ArrayList<>()).add(o);
                    });
            return byPlace;
        } catch (DataAccessException e) {
            log.warn("First-party evidence unavailable, scoring on Google data only: {}", e.getMostSpecificCause().getMessage());
            return Map.of();
        }
    }

    public List<Observation> forPlace(String placeId) {
        return forPlaces(List.of(placeId)).getOrDefault(placeId, List.of());
    }

    static Observation toObservation(String attribute, boolean positive, String source) {
        try {
            return new Observation(Attribute.valueOf(attribute), positive, Observation.Source.valueOf(source));
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }
}
