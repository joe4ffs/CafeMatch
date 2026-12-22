"use client";

/* eslint-disable @next/next/no-img-element -- photos come via our /api/photos redirect or the café's own site */
import { useState } from "react";

import { useEnrichment } from "@/hooks/use-enrichment";
import { cn } from "@/lib/utils";
import type { PhotoRef } from "@/types/cafe";

import { CafeEmblem } from "./cafe-emblem";

/**
 * A café's image, from the most to the least direct source:
 * 1. its Google Maps photo, with the required credit;
 * 2. a photo the café published on its own website ("From the café's website");
 * 3. its official logo from that website, or an illustrated emblem for its kind of place.
 * Never a photo from image search: those are often another branch or another café entirely.
 */
export function CafeVisual({
  photo,
  name,
  placeId,
  kind,
  className,
  showCredit = true,
  placeholder = "centered",
}: {
  photo: PhotoRef | null;
  name: string | null;
  /** When given, the café's own website photos and logo are used if Google has no photo. */
  placeId?: string;
  /** Google's primary type, so the illustration matches the kind of place. */
  kind?: string | null;
  className?: string;
  showCredit?: boolean;
  /** "watermark": a large, faint glyph to the right, for full-bleed heroes with text over them. */
  placeholder?: "centered" | "watermark";
}) {
  const enrichment = useEnrichment(photo ? null : placeId);
  const [failed, setFailed] = useState<Set<string>>(() => new Set());
  const markFailed = (url: string) => setFailed((prev) => new Set(prev).add(url));

  const sitePhoto = enrichment.data?.photos?.find((p) => !failed.has(p.url)) ?? null;
  const logo = enrichment.data?.logo && !failed.has(enrichment.data.logo.url) ? enrichment.data.logo : null;
  const author = photo?.attributions[0];

  return (
    <div className={cn("relative overflow-hidden bg-night", className)}>
      {photo ? (
        <img src={photo.url} alt={name ?? "Café photo"} loading="lazy" className="size-full object-cover" />
      ) : sitePhoto ? (
        <img
          src={sitePhoto.url}
          alt={`${name ?? "Café"}, from its website`}
          loading="lazy"
          referrerPolicy="no-referrer"
          className="size-full object-cover"
          onError={() => markFailed(sitePhoto.url)}
        />
      ) : (
        <CafeEmblem
          name={name}
          kind={kind}
          // In a hero the logo already has its own tile, so the backdrop stays a quiet glyph.
          logoUrl={placeholder === "centered" ? logo?.url : null}
          variant={placeholder}
          onLogoError={() => logo && markFailed(logo.url)}
        />
      )}

      {showCredit && photo && author?.displayName && (
        <a
          href={author.uri ?? undefined}
          target="_blank"
          rel="noopener noreferrer"
          className="absolute right-0 bottom-0 z-10 max-w-[80%] truncate rounded-tl-md bg-black/55 px-2 py-0.5 text-[11px] text-white hover:underline"
        >
          Google Maps · {author.displayName}
        </a>
      )}
      {showCredit && !photo && sitePhoto && (
        <a
          href={sitePhoto.sourceUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="absolute right-0 bottom-0 z-10 max-w-[80%] truncate rounded-tl-md bg-black/55 px-2 py-0.5 text-[11px] text-white hover:underline"
        >
          From the café&apos;s website
        </a>
      )}
    </div>
  );
}
