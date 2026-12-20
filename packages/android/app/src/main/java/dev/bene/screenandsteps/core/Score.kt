package dev.bene.screenandsteps.core

/**
 * The scoring rules. Mirrored in `packages/ios/Core/Score.swift` and on the server in
 * `packages/server/src/lib/score.ts`: change all three together.
 */
object Score {
    /** Every 100 steps earns a point… */
    const val STEPS_PER_POINT = 100

    /** …counted up to 30,000 steps a day, so a pedometer glitch can't win the week. */
    const val STEP_CAP = 30_000

    /** Four hours of screen time a day is par: no points either way. */
    const val PAR_MINUTES = 240

    /** Every 3 minutes under par earns a point, every 3 over costs one. An hour is 20 points: 2,000 steps. */
    const val MINUTES_PER_POINT = 3

    /** The week is the last 7 days, today included. */
    const val WEEK_DAYS = 7

    /** The step goal the progress bar fills toward. Only visual: steps past it still count. */
    const val STEP_GOAL = 10_000

    fun stepPoints(steps: Int): Int = steps.coerceIn(0, STEP_CAP) / STEPS_PER_POINT

    /** Positive under par, negative over it, 0 when screen time isn't tracked. */
    fun screenPoints(minutes: Int?): Int =
        if (minutes == null) 0 else (PAR_MINUTES - minutes) / MINUTES_PER_POINT

    fun day(steps: Int, screenMinutes: Int?): Int = stepPoints(steps) + screenPoints(screenMinutes)

    /** Steps still to walk today to gain [points] more, or null if the daily cap is in the way. */
    fun stepsToGain(points: Int, from: Int): Int? {
        if (points <= 0) return 0
        val target = (stepPoints(from) + points) * STEPS_PER_POINT
        return if (target > STEP_CAP) null else target - from
    }
}
