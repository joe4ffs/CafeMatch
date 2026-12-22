"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Coffee, LoaderCircle, TriangleAlert, UserRound } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";

import { PageState, primaryButton } from "@/components/cafe/page-state";
import { PageHeading, ROLE_LABELS } from "@/components/owner/owner-ui";
import { ChipGroup } from "@/components/recommendation/chip-group";
import { useRequireSignIn } from "@/hooks/use-require-sign-in";
import { type ClaimRole, fetchCafeDetails, submitClaim } from "@/lib/api";
import type { Option } from "@/lib/preferences";

const ROLES: Option<ClaimRole>[] = (Object.keys(ROLE_LABELS) as ClaimRole[]).map((r) => ({ value: r, label: ROLE_LABELS[r] }));
const PLACE_ID = /^[A-Za-z0-9_-]{10,300}$/;

export default function ClaimPage() {
  return (
    <Suspense>
      <ClaimForm />
    </Suspense>
  );
}

function ClaimForm() {
  const { enabled, accessToken } = useRequireSignIn();
  const placeId = useSearchParams().get("placeId") ?? "";
  const validId = PLACE_ID.test(placeId);
  const router = useRouter();
  const queryClient = useQueryClient();
  const [role, setRole] = useState<ClaimRole | null>("OWNER");
  const [phone, setPhone] = useState("");
  const [note, setNote] = useState("");

  const cafe = useQuery({
    queryKey: ["cafe", placeId, undefined, undefined],
    queryFn: () => fetchCafeDetails(placeId, null),
    enabled: validId,
    staleTime: 5 * 60_000,
  });

  const claim = useMutation({
    mutationFn: () => submitClaim(accessToken!, { placeId, role: role!, phone: phone.trim() || null, note: note.trim() || null }),
    onSuccess: (c) => {
      queryClient.invalidateQueries({ queryKey: ["owner"] });
      router.push(c.status === "APPROVED" ? `/owner/cafes/${encodeURIComponent(c.placeId)}` : "/owner");
    },
  });

  if (!enabled) {
    return (
      <Shell>
        <PageState icon={UserRound} title="Accounts aren't switched on yet">
          Claiming a café needs sign-in, which isn&apos;t set up on this server.
        </PageState>
      </Shell>
    );
  }
  if (!validId || cafe.isError) {
    return (
      <Shell>
        <PageState
          icon={Coffee}
          title="Which café?"
          action={
            <Link href="/discover" className={primaryButton}>
              Find your café
            </Link>
          }
        >
          Open your café&apos;s page on CafeMatch and choose &ldquo;Claim this café&rdquo; to start.
        </PageState>
      </Shell>
    );
  }

  const phoneInvalid = phone !== "" && !/^[0-9+()\- ]{6,40}$/.test(phone);

  return (
    <Shell>
      <PageHeading
        eyebrow="Claim a café"
        lead={
          placeId.startsWith("demo_")
            ? "This is a demo café, so your claim is approved straight away and you can try the owner tools."
            : "We check every claim before you can edit a café's facts. It usually takes a day or two."
        }
      >
        {cafe.data ? cafe.data.name ?? "Unnamed café" : <span className="inline-block h-12 w-72 animate-pulse rounded bg-muted align-middle" />}
      </PageHeading>

      <form
        className="mt-10 max-w-xl space-y-8"
        onSubmit={(e) => {
          e.preventDefault();
          if (role && !phoneInvalid) claim.mutate();
        }}
      >
        <ChipGroup label="Your role at this café" options={ROLES} value={role} onChange={setRole} />

        <div>
          <label htmlFor="claim-phone" className="text-sm font-medium">
            Phone number <span className="font-normal text-muted-foreground">(optional, helps us verify you)</span>
          </label>
          <input
            id="claim-phone"
            type="tel"
            inputMode="tel"
            autoComplete="tel"
            maxLength={40}
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            aria-invalid={phoneInvalid}
            aria-describedby={phoneInvalid ? "claim-phone-error" : undefined}
            placeholder="+880 1XXX-XXXXXX"
            className="mt-2 h-11 w-full rounded-md border bg-card px-3.5 outline-none focus:border-caramel/60 focus:ring-3 focus:ring-ring/30 aria-invalid:border-destructive"
          />
          {phoneInvalid && (
            <p id="claim-phone-error" className="mt-1.5 text-sm text-destructive">
              Use digits, spaces and + ( ) - only.
            </p>
          )}
        </div>

        <div>
          <label htmlFor="claim-note" className="text-sm font-medium">
            Anything that helps us confirm it&apos;s you <span className="font-normal text-muted-foreground">(optional)</span>
          </label>
          <textarea
            id="claim-note"
            rows={3}
            maxLength={1000}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="e.g. our Facebook page, or a business email on the café's domain"
            className="mt-2 w-full resize-none rounded-md border bg-card px-3.5 py-3 outline-none focus:border-caramel/60 focus:ring-3 focus:ring-ring/30"
          />
        </div>

        {claim.isError && (
          <p role="alert" className="flex items-start gap-2 text-sm text-destructive">
            <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
            {claim.error.message}
          </p>
        )}

        <button type="submit" disabled={!role || phoneInvalid || claim.isPending || !accessToken} className={primaryButton}>
          {claim.isPending && <LoaderCircle className="size-4 animate-spin" aria-hidden />}
          Claim this café
        </button>
      </form>
    </Shell>
  );
}

function Shell({ children }: { children: React.ReactNode }) {
  return <div className="mx-auto w-full max-w-4xl px-4 pt-12 pb-24 sm:px-6 sm:pt-16">{children}</div>;
}
