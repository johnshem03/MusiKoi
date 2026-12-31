import SwiftUI

@main
struct MusiKoiApp: App {
    @StateObject private var viewModel = PlayerViewModel()

    var body: some Scene {
        WindowGroup {
            PlayerScreen()
                .environmentObject(viewModel)
                .background(MusiKoiColors.canvas)
        }
    }
}
