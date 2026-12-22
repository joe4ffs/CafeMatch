import type { ClaimStatus } from "@/lib/api";
import { cn } from "@/lib/utils";

const STATUS: Record<ClaimStatus, { label: string; className: string }> = {
  APPROVED: { label: "Approved", className: "border-emerald-300 bg-emerald-50 text-emerald-900" },
  PENDING: { label: "In review", className: "border-amber-300 bg-amber-50 text-amber-950" },
  REJECTED: { label: "Not approved", className: "border-rose-300 bg-rose-50 text-rose-900" },
};

export function ClaimStatusBadge({ status }: { status: ClaimStatus }) {
  const s = STATUS[status];
  return (
    <span className={cn("inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium", s.className)}>
      {s.label}
    </span>
  );
}

export function PageHeading({ eyebrow, children, lead }: { eyebrow: string; children: React.ReactNode; lead?: React.ReactNode }) {
  return (
    <header>
      <p className="text-xs font-medium tracking-[0.14em] text-caramel-ink uppercase">{eyebrow}</p>
      <h1 className="mt-3 font-display text-4xl leading-[1.05] tracking-[-0.015em] text-balance sm:text-5xl">{children}</h1>
      {lead && <p className="mt-3 max-w-2xl text-muted-foreground">{lead}</p>}
    </header>
  );
}

export const ROLE_LABELS = { OWNER: "Owner", MANAGER: "Manager", STAFF: "Staff" } as const;
