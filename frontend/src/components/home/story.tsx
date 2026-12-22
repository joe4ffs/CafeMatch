"use client";

import { motion } from "framer-motion";
import { Check } from "lucide-react";

const EASE = [0.22, 1, 0.36, 1] as const;

const reveal = {
  initial: { opacity: 0, y: 24 },
  whileInView: { opacity: 1, y: 0 },
  viewport: { once: true, margin: "-15% 0px" },
  transition: { duration: 0.7, ease: EASE },
};

export function Story() {
  return (
    <section aria-labelledby="story-heading" className="border-b">
      <div className="mx-auto grid max-w-6xl gap-12 px-4 py-20 sm:px-6 md:py-24 lg:grid-cols-12 lg:gap-8 lg:px-8 lg:py-32">
        <div className="lg:col-span-4">
          <div className="lg:sticky lg:top-28">
            <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">How it works</p>
            <h2 id="story-heading" className="mt-4 font-display text-4xl leading-[1.08] text-balance md:text-5xl">
              From a feeling to a <em>table</em>.
            </h2>
            <p className="mt-5 max-w-sm leading-relaxed text-muted-foreground">
              No forms full of dropdowns. Say it the way you&apos;d say it to a friend, and we do the careful part.
            </p>
          </div>
        </div>

        <ol className="lg:col-span-7 lg:col-start-6">
          <Chapter
            number="01"
            title="You say how you feel"
            body="Tired, social, need to focus, on a budget. Type it or tap it. We turn it into clear preferences you can adjust."
          >
            <div className="flex flex-wrap gap-2">
              {["Tired", "Quiet", "Study", "৳500", "2 km", "Wi-Fi"].map((c, i) => (
                <span
                  key={c}
                  className={
                    i < 3
                      ? "rounded-full bg-primary px-3 py-1.5 text-sm text-primary-foreground"
                      : "rounded-full border px-3 py-1.5 text-sm"
                  }
                >
                  {c}
                </span>
              ))}
            </div>
          </Chapter>

          <Chapter
            number="02"
            title="We check real cafés around you"
            body="Live places near your location. Anything too far, closed right now, or over your budget is set aside by plain rules. That part is never guesswork."
          >
            <ul className="space-y-2 font-mono text-sm">
              {[
                ["Café on the corner", "1.1 km", true],
                ["Rooftop place", "closed now", false],
                ["Garden café", "over ৳500", false],
                ["Reading room café", "450 m", true],
              ].map(([name, note, kept]) => (
                <li
                  key={name as string}
                  className="flex items-baseline justify-between gap-4 border-b border-dashed pb-2 last:border-0"
                >
                  <span className={kept ? "" : "text-muted-foreground line-through decoration-muted-foreground/60"}>
                    {name}
                  </span>
                  <span className={kept ? "text-emerald-700" : "text-muted-foreground"}>
                    {kept ? "kept" : note}
                    {kept && <span className="sr-only">, {note}</span>}
                  </span>
                </li>
              ))}
            </ul>
          </Chapter>

          <Chapter
            number="03"
            title="You see why it fits"
            body="Every match comes with its reasons, taken from real data like distance, prices and what recent reviews actually say. If we don't know something, we tell you."
            last
          >
            <ul className="space-y-1.5 text-sm">
              <li className="flex gap-2">
                <Check className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />
                Typical spend ৳200–450 fits your ৳500 budget
              </li>
              <li className="flex gap-2">
                <Check className="mt-0.5 size-4 shrink-0 text-emerald-700" aria-hidden />2 of 3 recent reviews
                mention it&apos;s quiet
              </li>
              <li className="flex gap-2 text-muted-foreground">
                <span className="mt-0.5 inline-flex size-4 shrink-0 items-center justify-center" aria-hidden>
                  ?
                </span>
                Wi-Fi not confirmed
              </li>
            </ul>
          </Chapter>
        </ol>
      </div>
    </section>
  );
}

function Chapter({
  number,
  title,
  body,
  last = false,
  children,
}: {
  number: string;
  title: string;
  body: string;
  last?: boolean;
  children: React.ReactNode;
}) {
  return (
    <motion.li {...reveal} className={last ? "" : "mb-16 md:mb-24"}>
      <div className="grid gap-6 sm:grid-cols-[5rem_1fr]">
        <span className="font-display text-5xl leading-none text-caramel italic" aria-hidden>
          {number}
        </span>
        <div>
          <h3 className="font-display text-2xl leading-snug md:text-3xl">{title}</h3>
          <p className="mt-3 max-w-lg leading-relaxed text-muted-foreground">{body}</p>
          <div className="mt-6 rounded-lg border bg-card p-5">{children}</div>
        </div>
      </div>
    </motion.li>
  );
}
