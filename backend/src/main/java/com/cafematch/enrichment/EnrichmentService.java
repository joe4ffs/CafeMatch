package com.cafematch.enrichment;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import com.cafematch.enrichment.CafeEnrichment.Status;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Café Enrichment Engine: finds official logo, photos, menu and social links on the café's own
 * website, in the background, so no search ever waits on a crawl.
 *
 * <p>Results are cached per place id (7 days when found, 1 day after a failure). This is
 * in-memory for now; {@code supabase/migrations/..._cafe_enrichment.sql} holds the schema
 * for persisting it once the database is connected.
 */
@Service
public class EnrichmentService {

    private static final Logger log = LoggerFactory.getLogger(EnrichmentService.class);
    private static final Duration FRESH = Duration.ofDays(7);
    private static final Duration RETRY_FAILED = Duration.ofDays(1);
    private static final int MAX_CACHED = 5_000;

    private final WebsiteFetcher fetcher;
    private final WebsiteExtractor extractor;
    private final Map<String, CafeEnrichment> cache = new ConcurrentHashMap<>();
    // Small, bounded pool: a burst of searches queues at most 100 jobs; extra ones are skipped and retried later.
    // Four workers: a results page queues ten cafés, and each check can take several seconds.
    private final ExecutorService workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100), Thread.ofVirtual().name("enrich-", 0).factory(),
            new ThreadPoolExecutor.AbortPolicy());

    public EnrichmentService(WebsiteFetcher fetcher, JsonMapper json) {
        this.fetcher = fetcher;
        this.extractor = new WebsiteExtractor(json);
    }

    /** Current knowledge for several cafés at once (a results page), in the order asked. */
    public List<CafeEnrichment> getAll(List<String> placeIds) {
        return placeIds.stream().map(this::get).toList();
    }

    /** Current knowledge for a café; NOT_STARTED if never requested. */
    public CafeEnrichment get(String placeId) {
        CafeEnrichment e = cache.get(placeId);
        return e != null ? e : CafeEnrichment.of(placeId, Status.NOT_STARTED, null, null);
    }

    /** Queues a background check unless a fresh or in-flight result exists. Never blocks. */
    public void enqueue(String placeId, String website) {
        if (placeId == null) {
            return;
        }
        CafeEnrichment existing = cache.get(placeId);
        if (existing != null && !isStale(existing)) {
            return;
        }
        if (website == null || website.isBlank()) {
            cache.put(placeId, CafeEnrichment.of(placeId, Status.NO_WEBSITE, null, "No website listed on Google Maps"));
            return;
        }
        if (cache.size() >= MAX_CACHED) {
            cache.clear(); // crude bound until results live in the database
        }
        cache.put(placeId, CafeEnrichment.of(placeId, Status.PENDING, website, null));
        try {
            workers.submit(() -> run(placeId, website));
        } catch (RejectedExecutionException e) {
            cache.remove(placeId); // queue full; the next view will try again
        }
    }

    private boolean isStale(CafeEnrichment e) {
        if (e.status() == Status.PENDING) {
            return e.checkedAt().isBefore(Instant.now().minus(Duration.ofMinutes(5))); // stuck job
        }
        Duration ttl = e.status() == Status.FAILED ? RETRY_FAILED : FRESH;
        return e.checkedAt().isBefore(Instant.now().minus(ttl));
    }

    void run(String placeId, String website) {
        cache.put(placeId, enrich(placeId, website));
    }

    CafeEnrichment enrich(String placeId, String website) {
        URI site;
        try {
            site = URI.create(website.trim());
        } catch (IllegalArgumentException e) {
            return CafeEnrichment.of(placeId, Status.FAILED, website, "Invalid website address");
        }
        String host = site.getHost() == null ? "" : site.getHost().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        String network = host.endsWith("facebook.com") || host.equals("fb.com") ? "Facebook"
                : host.endsWith("instagram.com") ? "Instagram" : host.endsWith("tiktok.com") ? "TikTok" : null;
        if (network != null) {
            // Social profiles aren't crawled; the link itself is the café's official presence.
            return new CafeEnrichment(placeId, Status.DONE, website, null, null,
                    List.of(new CafeEnrichment.Social(network, website)), List.of(), Instant.now(),
                    "The café's listed website is its " + network + " page");
        }
        if (!fetcher.allowedByRobots(site)) {
            return CafeEnrichment.of(placeId, Status.BLOCKED, website, "The café's website asks crawlers not to visit");
        }
        try {
            WebsiteFetcher.Page page = fetcher.fetchHtml(site);
            WebsiteExtractor.Extraction x = extractor.extract(page.html(), page.uri());
            return new CafeEnrichment(placeId, Status.DONE, page.uri().toString(), x.logo(), x.menu(), x.socials(),
                    x.photos(), Instant.now(), null);
        } catch (WebsiteFetcher.FetchException e) {
            log.info("Enrichment of {} ({}) failed: {}", placeId, website, e.getMessage());
            return CafeEnrichment.of(placeId, Status.FAILED, website, "Website couldn't be read: " + e.getMessage());
        } catch (RuntimeException e) {
            log.warn("Enrichment of {} crashed", placeId, e);
            return CafeEnrichment.of(placeId, Status.FAILED, website, "Website couldn't be read");
        }
    }

    @PreDestroy
    void shutdown() {
        workers.shutdownNow();
    }
}
