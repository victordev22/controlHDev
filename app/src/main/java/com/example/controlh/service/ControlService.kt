package com.example.controlh.service

import com.example.controlh.Constants
import com.example.controlh.data.Horas
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path


interface ControlService {
    @GET(Constants.PATH_WINES)
    suspend fun getHoras(): Response<List<Horas>>

    @GET("control/find/{id}") // Ajusta la ruta según tu API real
    suspend fun getHoraById(@Path("id") id: Int): Response<Horas>
}

