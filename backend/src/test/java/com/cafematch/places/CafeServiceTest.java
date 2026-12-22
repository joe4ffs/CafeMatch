package com.cafematch.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import com.cafematch.cafe.CafeDtos.CafeSummary;
import com.cafematch.cafe.CafeService;
import com.cafematch.common.UpstreamException;
import com.cafematch.config.PlacesProperties;
import com.cafematch.owner.FirstPartyEvidence;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CafeServiceTest {

    private static final String BASE = "https://places.test";

    private MockRestServiceServer server;
    private CafeService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE).defaultHeader("X-Goog-Api-Key", "test-key");
        server = MockRestServiceServer.bindTo(builder).build();
        PlacesProperties props = new PlacesProperties("test-key", BASE, Duration.ofSeconds(1), Duration.ofSeconds(1));
        service = new CafeService(new PlacesClient(builder.build(), props), null, new FirstPartyEvidence(null, ""));
    }

    @Test
    void nearbyMapsPlacesSortedByDistance() {
        server.expect(requestTo(BASE + "/v1/places:searchNearby"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", PlacesClient.NEARBY_FIELD_MASK))
                .andRespond(withSuccess("""
                        {"places": [
                          {"id": "far", "displayName": {"text": "Far Cafe"},
                           "location": {"latitude": 23.7900, "longitude": 90.4167},
                           "priceLevel": "PRICE_LEVEL_EXPENSIVE"},
                          {"id": "near", "displayName": {"text": "Near Cafe"},
                           "location": {"latitude": 23.7810, "longitude": 90.4167},
                           "rating": 4.5, "userRatingCount": 120,
                           "priceLevel": "PRICE_LEVEL_MODERATE",
                           "priceRange": {"startPrice": {"currencyCode": "BDT", "units": "200"},
                                          "endPrice": {"currencyCode": "BDT", "units": "500"}},
                           "currentOpeningHours": {"openNow": true},
                           "photos": [{"name": "places/near/photos/abc", "widthPx": 800, "heightPx": 600,
                                       "authorAttributions": [{"displayName": "Rafi", "uri": "https://maps.google.com/x"}]}],
                           "someNewField": 1}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<CafeSummary> result = service.nearby(23.7806, 90.4167, 2000, 10);

        assertThat(result).extracting(CafeSummary::id).containsExactly("near", "far");
        CafeSummary near = result.getFirst();
        assertThat(near.distanceMeters()).isBetween(40, 50);
        assertThat(near.priceLevel()).isEqualTo("MODERATE");
        assertThat(near.priceRange().currency()).isEqualTo("BDT");
        assertThat(near.priceRange().min()).isEqualTo(200);
        assertThat(near.priceRange().max()).isEqualTo(500);
        assertThat(near.openNow()).isTrue();
        assertThat(near.photo().url()).isEqualTo("/api/photos?name=places%2Fnear%2Fphotos%2Fabc&maxWidth=600");
        assertThat(near.photo().attributions()).singleElement().extracting("displayName").isEqualTo("Rafi");

        CafeSummary far = result.get(1);
        assertThat(far.openNow()).isNull();
        assertThat(far.photo()).isNull();
        server.verify();
    }

    @Test
    void emptyResponseGivesEmptyList() {
        server.expect(requestTo(BASE + "/v1/places:searchNearby"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(service.nearby(23.78, 90.41, 2000, 10)).isEmpty();
    }

    @Test
    void upstreamErrorBecomesUpstreamException() {
        server.expect(requestTo(BASE + "/v1/places:searchNearby")).andRespond(withServerError());

        assertThatThrownBy(() -> service.nearby(23.78, 90.41, 2000, 10))
                .isInstanceOf(UpstreamException.class);
    }

    @Test
    void filtersCyberCafesAndReadsGooglesLowestPriceBandAsUpTo() {
        server.expect(requestTo(BASE + "/v1/places:searchNearby"))
                .andRespond(withSuccess("""
                        {"places": [
                          {"id": "computer", "displayName": {"text": "M.A COMPUTER"},
                           "location": {"latitude": 23.7810, "longitude": 90.4167}},
                          {"id": "tea", "displayName": {"text": "Mirzapore tea point"},
                           "location": {"latitude": 23.7811, "longitude": 90.4167},
                           "priceRange": {"startPrice": {"currencyCode": "BDT", "units": "1"},
                                          "endPrice": {"currencyCode": "BDT", "units": "200"}}}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<CafeSummary> result = service.nearby(23.7806, 90.4167, 2000, 10);

        assertThat(result).extracting(CafeSummary::id).containsExactly("tea");
        assertThat(result.getFirst().priceRange().min()).isNull();
        assertThat(result.getFirst().priceRange().max()).isEqualTo(200);
    }
}
