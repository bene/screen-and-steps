//
//  ScreenAndStepsApp.swift
//  Screen And Steps
//
//  Created by Bene on 20.12.26.
//

import SwiftUI

@main
struct ScreenAndStepsApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .onOpenURL { model.open($0) }
                .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
                    if let url = activity.webpageURL { model.open(url) }
                }
        }
        .onChange(of: scenePhase) { _, phase in
            switch phase {
            case .active:
                Task { await model.refresh() }
            case .background:
                Background.scheduleRefresh()
            default:
                break
            }
        }
        .backgroundTask(.appRefresh(Background.refreshTask)) {
            Background.scheduleRefresh()
            await Background.sync()
        }
    }
}

struct RootView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        Group {
            switch model.stage {
            case .onboarding:
                OnboardingView()
                    .transition(.opacity)
            case .ready:
                MainTabs()
                    .transition(.opacity)
            }
        }
        .alert("Something went wrong", isPresented: Binding(get: { model.alert != nil }, set: { if !$0 { model.alert = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(model.alert ?? "")
        }
    }
}

struct MainTabs: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        @Bindable var model = model
        TabView(selection: $model.tab) {
            Tab("Today", systemImage: "figure.walk", value: AppTab.today) {
                TodayView()
            }
            Tab("Leaderboard", systemImage: "trophy.fill", value: AppTab.board) {
                LeaderboardView()
            }
            Tab("Friends", systemImage: "person.2.fill", value: AppTab.friends) {
                FriendsView()
            }
        }
        .tint(Theme.tint)
        .sheet(item: $model.invite) { invite in
            AddFriendSheet(initialCode: invite.code)
        }
        .task {
            // Refresh every few minutes while the app is open, so friends' numbers move.
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(180))
                await model.refresh()
            }
        }
    }
}
