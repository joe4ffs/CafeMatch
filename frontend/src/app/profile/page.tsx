"use client";

import { Heart, LogOut } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect } from "react";

import { useAuth } from "@/components/auth/auth-provider";
import { Button, buttonVariants } from "@/components/ui/button";

export default function ProfilePage() {
  const { enabled, loading, user, signOut } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (enabled && !loading && !user) router.replace("/login?next=/profile");
  }, [enabled, loading, user, router]);

  if (!user) return null;

  const provider = user.app_metadata?.provider === "google" ? "Google" : "Email and password";

  return (
    <div className="mx-auto max-w-xl px-4 py-10">
      <h1 className="font-display text-4xl tracking-[-0.015em]">Account</h1>
      <dl className="mt-6 divide-y rounded-xl border bg-card text-sm">
        <div className="flex justify-between gap-4 p-4">
          <dt className="text-muted-foreground">Email</dt>
          <dd className="truncate font-medium">{user.email}</dd>
        </div>
        <div className="flex justify-between gap-4 p-4">
          <dt className="text-muted-foreground">Sign-in method</dt>
          <dd>{provider}</dd>
        </div>
        <div className="flex justify-between gap-4 p-4">
          <dt className="text-muted-foreground">Member since</dt>
          <dd>{new Date(user.created_at).toLocaleDateString()}</dd>
        </div>
      </dl>
      <div className="mt-6 flex flex-wrap gap-2">
        <Link href="/favorites" className={buttonVariants({ variant: "outline" })}>
          <Heart data-icon="inline-start" aria-hidden />
          Saved cafés
        </Link>
        {provider !== "Google" && (
          <Link href="/forgot-password" className={buttonVariants({ variant: "outline" })}>
            Change password
          </Link>
        )}
        <Button
          variant="ghost"
          onClick={async () => {
            await signOut();
            router.push("/");
          }}
        >
          <LogOut data-icon="inline-start" aria-hidden />
          Sign out
        </Button>
      </div>
    </div>
  );
}
