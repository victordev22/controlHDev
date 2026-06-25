package com.example.controlh

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import net.openid.appauth.*

class LoginActivity : ComponentActivity() {

    private lateinit var authService: AuthorizationService
    private lateinit var authState: AuthState
    
    // Configuración equivalente a tu objeto 'new Keycloak(...)' en React
    // TODO: Reemplaza TU_REALM con tu realm real
    private val keycloakUrl = "https://keycloak.meta4bim.com/auth/realms/bim6d/protocol/openid-connect"
    private val clientId = "client-movil"
    private val redirectUri = Uri.parse("meta4bim://oauth")

    private val authLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (data != null) {
            val response = AuthorizationResponse.fromIntent(data)
            val exception = AuthorizationException.fromIntent(data)

            // Actualizar el estado de la autenticación
            authState.update(response, exception)

            if (response != null) {
                Log.d("KeycloakAndroid", "¡Autenticación en navegador exitosa! Intercambiando código por token...")
                
                // 5. Intercambiar el código recibido por los Tokens definitivos (Access Token, Refresh Token)
                authService.performTokenRequest(
                    response.createTokenExchangeRequest()
                ) { tokenResponse, tokenException ->
                    authState.update(tokenResponse, tokenException)
                    
                    if (tokenResponse != null) {
                        // ¡LOGUEADO CON ÉXITO!
                        val accessToken = authState.accessToken
                        
                        Log.i("KeycloakAndroid", "¡Logueado con éxito!")
                        Log.i("KeycloakAndroid", "Token JWT de acceso: $accessToken")
                        
                        // Guardar el estado completo de autenticación
                        TokenManager.saveAuthState(authState)
                        
                        // Navegar a MainActivity limpiando la pila
                        val intent = Intent(this, MainActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    } else {
                        Log.e("KeycloakAndroid", "Error al obtener el token: ${tokenException?.message}")
                    }
                }
            } else {
                Log.e("KeycloakAndroid", "El usuario canceló o hubo un fallo en el navegador: ${exception?.message}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        authService = AuthorizationService(this)
        authState = AuthState() // Almacenará el estado de los tokens

        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            iniciarLoginKeycloak()
        }
    }

    private fun iniciarLoginKeycloak() {
        // 1. Configurar los endpoints de Keycloak
        val serviceConfig = AuthorizationServiceConfiguration(
            Uri.parse("$keycloakUrl/auth"),  // Authorization Endpoint
            Uri.parse("$keycloakUrl/token")  // Token Endpoint
        )

        // 2. Construir la petición de autorización
        val authRequest = AuthorizationRequest.Builder(
            serviceConfig,
            clientId,
            ResponseTypeValues.CODE,
            redirectUri
        ).setPrompt("login") // <--- FUERZA A PEDIR CREDENCIALES SIEMPRE
         .setScope("openid profile email")
         .build()

        // 3. Lanzar el navegador para que el usuario ponga sus credenciales
        val authIntent = authService.getAuthorizationRequestIntent(authRequest)
        authLauncher.launch(authIntent)
    }

    override fun onDestroy() {
        super.onDestroy()
        authService.dispose() // Liberar recursos de la librería
    }
}
