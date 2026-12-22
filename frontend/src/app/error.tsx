"use client";

import { RotateCcw } from "lucide-react";
import Link from "next/link";
import { useEffect } from "react";

import { primaryButton } from "@/components/cafe/page-state";

export default function Error({ error, retry }: { error: Error & { digest?: string }; retry: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <div className="mx-auto flex max-w-xl flex-col items-start px-4 py-24 sm:py-32">
      <p className="text-xs font-medium tracking-[0.14em] text-muted-foreground uppercase">Something went wrong</p>
      <h1 className="mt-3 font-display text-4xl leading-tight md:text-5xl">
        We spilled <em className="text-caramel-ink">something</em>.
      </h1>
      <p className="mt-4 leading-relaxed text-muted-foreground">
        This page hit an unexpected problem. Trying again usually fixes it.
      </p>
      <div className="mt-8 flex flex-wrap items-center gap-4">
        <button type="button" onClick={retry} className={primaryButton}>
          <RotateCcw className="size-4" aria-hidden />
          Try again
        </button>
        <Link href="/" className="text-sm underline decoration-caramel/60 underline-offset-4 hover:decoration-caramel">
          Back to home
        </Link>
      </div>
    </div>
  );
}
