//
//  SampleData.swift
//  Screen And Steps
//
//  A believable week for five friends: previews, the widget gallery and `-demo` launches.
//

import Foundation

nonisolated enum SampleData {
    static let profile = Profile(id: "me", name: "Bene", avatar: "🦊", color: 6, friendCode: "K7P2QX",
                                 timezone: TimeZone.current.identifier, screenScope: .all)

    private struct Person {
        let id, name, avatar: String
        let color: Int
        let steps: [Int]
        let screen: [Int?]
        var scope: ScreenScope = .all
        var crowned = false
    }

    /// You lead the week (and wear the crown) but Sam is ahead today.
    static func board(now: Date = .now) -> Board {
        let people = [
            Person(id: "me", name: "Bene", avatar: "🦊", color: 6,
                   steps: [9_200, 11_800, 7_400, 12_600, 8_800, 10_400, 6_240],
                   screen: [150, 95, 210, 120, 180, 130, 74], crowned: true),
            Person(id: "sam", name: "Sam", avatar: "🐙", color: 5,
                   steps: [8_000, 6_500, 14_000, 9_000, 7_600, 12_000, 9_810],
                   screen: [240, 300, 180, 210, 260, 200, 98]),
            Person(id: "alex", name: "Alex", avatar: "🐢", color: 3,
                   steps: [12_000, 10_500, 9_800, 11_000, 13_500, 9_000, 7_150],
                   screen: [320, 280, 350, 300, 290, 330, 160]),
            Person(id: "robin", name: "Robin", avatar: "🦉", color: 4,
                   steps: [6_000, 5_500, 7_000, 4_800, 6_600, 5_200, 3_920],
                   screen: Array(repeating: nil, count: 7), scope: .off),
            Person(id: "kim", name: "Kim", avatar: "🐝", color: 7,
                   steps: [4_000, 3_500, 5_200, 6_100, 3_800, 4_400, 2_630],
                   screen: [380, 420, 300, 360, 410, 390, 190], scope: .some),
        ]
        let dates = DayKey.recent(Score.weekDays, now: now)
        let entries = people.map { person -> BoardEntry in
            let days = dates.indices.map { index in
                DayStat(date: dates[index], steps: person.steps[index], screenMinutes: person.screen[index],
                        score: Score.day(steps: person.steps[index], screenMinutes: person.screen[index]))
            }
            let last = days[days.count - 1]
            let tracked = days.compactMap(\.screenMinutes)
            return BoardEntry(
                id: person.id, name: person.name, avatar: person.avatar, color: person.color,
                isMe: person.id == "me", crowned: person.crowned, screenScope: person.scope,
                friendCount: 4,
                today: Totals(score: last.score, steps: last.steps, screenMinutes: last.screenMinutes),
                week: Totals(score: days.reduce(0) { $0 + $1.score }, steps: days.reduce(0) { $0 + $1.steps },
                             screenMinutes: tracked.isEmpty ? nil : tracked.reduce(0, +)),
                rank: Ranks(today: 0, week: 0), days: days, updatedAt: now.addingTimeInterval(-240)
            )
        }
        var board = Board(generatedAt: now, meId: "me", entries: entries)
        board.rerank()
        return board
    }
}
