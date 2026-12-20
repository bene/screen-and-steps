//
//  ScoreParts.swift
//  Screen And Steps
//
//  Pieces of the score shared by the app and the widgets.
//

import SwiftUI

/// Progress toward the 10,000-step goal.
struct StepsBar: View {
    let steps: Int
    var height: CGFloat = 8
    var track: Color = Theme.sunken

    var body: some View {
        GeometryReader { proxy in
            let fraction = min(Double(steps) / Double(Score.stepGoal), 1)
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule()
                    .fill(Theme.steps)
                    .frame(width: max(fraction > 0 ? height : 0, proxy.size.width * fraction))
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}

/// Screen time on a 0–8 hour track with par at the middle. Under par fills blue; the part
/// over par turns red.
struct ScreenBar: View {
    let minutes: Int?
    var height: CGFloat = 8
    var track: Color = Theme.sunken
    var parColor: Color = Theme.ink

    private static let span = Double(Score.parMinutes * 2)

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            let value = Double(minutes ?? 0)
            let under = min(value, Double(Score.parMinutes)) / Self.span
            let over = max(0, min(value, Self.span) - Double(Score.parMinutes)) / Self.span
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                if minutes != nil {
                    HStack(spacing: 0) {
                        Rectangle().fill(Theme.screen).frame(width: width * under)
                        Rectangle().fill(Theme.over).frame(width: width * over)
                    }
                    .frame(width: max(value > 0 ? height : 0, width * (under + over)), alignment: .leading)
                    .clipShape(.capsule)
                }
                // Par: the 4-hour mark.
                RoundedRectangle(cornerRadius: 1)
                    .fill(parColor)
                    .frame(width: 2, height: height + 6)
                    .offset(x: width / 2 - 1)
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}

/// A week of days as stacked plates: green for step points, blue for screen points earned
/// under par, red hanging below the line for points lost over it.
struct WeekBars: View {
    let days: [DayStat]
    var highlightLast = true
    var showsScores = true
    var height: CGFloat = 92
    var selected: String? = nil

    var body: some View {
        let parts = days.map { (steps: Score.stepPoints($0.steps), screen: Score.screenPoints($0.screenMinutes)) }
        let maxUp = max(1, parts.map { $0.steps + max($0.screen, 0) }.max() ?? 1)
        let maxDown = parts.map { -min($0.screen, 0) }.max() ?? 0
        let downHeight: CGFloat = maxDown > 0 ? min(22, height * 0.25) : 0
        let upHeight = height - downHeight
        let perPoint = upHeight / CGFloat(maxUp)
        let downPerPoint = maxDown > 0 ? min(perPoint, downHeight / CGFloat(maxDown)) : 0

        HStack(alignment: .top, spacing: 0) {
            ForEach(Array(days.enumerated()), id: \.element.id) { index, day in
                let part = parts[index]
                let isLast = highlightLast && index == days.count - 1
                let isSelected = selected == day.date
                VStack(spacing: 6) {
                    if showsScores {
                        Text(Fmt.points(day.score))
                            .font(.caption2.weight(.bold).monospacedDigit())
                            .foregroundStyle(day.score < 0 ? Theme.down : isLast || isSelected ? Theme.ink : Theme.inkSoft)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    VStack(spacing: 2) {
                        Spacer(minLength: 0)
                        if part.screen > 0 {
                            plate(Theme.screen, CGFloat(part.screen) * perPoint)
                        }
                        if part.steps > 0 {
                            plate(Theme.steps, CGFloat(part.steps) * perPoint)
                        }
                        if part.steps == 0 && part.screen <= 0 {
                            Capsule().fill(Theme.line).frame(width: 4, height: 10)
                        }
                    }
                    .frame(height: upHeight)
                    .overlay(alignment: .bottom) {
                        Rectangle().fill(Theme.line).frame(height: 1).offset(y: 1)
                    }
                    if downHeight > 0 {
                        VStack(spacing: 0) {
                            if part.screen < 0 {
                                plate(Theme.over, CGFloat(-part.screen) * downPerPoint)
                            }
                            Spacer(minLength: 0)
                        }
                        .frame(height: downHeight)
                        .padding(.top, -4)
                    }
                    Text(Fmt.weekday(day.date, style: .narrow))
                        .font(.caption.weight(isLast ? .heavy : .medium))
                        .foregroundStyle(isLast ? Theme.onYellow : Theme.inkSoft)
                        .frame(width: 26, height: 22)
                        .background {
                            if isLast { Capsule().fill(Theme.yellow) }
                            else if isSelected { Capsule().fill(Theme.sunken) }
                        }
                }
                .frame(maxWidth: .infinity)
                .opacity(selected == nil || isSelected ? 1 : 0.55)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Fmt.weekday(day.date, style: .wide))
                .accessibilityValue("\(Fmt.points(day.score)) points. \(Fmt.steps(day.steps)) steps, screen time \(Fmt.spokenMinutes(day.screenMinutes))")
            }
        }
    }

    private func plate(_ color: Color, _ height: CGFloat) -> some View {
        RoundedRectangle(cornerRadius: 3, style: .continuous)
            .fill(color)
            .frame(width: 24, height: max(3, height))
    }
}

/// "Steps · 8,412 · +84" with a pip in the metric's color.
struct MetricLine: View {
    enum Kind { case steps, screen }

    let kind: Kind
    let value: String
    let points: Int?
    var onInk = false

    var body: some View {
        HStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 2, style: .continuous)
                .fill(kind == .steps ? Theme.steps : Theme.screen)
                .frame(width: 4, height: 14)
            Text(kind == .steps ? "Steps" : "Screen time")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(onInk ? Theme.onInk.opacity(0.75) : Theme.inkSoft)
            Spacer(minLength: 6)
            Text(value)
                .font(.subheadline.weight(.semibold).monospacedDigit())
                .foregroundStyle(onInk ? Theme.onInk : Theme.ink)
            if let points {
                Text(Fmt.signed(points))
                    .font(.subheadline.weight(.heavy).monospacedDigit())
                    .foregroundStyle(points < 0 ? Theme.over : onInk ? Theme.onInk : Theme.ink)
                    .frame(minWidth: 44, alignment: .trailing)
                    .contentTransition(.numericText(value: Double(points)))
            }
        }
    }
}
