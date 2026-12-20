//
//  Format.swift
//  Screen And Steps
//

import Foundation

nonisolated enum Fmt {
    /// "8,412"
    static func steps(_ steps: Int) -> String {
        steps.formatted(.number)
    }

    /// "8.4k" for tight spots like widgets.
    static func compactSteps(_ steps: Int) -> String {
        steps < 1_000 ? "\(steps)" : steps.formatted(.number.notation(.compactName).precision(.fractionLength(0...1)))
    }

    /// "3h 12m", "45m", "4h". A dash when not tracked.
    static func minutes(_ minutes: Int?) -> String {
        guard let minutes else { return "–" }
        let h = minutes / 60, m = minutes % 60
        if h == 0 { return "\(m)m" }
        return m == 0 ? "\(h)h" : "\(h)h \(m)m"
    }

    /// "3 hours 12 minutes", for VoiceOver.
    static func spokenMinutes(_ minutes: Int?) -> String {
        guard let minutes else { return "not tracked" }
        return Duration.seconds(minutes * 60).formatted(.units(allowed: [.hours, .minutes], width: .wide))
    }

    /// "+84", "−20", "±0", with a real minus sign.
    static func signed(_ points: Int) -> String {
        points > 0 ? "+\(points)" : points < 0 ? "−\(abs(points))" : "±0"
    }

    /// "142", "−30"
    static func points(_ points: Int) -> String {
        points < 0 ? "−\(abs(points).formatted(.number))" : points.formatted(.number)
    }

    /// "1st", "2nd"
    static func ordinal(_ rank: Int) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .ordinal
        return formatter.string(from: NSNumber(value: rank)) ?? "\(rank)"
    }

    /// "K7P-2QX"
    static func code(_ code: String) -> String {
        guard code.count == 6 else { return code }
        return "\(code.prefix(3))-\(code.suffix(3))"
    }

    /// "Mon" for a `yyyy-MM-dd` day.
    static func weekday(_ day: String, style: Date.FormatStyle.Symbol.Weekday = .abbreviated) -> String {
        guard let date = DayKey.date(from: day) else { return "" }
        return date.formatted(.dateTime.weekday(style))
    }
}
