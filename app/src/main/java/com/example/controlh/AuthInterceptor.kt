package com.example.controlh

import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        
        // Intentamos obtener el token más fresco del AuthState
        val authState = TokenManager.getAuthState()
        val token = authState?.accessToken ?: TokenManager.getToken()

        val requestBuilder = originalRequest.newBuilder()

        token?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }

        val response = chain.proceed(requestBuilder.build())

        if (response.code == 401) {
            // El token ya no sirve para el servidor, lo borramos de SharedPreferences
            TokenManager.clearToken()
        }

        return response
    }
}
