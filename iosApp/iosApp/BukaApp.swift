import Shared
import SwiftUI

@main
struct BukaIOSApp: App {
  var body: some Scene {
    WindowGroup { ComposeRoot().ignoresSafeArea() }
  }
}

private let store = Store()

private struct ComposeRoot: UIViewControllerRepresentable {
  func makeUIViewController(context: Context) -> UIViewController { MainViewControllerKt.MainViewController(shop: store) }
  func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
