import { ArrowRight, Coffee } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";

import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export const metadata: Metadata = { title: "Page not found" };

export default function NotFound() {
  return (
    <div className="mx-auto flex max-w-xl flex-col items-start px-4 py-24 sm:py-32">
      <Coffee className="size-8 text-caramel-ink" aria-hidden />
      <p className="mt-6 text-xs font-medium tracking-[0.14em] text-muted-foreground uppercase">404 · page not found</p>
      <h1 className="mt-3 font-display text-4xl leading-tight md:text-5xl">
        This table&apos;s <em>empty</em>.
      </h1>
      <p className="mt-4 leading-relaxed text-muted-foreground">
        The page you&apos;re looking for doesn&apos;t exist or has moved. Let&apos;s find you a café instead.
      </p>
      <div className="mt-8 flex flex-wrap items-center gap-4">
        <Link href="/match" className={cn(buttonVariants({ size: "lg" }), "h-11 px-5")}>
          Find my café
          <ArrowRight data-icon="inline-end" aria-hidden />
        </Link>
        <Link href="/" className="text-sm underline decoration-caramel/60 underline-offset-4 hover:decoration-caramel">
          Back to home
        </Link>
      </div>
    </div>
  );
}
