package com.example.controlh.service

import okhttp3.RequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Path

interface NovuApiService {
    @PUT("subscribers/{subscriberId}/credentials")
    suspend fun updateSubscriberCredentials(
        @Header("Authorization") apiKey: String,
        @Path("subscriberId") subscriberId: String,
        @Body request: RequestBody // Cambiamos a RequestBody puro
    ): Response<Unit>

    @POST("events/trigger")
    suspend fun triggerEvent(
        @Header("Authorization") apiKey: String,
        @Body request: RequestBody
    ): Response<Unit>
}