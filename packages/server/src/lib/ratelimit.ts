import { fail } from "./errors.ts";

const buckets = new Map<string, { count: number; resetAt: number }>();

/**
 * Allows `limit` calls per `windowMs` for a key, in this process. Enough to stop someone
 * guessing friend codes; a single server instance is the expected deployment.
 */
export function rateLimit(key: string, limit: number, windowMs: number, now = Date.now()): void {
  const bucket = buckets.get(key);
  if (!bucket || bucket.resetAt <= now) {
    buckets.set(key, { count: 1, resetAt: now + windowMs });
    if (buckets.size > 10_000) sweep(now);
    return;
  }
  bucket.count += 1;
  if (bucket.count > limit) {
    const minutes = Math.ceil((bucket.resetAt - now) / 60_000);
    throw fail(429, `Too many tries. Try again in ${minutes} ${minutes === 1 ? "minute" : "minutes"}.`, "rate_limited");
  }
}

function sweep(now: number) {
  for (const [key, bucket] of buckets) if (bucket.resetAt <= now) buckets.delete(key);
}

export function resetRateLimits(): void {
  buckets.clear();
}
