import Foundation

// Shared singleton for cross-cutting app state (APNs token, etc.)
final class AppState: ObservableObject {
    static let shared = AppState()
    private init() {}

    // APNs device token — set by AppDelegate / SwiftUI onReceive(.remoteNotification)
    var deviceToken: String?
}
