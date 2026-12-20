//
//  ScreenTimePicker.swift
//  Screen And Steps
//
//  Apple's app picker, with a note on choosing fairly. The choice stays on this phone:
//  the app only ever sees opaque tokens, never app names.
//

import FamilyControls
import SwiftUI

struct ScreenTimePickerModifier: ViewModifier {
    @Environment(AppModel.self) private var model
    @Binding var isPresented: Bool
    @State private var selection = FamilyActivitySelection()

    func body(content: Content) -> some View {
        content
            .familyActivityPicker(
                headerText: "Turn on “All Apps & Categories” for a fair score. Friends see whether you count everything.",
                footerText: "Only the minutes leave your phone, never which apps you used.",
                isPresented: $isPresented,
                selection: $selection
            )
            .onChange(of: isPresented) { _, presented in
                if presented {
                    selection = model.screenTime.selection
                } else if selection != model.screenTime.selection {
                    model.screenTime.choose(selection)
                    Task { await model.refresh() }
                }
            }
    }
}

extension View {
    func screenTimePicker(isPresented: Binding<Bool>) -> some View {
        modifier(ScreenTimePickerModifier(isPresented: isPresented))
    }
}
