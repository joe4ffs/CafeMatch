"use client";

import { motion } from "framer-motion";
import { ArrowUpRight } from "lucide-react";
import Link from "next/link";

const EASE = [0.22, 1, 0.36, 1] as const;

/** Each mood deep-links into /match with sensible presets the user can still change. */
const MOODS = [
  { label: "Tired", query: "mood=TIRED&vibe=QUIET&vibe=COZY", hint: "quiet, cozy" },
  { label: "Need to focus", query: "mood=FOCUSED&purpose=STUDY&vibe=QUIET", hint: "study-friendly" },
  { label: "Social", query: "mood=SOCIAL&purpose=SOCIALIZE&vibe=LIVELY", hint: "lively, groups" },
  { label: "Date night", query: "purpose=DATE&vibe=ROMANTIC&vibe=COZY", hint: "romantic" },
  { label: "Just coffee", query: "purpose=QUICK_COFFEE&distance=1", hint: "close by" },
];

export function MoodCta() {
  return (
    <section aria-labelledby="mood-heading" className="relative isolate overflow-hidden bg-night text-night-foreground">
      <div
        aria-hidden
        className="absolute -bottom-56 left-1/2 -z-10 size-[40rem] -translate-x-1/2 rounded-full bg-[radial-gradient(closest-side,rgba(201,138,58,0.2),transparent)]"
      />
      <div className="mx-auto max-w-6xl px-4 py-20 sm:px-6 md:py-24 lg:px-8 lg:py-32">
        <p className="text-xs font-medium tracking-[0.14em] text-night-muted uppercase">Start here</p>
        <h2 id="mood-heading" className="mt-4 max-w-2xl font-display text-4xl leading-[1.08] text-balance md:text-5xl">
          How are you feeling <em className="text-caramel">right now</em>?
        </h2>

        <ul className="mt-12 border-t border-night-foreground/10">
          {MOODS.map((m, i) => (
            <motion.li
              key={m.label}
              initial={{ opacity: 0, y: 12 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true, margin: "-10% 0px" }}
              transition={{ duration: 0.6, delay: i * 0.06, ease: EASE }}
              className="border-b border-night-foreground/10"
            >
              <Link
                href={`/match?${m.query}`}
                className="group flex items-center justify-between gap-6 py-5 outline-none focus-visible:ring-3 focus-visible:ring-caramel/50 md:py-6"
              >
                <span className="font-display text-3xl transition-colors duration-200 group-hover:text-caramel md:text-5xl">
                  {m.label}
                </span>
                <span className="flex items-center gap-3 text-sm text-night-muted">
                  <span className="hidden sm:inline">{m.hint}</span>
                  <ArrowUpRight
                    className="size-5 transition-transform duration-200 group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:text-caramel"
                    aria-hidden
                  />
                </span>
              </Link>
            </motion.li>
          ))}
        </ul>

        <p className="mt-10 text-sm text-night-muted">
          Or{" "}
          <Link
            href="/match"
            className="text-night-foreground underline decoration-caramel/50 underline-offset-4 hover:decoration-caramel"
          >
            describe it in your own words
          </Link>
          .
        </p>
      </div>
    </section>
  );
}
