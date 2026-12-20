//
//  APIClient.swift
//  Screen And Steps
//
//  Talks to the server at screenandsteps.bene.dev.
//

import Foundation

nonisolated enum APIError: LocalizedError, Equatable {
    /// The session ended (401). The app signs out.
    case signedOut
    /// The server said no, with a message written for people.
    case server(status: Int, message: String, code: String?)
    case offline
    case invalidResponse

    var errorDescription: String? {
        switch self {
        case .signedOut: "Your session has ended. Sign in again."
        case let .server(_, message, _): message
        case .offline: "Can't reach the server. Check your connection and try again."
        case .invalidResponse: "The server sent something unexpected. Try again in a moment."
        }
    }

    var code: String? {
        if case let .server(_, _, code) = self { code } else { nil }
    }
}

nonisolated struct APIClient: Sendable {
    static let productionURL = URL(string: "https://screenandsteps.bene.dev")!
    private static let baseURLKey = "apiBaseURL"

    /// The production server, unless a debug build was launched with `-apiBaseURL http://…`.
    static var baseURL: URL {
        #if DEBUG
        if let value = UserDefaults.standard.string(forKey: baseURLKey) ?? AppGroup.defaults.string(forKey: baseURLKey),
           let url = URL(string: value), url.scheme?.hasPrefix("http") == true {
            return url
        }
        #endif
        return productionURL
    }

    /// Debug builds pass a launch-argument server on to the extensions.
    static func shareBaseURLWithExtensions() {
        #if DEBUG
        AppGroup.defaults.set(UserDefaults.standard.string(forKey: baseURLKey), forKey: baseURLKey)
        #endif
    }

    static func inviteURL(code: String) -> URL {
        baseURL.appending(path: "add/\(code)")
    }

    var token: String?
    var baseURL: URL = APIClient.baseURL
    var timeout: TimeInterval = 20

    static var signedIn: APIClient? {
        SessionStore.token.map { APIClient(token: $0) }
    }

    // MARK: Endpoints

    func signInWithApple(identityToken: String, nonce: String, name: String?) async throws -> AuthResponse {
        struct Body: Encodable { var identityToken, nonce: String; var name: String?; var timezone: String }
        return try await send("POST", "api/auth/apple", Body(identityToken: identityToken, nonce: nonce, name: name,
                                                             timezone: TimeZone.current.identifier))
    }

    /// Emails a sign-in code. Answers with the address as the server spells it.
    func sendEmailCode(to email: String) async throws -> String {
        struct Body: Encodable { var email: String }
        struct Response: Decodable { var email: String }
        return try await (send("POST", "api/auth/email/start", Body(email: email)) as Response).email
    }

    func signInWithEmail(_ email: String, code: String) async throws -> AuthResponse {
        struct Body: Encodable { var email, code, timezone: String }
        return try await send("POST", "api/auth/email/verify",
                              Body(email: email, code: code, timezone: TimeZone.current.identifier))
    }

    func devSignIn(name: String) async throws -> AuthResponse {
        struct Body: Encodable { var name, timezone: String }
        return try await send("POST", "api/auth/dev", Body(name: name, timezone: TimeZone.current.identifier))
    }

    func signOut() async throws {
        try await sendEmpty("POST", "api/auth/logout")
    }

    func profile() async throws -> Profile {
        try await (send("GET", "api/me") as ProfileResponse).profile
    }

    func updateProfile(name: String? = nil, avatar: String? = nil, color: Int? = nil) async throws -> Profile {
        struct Body: Encodable { var name, avatar: String?; var color: Int? }
        return try await (send("PATCH", "api/me", Body(name: name, avatar: avatar, color: color)) as ProfileResponse).profile
    }

    func resetFriendCode() async throws -> Profile {
        try await (send("POST", "api/me/code") as ProfileResponse).profile
    }

    func deleteAccount() async throws {
        try await sendEmpty("DELETE", "api/me")
    }

    func board() async throws -> Board {
        try await send("GET", "api/board")
    }

    /// Uploads recent days; answers with the fresh board.
    func upload(_ days: [DayRecord], scope: ScreenScope) async throws -> Board {
        try await send("PUT", "api/days", DaysUpload(timezone: TimeZone.current.identifier, screenScope: scope, days: days))
    }

    func lookUp(code: String) async throws -> CodeOwner {
        var components = URLComponents()
        components.path = "api/friends/lookup"
        components.queryItems = [URLQueryItem(name: "code", value: code)]
        return try await send("GET", components.string ?? "api/friends/lookup")
    }

    func addFriend(code: String) async throws -> AddFriendResponse {
        struct Body: Encodable { var code: String }
        return try await send("POST", "api/friends", Body(code: code))
    }

    func removeFriend(id: String) async throws -> Board {
        try await send("DELETE", "api/friends/\(id)")
    }

    // MARK: Transport

    private struct Empty: Encodable {}

    private func send<Response: Decodable>(_ method: String, _ path: String) async throws -> Response {
        try await send(method, path, Optional<Empty>.none)
    }

    private func send<Response: Decodable, Body: Encodable>(_ method: String, _ path: String, _ body: Body?) async throws -> Response {
        let data = try await perform(method, path, body)
        do {
            return try JSONCoding.decoder.decode(Response.self, from: data)
        } catch {
            throw APIError.invalidResponse
        }
    }

    private func sendEmpty(_ method: String, _ path: String) async throws {
        _ = try await perform(method, path, Optional<Empty>.none)
    }

    private func perform<Body: Encodable>(_ method: String, _ path: String, _ body: Body?) async throws -> Data {
        guard let url = URL(string: path, relativeTo: baseURL) else { throw APIError.invalidResponse }
        var request = URLRequest(url: url, timeoutInterval: timeout)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONCoding.encoder.encode(body)
        }

        let data: Data, response: URLResponse
        do {
            (data, response) = try await URLSession.shared.data(for: request)
        } catch {
            throw APIError.offline
        }
        guard let http = response as? HTTPURLResponse else { throw APIError.invalidResponse }
        switch http.statusCode {
        case 200..<300:
            return data
        case 401:
            throw APIError.signedOut
        default:
            let body = try? JSONDecoder().decode(ServerError.self, from: data)
            throw APIError.server(status: http.statusCode,
                                  message: body?.message ?? "Something went wrong on the server (\(http.statusCode)).",
                                  code: body?.data?.code)
        }
    }
}

/// The server's error body: `{ "message": "…", "data": { "code": "…" } }`.
private nonisolated struct ServerError: Decodable {
    struct Details: Decodable { var code: String? }
    var message: String?
    var data: Details?
}

nonisolated enum JSONCoding {
    static let decoder: JSONDecoder = {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .custom { decoder in
            let string = try decoder.singleValueContainer().decode(String.self)
            if let date = try? Date(string, strategy: .iso8601.year().month().day().time(includingFractionalSeconds: true)) {
                return date
            }
            if let date = try? Date(string, strategy: .iso8601) { return date }
            throw DecodingError.dataCorrupted(.init(codingPath: decoder.codingPath, debugDescription: "Bad date \(string)"))
        }
        return decoder
    }()

    static let encoder: JSONEncoder = {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        encoder.outputFormatting = .sortedKeys
        return encoder
    }()
}
