package com.example.controlh

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.controlh.data.repository.ControlRepository
import com.example.controlh.view.UserPC
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// This data class represents the entire state of the UI.
data class PowerUiState(
    val isPoweredOn: Boolean = false,
    val isConnecting: Boolean = false,
    val errorMessage: String? = null
)

class ControlViewModel(
    private val controlRepository: ControlRepository = ControlRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PowerUiState())
    val uiState: StateFlow<PowerUiState> = _uiState.asStateFlow()

    // Persist last known userId/email so togglePower can re-verify after sending the command.
    private var lastUserId: String = ""
    private var lastUserEmail: String = ""

    fun togglePower() {
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }

            val command = if (_uiState.value.isPoweredOn) "sh " + UserPC + "_off.sh" else "sh " + UserPC + ".sh"

            val response = try {
                RetrofitClient.instanceA.sendCommand(command)
            } catch (e: Exception) {
                _uiState.update { it.copy(isConnecting = false, errorMessage = "Network error: ${e.message}") }
                return@launch
            }

            if (response.isSuccessful) {
                // Optimistic update while we re-verify the real state.
                _uiState.update { it.copy(isPoweredOn = !it.isPoweredOn, isConnecting = false) }
                // Re-verify actual PC state from the server so the button never stays out of sync.
                if (lastUserId.isNotEmpty()) {
                    refreshPowerState(lastUserId, lastUserEmail)
                }
            } else {
                val errorMessage = response.errorBody()?.string() ?: "Unknown error"
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        errorMessage = "Failed to toggle power: $errorMessage (Code: ${response.code()})"
                    )
                }
            }
        }
    }

    // Inject power state directly from HomeViewModel data — avoids user-field format mismatches.
    fun syncPowerState(isOn: Boolean) {
        _uiState.update { it.copy(isPoweredOn = isOn, isConnecting = false) }
    }

    // userEmail is tried as a fallback when userId (nickname) doesn't match Horas.user
    // (e.g. backend stores email rather than the Keycloak preferred_username).
    fun refreshPowerState(userId: String, userEmail: String = "") {
        if (userId.isEmpty()) return
        lastUserId = userId
        lastUserEmail = userEmail
        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
            val result = controlRepository.listaHoras()
            if (result.isSuccess) {
                val isPCFound = result.getOrNull()?.any { horas ->
                    if (horas.hora_apagado != null) return@any false
                    horas.user.trim().equals(userId.trim(), ignoreCase = true) ||
                    (userEmail.isNotEmpty() && horas.user.trim().equals(userEmail.trim(), ignoreCase = true))
                } ?: false
                Log.d("ControlViewModel", "refreshPowerState: userId=$userId userEmail=$userEmail isPCFound=$isPCFound")
                _uiState.update { it.copy(isPoweredOn = isPCFound, isConnecting = false) }
            } else {
                _uiState.update {
                    it.copy(isConnecting = false, errorMessage = "Failed to fetch status: ${result.exceptionOrNull()?.message}")
                }
            }
        }
    }
}
