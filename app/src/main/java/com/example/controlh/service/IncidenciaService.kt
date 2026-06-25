package com.example.controlh.service

import com.example.controlh.data.CreateIncidenciaRequest
import com.example.controlh.data.Incidencia
import com.example.controlh.data.UpdateIncidenciaRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface IncidenciaService {

    @GET("/api/incidencias")
    suspend fun getIncidencias(): Response<List<Incidencia>>

    @POST("/api/incidencias")
    suspend fun createIncidencia(@Body request: CreateIncidenciaRequest): Response<Incidencia>

    @PUT("/api/incidencias/{id}")
    suspend fun updateIncidencia(
        @Path("id") id: Int,
        @Body request: UpdateIncidenciaRequest
    ): Response<Incidencia>

    @DELETE("/api/incidencias/{id}")
    suspend fun deleteIncidencia(@Path("id") id: Int): Response<Unit>
}