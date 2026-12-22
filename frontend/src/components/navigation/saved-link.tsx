"use client";

import Link from "next/link";

import { useAuth } from "@/components/auth/auth-provider";

/** Saving needs accounts; without them the link would only lead to a dead end. */
export function SavedLink() {
  const { enabled } = useAuth();
  if (!enabled) return null;
  return (
    <Link href="/favorites" className="hover:text-foreground">
      Saved
    </Link>
  );
}
