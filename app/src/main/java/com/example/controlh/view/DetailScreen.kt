package com.example.controlh.view

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.* // Importa FlowRow y otros layouts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.controlh.data.Horas
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(id: Int?, navController: NavController) {
    val service = remember { com.example.controlh.RetrofitClient.instance }

    var horaData by remember { mutableStateOf<Horas?>(null) }
    var allUserHoras by remember { mutableStateOf<List<Horas>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(id) {
        if (id != null) {
            try {
                val response = service.getHoras()
                if (response.isSuccessful) {
                    val all = response.body() ?: emptyList()
                    horaData = all.find { it.id == id }
                    allUserHoras = all.filter { it.user == horaData?.user }
                }
            } catch (e: Exception) {
                Log.e("DetailScreen", "Error: ${e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard de Usuario") },
                navigationIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Volver",
                        modifier = Modifier.clickable { navController.popBackStack() },
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                Text(text = "Usuario: ${horaData?.user ?: "N/A"}", style = MaterialTheme.typography.headlineSmall)
                Text(text = "ID Registro: $id", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(modifier = Modifier.height(20.dp))

                // Estado e inactividad de esta sesión
                val estadoActivo = allUserHoras.any { it.hora_apagado == null }
                val colorEstado = if (estadoActivo) Color(0xFF4ADE80) else Color(0xFF64748B)
                val estadoLabel = if (estadoActivo) "Encendida" else "Apagada"

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DashboardCard("Estado PC", estadoLabel, colorEstado)
                    DashboardCard("Inactividad\nsesión", "${horaData?.minutosInactivo ?: 0} min", Color(0xFFFF9800))
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Resumen agregado del usuario
                val now = Date()
                val calNow = Calendar.getInstance()
                val nowYear = calNow.get(Calendar.YEAR)
                val nowMonth = calNow.get(Calendar.MONTH)
                val nowWeek = calNow.get(Calendar.WEEK_OF_YEAR)

                fun sessionMillis(h: Horas): Long {
                    if (h.hora_encendido == null) return 0L
                    val end = h.hora_apagado?.time ?: now.time
                    return (end - h.hora_encendido.time).coerceAtLeast(0L)
                }

                val weeklyMillis = allUserHoras.filter {
                    if (it.hora_encendido == null) return@filter false
                    val c = Calendar.getInstance().apply { time = it.hora_encendido }
                    c.get(Calendar.YEAR) == nowYear && c.get(Calendar.WEEK_OF_YEAR) == nowWeek
                }.sumOf { sessionMillis(it) }

                val monthlyMillis = allUserHoras.filter {
                    if (it.hora_encendido == null) return@filter false
                    val c = Calendar.getInstance().apply { time = it.hora_encendido }
                    c.get(Calendar.YEAR) == nowYear && c.get(Calendar.MONTH) == nowMonth
                }.sumOf { sessionMillis(it) }

                val weeklyHours = TimeUnit.MILLISECONDS.toHours(weeklyMillis)
                val weeklyMins = TimeUnit.MILLISECONDS.toMinutes(weeklyMillis) % 60
                val monthlyHours = TimeUnit.MILLISECONDS.toHours(monthlyMillis)
                val monthlyMins = TimeUnit.MILLISECONDS.toMinutes(monthlyMillis) % 60

                val totalInactividad = allUserHoras
                    .filter {
                        if (it.hora_encendido == null) return@filter false
                        val c = Calendar.getInstance().apply { time = it.hora_encendido }
                        c.get(Calendar.YEAR) == nowYear && c.get(Calendar.WEEK_OF_YEAR) == nowWeek
                    }
                    .sumOf { it.minutosInactivo ?: 0 }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DashboardCard("Esta semana", "${weeklyHours}h ${weeklyMins}m", Color(0xFF5CAFEF))
                    DashboardCard("Este mes", "${monthlyHours}h ${monthlyMins}m", Color(0xFF8B5CF6))
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DashboardCard("Inactividad\nsemana", "$totalInactividad min", Color(0xFFFF9800))
                    DashboardCard("Sesiones\neste mes", "${allUserHoras.count {
                        if (it.hora_encendido == null) return@count false
                        val c = Calendar.getInstance().apply { time = it.hora_encendido }
                        c.get(Calendar.YEAR) == nowYear && c.get(Calendar.MONTH) == nowMonth
                    }}", Color(0xFF4ADE80))
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(text = "Aplicaciones en sesión:", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))

                if (horaData?.listaApps.isNullOrBlank()) {
                    Text("No se registraron aplicaciones.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val appsList = horaData!!.listaApps!!
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        appsList.forEach { appName ->
                            AppChip(appName)
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun AppChip(name: String) {
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.small,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = name.removeSuffix(".exe"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun DashboardCard(label: String, value: String, color: Color) {
    androidx.compose.material3.Card(
        modifier = Modifier.width(150.dp).height(100.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(text = value, style = MaterialTheme.typography.headlineSmall, color = color)
        }
    }
}