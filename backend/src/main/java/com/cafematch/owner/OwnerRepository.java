package com.cafematch.owner;

import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.cafematch.intelligence.Attribute;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Owner claims (public.cafe_owner_claims) and owner-confirmed facts (CAFE_OWNER evidence rows). */
@Repository
public class OwnerRepository {

    public enum Status { PENDING, APPROVED, REJECTED }

    public enum Role { OWNER, MANAGER, STAFF }

    public record Claim(UUID id, String placeId, String cafeName, Role role, Status status, OffsetDateTime createdAt) {}

    public record ReviewItem(UUID id, String placeId, String cafeName, Role role, String phone, String note,
            String email, Status status, OffsetDateTime createdAt) {}

    private final JdbcClient jdbc;

    public OwnerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** New claim, or a rejected one re-opened. An existing pending or approved claim is returned unchanged. */
    public Claim upsertClaim(UUID userId, String placeId, String cafeName, Role role, String phone, String note,
            Status initial) {
        return jdbc.sql("""
                        insert into public.cafe_owner_claims (user_id, place_id, cafe_name, role, phone, note, status)
                        values (:user, :place, :name, :role, :phone, :note, :status)
                        on conflict (user_id, place_id) do update set
                            cafe_name = excluded.cafe_name, role = excluded.role, phone = excluded.phone,
                            note = excluded.note, status = excluded.status, created_at = now(), reviewed_at = null
                        where cafe_owner_claims.status = 'REJECTED'
                        returning id, place_id, cafe_name, role, status, created_at""")
                .param("user", userId).param("place", placeId).param("name", cafeName).param("role", role.name())
                .param("phone", phone).param("note", note).param("status", initial.name())
                .query(OwnerRepository::claim)
                .optional()
                .orElseGet(() -> findClaim(userId, placeId).orElseThrow());
    }

    public Optional<Claim> findClaim(UUID userId, String placeId) {
        return jdbc.sql("""
                        select id, place_id, cafe_name, role, status, created_at from public.cafe_owner_claims
                        where user_id = :user and place_id = :place""")
                .param("user", userId).param("place", placeId)
                .query(OwnerRepository::claim)
                .optional();
    }

    public List<Claim> claims(UUID userId) {
        return jdbc.sql("""
                        select id, place_id, cafe_name, role, status, created_at from public.cafe_owner_claims
                        where user_id = :user order by created_at desc""")
                .param("user", userId)
                .query(OwnerRepository::claim)
                .list();
    }

    public boolean isApprovedOwner(UUID userId, String placeId) {
        return findClaim(userId, placeId).map(c -> c.status() == Status.APPROVED).orElse(false);
    }

    /** Current owner-confirmed facts for a café (true/false); attributes nobody confirmed are absent. */
    public Map<Attribute, Boolean> ownerFacts(String placeId) {
        Map<Attribute, Boolean> facts = new EnumMap<>(Attribute.class);
        jdbc.sql("""
                        select attribute, positive from public.cafe_attribute_evidence
                        where place_id = :place and source = 'CAFE_OWNER'
                        order by observed_at""")
                .param("place", placeId)
                .query(rs -> {
                    try {
                        facts.put(Attribute.valueOf(rs.getString("attribute")), rs.getBoolean("positive"));
                    } catch (IllegalArgumentException ignored) {
                        // attribute retired from the enum
                    }
                });
        return facts;
    }

    /** Replaces every owner fact for the café: one owner voice per attribute, not one per save. */
    @Transactional
    public void replaceOwnerFacts(UUID userId, String placeId, Map<Attribute, Boolean> facts) {
        jdbc.sql("delete from public.cafe_attribute_evidence where place_id = :place and source = 'CAFE_OWNER'")
                .param("place", placeId)
                .update();
        facts.forEach((attribute, positive) -> jdbc.sql("""
                        insert into public.cafe_attribute_evidence (place_id, attribute, positive, source, user_id)
                        values (:place, :attribute, :positive, 'CAFE_OWNER', :user)""")
                .param("place", placeId).param("attribute", attribute.name()).param("positive", positive)
                .param("user", userId)
                .update());
    }

    public List<ReviewItem> claimsForReview(Status status) {
        return jdbc.sql("""
                        select c.id, c.place_id, c.cafe_name, c.role, c.phone, c.note, u.email, c.status, c.created_at
                        from public.cafe_owner_claims c join auth.users u on u.id = c.user_id
                        where c.status = :status order by c.created_at""")
                .param("status", status.name())
                .query((rs, i) -> new ReviewItem(rs.getObject("id", UUID.class), rs.getString("place_id"),
                        rs.getString("cafe_name"), Role.valueOf(rs.getString("role")), rs.getString("phone"),
                        rs.getString("note"), rs.getString("email"), Status.valueOf(rs.getString("status")),
                        rs.getObject("created_at", OffsetDateTime.class)))
                .list();
    }

    /** @return false when there was no pending claim with that id */
    public boolean decide(UUID claimId, boolean approve) {
        return jdbc.sql("""
                        update public.cafe_owner_claims set status = :status, reviewed_at = now()
                        where id = :id and status = 'PENDING'""")
                .param("status", (approve ? Status.APPROVED : Status.REJECTED).name())
                .param("id", claimId)
                .update() == 1;
    }

    private static Claim claim(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Claim(rs.getObject("id", UUID.class), rs.getString("place_id"), rs.getString("cafe_name"),
                Role.valueOf(rs.getString("role")), Status.valueOf(rs.getString("status")),
                rs.getObject("created_at", OffsetDateTime.class));
    }
}
