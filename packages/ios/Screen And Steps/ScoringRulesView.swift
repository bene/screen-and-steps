//
//  ScoringRulesView.swift
//  Screen And Steps
//
//  The rules, with worked examples.
//

import SwiftUI

struct ScoringRulesView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    VStack(alignment: .leading, spacing: 6) {
                        BrandStripe(height: 8).frame(width: 84)
                        Text("How points work")
                            .font(.stamp(.largeTitle))
                            .foregroundStyle(Theme.ink)
                            .padding(.top, 10)
                        Text("Steps earn points. Screen time costs them. One hour on your phone weighs as much as \(Fmt.steps(2_000)) steps.")
                            .foregroundStyle(Theme.inkSoft)
                    }

                    rule(color: Theme.steps, symbol: "figure.walk", value: "+1",
                         title: "For every 100 steps",
                         detail: "Counted up to \(Fmt.steps(Score.stepCap)) steps a day, from Apple Health.")
                    rule(color: Theme.screen, symbol: "iphone", value: "±1",
                         title: "For every 3 minutes under or over par",
                         detail: "Par is 4 hours of screen time a day. Stay under it and you earn up to 80 points; go over and you lose them. Not tracking? Every day counts as par.")

                    VStack(alignment: .leading, spacing: 12) {
                        SectionTitle(title: "Examples")
                        VStack(spacing: 0) {
                            example(steps: 10_000, minutes: 120)
                            Divider().overlay(Theme.line).padding(.leading, 16)
                            example(steps: 6_000, minutes: 360)
                            Divider().overlay(Theme.line).padding(.leading, 16)
                            example(steps: 14_000, minutes: 240)
                            Divider().overlay(Theme.line).padding(.leading, 16)
                            example(steps: 2_500, minutes: 480)
                        }
                        .background(Theme.surface, in: .rect(cornerRadius: 20, style: .continuous))
                    }

                    VStack(alignment: .leading, spacing: 12) {
                        SectionTitle(title: "The week and the crown")
                        VStack(alignment: .leading, spacing: 14) {
                            note(symbol: "calendar", "Your week is the last 7 days added up, today included. Each midnight the oldest day drops off, so there's no Monday reset.")
                            note(symbol: "crown.fill", "Beat every one of your friends over those 7 days and you wear the crown. Your friends see it next to your name, and so do their friends. A tie means no crown.")
                            note(symbol: "lock.fill", "Screen Time stays on your phone. The app learns only how many minutes, never which apps, and counts in 5-minute steps.")
                        }
                        .card(padding: 18, radius: 20)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 32)
            }
            .screenBackground()
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }

    private func rule(color: Color, symbol: String, value: String, title: String, detail: String) -> some View {
        HStack(alignment: .top, spacing: 16) {
            VStack(spacing: 6) {
                Image(systemName: symbol)
                    .font(.headline)
                    .foregroundStyle(color)
                Text(value)
                    .font(.stamp(.title2))
                    .foregroundStyle(Theme.ink)
            }
            .frame(width: 64, height: 72)
            .background(color.opacity(0.14), in: .rect(cornerRadius: 16, style: .continuous))
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.stamp(.headline, .heavy))
                    .foregroundStyle(Theme.ink)
                Text(detail)
                    .font(.subheadline)
                    .foregroundStyle(Theme.inkSoft)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .card(padding: 14, radius: 22)
        .accessibilityElement(children: .combine)
    }

    private func example(steps: Int, minutes: Int) -> some View {
        let stepPoints = Score.stepPoints(steps), screenPoints = Score.screenPoints(minutes)
        let total = stepPoints + screenPoints
        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text("\(Fmt.steps(steps)) steps, \(Fmt.minutes(minutes))")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.ink)
                Text("\(Fmt.signed(stepPoints)) for steps, \(Fmt.signed(screenPoints)) for screen time")
                    .font(.footnote.monospacedDigit())
                    .foregroundStyle(Theme.inkSoft)
            }
            Spacer()
            Text(Fmt.points(total))
                .font(.stamp(.title3, .heavy))
                .foregroundStyle(total < 0 ? Theme.down : Theme.ink)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .accessibilityElement(children: .combine)
    }

    private func note(symbol: String, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: symbol)
                .font(.subheadline.weight(.bold))
                .foregroundStyle(symbol == "crown.fill" ? Theme.yellow : Theme.ink)
                .frame(width: 22)
            Text(text)
                .font(.subheadline)
                .foregroundStyle(Theme.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

#Preview {
    ScoringRulesView()
}
