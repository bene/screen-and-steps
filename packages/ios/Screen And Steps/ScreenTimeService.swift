//
//  ScreenTimeService.swift
//  Screen And Steps
//
//  Screen Time permission, which apps count, and the daily schedule the monitor extension
//  runs on. Apple never tells the app what you used: the monitor is only told each time
//  the chosen apps pass another threshold (5, 10, 15 … minutes), and that's what we score.
//

import DeviceActivity
import FamilyControls
import Foundation
import Observation

@Observable
final class ScreenTimeService {
    enum Status: Equatable {
        case notDetermined, denied, approved
    }

    private(set) var status: Status = .notDetermined
    private(set) var selection = FamilyActivitySelection()
    var lastError: String?

    private static let selectionKey = "screenTime.selection"
    private let activity = DeviceActivityName(ScreenTimeThresholds.activityName)

    init() {
        if let data = AppGroup.defaults.data(forKey: Self.selectionKey),
           let saved = try? JSONDecoder().decode(FamilyActivitySelection.self, from: data) {
            selection = saved
        }
        refreshStatus()
    }

    var hasSelection: Bool {
        !selection.applicationTokens.isEmpty || !selection.categoryTokens.isEmpty || !selection.webDomainTokens.isEmpty
    }

    var isTracking: Bool { status == .approved && hasSelection }

    /// "All" when nearly every category is chosen (the picker has about a dozen), so friends
    /// can see whose screen time counts everything.
    var scope: ScreenScope {
        guard isTracking else { return .off }
        return selection.categoryTokens.count >= 10 ? .all : .some
    }

    /// "All apps", "3 apps and 2 categories"
    var selectionSummary: String {
        guard hasSelection else { return "No apps chosen" }
        if scope == .all { return "All apps and categories" }
        var parts: [String] = []
        let apps = selection.applicationTokens.count, categories = selection.categoryTokens.count
        let sites = selection.webDomainTokens.count
        if categories > 0 { parts.append("\(categories) \(categories == 1 ? "category" : "categories")") }
        if apps > 0 { parts.append("\(apps) \(apps == 1 ? "app" : "apps")") }
        if sites > 0 { parts.append("\(sites) \(sites == 1 ? "website" : "websites")") }
        return parts.formatted(.list(type: .and))
    }

    func refreshStatus() {
        status = switch AuthorizationCenter.shared.authorizationStatus {
        case .approved: .approved
        case .denied: .denied
        default: .notDetermined
        }
        LocalLog.screenScope = scope
    }

    /// Asks with Face ID or the passcode. Tracks only this phone, for this person.
    @discardableResult
    func requestAuthorization() async -> Bool {
        lastError = nil
        do {
            try await AuthorizationCenter.shared.requestAuthorization(for: .individual)
        } catch {
            lastError = Self.describe(error)
        }
        refreshStatus()
        return status == .approved
    }

    func choose(_ newSelection: FamilyActivitySelection) {
        selection = newSelection
        if let data = try? JSONEncoder().encode(newSelection) {
            AppGroup.defaults.set(data, forKey: Self.selectionKey)
        }
        startMonitoring()
    }

    /// (Re)starts the daily schedule. Safe to call on every launch.
    func startMonitoring() {
        let center = DeviceActivityCenter()
        center.stopMonitoring([activity])
        LocalLog.screenScope = scope
        guard isTracking else { return }

        let schedule = DeviceActivitySchedule(
            intervalStart: DateComponents(hour: 0, minute: 0),
            intervalEnd: DateComponents(hour: 23, minute: 59, second: 59),
            repeats: true
        )
        var events: [DeviceActivityEvent.Name: DeviceActivityEvent] = [:]
        for minutes in ScreenTimeThresholds.minutes {
            events[DeviceActivityEvent.Name(ScreenTimeThresholds.eventName(minutes))] = DeviceActivityEvent(
                applications: selection.applicationTokens,
                categories: selection.categoryTokens,
                webDomains: selection.webDomainTokens,
                threshold: DateComponents(hour: minutes / 60, minute: minutes % 60),
                // Count what happened before monitoring started today too.
                includesPastActivity: true
            )
        }
        do {
            try center.startMonitoring(activity, during: schedule, events: events)
            // Tracking starts today: until the first threshold, today is "under 5 minutes".
            LocalLog.recordScreenMinutes(0, for: DayKey.today)
            lastError = nil
        } catch {
            lastError = Self.describe(error)
        }
    }

    func stopMonitoring() {
        DeviceActivityCenter().stopMonitoring([activity])
        selection = FamilyActivitySelection()
        AppGroup.defaults.removeObject(forKey: Self.selectionKey)
        LocalLog.screenScope = .off
    }

    private static func describe(_ error: Error) -> String {
        #if targetEnvironment(simulator)
        return "Screen Time isn't available in the Simulator. Try it on an iPhone."
        #else
        return "Screen Time couldn't be turned on (\(error.localizedDescription)). You can try again in Settings."
        #endif
    }
}
