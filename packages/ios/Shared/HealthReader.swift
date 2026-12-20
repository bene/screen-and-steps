//
//  HealthReader.swift
//  Screen And Steps
//
//  Daily step counts from Apple Health. Health merges iPhone and Apple Watch, so a step
//  is counted once however many devices saw it.
//

import Foundation
import HealthKit

nonisolated enum HealthReader {
    static let store = HKHealthStore()
    static let stepType = HKQuantityType(.stepCount)

    static var isAvailable: Bool { HKHealthStore.isHealthDataAvailable() }

    /// Whether the permission sheet has been shown. (Health never says if reading was allowed.)
    static func hasAsked() async -> Bool {
        guard isAvailable else { return false }
        let status = try? await store.statusForAuthorizationRequest(toShare: [], read: [stepType])
        return status == .unnecessary
    }

    /// Steps per day for the last `days` days, keyed `yyyy-MM-dd`.
    static func dailySteps(days: Int, now: Date = .now) async throws -> [String: Int] {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: now)
        guard let start = calendar.date(byAdding: .day, value: -(days - 1), to: today) else { return [:] }
        let predicate = HKQuery.predicateForSamples(withStart: start, end: nil)
        let query = HKStatisticsCollectionQueryDescriptor(
            predicate: HKSamplePredicate.quantitySample(type: stepType, predicate: predicate),
            options: .cumulativeSum,
            anchorDate: today,
            intervalComponents: DateComponents(day: 1)
        )
        let collection = try await query.result(for: store)
        var result: [String: Int] = [:]
        collection.enumerateStatistics(from: start, to: now) { statistics, _ in
            let steps = statistics.sumQuantity()?.doubleValue(for: .count()) ?? 0
            result[DayKey.string(for: statistics.startDate)] = Int(steps.rounded())
        }
        return result
    }

    /// Reads recent days into the local log. False when Health can't be read (no access, or locked).
    @discardableResult
    static func refreshLog(days: Int = Score.weekDays) async -> Bool {
        guard isAvailable, let steps = try? await dailySteps(days: days) else { return false }
        LocalLog.recordSteps(steps)
        return true
    }
}
