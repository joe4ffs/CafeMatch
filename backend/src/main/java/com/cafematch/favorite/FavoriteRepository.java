package com.cafematch.favorite;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Saved cafés live in Supabase (public.saved_cafes). Only Google place ids are stored. */
@Repository
public class FavoriteRepository {

    public record Favorite(String placeId, OffsetDateTime savedAt) {}

    private final JdbcClient jdbc;

    public FavoriteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Favorite> findAll(UUID userId, int limit) {
        return jdbc.sql("""
                        select place_id, created_at from public.saved_cafes
                        where user_id = :user and list_type = 'saved'
                        order by created_at desc
                        limit :limit""")
                .param("user", userId)
                .param("limit", limit)
                .query((rs, i) -> new Favorite(rs.getString("place_id"), rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    public void add(UUID userId, String placeId) {
        jdbc.sql("""
                        insert into public.saved_cafes (user_id, place_id, list_type)
                        values (:user, :place, 'saved')
                        on conflict do nothing""")
                .param("user", userId)
                .param("place", placeId)
                .update();
    }

    public void remove(UUID userId, String placeId) {
        jdbc.sql("delete from public.saved_cafes where user_id = :user and place_id = :place and list_type = 'saved'")
                .param("user", userId)
                .param("place", placeId)
                .update();
    }
}
