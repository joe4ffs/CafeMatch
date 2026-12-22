"use client";

import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useEffect } from "react";

import { useAuth } from "@/components/auth/auth-provider";

/** Sends signed-out visitors to sign in, then back to this exact page. Needs a Suspense boundary. */
export function useRequireSignIn() {
  const auth = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  const search = useSearchParams().toString();

  useEffect(() => {
    if (auth.enabled && !auth.loading && !auth.user) {
      const here = search ? `${pathname}?${search}` : pathname;
      router.replace(`/login?next=${encodeURIComponent(here)}`);
    }
  }, [auth.enabled, auth.loading, auth.user, pathname, search, router]);

  return auth;
}
