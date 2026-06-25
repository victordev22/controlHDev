package com.example.controlh

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.controlh.data.Horas
import com.example.controlh.data.repository.ControlRepository
//import com.example.controlh.ControlRepository// Import the renamed repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.Result // <--- ADD THIS LINE!
import java.time.temporal.WeekFields
import java.util.Locale


class HomeViewModel(
    private val controlRepository: ControlRepository = ControlRepository()) : ViewModel() {

    // StateFlow to hold the PC status that the UI will observe.
    private val _pcState = MutableStateFlow(false) // Initial state (e.g., off)
    val pcState: StateFlow<Boolean> = _pcState.asStateFlow()

    // StateFlow to show/hide a loading indicator (e.g., in the switch itself)
    private val _isPcToggling = MutableStateFlow(false)
    val isPcToggling: StateFlow<Boolean> = _isPcToggling.asStateFlow()

    // StateFlow to hold any error messages to display to the user
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // **NUEVO:** Estado para la lista de horas
    private val _horasUiState = MutableStateFlow<HorasUiState>(HorasUiState.Initial)
    val horasUiState: StateFlow<HorasUiState> = _horasUiState.asStateFlow()

    private val _currentUserHours = MutableStateFlow<Horas?>(null)
    val currentUserHours: StateFlow<Horas?> = _currentUserHours.asStateFlow()

    // **NUEVO ESTADO**: Número de días laborables únicos en los que el usuario ha iniciado sesión
    private val _uniqueWorkingDaysCount = MutableStateFlow(0)
    val uniqueWorkingDaysCount: StateFlow<Int> = _uniqueWorkingDaysCount.asStateFlow()

    /**
     * Llama a listaHoras en el repositorio y actualiza el HorasUiState.
     */

    private val _weeklyUsageSummary = MutableStateFlow<Map<String, Long>>(emptyMap())
    val weeklyUsageSummary: StateFlow<Map<String, Long>> = _weeklyUsageSummary.asStateFlow()

    private val _monthlyTotalMillis = MutableStateFlow(0L)
    val monthlyTotalMillis: StateFlow<Long> = _monthlyTotalMillis.asStateFlow()

    /**
     * Compara si dos objetos Date caen en el mismo día (ignora la hora).
     */

    fun formatMillisToTime(millis: Long): String {
        if (millis < 0) return "00:00:00"
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }

    /**
     * Convierte una cadena HH:MM:SS a minutos totales.
     * Se utiliza para obtener el valor numérico (en minutos) del tiempo de uso diario.
     */
    fun timeStringToMinutes(timeString: String): Int {
        val parts = timeString.split(':')
        return if (parts.size == 3) {
            val hours = parts[0].toIntOrNull() ?: 0
            val minutes = parts[1].toIntOrNull() ?: 0
            // Ignoramos segundos ya que la barra opera en minutos, pero podríamos redondear si fuera necesario.
            (hours * 60) + minutes
        } else {
            0
        }
    }


    @RequiresApi(Build.VERSION_CODES.O)
    fun isSameWeek(date1: LocalDate, date2: LocalDate): Boolean{
        val weekFields = WeekFields.of(Locale.getDefault())

        val weekOfYear1 = date1.get(weekFields.weekBasedYear())
        val weekOfYear2 = date2.get(weekFields.weekBasedYear())

        val weekBasedYear1 = date1.get(weekFields.weekBasedYear())
        val weekBasedYear2 = date2.get(weekFields.weekBasedYear())

        return (weekBasedYear1 == weekBasedYear2) && (weekOfYear1 == weekOfYear2)


    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun converDateToLocalDate(date: Date, zonaId: ZoneId): LocalDate{
        val instant = date.toInstant()

        val zoneDateTime = instant.atZone(zonaId)

        return zoneDateTime.toLocalDate()

    }

    private fun isSameDay(date1: Date?, date2: Date?): Boolean {
        // Si alguna fecha es nula, no pueden ser el mismo día.
        // Esto evita el NullPointerException.
        if (date1 == null || date2 == null) return false

        val cal1 = Calendar.getInstance().apply { time = date1 }
        val cal2 = Calendar.getInstance().apply { time = date2 }

        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Calcula el tiempo total de uso agrupado por día laborable (Lunes a Viernes).
     * Solo procesa registros con hora_apagado definida (sesiones completadas).
     */
    // ... (código existente de calculateWeeklyWorkDayUsage) ...

    @RequiresApi(Build.VERSION_CODES.O)
    private fun calculateWeeklyWorkDayUsage(horasList: List<Horas>, userId: String) {
        val usageMap = mutableMapOf<String, Long>()
        val calendar = Calendar.getInstance()
        val today: LocalDate = LocalDate.now()
        val currentTime = Date()

        // Obtenemos el día actual de la semana como entero (ej. JUEVES = 5)
        // Usamos LocalDate para una mejor precisión.
        val currentDayOfWeekValue = today.dayOfWeek.value // 1=Lunes, 7=Domingo

        // ... (Tu lógica de filtrado y cálculo de duración - SIN CAMBIOS AQUÍ) ...

        horasList.filter { it.user == userId }
            .forEach { horas ->
                val horaEncendido = horas.hora_encendido ?: return@forEach
                calendar.time = horaEncendido
                val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // 1=Domingo, 2=Lunes...

                // 2. Identificar días laborables (Lunes=2 a Viernes=6)
                if (dayOfWeek >= Calendar.MONDAY && dayOfWeek <= Calendar.FRIDAY) {

                    // 3. Obtener nombre del día en español
                    val dayName = when (dayOfWeek) {
                        Calendar.MONDAY -> "Lunes"
                        Calendar.TUESDAY -> "Martes"
                        Calendar.WEDNESDAY -> "Miércoles"
                        Calendar.THURSDAY -> "Jueves"
                        Calendar.FRIDAY -> "Viernes"
                        else -> return@forEach
                    }

                    // 4. Calcular duración solo si está en la semana actual
                    if (isSameWeek(today, converDateToLocalDate(horaEncendido, ZoneId.systemDefault()))) {

                        val endTime = horas.hora_apagado ?: currentTime
                        val duration = (endTime.time - horaEncendido.time).coerceAtLeast(0L)

                        usageMap[dayName] = usageMap.getOrDefault(dayName, 0L) + duration
                    }
                }
            }

        // --- 🎯 PASO DE FILTRADO ADICIONAL (LA CORRECCIÓN) ---

        // Mapeamos los nombres de los días a su valor numérico ISO (1-7)
        val dayNameToValue = mapOf(
            "Lunes" to 1, "Martes" to 2, "Miércoles" to 3,
            "Jueves" to 4, "Viernes" to 5
        )

        // Filtramos el mapa para incluir solo los días cuyo valor numérico (1-5)
        // sea menor o igual al valor del día actual (ej. si hoy es Jueves=4, incluye 1, 2, 3, 4)
        val filteredUsageMap = usageMap.filter { (dayName, _) ->
            val dayValue = dayNameToValue[dayName] ?: Int.MAX_VALUE
            dayValue <= currentDayOfWeekValue
        }

        Log.d("HomeViewModelMasterSemana", "Resumen semanal filtrado: $filteredUsageMap")
        _weeklyUsageSummary.value = filteredUsageMap
    }


    /**
     * Llama a listaHoras, actualiza el HorasUiState y busca la coincidencia con el usuario actual.
     * @param currentUserId El identificador del usuario (nickname) para buscar en la lista.
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun fetchHoras(currentUserId: String) {
        if (_horasUiState.value is HorasUiState.Loading) return

        viewModelScope.launch {
            _horasUiState.value = HorasUiState.Loading
            _currentUserHours.value = null
            _weeklyUsageSummary.value = emptyMap()
            _monthlyTotalMillis.value = 0L

            val result: Result<List<Horas>> = controlRepository.listaHoras()

            result.fold(
                onSuccess = { horasList ->
                    Log.d("HomeViewModel", "Horas cargadas: ${horasList.size} elementos.")

                    // LÓGICA 1: Encontrar el registro de hoy
                    val today = Date()
                    val matchingEntry = horasList.find { horas ->
                        val isUserMatch = horas.user == currentUserId
                        val isToday = isSameDay(horas.hora_encendido, today)
                        isUserMatch && isToday
                    }
                    _currentUserHours.value = matchingEntry

                    calculateWeeklyWorkDayUsage(horasList, currentUserId)

                    // Calcular total mensual
                    val calNow = Calendar.getInstance()
                    val nowYear = calNow.get(Calendar.YEAR)
                    val nowMonth = calNow.get(Calendar.MONTH)
                    val nowTime = Date()
                    val monthlyTotal = horasList
                        .filter { it.user == currentUserId && it.hora_encendido != null }
                        .sumOf { horas ->
                            val hCal = Calendar.getInstance().apply { time = horas.hora_encendido!! }
                            if (hCal.get(Calendar.YEAR) == nowYear && hCal.get(Calendar.MONTH) == nowMonth) {
                                val end = horas.hora_apagado?.time ?: nowTime.time
                                (end - horas.hora_encendido!!.time).coerceAtLeast(0L)
                            } else 0L
                        }
                    _monthlyTotalMillis.value = monthlyTotal

                    _horasUiState.value = HorasUiState.Success(horasList)
                },
                onFailure = { e ->
                    val error = "Error al cargar las horas: ${e.message}"
                    Log.e("HomeViewModel", error, e)
                    _horasUiState.value = HorasUiState.Error(error)
                    _currentUserHours.value = null
                    _weeklyUsageSummary.value = emptyMap()
                    _monthlyTotalMillis.value = 0L
                }
            )
        }
    }
    init {
        // You could fetch the initial PC state here if needed
        // For example: fetchInitialPcState()
    }

    /**
     * Handles the user interaction with the PC toggle switch.
     * It performs the API call and updates the UI state based on success/failure.
     *
     * @param newSwitchState The boolean state the user tried to set (true/false).
     * @param onUiUpdateComplete Callback for SwitchWithLabel to confirm UI update based on API result.
     */
//    fun onPcSwitchToggled(newSwitchState: Boolean, onUiUpdateComplete: (Boolean) -> Unit) {
//        viewModelScope.launch { // Launch a coroutine for the network call
//            _isPcToggling.value = true // Show loading indicator
//            _errorMessage.value = null // Clear previous errors
//
//            val userId = 21 // The ID you want to pass
//
//            val result = controlRepository.fetchDataForId(userId) // Call the suspend function
//
//            _isPcToggling.value = false // Hide loading indicator
//
//        }
//    }
}