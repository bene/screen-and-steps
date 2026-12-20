//
//  Avatar.swift
//  Screen And Steps
//
//  An emoji on a tinted disc, with the crown when they lead their friends.
//

import SwiftUI

/// Avatar colors. The server's invite page uses the same order (`lib/pages.ts`).
nonisolated enum Palette {
    static let colors: [Color] = [
        Color(light: 0xD23A2E, dark: 0xF0604F), // red
        Color(light: 0x2456C8, dark: 0x6D93F2), // blue
        Color(light: 0xD99A00, dark: 0xF4B400), // yellow
        Color(light: 0x23924F, dark: 0x4CC27F), // green
        Color(light: 0x0B8E9C, dark: 0x3EC3CF), // teal
        Color(light: 0x6E4FE0, dark: 0x9F86F7), // purple
        Color(light: 0xE0661A, dark: 0xF58A45), // orange
        Color(light: 0xD5547C, dark: 0xF184A6), // pink
    ]

    static func color(_ index: Int) -> Color {
        colors[((index % colors.count) + colors.count) % colors.count]
    }

    static let avatars = ["🦊", "🐢", "🦄", "🐙", "🐼", "🦁", "🐸", "🐧", "🦉", "🐝", "🐬", "🦒",
                          "🐨", "🐯", "🦥", "🦦", "🐳", "🦩", "🐌", "🦔", "🐲", "🌵", "🍄", "🔥"]
}

struct AvatarView: View {
    let emoji: String
    let color: Int
    var size: CGFloat = 40
    var crowned = false

    var body: some View {
        Text(emoji)
            .font(.system(size: size * 0.52))
            .frame(width: size, height: size)
            .background(Palette.color(color).opacity(0.2), in: .circle)
            .overlay(alignment: .top) {
                if crowned {
                    CrownBadge(size: size * 0.46)
                        .offset(x: size * 0.3, y: -size * 0.2)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .accessibilityHidden(true)
    }
}

/// The crown: a yellow disc with an ink crown, tilted like it was just put on.
struct CrownBadge: View {
    var size: CGFloat = 20

    var body: some View {
        Image(systemName: "crown.fill")
            .font(.system(size: size * 0.52, weight: .bold))
            .foregroundStyle(Theme.onYellow)
            .frame(width: size, height: size)
            .background(Theme.yellow, in: .circle)
            .overlay(Circle().strokeBorder(Theme.surface, lineWidth: max(1.5, size * 0.09)))
            .rotationEffect(.degrees(14))
            .accessibilityLabel("Crowned")
    }
}

/// A name with the crown symbol after it when they lead all their friends.
struct NameLabel: View {
    let name: String
    var crowned = false
    var isMe = false
    var font: Font = .body.weight(.semibold)

    var body: some View {
        HStack(spacing: 5) {
            Text(name)
                .lineLimit(1)
            if crowned {
                Image(systemName: "crown.fill")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(Theme.yellow)
                    .accessibilityLabel("leads all their friends")
            }
            if isMe {
                Text("You")
                    .font(.caption2.weight(.heavy))
                    .foregroundStyle(Theme.inkSoft)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .background(Theme.sunken, in: .capsule)
            }
        }
        .font(font)
    }
}
