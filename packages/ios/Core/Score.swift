//
//  Score.swift
//  Screen And Steps
//
//  The scoring rules. Mirrored on the server in `packages/server/src/lib/score.ts`:
//  change both together.
//

import Foundation

nonisolated enum Score {
    /// Every 100 steps earns a point…
    static let stepsPerPoint = 100
    /// …counted up to 30,000 steps a day, so a pedometer glitch can't win the week.
    static let stepCap = 30_000
    /// Four hours of screen time a day is par: no points either way.
    static let parMinutes = 240
    /// Every 3 minutes under par earns a point, every 3 over costs one. An hour is 20 points: 2,000 steps.
    static let minutesPerPoint = 3
    /// The week is the last 7 days, today included.
    static let weekDays = 7
    /// The step goal the progress bar fills toward. Only visual: steps past it still count.
    static let stepGoal = 10_000

    static func stepPoints(_ steps: Int) -> Int {
        min(max(steps, 0), stepCap) / stepsPerPoint
    }

    /// Positive under par, negative over it, 0 when screen time isn't tracked.
    static func screenPoints(_ minutes: Int?) -> Int {
        guard let minutes else { return 0 }
        return (parMinutes - minutes) / minutesPerPoint
    }

    static func day(steps: Int, screenMinutes: Int?) -> Int {
        stepPoints(steps) + screenPoints(screenMinutes)
    }

    /// Steps still to walk today to gain `points` more, or nil if the daily cap is in the way.
    static func stepsToGain(_ points: Int, from steps: Int) -> Int? {
        guard points > 0 else { return 0 }
        let target = (stepPoints(steps) + points) * stepsPerPoint
        guard target <= stepCap else { return nil }
        return target - steps
    }
}
