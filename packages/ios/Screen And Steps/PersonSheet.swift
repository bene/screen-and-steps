//
//  PersonSheet.swift
//  Screen And Steps
//
//  Someone's week, day by day.
//

import SwiftUI

struct PersonSheet: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let entryID: String

    @State private var confirmRemove = false
    @State private var selectedDay: String?

    var body: some View {
        NavigationStack {
            if let entry = model.board?.entries.first(where: { $0.id == entryID }), let board = model.board {
                ScrollView {
                    VStack(alignment: .leading, spacing: 24) {
                        header(entry)
                        stats(entry, of: board.entries.count)
                        week(entry)
                        days(entry)
                        if !entry.isMe {
                            Button("Remove \(entry.name)", role: .destructive) {
                                confirmRemove = true
                            }
                            .font(.body.weight(.semibold))
                            .foregroundStyle(Theme.down)
                            .frame(maxWidth: .infinity)
                            .confirmationDialog("Remove \(entry.name)?", isPresented: $confirmRemove, titleVisibility: .visible) {
                                Button("Remove", role: .destructive) {
                                    Task {
                                        await model.removeFriend(entry)
                                        dismiss()
                                    }
                                }
                            } message: {
                                Text("You'll disappear from each other's leaderboards. You can add each other again with a friend code.")
                            }
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 32)
                }
                .screenBackground()
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Done") { dismiss() }
                    }
                }
            } else {
                ContentUnavailableView("Not on your leaderboard anymore", systemImage: "person.slash")
                    .screenBackground()
            }
        }
    }

    private func header(_ entry: BoardEntry) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            AvatarView(emoji: entry.avatar, color: entry.color, size: 84, crowned: entry.crowned)
                .padding(.top, 12)
            VStack(alignment: .leading, spacing: 4) {
                Text(entry.isMe ? "Your week" : entry.name)
                    .font(.stamp(.largeTitle))
                    .foregroundStyle(Theme.ink)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                if entry.crowned {
                    Label(crownLine(entry), systemImage: "crown.fill")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(Theme.ink)
                        .symbolRenderingMode(.multicolor)
                }
                Text(scopeLine(entry))
                    .font(.subheadline)
                    .foregroundStyle(Theme.inkSoft)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func crownLine(_ entry: BoardEntry) -> String {
        let count = entry.friendCount
        let subject = entry.isMe ? "You lead" : "Leads"
        return "\(subject) all \(count) \(count == 1 ? "friend" : "friends") this week"
    }

    private func scopeLine(_ entry: BoardEntry) -> String {
        let who = entry.isMe ? "Your" : "Their"
        return switch entry.screenScope {
        case .all: "\(who) screen time counts every app."
        case .some: "\(who) screen time counts only some apps."
        case .off: "\(entry.isMe ? "You don't" : "Doesn't") track screen time, so every day counts as par (4 hours)."
        }
    }

    private func stats(_ entry: BoardEntry, of count: Int) -> some View {
        Grid(alignment: .leading, horizontalSpacing: 16, verticalSpacing: 18) {
            GridRow {
                tile(Fmt.points(entry.today.score), "Today", detail: "\(Fmt.ordinal(entry.rank.today)) of \(count)")
                tile(Fmt.points(entry.week.score), "Last 7 days", detail: "\(Fmt.ordinal(entry.rank.week)) of \(count)")
            }
            GridRow {
                tile(Fmt.steps(entry.week.steps), "Steps", detail: "\(Fmt.steps(entry.week.steps / Score.weekDays)) a day")
                tile(Fmt.minutes(entry.week.screenMinutes), "Screen time",
                     detail: entry.week.screenMinutes.map { "\(Fmt.minutes($0 / max(1, entry.days.filter { $0.screenMinutes != nil }.count))) a day" } ?? "Not tracked")
            }
        }
        .card(padding: 20, radius: 24)
    }

    private func tile(_ value: String, _ label: String, detail: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value)
                .font(.stamp(.title2, .heavy))
                .foregroundStyle(Theme.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Theme.ink)
            Text(detail)
                .font(.caption)
                .foregroundStyle(Theme.inkSoft)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private func week(_ entry: BoardEntry) -> some View {
        VStack(spacing: 14) {
            WeekBars(days: entry.days, selected: selectedDay)
            Divider().overlay(Theme.line)
            ScoreLegend()
        }
        .card(padding: 16, radius: 20)
    }

    private func days(_ entry: BoardEntry) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(entry.days.reversed().enumerated()), id: \.element.id) { index, day in
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(index == 0 ? "Today" : index == 1 ? "Yesterday" : Fmt.weekday(day.date, style: .wide))
                            .font(.body.weight(.semibold))
                            .foregroundStyle(Theme.ink)
                        HStack(spacing: 8) {
                            Label(Fmt.steps(day.steps), systemImage: "figure.walk")
                            Label(day.screenMinutes == nil ? "Not tracked" : Fmt.minutes(day.screenMinutes), systemImage: "iphone")
                        }
                        .labelStyle(CompactLabelStyle())
                        .font(.footnote.monospacedDigit())
                        .foregroundStyle(Theme.inkSoft)
                    }
                    Spacer()
                    Text(Fmt.points(day.score))
                        .font(.stamp(.headline, .heavy))
                        .foregroundStyle(day.score < 0 ? Theme.down : Theme.ink)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .contentShape(.rect)
                .onTapGesture {
                    withAnimation(.snappy) { selectedDay = selectedDay == day.date ? nil : day.date }
                }
                .background(selectedDay == day.date ? Theme.sunken.opacity(0.6) : .clear)
                .accessibilityElement(children: .combine)
                if index < entry.days.count - 1 {
                    Divider().overlay(Theme.line).padding(.leading, 16)
                }
            }
        }
        .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
    }
}
