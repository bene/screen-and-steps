//
//  Models.swift
//  Screen And Steps
//
//  What the server sends and receives. See `packages/server/src/lib/board.ts`.
//

import Foundation

nonisolated struct Profile: Codable, Equatable, Sendable {
    var id: String
    var name: String
    var avatar: String
    var color: Int
    var friendCode: String
    var timezone: String
    var screenScope: ScreenScope
}

nonisolated struct Totals: Codable, Equatable, Sendable {
    var score: Int
    var steps: Int
    var screenMinutes: Int?
}

nonisolated struct DayStat: Codable, Equatable, Sendable, Identifiable {
    var date: String
    var steps: Int
    var screenMinutes: Int?
    var score: Int

    var id: String { date }
}

nonisolated struct Ranks: Codable, Equatable, Sendable {
    var today: Int
    var week: Int
}

nonisolated struct BoardEntry: Codable, Equatable, Sendable, Identifiable {
    var id: String
    var name: String
    var avatar: String
    var color: Int
    var isMe: Bool
    /// Their week beats every one of their own friends. Everyone who sees them sees the crown.
    var crowned: Bool
    var screenScope: ScreenScope
    var friendCount: Int
    var today: Totals
    var week: Totals
    var rank: Ranks
    /// Last 7 days in their own time zone, oldest first.
    var days: [DayStat]
    var updatedAt: Date?
}

nonisolated enum Period: String, Codable, CaseIterable, Sendable {
    case today, week

    var title: String {
        switch self {
        case .today: "Today"
        case .week: "7 days"
        }
    }
}

extension BoardEntry {
    nonisolated func totals(_ period: Period) -> Totals { period == .today ? today : week }
    nonisolated func rank(_ period: Period) -> Int { period == .today ? rank.today : rank.week }
}

nonisolated struct Board: Codable, Equatable, Sendable {
    var generatedAt: Date
    var meId: String
    var entries: [BoardEntry]

    var me: BoardEntry? { entries.first { $0.isMe } }
    var friends: [BoardEntry] { entries.filter { !$0.isMe } }

    /// Best first; ties by name.
    func ranked(_ period: Period) -> [BoardEntry] {
        entries.sorted { a, b in
            let ra = a.rank(period), rb = b.rank(period)
            return ra != rb ? ra < rb : a.name.localizedStandardCompare(b.name) == .orderedAscending
        }
    }

    /// The board with this phone's newer readings for "me" folded in, so the app and widgets
    /// move as soon as Health or Screen Time does, before the server has heard about it.
    func mergingLocal(_ local: [DayRecord]) -> Board {
        guard let index = entries.firstIndex(where: \.isMe) else { return self }
        var copy = self
        var me = copy.entries[index]
        let byDate = Dictionary(local.map { ($0.date, $0) }, uniquingKeysWith: { a, _ in a })
        var changed = false
        me.days = me.days.map { day in
            guard let mine = byDate[day.date] else { return day }
            var updated = day
            updated.steps = max(day.steps, mine.steps)
            if let minutes = mine.screenMinutes { updated.screenMinutes = max(day.screenMinutes ?? 0, minutes) }
            updated.score = Score.day(steps: updated.steps, screenMinutes: updated.screenMinutes)
            if updated != day { changed = true }
            return updated
        }
        guard changed, let last = me.days.last else { return self }
        me.today = Totals(score: last.score, steps: last.steps, screenMinutes: last.screenMinutes)
        let tracked = me.days.compactMap(\.screenMinutes)
        me.week = Totals(score: me.days.reduce(0) { $0 + $1.score },
                         steps: me.days.reduce(0) { $0 + $1.steps },
                         screenMinutes: tracked.isEmpty ? nil : tracked.reduce(0, +))
        copy.entries[index] = me
        copy.rerank()
        return copy
    }

    /// The board as of `today`, when it was fetched on an earlier day: everyone's oldest day
    /// drops off and today starts at zero, until the next sync brings the real numbers.
    func rolledOver(to today: String = DayKey.today) -> Board {
        guard let last = me?.days.last?.date, last < today,
              let lastDate = DayKey.date(from: last), let todayDate = DayKey.date(from: today) else { return self }
        let gap = Calendar.current.dateComponents([.day], from: lastDate, to: todayDate).day ?? 0
        guard gap > 0 else { return self }
        var copy = self
        copy.entries = entries.map { entry in
            var entry = entry
            var days = entry.days
            let newDays = DayKey.recent(min(gap, Score.weekDays), now: todayDate.addingTimeInterval(12 * 3600))
            days = Array((days + newDays.map { DayStat(date: $0, steps: 0, screenMinutes: nil, score: 0) }).suffix(Score.weekDays))
            entry.days = days
            entry.today = Totals(score: 0, steps: 0, screenMinutes: nil)
            let tracked = days.compactMap(\.screenMinutes)
            entry.week = Totals(score: days.reduce(0) { $0 + $1.score }, steps: days.reduce(0) { $0 + $1.steps },
                                screenMinutes: tracked.isEmpty ? nil : tracked.reduce(0, +))
            return entry
        }
        copy.rerank()
        return copy
    }

    /// Competition ranking (1, 2, 2, 4), as the server does it.
    mutating func rerank() {
        let today = entries.map(\.today.score), week = entries.map(\.week.score)
        for index in entries.indices {
            entries[index].rank = Ranks(
                today: 1 + today.filter { $0 > entries[index].today.score }.count,
                week: 1 + week.filter { $0 > entries[index].week.score }.count
            )
        }
    }
}

// MARK: - Requests and responses

nonisolated struct AuthResponse: Decodable, Sendable {
    var token: String
    var profile: Profile
    var isNew: Bool
}

nonisolated struct ProfileResponse: Decodable, Sendable {
    var profile: Profile
}

nonisolated struct CodeOwner: Decodable, Equatable, Sendable, Identifiable {
    var id: String
    var name: String
    var avatar: String
    var color: Int
    var isSelf: Bool
    var isFriend: Bool
}

nonisolated struct AddFriendResponse: Decodable, Sendable {
    var friendId: String
    var added: Bool
    var board: Board
}

nonisolated struct DaysUpload: Encodable, Sendable {
    var timezone: String
    var screenScope: ScreenScope
    var days: [DayRecord]
}
