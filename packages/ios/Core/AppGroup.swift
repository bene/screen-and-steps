//
//  AppGroup.swift
//  Screen And Steps
//
//  What the app, its widgets and the Screen Time monitor share.
//

import Foundation

nonisolated enum AppGroup {
    static let id = "group.dev.bene.screen-and-steps"

    static var defaults: UserDefaults { UserDefaults(suiteName: id) ?? .standard }

    static var containerURL: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: id)
    }
}

/// Calendar days as `yyyy-MM-dd` in the phone's time zone, the form the server stores.
nonisolated enum DayKey {
    static func string(for date: Date, calendar: Calendar = .current) -> String {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    static var today: String { string(for: .now) }

    static func date(from key: String, calendar: Calendar = .current) -> Date? {
        let parts = key.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return nil }
        return calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
    }

    /// The `count` days ending today, oldest first.
    static func recent(_ count: Int, now: Date = .now, calendar: Calendar = .current) -> [String] {
        let today = calendar.startOfDay(for: now)
        return (0..<count).reversed().compactMap { offset in
            calendar.date(byAdding: .day, value: -offset, to: today).map { string(for: $0, calendar: calendar) }
        }
    }
}
