//
//  Background.swift
//  Screen And Steps
//
//  Keeping the leaderboard current while the app is closed: Health wakes the app when
//  steps change (at most hourly), and a background refresh runs every so often.
//

import BackgroundTasks
import Foundation
import HealthKit
import WidgetKit

nonisolated enum Background {
    static let refreshTask = "dev.bene.Screen-And-Steps.refresh"

    /// Health reading, upload, and a widget redraw. Shared by every background path.
    static func sync() async {
        guard SessionStore.token != nil else { return }
        await HealthReader.refreshLog()
        if await Sync.runQuietly(minimumInterval: 5 * 60, timeout: 20) != nil {
            WidgetCenter.shared.reloadAllTimelines()
        }
    }

    /// Asks for another background refresh in about half an hour.
    static func scheduleRefresh() {
        let request = BGAppRefreshTaskRequest(identifier: refreshTask)
        request.earliestBeginDate = Date.now.addingTimeInterval(30 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Lets Health wake the app when new steps arrive. Must run on every launch, after access was asked.
    static func observeSteps() {
        guard HealthReader.isAvailable else { return }
        let query = HKObserverQuery(sampleType: HealthReader.stepType, predicate: nil) { _, completion, error in
            guard error == nil else { completion(); return }
            Task {
                await sync()
                completion()
            }
        }
        HealthReader.store.execute(query)
        HealthReader.store.enableBackgroundDelivery(for: HealthReader.stepType, frequency: .hourly) { _, _ in }
    }

    static func requestHealthAccess() async -> Bool {
        guard HealthReader.isAvailable else { return false }
        do {
            try await HealthReader.store.requestAuthorization(toShare: [], read: [HealthReader.stepType])
            observeSteps()
            return true
        } catch {
            return false
        }
    }
}
