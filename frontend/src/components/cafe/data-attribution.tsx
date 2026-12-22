"use client";

import { useAppConfig } from "@/hooks/use-app-config";
import { cn } from "@/lib/utils";

/** Google requires attribution for Places data shown outside a Google Map; demo data is labelled as such. */
export function DataAttribution({ className }: { className?: string }) {
  const config = useAppConfig();
  if (!config.data) return null;
  return (
    <p className={cn("text-xs text-muted-foreground", className)}>
      {config.data.placesProvider === "demo" ? "Sample data (demo mode), not real cafés" : "Café data © Google Maps"}
    </p>
  );
}
