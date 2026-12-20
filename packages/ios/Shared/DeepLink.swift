//
//  DeepLink.swift
//  Screen And Steps
//
//  `screenandsteps://today`, `…://board`, `…://friends`, and friend invites, either
//  `screenandsteps://add/K7P2QX` or `https://screenandsteps.bene.dev/add/K7P2QX`.
//

import Foundation

nonisolated enum DeepLink: Equatable {
    case today
    case board
    case friends
    case add(code: String)

    static let scheme = "screenandsteps"

    var url: URL {
        switch self {
        case .today: URL(string: "\(Self.scheme)://today")!
        case .board: URL(string: "\(Self.scheme)://board")!
        case .friends: URL(string: "\(Self.scheme)://friends")!
        case let .add(code): URL(string: "\(Self.scheme)://add/\(code)")!
        }
    }

    init?(url: URL) {
        let parts: [String]
        if url.scheme == Self.scheme {
            parts = [url.host() ?? ""] + url.pathComponents.filter { $0 != "/" }
        } else if url.scheme == "https" {
            parts = url.pathComponents.filter { $0 != "/" }
        } else {
            return nil
        }
        switch parts.first {
        case "today": self = .today
        case "board": self = .board
        case "friends": self = .friends
        case "add":
            guard parts.count > 1, let code = FriendCode.normalize(parts[1]) else { return nil }
            self = .add(code: code)
        default: return nil
        }
    }
}

nonisolated enum FriendCode {
    /// No 0/O or 1/I, same as the server.
    static let alphabet = Set("ABCDEFGHJKLMNPQRSTUVWXYZ23456789")
    static let length = 6

    /// "k7p-2qx", "K7P 2QX" or an invite link → "K7P2QX". Nil if it can't be a code.
    static func normalize(_ input: String) -> String? {
        var text = input
        if let range = text.range(of: "/add/") { text = String(text[range.upperBound...]) }
        let code = text.uppercased().filter { !$0.isWhitespace && $0 != "-" }
        return code.count == length && code.allSatisfy(alphabet.contains) ? code : nil
    }

    /// Keeps only characters a code can have, up to 6, while typing.
    static func sanitize(_ input: String) -> String {
        if let code = normalize(input) { return code }
        return String(input.uppercased().filter(alphabet.contains).prefix(length))
    }
}
