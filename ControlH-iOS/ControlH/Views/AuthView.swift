import SwiftUI

struct AuthView: View {
    @EnvironmentObject var authVM: AuthViewModel

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    // Logo
                    Image("logo")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 90, height: 90)
                        .clipShape(RoundedRectangle(cornerRadius: 18))
                        .shadow(radius: 6)
                        .padding(.top, 48)

                    Text(authVM.isLoginScreen ? "Iniciar Sesión" : "Registrarse")
                        .font(.title.bold())

                    // Form
                    VStack(spacing: 14) {
                        if !authVM.isLoginScreen {
                            FormField(title: "Nombre de usuario", text: $authVM.nickname)
                        }
                        FormField(title: "Email", text: $authVM.email, contentType: .emailAddress, keyboard: .emailAddress)
                        FormField(title: "Contraseña", text: $authVM.password, isSecure: true)
                    }
                    .padding(.horizontal)

                    // Messages
                    if let err = authVM.errorMessage {
                        Text(err)
                            .foregroundColor(.red)
                            .font(.footnote)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal)
                    }
                    if let ok = authVM.successMessage {
                        Text(ok)
                            .foregroundColor(.green)
                            .font(.footnote)
                            .padding(.horizontal)
                    }

                    // Primary action
                    Button {
                        if authVM.isLoginScreen { authVM.signIn() } else { authVM.signUp() }
                    } label: {
                        if authVM.isLoading {
                            ProgressView()
                                .frame(maxWidth: .infinity)
                                .padding()
                        } else {
                            Text(authVM.isLoginScreen ? "Entrar" : "Crear cuenta")
                                .font(.headline)
                                .frame(maxWidth: .infinity)
                                .padding()
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(authVM.isLoading)
                    .padding(.horizontal)

                    // Toggle login / signup
                    Button(authVM.isLoginScreen
                           ? "¿No tienes cuenta? Regístrate"
                           : "¿Ya tienes cuenta? Inicia sesión") {
                        authVM.toggleAuthScreen()
                    }
                    .font(.subheadline)

                    Spacer(minLength: 40)
                }
            }
            .navigationBarHidden(true)
        }
        .onChange(of: authVM.isAuthenticated) { authenticated in
            // Navigation is driven by SplashView / ContentView — no extra action needed here
        }
    }
}

// MARK: - Reusable form field

struct FormField: View {
    let title: String
    @Binding var text: String
    var contentType: UITextContentType? = nil
    var keyboard: UIKeyboardType = .default
    var isSecure = false

    var body: some View {
        Group {
            if isSecure {
                SecureField(title, text: $text)
            } else {
                TextField(title, text: $text)
                    .keyboardType(keyboard)
            }
        }
        .textContentType(contentType)
        .autocorrectionDisabled()
        .autocapitalization(.none)
        .padding()
        .background(Color(.secondarySystemBackground))
        .cornerRadius(10)
    }
}
