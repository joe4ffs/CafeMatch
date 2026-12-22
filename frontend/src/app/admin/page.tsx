"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Inbox, Lock, TriangleAlert, X } from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";

import { PageState, primaryButton, secondaryButton } from "@/components/cafe/page-state";
import { PageHeading, ROLE_LABELS } from "@/components/owner/owner-ui";
import { useRequireSignIn } from "@/hooks/use-require-sign-in";
import { ApiError, decideClaim, fetchClaimsForReview } from "@/lib/api";

export default function AdminPage() {
  return (
    <Suspense>
      <ClaimReview />
    </Suspense>
  );
}

function ClaimReview() {
  const { accessToken } = useRequireSignIn();
  const queryClient = useQueryClient();
  const claims = useQuery({
    queryKey: ["admin", "claims"],
    queryFn: () => fetchClaimsForReview(accessToken!),
    enabled: accessToken != null,
    retry: (n, e) => !(e instanceof ApiError && e.status < 500) && n < 1,
  });
  const decide = useMutation({
    mutationFn: ({ id, approve }: { id: string; approve: boolean }) => decideClaim(accessToken!, id, approve),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin", "claims"] }),
  });

  return (
    <div className="mx-auto w-full max-w-4xl px-4 pt-12 pb-24 sm:px-6 sm:pt-16">
      <PageHeading eyebrow="Admin" lead="Approve a claim only when you're confident the person runs the café. Approved owners can change what guests see.">
        Owner <em className="text-caramel-ink">claims</em>.
      </PageHeading>

      <div className="mt-10">
        {claims.isError ? (
          claims.error instanceof ApiError && claims.error.status === 403 ? (
            <PageState icon={Lock} title="Admins only">
              {claims.error.message}
            </PageState>
          ) : (
            <PageState
              icon={TriangleAlert}
              title="Couldn't load claims"
              tone="problem"
              action={
                <button type="button" onClick={() => claims.refetch()} className={primaryButton}>
                  Try again
                </button>
              }
            >
              {claims.error.message}
            </PageState>
          )
        ) : !claims.data ? (
          <div aria-busy="true" className="h-40 animate-pulse rounded-lg bg-muted" />
        ) : claims.data.length === 0 ? (
          <PageState icon={Inbox} title="Nothing to review">
            New claims for real cafés will appear here.
          </PageState>
        ) : (
          <ul className="space-y-4">
            {claims.data.map((c) => (
              <li key={c.id} className="rounded-lg border bg-card p-5 sm:p-6">
                <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                  <div className="min-w-0 space-y-1.5">
                    <Link href={`/cafes/${encodeURIComponent(c.placeId)}`} className="font-display text-2xl hover:underline hover:decoration-caramel">
                      {c.cafeName}
                    </Link>
                    <p className="text-sm">
                      <span className="font-medium">{c.email}</span>
                      <span className="text-muted-foreground"> · {ROLE_LABELS[c.role]}</span>
                      {c.phone && <span className="text-muted-foreground"> · {c.phone}</span>}
                    </p>
                    {c.note && <p className="max-w-xl text-sm whitespace-pre-line text-muted-foreground">{c.note}</p>}
                    <p className="text-xs text-muted-foreground">
                      {new Date(c.createdAt).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" })}
                    </p>
                  </div>
                  <div className="flex shrink-0 gap-2">
                    <button
                      type="button"
                      disabled={decide.isPending}
                      onClick={() => decide.mutate({ id: c.id, approve: true })}
                      className={primaryButton}
                    >
                      <Check className="size-4" aria-hidden />
                      Approve
                    </button>
                    <button
                      type="button"
                      disabled={decide.isPending}
                      onClick={() => decide.mutate({ id: c.id, approve: false })}
                      className={secondaryButton}
                    >
                      <X className="size-4" aria-hidden />
                      Reject
                    </button>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
        {decide.isError && (
          <p role="alert" className="mt-4 text-sm text-destructive">
            {decide.error.message}
          </p>
        )}
      </div>
    </div>
  );
}
