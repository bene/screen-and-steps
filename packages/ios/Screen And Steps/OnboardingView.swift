//
//  OnboardingView.swift
//  Screen And Steps
//
//  Sign in, pick a look, connect Health and Screen Time, invite friends.
//

import AuthenticationServices
import SwiftUI

struct OnboardingView: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ZStack {
            switch model.onboardingStep {
            case .welcome: WelcomeStep()
            case .profile: ProfileStep()
            case .health: HealthStep()
            case .screenTime: ScreenTimeStep()
            case .friends: FriendsStep()
            }
        }
        .id(model.onboardingStep)
        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                removal: .move(edge: .leading).combined(with: .opacity)))
        .screenBackground()
    }
}

// MARK: - Page layout

/// Art, a stamped title, a few lines, and the actions pinned to the bottom.
struct OnboardingPage<Art: View, Content: View, Actions: View>: View {
    let step: OnboardingStep
    let title: String
    let message: String
    @ViewBuilder var art: Art
    @ViewBuilder var content: Content
    @ViewBuilder var actions: Actions

    var body: some View {
        VStack(spacing: 0) {
            if step > .welcome {
                StepDots(current: step)
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
            }
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    art
                        .frame(maxWidth: .infinity)
                        .padding(.top, 8)
                    VStack(alignment: .leading, spacing: 10) {
                        Text(title)
                            .font(.stamp(.largeTitle))
                            .foregroundStyle(Theme.ink)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(message)
                            .font(.body)
                            .foregroundStyle(Theme.inkSoft)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    content
                }
                .padding(.horizontal, 20)
                .padding(.top, 22)
                .padding(.bottom, 20)
            }
            .scrollBounceBehavior(.basedOnSize)
            VStack(spacing: 6) {
                actions
            }
            .padding(.horizontal, 20)
            .padding(.top, 8)
            .padding(.bottom, 8)
        }
    }
}

struct StepDots: View {
    let current: OnboardingStep

    var body: some View {
        let steps = OnboardingStep.allCases.filter { $0 > .welcome }
        HStack(spacing: 6) {
            ForEach(steps, id: \.self) { step in
                Capsule()
                    .fill(step <= current ? Theme.ink : Theme.line)
                    .frame(height: 5)
            }
        }
        .accessibilityElement()
        .accessibilityLabel("Step \(current.rawValue) of \(steps.count)")
    }
}

/// "Not now" and the like.
struct QuietButton: View {
    let title: String
    let action: () -> Void

    init(_ title: String, action: @escaping () -> Void) {
        self.title = title
        self.action = action
    }

    var body: some View {
        Button(title, action: action)
            .font(.body.weight(.semibold))
            .foregroundStyle(Theme.inkSoft)
            .frame(maxWidth: .infinity, minHeight: 44)
    }
}

// MARK: - Welcome

struct WelcomeStep: View {
    @Environment(AppModel.self) private var model
    @Environment(\.colorScheme) private var colorScheme
    @State private var signingIn = false
    @State private var showEmail = false

    var body: some View {
        OnboardingPage(step: .welcome, title: "Less screen.\nMore steps.",
                       message: "Steps earn points, screen time costs them. Race your friends every day, and lead them all week to wear the crown.") {
            PodiumArt()
        } content: {
            EmptyView()
        } actions: {
            SignInWithAppleButton(.continue) { request in
                model.prepare(request)
            } onCompletion: { result in
                signingIn = true
                Task {
                    await model.completeSignIn(result)
                    signingIn = false
                }
            }
            .signInWithAppleButtonStyle(colorScheme == .dark ? .white : .black)
            .frame(height: 58)
            .clipShape(.rect(cornerRadius: 18, style: .continuous))
            .disabled(signingIn)
            .overlay {
                if signingIn { ProgressView().tint(colorScheme == .dark ? .black : .white) }
            }
            Button {
                showEmail = true
            } label: {
                Label("Continue with email", systemImage: "envelope.fill")
            }
            .buttonStyle(.sunken)
            .disabled(signingIn)
            #if DEBUG
            QuietButton("Developer sign-in") {
                Task { await model.developerSignIn() }
            }
            #endif
            Text("We store your name, avatar, friends and daily totals. Nothing about which apps you use.")
                .font(.caption)
                .foregroundStyle(Theme.inkFaint)
                .multilineTextAlignment(.center)
                .padding(.top, 4)
        }
        .sheet(isPresented: $showEmail) { EmailSignInSheet() }
        .task {
            // `-sheet email` or `emailCode`, once the page has slid in.
            guard DebugLaunch.sheet?.hasPrefix("email") == true else { return }
            try? await Task.sleep(for: .milliseconds(400))
            showEmail = true
        }
    }
}

/// Three plates rising: steps, the crown, screen time.
struct PodiumArt: View {
    @State private var raised = false

    var body: some View {
        HStack(alignment: .bottom, spacing: 12) {
            plate(Theme.steps, height: 150, delay: 0.05) {
                VStack(spacing: 4) {
                    Image(systemName: "figure.walk").font(.title2.weight(.bold))
                    Text("+84").font(.stamp(.headline))
                }
                .foregroundStyle(.white)
            }
            plate(Theme.yellow, height: 196, delay: 0.15) {
                Text("1").font(.stamp(size: 44)).foregroundStyle(Theme.onYellow)
            }
            .overlay(alignment: .top) {
                CrownBadge(size: 56)
                    .offset(y: -40)
                    .scaleEffect(raised ? 1 : 0.2)
                    .opacity(raised ? 1 : 0)
                    .animation(.spring(duration: 0.6, bounce: 0.5).delay(0.55), value: raised)
            }
            plate(Theme.screen, height: 104, delay: 0.25) {
                VStack(spacing: 4) {
                    Image(systemName: "iphone").font(.title2.weight(.bold))
                    Text("−2h").font(.stamp(.headline))
                }
                .foregroundStyle(.white)
            }
        }
        .frame(height: 250, alignment: .bottom)
        .padding(.top, 20)
        .onAppear { raised = true }
        .accessibilityHidden(true)
    }

    private func plate(_ color: Color, height: CGFloat, delay: Double, @ViewBuilder label: () -> some View) -> some View {
        UnevenRoundedRectangle(topLeadingRadius: 22, bottomLeadingRadius: 8, bottomTrailingRadius: 8,
                               topTrailingRadius: 22, style: .continuous)
            .fill(color)
            .frame(width: 92, height: raised ? height : 12)
            .overlay(alignment: .top) {
                label()
                    .padding(.top, 16)
                    .opacity(raised ? 1 : 0)
            }
            .animation(.spring(duration: 0.7, bounce: 0.35).delay(delay), value: raised)
    }
}

// MARK: - Profile

struct ProfileStep: View {
    @Environment(AppModel.self) private var model
    @State private var name = ""
    @State private var avatar = Palette.avatars[0]
    @State private var color = 6
    @State private var saving = false
    @FocusState private var nameFocused: Bool

    var body: some View {
        OnboardingPage(step: .profile, title: "Pick your look",
                       message: "This is how you'll show up on your friends' leaderboards.") {
            EmptyView()
        } content: {
            ProfileEditor(name: $name, avatar: $avatar, color: $color, nameFocused: $nameFocused)
        } actions: {
            Button {
                Task {
                    saving = true
                    defer { saving = false }
                    do {
                        try await model.updateProfile(name: name, avatar: avatar, color: color)
                        model.advanceOnboarding()
                    } catch {
                        model.alert = error.localizedDescription
                    }
                }
            } label: {
                if saving { ProgressView().tint(Theme.onYellow) } else { Text("Continue") }
            }
            .buttonStyle(.plate)
            .disabled(saving || name.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        .onAppear {
            guard let profile = model.profile else { return }
            name = profile.name == "Walker" ? "" : profile.name
            avatar = profile.avatar
            color = profile.color
        }
    }
}

// MARK: - Health

struct HealthStep: View {
    @Environment(AppModel.self) private var model
    @State private var connecting = false

    var body: some View {
        OnboardingPage(step: .health, title: "Count your steps",
                       message: "Steps come from Apple Health, which combines your iPhone and Apple Watch so nothing counts twice. The app reads your daily step count and nothing else.") {
            MetricArt(color: Theme.steps, symbol: "figure.walk", value: Fmt.steps(8_412), label: "steps today")
        } content: {
            RuleChip(color: Theme.steps, text: "+1 point for every 100 steps")
        } actions: {
            Button {
                Task {
                    connecting = true
                    await model.connectHealth()
                    connecting = false
                    model.advanceOnboarding()
                }
            } label: {
                if connecting { ProgressView().tint(Theme.onYellow) } else { Text("Connect Apple Health") }
            }
            .buttonStyle(.plate)
            .disabled(connecting)
            QuietButton("Not now") { model.advanceOnboarding() }
        }
    }
}

// MARK: - Screen Time

struct ScreenTimeStep: View {
    @Environment(AppModel.self) private var model
    @State private var showPicker = false
    @State private var error: String?

    var body: some View {
        OnboardingPage(step: .screenTime, title: "Measure screen time",
                       message: "Turn on Screen Time, then choose All Apps & Categories. Which apps you use never leaves your iPhone: the app is only told how many minutes, in 5-minute steps.") {
            MetricArt(color: Theme.screen, symbol: "iphone", value: "3h 12m", label: "screen time today")
        } content: {
            RuleChip(color: Theme.screen, text: "Par is 4 hours. ±1 point for every 3 minutes under or over")
            if let error {
                Label(error, systemImage: "exclamationmark.triangle.fill")
                    .font(.subheadline)
                    .foregroundStyle(Theme.down)
                    .fixedSize(horizontal: false, vertical: true)
            }
        } actions: {
            Button("Turn on Screen Time") {
                Task {
                    if await model.screenTime.requestAuthorization() {
                        showPicker = true
                    } else {
                        error = model.screenTime.lastError ?? "Screen Time wasn't allowed. You can turn it on later in Settings."
                    }
                }
            }
            .buttonStyle(.plate)
            QuietButton(error == nil ? "Not now" : "Continue without") { model.advanceOnboarding() }
        }
        .screenTimePicker(isPresented: $showPicker)
        .onChange(of: showPicker) { _, presented in
            if !presented, model.screenTime.isTracking { model.advanceOnboarding() }
        }
    }
}

// MARK: - Friends

struct FriendsStep: View {
    @Environment(AppModel.self) private var model
    @State private var showAdd = false

    var body: some View {
        @Bindable var model = model
        OnboardingPage(step: .friends, title: "Bring your friends",
                       message: "A leaderboard needs people. Send your code, or enter one a friend sent you.") {
            EmptyView()
        } content: {
            if let profile = model.profile {
                InviteCard(profile: profile)
            }
            Button {
                showAdd = true
            } label: {
                Label("Enter a friend's code", systemImage: "plus")
            }
            .buttonStyle(.sunken)
        } actions: {
            Button("Start competing") { model.finishOnboarding() }
                .buttonStyle(.sunken)
        }
        .sheet(isPresented: $showAdd) { AddFriendSheet() }
        .sheet(item: $model.invite) { invite in
            AddFriendSheet(initialCode: invite.code)
        }
    }
}

// MARK: - Art

/// A big number on a tinted plate, for the permission steps.
struct MetricArt: View {
    let color: Color
    let symbol: String
    let value: String
    let label: String

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: symbol)
                .font(.system(size: 34, weight: .bold))
                .foregroundStyle(.white)
                .frame(width: 76, height: 76)
                .background(color, in: .circle)
            Text(value)
                .font(.stamp(size: 44))
                .foregroundStyle(Theme.ink)
            Text(label)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Theme.inkSoft)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 28)
        .background(color.opacity(0.12), in: .rect(cornerRadius: 28, style: .continuous))
        .accessibilityHidden(true)
    }
}

struct RuleChip: View {
    let color: Color
    let text: String

    var body: some View {
        HStack(spacing: 10) {
            RoundedRectangle(cornerRadius: 2).fill(color).frame(width: 4, height: 18)
            Text(text)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Theme.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.surface, in: .rect(cornerRadius: 16, style: .continuous))
    }
}
