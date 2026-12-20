/**
 * The scoring rules. Mirrored in the iOS app's `Score.swift`: change both together.
 *
 *  - Every 100 steps earns a point (counted up to 30,000 steps a day).
 *  - Screen time has a par of 4 hours. Every 3 minutes under par earns a point,
 *    every 3 minutes over costs one. An hour on the phone is 20 points: 2,000 steps.
 *  - Without screen time tracking, a day counts as exactly par (no bonus, no penalty).
 *  - The week score is the last 7 days (today included) added up. The crown goes to
 *    whoever's week score beats every one of their friends.
 */

export const STEPS_PER_POINT = 100;
export const STEP_CAP = 30_000;
export const PAR_MINUTES = 240;
export const MINUTES_PER_POINT = 3;
export const WEEK_DAYS = 7;

export function stepPoints(steps: number): number {
  return Math.trunc(Math.min(Math.max(steps, 0), STEP_CAP) / STEPS_PER_POINT);
}

/** Positive under par, negative over it, 0 when screen time isn't tracked. */
export function screenPoints(screenMinutes: number | null): number {
  if (screenMinutes === null) return 0;
  // Truncates toward zero, like Swift's integer division (and never returns -0).
  return Math.trunc((PAR_MINUTES - screenMinutes) / MINUTES_PER_POINT) || 0;
}

export function dayScore(steps: number, screenMinutes: number | null): number {
  return stepPoints(steps) + screenPoints(screenMinutes);
}
