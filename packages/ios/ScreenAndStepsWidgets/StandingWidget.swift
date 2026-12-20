//
//  StandingWidget.swift
//  ScreenAndStepsWidgets
//
//  Your score and place at a glance: small on the Home Screen, and all three Lock Screen shapes.
//

import SwiftUI
import WidgetKit

struct StandingWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "Standing", intent: PeriodIntent.self, provider: BoardProvider()) { entry in
            StandingView(entry: entry)
        }
        .configurationDisplayName("Your standing")
        .description("Your points and place among friends, with the crown when you lead.")
        .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

struct StandingView: View {
    @Environment(\.widgetFamily) private var family
    let entry: BoardWidgetEntry

    var body: some View {
        Group {
            switch family {
            case .accessoryCircular: circular
            case .accessoryRectangular: rectangular
            case .accessoryInline: inline
            default: small
            }
        }
        .widgetURL(DeepLink.today.url)
        .containerBackground(for: .widget) {
            if family == .systemSmall { Theme.surface } else { Color.clear }
        }
    }

    private var totals: Totals {
        entry.me?.totals(entry.period) ?? Totals(score: 0, steps: 0, screenMinutes: nil)
    }

    private var rank: Int { entry.me?.rank(entry.period) ?? 1 }
    private var crowned: Bool { entry.me?.crowned ?? false }
    private var count: Int { entry.board?.entries.count ?? 1 }
    private var periodLabel: String { entry.period == .today ? "today" : "in 7 days" }

    // MARK: Home Screen

    @ViewBuilder
    private var small: some View {
        if !entry.signedIn {
            WidgetNote(title: "Not signed in", message: "Open Screen & Steps to join the race.")
        } else {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 6) {
                    if let me = entry.me {
                        AvatarView(emoji: me.avatar, color: me.color, size: 26)
                    }
                    if entry.hasFriends {
                        Text("#\(rank)")
                            .font(.stamp(.subheadline, .heavy))
                            .foregroundStyle(Theme.ink)
                        + Text(" of \(count)")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(Theme.inkSoft)
                    }
                    Spacer(minLength: 0)
                    if crowned {
                        CrownBadge(size: 24)
                            .widgetAccentable()
                    }
                }
                Spacer(minLength: 4)
                Text(Fmt.points(totals.score))
                    .font(.stamp(size: 40))
                    .foregroundStyle(totals.score < 0 ? Theme.down : Theme.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .widgetAccentable()
                Text("points \(periodLabel)")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(Theme.inkSoft)
                Spacer(minLength: 6)
                VStack(alignment: .leading, spacing: 3) {
                    metric(Theme.steps, Fmt.compactSteps(totals.steps), "steps")
                    metric(Theme.screen, totals.screenMinutes == nil ? "–" : Fmt.minutes(totals.screenMinutes), "screen")
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
    }

    private func metric(_ color: Color, _ value: String, _ label: String) -> some View {
        HStack(spacing: 5) {
            RoundedRectangle(cornerRadius: 1.5).fill(color).frame(width: 3, height: 10)
            Text(value)
                .font(.caption.weight(.bold).monospacedDigit())
                .foregroundStyle(Theme.ink)
            Text(label)
                .font(.caption2)
                .foregroundStyle(Theme.inkSoft)
        }
        .lineLimit(1)
    }

    // MARK: Lock Screen

    private var circular: some View {
        ZStack {
            AccessoryWidgetBackground()
            VStack(spacing: -1) {
                Image(systemName: crowned ? "crown.fill" : "trophy.fill")
                    .font(.system(size: 11, weight: .bold))
                    .widgetAccentable()
                Text(entry.hasFriends ? "#\(rank)" : Fmt.points(totals.score))
                    .font(.system(size: 20, weight: .heavy).width(.expanded))
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                if entry.hasFriends {
                    Text(Fmt.points(totals.score))
                        .font(.system(size: 10, weight: .semibold).monospacedDigit())
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }
            }
            .padding(4)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(entry.hasFriends ? "Rank \(rank) of \(count), \(totals.score) points" : "\(totals.score) points")
    }

    private var rectangular: some View {
        VStack(alignment: .leading, spacing: 1) {
            HStack(spacing: 4) {
                Image(systemName: crowned ? "crown.fill" : "figure.walk")
                    .widgetAccentable()
                Text(entry.hasFriends ? "#\(rank) of \(count) · \(Fmt.points(totals.score))" : "\(Fmt.points(totals.score)) points")
                    .font(.headline.width(.expanded))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            Text("\(Fmt.steps(totals.steps)) steps")
                .font(.caption)
                .lineLimit(1)
            Text(totals.screenMinutes == nil ? "Screen time not tracked" : "\(Fmt.minutes(totals.screenMinutes)) on screen")
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var inline: some View {
        Label(entry.hasFriends ? "#\(rank) · \(Fmt.points(totals.score)) pts \(periodLabel)" : "\(Fmt.points(totals.score)) pts \(periodLabel)",
              systemImage: crowned ? "crown.fill" : "figure.walk")
    }
}

/// For a widget with nothing to show: what's missing and how to get it.
struct WidgetNote: View {
    let title: String
    let message: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            BrandStripe(height: 6).frame(width: 54)
            Spacer(minLength: 8)
            Text(title)
                .font(.stamp(.footnote, .heavy))
                .foregroundStyle(Theme.ink)
            Text(message)
                .font(.caption)
                .foregroundStyle(Theme.inkSoft)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}

#Preview(as: .systemSmall) {
    StandingWidget()
} timeline: {
    BoardWidgetEntry.sample(.today)
    BoardWidgetEntry.sample(.week)
}

#Preview(as: .accessoryRectangular) {
    StandingWidget()
} timeline: {
    BoardWidgetEntry.sample(.week)
}
