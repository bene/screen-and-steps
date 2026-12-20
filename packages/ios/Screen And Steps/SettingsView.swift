//
//  SettingsView.swift
//  Screen And Steps
//

import SwiftUI

struct SettingsView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    @State private var showPicker = false
    @State private var showRules = false
    @State private var confirmNewCode = false
    @State private var confirmSignOut = false
    @State private var confirmDelete = false

    var body: some View {
        NavigationStack {
            Form {
                if let profile = model.profile {
                    Section {
                        NavigationLink {
                            EditProfileView(profile: profile)
                        } label: {
                            HStack(spacing: 14) {
                                AvatarView(emoji: profile.avatar, color: profile.color, size: 52, crowned: model.me?.crowned ?? false)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(profile.name)
                                        .font(.stamp(.headline, .heavy))
                                        .foregroundStyle(Theme.ink)
                                    Text("Edit name and avatar")
                                        .font(.footnote)
                                        .foregroundStyle(Theme.inkSoft)
                                }
                            }
                            .padding(.vertical, 4)
                        }
                    }
                    .listRowBackground(Theme.surface)
                }

                Section {
                    HStack {
                        Label("Apple Health", systemImage: "figure.walk")
                        Spacer()
                        if model.healthAsked {
                            Text("Connected").foregroundStyle(Theme.inkSoft)
                        } else {
                            Button("Connect") { Task { await model.connectHealth() } }
                                .fontWeight(.semibold)
                        }
                    }
                    HStack {
                        Label("Screen Time", systemImage: "iphone")
                        Spacer()
                        Button(screenTimeAction) {
                            Task {
                                var allowed = model.screenTime.status == .approved
                                if !allowed { allowed = await model.screenTime.requestAuthorization() }
                                if allowed {
                                    showPicker = true
                                } else if let error = model.screenTime.lastError {
                                    model.alert = error
                                }
                            }
                        }
                        .fontWeight(.semibold)
                    }
                    if model.screenTime.isTracking {
                        LabeledContent("Counting", value: model.screenTime.selectionSummary)
                    }
                } header: {
                    Text("Tracking")
                } footer: {
                    Text("Steps come from Apple Health (to change access: Settings › Health › Data Access). Screen Time stays on this iPhone: the app learns only how many minutes, never which apps.")
                }
                .listRowBackground(Theme.surface)

                Section {
                    Button {
                        showRules = true
                    } label: {
                        Label("How points work", systemImage: "info.circle")
                    }
                    if let code = model.profile?.friendCode {
                        Button {
                            confirmNewCode = true
                        } label: {
                            LabeledContent {
                                Text(Fmt.code(code)).font(.body.monospaced())
                            } label: {
                                Label("New friend code", systemImage: "arrow.triangle.2.circlepath")
                            }
                        }
                    }
                } footer: {
                    Text("A new code stops old invite links from working. Friends you have stay.")
                }
                .listRowBackground(Theme.surface)

                Section {
                    Button("Sign out") { confirmSignOut = true }
                    Button("Delete account", role: .destructive) { confirmDelete = true }
                } footer: {
                    Text(versionLine)
                }
                .listRowBackground(Theme.surface)
            }
            .tint(Theme.ink)
            .scrollContentBackground(.hidden)
            .screenBackground()
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
            .sheet(isPresented: $showRules) { ScoringRulesView() }
            .screenTimePicker(isPresented: $showPicker)
            .confirmationDialog("Get a new friend code?", isPresented: $confirmNewCode, titleVisibility: .visible) {
                Button("New code") { Task { await model.resetFriendCode() } }
            } message: {
                Text("Links and codes you've shared stop working. Your friends stay.")
            }
            .confirmationDialog("Sign out?", isPresented: $confirmSignOut, titleVisibility: .visible) {
                Button("Sign out", role: .destructive) {
                    Task {
                        await model.signOut()
                        dismiss()
                    }
                }
            } message: {
                Text("Sign in with Apple again to pick up where you left off.")
            }
            .confirmationDialog("Delete your account?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete account", role: .destructive) {
                    Task {
                        await model.deleteAccount()
                        dismiss()
                    }
                }
            } message: {
                Text("Your scores, history and friendships are deleted from the server for good. Friends won't see you anymore.")
            }
        }
    }

    private var screenTimeAction: String {
        switch model.screenTime.status {
        case .approved: model.screenTime.isTracking ? "Change apps" : "Choose apps"
        case .denied: "Allow"
        case .notDetermined: "Turn on"
        }
    }

    private var versionLine: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "1.0"
        let build = info?["CFBundleVersion"] as? String ?? "1"
        #if DEBUG
        return "Screen & Steps \(version) (\(build)) · \(APIClient.baseURL.host() ?? "")"
        #else
        return "Screen & Steps \(version) (\(build))"
        #endif
    }
}

struct EditProfileView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    let profile: Profile

    @State private var name = ""
    @State private var avatar = ""
    @State private var color = 0
    @State private var saving = false
    @FocusState private var nameFocused: Bool

    var body: some View {
        ScrollView {
            ProfileEditor(name: $name, avatar: $avatar, color: $color, nameFocused: $nameFocused)
                .padding(20)
        }
        .screenBackground()
        .navigationTitle("Profile")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("Save") {
                    Task {
                        saving = true
                        defer { saving = false }
                        do {
                            try await model.updateProfile(name: name, avatar: avatar, color: color)
                            dismiss()
                        } catch {
                            model.alert = error.localizedDescription
                        }
                    }
                }
                .disabled(saving || name.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .onAppear {
            name = profile.name
            avatar = profile.avatar
            color = profile.color
        }
    }
}
