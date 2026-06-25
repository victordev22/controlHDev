package com.example.controlh.service

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query


interface ApiService{
    @GET("api/ssh/execute")
    suspend fun sendCommand(@Query("command") command: String): Response<Void>
}