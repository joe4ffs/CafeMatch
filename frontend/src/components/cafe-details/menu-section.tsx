import { ExternalLink, FileText, Globe, Image as ImageIcon, Phone, ShoppingBag, TriangleAlert, UtensilsCrossed } from "lucide-react";

import type { CafeDetails, CafeEnrichment } from "@/types/cafe";

const KIND = {
  PAGE: { icon: UtensilsCrossed, title: "Official café menu", action: "View menu" },
  PDF: { icon: FileText, title: "Official café menu (PDF)", action: "Open menu PDF" },
  IMAGE: { icon: ImageIcon, title: "Official café menu (image)", action: "View menu image" },
  ORDERING: { icon: ShoppingBag, title: "Ordering page", action: "Open ordering page" },
} as const;

/**
 * Where the menu lives, and who published it. We link to the source instead of
 * re-typing it, and never guess items or prices.
 */
export function MenuSection({ cafe, enrichment }: { cafe: CafeDetails; enrichment: CafeEnrichment | undefined }) {
  const checking = !enrichment || enrichment.status === "PENDING" || enrichment.status === "NOT_STARTED";
  const menu = enrichment?.menu;

  if (checking) {
    return (
      <div className="flex items-center gap-3 text-sm text-muted-foreground" aria-live="polite">
        <span className="size-2 animate-pulse rounded-full bg-caramel" aria-hidden />
        Checking the café&apos;s website for an official menu…
      </div>
    );
  }

  if (menu) {
    const k = KIND[menu.kind];
    const Icon = k.icon;
    const official = menu.official && menu.kind !== "ORDERING";
    return (
      <div>
        <div className="flex items-start gap-4">
          <span className="flex size-11 shrink-0 items-center justify-center rounded-md bg-secondary text-caramel-ink" aria-hidden>
            <Icon className="size-5" />
          </span>
          <div className="min-w-0 flex-1">
            <p className="font-display text-xl">{official ? k.title : menu.kind === "ORDERING" ? k.title : "Menu (not on the café's own site)"}</p>
            <p className="mt-1 text-sm text-muted-foreground">
              {official ? "Published by the café" : "Published on a third-party site"} ·{" "}
              <span className="break-all">{hostOf(menu.url)}</span>
            </p>
            {menu.possiblyOutdated && (
              <p className="mt-3 flex items-center gap-2 text-sm text-amber-700">
                <TriangleAlert className="size-4 shrink-0" aria-hidden />
                May be outdated: it mentions {menu.year}.
              </p>
            )}
          </div>
        </div>
        <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-dashed pt-4">
          <p className="text-xs text-muted-foreground">
            Found {formatDate(enrichment.checkedAt)}. Prices may change, so check before you go.
          </p>
          <a
            href={menu.url}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex h-10 items-center gap-2 rounded-md bg-primary px-4 text-sm font-medium text-primary-foreground transition-colors hover:bg-primary/90 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
          >
            {k.action}
            <ExternalLink className="size-3.5" aria-hidden />
          </a>
        </div>
      </div>
    );
  }

  // No menu found: say so plainly and offer the real ways to find out.
  const website = cafe.websiteUri ?? enrichment?.website;
  return (
    <div>
      <p className="font-display text-xl">Menu not available online</p>
      <p className="mt-1 max-w-xl text-sm leading-relaxed text-muted-foreground">
        {enrichment?.status === "BLOCKED" || enrichment?.status === "FAILED"
          ? "We couldn't read the café's website, and we don't guess items or prices."
          : "We didn't find a published menu, and we don't guess items or prices."}
      </p>
      {(cafe.phone || website) && (
        <div className="mt-4 flex flex-wrap gap-2">
          {cafe.phone && (
            <a href={`tel:${cafe.phone}`} className={chip}>
              <Phone className="size-4" aria-hidden />
              Call the café
            </a>
          )}
          {website && (
            <a href={website} target="_blank" rel="noopener noreferrer" className={chip}>
              <Globe className="size-4" aria-hidden />
              Visit their website
            </a>
          )}
        </div>
      )}
    </div>
  );
}

const chip =
  "inline-flex h-10 items-center gap-2 rounded-md border bg-card px-4 text-sm transition-colors hover:border-foreground/30 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none";

function hostOf(url: string) {
  try {
    return new URL(url).hostname.replace(/^www\./, "");
  } catch {
    return url;
  }
}

function formatDate(iso: string) {
  return new Date(iso).toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });
}
