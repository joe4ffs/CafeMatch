"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";

import { useAuth } from "@/components/auth/auth-provider";
import { AuthShell, FieldError, FormError } from "@/components/auth/auth-shell";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getSupabase } from "@/lib/supabase";

const schema = z
  .object({
    password: z.string().min(8, "Use at least 8 characters"),
    confirm: z.string(),
  })
  .refine((v) => v.password === v.confirm, { message: "Passwords don't match", path: ["confirm"] });

/** Landing page of the reset email. Supabase signs the user in from the link, then we set a new password. */
export default function ResetPasswordPage() {
  const router = useRouter();
  const { loading, user } = useAuth();
  const [error, setError] = useState<string | null>(null);
  const form = useForm({ resolver: zodResolver(schema), defaultValues: { password: "", confirm: "" } });

  const onSubmit = form.handleSubmit(async ({ password }) => {
    setError(null);
    const { error } = await (await getSupabase()).auth.updateUser({ password });
    if (error) setError(error.message);
    else router.replace("/match");
  });

  return (
    <AuthShell title="Choose a new password">
      {loading ? (
        <p className="text-sm text-muted-foreground">Checking your reset link…</p>
      ) : !user ? (
        <p className="text-sm">
          This reset link is invalid or has expired.{" "}
          <Link href="/forgot-password" className="font-medium hover:underline">
            Request a new one
          </Link>
          .
        </p>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4" noValidate>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="password">New password</Label>
            <Input id="password" type="password" autoComplete="new-password" {...form.register("password")} />
            <FieldError message={form.formState.errors.password?.message} />
          </div>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="confirm">Confirm new password</Label>
            <Input id="confirm" type="password" autoComplete="new-password" {...form.register("confirm")} />
            <FieldError message={form.formState.errors.confirm?.message} />
          </div>
          <FormError message={error} />
          <Button type="submit" size="lg" className="h-10" disabled={form.formState.isSubmitting}>
            Save new password
          </Button>
        </form>
      )}
    </AuthShell>
  );
}
