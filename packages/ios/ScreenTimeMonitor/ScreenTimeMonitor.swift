//
//  ScreenTimeMonitor.swift
//  ScreenTimeMonitor
//
//  Runs in its own small process whenever the chosen apps pass another threshold
//  (5, 10, 15 … minutes today). It writes the minutes down for the app and the widgets,
//  and now and then uploads them so friends see the change without the app being opened.
//

import DeviceActivity
import Foundation
import WidgetKit

final class ScreenTimeMonitor: DeviceActivityMonitor {
    private static let lastRefreshKey = "monitor.lastRefresh"

    override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        // A new day: tracked, under 5 minutes so far.
        LocalLog.recordScreenMinutes(0, for: DayKey.today)
    }

    override func eventDidReachThreshold(_ event: DeviceActivityEvent.Name, activity: DeviceActivityName) {
        super.eventDidReachThreshold(event, activity: activity)
        guard let minutes = ScreenTimeThresholds.minutes(fromEventName: event.rawValue) else { return }

        // iOS sometimes reports thresholds early in a burst. More screen time than minutes since
        // midnight can't be real, so those are dropped.
        let now = Date.now
        let sinceMidnight = Int(now.timeIntervalSince(Calendar.current.startOfDay(for: now)) / 60)
        guard minutes <= sinceMidnight + 1 else { return }

        LocalLog.recordScreenMinutes(minutes, for: DayKey.string(for: now))
        refreshIfDue(now: now)
    }

    /// Uploads at most every 15 minutes, and redraws the widgets.
    private func refreshIfDue(now: Date) {
        let defaults = AppGroup.defaults
        if let last = defaults.object(forKey: Self.lastRefreshKey) as? Date, now.timeIntervalSince(last) < 15 * 60 { return }
        defaults.set(now, forKey: Self.lastRefreshKey)

        // The extension may be suspended once this returns, so wait (briefly) for the upload.
        let done = DispatchSemaphore(value: 0)
        Task.detached {
            _ = await Sync.runQuietly(minimumInterval: 5 * 60, timeout: 8)
            done.signal()
        }
        _ = done.wait(timeout: .now() + 9)
        WidgetCenter.shared.reloadAllTimelines()
    }
}
