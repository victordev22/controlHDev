package com.example.controlh

import android.app.Application
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.controlh.data.LoginRequest
import com.example.controlh.data.SignupRequest
import com.example.controlh.data.User
import com.example.controlh.navigation.AppScreens
 import com.example.controlh.RetrofitClient // RetrofitClient is already referenced below
import com.example.controlh.data.Role
import com.example.controlh.data.UserFull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password

    private val _nickname = MutableStateFlow("")
    val nickname: StateFlow<String> = _nickname

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage

    private val _isLoginScreen = MutableStateFlow(true)
    val isLoginScreen: StateFlow<Boolean> = _isLoginScreen

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated

    private val _protectedResourceData = MutableStateFlow<String?>(null)
    val protectedResourceData: StateFlow<String?> = _protectedResourceData

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    private val _userData = MutableStateFlow<UserFull?>(null)

    val userData: StateFlow<UserFull?> = _userData

    init {
        val token = TokenManager.getToken()
        _isAuthenticated.value = token != null
        Log.d("AuthViewModelflash", "AuthViewModel initialized. isAuthenticated: ${_isAuthenticated.value}")

        if (token != null) {
            parseTokenAndPopulateUser(token)
            fetchCurrentUser()
        }
    }

    private fun parseTokenAndPopulateUser(token: String) {
        try {
            val parts = token.split(".")
            if (parts.size < 2) return
            
            val payload = String(Base64.decode(parts[1], Base64.URL_SAFE))
            val json = JSONObject(payload)
            
            val email = json.optString("email", "")
            val nickname = json.optString("preferred_username", json.optString("sub", ""))
            
            val roles = mutableListOf<Role>()
            
            // Extract roles from realm_access.roles (Standard Keycloak format)
            val realmAccess = json.optJSONObject("realm_access")
            val rolesArray = realmAccess?.optJSONArray("roles")
            if (rolesArray != null) {
                for (i in 0 until rolesArray.length()) {
                    roles.add(Role(rolesArray.getString(i)))
                }
            }
            
            val user = User(nickname = nickname, email = email, roles = roles, role = roles.firstOrNull { it.erole == "ROLE_ADMIN" }?.erole ?: roles.firstOrNull()?.erole)
            _currentUser.value = user
            
            // Populate userData with basic info too
            _userData.value = UserFull(
                id = 0,
                nickname = nickname,
                email = email,
                password = "",
                on_control = "00:00:00",
                of_control = "00:00:00",
                roles = roles,
                role = roles.firstOrNull { it.erole == "ROLE_ADMIN" }?.erole ?: roles.firstOrNull()?.erole
            )
            
            Log.d("AuthViewModel", "User populated from Keycloak Token: $nickname")
        } catch (e: Exception) {
            Log.e("AuthViewModel", "Error parsing Keycloak token", e)
        }
    }

    fun onEmailChange(newEmail: String) { _email.value = newEmail }
    fun onPasswordChange(newPassword: String) { _password.value = newPassword }
    fun onNicknameChange(newNickname: String) { _nickname.value = newNickname }

    fun toggleAuthScreen() {
        _isLoginScreen.value = !_isLoginScreen.value
        _errorMessage.value = null
        _successMessage.value = null
        _email.value = ""
        _password.value = ""
        _nickname.value = ""
    }

    fun signIn(navController: NavController) {
        _isLoading.value = true
        _errorMessage.value = null
        _successMessage.value = null
        viewModelScope.launch {
            try {
                val request = LoginRequest(email.value, password.value)
                val response = RetrofitClient.instanceA.login(request)
                if (response.isSuccessful) {
                    val jwtResponse = response.body()
                    jwtResponse?.let {
                        TokenManager.saveToken(it.token)
                        _isAuthenticated.value = true
                        _successMessage.value = "${it.email} signed in successfully!"
                        Log.d("AuthViewModel", "Login Success. Token saved.")

                        // ❌ REMOVED: Manual User object creation and MyApp update.
                        // The full profile is fetched immediately after.

                        // ✨ IMPROVEMENT 2: Fetch the complete, definitive user profile
                        fetchCurrentUser()

//                        navController.navigate(AppScreens.Home.route) {
//                            popUpTo(AppScreens.Auth.route) { inclusive = true }
//                        }
                    } ?: run {
                        _errorMessage.value = "Login successful, but no JWT received."
                    }
                } else {
                    _errorMessage.value = response.errorBody()?.string() ?: "Login failed!"
                    Log.e("AuthViewModel", "Login Error: ${response.errorBody()?.string()}")
                }
            } catch (e: Exception) {
                _errorMessage.value = "Network error: ${e.message}"
                Log.e("AuthViewModel", "Login Exception: ${e.message}", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signUp(navController: NavController) {
        _isLoading.value = true
        _errorMessage.value = null
        _successMessage.value = null
        viewModelScope.launch {
            try {
                val request = SignupRequest(nickname.value, email.value, password.value)
                val response = RetrofitClient.instanceA.signup(request)

                if (response.isSuccessful) {
                    // Ahora .string() extraerá "Account registered." sin errores
                    val rawMessage = response.body()?.string() ?: "Signup successful!"
                    _successMessage.value = rawMessage
                    Log.d("AuthViewModel", "Signup Success: $rawMessage")
                    _isLoginScreen.value = true
                } else {
                    // IMPORTANTE: Guardamos el errorBody en una variable para no consumirlo dos veces
                    val errorMsg = response.errorBody()?.string() ?: "Signup failed!"
                    _errorMessage.value = errorMsg
                    Log.e("AuthViewModel", "Signup Error: $errorMsg")
                }
            } catch (e: Exception) {
                _errorMessage.value = "Network error: ${e.message}"
                Log.e("AuthViewModel", "Signup Exception: ${e.message}", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getProtectedData() {
        _isLoading.value = true
        _protectedResourceData.value = null
        _errorMessage.value = null
        viewModelScope.launch {
            try {
                // The RetrofitClient instance will handle adding the token
                val response = RetrofitClient.instanceA.getProtectedResource()
                if (response.isSuccessful) {
                    _protectedResourceData.value = response.body() ?: "Protected resource data received."
                    _successMessage.value = "Protected data fetched successfully!"
                } else {
                    _errorMessage.value = response.errorBody()?.string() ?: "Failed to fetch protected data."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Network error fetching protected data: ${e.message}"
                Log.e("AuthViewModel", "Protected Data Exception: ${e.message}", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun clearLocalSession() {
        TokenManager.clearToken()
        _isAuthenticated.value = false
        _currentUser.value = null
        _userData.value = null
        _email.value = ""
        _password.value = ""
        _nickname.value = ""
        _isLoginScreen.value = true
        Log.d("AuthViewModel", "Sesión local limpiada por token inválido.")
    }

    fun fetchCurrentUser() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                Log.d("AuthViewModel", "Fetching user info from /auth/me...")

                // 1. Obtenemos la información definitiva del usuario desde /auth/me
                val responseMe = RetrofitClient.instanceA.getRawCurrentUserJson()
                
                if (responseMe.isSuccessful) {
                    val userMe = responseMe.body()
                    Log.d("AuthViewModel", "/auth/me Success: $userMe")

                    if (userMe != null) {
                        val currentEmail = userMe.email ?: _currentUser.value?.email ?: ""
                        
                        // Mapeamos los roles de String a objetos Role
                        val mappedRoles = userMe.roles?.map { Role(it) } ?: emptyList()
                        
                        // Determinamos el rol principal (Prioridad ADMIN)
                        val principalRole = if (mappedRoles.any { it.erole == "ROLE_ADMIN" }) "ROLE_ADMIN" else "ROLE_USER"

                        val updatedUser = User(
                            nickname = userMe.nickname ?: "",
                            email = currentEmail,
                            roles = mappedRoles,
                            role = principalRole
                        )

                        // 2. Actualizamos los estados globales
                        _currentUser.value = updatedUser
                        
                        // También actualizamos UserFull por compatibilidad con otras vistas
                        _userData.value = UserFull(
                            id = 0,
                            nickname = userMe.nickname,
                            email = currentEmail,
                            password = "",
                            on_control = "00:00:00", // Valor por defecto si no viene en /me
                            of_control = userMe.of_control ?: "00:00:00",
                            roles = mappedRoles,
                            role = principalRole
                        )
                        
                        MyApp.updateCurrentUser(updatedUser)
                        Log.i("AuthViewModel", "User sync complete. Role: $principalRole")

                        // Persistir nickname y email para el NotificationWorker
                        userMe.nickname?.let { TokenManager.saveNickname(it) }

                        // /auth/me no devuelve of_control — lo obtenemos del endpoint de detalle
                        try {
                            val responseUser = RetrofitClient.instanceA.getUserByEmail(currentEmail)
                            if (responseUser.isSuccessful) {
                                val userFull = responseUser.body()
                                val ofControl = userFull?.of_control
                                if (!ofControl.isNullOrBlank()) {
                                    TokenManager.saveOfControl(ofControl)
                                    Log.i("AuthViewModel", "of_control guardado: $ofControl")
                                    // Actualizar _userData con el valor real
                                    _userData.value = _userData.value?.copy(of_control = ofControl)
                                }
                            } else {
                                Log.w("AuthViewModel", "getUserByEmail error: ${responseUser.code()}")
                            }
                        } catch (e: Exception) {
                            Log.w("AuthViewModel", "Error obteniendo of_control: ${e.message}")
                        }

                        // 3. Vincular con Novu (Notificaciones) usando el email confirmado
                        com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                NovuManager.vincularDispositivo(currentEmail, task.result)
                            }
                        }
                    }
                } else {
                    Log.e("AuthViewModel", "Error en /auth/me: ${responseMe.code()}")
                    if (responseMe.code() == 401) {
                        clearLocalSession()
                    }
                }

            } catch (e: Exception) {
                Log.e("AuthViewModel", "Error crítico en sincronización /auth/me: ${e.message}", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun handleInvalidUserSession(navController: NavController) {
        viewModelScope.launch {
            TokenManager.clearToken()
            _isAuthenticated.value = false
            _successMessage.value = "Session expired. Please log in again."
            _protectedResourceData.value = null
            // Clear current user state on forced logout
            _currentUser.value = null
            _userData.value = null // También limpiamos UserFull
            _email.value = ""
            _password.value = ""
            _nickname.value = ""
            _isLoginScreen.value = true
            Log.d("AuthViewModel", "Invalid session handled. Token cleared.")

            // Navega al login
            navController.navigate(AppScreens.Auth.route) {
                // Esto es crucial: asegura que la pila de navegación se limpia y la
                // HomeScreen no está en la pila para volver a ella.
                popUpTo(AppScreens.Home.route) { inclusive = true }
            }
        }
    }

    fun logout(navController: NavController) {
        viewModelScope.launch {
            TokenManager.clearToken()
            _isAuthenticated.value = false
            _successMessage.value = "You have been logged out."
            _protectedResourceData.value = null
            // Clear current user state on logout
            _currentUser.value = null
            _email.value = ""
            _password.value = ""
            _nickname.value = ""
            _isLoginScreen.value = true
            Log.d("AuthViewModel", "Logged out. Token cleared.")
            navController.navigate(AppScreens.Auth.route) {
                popUpTo(AppScreens.Home.route) { inclusive = true }
            }
        }
    }
}