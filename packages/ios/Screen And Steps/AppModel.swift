//
//  AppModel.swift
//  Screen And Steps
//
//  The signed-in person, their leaderboard, and everything that changes either.
//

import AuthenticationServices
import CryptoKit
import Foundation
import Observation
import SwiftUI
import WidgetKit

enum AppTab: Hashable {
    case today, board, friends
}

enum OnboardingStep: Int, Comparable, CaseIterable {
    case welcome, profile, health, screenTime, friends

    static func < (a: Self, b: Self) -> Bool { a.rawValue < b.rawValue }
}

/// A code waiting to be confirmed in the add-friend sheet.
struct PendingInvite: Identifiable, Equatable {
    let code: String
    var id: String { code }
}

@Observable
final class AppModel {
    enum Stage: Equatable {
        case onboarding, ready
    }

    private(set) var stage: Stage
    private(set) var profile: Profile?
    private(set) var board: Board?
    private(set) var isRefreshing = false
    /// Set when the last sync failed; cleared by the next one that works.
    private(set) var syncError: String?
    private(set) var healthAsked = false

    var onboardingStep: OnboardingStep {
        didSet { UserDefaults.standard.set(onboardingStep.rawValue, forKey: Keys.onboardingStep) }
    }
    var tab: AppTab = .today
    var invite: PendingInvite?
    /// Errors from actions the person took, shown as an alert.
    var alert: String?

    let screenTime = ScreenTimeService()
    let isDemo: Bool

    private var appleNonce: String?

    private enum Keys {
        static let profile = "profile"
        static let onboardingStep = "onboardingStep"
        static let onboardingDone = "onboardingDone"
    }

    init() {
        isDemo = DebugLaunch.isDemo
        let savedStep = OnboardingStep(rawValue: UserDefaults.standard.integer(forKey: Keys.onboardingStep)) ?? .welcome
        if isDemo {
            profile = SampleData.profile
            board = SampleData.board()
            healthAsked = true
            onboardingStep = DebugLaunch.onboardingStep ?? .welcome
            stage = DebugLaunch.onboardingStep == nil ? .ready : .onboarding
            tab = DebugLaunch.initialTab
            return
        }

        APIClient.shareBaseURLWithExtensions()
        #if DEBUG
        // `-devToken <token>`: sign in as an account made with curl against a dev server.
        if let token = DebugLaunch.devToken {
            SessionStore.token = token
            UserDefaults.standard.set(true, forKey: Keys.onboardingDone)
            profile = nil
            board = nil
            onboardingStep = .friends
            stage = .ready
            tab = DebugLaunch.initialTab
            return
        }
        #endif
        let savedProfile = AppGroup.defaults.data(forKey: Keys.profile).flatMap { try? JSONDecoder().decode(Profile.self, from: $0) }
        profile = savedProfile
        board = BoardCache.load()?.rolledOver().mergingLocal(LocalLog.recentDays())
        let signedIn = SessionStore.token != nil && savedProfile != nil
        let done = UserDefaults.standard.bool(forKey: Keys.onboardingDone)
        onboardingStep = signedIn ? max(savedStep, .profile) : .welcome
        stage = signedIn && done ? .ready : .onboarding

        if signedIn {
            screenTime.startMonitoring()
        }
        Task { await checkHealth() }
    }

    var me: BoardEntry? { board?.me }
    var friends: [BoardEntry] { board?.friends ?? [] }

    // MARK: - Sign in

    func prepare(_ request: ASAuthorizationAppleIDRequest) {
        let nonce = Self.randomNonce()
        appleNonce = nonce
        request.requestedScopes = [.fullName]
        request.nonce = SHA256.hash(data: Data(nonce.utf8)).map { String(format: "%02x", $0) }.joined()
    }

    func completeSignIn(_ result: Result<ASAuthorization, Error>) async {
        switch result {
        case let .failure(error):
            if (error as? ASAuthorizationError)?.code == .canceled { return }
            alert = "Sign in with Apple didn't finish. \(error.localizedDescription)"
        case let .success(authorization):
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
                  let tokenData = credential.identityToken,
                  let token = String(data: tokenData, encoding: .utf8),
                  let nonce = appleNonce else {
                alert = "Apple didn't send a sign-in token. Try again."
                return
            }
            let name = credential.fullName.flatMap { PersonNameComponentsFormatter.localizedString(from: $0, style: .short) }
            do {
                let response = try await APIClient().signInWithApple(identityToken: token, nonce: nonce,
                                                                     name: name?.isEmpty == false ? name : nil)
                await didSignIn(response)
            } catch {
                alert = error.localizedDescription
            }
        }
    }

    /// Emails a sign-in code; returns the address as the server will use it.
    func sendEmailCode(to email: String) async throws -> String {
        if isDemo {
            try await Task.sleep(for: .milliseconds(600))
            return email.trimmingCharacters(in: .whitespaces).lowercased()
        }
        return try await APIClient().sendEmailCode(to: email)
    }

    func signInWithEmail(_ email: String, code: String) async throws {
        if isDemo {
            try await Task.sleep(for: .milliseconds(600))
            withAnimation(.snappy) { onboardingStep = .profile }
            return
        }
        await didSignIn(try await APIClient().signInWithEmail(email, code: code))
    }

    /// Debug builds against a server with ALLOW_DEV_LOGIN=true.
    func developerSignIn() async {
        do {
            let name = ["Robin", "Sam", "Alex", "Kim", "Jo"].randomElement() ?? "Tester"
            await didSignIn(try await APIClient().devSignIn(name: name))
        } catch {
            alert = error.localizedDescription
        }
    }

    private func didSignIn(_ response: AuthResponse) async {
        SessionStore.token = response.token
        save(profile: response.profile)
        // Returning on a new phone: the profile exists already, so go straight to permissions.
        withAnimation(.snappy) { onboardingStep = response.isNew ? .profile : .health }
        // The first sync runs on its own; the next step needn't wait for it.
        Task { await refresh() }
    }

    // MARK: - Onboarding

    func advanceOnboarding() {
        guard let next = OnboardingStep(rawValue: onboardingStep.rawValue + 1) else {
            finishOnboarding()
            return
        }
        withAnimation(.snappy) { onboardingStep = next }
    }

    func finishOnboarding() {
        UserDefaults.standard.set(true, forKey: Keys.onboardingDone)
        withAnimation(.snappy) { stage = .ready }
        Task { await refresh() }
    }

    // MARK: - Health

    func checkHealth() async {
        healthAsked = await HealthReader.hasAsked()
        if healthAsked { Background.observeSteps() }
    }

    func connectHealth() async {
        _ = await Background.requestHealthAccess()
        healthAsked = await HealthReader.hasAsked()
        await refresh()
    }

    // MARK: - Sync

    /// Reads Health, uploads the week and fetches the board. The local readings show at once.
    func refresh() async {
        guard !isDemo else { return }
        guard SessionStore.token != nil else { return }
        isRefreshing = true
        defer { isRefreshing = false }

        screenTime.refreshStatus()
        if profile == nil {
            do {
                save(profile: try await signedInClient().profile())
            } catch APIError.signedOut {
                signOutLocally()
                return
            } catch {}
        }
        await HealthReader.refreshLog()
        if let board { self.board = board.rolledOver().mergingLocal(LocalLog.recentDays()) }
        do {
            let fresh = try await Sync.run()
            withAnimation(.snappy) { board = fresh.mergingLocal(LocalLog.recentDays()) }
            syncError = nil
            WidgetCenter.shared.reloadAllTimelines()
            if let profile, let me = fresh.me, profile.screenScope != me.screenScope {
                var updated = profile
                updated.screenScope = me.screenScope
                save(profile: updated)
            }
        } catch APIError.signedOut {
            signOutLocally()
        } catch {
            syncError = error.localizedDescription
        }
    }

    // MARK: - Profile

    func updateProfile(name: String, avatar: String, color: Int) async throws {
        if isDemo {
            profile = Profile(id: "me", name: name, avatar: avatar, color: color, friendCode: profile?.friendCode ?? "K7P2QX",
                              timezone: TimeZone.current.identifier, screenScope: .all)
            return
        }
        let updated = try await signedInClient().updateProfile(name: name, avatar: avatar, color: color)
        save(profile: updated)
        await refresh()
    }

    func resetFriendCode() async {
        guard !isDemo else { return }
        do {
            save(profile: try await signedInClient().resetFriendCode())
        } catch {
            handle(error)
        }
    }

    private func save(profile: Profile) {
        self.profile = profile
        AppGroup.defaults.set(try? JSONEncoder().encode(profile), forKey: Keys.profile)
    }

    // MARK: - Friends

    func lookUp(code: String) async throws -> CodeOwner {
        if isDemo {
            return CodeOwner(id: "new", name: "Jo", avatar: "🐳", color: 1, isSelf: code == profile?.friendCode, isFriend: false)
        }
        return try await signedInClient().lookUp(code: code)
    }

    func addFriend(code: String) async throws {
        guard !isDemo else { return }
        let response = try await signedInClient().addFriend(code: code)
        withAnimation(.snappy) { board = response.board.mergingLocal(LocalLog.recentDays()) }
        BoardCache.save(response.board)
        WidgetCenter.shared.reloadAllTimelines()
    }

    func removeFriend(_ entry: BoardEntry) async {
        if isDemo {
            board?.entries.removeAll { $0.id == entry.id }
            board?.rerank()
            return
        }
        do {
            let fresh = try await signedInClient().removeFriend(id: entry.id)
            withAnimation(.snappy) { board = fresh.mergingLocal(LocalLog.recentDays()) }
            BoardCache.save(fresh)
            WidgetCenter.shared.reloadAllTimelines()
        } catch {
            handle(error)
        }
    }

    func open(_ url: URL) {
        guard let link = DeepLink(url: url) else { return }
        switch link {
        case .today: tab = .today
        case .board: tab = .board
        case .friends: tab = .friends
        case let .add(code):
            // Signed out, the invite waits until onboarding reaches the friends step.
            invite = PendingInvite(code: code)
            if stage == .ready { tab = .friends }
        }
    }

    // MARK: - Account

    func signOut() async {
        if !isDemo { try? await APIClient.signedIn?.signOut() }
        signOutLocally()
    }

    func deleteAccount() async {
        do {
            if !isDemo { try await signedInClient().deleteAccount() }
            screenTime.stopMonitoring()
            LocalLog.reset()
            signOutLocally()
        } catch {
            handle(error)
        }
    }

    private func signOutLocally() {
        SessionStore.token = nil
        BoardCache.clear()
        AppGroup.defaults.removeObject(forKey: Keys.profile)
        UserDefaults.standard.removeObject(forKey: Keys.onboardingDone)
        WidgetCenter.shared.reloadAllTimelines()
        profile = nil
        board = nil
        tab = .today
        onboardingStep = .welcome
        withAnimation(.snappy) { stage = .onboarding }
    }

    private func signedInClient() throws -> APIClient {
        guard let client = APIClient.signedIn else { throw APIError.signedOut }
        return client
    }

    private func handle(_ error: Error) {
        if case APIError.signedOut = error { signOutLocally() } else { alert = error.localizedDescription }
    }

    private static func randomNonce() -> String {
        var bytes = [UInt8](repeating: 0, count: 32)
        _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        return Data(bytes).base64EncodedString()
    }
}

/// Debug-only launch arguments, as in fit: `-demo` for sample data, `-tab board`,
/// `-onboarding profile` to open a step of onboarding.
enum DebugLaunch {
    static var isDemo: Bool {
        #if DEBUG
        ProcessInfo.processInfo.arguments.contains("-demo")
        #else
        false
        #endif
    }

    private static func value(_ name: String) -> String? {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        if let index = args.firstIndex(of: name), index + 1 < args.count { return args[index + 1] }
        #endif
        return nil
    }

    static var initialTab: AppTab {
        switch value("-tab") {
        case "board": .board
        case "friends": .friends
        default: .today
        }
    }

    static var onboardingStep: OnboardingStep? {
        switch value("-onboarding") {
        case "welcome": .welcome
        case "profile": .profile
        case "health": .health
        case "screenTime": .screenTime
        case "friends": .friends
        default: nil
        }
    }

    static var devToken: String? { value("-devToken") }

    /// `-sheet settings|rules|add|person|email|emailCode`
    static var sheet: String? { value("-sheet") }

    /// `-scrolled`: screens open scrolled to the bottom, for screenshots.
    static var scrollAnchor: UnitPoint? {
        #if DEBUG
        ProcessInfo.processInfo.arguments.contains("-scrolled") ? .bottom : nil
        #else
        nil
        #endif
    }
}
