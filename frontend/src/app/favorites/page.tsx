"use client";

import { useQuery } from "@tanstack/react-query";
import { Heart, TriangleAlert, UserRound } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect } from "react";

import { useAuth } from "@/components/auth/auth-provider";
import { CafeRow, CafeRowSkeleton } from "@/components/cafe/cafe-row";
import { DataAttribution } from "@/components/cafe/data-attribution";
import { PageState, primaryButton } from "@/components/cafe/page-state";
import { useGeolocation } from "@/hooks/use-geolocation";
import { fetchFavorites } from "@/lib/api";

export default function FavoritesPage() {
  const { enabled, loading, user, accessToken } = useAuth();
  const router = useRouter();
  const { state: location } = useGeolocation();
  // Distance is a nice-to-have here: don't block the list on location.
  const coords = location.status === "ready" ? location.coords : null;
  const locating = location.status === "locating" && !location.slow;

  useEffect(() => {
    if (enabled && !loading && !user) router.replace("/login?next=/favorites");
  }, [enabled, loading, user, router]);

  const favorites = useQuery({
    queryKey: ["favorites", "list", coords?.lat, coords?.lng],
    queryFn: () => fetchFavorites(accessToken!, coords),
    enabled: accessToken != null && !locating,
  });

  const available = favorites.data?.filter((f) => f.cafe != null) ?? [];
  const gone = (favorites.data?.length ?? 0) - available.length;

  return (
    <div className="mx-auto w-full max-w-5xl px-4 pt-12 pb-24 sm:px-6 sm:pt-16">
      <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">Saved</p>
      <h1 className="mt-3 font-display text-4xl leading-[1.05] tracking-[-0.015em] sm:text-5xl">
        Your <em className="text-caramel-ink">saved</em> cafés.
      </h1>
      <p className="mt-3 text-muted-foreground">Places you&apos;ve kept for later, newest first.</p>

      <div className="mt-10" aria-busy={favorites.isPending && accessToken != null}>
        {!enabled ? (
          <PageState icon={UserRound} title="Accounts aren't switched on yet">
            Saving cafés needs an account. You can still find cafés and get directions without one.
          </PageState>
        ) : favorites.isError ? (
          <PageState
            icon={TriangleAlert}
            title="Couldn't load your saved cafés"
            tone="problem"
            action={
              <button type="button" onClick={() => favorites.refetch()} className={primaryButton}>
                Try again
              </button>
            }
          >
            {favorites.error.message}
          </PageState>
        ) : !favorites.data ? (
          <ol className="border-t">
            {Array.from({ length: 3 }, (_, i) => (
              <CafeRowSkeleton key={i} />
            ))}
          </ol>
        ) : favorites.data.length === 0 ? (
          <PageState
            icon={Heart}
            title="Nothing saved yet"
            action={
              <Link href="/match" className={primaryButton}>
                Find a café
              </Link>
            }
          >
            Tap the heart on any café to keep it here.
          </PageState>
        ) : (
          <>
            <ol className="border-t">
              {available.map((f, i) => (
                <CafeRow key={f.placeId} cafe={f.cafe!} index={i} userCoords={coords} />
              ))}
            </ol>
            {gone > 0 && (
              <p className="mt-4 text-sm text-muted-foreground">
                {gone} saved café{gone === 1 ? " is" : "s are"} no longer available.
              </p>
            )}
            <DataAttribution className="mt-8" />
          </>
        )}
      </div>
    </div>
  );
}
