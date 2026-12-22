import { fetchEnrichments } from "@/lib/api";
import type { CafeEnrichment } from "@/types/cafe";

/** Requests made within this window share one HTTP call. */
const WINDOW_MS = 25;
/** Matches the backend's batch limit. */
const MAX_BATCH = 30;

type Waiter = { resolve: (e: CafeEnrichment) => void; reject: (err: unknown) => void };
let queue = new Map<string, Waiter[]>();
let timer: ReturnType<typeof setTimeout> | null = null;

/**
 * Ten result cards each asking for their café's logo and photos would be ten requests (and ten polls).
 * This collects them for a moment and sends one batch.
 */
export function loadEnrichment(placeId: string): Promise<CafeEnrichment> {
  return new Promise((resolve, reject) => {
    const waiters = queue.get(placeId) ?? [];
    waiters.push({ resolve, reject });
    queue.set(placeId, waiters);
    timer ??= setTimeout(flush, WINDOW_MS);
  });
}

function flush() {
  const batch = queue;
  queue = new Map();
  timer = null;
  const ids = [...batch.keys()];
  for (let i = 0; i < ids.length; i += MAX_BATCH) {
    const chunk = ids.slice(i, i + MAX_BATCH);
    fetchEnrichments(chunk)
      .then((results) => {
        const byId = new Map(results.map((r) => [r.placeId, r]));
        for (const id of chunk) {
          const found = byId.get(id);
          batch.get(id)?.forEach((w) => (found ? w.resolve(found) : w.reject(new Error("Not found"))));
        }
      })
      .catch((err) => chunk.forEach((id) => batch.get(id)?.forEach((w) => w.reject(err))));
  }
}
