import { Coffee } from "lucide-react";
import Link from "next/link";

import { SavedLink } from "./saved-link";

export function SiteFooter() {
  return (
    <footer className="border-t bg-background">
      <div className="mx-auto flex max-w-6xl flex-col gap-6 px-4 py-10 text-sm sm:flex-row sm:items-center sm:justify-between sm:px-6 lg:px-8">
        <div className="flex items-center gap-2">
          <Coffee className="size-4 text-caramel-ink" aria-hidden />
          <span className="font-display text-lg">CafeMatch</span>
          <span className="text-muted-foreground">· the café that fits right now</span>
        </div>
        <nav aria-label="Footer" className="flex gap-6 text-muted-foreground">
          <Link href="/match" className="hover:text-foreground">
            Find my café
          </Link>
          <Link href="/discover" className="hover:text-foreground">
            Nearby
          </Link>
          <SavedLink />
        </nav>
      </div>
    </footer>
  );
}
