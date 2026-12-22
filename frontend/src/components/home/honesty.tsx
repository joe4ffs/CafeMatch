const LINES: { item: string; value: string }[] = [
  { item: "Distance", value: "measured from you" },
  { item: "Open or closed", value: "checked live" },
  { item: "Price range", value: "only when listed" },
  { item: "Atmosphere & Wi-Fi", value: "from real reviews" },
  { item: "Menu prices", value: "never guessed" },
  { item: "Unknowns", value: "shown as unknown" },
];

/** Trust section styled as a café receipt: the page's signature motif. */
export function Honesty() {
  return (
    <section aria-labelledby="honesty-heading" className="overflow-x-clip border-b bg-secondary/40">
      <div className="mx-auto grid max-w-6xl items-center gap-12 px-4 py-20 sm:px-6 md:py-24 lg:grid-cols-12 lg:gap-8 lg:px-8 lg:py-28">
        <div className="lg:col-span-6">
          <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">Honest by design</p>
          <h2 id="honesty-heading" className="mt-4 font-display text-4xl leading-[1.08] text-balance md:text-5xl">
            AI understands you. Real data decides.
          </h2>
          <p className="mt-5 max-w-lg leading-relaxed text-muted-foreground">
            The AI only turns your words into preferences. It never invents a café, a price or an opening time.
            Matches come from real places and are ranked by clear, explainable rules.
          </p>
        </div>

        <div className="lg:col-span-5 lg:col-start-8">
          <figure className="mx-auto max-w-sm -rotate-1 border bg-card px-6 pt-6 pb-4 font-mono text-sm shadow-[0_1px_0_rgba(0,0,0,0.04)]">
            <figcaption className="text-center">
              <span className="block font-display text-xl not-italic">CafeMatch</span>
              <span className="text-xs tracking-[0.14em] text-muted-foreground uppercase">What goes into a match</span>
            </figcaption>
            <div className="my-4 border-t border-dashed" />
            <dl className="space-y-2.5">
              {LINES.map((l) => (
                <div key={l.item} className="flex items-baseline gap-2">
                  <dt className="shrink-0">{l.item}</dt>
                  <span aria-hidden className="min-w-3 flex-1 translate-y-[-3px] border-b border-dotted border-muted-foreground/40" />
                  <dd className="text-right text-muted-foreground">{l.value}</dd>
                </div>
              ))}
            </dl>
            <div className="my-4 border-t border-dashed" />
            <p className="flex items-baseline justify-between">
              <span className="font-medium">Made-up details</span>
              <span className="font-medium tabular-nums">0</span>
            </p>
            {/* Torn receipt edge */}
            <div
              aria-hidden
              className="mt-5 -mx-6 -mb-4 h-3 bg-[linear-gradient(135deg,transparent_50%,var(--secondary)_50%),linear-gradient(225deg,transparent_50%,var(--secondary)_50%)] bg-[length:12px_12px] bg-repeat-x opacity-80"
            />
          </figure>
        </div>
      </div>
    </section>
  );
}
