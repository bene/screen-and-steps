//
//  LeaderboardView.swift
//  Screen And Steps
//

import SwiftUI

struct LeaderboardView: View {
    @Environment(AppModel.self) private var model
    @AppStorage("leaderboardPeriod") private var period: Period = .week
    @State private var person: BoardEntry?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    header
                    if let board = model.board, board.entries.count > 1 {
                        PillPicker(selection: $period, options: Period.allCases) { $0 == .today ? "Today" : "Last 7 days" }
                        content(board)
                    } else {
                        EmptyLeaderboard { model.tab = .friends }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
            }
            .defaultScrollAnchor(DebugLaunch.scrollAnchor)
            .screenBackground()
            .refreshable { await model.refresh() }
            .sheet(item: $person) { entry in
                PersonSheet(entryID: entry.id)
            }
            .onAppear {
                if DebugLaunch.sheet == "person", person == nil { person = model.friends.first }
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Leaderboard")
                .font(.stamp(.largeTitle))
                .foregroundStyle(Theme.ink)
                .minimumScaleFactor(0.7)
                .lineLimit(1)
            Text(subtitle)
                .foregroundStyle(Theme.inkSoft)
        }
        .padding(.top, 8)
    }

    private var subtitle: String {
        let friends = model.friends.count
        guard friends > 0 else { return "See how you stack up against friends" }
        let people = "You and \(friends) \(friends == 1 ? "friend" : "friends")"
        return period == .today ? "\(people), since midnight" : "\(people), over the last 7 days"
    }

    @ViewBuilder
    private func content(_ board: Board) -> some View {
        let ranked = board.ranked(period)
        let podium = ranked.count >= 3 ? Array(ranked.prefix(3)) : []
        let rest = Array(ranked.dropFirst(podium.count))

        if !podium.isEmpty {
            Podium(entries: podium, period: period) { person = $0 }
        }
        if !rest.isEmpty {
            VStack(spacing: 0) {
                ForEach(Array(rest.enumerated()), id: \.element.id) { index, entry in
                    Button {
                        person = entry
                    } label: {
                        LeaderRow(entry: entry, period: period)
                    }
                    .buttonStyle(.plain)
                    if index < rest.count - 1 {
                        Divider().overlay(Theme.line).padding(.leading, 104)
                    }
                }
            }
            .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
            .animation(.snappy, value: period)
        }
        CrownNote()
    }
}

// MARK: - Podium

/// The top three on bumper plates: first in the middle on the yellow one.
struct Podium: View {
    let entries: [BoardEntry]
    let period: Period
    let select: (BoardEntry) -> Void

    var body: some View {
        // Second, first, third, left to right.
        let order = [1, 0, 2].filter { $0 < entries.count }
        HStack(alignment: .bottom, spacing: 10) {
            ForEach(order, id: \.self) { place in
                let entry = entries[place]
                Button {
                    select(entry)
                } label: {
                    column(entry, place: place)
                }
                .buttonStyle(PodiumButtonStyle())
            }
        }
        .animation(.snappy, value: entries.map(\.id))
        .animation(.snappy, value: period)
    }

    private func column(_ entry: BoardEntry, place: Int) -> some View {
        let totals = entry.totals(period)
        let style = Self.styles[place]
        return VStack(spacing: 10) {
            AvatarView(emoji: entry.avatar, color: entry.color, size: place == 0 ? 64 : 52, crowned: entry.crowned)
            VStack(spacing: 2) {
                NameLabel(name: entry.isMe ? "You" : entry.name, font: .subheadline.weight(.semibold))
                    .foregroundStyle(Theme.ink)
                Text(Fmt.points(totals.score))
                    .font(.stamp(.title3, .heavy))
                    .foregroundStyle(totals.score < 0 ? Theme.down : Theme.ink)
                    .contentTransition(.numericText(value: Double(totals.score)))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Text("\(Fmt.compactSteps(totals.steps)) · \(Fmt.minutes(totals.screenMinutes))")
                    .font(.caption2.weight(.medium).monospacedDigit())
                    .foregroundStyle(Theme.inkSoft)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            ZStack(alignment: .top) {
                UnevenRoundedRectangle(topLeadingRadius: 14, bottomLeadingRadius: 6, bottomTrailingRadius: 6,
                                       topTrailingRadius: 14, style: .continuous)
                    .fill(style.fill)
                Text("\(entry.rank(period))")
                    .font(.stamp(size: place == 0 ? 34 : 28))
                    .foregroundStyle(style.text)
                    .padding(.top, 10)
                    .contentTransition(.numericText())
            }
            .frame(height: style.height)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(Fmt.ordinal(entry.rank(period))): \(entry.isMe ? "You" : entry.name)\(entry.crowned ? ", wearing the crown" : "")")
        .accessibilityValue("\(Fmt.points(totals.score)) points")
        .accessibilityHint("Shows their week")
    }

    private static let styles: [(fill: Color, text: Color, height: CGFloat)] = [
        (Theme.yellow, Theme.onYellow, 96),
        (Theme.inkCard, Theme.onInk, 70),
        (Theme.sunken, Theme.ink, 52),
    ]
}

private struct PodiumButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.96 : 1)
            .animation(.spring(duration: 0.2, bounce: 0.4), value: configuration.isPressed)
    }
}

// MARK: - Row

struct LeaderRow: View {
    let entry: BoardEntry
    let period: Period

    var body: some View {
        let totals = entry.totals(period)
        HStack(spacing: 12) {
            Text("\(entry.rank(period))")
                .font(.stamp(.headline, .heavy))
                .foregroundStyle(Theme.inkSoft)
                .frame(width: 34)
                .contentTransition(.numericText())
            AvatarView(emoji: entry.avatar, color: entry.color, size: 44, crowned: entry.crowned)
            VStack(alignment: .leading, spacing: 3) {
                NameLabel(name: entry.name, crowned: entry.crowned, isMe: entry.isMe)
                    .foregroundStyle(Theme.ink)
                HStack(spacing: 8) {
                    Label(Fmt.steps(totals.steps), systemImage: "figure.walk")
                    Label(totals.screenMinutes == nil ? "Not tracked" : Fmt.minutes(totals.screenMinutes), systemImage: "iphone")
                }
                .labelStyle(CompactLabelStyle())
                .font(.footnote.monospacedDigit())
                .foregroundStyle(Theme.inkSoft)
                .lineLimit(1)
            }
            Spacer(minLength: 4)
            Text(Fmt.points(totals.score))
                .font(.stamp(.title3, .heavy))
                .foregroundStyle(totals.score < 0 ? Theme.down : Theme.ink)
                .contentTransition(.numericText(value: Double(totals.score)))
                .lineLimit(1)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 12)
        .background(entry.isMe ? Theme.yellow.opacity(0.16) : .clear)
        .contentShape(.rect)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(Fmt.ordinal(entry.rank(period))): \(entry.isMe ? "You" : entry.name)\(entry.crowned ? ", wearing the crown" : "")")
        .accessibilityValue("\(Fmt.points(totals.score)) points. \(Fmt.steps(totals.steps)) steps, screen time \(Fmt.spokenMinutes(totals.screenMinutes))")
    }
}

struct CompactLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 3) {
            configuration.icon.imageScale(.small)
            configuration.title
        }
    }
}

// MARK: - Notes

struct CrownNote: View {
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            CrownBadge(size: 28)
            Text("The crown goes to whoever beats every one of their own friends over the last 7 days. Not all of their friends are yours, so more than one person here can wear one.")
                .font(.footnote)
                .foregroundStyle(Theme.inkSoft)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, 4)
    }
}

struct EmptyLeaderboard: View {
    let invite: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .bottom, spacing: 6) {
                ForEach(Array([(Theme.inkCard, 44.0), (Theme.yellow, 64.0), (Theme.sunken, 32.0)].enumerated()), id: \.offset) { _, plate in
                    UnevenRoundedRectangle(topLeadingRadius: 8, bottomLeadingRadius: 3, bottomTrailingRadius: 3,
                                           topTrailingRadius: 8, style: .continuous)
                        .fill(plate.0)
                        .frame(width: 34, height: plate.1)
                }
            }
            .overlay(alignment: .top) {
                CrownBadge(size: 30).offset(y: -22)
            }
            .padding(.top, 14)
            Text("A podium needs people")
                .font(.stamp(.title2, .heavy))
                .foregroundStyle(Theme.ink)
            Text("Add friends with their code or send them yours. Then you'll see who's walking the most and scrolling the least, today and over the week.")
                .foregroundStyle(Theme.inkSoft)
                .fixedSize(horizontal: false, vertical: true)
            Button(action: invite) {
                Label("Invite friends", systemImage: "person.badge.plus")
            }
            .buttonStyle(.plate)
            .padding(.top, 4)
        }
        .card(padding: 22, radius: 24)
    }
}

#Preview {
    LeaderboardView()
        .environment(AppModel())
}
