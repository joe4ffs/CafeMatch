"use client";

import { Heart } from "lucide-react";
import { usePathname, useRouter } from "next/navigation";

import { useAuth } from "@/components/auth/auth-provider";
import { Button } from "@/components/ui/button";
import { useFavoriteIds, useToggleFavorite } from "@/hooks/use-favorites";
import { cn } from "@/lib/utils";

/** Heart toggle. Signed-out users are sent to sign in; hidden entirely if accounts aren't set up. */
export function FavoriteButton({ placeId, className, withLabel = false }: { placeId: string; className?: string; withLabel?: boolean }) {
  const { enabled, user } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  const ids = useFavoriteIds();
  const toggle = useToggleFavorite();

  if (!enabled) return null;

  const saved = ids.data?.includes(placeId) ?? false;
  const label = saved ? "Saved" : "Save";

  return (
    <Button
      type="button"
      variant="outline"
      size={withLabel ? "sm" : "icon-sm"}
      aria-pressed={saved}
      aria-label={saved ? "Remove from saved cafés" : "Save café"}
      className={cn(saved && "text-rose-600", className)}
      disabled={toggle.isPending}
      onClick={() => {
        if (!user) {
          router.push(`/login?next=${encodeURIComponent(pathname)}`);
          return;
        }
        toggle.mutate({ placeId, saved: !saved });
      }}
    >
      <Heart className={cn(saved && "fill-current")} data-icon={withLabel ? "inline-start" : undefined} aria-hidden />
      {withLabel && label}
    </Button>
  );
}
