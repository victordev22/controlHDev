import SwiftUI

// Root tab container — replaces BottomNavigationBar + NavHost in Compose
struct MainTabView: View {
    @EnvironmentObject var authVM: AuthViewModel
    @StateObject private var homeVM    = HomeViewModel()
    @StateObject private var controlVM = ControlViewModel()

    var body: some View {
        TabView {
            // Home tab
            NavigationStack {
                HomeView()
                    .environmentObject(homeVM)
                    .environmentObject(controlVM)
            }
            .tabItem {
                Label("Home", systemImage: "house.fill")
            }

            // Horas list tab
            NavigationStack {
                ListHorasView()
            }
            .tabItem {
                Label("Horas", systemImage: "list.bullet")
            }

            // Admin-only tabs
            if authVM.currentUser?.isAdmin == true {
                NavigationStack {
                    ListUserView()
                }
                .tabItem {
                    Label("Usuarios", systemImage: "person.2.fill")
                }

                NavigationStack {
                    IncidenciaView()
                }
                .tabItem {
                    Label("Incidencias", systemImage: "ant.fill")
                }
            }

            // Logout tab
            LogoutTab()
                .tabItem {
                    Label("Salir", systemImage: "rectangle.portrait.and.arrow.right")
                }
        }
    }
}

// Dedicated tab that triggers logout immediately
private struct LogoutTab: View {
    @EnvironmentObject var authVM: AuthViewModel

    var body: some View {
        // Shown only as a tap target; the view itself is blank
        Color.clear
            .onAppear { authVM.logout() }
    }
}
