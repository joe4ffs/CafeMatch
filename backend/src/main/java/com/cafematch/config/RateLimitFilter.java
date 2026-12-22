package com.cafematch.config;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Fixed one-minute windows per client for the endpoints that spend paid quota (Places, Gemini),
 * plus a global cap on AI parsing so a spoofed X-Forwarded-For can't multiply the Gemini bill.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    static final int PARSE_PER_CLIENT = 15;
    static final int PARSE_GLOBAL = 120;
    static final int SEARCH_PER_CLIENT = 60;
    static final int PHOTOS_PER_CLIENT = 200;
    /** Type-ahead fires as people type (debounced to a few calls per word). */
    static final int SUGGEST_PER_CLIENT = 120;
    private static final long WINDOW_MS = 60_000;
    private static final int MAX_TRACKED = 20_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public RateLimitFilter() {
        this(Clock.systemUTC());
    }

    RateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return bucketOf(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String bucket = bucketOf(request);
        String client = clientOf(request);
        boolean allowed = switch (bucket) {
            case "parse" -> take("parse:" + client, PARSE_PER_CLIENT) && take("parse:*", PARSE_GLOBAL);
            case "photos" -> take("photos:" + client, PHOTOS_PER_CLIENT);
            case "suggest" -> take("suggest:" + client, SUGGEST_PER_CLIENT);
            default -> take("search:" + client, SEARCH_PER_CLIENT);
        };
        if (allowed) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", "60");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("""
                {"title":"Too Many Requests","status":429,\
                "detail":"You're searching faster than we can brew. Please wait a minute and try again."}""");
    }

    private static String bucketOf(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.equals("/api/recommendations/parse")) return "parse";
        if (path.startsWith("/api/photos")) return "photos";
        if (path.equals("/api/locations/suggest")) return "suggest";
        if (path.startsWith("/api/locations/")) return "search";
        // Enrichment polls often but only reads our own cache and café websites, never paid APIs.
        if (path.startsWith("/api/cafes/") && path.endsWith("/enrichment")) return null;
        if (path.equals("/api/cafes/enrichment")) return null;
        if (path.startsWith("/api/recommendations") || path.startsWith("/api/cafes/")) return "search";
        return null;
    }

    /** First X-Forwarded-For hop when behind the Next.js proxy, else the socket address. */
    private static String clientOf(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr();
    }

    private boolean take(String key, int limit) {
        long now = clock.millis();
        if (windows.size() > MAX_TRACKED) windows.values().removeIf(w -> now - w.start >= WINDOW_MS);
        Window w = windows.compute(key, (k, old) -> old == null || now - old.start >= WINDOW_MS ? new Window(now) : old);
        return w.count.incrementAndGet() <= limit;
    }

    private static final class Window {
        final long start;
        final AtomicInteger count = new AtomicInteger();

        Window(long start) {
            this.start = start;
        }
    }
}
