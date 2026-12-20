//
//  Theme.swift
//  Screen And Steps
//
//  fit's "chalk and iron" look: a cool chalk-grey ground, deep steel ink, and the
//  competition bumper-plate colors as the only saturated hues. Here green is for
//  steps, blue for screen time, and yellow for the one main action and the crown.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

// MARK: - Color

extension Color {
    nonisolated init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }

    nonisolated init(light: UInt32, dark: UInt32) {
        #if canImport(UIKit)
        self.init(uiColor: UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light)
        })
        #else
        self.init(hex: light)
        #endif
    }
}

#if canImport(UIKit)
private extension UIColor {
    nonisolated convenience init(hex: UInt32) {
        self.init(red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255,
                  blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    }
}
#endif

nonisolated enum Theme {
    /// Chalk-dusted concrete by day, rubber flooring by night.
    static let ground = Color(light: 0xE9ECE8, dark: 0x15171A)
    static let surface = Color(light: 0xFAFBF9, dark: 0x1F2226)
    static let sunken = Color(light: 0xDDE1DC, dark: 0x0F1113)
    static let ink = Color(light: 0x13202D, dark: 0xECEFF1)
    static let inkSoft = Color(light: 0x5A6571, dark: 0x9AA4AE)
    static let inkFaint = Color(light: 0x98A1A9, dark: 0x5D656E)
    static let line = Color(light: 0xD2D7D1, dark: 0x2E3238)

    /// The 15 kg plate. Reserved for the one primary action on a screen, and the crown.
    static let yellow = Color(hex: 0xF4B400)
    static let onYellow = Color(hex: 0x13202D)
    /// Inverted card: ink ground with chalk text.
    static let inkCard = Color(light: 0x13202D, dark: 0x262B31)
    static let onInk = Color(hex: 0xEEF1EE)

    static let tint = Color(light: 0x1F4FBF, dark: 0x7FA2F5)
    static let up = Color(light: 0x1E7F48, dark: 0x4CC27F)
    static let down = Color(light: 0xBF3A2B, dark: 0xF2675A)

    /// The 10 kg plate: steps.
    static let steps = Color(light: 0x23924F, dark: 0x4CC27F)
    /// The 20 kg plate: screen time.
    static let screen = Color(light: 0x2456C8, dark: 0x6D93F2)
    /// The 25 kg plate: screen time over par.
    static let over = Color(light: 0xD23A2E, dark: 0xF0604F)
}

// MARK: - Type

extension Font {
    /// Expanded, heavy grotesque: the numerals stamped into iron plates.
    static func stamp(_ style: Font.TextStyle, _ weight: Font.Weight = .black) -> Font {
        .system(style, weight: weight).width(.expanded)
    }

    static func stamp(size: CGFloat, _ weight: Font.Weight = .black) -> Font {
        .system(size: size, weight: weight).width(.expanded)
    }
}

// MARK: - Buttons

/// The yellow bumper-plate button: the one main action on a screen.
struct PlateButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.stamp(.headline, .heavy))
            .foregroundStyle(Theme.onYellow)
            .frame(maxWidth: .infinity, minHeight: 58)
            .background(Theme.yellow, in: .rect(cornerRadius: 18, style: .continuous))
            .overlay {
                // The rubber edge of a bumper plate.
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(Theme.onYellow.opacity(0.12), lineWidth: 1)
            }
            .opacity(isEnabled ? 1 : 0.45)
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(duration: 0.25, bounce: 0.4), value: configuration.isPressed)
    }
}

/// A quieter full-width button on the sunken ground.
struct SunkenButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundStyle(Theme.ink)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(Theme.sunken, in: .rect(cornerRadius: 16, style: .continuous))
            .opacity(isEnabled ? 1 : 0.45)
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.spring(duration: 0.25, bounce: 0.4), value: configuration.isPressed)
    }
}

extension ButtonStyle where Self == PlateButtonStyle {
    static var plate: PlateButtonStyle { PlateButtonStyle() }
}

extension ButtonStyle where Self == SunkenButtonStyle {
    static var sunken: SunkenButtonStyle { SunkenButtonStyle() }
}

// MARK: - Pill picker

/// Segmented control in the app's own style: an ink pill slides to the selection.
struct PillPicker<Value: Hashable>: View {
    @Binding var selection: Value
    let options: [Value]
    let title: (Value) -> String

    @Namespace private var namespace

    var body: some View {
        HStack(spacing: 2) {
            ForEach(options, id: \.self) { option in
                let selected = option == selection
                Button {
                    selection = option
                } label: {
                    Text(title(option))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(selected ? Theme.ground : Theme.ink)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background {
                            if selected {
                                Capsule()
                                    .fill(Theme.ink)
                                    .matchedGeometryEffect(id: "pill", in: namespace)
                            }
                        }
                        .contentShape(.capsule)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
        .padding(3)
        .background(Theme.sunken, in: .capsule)
        .animation(.snappy(duration: 0.25), value: selection)
        .sensoryFeedback(.selection, trigger: selection)
    }
}

// MARK: - Section header

struct SectionTitle: View {
    let title: String
    var detail: String? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.stamp(.title3, .heavy))
                .foregroundStyle(Theme.ink)
            Spacer()
            if let detail {
                Text(detail)
                    .font(.subheadline)
                    .foregroundStyle(Theme.inkSoft)
            }
        }
    }
}

/// Steps, yellow, screen: three plates side by side, the app's mark.
struct BrandStripe: View {
    var height: CGFloat = 8

    var body: some View {
        HStack(spacing: 3) {
            ForEach([Theme.steps, Theme.yellow, Theme.screen].indices, id: \.self) { index in
                RoundedRectangle(cornerRadius: height / 2, style: .continuous)
                    .fill([Theme.steps, Theme.yellow, Theme.screen][index])
                    .frame(height: height)
            }
        }
        .accessibilityHidden(true)
    }
}

extension View {
    func screenBackground() -> some View {
        background(Theme.ground.ignoresSafeArea())
    }

    /// The standard white card.
    func card(padding: CGFloat = 20, radius: CGFloat = 24) -> some View {
        self.padding(padding)
            .background(Theme.surface, in: .rect(cornerRadius: radius, style: .continuous))
    }
}
