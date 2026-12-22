/* eslint-disable @next/next/no-img-element -- logos come from the café's own website */
import {
  BookOpen,
  CakeSlice,
  Cat,
  Coffee,
  Croissant,
  IceCreamCone,
  Leaf,
  type LucideIcon,
  UtensilsCrossed,
} from "lucide-react";

import { cn } from "@/lib/utils";

/**
 * What kind of place this is, from Google's category first and the name second
 * ("Rahim Tea Stall" is listed as a coffee shop, but it's a tea place).
 */
export function cafeGlyph(kind: string | null | undefined, name: string | null): { icon: LucideIcon; label: string } {
  const n = (name ?? "").toLowerCase();
  if (kind === "cat_cafe" || /\bcat\b/.test(n)) return { icon: Cat, label: "Cat café" };
  if (kind === "book_store" || /\b(boi|book|books|library)\b/.test(n)) return { icon: BookOpen, label: "Book café" };
  if (kind === "tea_house" || /\b(tea|cha|chai|tong)\b/.test(n)) return { icon: Leaf, label: "Tea" };
  if (kind === "ice_cream_shop" || /\b(ice ?cream|gelato)\b/.test(n)) return { icon: IceCreamCone, label: "Ice cream" };
  if (kind === "cake_shop" || kind === "dessert_shop" || kind === "confectionery" || /\b(cake|dessert|sweet)/.test(n))
    return { icon: CakeSlice, label: "Desserts" };
  if (kind === "bakery" || /\b(bake|bakery|bakes|pastry|patisserie|pâtisserie|bread)/.test(n))
    return { icon: Croissant, label: "Bakery" };
  if (kind && (kind.includes("restaurant") || kind === "bistro" || kind === "food_court"))
    return { icon: UtensilsCrossed, label: "Food" };
  return { icon: Coffee, label: "Coffee" };
}

/**
 * Stands in for a photo when the café has none: its real logo when we found one on its website,
 * otherwise an illustrated emblem for the kind of place it is. Never a made-up logo or a photo of
 * somewhere else; the corner label says what you're looking at.
 */
export function CafeEmblem({
  name,
  kind,
  logoUrl,
  variant = "centered",
  onLogoError,
}: {
  name: string | null;
  kind?: string | null;
  logoUrl?: string | null;
  variant?: "centered" | "watermark";
  onLogoError?: () => void;
}) {
  const { icon: Icon, label } = cafeGlyph(kind, name);

  if (variant === "watermark") {
    // Full-bleed hero with text over it: one large, faint glyph, nothing to read.
    return (
      <div className="relative flex size-full items-center justify-end pr-[6%] [container-type:size]" aria-hidden>
        <div className="absolute inset-0 bg-[radial-gradient(60%_60%_at_70%_20%,rgba(201,138,58,0.35),transparent_70%)]" />
        <Icon className="relative size-[min(70cqh,22rem)] text-night-foreground/[0.07]" strokeWidth={1} />
      </div>
    );
  }

  return (
    <div className="relative flex size-full items-center justify-center [container-type:size]">
      {/* Lamp glow and a faint ring pattern, like the base of a cup on a saucer. */}
      <div className="absolute inset-0 bg-[radial-gradient(70%_70%_at_50%_40%,rgba(201,138,58,0.32),transparent_70%)]" />
      <div className="absolute inset-0 bg-[repeating-radial-gradient(circle_at_50%_45%,transparent_0_14px,rgba(243,233,218,0.035)_14px_15px)]" />

      {logoUrl ? (
        <div className="relative flex size-[min(58cqh,8.5rem)] items-center justify-center rounded-2xl bg-white p-[8%] shadow-float ring-1 ring-black/5">
          <img
            src={logoUrl}
            alt={`${name ?? "Café"} logo`}
            loading="lazy"
            referrerPolicy="no-referrer"
            className="max-h-full max-w-full object-contain"
            onError={onLogoError}
          />
        </div>
      ) : (
        <div className="relative flex size-[min(56cqh,8rem)] items-center justify-center rounded-full border border-caramel/35 bg-night-2/60 shadow-float">
          <div className="absolute inset-[9%] rounded-full border border-dashed border-caramel/25" />
          <Icon className="size-[42%] text-caramel" strokeWidth={1.5} aria-hidden />
        </div>
      )}

      <span
        className={cn(
          "absolute top-2.5 left-2.5 rounded-full bg-black/35 px-2 py-0.5 text-[10px] font-medium tracking-wide text-night-foreground/80 backdrop-blur-sm",
        )}
      >
        {logoUrl ? "Official logo · no photo yet" : `${label} · illustration`}
      </span>
    </div>
  );
}
