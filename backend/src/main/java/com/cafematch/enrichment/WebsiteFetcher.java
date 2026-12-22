package com.cafematch.enrichment;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.stereotype.Component;

/**
 * Fetches public café websites politely and safely:
 * <ul>
 *   <li>http(s) only, public addresses only (no loopback, private, link-local or metadata IPs),
 *       re-checked on every redirect hop, so a hostile URL can't reach internal systems;</li>
 *   <li>small, bounded responses (HTML only, 1.5 MB cap, short timeouts);</li>
 *   <li>an identifying User-Agent and robots.txt respect.</li>
 * </ul>
 */
@Component
public class WebsiteFetcher {

    static final String USER_AGENT = "CafeMatchBot/0.1 (café logo and menu discovery; +https://cafematch.app/bot)";
    private static final int MAX_BYTES = 1_500_000;
    private static final int MAX_REDIRECTS = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(6);
    /**
     * The request timeout only covers the response headers; a server that then trickles its body would
     * hold a worker forever and leave every other café stuck "checking". This bounds the body read too.
     */
    static final Duration BODY_DEADLINE = Duration.ofSeconds(10);
    private static final ExecutorService READERS = Executors.newVirtualThreadPerTaskExecutor();

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    public record Page(URI uri, String html) {}

    public static class FetchException extends Exception {
        public FetchException(String message) {
            super(message);
        }
    }

    /** GETs an HTML page, following at most a few redirects, each validated. */
    public Page fetchHtml(URI start) throws FetchException {
        URI uri = start;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            requirePublicHttp(uri);
            HttpResponse<InputStream> res = send(uri, "text/html,application/xhtml+xml");
            int status = res.statusCode();
            if (status >= 300 && status < 400) {
                String location = res.headers().firstValue("location").orElseThrow(() -> new FetchException("Redirect without location"));
                closeQuietly(res);
                uri = uri.resolve(location);
                continue;
            }
            if (status != 200) {
                closeQuietly(res);
                throw new FetchException("HTTP " + status);
            }
            String type = res.headers().firstValue("content-type").orElse("").toLowerCase(Locale.ROOT);
            if (!type.contains("html")) {
                closeQuietly(res);
                throw new FetchException("Not an HTML page (" + type + ")");
            }
            return new Page(uri, readCapped(res));
        }
        throw new FetchException("Too many redirects");
    }

    /** True unless the site's robots.txt disallows our path. Unreachable robots.txt counts as allowed. */
    public boolean allowedByRobots(URI site) {
        try {
            URI robots = site.resolve("/robots.txt");
            requirePublicHttp(robots);
            HttpResponse<InputStream> res = send(robots, "text/plain");
            if (res.statusCode() != 200) {
                closeQuietly(res);
                return true;
            }
            String path = site.getRawPath() == null || site.getRawPath().isEmpty() ? "/" : site.getRawPath();
            return RobotsRules.parse(readCapped(res)).allows(path);
        } catch (FetchException e) {
            return true;
        }
    }

    private HttpResponse<InputStream> send(URI uri, String accept) throws FetchException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .header("Accept", accept)
                .GET()
                .build();
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            throw new FetchException("Unreachable: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FetchException("Interrupted");
        }
    }

    private static String readCapped(HttpResponse<InputStream> res) throws FetchException {
        InputStream in = res.body();
        Future<byte[]> read = READERS.submit(() -> in.readNBytes(MAX_BYTES));
        try {
            return new String(read.get(BODY_DEADLINE.toMillis(), TimeUnit.MILLISECONDS), StandardCharsets.UTF_8);
        } catch (TimeoutException e) {
            read.cancel(true);
            throw new FetchException("Page took longer than " + BODY_DEADLINE.toSeconds() + " s to load");
        } catch (ExecutionException e) {
            throw new FetchException("Read failed: " + e.getCause().getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FetchException("Interrupted");
        } finally {
            closeQuietly(res); // also unblocks a read that is still waiting on a slow server
        }
    }

    private static void closeQuietly(HttpResponse<InputStream> res) {
        try {
            res.body().close();
        } catch (IOException ignored) {
            // nothing useful to do
        }
    }

    /** Rejects anything but http(s) to a host whose every address is publicly routable. */
    static void requirePublicHttp(URI uri) throws FetchException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new FetchException("Unsupported scheme: " + scheme);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new FetchException("No host");
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(uri.getHost());
        } catch (IOException e) {
            throw new FetchException("Unknown host");
        }
        for (InetAddress a : addresses) {
            if (!isPublic(a)) {
                throw new FetchException("Refusing non-public address");
            }
        }
    }

    static boolean isPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) {
            return false;
        }
        byte[] b = a.getAddress();
        if (a instanceof Inet6Address) {
            return (b[0] & 0xfe) != 0xfc; // fc00::/7 unique local
        }
        int first = b[0] & 0xff;
        int second = b[1] & 0xff;
        // 100.64.0.0/10 carrier-grade NAT, 0.0.0.0/8, 192.0.0.0/24, 198.18.0.0/15 benchmarking
        return !(first == 0
                || (first == 100 && second >= 64 && second <= 127)
                || (first == 192 && second == 0 && (b[2] & 0xff) == 0)
                || (first == 198 && (second == 18 || second == 19)));
    }
}
