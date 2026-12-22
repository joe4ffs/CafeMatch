package com.cafematch.favorite;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.cafematch.favorite.FavoriteRepository.Favorite;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "cafematch.places.provider=demo")
@AutoConfigureMockMvc
class FavoriteSecurityTest {

    private static final UUID USER = UUID.fromString("7a3c3f9e-1b2d-4c5e-8f90-123456789abc");
    private static final String DEMO_ID = "demo_00_2378060_9041670";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    FavoriteRepository favorites;

    @Test
    void favoritesRequireSignIn() throws Exception {
        mvc.perform(get("/api/favorites")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/favorites/" + DEMO_ID)).andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpointsStayOpen() throws Exception {
        mvc.perform(get("/api/config")).andExpect(status().isOk()).andExpect(jsonPath("$.placesProvider").value("demo"));
        mvc.perform(get("/api/cafes/nearby").param("lat", "23.7806").param("lng", "90.4167"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").exists());
    }

    @Test
    void signedInUserManagesOwnFavorites() throws Exception {
        when(favorites.findAll(eq(USER), anyInt())).thenReturn(List.of(new Favorite(DEMO_ID, OffsetDateTime.now())));

        mvc.perform(get("/api/favorites").with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].placeId").value(DEMO_ID))
                .andExpect(jsonPath("$[0].cafe.name").value("Demo Quiet Pages Café"));

        mvc.perform(put("/api/favorites/" + DEMO_ID).with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isNoContent());
        verify(favorites).add(USER, DEMO_ID);

        mvc.perform(delete("/api/favorites/" + DEMO_ID).with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isNoContent());
        verify(favorites).remove(USER, DEMO_ID);
    }

    @Test
    void rejectsMalformedPlaceIds() throws Exception {
        mvc.perform(put("/api/favorites/x").with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isBadRequest());
    }
}
