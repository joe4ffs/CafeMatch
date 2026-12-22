package com.cafematch.enrichment;

import java.time.Instant;
import java.util.List;

/**
 * What CafeMatch found on a café's own website. Every item names where it came from;
 * nothing here is generated. A missing logo or menu stays missing.
 */
public record CafeEnrichment(
        String placeId,
        Status status,
        String website,
        Logo logo,
        Menu menu,
        List<Social> socials,
        /** Photos the café published on its own site, best first. Never generated, never from image search. */
        List<Photo> photos,
        Instant checkedAt,
        /** Human-readable reason for NO_WEBSITE / BLOCKED / FAILED. */
        String note) {

    public enum Status {
        /** Never requested for this café. */
        NOT_STARTED,
        /** Queued or running in the background. */
        PENDING,
        DONE,
        /** Google lists no website for the café. */
        NO_WEBSITE,
        /** The site's robots.txt asks crawlers not to visit. */
        BLOCKED,
        FAILED
    }

    /**
     * @param method how it was identified: STRUCTURED_DATA (schema.org logo), HEADER_IMAGE,
     *               TOUCH_ICON or FAVICON, from most to least trustworthy
     */
    public record Logo(String url, String method, String sourceUrl) {}

    /**
     * @param kind       PAGE, PDF, IMAGE or ORDERING (third-party ordering page)
     * @param official   true when the link is on the café's own site or declared in its structured data
     * @param year       a year mentioned in the menu link, if any
     * @param possiblyOutdated set when that year is older than last year
     */
    public record Menu(String url, String kind, String label, String sourceUrl, boolean official, Integer year,
            boolean possiblyOutdated) {}

    public record Social(String network, String url) {}

    /**
     * @param method STRUCTURED_DATA (the business's declared image), SHARE_IMAGE (og:/twitter: image the
     *               café chose for link previews) or PAGE_IMAGE (a large photo on its homepage)
     * @param sourceUrl the page it was found on, for the credit link
     */
    public record Photo(String url, String method, String sourceUrl) {}

    public static CafeEnrichment of(String placeId, Status status, String website, String note) {
        return new CafeEnrichment(placeId, status, website, null, null, List.of(), List.of(), Instant.now(), note);
    }
}
