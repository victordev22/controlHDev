package com.example.controlh

import com.example.controlh.Constants
import com.example.controlh.service.AuthService
import com.example.controlh.service.ControlService
import com.example.controlh.service.IncidenciaService
import com.example.controlh.TokenManager
import com.google.gson.GsonBuilder
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * A Singleton object to manage the Retrofit instances for different services.
 * This ensures that a single OkHttpClient with our interceptors is used for all API calls.
 */
object RetrofitClient {

    private val gson = GsonBuilder()
        .setDateFormat("yyyy-MM-dd'T'HH:mm:ss")
        .create()

    // An Interceptor that adds the JWT token to the 'Authorization' header.
    private val authInterceptor = Interceptor { chain ->
        val token = TokenManager.getToken()
        println("Using token: $token")
        val originalRequest = chain.request()

        val requestWithAuth = if (token != null) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            // If there's no token, proceed with the original request.
            originalRequest
        }
        chain.proceed(requestWithAuth)
    }

    // A logging interceptor to see detailed request and response information.
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    // The OkHttpClient instance, configured with our interceptors.
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor) // Add the logging interceptor here
        // ❌ DANGEROUS: Temporarily bypasses SSL checks for development
        .hostnameVerifier { _, _ -> true }
        // You would also need to set a TrustManager that accepts all certs here
        .build()

    // Retrofit instance for AUTH (https://auth.meta4bim.com/)
    private val retrofitAuth = Retrofit.Builder()
        .baseUrl(Constants.BASE_AUTH)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .client(okHttpClient)
        .build()

    // Retrofit instance for CONTROL (https://control.meta4bim.com/)
    private val retrofitControl = Retrofit.Builder()
        .baseUrl(Constants.BASE_URL)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .client(okHttpClient)
        .build()

    // Instance for ControlService (Points to BASE_URL)
    val instance: ControlService by lazy {
        retrofitControl.create(ControlService::class.java)
    }

    // Instance for AuthService (Points to BASE_AUTH)
    val instanceA: AuthService by lazy {
        retrofitAuth.create(AuthService::class.java)
    }

    // Instance for IncidenciaService (Points to BASE_AUTH)
    val instanceIncidencias: IncidenciaService by lazy {
        retrofitAuth.create(IncidenciaService::class.java)
    }
}
