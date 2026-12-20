//
//  Provider.swift
//  ScreenAndStepsWidgets
//
//  Every widget shows the same board, for today or the last 7 days. Before drawing, a
//  widget reads Health and syncs (at most every 10 minutes), so it stays current even when
//  the app hasn't been opened.
//

import AppIntents
import SwiftUI
import WidgetKit

extension Period: AppEnum {
    static var typeDisplayRepresentation: TypeDisplayRepresentation { "Period" }
    static var caseDisplayRepresentations: [Period: DisplayRepresentation] {
        [.today: "Today", .week: "Last 7 days"]
    }
}

struct PeriodIntent: WidgetConfigurationIntent {
    static let title: LocalizedStringResource = "Period"
    static let description = IntentDescription("Show today's points or the last 7 days.")

    @Parameter(title: "Period", default: .today)
    var period: Period

    init() {}

    init(period: Period) {
        self.period = period
    }
}

struct BoardWidgetEntry: TimelineEntry {
    let date: Date
    let period: Period
    /// Nil before the first sync.
    let board: Board?
    let signedIn: Bool

    var me: BoardEntry? { board?.me }
    var hasFriends: Bool { (board?.entries.count ?? 0) > 1 }

    static func sample(_ period: Period = .today) -> BoardWidgetEntry {
        BoardWidgetEntry(date: .now, period: period, board: SampleData.board(), signedIn: true)
    }
}

struct BoardProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> BoardWidgetEntry {
        .sample()
    }

    func snapshot(for configuration: PeriodIntent, in context: Context) async -> BoardWidgetEntry {
        // The widget gallery shows friends racing until there's a real board to show.
        if context.isPreview, BoardCache.load() == nil { return .sample(configuration.period) }
        return entry(configuration.period)
    }

    func timeline(for configuration: PeriodIntent, in context: Context) async -> Timeline<BoardWidgetEntry> {
        if SessionStore.token != nil {
            // Fails quietly while the phone is locked (Health is encrypted then) or offline.
            await HealthReader.refreshLog()
            _ = await Sync.runQuietly(minimumInterval: 10 * 60, timeout: 10)
        }
        let now = Date.now
        let midnight = Calendar.current.nextDate(after: now, matching: DateComponents(hour: 0, minute: 0), matchingPolicy: .nextTime) ?? now
        let next = min(now.addingTimeInterval(20 * 60), midnight.addingTimeInterval(60))
        return Timeline(entries: [entry(configuration.period)], policy: .after(next))
    }

    private func entry(_ period: Period) -> BoardWidgetEntry {
        let board = BoardCache.load().map { $0.rolledOver().mergingLocal(LocalLog.recentDays()) }
        return BoardWidgetEntry(date: .now, period: period, board: board, signedIn: SessionStore.token != nil)
    }
}
