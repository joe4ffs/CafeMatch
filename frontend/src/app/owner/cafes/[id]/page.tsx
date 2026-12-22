"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Check, LoaderCircle, Lock, TriangleAlert } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useState } from "react";

import { PageState, primaryButton, secondaryButton } from "@/components/cafe/page-state";
import { PageHeading } from "@/components/owner/owner-ui";
import { useRequireSignIn } from "@/hooks/use-require-sign-in";
import { ApiError, type CafeFacts, type FactKey, fetchCafeFacts, saveCafeFacts } from "@/lib/api";
import { cn } from "@/lib/utils";

type Answer = boolean | null;

const GROUPS: { title: string; hint: string; items: { key: FactKey; label: string }[] }[] = [
  {
    title: "Facilities",
    hint: "What guests can count on.",
    items: [
      { key: "WIFI", label: "Free Wi-Fi for guests" },
      { key: "CHARGING", label: "Charging points at tables" },
      { key: "OUTDOOR_SEATING", label: "Outdoor seating" },
      { key: "GROUP_SEATING", label: "Tables for groups of 5+" },
      { key: "DESSERT", label: "Desserts" },
      { key: "BREAKFAST", label: "Breakfast" },
      { key: "TAKEAWAY", label: "Takeaway" },
    ],
  },
  {
    title: "Atmosphere",
    hint: "How it usually feels. Answer honestly: wrong answers send the wrong people your way.",
    items: [
      { key: "QUIETNESS", label: "Quiet most of the day" },
      { key: "STUDY", label: "Good for studying or laptop work" },
      { key: "LONG_STAY", label: "Guests are welcome to stay for hours" },
      { key: "COZY", label: "Cozy" },
      { key: "SOCIAL", label: "Lively, good for friends and groups" },
      { key: "DATE", label: "Good for a date" },
    ],
  },
];

export default function OwnerCafePage() {
  return (
    <Suspense>
      <FactsEditor />
    </Suspense>
  );
}

function FactsEditor() {
  const { id } = useParams<{ id: string }>();
  const { accessToken } = useRequireSignIn();
  const facts = useQuery({
    queryKey: ["owner", "facts", id],
    queryFn: () => fetchCafeFacts(accessToken!, id),
    enabled: accessToken != null,
    retry: (n, e) => !(e instanceof ApiError && e.status < 500) && n < 1,
  });

  return (
    <div className="mx-auto w-full max-w-4xl px-4 pt-10 pb-24 sm:px-6 sm:pt-14">
      <Link
        href="/owner"
        className="-ml-1 inline-flex items-center gap-2 rounded-md px-1 py-1 text-sm text-muted-foreground transition-colors hover:text-foreground"
      >
        <ArrowLeft className="size-4" aria-hidden />
        Your cafés
      </Link>

      <div className="mt-6">
        {facts.isError ? (
          facts.error instanceof ApiError && facts.error.status === 403 ? (
            <PageState
              icon={Lock}
              title="You can't edit this café yet"
              action={
                <Link href={`/owner/claim?placeId=${encodeURIComponent(id)}`} className={primaryButton}>
                  Claim this café
                </Link>
              }
            >
              {facts.error.message}
            </PageState>
          ) : (
            <PageState
              icon={TriangleAlert}
              title="Couldn't load this café's facts"
              tone="problem"
              action={
                <button type="button" onClick={() => facts.refetch()} className={primaryButton}>
                  Try again
                </button>
              }
            >
              {facts.error.message}
            </PageState>
          )
        ) : !facts.data ? (
          <div aria-busy="true" className="space-y-4">
            <div className="h-12 w-2/3 animate-pulse rounded bg-muted" />
            <div className="h-64 animate-pulse rounded-lg bg-muted" />
          </div>
        ) : (
          <Form key={facts.dataUpdatedAt} initial={facts.data} token={accessToken!} />
        )}
      </div>
    </div>
  );
}

function Form({ initial, token }: { initial: CafeFacts; token: string }) {
  const queryClient = useQueryClient();
  const start = () => Object.fromEntries(GROUPS.flatMap((g) => g.items).map(({ key }) => [key, initial.facts[key] ?? null])) as Record<FactKey, Answer>;
  const [answers, setAnswers] = useState(start);
  const [savedAt, setSavedAt] = useState<number | null>(null);
  const dirty = Object.entries(answers).some(([k, v]) => (initial.facts[k as FactKey] ?? null) !== v);

  const save = useMutation({
    mutationFn: () => saveCafeFacts(token, initial.placeId, answers),
    onSuccess: (data) => {
      queryClient.setQueryData(["owner", "facts", initial.placeId], data);
      queryClient.invalidateQueries({ queryKey: ["cafe", initial.placeId] });
      setSavedAt(Date.now());
    },
  });

  return (
    <>
      <PageHeading
        eyebrow="Café facts"
        lead="Your answers appear on the café page as “Confirmed by the café” and weigh more than reviews in matches. “Not sure” leaves it to reviews and Google."
      >
        {initial.cafeName}
      </PageHeading>

      <form
        className="mt-10"
        onSubmit={(e) => {
          e.preventDefault();
          save.mutate();
        }}
      >
        {GROUPS.map((group) => (
          <section key={group.title} className="mb-10">
            <h2 className="font-display text-2xl">{group.title}</h2>
            <p className="mt-1 text-sm text-muted-foreground">{group.hint}</p>
            <div className="mt-4 divide-y rounded-lg border bg-card">
              {group.items.map(({ key, label }) => (
                <Question
                  key={key}
                  name={key}
                  label={label}
                  value={answers[key]}
                  onChange={(v) => {
                    setSavedAt(null);
                    setAnswers((a) => ({ ...a, [key]: v }));
                  }}
                />
              ))}
            </div>
          </section>
        ))}

        <div className="sticky bottom-4 flex flex-wrap items-center gap-4 rounded-lg border bg-card/95 p-4 shadow-float backdrop-blur">
          <button type="submit" disabled={!dirty || save.isPending} className={primaryButton}>
            {save.isPending && <LoaderCircle className="size-4 animate-spin" aria-hidden />}
            Save facts
          </button>
          <Link href={`/cafes/${encodeURIComponent(initial.placeId)}`} className={secondaryButton}>
            View café page
          </Link>
          <p role="status" className="text-sm text-muted-foreground">
            {save.isError ? (
              <span className="text-destructive">{save.error.message}</span>
            ) : savedAt && !dirty ? (
              <span className="inline-flex items-center gap-1.5 text-emerald-800">
                <Check className="size-4" aria-hidden />
                Saved. Guests now see these as confirmed by the café.
              </span>
            ) : dirty ? (
              "You have unsaved changes."
            ) : null}
          </p>
        </div>
      </form>
    </>
  );
}

const CHOICES: { value: Answer; label: string }[] = [
  { value: true, label: "Yes" },
  { value: false, label: "No" },
  { value: null, label: "Not sure" },
];

function Question({ name, label, value, onChange }: { name: string; label: string; value: Answer; onChange: (v: Answer) => void }) {
  return (
    <div className="flex flex-col gap-3 px-4 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-5">
      <span id={`fact-${name}`} className="text-sm font-medium">
        {label}
      </span>
      <div role="radiogroup" aria-labelledby={`fact-${name}`} className="flex w-fit shrink-0 rounded-full border bg-background p-1">
        {CHOICES.map((c) => {
          const checked = value === c.value;
          return (
            <label
              key={c.label}
              className={cn(
                "cursor-pointer rounded-full px-3.5 py-1.5 text-sm transition-colors has-[:focus-visible]:ring-3 has-[:focus-visible]:ring-ring/50",
                checked
                  ? c.value === true
                    ? "bg-emerald-700 text-white"
                    : c.value === false
                      ? "bg-primary text-primary-foreground"
                      : "bg-secondary text-foreground"
                  : "text-muted-foreground hover:text-foreground",
              )}
            >
              <input
                type="radio"
                name={name}
                className="sr-only"
                checked={checked}
                onChange={() => onChange(c.value)}
              />
              {c.label}
            </label>
          );
        })}
      </div>
    </div>
  );
}
