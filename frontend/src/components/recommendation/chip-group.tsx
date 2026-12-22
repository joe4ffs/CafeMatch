"use client";

import type { Option } from "@/lib/preferences";
import { cn } from "@/lib/utils";

type Props<T extends string> = {
  label: string;
  /** Visually hide the legend when a surrounding layout already shows the label. */
  hideLabel?: boolean;
  options: Option<T>[];
} & (
  | { multiple: true; value: T[]; onChange: (value: T[]) => void }
  | { multiple?: false; value: T | null; onChange: (value: T | null) => void }
);

/** Selectable filter chips. Single-select chips can be pressed again to clear. */
export function ChipGroup<T extends string>(props: Props<T>) {
  const isSelected = (v: T) => (props.multiple ? props.value.includes(v) : props.value === v);

  const toggle = (v: T) => {
    if (props.multiple) {
      props.onChange(isSelected(v) ? props.value.filter((x) => x !== v) : [...props.value, v]);
    } else {
      props.onChange(isSelected(v) ? null : v);
    }
  };

  return (
    <fieldset>
      <legend className={cn("mb-3 text-sm font-medium", props.hideLabel && "sr-only")}>{props.label}</legend>
      <div className="flex flex-wrap gap-2">
        {props.options.map(({ value, label, icon: Icon }) => {
          const selected = isSelected(value);
          return (
            <button
              key={value}
              type="button"
              aria-pressed={selected}
              onClick={() => toggle(value)}
              className={cn(
                "inline-flex h-10 cursor-pointer items-center gap-2 rounded-full border px-4 text-sm transition-[background-color,border-color,color] duration-150 ease-brew outline-none select-none",
                "focus-visible:ring-3 focus-visible:ring-ring/50 active:translate-y-px",
                selected
                  ? "border-primary bg-primary text-primary-foreground"
                  : "border-border bg-card text-foreground hover:border-foreground/30",
              )}
            >
              {Icon && (
                <Icon
                  className={cn("size-4 shrink-0", selected ? "text-caramel" : "text-muted-foreground")}
                  aria-hidden
                />
              )}
              {label}
            </button>
          );
        })}
      </div>
    </fieldset>
  );
}
