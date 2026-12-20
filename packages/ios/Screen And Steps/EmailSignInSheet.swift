//
//  EmailSignInSheet.swift
//  Screen And Steps
//
//  Sign in with a code sent by email: no password, and the same account on any phone.
//

import SwiftUI

struct EmailSignInSheet: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss

    private enum Phase { case address, code }
    private enum Field { case email, code }

    static let codeLength = 6
    /// The server sends nothing new within 30 seconds of a code, so the button waits as long.
    private static let resendDelay: TimeInterval = 30

    @State private var phase = DebugLaunch.sheet == "emailCode" ? Phase.code : .address
    @State private var email = DebugLaunch.sheet == "emailCode" ? "robin@example.com" : ""
    @State private var sentTo = DebugLaunch.sheet == "emailCode" ? "robin@example.com" : ""
    @State private var code = ""
    @State private var error: String?
    @State private var isWorking = false
    @State private var resendAt = Date.now.addingTimeInterval(EmailSignInSheet.resendDelay)
    @State private var signedIn = false
    @FocusState private var focus: Field?

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 20) {
                header
                switch phase {
                case .address: addressField
                case .code: codeField
                }
                if let error {
                    Label(error, systemImage: "exclamationmark.circle.fill")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(Theme.down)
                        .fixedSize(horizontal: false, vertical: true)
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
                Spacer(minLength: 0)
                actions
            }
            .padding(20)
            .screenBackground()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            .animation(.snappy, value: phase)
            .animation(.snappy, value: error)
            .sensoryFeedback(.success, trigger: signedIn)
        }
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(isWorking)
        .onAppear { focus = phase == .address ? .email : .code }
    }

    // MARK: Parts

    private var header: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(phase == .address ? "Sign in with email" : "Check your email")
                .font(.stamp(.title, .black))
                .foregroundStyle(Theme.ink)
            Group {
                if phase == .address {
                    Text("We'll email you a \(Self.codeLength)-digit code. No password, and it works on any phone.")
                } else {
                    Text("Enter the code we sent to **\(sentTo)**.")
                }
            }
            .foregroundStyle(Theme.inkSoft)
            .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var addressField: some View {
        VStack(alignment: .leading, spacing: 8) {
            TextField("you@example.com", text: $email)
                .font(.title3.weight(.semibold))
                .textContentType(.emailAddress)
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.send)
                .focused($focus, equals: .email)
                .onSubmit { Task { await send() } }
                .onChange(of: email) { error = nil }
                .padding(.horizontal, 18)
                .frame(minHeight: 64)
                .fieldBackground(focused: focus == .email)
                .accessibilityLabel("Email address")
            Text("Your email is only used to sign you in. Friends never see it.")
                .font(.footnote)
                .foregroundStyle(Theme.inkFaint)
        }
    }

    private var codeField: some View {
        TextField(String(repeating: "0", count: Self.codeLength), text: $code)
            .font(.stamp(size: 34))
            .tracking(10)
            .multilineTextAlignment(.center)
            .textContentType(.oneTimeCode)
            .keyboardType(.numberPad)
            .focused($focus, equals: .code)
            .frame(maxWidth: .infinity, minHeight: 68)
            .fieldBackground(focused: focus == .code)
            .accessibilityLabel("Code from the email")
            .onChange(of: code) { _, value in
                let digits = String(value.filter(\.isASCII).filter(\.isNumber).prefix(Self.codeLength))
                if digits != value { code = digits; return }
                if !digits.isEmpty { error = nil }
                // Six digits is the whole code, so sign in without another tap.
                if digits.count == Self.codeLength { Task { await verify() } }
            }
    }

    @ViewBuilder
    private var actions: some View {
        switch phase {
        case .address:
            Button {
                Task { await send() }
            } label: {
                if isWorking { ProgressView().tint(Theme.onYellow) } else { Text("Send code") }
            }
            .buttonStyle(.plate)
            .disabled(isWorking || !Self.looksLikeEmail(email))
        case .code:
            VStack(spacing: 6) {
                Button {
                    Task { await verify() }
                } label: {
                    if isWorking { ProgressView().tint(Theme.onYellow) } else { Text("Sign in") }
                }
                .buttonStyle(.plate)
                .disabled(isWorking || code.count < Self.codeLength)
                HStack {
                    TimelineView(.periodic(from: .now, by: 1)) { context in
                        let wait = Int(resendAt.timeIntervalSince(context.date).rounded(.up))
                        QuietButton(wait > 0 ? "New code in \(wait)s" : "Send a new code") {
                            Task { await send() }
                        }
                        .disabled(wait > 0 || isWorking)
                        .monospacedDigit()
                    }
                    QuietButton("Change email") {
                        code = ""
                        error = nil
                        phase = .address
                        focus = .email
                    }
                    .disabled(isWorking)
                }
            }
        }
    }

    // MARK: Actions

    private func send() async {
        guard !isWorking, Self.looksLikeEmail(email) else { return }
        isWorking = true
        error = nil
        defer { isWorking = false }
        do {
            sentTo = try await model.sendEmailCode(to: email)
            resendAt = .now.addingTimeInterval(Self.resendDelay)
            code = ""
            phase = .code
            focus = .code
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func verify() async {
        guard !isWorking, code.count == Self.codeLength else { return }
        isWorking = true
        error = nil
        defer { isWorking = false }
        do {
            try await model.signInWithEmail(sentTo, code: code)
            signedIn = true
            dismiss()
        } catch {
            self.error = error.localizedDescription
            code = ""
            focus = .code
        }
    }

    /// Enough to enable the button; the server checks properly.
    static func looksLikeEmail(_ value: String) -> Bool {
        let parts = value.trimmingCharacters(in: .whitespaces).split(separator: "@", omittingEmptySubsequences: false)
        return parts.count == 2 && !parts[0].isEmpty && parts[1].contains(".") && !parts[1].hasSuffix(".")
    }
}

private extension View {
    /// The add-friend sheet's field: a surface card with an ink edge while typing.
    func fieldBackground(focused: Bool) -> some View {
        background(Theme.surface, in: .rect(cornerRadius: 18, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(focused ? Theme.ink : Theme.line, lineWidth: focused ? 2 : 1)
            }
    }
}
