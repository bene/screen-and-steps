//
//  LocalLog.swift
//  Screen And Steps
//
//  The phone's own numbers, day by day: steps from Apple Health and screen time from
//  the Screen Time monitor. Each kind has one writer, so processes never overwrite
//  each other's work. Uploads are built from here.
//

import Foundation

nonisolated enum ScreenScope: String, Codable, Sendable {
    /// Every app and website counts.
    case all
    /// Only some apps count.
    case some
    /// Not tracked: the day scores as par.
    case off
}

nonisolated struct DayRecord: Codable, Equatable, Sendable {
    var date: String
    var steps: Int
    /// Nil when screen time wasn't tracked that day.
    var screenMinutes: Int?

    var score: Int { Score.day(steps: steps, screenMinutes: screenMinutes) }
}

nonisolated enum LocalLog {
    private enum Key {
        static let steps = "log.steps"
        static let screen = "log.screenMinutes"
        static let screenScope = "log.screenScope"
    }

    private static let keepDays = 40

    // MARK: Steps (written by the app and the widgets, from HealthKit)

    static func steps() -> [String: Int] {
        AppGroup.defaults.dictionary(forKey: Key.steps) as? [String: Int] ?? [:]
    }

    /// Health is the source of truth, but readings arriving out of order must not go backwards.
    static func recordSteps(_ values: [String: Int]) {
        guard !values.isEmpty else { return }
        var all = steps()
        for (day, count) in values { all[day] = max(all[day] ?? 0, count) }
        AppGroup.defaults.set(pruned(all), forKey: Key.steps)
    }

    // MARK: Screen time (written by the monitor extension)

    static func screenMinutes() -> [String: Int] {
        AppGroup.defaults.dictionary(forKey: Key.screen) as? [String: Int] ?? [:]
    }

    /// Thresholds only ever go up within a day.
    static func recordScreenMinutes(_ minutes: Int, for day: String) {
        var all = screenMinutes()
        guard minutes > (all[day] ?? -1) else { return }
        all[day] = minutes
        AppGroup.defaults.set(pruned(all), forKey: Key.screen)
    }

    static var screenScope: ScreenScope {
        get { AppGroup.defaults.string(forKey: Key.screenScope).flatMap(ScreenScope.init(rawValue:)) ?? .off }
        set { AppGroup.defaults.set(newValue.rawValue, forKey: Key.screenScope) }
    }

    // MARK: Reading

    /// The last `count` days, oldest first. Screen time is nil on days before tracking began.
    static func recentDays(_ count: Int = Score.weekDays, now: Date = .now) -> [DayRecord] {
        let steps = steps(), screen = screenMinutes()
        let tracking = screenScope != .off
        let firstTracked = screen.keys.min()
        return DayKey.recent(count, now: now).map { day in
            var minutes = screen[day]
            // A tracked day with no threshold reached yet means less than 5 minutes so far.
            if minutes == nil, tracking, let firstTracked, day >= firstTracked { minutes = 0 }
            return DayRecord(date: day, steps: steps[day] ?? 0, screenMinutes: minutes)
        }
    }

    static func today(now: Date = .now) -> DayRecord {
        recentDays(1, now: now)[0]
    }

    static func reset() {
        for key in [Key.steps, Key.screen, Key.screenScope] { AppGroup.defaults.removeObject(forKey: key) }
    }

    private static func pruned(_ values: [String: Int]) -> [String: Int] {
        guard values.count > keepDays else { return values }
        let keep = Set(DayKey.recent(keepDays))
        return values.filter { keep.contains($0.key) }
    }
}

/// The screen-time thresholds the monitor is told about. Coarser as the day goes on: 5-minute
/// steps for the first 3 hours, then 10, then 30. Event names carry the minutes: "m45".
nonisolated enum ScreenTimeThresholds {
    static let minutes: [Int] =
        Array(stride(from: 5, through: 180, by: 5))
        + Array(stride(from: 190, through: 480, by: 10))
        + Array(stride(from: 510, through: 1_200, by: 30))

    static func eventName(_ minutes: Int) -> String { "m\(minutes)" }

    static func minutes(fromEventName name: String) -> Int? {
        guard name.hasPrefix("m") else { return nil }
        return Int(name.dropFirst())
    }

    static let activityName = "daily-screen-time"
}
