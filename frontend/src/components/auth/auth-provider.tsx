"use client";

import type { Session, User } from "@supabase/supabase-js";
import { useQueryClient } from "@tanstack/react-query";
import { createContext, useContext, useEffect, useMemo, useState } from "react";

import { supabase } from "@/lib/supabase";

interface AuthState {
  /** False when Supabase isn't configured; hide all sign-in UI. */
  enabled: boolean;
  loading: boolean;
  user: User | null;
  accessToken: string | null;
  /** Set right after the user arrives from a password-reset email. */
  recovering: boolean;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const queryClient = useQueryClient();
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading] = useState(supabase != null);
  const [recovering, setRecovering] = useState(false);

  useEffect(() => {
    if (!supabase) return;
    supabase.auth.getSession().then(({ data }) => {
      setSession(data.session);
      setLoading(false);
    });
    const { data } = supabase.auth.onAuthStateChange((event, next) => {
      setSession(next);
      setLoading(false);
      if (event === "PASSWORD_RECOVERY") setRecovering(true);
      if (event === "SIGNED_OUT" || event === "SIGNED_IN") {
        // Per-user data (favorites) must never leak across accounts.
        queryClient.removeQueries({ queryKey: ["favorites"] });
      }
    });
    return () => data.subscription.unsubscribe();
  }, [queryClient]);

  const value = useMemo<AuthState>(
    () => ({
      enabled: supabase != null,
      loading,
      user: session?.user ?? null,
      accessToken: session?.access_token ?? null,
      recovering,
      signOut: async () => {
        await supabase?.auth.signOut();
      },
    }),
    [loading, session, recovering],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside <AuthProvider>");
  return ctx;
}
