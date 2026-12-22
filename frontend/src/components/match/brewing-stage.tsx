"use client";

import { AnimatePresence, motion } from "framer-motion";

const EASE = [0.22, 1, 0.36, 1] as const;

export type BrewPhase = "reading" | "searching";

interface Props {
  phase: BrewPhase;
  /** What the person typed; echoed while the AI reads it. */
  quote: string | null;
  /** Understood preferences, revealed one by one once known. */
  lines: { label: string; value: string }[];
}

/**
 * Full-screen interstitial between describing and results. It plays back what was
 * understood so the wait feels like progress, not a spinner.
 */
export function BrewingStage({ phase, quote, lines }: Props) {
  const status =
    phase === "reading" ? "Reading what you said…" : lines.length ? "Checking real cafés near you…" : "Finding cafés…";

  return (
    <div className="relative isolate flex min-h-[calc(100dvh-5.5rem)] items-center overflow-hidden bg-night text-night-foreground">
      <div
        aria-hidden
        className="animate-lamp absolute top-[-20%] left-1/2 -z-10 size-[48rem] -translate-x-1/2 rounded-full bg-[radial-gradient(closest-side,rgba(201,138,58,0.22),transparent)]"
      />

      <div className="mx-auto w-full max-w-3xl px-4 py-16 sm:px-6">
        <p id="stage-heading" tabIndex={-1} className="text-xs font-medium tracking-[0.14em] text-night-muted uppercase outline-none">
          Brewing your matches
        </p>

        <div className="mt-10 min-h-[18rem]">
          <AnimatePresence mode="wait">
            {phase === "reading" && quote ? (
              <motion.blockquote
                key="quote"
                initial={{ opacity: 0, y: 12, filter: "blur(6px)" }}
                animate={{ opacity: 1, y: 0, filter: "blur(0px)" }}
                exit={{ opacity: 0, y: -8, filter: "blur(4px)", transition: { duration: 0.3 } }}
                transition={{ duration: 0.7, ease: EASE }}
                className="font-display text-3xl leading-snug text-night-foreground/90 italic sm:text-4xl"
              >
                &ldquo;{quote}&rdquo;
              </motion.blockquote>
            ) : (
              <motion.ol key="lines" className="space-y-6" initial="hidden" animate="visible">
                {lines.map((line, i) => (
                  <motion.li
                    key={line.label}
                    variants={{
                      hidden: { opacity: 0, y: 14, filter: "blur(6px)" },
                      visible: {
                        opacity: 1,
                        y: 0,
                        filter: "blur(0px)",
                        transition: { duration: 0.6, delay: i * 0.22, ease: EASE },
                      },
                    }}
                    className="grid grid-cols-[7.5rem_1fr] items-baseline gap-4 border-b border-night-foreground/10 pb-5 sm:grid-cols-[10rem_1fr]"
                  >
                    <span className="text-xs tracking-[0.14em] text-night-muted uppercase">{line.label}</span>
                    <span className="font-display text-2xl leading-tight sm:text-4xl">{line.value}</span>
                  </motion.li>
                ))}
              </motion.ol>
            )}
          </AnimatePresence>
        </div>

        <div className="mt-12 flex items-center gap-4" role="status" aria-live="polite">
          <Steam />
          <span className="text-sm text-night-muted">{status}</span>
        </div>
      </div>
    </div>
  );
}

/** Three wisps of steam; static under reduced motion. */
function Steam() {
  return (
    <svg className="h-8 w-8 text-caramel" viewBox="0 0 32 32" fill="none" aria-hidden>
      {[9, 16, 23].map((x, i) => (
        <path
          key={x}
          d={`M${x} 28 C ${x - 4} 22, ${x + 4} 16, ${x} 10 S ${x - 3} 4, ${x} 2`}
          stroke="currentColor"
          strokeWidth={1.6}
          strokeLinecap="round"
          className="animate-steam"
          style={{ animationDelay: `${i * 0.5}s`, animationDuration: "2.4s" }}
        />
      ))}
    </svg>
  );
}
