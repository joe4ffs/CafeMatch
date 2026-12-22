package com.cafematch.owner;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.cafematch.intelligence.Attribute;
import com.cafematch.owner.OwnerRepository.Claim;
import com.cafematch.owner.OwnerRepository.Role;
import com.cafematch.owner.OwnerRepository.Status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

@SpringBootTest(properties = {"cafematch.places.provider=demo", "cafematch.admin-emails=boss@cafematch.test"})
@AutoConfigureMockMvc
class OwnerSecurityTest {

    private static final UUID USER = UUID.fromString("7a3c3f9e-1b2d-4c5e-8f90-123456789abc");
    private static final String DEMO_ID = "demo_00_2378060_9041670";
    private static final String REAL_ID = "ChIJO1Q4uqfHVTcRLteW0krx1ZE";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    OwnerRepository owners;

    private static JwtRequestPostProcessor user(String email) {
        return jwt().jwt(j -> j.subject(USER.toString()).claim("email", email));
    }

    private static Claim claim(String placeId, Status status) {
        return new Claim(UUID.randomUUID(), placeId, "Demo Quiet Pages Café", Role.OWNER, status, OffsetDateTime.now());
    }

    @Test
    void ownerAndAdminEndpointsRequireSignIn() throws Exception {
        mvc.perform(get("/api/owner/claims")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/owner/cafes/" + DEMO_ID + "/facts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/claims")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void demoCafeClaimsAreApprovedImmediately() throws Exception {
        when(owners.upsertClaim(eq(USER), eq(DEMO_ID), eq("Demo Quiet Pages Café"), eq(Role.OWNER), any(), any(), eq(Status.APPROVED)))
                .thenReturn(claim(DEMO_ID, Status.APPROVED));
        mvc.perform(post("/api/owner/claims").with(user("a@b.test")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":\"" + DEMO_ID + "\",\"role\":\"OWNER\",\"phone\":\"+880 1700-000000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void cannotEditFactsWithoutAnApprovedClaim() throws Exception {
        String body = "{\"facts\":{\"WIFI\":true}}";
        when(owners.findClaim(USER, REAL_ID)).thenReturn(Optional.empty());
        mvc.perform(put("/api/owner/cafes/" + REAL_ID + "/facts").with(user("a@b.test"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You haven't claimed this café."));

        when(owners.findClaim(USER, REAL_ID)).thenReturn(Optional.of(claim(REAL_ID, Status.PENDING)));
        mvc.perform(put("/api/owner/cafes/" + REAL_ID + "/facts").with(user("a@b.test"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        verify(owners, never()).replaceOwnerFacts(any(), any(), anyMap());
    }

    @Test
    void approvedOwnerSavesFactsAndNotSureIsDropped() throws Exception {
        when(owners.findClaim(USER, DEMO_ID)).thenReturn(Optional.of(claim(DEMO_ID, Status.APPROVED)));
        when(owners.ownerFacts(DEMO_ID)).thenReturn(Map.of(Attribute.WIFI, true));
        mvc.perform(put("/api/owner/cafes/" + DEMO_ID + "/facts").with(user("a@b.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facts\":{\"WIFI\":true,\"CHARGING\":null}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facts.WIFI").value(true));
        verify(owners).replaceOwnerFacts(USER, DEMO_ID, Map.of(Attribute.WIFI, true));
    }

    @Test
    void rejectsBadClaimInput() throws Exception {
        mvc.perform(post("/api/owner/claims").with(user("a@b.test")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":\"" + DEMO_ID + "\",\"role\":\"OWNER\",\"phone\":\"<script>\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/owner/claims").with(user("a@b.test")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placeId\":\"" + DEMO_ID + "\",\"role\":\"KING\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsReviewClaims() throws Exception {
        mvc.perform(get("/api/admin/claims").with(user("someone@else.test"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/claims/" + UUID.randomUUID() + "/approve").with(user("someone@else.test")))
                .andExpect(status().isForbidden());
        verify(owners, never()).decide(any(), eq(true));

        mvc.perform(get("/api/admin/claims").with(user("Boss@CafeMatch.test"))).andExpect(status().isOk());
        mvc.perform(get("/api/me").with(user("boss@cafematch.test"))).andExpect(jsonPath("$.admin").value(true));
        mvc.perform(get("/api/me").with(user("someone@else.test"))).andExpect(jsonPath("$.admin").value(false));
    }
}
