//
//  FriendsView.swift
//  Screen And Steps
//

import CoreImage.CIFilterBuiltins
import SwiftUI
import UIKit

struct FriendsView: View {
    @Environment(AppModel.self) private var model
    @State private var showAdd = DebugLaunch.sheet == "add"
    @State private var person: BoardEntry?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    header
                    if let profile = model.profile {
                        InviteCard(profile: profile)
                    }
                    Button {
                        showAdd = true
                    } label: {
                        Label("Add a friend by code", systemImage: "plus")
                    }
                    .buttonStyle(.sunken)
                    friendList
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
            }
            .defaultScrollAnchor(DebugLaunch.scrollAnchor)
            .screenBackground()
            .refreshable { await model.refresh() }
            .sheet(isPresented: $showAdd) { AddFriendSheet() }
            .sheet(item: $person) { PersonSheet(entryID: $0.id) }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Friends")
                .font(.stamp(.largeTitle))
                .foregroundStyle(Theme.ink)
            Text(model.friends.isEmpty ? "Share your code to start competing"
                 : "\(model.friends.count) \(model.friends.count == 1 ? "friend" : "friends") on your leaderboard")
                .foregroundStyle(Theme.inkSoft)
        }
        .padding(.top, 8)
    }

    @ViewBuilder
    private var friendList: some View {
        let friends = model.friends.sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }
        if !friends.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                SectionTitle(title: "Your friends")
                VStack(spacing: 0) {
                    ForEach(Array(friends.enumerated()), id: \.element.id) { index, friend in
                        Button {
                            person = friend
                        } label: {
                            FriendRow(entry: friend)
                        }
                        .buttonStyle(.plain)
                        .contextMenu {
                            Button("Remove \(friend.name)", systemImage: "person.badge.minus", role: .destructive) {
                                Task { await model.removeFriend(friend) }
                            }
                        }
                        if index < friends.count - 1 {
                            Divider().overlay(Theme.line).padding(.leading, 72)
                        }
                    }
                }
                .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
            }
        }
    }
}

struct FriendRow: View {
    let entry: BoardEntry

    var body: some View {
        HStack(spacing: 14) {
            AvatarView(emoji: entry.avatar, color: entry.color, size: 44, crowned: entry.crowned)
            VStack(alignment: .leading, spacing: 3) {
                NameLabel(name: entry.name, crowned: entry.crowned)
                    .foregroundStyle(Theme.ink)
                Text(entry.screenScope == .off ? "Steps only" : entry.screenScope == .some ? "Steps and some apps" : "Steps and screen time")
                    .font(.footnote)
                    .foregroundStyle(Theme.inkSoft)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 0) {
                Text(Fmt.points(entry.week.score))
                    .font(.stamp(.headline, .heavy))
                    .foregroundStyle(Theme.ink)
                Text("7 days")
                    .font(.caption2)
                    .foregroundStyle(Theme.inkSoft)
            }
            Image(systemName: "chevron.right")
                .font(.caption.weight(.bold))
                .foregroundStyle(Theme.inkFaint)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .contentShape(.rect)
    }
}

// MARK: - Invite card

/// Your code on the ink card, as text, a QR code and a link to share.
struct InviteCard: View {
    let profile: Profile
    @State private var copied = false

    var body: some View {
        let url = APIClient.inviteURL(code: profile.friendCode)
        VStack(alignment: .leading, spacing: 18) {
            HStack(alignment: .top, spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Your friend code")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(Theme.onInk.opacity(0.7))
                    Text(Fmt.code(profile.friendCode))
                        .font(.stamp(size: 34))
                        .foregroundStyle(Theme.onInk)
                        .tracking(1.5)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .textSelection(.enabled)
                        .accessibilityLabel(profile.friendCode.map(String.init).joined(separator: " "))
                    Text("Friends enter it under Friends, or scan the code with their camera.")
                        .font(.caption)
                        .foregroundStyle(Theme.onInk.opacity(0.6))
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                QRCode(text: url.absoluteString)
                    .frame(width: 92, height: 92)
                    .padding(8)
                    .background(.white, in: .rect(cornerRadius: 14, style: .continuous))
                    .accessibilityLabel("QR code for your invite link")
            }

            HStack(spacing: 10) {
                ShareLink(item: url,
                          subject: Text("Race me on Screen & Steps"),
                          message: Text("Fewer screen minutes, more steps. Add me with \(Fmt.code(profile.friendCode)):")) {
                    Label("Invite friends", systemImage: "square.and.arrow.up")
                }
                .buttonStyle(.plate)

                Button {
                    UIPasteboard.general.string = Fmt.code(profile.friendCode)
                    copied = true
                    Task {
                        try? await Task.sleep(for: .seconds(1.6))
                        copied = false
                    }
                } label: {
                    Image(systemName: copied ? "checkmark" : "doc.on.doc")
                        .font(.headline)
                        .foregroundStyle(Theme.onInk)
                        .frame(width: 58, height: 58)
                        .background(Theme.onInk.opacity(0.12), in: .rect(cornerRadius: 18, style: .continuous))
                        .contentTransition(.symbolEffect(.replace))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(copied ? "Copied" : "Copy code")
                .sensoryFeedback(.success, trigger: copied) { _, new in new }
            }
        }
        .padding(20)
        .environment(\.colorScheme, .dark)
        .background(Theme.inkCard, in: .rect(cornerRadius: 26, style: .continuous))
    }
}

struct QRCode: View {
    let text: String

    var body: some View {
        if let image = Self.render(text) {
            Image(decorative: image, scale: 1)
                .interpolation(.none)
                .resizable()
                .scaledToFit()
        } else {
            Image(systemName: "qrcode").resizable().scaledToFit().foregroundStyle(Theme.onYellow)
        }
    }

    private static func render(_ text: String) -> CGImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        // Ink modules on white, like the rest of the app.
        let colored = output.applyingFilter("CIFalseColor", parameters: [
            "inputColor0": CIColor(red: 0x13 / 255, green: 0x20 / 255, blue: 0x2D / 255),
            "inputColor1": CIColor.white,
        ])
        return CIContext().createCGImage(colored, from: colored.extent)
    }
}

// MARK: - Add a friend

struct AddFriendSheet: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    var initialCode: String = ""

    @State private var code = ""
    @State private var owner: CodeOwner?
    @State private var error: String?
    @State private var isWorking = false
    @State private var added = false
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 20) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Add a friend")
                        .font(.stamp(.title, .black))
                        .foregroundStyle(Theme.ink)
                    Text("Enter the 6-character code from their Friends tab.")
                        .foregroundStyle(Theme.inkSoft)
                }

                codeField

                Group {
                    if let owner {
                        preview(owner)
                    } else if let error {
                        Label(error, systemImage: "exclamationmark.circle.fill")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(Theme.down)
                    } else if isWorking {
                        ProgressView().frame(maxWidth: .infinity)
                    }
                }
                .transition(.opacity.combined(with: .move(edge: .top)))

                Spacer(minLength: 0)

                Button {
                    Task { await add() }
                } label: {
                    if isWorking && owner != nil {
                        ProgressView().tint(Theme.onYellow)
                    } else {
                        Text(owner.map { "Add \($0.name)" } ?? "Add friend")
                    }
                }
                .buttonStyle(.plate)
                .disabled(owner == nil || owner?.isSelf == true || owner?.isFriend == true || isWorking)
            }
            .padding(20)
            .screenBackground()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            .animation(.snappy, value: owner)
            .animation(.snappy, value: error)
            .sensoryFeedback(.success, trigger: added)
        }
        .presentationDetents([.medium, .large])
        .onAppear {
            code = FriendCode.sanitize(initialCode)
            if code.isEmpty { focused = true }
        }
        .onChange(of: code) { _, value in
            let clean = FriendCode.sanitize(value)
            if clean != value { code = clean; return }
            owner = nil
            error = nil
            if clean.count == FriendCode.length { Task { await lookUp(clean) } }
        }
    }

    private var codeField: some View {
        HStack(spacing: 10) {
            TextField("K7P-2QX", text: Binding(get: { Fmt.code(code) }, set: { code = FriendCode.sanitize($0) }))
                .font(.stamp(size: 30))
                .tracking(2)
                .multilineTextAlignment(.center)
                .textInputAutocapitalization(.characters)
                .autocorrectionDisabled()
                .keyboardType(.asciiCapable)
                .submitLabel(.go)
                .focused($focused)
                .onSubmit { Task { await add() } }
                .frame(maxWidth: .infinity, minHeight: 64)
                .background(Theme.surface, in: .rect(cornerRadius: 18, style: .continuous))
                .overlay {
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(focused ? Theme.ink : Theme.line, lineWidth: focused ? 2 : 1)
                }
                .accessibilityLabel("Friend code")
            PasteButton(payloadType: String.self) { strings in
                if let first = strings.first { code = FriendCode.sanitize(first) }
            }
            .labelStyle(.iconOnly)
            .buttonBorderShape(.roundedRectangle(radius: 18))
            .tint(Theme.ink)
            .frame(height: 64)
        }
    }

    private func preview(_ owner: CodeOwner) -> some View {
        HStack(spacing: 14) {
            AvatarView(emoji: owner.avatar, color: owner.color, size: 52)
            VStack(alignment: .leading, spacing: 2) {
                Text(owner.name)
                    .font(.stamp(.headline, .heavy))
                    .foregroundStyle(Theme.ink)
                Text(owner.isSelf ? "That's your own code" : owner.isFriend ? "Already on your leaderboard" : "Will see your scores, and you theirs")
                    .font(.footnote)
                    .foregroundStyle(Theme.inkSoft)
            }
            Spacer()
            if owner.isFriend {
                Image(systemName: "checkmark.circle.fill").font(.title2).foregroundStyle(Theme.up)
            }
        }
        .card(padding: 14, radius: 20)
    }

    private func lookUp(_ value: String) async {
        isWorking = true
        defer { isWorking = false }
        do {
            let found = try await model.lookUp(code: value)
            if value == code { owner = found }
        } catch {
            if value == code { self.error = error.localizedDescription }
        }
    }

    private func add() async {
        guard let owner, !owner.isSelf, !owner.isFriend else { return }
        isWorking = true
        defer { isWorking = false }
        do {
            try await model.addFriend(code: code)
            added = true
            model.tab = .board
            dismiss()
        } catch {
            self.error = error.localizedDescription
            self.owner = nil
        }
    }
}

#Preview {
    FriendsView()
        .environment(AppModel())
}
