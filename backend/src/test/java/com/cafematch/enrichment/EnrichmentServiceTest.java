package com.cafematch.enrichment;

import static org.assertj.core.api.Assertions.assertThat;

import com.cafematch.enrichment.CafeEnrichment.Status;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EnrichmentServiceTest {

    private final EnrichmentService service = new EnrichmentService(new WebsiteFetcher(), JsonMapper.builder().build());

    @Test
    void socialProfileAsWebsiteIsRecordedNotCrawled() {
        CafeEnrichment e = service.enrich("place_123456789", "https://www.facebook.com/masudshafi130");

        assertThat(e.status()).isEqualTo(Status.DONE);
        assertThat(e.socials()).singleElement().satisfies(s -> assertThat(s.network()).isEqualTo("Facebook"));
        assertThat(e.logo()).isNull();
        assertThat(e.menu()).isNull();
    }

    @Test
    void noWebsiteIsRecordedImmediatelyAndUnknownCafesAreNotStarted() {
        service.enqueue("place_no_site_1", null);
        assertThat(service.get("place_no_site_1").status()).isEqualTo(Status.NO_WEBSITE);
        assertThat(service.get("place_never_seen").status()).isEqualTo(Status.NOT_STARTED);
    }

    @Test
    void refusesToCrawlInternalAddresses() {
        CafeEnrichment e = service.enrich("place_internal_1", "http://127.0.0.1:8080/admin");
        assertThat(e.status()).isEqualTo(Status.FAILED);
        assertThat(e.note()).contains("non-public address");
    }
}
