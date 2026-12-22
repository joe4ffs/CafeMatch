"use client";

import { Coffee } from "lucide-react";

import { useAuth } from "./auth-provider";

/** Centered card used by all auth pages; explains when accounts aren't configured. */
export function AuthShell({ title, subtitle, children }: { title: string; subtitle?: string; children: React.ReactNode }) {
  const { enabled } = useAuth();
  return (
    <div className="mx-auto flex w-full max-w-sm flex-col px-4 py-12 sm:py-20">
      <Coffee className="mb-5 size-7 text-caramel-ink" aria-hidden />
      <h1 className="font-display text-4xl leading-tight tracking-[-0.015em]">{title}</h1>
      {subtitle && <p className="mt-1 text-sm text-muted-foreground">{subtitle}</p>}
      <div className="mt-6">
        {enabled ? (
          children
        ) : (
          <p className="rounded-lg border bg-muted/50 p-4 text-sm">
            Accounts aren&apos;t switched on yet. You can still find cafés without signing in. (Developer: set the
            Supabase values in <code>frontend/.env.local</code>.)
          </p>
        )}
      </div>
    </div>
  );
}

export function FormError({ message }: { message?: string | null }) {
  if (!message) return null;
  return (
    <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
      {message}
    </p>
  );
}

export function FieldError({ message }: { message?: string }) {
  return message ? <p className="text-xs text-destructive">{message}</p> : null;
}

/** Only allow same-site relative redirects after sign-in. */
export function safeNext(next: string | null): string {
  return next && next.startsWith("/") && !next.startsWith("//") ? next : "/match";
}
