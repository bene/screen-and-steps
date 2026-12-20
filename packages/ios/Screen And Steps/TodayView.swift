//
//  TodayView.swift
//  Screen And Steps
//

import SwiftUI

struct TodayView: View {
    @Environment(AppModel.self) private var model
    @State private var showSettings = DebugLaunch.sheet == "settings"
    @State private var showRules = DebugLaunch.sheet == "rules"
    @State private var showPicker = false

    var body: some View {
        NavigationStack {
            TimelineView(.everyMinute) { timeline in
                ScrollView {
                    VStack(alignment: .leading, spacing: 24) {
                        header(now: timeline.date)
                        ScoreHero(days: model.myDays, board: model.board)
                        if let board = model.board, board.entries.count > 1, let me = board.me {
                            RaceCard(board: board, me: me)
                        } else {
                            InviteNudge { model.tab = .friends }
                        }
                        setupCards
                        week
                        Button {
                            showRules = true
                        } label: {
                            Label("How points work", systemImage: "info.circle")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(Theme.tint)
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 32)
                }
            }
            .defaultScrollAnchor(DebugLaunch.scrollAnchor)
            .screenBackground()
            .refreshable { await model.refresh() }
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        showSettings = true
                    } label: {
                        if let profile = model.profile {
                            Text(profile.avatar)
                                .font(.system(size: 18))
                                .accessibilityLabel("Settings")
                        } else {
                            Label("Settings", systemImage: "slider.horizontal.3")
                        }
                    }
                }
            }
            .sheet(isPresented: $showSettings) { SettingsView() }
            .sheet(isPresented: $showRules) { ScoringRulesView() }
            .screenTimePicker(isPresented: $showPicker)
        }
    }

    // MARK: Header

    private func header(now: Date) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(now.formatted(.dateTime.weekday(.wide)))
                .font(.stamp(.largeTitle))
                .foregroundStyle(Theme.ink)
            HStack(spacing: 6) {
                Text(now.formatted(.dateTime.day().month(.wide)))
                if let error = model.syncError {
                    Text("·")
                    Label(error, systemImage: "wifi.exclamationmark")
                        .labelStyle(.titleOnly)
                        .foregroundStyle(Theme.down)
                        .lineLimit(1)
                } else if let synced = model.board?.generatedAt, !model.isDemo {
                    Text("· updated \(synced.formatted(.relative(presentation: .named)))")
                }
            }
            .font(.body)
            .foregroundStyle(Theme.inkSoft)
        }
        .padding(.top, 8)
    }

    // MARK: Setup

    @ViewBuilder
    private var setupCards: some View {
        if !model.healthAsked {
            SetupCard(
                symbol: "figure.walk", color: Theme.steps, title: "Count your steps",
                message: "Connect Apple Health so your steps earn points. Until then they count as zero.",
                action: "Connect Apple Health", primary: true
            ) {
                Task { await model.connectHealth() }
            }
        }
        if !model.isDemo && !model.screenTime.isTracking {
            SetupCard(
                symbol: "iphone", color: Theme.screen, title: "Track screen time",
                message: "Without it every day counts as par, 4 hours: no bonus for putting your phone down.",
                action: "Turn on Screen Time", primary: model.healthAsked
            ) {
                Task {
                    if await model.screenTime.requestAuthorization() { showPicker = true }
                    else if let error = model.screenTime.lastError { model.alert = error }
                }
            }
        }
    }

    // MARK: Week

    private var week: some View {
        let days = model.myDays
        return VStack(alignment: .leading, spacing: 12) {
            SectionTitle(title: "Last 7 days", detail: "\(Fmt.points(days.reduce(0) { $0 + $1.score })) points")
            VStack(spacing: 14) {
                WeekBars(days: days)
                Divider().overlay(Theme.line)
                ScoreLegend()
            }
            .card(padding: 16, radius: 20)
        }
    }
}

extension AppModel {
    /// Your last 7 days: from the board, or straight from this phone before the first sync.
    var myDays: [DayStat] {
        if let me = board?.me { return me.days }
        return LocalLog.recentDays().map {
            DayStat(date: $0.date, steps: $0.steps, screenMinutes: $0.screenMinutes, score: $0.score)
        }
    }
}

// MARK: - Hero

/// Today's score on the ink card, and what it's made of.
struct ScoreHero: View {
    let days: [DayStat]
    let board: Board?

    var body: some View {
        let today = days.last ?? DayStat(date: DayKey.today, steps: 0, screenMinutes: nil, score: 0)
        let stepPoints = Score.stepPoints(today.steps)
        let screenPoints = Score.screenPoints(today.screenMinutes)

        VStack(alignment: .leading, spacing: 20) {
            HStack(alignment: .center) {
                HStack(spacing: 6) {
                    Circle().fill(Theme.yellow).frame(width: 8, height: 8)
                    Text("Today's score")
                }
                .font(.footnote.weight(.semibold))
                .foregroundStyle(Theme.onInk.opacity(0.7))
                Spacer()
                if let board, let me = board.me, board.entries.count > 1 {
                    RankChip(rank: me.rank.today, of: board.entries.count)
                }
            }

            HStack(alignment: .lastTextBaseline, spacing: 10) {
                Text(Fmt.points(today.score))
                    .font(.stamp(size: 72))
                    .foregroundStyle(today.score < 0 ? Theme.over : Theme.onInk)
                    .contentTransition(.numericText(value: Double(today.score)))
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                Text(abs(today.score) == 1 ? "point" : "points")
                    .font(.headline)
                    .foregroundStyle(Theme.onInk.opacity(0.6))
            }
            .accessibilityElement(children: .combine)

            VStack(alignment: .leading, spacing: 10) {
                MetricLine(kind: .steps, value: Fmt.steps(today.steps), points: stepPoints, onInk: true)
                StepsBar(steps: today.steps, track: Theme.onInk.opacity(0.14))
                Text(stepsNote(today.steps))
                    .font(.caption)
                    .foregroundStyle(Theme.onInk.opacity(0.55))
            }
            .accessibilityElement(children: .combine)

            VStack(alignment: .leading, spacing: 10) {
                MetricLine(kind: .screen, value: today.screenMinutes == nil ? "Not tracked" : Fmt.minutes(today.screenMinutes),
                           points: today.screenMinutes == nil ? nil : screenPoints, onInk: true)
                ScreenBar(minutes: today.screenMinutes, track: Theme.onInk.opacity(0.14), parColor: Theme.onInk)
                Text(screenNote(today.screenMinutes))
                    .font(.caption)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .overlay {
                        // Sits under the par mark in the middle of the bar.
                        Text("par 4h").font(.caption.weight(.bold))
                    }
                    .foregroundStyle(Theme.onInk.opacity(0.55))
            }
            .accessibilityElement(children: .combine)
        }
        .padding(20)
        .environment(\.colorScheme, .dark)
        .background(Theme.inkCard, in: .rect(cornerRadius: 26, style: .continuous))
        .animation(.snappy, value: today)
    }

    private func stepsNote(_ steps: Int) -> String {
        if steps >= Score.stepCap { return "Daily maximum reached: 300 points" }
        if steps >= Score.stepGoal { return "\(Fmt.steps(Score.stepGoal)) reached. Every 100 more is another point" }
        return "\(Fmt.steps(Score.stepGoal - steps)) to \(Fmt.steps(Score.stepGoal))"
    }

    private func screenNote(_ minutes: Int?) -> String {
        guard let minutes else { return "Counts as par" }
        if minutes < Score.parMinutes { return "\(Fmt.minutes(Score.parMinutes - minutes)) under" }
        if minutes == Score.parMinutes { return "Right at par" }
        return "\(Fmt.minutes(minutes - Score.parMinutes)) over"
    }
}

/// "#2 of 5", with the crown when you wear it.
struct RankChip: View {
    let rank: Int
    let of: Int

    var body: some View {
        HStack(spacing: 5) {
            Text("#\(rank)")
                .font(.footnote.weight(.heavy).monospacedDigit())
            Text("of \(of)")
                .font(.footnote.weight(.medium))
                .opacity(0.65)
        }
        .foregroundStyle(Theme.onInk)
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .background(Theme.onInk.opacity(0.12), in: .capsule)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Rank \(rank) of \(of) today")
    }
}

// MARK: - Race

/// Who to catch today, and who wears the crown this week.
struct RaceCard: View {
    let board: Board
    let me: BoardEntry

    var body: some View {
        VStack(spacing: 0) {
            todayRow
            Divider().overlay(Theme.line).padding(.leading, 70)
            weekRow
        }
        .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
    }

    private var todayRow: some View {
        let ranked = board.ranked(.today)
        let index = ranked.firstIndex { $0.isMe } ?? 0
        let mine = me.today.score

        if index == 0, let next = ranked.dropFirst().first {
            let lead = mine - next.today.score
            return row(avatar: AnyView(AvatarView(emoji: me.avatar, color: me.color, size: 42)),
                       title: lead == 0 ? "Tied for first today" : "You're first today",
                       detail: lead == 0 ? "With \(next.name). Another 100 steps breaks the tie."
                                         : "\(lead) \(lead == 1 ? "point" : "points") ahead of \(next.name). Keep moving.")
        }
        let target = ranked[max(index - 1, 0)]
        let gap = target.today.score - mine
        let steps = Score.stepsToGain(gap + 1, from: me.today.steps)
        let detail = if let steps {
            "Walk \(Fmt.steps(Self.roundUp(steps))) more steps to pass \(target.name)."
        } else {
            "Steps are maxed out today: every 3 minutes off your phone counts."
        }
        return row(avatar: AnyView(AvatarView(emoji: target.avatar, color: target.color, size: 42, crowned: target.crowned)),
                   title: gap == 0 ? "Tied with \(target.name) today" : "\(target.name) is \(gap) \(gap == 1 ? "point" : "points") ahead",
                   detail: detail)
    }

    private var weekRow: some View {
        let ranked = board.ranked(.week)
        let leader = ranked.first ?? me
        let friends = board.entries.count - 1
        let (title, detail): (String, String) = if me.crowned {
            ("You wear the crown", "You lead all \(friends) \(friends == 1 ? "friend" : "friends") over the last 7 days.")
        } else if leader.isMe || leader.week.score == me.week.score {
            ("Tied for the crown", "Pull ahead over the next days to wear it.")
        } else {
            ("\(leader.name) leads the week", "\(leader.week.score - me.week.score) points ahead of you over 7 days.")
        }
        return row(avatar: AnyView(CrownBadge(size: 42)), title: title, detail: detail)
    }

    private func row(avatar: AnyView, title: String, detail: String) -> some View {
        HStack(spacing: 14) {
            avatar
                .frame(width: 42)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Theme.ink)
                Text(detail)
                    .font(.footnote)
                    .foregroundStyle(Theme.inkSoft)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 14)
        .accessibilityElement(children: .combine)
    }

    /// 2,830 → 2,900: a number to aim for, not a calculation.
    static func roundUp(_ steps: Int) -> Int {
        steps <= 100 ? steps : ((steps + 99) / 100) * 100
    }
}

struct InviteNudge: View {
    let action: () -> Void

    var body: some View {
        HStack(spacing: 14) {
            ZStack {
                AvatarView(emoji: "🐢", color: 3, size: 34).offset(x: -9, y: -6)
                AvatarView(emoji: "🐙", color: 5, size: 34).offset(x: 9, y: 7)
            }
            .frame(width: 48, height: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text("Better with friends")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Theme.ink)
                Text("Invite someone to race for the crown.")
                    .font(.footnote)
                    .foregroundStyle(Theme.inkSoft)
            }
            Spacer(minLength: 0)
            Button("Invite", action: action)
                .font(.subheadline.weight(.bold))
                .foregroundStyle(Theme.ink)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(Theme.sunken, in: .capsule)
                .buttonStyle(.plain)
        }
        .card(padding: 14, radius: 20)
    }
}

struct SetupCard: View {
    let symbol: String
    let color: Color
    let title: String
    let message: String
    let action: String
    var primary = false
    let perform: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 14) {
                Image(systemName: symbol)
                    .font(.title3.weight(.bold))
                    .foregroundStyle(color)
                    .frame(width: 44, height: 44)
                    .background(color.opacity(0.14), in: .circle)
                VStack(alignment: .leading, spacing: 3) {
                    Text(title)
                        .font(.stamp(.headline, .heavy))
                        .foregroundStyle(Theme.ink)
                    Text(message)
                        .font(.subheadline)
                        .foregroundStyle(Theme.inkSoft)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            if primary {
                Button(action, action: perform).buttonStyle(.plate)
            } else {
                Button(action, action: perform).buttonStyle(.sunken)
            }
        }
        .card(padding: 18, radius: 22)
    }
}

struct ScoreLegend: View {
    var body: some View {
        HStack(spacing: 14) {
            item(Theme.steps, "Steps")
            item(Theme.screen, "Under par")
            item(Theme.over, "Over par")
        }
        .font(.caption.weight(.medium))
        .foregroundStyle(Theme.inkSoft)
        .frame(maxWidth: .infinity)
    }

    private func item(_ color: Color, _ title: String) -> some View {
        HStack(spacing: 5) {
            RoundedRectangle(cornerRadius: 2).fill(color).frame(width: 10, height: 6)
            Text(title)
        }
    }
}

#Preview {
    TodayView()
        .environment(AppModel())
}
