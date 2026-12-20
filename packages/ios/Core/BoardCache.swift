//
//  BoardCache.swift
//  Screen And Steps
//
//  The last leaderboard, saved where the widgets can read it, and the one sync routine
//  the app, the widgets and the monitor all use.
//

import Foundation

nonisolated enum BoardCache {
    private static var fileURL: URL? {
        AppGroup.containerURL?.appending(path: "board.json")
    }

    static func load() -> Board? {
        guard let url = fileURL, let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONCoding.decoder.decode(Board.self, from: data)
    }

    static func save(_ board: Board) {
        guard let url = fileURL, let data = try? JSONCoding.encoder.encode(board) else { return }
        try? data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    static func clear() {
        guard let url = fileURL else { return }
        try? FileManager.default.removeItem(at: url)
    }
}

nonisolated enum Sync {
    private static let lastUploadKey = "sync.lastUpload"

    static var lastUpload: Date? {
        AppGroup.defaults.object(forKey: lastUploadKey) as? Date
    }

    /// Uploads the last week from the local log, caches the board that comes back, and returns it.
    @discardableResult
    static func run(timeout: TimeInterval = 20) async throws -> Board {
        guard var client = APIClient.signedIn else { throw APIError.signedOut }
        client.timeout = timeout
        let board = try await client.upload(LocalLog.recentDays(), scope: LocalLog.screenScope)
        BoardCache.save(board)
        AppGroup.defaults.set(Date.now, forKey: lastUploadKey)
        return board
    }

    /// For the widgets and the monitor: sync unless it happened within `minimumInterval`, and never throw.
    static func runQuietly(minimumInterval: TimeInterval, timeout: TimeInterval) async -> Board? {
        if let last = lastUpload, Date.now.timeIntervalSince(last) < minimumInterval { return nil }
        return try? await run(timeout: timeout)
    }
}
