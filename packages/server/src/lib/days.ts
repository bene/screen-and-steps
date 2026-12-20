import { addDays, isDateString, localDate } from "./dates.ts";
import type { Database } from "./db.ts";
import { badRequest } from "./errors.ts";
import { type Json, screenScope, type ScreenScope, timezone } from "./validate.ts";

export interface DayInput {
  date: string;
  steps: number;
  /** Null when screen time wasn't tracked that day. */
  screenMinutes: number | null;
}

export interface DaysUpload {
  days: DayInput[];
  timezone?: string;
  screenScope?: ScreenScope;
}

export const MAX_UPLOAD_DAYS = 31;
const MAX_STEPS = 200_000;
const MINUTES_PER_DAY = 24 * 60;

/** Validates `PUT /api/days`. Dates must be recent: within the last 40 days, or tomorrow at most (UTC+14). */
export function parseDaysUpload(body: Json, now = new Date()): DaysUpload {
  const days = body.days;
  if (!Array.isArray(days)) throw badRequest("days must be a list.");
  if (days.length > MAX_UPLOAD_DAYS) throw badRequest(`Send at most ${MAX_UPLOAD_DAYS} days at once.`);

  const today = localDate("UTC", now);
  const earliest = addDays(today, -40);
  const latest = addDays(today, 1);
  const seen = new Set<string>();

  const parsed = days.map((value): DayInput => {
    const day = (typeof value === "object" && value !== null ? value : {}) as Json;
    const { date, steps, screenMinutes } = day;
    if (!isDateString(date) || date < earliest || date > latest) throw badRequest(`Not a recent date: ${String(date)}.`);
    if (seen.has(date)) throw badRequest(`${date} appears twice.`);
    seen.add(date);
    if (typeof steps !== "number" || !Number.isInteger(steps) || steps < 0 || steps > MAX_STEPS) {
      throw badRequest(`Steps for ${date} must be a whole number from 0 to ${MAX_STEPS}.`);
    }
    if (
      screenMinutes !== null &&
      screenMinutes !== undefined &&
      (typeof screenMinutes !== "number" || !Number.isInteger(screenMinutes) || screenMinutes < 0 || screenMinutes > MINUTES_PER_DAY)
    ) {
      throw badRequest(`Screen time for ${date} must be a whole number of minutes from 0 to ${MINUTES_PER_DAY}.`);
    }
    return { date, steps, screenMinutes: (screenMinutes as number | null | undefined) ?? null };
  });

  return {
    days: parsed,
    timezone: timezone(typeof body.timezone === "string" ? body.timezone : undefined),
    screenScope: screenScope(body.screenScope),
  };
}

/**
 * Stores the days. Within a day both numbers only grow, so the higher value wins: an
 * older reading arriving late (say, from a widget) never undoes a newer one.
 */
export async function saveDays(db: Database, userId: string, upload: DaysUpload): Promise<void> {
  await db.transaction(async (tx) => {
    if (upload.timezone || upload.screenScope) {
      await tx.query(
        `UPDATE users SET timezone = COALESCE($2, timezone), screen_scope = COALESCE($3, screen_scope), updated_at = now()
         WHERE id = $1`,
        [userId, upload.timezone ?? null, upload.screenScope ?? null],
      );
    }
    for (const day of upload.days) {
      await tx.query(
        `INSERT INTO days (user_id, day, steps, screen_minutes) VALUES ($1, $2, $3, $4)
         ON CONFLICT (user_id, day) DO UPDATE SET
           steps = GREATEST(days.steps, EXCLUDED.steps),
           screen_minutes = CASE
             WHEN EXCLUDED.screen_minutes IS NULL THEN days.screen_minutes
             ELSE GREATEST(COALESCE(days.screen_minutes, 0), EXCLUDED.screen_minutes)
           END,
           updated_at = now()`,
        [userId, day.date, day.steps, day.screenMinutes],
      );
    }
  });
}
