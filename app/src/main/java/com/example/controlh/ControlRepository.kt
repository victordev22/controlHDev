package com.example.controlh.data.repository

import android.util.Log
import com.example.controlh.data.Horas
import com.example.controlh.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class ControlRepository {

    suspend fun listaHoras(): Result<List<Horas>> {
        return withContext(Dispatchers.IO) {
            try {
                // Usamos el cliente centralizado que ya tiene el token
                val response = RetrofitClient.instance.getHoras()
                if (response.isSuccessful) {
                    response.body()?.let {
                         Result.success(it)
                    } ?: Result.failure(IOException("Empty response body"))
                } else {
                    Result.failure(IOException("API Error: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun connectToSsh(command: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                // Usamos el cliente centralizado
                val response = RetrofitClient.instanceA.sendCommand(command)
                if (response.isSuccessful) {
                    Log.d("ControlRepository", "Command sent successfully: $command")
                    Result.success(true)
                } else {
                    Log.e("ControlRepository", "Failed to send command: ${response.code()}")
                    Result.failure(IOException("Failed to send command"))
                }
            } catch (e: Exception) {
                Log.e("ControlRepository", "Exception during SSH command: ${e.message}", e)
                Result.failure(e)
            }
        }
    }
}
