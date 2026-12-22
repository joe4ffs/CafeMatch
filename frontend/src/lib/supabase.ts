import type { SupabaseClient } from "@supabase/supabase-js";

// Public values (safe in the browser). Set them in frontend/.env.local.
const url = process.env.NEXT_PUBLIC_SUPABASE_URL;
const key = process.env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY ?? process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;

/** False when accounts aren't configured; the app then runs without sign-in. */
export const authConfigured = Boolean(url && key);

let client: Promise<SupabaseClient> | null = null;

/**
 * The Supabase client, loaded on first use: the library is large and most visitors never sign in,
 * so it stays out of the bundle every page needs before it can respond.
 */
export function getSupabase(): Promise<SupabaseClient> {
  if (!authConfigured) return Promise.reject(new Error("Sign-in isn't configured on this site."));
  client ??= import("@supabase/supabase-js").then(({ createClient }) =>
    createClient(url!, key!, {
      auth: { persistSession: true, autoRefreshToken: true, detectSessionInUrl: true, flowType: "pkce" },
    }),
  );
  return client;
}
