//
//  LeaderboardWidget.swift
//  ScreenAndStepsWidgets
//
//  The leaderboard on the Home Screen: the top of it, and always you.
//

import SwiftUI
import WidgetKit

struct LeaderboardWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "Leaderboard", intent: PeriodIntent.self, provider: BoardProvider()) { entry in
            LeaderboardWidgetView(entry: entry)
        }
        .configurationDisplayName("Leaderboard")
        .description("You and your friends, ranked by points, with crowns for whoever leads.")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}

struct LeaderboardWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: BoardWidgetEntry

    var body: some View {
        Group {
            if !entry.signedIn {
                WidgetNote(title: "Not signed in", message: "Open Screen & Steps to join the race.")
            } else if let board = entry.board, entry.hasFriends {
                content(board)
            } else {
                WidgetNote(title: "Just you so far",
                           message: "Invite friends from the Friends tab and the leaderboard shows up here.")
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .containerBackground(Theme.surface, for: .widget)
        .widgetURL(entry.hasFriends ? DeepLink.board.url : DeepLink.friends.url)
    }

    private func content(_ board: Board) -> some View {
        let rows = visibleRows(board)
        return VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text("Leaderboard")
                    .font(.stamp(.footnote, .heavy))
                    .foregroundStyle(Theme.ink)
                Spacer()
                Text(entry.period == .today ? "Today" : "Last 7 days")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(Theme.inkSoft)
            }
            .padding(.bottom, family == .systemLarge ? 10 : 6)

            VStack(spacing: family == .systemLarge ? 6 : 3) {
                ForEach(rows) { row in
                    WidgetRow(entry: row, period: entry.period, large: family == .systemLarge)
                }
            }
            Spacer(minLength: 0)
            if family == .systemLarge, let me = board.me {
                Divider().overlay(Theme.line).padding(.vertical, 8)
                footer(me)
            }
        }
    }

    /// The top rows, with you swapped in for the last one if you'd be cut off.
    private func visibleRows(_ board: Board) -> [BoardEntry] {
        let limit = family == .systemLarge ? 7 : 4
        let ranked = board.ranked(entry.period)
        var rows = Array(ranked.prefix(limit))
        if let me = board.me, !rows.contains(where: \.isMe), !rows.isEmpty {
            rows[rows.count - 1] = me
        }
        return rows
    }

    private func footer(_ me: BoardEntry) -> some View {
        let totals = me.totals(entry.period)
        return HStack(spacing: 14) {
            Label(Fmt.steps(totals.steps), systemImage: "figure.walk")
                .foregroundStyle(Theme.steps)
            Label(totals.screenMinutes == nil ? "Not tracked" : Fmt.minutes(totals.screenMinutes), systemImage: "iphone")
                .foregroundStyle(Theme.screen)
            Spacer()
            if let updated = entry.board?.generatedAt {
                // A fixed time, not a ticking `.relative` timer: calmer, and it says how fresh the board is.
                Text("Updated \(updated.formatted(date: .omitted, time: .shortened))")
                    .foregroundStyle(Theme.inkFaint)
                    .lineLimit(1)
            }
        }
        .font(.caption.weight(.semibold).monospacedDigit())
        .labelStyle(WidgetLabelStyle())
    }
}

struct WidgetRow: View {
    let entry: BoardEntry
    let period: Period
    var large = false

    var body: some View {
        let totals = entry.totals(period)
        HStack(spacing: 8) {
            Text("\(entry.rank(period))")
                .font(.stamp(.caption, .heavy))
                .foregroundStyle(entry.rank(period) == 1 ? Theme.onYellow : Theme.inkSoft)
                .frame(width: 20, height: 20)
                .background {
                    if entry.rank(period) == 1 { Circle().fill(Theme.yellow) }
                }
                .widgetAccentable()
            Text(entry.avatar)
                .font(.system(size: large ? 17 : 14))
                .frame(width: large ? 30 : 24, height: large ? 30 : 24)
                .background(Palette.color(entry.color).opacity(0.2), in: .circle)
            HStack(spacing: 4) {
                Text(entry.isMe ? "You" : entry.name)
                    .font((large ? Font.subheadline : .caption).weight(entry.isMe ? .heavy : .semibold))
                    .foregroundStyle(Theme.ink)
                    .lineLimit(1)
                if entry.crowned {
                    Image(systemName: "crown.fill")
                        .font(.caption2.weight(.bold))
                        .foregroundStyle(Theme.yellow)
                        .widgetAccentable()
                }
            }
            Spacer(minLength: 4)
            if large {
                Text("\(Fmt.compactSteps(totals.steps)) · \(Fmt.minutes(totals.screenMinutes))")
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(Theme.inkSoft)
                    .lineLimit(1)
            }
            Text(Fmt.points(totals.score))
                .font(.stamp(large ? .subheadline : .caption, .heavy))
                .foregroundStyle(totals.score < 0 ? Theme.down : Theme.ink)
                .frame(minWidth: 34, alignment: .trailing)
                .lineLimit(1)
        }
        .padding(.horizontal, 6)
        .padding(.vertical, large ? 5 : 3)
        .background(entry.isMe ? Theme.yellow.opacity(0.18) : .clear, in: .rect(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(Fmt.ordinal(entry.rank(period))): \(entry.isMe ? "You" : entry.name)\(entry.crowned ? ", crowned" : ""), \(totals.score) points")
    }
}

struct WidgetLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.icon
            configuration.title.foregroundStyle(Theme.ink)
        }
    }
}

#Preview(as: .systemMedium) {
    LeaderboardWidget()
} timeline: {
    BoardWidgetEntry.sample(.today)
    BoardWidgetEntry.sample(.week)
}

#Preview(as: .systemLarge) {
    LeaderboardWidget()
} timeline: {
    BoardWidgetEntry.sample(.week)
}
