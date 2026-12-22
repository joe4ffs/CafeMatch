package com.cafematch.enrichment;

import java.net.URI;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.cafematch.enrichment.CafeEnrichment.Logo;
import com.cafematch.enrichment.CafeEnrichment.Menu;
import com.cafematch.enrichment.CafeEnrichment.Photo;
import com.cafematch.enrichment.CafeEnrichment.Social;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds a café's official logo, photos, menu and social links in its homepage HTML.
 * Pure (no I/O): the caller fetches, this only reads what the café itself published.
 */
public final class WebsiteExtractor {

    public record Extraction(Logo logo, Menu menu, List<Social> socials, List<Photo> photos) {}

    /** Tracking pixels and ad beacons that sit in page headers but are never logos. */
    private static final Pattern TRACKER = Pattern.compile(
            "(facebook\\.com/tr|google-analytics|googletagmanager|doubleclick|bat\\.bing|pixel|analytics|beacon)");

    /** Food-ordering / aggregator platforms: a page there is a third-party menu, and its icons are the platform's. */
    static final Pattern PLATFORM_HOSTS = Pattern.compile(
            "(foodpanda|pathao|ubereats|deliveroo|grubhub|doordash|hungrynaki|shohoz|foodi|quicklyservices|menulog)\\.");

    /** Logo methods, most trustworthy first. */
    private static final List<String> LOGO_RANK = List.of("STRUCTURED_DATA", "HEADER_IMAGE", "TOUCH_ICON", "FAVICON");

    private static final Set<String> BUSINESS_TYPES = Set.of("organization", "localbusiness", "restaurant",
            "cafeorcoffeeshop", "foodestablishment", "bakery", "brand", "store");

    private static final Pattern MENU_TEXT = Pattern.compile(
            "^(our |the |full |view |see |food |drinks? |coffee |café |cafe )?(menu|menus|food ?(&|and) ?drinks?|drinks?)( menu)?$");
    private static final Pattern MENU_HREF = Pattern.compile("(^|[/_\\-.])(menu|menus|food-menu|drinks)([/_\\-.]|$)");
    private static final Pattern YEAR = Pattern.compile("\\b(20[0-9]{2})\\b");

    private final JsonMapper json;

    public WebsiteExtractor(JsonMapper json) {
        this.json = json;
    }

    public Extraction extract(String html, URI pageUri) {
        Document doc = Jsoup.parse(html, pageUri.toString());
        StructuredData sd = structuredData(doc);
        Logo logo = logo(doc, sd, pageUri);
        return new Extraction(logo, menu(doc, sd, pageUri), socials(doc), photos(doc, sd, pageUri, logo));
    }

    // ---- Photos ------------------------------------------------------------------------------

    static final int MAX_PHOTOS = 6;
    /** Page images smaller than this (by declared width) are icons, badges or thumbnails. */
    private static final int MIN_PAGE_IMAGE_WIDTH = 400;
    /** File names that are never photos of the café. */
    private static final Pattern NOT_A_PHOTO = Pattern.compile(
            "(logo|icon|favicon|sprite|avatar|badge|banner-ad|placeholder|loader|spinner|payment|visa|mastercard|"
                    + "bkash|nagad|app-?store|google-?play|qr|flag|arrow|star|rating)", Pattern.CASE_INSENSITIVE);

    /**
     * Photos the café published itself, most deliberate first: the image declared in its structured data,
     * the preview image it chose for sharing, then large photos on the homepage. Only https (they're shown
     * inside the app), never the logo, trackers, icons or SVG artwork.
     */
    private List<Photo> photos(Document doc, StructuredData sd, URI page, Logo logo) {
        // On an ordering platform the photos are the platform's (or other restaurants'), not this café's.
        if (PLATFORM_HOSTS.matcher(hostOf(page.toString()) + ".").find()) {
            return List.of();
        }
        Map<String, Photo> found = new LinkedHashMap<>();
        String logoUrl = logo == null ? "" : logo.url();
        String siteHost = hostOf(page.toString());
        java.util.function.BiConsumer<String, String> add = (raw, method) -> absoluteHttps(raw, page)
                .filter(u -> !u.equals(logoUrl) && looksLikePhoto(u) && hostedByTheCafe(u, siteHost))
                .ifPresent(u -> found.putIfAbsent(u, new Photo(u, method, page.toString())));

        sd.images().forEach(u -> add.accept(u, "STRUCTURED_DATA"));
        for (Element meta : doc.select("meta[property=og:image], meta[property=og:image:secure_url], "
                + "meta[name=twitter:image], meta[name=twitter:image:src]")) {
            add.accept(meta.attr("content"), "SHARE_IMAGE");
        }
        for (Element img : doc.select("img")) {
            if (found.size() >= MAX_PHOTOS) {
                break;
            }
            if (isTrackerOrPixel(img) || img.closest("header, nav, footer, [class*=logo], [id*=logo]") != null) {
                continue;
            }
            int width = declaredWidth(img);
            if (width > 0 && width < MIN_PAGE_IMAGE_WIDTH) {
                continue;
            }
            String src = bestSource(img);
            // Without a declared size, only trust images the page itself marks as large (a srcset with big widths).
            if (width == 0 && largestSrcsetWidth(img) < MIN_PAGE_IMAGE_WIDTH) {
                continue;
            }
            add.accept(src, "PAGE_IMAGE");
        }
        // Many themes set the hero photo as a CSS background (inline style), not an <img>.
        for (Element el : doc.select("[style*=background]")) {
            if (found.size() >= MAX_PHOTOS) {
                break;
            }
            if (el.closest("header, nav, footer, [class*=logo], [id*=logo]") != null) {
                continue;
            }
            Matcher m = CSS_URL.matcher(el.attr("style"));
            while (m.find()) {
                String url = m.group(2).trim();
                if (PHOTO_FILE.matcher(pathOf(absoluteHttp(url, page).orElse(""))).find()) {
                    add.accept(url, "PAGE_IMAGE");
                }
            }
        }
        return found.values().stream().limit(MAX_PHOTOS).toList();
    }

    private static final Pattern CSS_URL = Pattern.compile("url\\(\\s*(['\"]?)([^'\")]+)\\1\\s*\\)");
    /** Background images are often textures or patterns; only take real photo files. */
    private static final Pattern PHOTO_FILE = Pattern.compile("\\.(jpe?g|webp|avif)$");

    /** Image hosts sites use for their own uploads (WordPress, Wix, Squarespace, Shopify, common CDNs). */
    private static final Pattern MEDIA_HOSTS = Pattern.compile(
            "(^|\\.)(wp\\.com|wixstatic\\.com|squarespace-cdn\\.com|shopify\\.com|cloudfront\\.net|"
                    + "cloudinary\\.com|imgix\\.net|googleusercontent\\.com|b-cdn\\.net|akamaized\\.net)$");

    /**
     * Only the café's own site (or its CDN) or a standard upload host. A theme's demo image on the
     * theme vendor's server ("laurent.qodeinteractive.com/.../open_graph.jpg") is not a photo of the café.
     */
    static boolean hostedByTheCafe(String url, String siteHost) {
        String host = hostOf(url);
        return sameSite(registrable(host), registrable(siteHost)) || MEDIA_HOSTS.matcher(host).find();
    }

    /** "cdn.northendcoffee.com" -> "northendcoffee.com"; keeps "example.com.bd" as three labels. */
    private static String registrable(String host) {
        String[] labels = host.split("\\.");
        int keep = labels.length >= 3 && labels[labels.length - 2].matches("com|net|org|co|gov|edu|ac") ? 3 : 2;
        return labels.length <= keep ? host
                : String.join(".", java.util.Arrays.copyOfRange(labels, labels.length - keep, labels.length));
    }

    private static boolean looksLikePhoto(String url) {
        String path = pathOf(url);
        return !path.endsWith(".svg") && !path.endsWith(".ico") && !path.endsWith(".gif")
                && !NOT_A_PHOTO.matcher(path).find() && !TRACKER.matcher(url.toLowerCase(Locale.ROOT)).find();
    }

    private static final Pattern LEADING_NUMBER = Pattern.compile("^(\\d+)");

    private static int declaredWidth(Element img) {
        Matcher m = LEADING_NUMBER.matcher(img.attr("width").trim());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static final Pattern SRCSET_WIDTH = Pattern.compile("(\\S+)\\s+(\\d+)w");

    private static int largestSrcsetWidth(Element img) {
        Matcher m = SRCSET_WIDTH.matcher(srcset(img));
        int max = 0;
        while (m.find()) {
            max = Math.max(max, Integer.parseInt(m.group(2)));
        }
        return max;
    }

    /** The largest srcset candidate (lazy-loading themes often leave src as a blur placeholder). */
    private static String bestSource(Element img) {
        Matcher m = SRCSET_WIDTH.matcher(srcset(img));
        String best = null;
        int bestWidth = 0;
        while (m.find()) {
            int w = Integer.parseInt(m.group(2));
            if (w > bestWidth && w <= 2400) {
                bestWidth = w;
                best = m.group(1);
            }
        }
        if (best != null) {
            return resolve(img, best);
        }
        String dataSrc = img.attr("abs:data-src");
        return !dataSrc.isEmpty() ? dataSrc : img.attr("abs:src");
    }

    private static String srcset(Element img) {
        String s = img.attr("srcset");
        return s.isEmpty() ? img.attr("data-srcset") : s;
    }

    private static String resolve(Element img, String url) {
        try {
            return URI.create(img.baseUri()).resolve(url.replace(" ", "%20")).toString();
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    // ---- Logo --------------------------------------------------------------------------------

    private Logo logo(Document doc, StructuredData sd, URI page) {
        List<Logo> candidates = new ArrayList<>();
        sd.logo().flatMap(u -> absoluteHttps(u, page)).ifPresent(u -> candidates.add(new Logo(u, "STRUCTURED_DATA", page.toString())));

        for (Element img : doc.select("header img[src], nav img[src], img[class*=logo][src], img[id*=logo][src], "
                + "[class*=logo] img[src], [id*=logo] img[src], a[class*=brand] img[src], img[alt~=(?i)logo][src]")) {
            if (isTrackerOrPixel(img)) {
                continue;
            }
            Optional<String> url = absoluteHttps(img.attr("abs:src"), page);
            if (url.isPresent()) {
                candidates.add(new Logo(url.get(), "HEADER_IMAGE", page.toString()));
                break; // the first real header/brand image is the logo far more often than later ones
            }
        }
        // On an ordering platform, the icons belong to the platform, not the café.
        if (!PLATFORM_HOSTS.matcher(hostOf(page.toString()) + ".").find()) {
            for (Element link : doc.select("link[rel~=(?i)apple-touch-icon][href]")) {
                absoluteHttps(link.attr("abs:href"), page).ifPresent(u -> candidates.add(new Logo(u, "TOUCH_ICON", page.toString())));
            }
            doc.select("link[rel~=(?i)^(shortcut )?icon$][href]").stream()
                    .max(Comparator.comparingInt(WebsiteExtractor::iconSize))
                    .flatMap(link -> absoluteHttps(link.attr("abs:href"), page))
                    .ifPresent(u -> candidates.add(new Logo(u, "FAVICON", page.toString())));
        }

        return candidates.stream().min(Comparator.comparingInt(l -> LOGO_RANK.indexOf(l.method()))).orElse(null);
    }

    private static boolean isTrackerOrPixel(Element img) {
        return img.parents().stream().anyMatch(p -> p.normalName().equals("noscript"))
                || TRACKER.matcher(img.attr("src").toLowerCase(Locale.ROOT)).find()
                || "1".equals(img.attr("width")) || "1".equals(img.attr("height"));
    }

    private static int iconSize(Element link) {
        String sizes = link.attr("sizes").toLowerCase(Locale.ROOT);
        if (link.attr("href").toLowerCase(Locale.ROOT).endsWith(".svg") || sizes.equals("any")) {
            return 10_000;
        }
        Matcher m = Pattern.compile("(\\d+)x\\d+").matcher(sizes);
        return m.find() ? Integer.parseInt(m.group(1)) : 16;
    }

    // ---- Menu --------------------------------------------------------------------------------

    private Menu menu(Document doc, StructuredData sd, URI page) {
        Optional<String> declared = sd.menu().flatMap(u -> absoluteHttp(u, page));
        if (declared.isPresent()) {
            return menuFrom(declared.get(), "Menu", page, true);
        }
        record Candidate(String url, String label, int score) {}
        List<Candidate> candidates = new ArrayList<>();
        for (Element a : doc.select("a[href]")) {
            String href = a.attr("abs:href");
            String text = a.text().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            if (href.isBlank() || href.startsWith("mailto:") || href.startsWith("tel:") || href.endsWith("#")) {
                continue;
            }
            String path = pathOf(href);
            int score = 0;
            if (MENU_TEXT.matcher(text).matches()) {
                score += 3;
            }
            if (MENU_HREF.matcher(path).find()) {
                score += 2;
            }
            if (score > 0) {
                candidates.add(new Candidate(href, a.text().trim(), score));
            }
        }
        Menu linked = candidates.stream()
                .max(Comparator.comparingInt(Candidate::score))
                .flatMap(c -> absoluteHttp(c.url(), page).map(u -> menuFrom(u, c.label().isBlank() ? "Menu" : c.label(), page, false)))
                .orElse(null);
        if (linked == null && PLATFORM_HOSTS.matcher(hostOf(page.toString()) + ".").find()) {
            return menuFrom(page.toString(), "Ordering page", page, false);
        }
        return linked;
    }

    private static Menu menuFrom(String url, String label, URI page, boolean declared) {
        String lower = url.toLowerCase(Locale.ROOT);
        String host = hostOf(url);
        boolean ordering = PLATFORM_HOSTS.matcher(host + ".").find();
        String kind = lower.matches(".*\\.pdf(\\?.*)?$") ? "PDF"
                : lower.matches(".*\\.(jpe?g|png|webp)(\\?.*)?$") ? "IMAGE"
                : ordering ? "ORDERING" : "PAGE";
        boolean sameSite = sameSite(host, hostOf(page.toString()));
        Integer year = null;
        Matcher m = YEAR.matcher(label + " " + url);
        while (m.find()) {
            int y = Integer.parseInt(m.group(1));
            year = year == null ? y : Math.max(year, y);
        }
        boolean outdated = year != null && year < Year.now().getValue() - 1;
        return new Menu(url, kind, label, page.toString(), declared || (sameSite && !ordering), year, outdated);
    }

    // ---- Social ------------------------------------------------------------------------------

    private static List<Social> socials(Document doc) {
        Map<String, Social> found = new LinkedHashMap<>();
        for (Element a : doc.select("a[href]")) {
            String href = a.attr("abs:href");
            String host = hostOf(href);
            String network = host.endsWith("facebook.com") || host.equals("fb.com") ? "Facebook"
                    : host.endsWith("instagram.com") ? "Instagram"
                    : host.endsWith("tiktok.com") ? "TikTok" : null;
            if (network != null && href.startsWith("https://") && !pathOf(href).matches("/?(sharer.*|share.*)?")) {
                found.putIfAbsent(network, new Social(network, href));
            }
        }
        return List.copyOf(found.values());
    }

    // ---- schema.org JSON-LD ------------------------------------------------------------------

    private record StructuredData(Optional<String> logo, Optional<String> menu, List<String> images) {}

    private StructuredData structuredData(Document doc) {
        String logo = null;
        String menu = null;
        List<String> images = new ArrayList<>();
        for (Element script : doc.select("script[type=application/ld+json]")) {
            JsonNode root;
            try {
                root = json.readTree(script.data());
            } catch (RuntimeException e) {
                continue; // malformed JSON-LD is common; ignore it
            }
            for (JsonNode node : businessNodes(root)) {
                if (logo == null) {
                    logo = urlOf(node.get("logo"));
                }
                if (menu == null) {
                    menu = urlOf(node.get("hasMenu"));
                }
                if (menu == null) {
                    menu = urlOf(node.get("menu"));
                }
                JsonNode image = node.get("image");
                if (image != null && image.isArray()) {
                    image.values().forEach(i -> {
                        String u = urlOf(i);
                        if (u != null) {
                            images.add(u);
                        }
                    });
                } else if (urlOf(image) != null) {
                    images.add(urlOf(image));
                }
            }
        }
        return new StructuredData(Optional.ofNullable(logo), Optional.ofNullable(menu), images);
    }

    /** Business-typed objects anywhere in the document (top level, arrays, @graph). */
    private static List<JsonNode> businessNodes(JsonNode root) {
        List<JsonNode> out = new ArrayList<>();
        collect(root, out, 0);
        return out;
    }

    private static void collect(JsonNode node, List<JsonNode> out, int depth) {
        if (node == null || depth > 5) {
            return;
        }
        if (node.isArray()) {
            node.values().forEach(n -> collect(n, out, depth + 1));
            return;
        }
        if (!node.isObject()) {
            return;
        }
        JsonNode type = node.get("@type");
        List<String> types = new ArrayList<>();
        if (type != null && type.isString()) {
            types.add(type.stringValue());
        } else if (type != null && type.isArray()) {
            type.values().forEach(t -> types.add(t.asString()));
        }
        if (types.stream().anyMatch(t -> BUSINESS_TYPES.contains(t.toLowerCase(Locale.ROOT)))) {
            out.add(node);
        }
        collect(node.get("@graph"), out, depth + 1);
    }

    private static String urlOf(JsonNode node) {
        if (node == null) {
            return null;
        }
        if (node.isString()) {
            return node.stringValue();
        }
        if (node.isArray() && !node.values().isEmpty()) {
            return urlOf(node.values().iterator().next());
        }
        if (node.isObject()) {
            JsonNode url = node.get("url");
            if (url == null) {
                url = node.get("contentUrl");
            }
            return url != null && url.isString() ? url.stringValue() : null;
        }
        return null;
    }

    // ---- URL helpers -------------------------------------------------------------------------

    /**
     * Logos and photos are shown in the app over https, so only https URLs qualify, and only on public
     * hosts: some sites still point at their developer's machine ("https://localhost:81/...").
     */
    private static Optional<String> absoluteHttps(String url, URI base) {
        return absoluteHttp(url, base).filter(u -> u.startsWith("https://") && isPublicHost(hostOf(u)));
    }

    private static final Pattern PRIVATE_IPV4 = Pattern.compile(
            "^(10\\.|127\\.|192\\.168\\.|169\\.254\\.|172\\.(1[6-9]|2\\d|3[01])\\.|0\\.)");

    static boolean isPublicHost(String host) {
        return host.contains(".") && !host.equals("localhost") && !host.endsWith(".localhost")
                && !host.endsWith(".local") && !host.endsWith(".internal") && !PRIVATE_IPV4.matcher(host).find()
                && !host.startsWith("[");
    }

    private static Optional<String> absoluteHttp(String url, URI base) {
        if (url == null || url.isBlank() || url.startsWith("data:")) {
            return Optional.empty();
        }
        try {
            URI resolved = base.resolve(url.trim().replace(" ", "%20"));
            String scheme = resolved.getScheme() == null ? "" : resolved.getScheme().toLowerCase(Locale.ROOT);
            return scheme.equals("http") || scheme.equals("https") ? Optional.of(resolved.toString()) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url.replace(" ", "%20")).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static String pathOf(String url) {
        try {
            String path = URI.create(url.replace(" ", "%20")).getPath();
            return path == null ? "" : path.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static boolean sameSite(String a, String b) {
        return !a.isEmpty() && (a.equals(b) || a.endsWith("." + b) || b.endsWith("." + a));
    }
}
