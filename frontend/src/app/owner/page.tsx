"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowRight, ShieldCheck, Store, TriangleAlert, UserRound } from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";

import { PageState, primaryButton, secondaryButton } from "@/components/cafe/page-state";
import { ClaimStatusBadge, PageHeading, ROLE_LABELS } from "@/components/owner/owner-ui";
import { useRequireSignIn } from "@/hooks/use-require-sign-in";
import { fetchMe, fetchMyClaims } from "@/lib/api";

export default function OwnerPage() {
  return (
    <Suspense>
      <OwnerDashboard />
    </Suspense>
  );
}

function OwnerDashboard() {
  const { enabled, accessToken } = useRequireSignIn();
  const claims = useQuery({
    queryKey: ["owner", "claims"],
    queryFn: () => fetchMyClaims(accessToken!),
    enabled: accessToken != null,
  });
  const me = useQuery({ queryKey: ["me"], queryFn: () => fetchMe(accessToken!), enabled: accessToken != null });

  return (
    <div className="mx-auto w-full max-w-4xl px-4 pt-12 pb-24 sm:px-6 sm:pt-16">
      <PageHeading
        eyebrow="For café owners"
        lead="Confirm what your café offers. Owner-confirmed facts show as “Confirmed by the café” and count more than any review when CafeMatch ranks cafés."
      >
        Your <em className="text-caramel-ink">cafés</em>.
      </PageHeading>

      {me.data?.admin && (
        <Link href="/admin" className={`${secondaryButton} mt-8`}>
          <ShieldCheck className="size-4" aria-hidden />
          Review owner claims
        </Link>
      )}

      <div className="mt-10" aria-busy={claims.isPending && accessToken != null}>
        {!enabled ? (
          <PageState icon={UserRound} title="Accounts aren't switched on yet">
            Owner tools need sign-in, which isn&apos;t set up on this server.
          </PageState>
        ) : claims.isError ? (
          <PageState
            icon={TriangleAlert}
            title="Couldn't load your cafés"
            tone="problem"
            action={
              <button type="button" onClick={() => claims.refetch()} className={primaryButton}>
                Try again
              </button>
            }
          >
            {claims.error.message}
          </PageState>
        ) : !claims.data ? (
          <ul className="divide-y border-y">
            {Array.from({ length: 2 }, (_, i) => (
              <li key={i} className="flex items-center justify-between py-6">
                <div className="h-6 w-56 animate-pulse rounded bg-muted" />
                <div className="h-9 w-32 animate-pulse rounded bg-muted" />
              </li>
            ))}
          </ul>
        ) : claims.data.length === 0 ? (
          <PageState
            icon={Store}
            title="No cafés yet"
            action={
              <Link href="/discover" className={primaryButton}>
                Find your café
                <ArrowRight className="size-4" aria-hidden />
              </Link>
            }
          >
            Find your café on CafeMatch, open its page and choose &ldquo;Claim this café&rdquo;.
          </PageState>
        ) : (
          <ul className="divide-y border-y">
            {claims.data.map((c) => (
              <li key={c.id} className="flex flex-col gap-4 py-6 sm:flex-row sm:items-center sm:justify-between">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-3">
                    <Link href={`/cafes/${encodeURIComponent(c.placeId)}`} className="font-display text-2xl hover:underline hover:decoration-caramel">
                      {c.cafeName}
                    </Link>
                    <ClaimStatusBadge status={c.status} />
                  </div>
                  <p className="mt-1 text-sm text-muted-foreground">
                    {ROLE_LABELS[c.role]} · claimed {new Date(c.createdAt).toLocaleDateString(undefined, { dateStyle: "medium" })}
                  </p>
                </div>
                {c.status === "APPROVED" ? (
                  <Link href={`/owner/cafes/${encodeURIComponent(c.placeId)}`} className={primaryButton}>
                    Update café facts
                    <ArrowRight className="size-4" aria-hidden />
                  </Link>
                ) : c.status === "PENDING" ? (
                  <p className="text-sm text-muted-foreground">We&apos;ll check your claim and let you edit soon.</p>
                ) : (
                  <Link href={`/owner/claim?placeId=${encodeURIComponent(c.placeId)}`} className={secondaryButton}>
                    Claim again
                  </Link>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}
