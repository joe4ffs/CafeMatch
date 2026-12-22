import type { LucideIcon } from "lucide-react";

import { cn } from "@/lib/utils";

/** Empty / error / permission states: say what happened, then offer the way forward. */
export function PageState({
  icon: Icon,
  title,
  children,
  action,
  tone = "neutral",
}: {
  icon: LucideIcon;
  title: string;
  children?: React.ReactNode;
  action?: React.ReactNode;
  tone?: "neutral" | "problem";
}) {
  return (
    <div
      role={tone === "problem" ? "alert" : undefined}
      className="flex flex-col items-start gap-3 border-y border-dashed py-12 sm:items-center sm:text-center"
    >
      <Icon className={cn("size-7", tone === "problem" ? "text-destructive" : "text-caramel-ink")} aria-hidden />
      <p className="font-display text-2xl">{title}</p>
      {children && <div className="max-w-md text-sm leading-relaxed text-muted-foreground">{children}</div>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  );
}

/** Primary / secondary button styles as plain classes, for links and buttons alike. */
export const primaryButton =
  "inline-flex h-11 cursor-pointer items-center justify-center gap-2 rounded-md bg-primary px-5 font-medium text-primary-foreground transition-colors hover:bg-primary/90 active:translate-y-px focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50";

export const secondaryButton =
  "inline-flex h-11 cursor-pointer items-center justify-center gap-2 rounded-md border bg-card px-5 transition-colors hover:border-foreground/30 active:translate-y-px focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none";
