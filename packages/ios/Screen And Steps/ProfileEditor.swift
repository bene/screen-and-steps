//
//  ProfileEditor.swift
//  Screen And Steps
//
//  Name, emoji and color, with a preview of how friends will see you. Used in onboarding
//  and in Settings.
//

import SwiftUI

struct ProfileEditor: View {
    @Binding var name: String
    @Binding var avatar: String
    @Binding var color: Int
    @FocusState.Binding var nameFocused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 22) {
            preview

            VStack(alignment: .leading, spacing: 8) {
                Text("Name")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Theme.inkSoft)
                TextField("What friends call you", text: $name)
                    .font(.title3.weight(.semibold))
                    .textContentType(.givenName)
                    .submitLabel(.done)
                    .focused($nameFocused)
                    .padding(.horizontal, 16)
                    .frame(minHeight: 54)
                    .background(Theme.surface, in: .rect(cornerRadius: 16, style: .continuous))
                    .overlay {
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .strokeBorder(nameFocused ? Theme.ink : Theme.line, lineWidth: nameFocused ? 2 : 1)
                    }
                    .onChange(of: name) { _, value in
                        if value.count > 24 { name = String(value.prefix(24)) }
                    }
            }

            VStack(alignment: .leading, spacing: 10) {
                Text("Avatar")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Theme.inkSoft)
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 6), spacing: 8) {
                    ForEach(Palette.avatars, id: \.self) { emoji in
                        let selected = emoji == avatar
                        Button {
                            avatar = emoji
                        } label: {
                            Text(emoji)
                                .font(.system(size: 26))
                                .frame(maxWidth: .infinity, minHeight: 48)
                                .background(selected ? Palette.color(color).opacity(0.22) : Theme.surface,
                                            in: .rect(cornerRadius: 14, style: .continuous))
                                .overlay {
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .strokeBorder(selected ? Palette.color(color) : .clear, lineWidth: 2)
                                }
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
                HStack(spacing: 0) {
                    ForEach(Palette.colors.indices, id: \.self) { index in
                        let selected = index == color
                        Button {
                            color = index
                        } label: {
                            Circle()
                                .fill(Palette.colors[index])
                                .frame(width: 30, height: 30)
                                .overlay {
                                    if selected {
                                        Circle().strokeBorder(Theme.ground, lineWidth: 3)
                                        Circle().strokeBorder(Palette.colors[index], lineWidth: 1).padding(-3)
                                    }
                                }
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Color \(index + 1)")
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
            }
        }
        .sensoryFeedback(.selection, trigger: avatar)
        .sensoryFeedback(.selection, trigger: color)
        .animation(.snappy, value: color)
    }

    /// A leaderboard row as friends will see it.
    private var preview: some View {
        HStack(spacing: 12) {
            Text("1")
                .font(.stamp(.headline, .heavy))
                .foregroundStyle(Theme.inkSoft)
                .frame(width: 28)
            AvatarView(emoji: avatar, color: color, size: 48, crowned: true)
            VStack(alignment: .leading, spacing: 3) {
                NameLabel(name: name.trimmingCharacters(in: .whitespaces).isEmpty ? "Your name" : name, crowned: true)
                    .foregroundStyle(Theme.ink)
                Text("How friends see you")
                    .font(.footnote)
                    .foregroundStyle(Theme.inkSoft)
            }
            Spacer()
            Text("142")
                .font(.stamp(.title3, .heavy))
                .foregroundStyle(Theme.ink)
        }
        .padding(14)
        .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}
