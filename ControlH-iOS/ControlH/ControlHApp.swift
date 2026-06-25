import SwiftUI
import UserNotifications

@main
struct ControlHApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @StateObject private var authVM = AuthViewModel()

    var body: some Scene {
        WindowGroup {
            SplashView()
                .environmentObject(authVM)
                .onChange(of: authVM.isAuthenticated) { authenticated in
                    if authenticated {
                        NotificationManager.shared.scheduleNextCheck()
                    }
                }
        }
    }
}

// MARK: - AppDelegate

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // Register background task
        NotificationManager.shared.registerBackgroundTask()

        // Request notification permission
        NotificationManager.shared.requestNotificationPermission()

        // Register for remote notifications (APNs)
        application.registerForRemoteNotifications()

        UNUserNotificationCenter.current().delegate = self
        return true
    }

    // APNs token received
    func application(_ application: UIApplication,
                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        let token = deviceToken.map { String(format: "%02.2hhx", $0) }.joined()
        AppState.shared.deviceToken = token
    }

    func application(_ application: UIApplication,
                     didFailToRegisterForRemoteNotificationsWithError error: Error) {
        // APNs registration failed — local-only notifications still work
    }

    // Show notification even when app is in foreground
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }
}
