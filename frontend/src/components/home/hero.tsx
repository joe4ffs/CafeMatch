import { ArrowRight, MapPin } from "lucide-react";
import Link from "next/link";
import { Fragment } from "react";

import { cn } from "@/lib/utils";

import { MatchTicket } from "./match-ticket";

/*
 * The entrance is pure CSS (.rise-in in globals.css), so the headline is in the server HTML and
 * visible from first paint instead of waiting for JavaScript; reduced motion skips it entirely.
 */
export function Hero() {
  return (
    <section className="relative isolate overflow-hidden bg-night text-night-foreground">
      <Atmosphere />

      <div className="relative mx-auto grid max-w-6xl items-center gap-14 px-4 pt-16 pb-20 sm:px-6 sm:pt-20 lg:grid-cols-12 lg:gap-8 lg:px-8 lg:pt-28 lg:pb-32">
        <div className="lg:col-span-7">
          <p className="fade-in flex items-center gap-2 text-xs font-medium tracking-[0.14em] text-night-muted uppercase">
            <MapPin className="size-3.5 text-caramel" aria-hidden />
            Real cafés, near you
          </p>

          <h1 className="mt-6 font-display text-[2.75rem] leading-[1.02] font-normal tracking-[-0.02em] text-balance sm:text-6xl lg:text-[4.75rem]">
            <Words text="Not the best café." delay={0.1} />
            <Words text="Your café," delay={0.45} className="italic text-caramel" />
            <Words text="right now." delay={0.65} />
          </h1>

          <p className="rise-in mt-7 max-w-xl text-lg leading-relaxed text-night-muted" style={{ animationDelay: "0.9s" }}>
            Tell us how you feel, what you&apos;re doing and what you want to spend. We find real cafés nearby and
            show you exactly why each one fits.
          </p>

          <div
            className="rise-in mt-10 flex flex-col gap-4 sm:flex-row sm:items-center"
            style={{ animationDelay: "1.05s" }}
          >
            <Link
              href="/match"
              className={cn(
                "group inline-flex h-12 items-center justify-center gap-2 rounded-md bg-caramel px-6 text-base font-medium text-night",
                "transition-colors duration-150 hover:bg-[#d69a4c] active:translate-y-px",
                "outline-none focus-visible:ring-3 focus-visible:ring-caramel/50 focus-visible:ring-offset-2 focus-visible:ring-offset-night",
              )}
            >
              Find my café
              <ArrowRight
                className="size-4 transition-transform duration-200 group-hover:translate-x-0.5"
                aria-hidden
              />
            </Link>
            <Link
              href="/discover"
              className="inline-flex h-12 items-center justify-center rounded-md px-2 text-base text-night-foreground underline decoration-caramel/50 decoration-1 underline-offset-[6px] transition-[text-decoration-color,text-decoration-thickness] hover:decoration-caramel hover:decoration-2 focus-visible:ring-3 focus-visible:ring-caramel/50 focus-visible:outline-none"
            >
              Just show me what&apos;s nearby
            </Link>
          </div>
        </div>

        <div className="lg:col-span-5">
          <MatchTicket />
        </div>
      </div>
    </section>
  );
}

/** Lamp glow, location rings and a wisp of steam. Decorative, CSS-animated, off under reduced motion. */
function Atmosphere() {
  return (
    <div aria-hidden className="pointer-events-none absolute inset-0 -z-10">
      {/* Warm pendant-lamp glow */}
      <div className="animate-lamp absolute -top-40 right-[-10%] size-[42rem] rounded-full bg-[radial-gradient(closest-side,rgba(201,138,58,0.28),rgba(201,138,58,0.08)_55%,transparent)]" />
      {/* "You are here" rings behind the ticket: location-aware, not decorative blobs */}
      <svg
        className="absolute top-1/2 right-[-12rem] hidden size-[46rem] -translate-y-1/2 text-night-foreground lg:block"
        viewBox="0 0 400 400"
        fill="none"
      >
        {[60, 110, 160, 200].map((r) => (
          <circle key={r} cx="200" cy="200" r={r} stroke="currentColor" strokeOpacity={0.07} strokeDasharray="2 6" />
        ))}
        <circle cx="200" cy="200" r="9" fill="#c98a3a" fillOpacity={0.18} />
        <circle cx="200" cy="200" r="3" fill="#c98a3a" />
        <text x="210" y="196" fill="currentColor" fillOpacity={0.45} fontSize="9" letterSpacing="1.5">
          YOU
        </text>
      </svg>
      {/* Steam: three soft strokes rising slowly */}
      <svg
        className="absolute bottom-10 left-[6%] hidden h-28 w-20 text-night-foreground sm:block"
        viewBox="0 0 80 112"
        fill="none"
      >
        {[18, 40, 62].map((x, i) => (
          <path
            key={x}
            d={`M${x} 104 C ${x - 10} 84, ${x + 10} 64, ${x} 44 S ${x - 8} 16, ${x} 4`}
            stroke="currentColor"
            strokeOpacity={0.18}
            strokeWidth={1.5}
            strokeLinecap="round"
            className="animate-steam"
            style={{ animationDelay: `${i * 1.6}s` }}
          />
        ))}
      </svg>
      {/* Film grain for a slightly cinematic texture */}
      <div className="absolute inset-0 opacity-[0.06] mix-blend-overlay [background-image:url('data:image/svg+xml;utf8,<svg xmlns=%22http://www.w3.org/2000/svg%22 width=%22140%22 height=%22140%22><filter id=%22n%22><feTurbulence type=%22fractalNoise%22 baseFrequency=%220.9%22 numOctaves=%222%22 stitchTiles=%22stitch%22/></filter><rect width=%22100%25%22 height=%22100%25%22 filter=%22url(%23n)%22/></svg>')]" />
    </div>
  );
}

/** One headline line; each word rises and de-blurs in turn, like steam settling. */
function Words({ text, delay, className }: { text: string; delay: number; className?: string }) {
  return (
    <span className={cn("block", className)}>
      {text.split(" ").map((word, i) => (
        <Fragment key={i}>
          {i > 0 && " "}
          <span className="rise-in inline-block" style={{ animationDelay: `${delay + i * 0.06}s` }}>
            {word}
          </span>
        </Fragment>
      ))}
    </span>
  );
}
