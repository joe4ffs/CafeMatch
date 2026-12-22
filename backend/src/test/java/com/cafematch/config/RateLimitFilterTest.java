package com.cafematch.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final RateLimitFilter filter = new RateLimitFilter(new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    });

    private int call(String method, String path, String ip) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        req.setRequestURI(path);
        req.addHeader("X-Forwarded-For", ip + ", 10.0.0.1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void blocksAClientAfterItsLimitAndResetsNextWindow() throws Exception {
        for (int i = 0; i < RateLimitFilter.PARSE_PER_CLIENT; i++) {
            assertThat(call("POST", "/api/recommendations/parse", "1.1.1.1")).isEqualTo(200);
        }
        assertThat(call("POST", "/api/recommendations/parse", "1.1.1.1")).isEqualTo(429);
        assertThat(call("POST", "/api/recommendations/parse", "2.2.2.2")).isEqualTo(200);

        now.addAndGet(60_000);
        assertThat(call("POST", "/api/recommendations/parse", "1.1.1.1")).isEqualTo(200);
    }

    @Test
    void globalAiCapHoldsEvenWhenEveryRequestClaimsANewIp() throws Exception {
        int ok = 0;
        for (int i = 0; i < RateLimitFilter.PARSE_GLOBAL + 20; i++) {
            if (call("POST", "/api/recommendations/parse", "9.9.9." + i) == 200) ok++;
        }
        assertThat(ok).isEqualTo(RateLimitFilter.PARSE_GLOBAL);
    }

    @Test
    void enrichmentPollingAndHealthAreNeverLimited() throws Exception {
        for (int i = 0; i < 200; i++) {
            assertThat(call("GET", "/api/cafes/enrichment", "3.3.3.3")).isEqualTo(200);
            assertThat(call("GET", "/api/cafes/demo_00_1/enrichment", "3.3.3.3")).isEqualTo(200);
            assertThat(call("GET", "/api/health", "3.3.3.3")).isEqualTo(200);
        }
    }
}
